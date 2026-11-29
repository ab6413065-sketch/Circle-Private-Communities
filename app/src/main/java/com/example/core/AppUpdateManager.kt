package com.example.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.model.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.zip.ZipFile
import kotlin.coroutines.coroutineContext

enum class UpdateSource {
    GITHUB_APK_JSON,
    GITHUB_RELEASE_API,
    FIRESTORE
}

data class RemoteReleaseMetadata(
    val versionCode: Long,
    val versionName: String,
    val downloadUrl: String,
    val releaseNotes: String,
    val isMandatory: Boolean = false,
    val minSupportedVersionCode: Long = 1L,
    val source: UpdateSource
)

data class AppUpdateInfo(
    val currentVersionName: String,
    val currentVersionCode: Int,
    val latestVersionName: String,
    val latestVersionCode: Long,
    val downloadUrl: String,
    val releaseNotes: String,
    val isMandatory: Boolean,
    val source: UpdateSource = UpdateSource.GITHUB_APK_JSON
) {
    val hasValidDownloadUrl: Boolean
        get() = downloadUrl.isNotBlank()

    val isDirectApkLink: Boolean
        get() = AppUpdateManager.isDirectDownloadableUrl(downloadUrl)

    val isZipArchiveLink: Boolean
        get() = AppUpdateManager.isZipUrl(downloadUrl)
}

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersionName: String) : AppUpdateState
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateState
    data class Error(val message: String) : AppUpdateState
}

sealed interface AppUpdateDownloadState {
    data object Idle : AppUpdateDownloadState
    data class Downloading(
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val statusLabel: String = "Downloading update..."
    ) : AppUpdateDownloadState
    data class ReadyToInstall(val apkFilePath: String) : AppUpdateDownloadState
    data class NeedsInstallPermission(val apkFilePath: String) : AppUpdateDownloadState
    data class Error(val message: String, val fallbackToBrowser: Boolean = true) : AppUpdateDownloadState
}

object AppUpdateManager {

    const val GITHUB_OWNER = "ab6413065-sketch"
    const val GITHUB_REPO = "Circle-Private-Communities"

    val GITHUB_RAW_APK_JSON_URLS: List<String> = listOf(
        "https://raw.githubusercontent.com/$GITHUB_OWNER/$GITHUB_REPO/main/apk.json",
        "https://raw.githubusercontent.com/$GITHUB_OWNER/$GITHUB_REPO/master/apk.json"
    )

    const val GITHUB_LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    private const val UPDATES_SUBDIR = "updates"
    private const val MAX_REDIRECTS = 8
    private const val MIN_VALID_APK_BYTES = 100_000L
    private const val MAX_EXTRACTED_APK_BYTES = 350L * 1024L * 1024L

    val currentVersionCode: Int
        get() = BuildConfig.VERSION_CODE

    val currentVersionName: String
        get() = BuildConfig.VERSION_NAME

    /**
     * Fetches remote update metadata from the repository's raw GitHub `apk.json`
     * (trying `main` then `master`, cache-busted) and falls back to the GitHub Releases API
     * if `apk.json` is unavailable.
     */
    suspend fun fetchGitHubUpdateMetadata(): Result<RemoteReleaseMetadata> = withContext(Dispatchers.IO) {
        val errors = mutableListOf<String>()

        for (rawBaseUrl in GITHUB_RAW_APK_JSON_URLS) {
            coroutineContext.ensureActive()
            val cacheBusted = "$rawBaseUrl?t=${System.currentTimeMillis()}"
            val response = httpGetText(cacheBusted, accept = "application/json, text/plain, */*")
            if (response.isSuccess) {
                val rawBody = response.getOrThrow()
                val parsed = runCatching { parseApkJson(rawBody) }
                if (parsed.isSuccess) {
                    val meta = parsed.getOrThrow()
                    val enrichedUrl = resolveDownloadUrlIfNeeded(meta.downloadUrl, meta.versionName)
                    return@withContext Result.success(meta.copy(downloadUrl = enrichedUrl))
                } else {
                    errors += "Invalid apk.json format: ${parsed.exceptionOrNull()?.message}"
                }
            } else {
                errors += response.exceptionOrNull()?.message ?: "Request failed"
            }
        }

        // Fallback to GitHub Releases API (latest release)
        coroutineContext.ensureActive()
        val apiResp = httpGetText(
            GITHUB_LATEST_RELEASE_API_URL,
            accept = "application/vnd.github+json"
        )
        if (apiResp.isSuccess) {
            val parsed = runCatching { parseGitHubReleaseJson(apiResp.getOrThrow()) }
            if (parsed.isSuccess) {
                return@withContext Result.success(parsed.getOrThrow())
            } else {
                errors += "Invalid GitHub release JSON: ${parsed.exceptionOrNull()?.message}"
            }
        } else {
            errors += apiResp.exceptionOrNull()?.message ?: "GitHub Releases API failed"
        }

        val allNotFound = errors.isNotEmpty() && errors.all { it.contains("404") }
        val message = if (allNotFound) {
            "GitHub returned HTTP 404 for $GITHUB_OWNER/$GITHUB_REPO (repository may be Private or apk.json is not on main/master)."
        } else {
            errors.firstOrNull() ?: "Unable to reach GitHub update feed."
        }
        Result.failure(IllegalStateException(message))
    }

    /**
     * Parses `apk.json` supporting all common field naming conventions (`versionCode`,
     * `latestVersionCode`, `version_code`, `versionName`, `downloadUrl`, `apkUrl`, `url`,
     * `releaseNotes`, `changelog`, `forceUpdate`, `mandatory`, `minSupportedVersionCode`).
     */
    fun parseApkJson(rawJson: String): RemoteReleaseMetadata {
        val trimmed = rawJson.trim()
        if (trimmed.isBlank() || !trimmed.startsWith("{")) {
            throw IllegalArgumentException("Update metadata is not valid JSON.")
        }
        val json = JSONObject(trimmed)

        val versionCode = readLongField(
            json,
            "versionCode", "latestVersionCode", "version_code", "buildNumber", "build", "code"
        )
        val rawVersionName = readStringField(
            json,
            "versionName", "latestVersionName", "version_name", "version", "tag", "tag_name"
        )
        val versionName = normalizeVersionName(rawVersionName)

        val rawUrl = readStringField(
            json,
            "downloadUrl", "apkUrl", "apk_url", "download_url", "url", "assetUrl", "releaseUrl", "link"
        )
        val downloadUrl = sanitizeHttpsUrl(rawUrl)

        val notes = readReleaseNotes(
            json,
            "releaseNotes", "release_notes", "notes", "changelog", "whatsNew", "body", "description"
        )

        val forceUpdate = readBooleanField(
            json,
            "forceUpdate", "force_update", "mandatory", "isMandatory", "required"
        )
        val minSupported = readLongField(
            json,
            "minSupportedVersionCode", "min_supported_version_code", "minVersionCode", "min_version_code"
        ).coerceAtLeast(1L)

        if (versionCode <= 0L && versionName.isBlank()) {
            throw IllegalArgumentException("apk.json is missing both versionCode and versionName.")
        }

        return RemoteReleaseMetadata(
            versionCode = versionCode,
            versionName = versionName,
            downloadUrl = downloadUrl,
            releaseNotes = notes,
            isMandatory = forceUpdate,
            minSupportedVersionCode = minSupported,
            source = UpdateSource.GITHUB_APK_JSON
        )
    }

    /**
     * Parses a GitHub Releases API response (`/releases/latest` or `/releases/tags/{tag}`),
     * preferring direct `.apk` assets and falling back to `.zip` assets (which this updater extracts).
     */
    fun parseGitHubReleaseJson(rawJson: String): RemoteReleaseMetadata {
        val json = JSONObject(rawJson.trim())
        val tagName = json.optString("tag_name", "").trim()
        val releaseName = json.optString("name", "").trim()
        val body = json.optString("body", "").trim()
        val htmlUrl = sanitizeHttpsUrl(json.optString("html_url", ""))

        val versionName = normalizeVersionName(tagName.ifBlank { releaseName })
        val parsedCodeFromBody = extractVersionCodeFromText("$releaseName\n$body")
        val assetUrl = selectBestReleaseAssetUrl(json.optJSONArray("assets"))

        return RemoteReleaseMetadata(
            versionCode = parsedCodeFromBody,
            versionName = versionName,
            downloadUrl = assetUrl.ifBlank { htmlUrl },
            releaseNotes = body,
            isMandatory = false,
            minSupportedVersionCode = 1L,
            source = UpdateSource.GITHUB_RELEASE_API
        )
    }

    private fun selectBestReleaseAssetUrl(assets: JSONArray?): String {
        if (assets == null || assets.length() == 0) return ""
        val apkCandidates = mutableListOf<Pair<String, String>>()
        val zipCandidates = mutableListOf<Pair<String, String>>()

        for (i in 0 until assets.length()) {
            val obj = assets.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").trim().lowercase()
            val url = sanitizeHttpsUrl(obj.optString("browser_download_url", ""))
            if (url.isBlank()) continue
            when {
                name.endsWith(".apk") -> apkCandidates += name to url
                name.endsWith(".zip") -> zipCandidates += name to url
            }
        }

        // Prefer signed/release/universal APK first, otherwise any APK, otherwise a ZIP (e.g. app-debug.zip)
        val bestApk = apkCandidates.firstOrNull { (n, _) ->
            n.contains("release") && !n.contains("unsigned")
        } ?: apkCandidates.firstOrNull { (n, _) ->
            !n.contains("unsigned")
        } ?: apkCandidates.firstOrNull()

        if (bestApk != null) return bestApk.second

        val bestZip = zipCandidates.firstOrNull { (n, _) ->
            n.contains("apk") || n.contains("release") || n.contains("debug") || n.contains("circle")
        } ?: zipCandidates.firstOrNull()

        return bestZip?.second.orEmpty()
    }

    private fun extractVersionCodeFromText(text: String): Long {
        val patterns = listOf(
            Regex("""(?i)version\s*code\s*[:=#]?\s*(\d+)"""),
            Regex("""(?i)build\s*[#:]?\s*(\d+)""")
        )
        for (regex in patterns) {
            val match = regex.find(text)?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (match != null && match > 0L) return match
        }
        return 0L
    }

    /**
     * If a configured URL points to a GitHub Release HTML page (`/releases/tag/vX.Y.Z` or
     * `/releases/latest`) instead of a direct asset download, resolves the actual `.apk` or
     * `.zip` asset URL from the GitHub Releases API.
     */
    private suspend fun resolveDownloadUrlIfNeeded(rawUrl: String, versionNameHint: String): String {
        val safe = sanitizeHttpsUrl(rawUrl)
        if (safe.isNotBlank() && (isApkUrl(safe) || isZipUrl(safe) || safe.contains("/releases/download/", ignoreCase = true))) {
            return safe
        }

        val apiUrl = buildReleaseApiUrlFromPage(safe, versionNameHint) ?: return safe
        val resp = httpGetText(apiUrl, accept = "application/vnd.github+json")
        if (resp.isSuccess) {
            val resolved = runCatching {
                val obj = JSONObject(resp.getOrThrow().trim())
                selectBestReleaseAssetUrl(obj.optJSONArray("assets"))
            }.getOrNull()
            if (!resolved.isNullOrBlank()) return resolved
        }
        return safe
    }

    private fun buildReleaseApiUrlFromPage(url: String, versionNameHint: String): String? {
        if (url.isBlank()) {
            return if (versionNameHint.isNotBlank()) {
                val tag = if (versionNameHint.startsWith("v", true)) versionNameHint else "v$versionNameHint"
                "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/tags/$tag"
            } else {
                GITHUB_LATEST_RELEASE_API_URL
            }
        }
        val tagRegex = Regex("""https://github\.com/([^/]+)/([^/]+)/releases/tag/([^/?#]+)""", RegexOption.IGNORE_CASE)
        tagRegex.find(url)?.let { m ->
            return "https://api.github.com/repos/${m.groupValues[1]}/${m.groupValues[2]}/releases/tags/${m.groupValues[3]}"
        }
        val latestRegex = Regex("""https://github\.com/([^/]+)/([^/]+)/releases(?:/latest)?/?$""", RegexOption.IGNORE_CASE)
        latestRegex.find(url)?.let { m ->
            return "https://api.github.com/repos/${m.groupValues[1]}/${m.groupValues[2]}/releases/latest"
        }
        return null
    }

    /**
     * Evaluates Firestore [AppSettings] against the installed build version.
     */
    fun evaluateSettings(
        settings: AppSettings,
        installedVersionCode: Int = currentVersionCode,
        installedVersionName: String = currentVersionName
    ): AppUpdateInfo? {
        val meta = RemoteReleaseMetadata(
            versionCode = settings.latestVersionCode,
            versionName = normalizeVersionName(settings.latestVersionName),
            downloadUrl = sanitizeHttpsUrl(settings.updateDownloadUrl),
            releaseNotes = settings.updateReleaseNotes,
            isMandatory = settings.forceUpdate,
            minSupportedVersionCode = settings.minSupportedVersionCode,
            source = UpdateSource.FIRESTORE
        )
        return evaluateMetadata(meta, installedVersionCode, installedVersionName)
    }

    /**
     * Evaluates a [RemoteReleaseMetadata] payload against the installed build version.
     * Version comparison triggers whenever `remoteVersionCode > installedVersionCode`
     * OR `compareVersionNames(remoteVersionName, installedVersionName) > 0`.
     */
    fun evaluateMetadata(
        metadata: RemoteReleaseMetadata,
        installedVersionCode: Int = currentVersionCode,
        installedVersionName: String = currentVersionName
    ): AppUpdateInfo? {
        val currentCode = installedVersionCode.toLong()
        val currentName = normalizeVersionName(installedVersionName)
        val remoteCode = metadata.versionCode
        val remoteName = normalizeVersionName(metadata.versionName)

        val newerByCode = remoteCode > currentCode
        val newerByName = remoteName.isNotBlank() && compareVersionNames(remoteName, currentName) > 0
        if (!newerByCode && !newerByName) return null

        val isMandatory = metadata.isMandatory || (metadata.minSupportedVersionCode > currentCode)
        val safeUrl = sanitizeHttpsUrl(metadata.downloadUrl)
        val notes = metadata.releaseNotes.trim().ifBlank {
            "Performance improvements, stability fixes, and new features for Circle."
        }
        val effectiveCode = when {
            remoteCode > currentCode -> remoteCode
            newerByName -> currentCode + 1L
            else -> currentCode
        }

        return AppUpdateInfo(
            currentVersionName = currentName.ifBlank { installedVersionName },
            currentVersionCode = installedVersionCode,
            latestVersionName = remoteName.ifBlank { "v$effectiveCode" },
            latestVersionCode = effectiveCode,
            downloadUrl = safeUrl,
            releaseNotes = notes,
            isMandatory = isMandatory,
            source = metadata.source
        )
    }

    /**
     * Merges update evaluations from Firestore `appConfig/global` and GitHub (`apk.json` / Releases API),
     * returning the newest release available and filling in downloadUrl / releaseNotes if one source is richer.
     */
    fun evaluateBestUpdate(
        firestoreSettings: AppSettings?,
        githubMetadata: RemoteReleaseMetadata?,
        installedVersionCode: Int = currentVersionCode,
        installedVersionName: String = currentVersionName
    ): AppUpdateInfo? {
        val fromFirestore = firestoreSettings?.let { evaluateSettings(it, installedVersionCode, installedVersionName) }
        val fromGitHub = githubMetadata?.let { evaluateMetadata(it, installedVersionCode, installedVersionName) }

        if (fromFirestore == null) return fromGitHub
        if (fromGitHub == null) return fromFirestore

        val codeCmp = fromGitHub.latestVersionCode.compareTo(fromFirestore.latestVersionCode)
        val nameCmp = compareVersionNames(fromGitHub.latestVersionName, fromFirestore.latestVersionName)

        val primary: AppUpdateInfo
        val secondary: AppUpdateInfo
        when {
            codeCmp > 0 || (codeCmp == 0 && nameCmp > 0) -> {
                primary = fromGitHub
                secondary = fromFirestore
            }
            codeCmp < 0 || nameCmp < 0 -> {
                primary = fromFirestore
                secondary = fromGitHub
            }
            else -> {
                // Same version: prefer the source that has a direct downloadable APK/ZIP URL
                if (fromGitHub.isDirectApkLink && !fromFirestore.isDirectApkLink) {
                    primary = fromGitHub
                    secondary = fromFirestore
                } else if (fromFirestore.hasValidDownloadUrl) {
                    primary = fromFirestore
                    secondary = fromGitHub
                } else {
                    primary = fromGitHub
                    secondary = fromFirestore
                }
            }
        }

        return primary.copy(
            downloadUrl = primary.downloadUrl.ifBlank { secondary.downloadUrl },
            releaseNotes = primary.releaseNotes.ifBlank { secondary.releaseNotes },
            isMandatory = primary.isMandatory || secondary.isMandatory
        )
    }

    fun normalizeVersionName(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").trim()

    /**
     * Compares two semantic version strings (e.g. "1.1.0" vs "1.0.0").
     * Returns > 0 if [remote] is newer than [local], 0 if equal, < 0 if older.
     */
    fun compareVersionNames(remote: String, local: String): Int {
        val rParts = normalizeVersionName(remote).split(".")
            .map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val lParts = normalizeVersionName(local).split(".")
            .map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }

    fun sanitizeHttpsUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return ""
        val scheme = uri.scheme?.lowercase()
        val host = uri.host
        return if (scheme == "https" && !host.isNullOrBlank() && host.contains(".")) trimmed else ""
    }

    fun isValidHttpsUrl(rawUrl: String): Boolean = sanitizeHttpsUrl(rawUrl).isNotBlank()

    fun isApkUrl(rawUrl: String): Boolean {
        val safe = sanitizeHttpsUrl(rawUrl)
        if (safe.isBlank()) return false
        val path = runCatching { URI(safe).path?.lowercase().orEmpty() }.getOrDefault("")
        return path.endsWith(".apk") || safe.lowercase().contains(".apk?")
    }

    fun isZipUrl(rawUrl: String): Boolean {
        val safe = sanitizeHttpsUrl(rawUrl)
        if (safe.isBlank()) return false
        val path = runCatching { URI(safe).path?.lowercase().orEmpty() }.getOrDefault("")
        return path.endsWith(".zip") || safe.lowercase().contains(".zip?")
    }

    fun isDirectApkUrl(rawUrl: String): Boolean = isDirectDownloadableUrl(rawUrl)

    fun isDirectDownloadableUrl(rawUrl: String): Boolean {
        val safe = sanitizeHttpsUrl(rawUrl)
        if (safe.isBlank()) return false
        return isApkUrl(safe) ||
            isZipUrl(safe) ||
            safe.contains("/releases/download/", ignoreCase = true) ||
            safe.contains("/releases/tag/", ignoreCase = true) ||
            safe.endsWith("/releases/latest", ignoreCase = true)
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context): Result<Unit> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    /**
     * Downloads an update package (direct `.apk`, `.zip` containing an `.apk`, or GitHub release tag URL),
     * reports live progress & status, extracts `.apk` automatically when a `.zip` artifact is served,
     * and validates the resulting APK archive & Android package name before returning it.
     */
    suspend fun downloadApkUpdate(
        context: Context,
        url: String,
        versionCode: Long,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long, statusLabel: String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        onProgress(0f, 0L, -1L, "Connecting to release server...")
        val resolvedUrl = resolveDownloadUrlIfNeeded(url, "")
        val safeUrl = sanitizeHttpsUrl(resolvedUrl)
        if (safeUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("No valid HTTPS update link is configured for this release.")
            )
        }

        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
        updatesDir.listFiles()?.forEach { old ->
            if (old.isFile && (old.name.endsWith(".apk") || old.name.endsWith(".zip") || old.name.endsWith(".tmp"))) {
                runCatching { old.delete() }
            }
        }

        val tempDownload = File(updatesDir, "circle_v${versionCode}_download.tmp")
        val finalApkFile = File(updatesDir, "circle_v${versionCode}.apk")
        if (tempDownload.exists()) runCatching { tempDownload.delete() }
        if (finalApkFile.exists()) runCatching { finalApkFile.delete() }

        var connection: HttpURLConnection? = null
        try {
            var currentUrl = safeUrl
            var redirects = 0
            while (true) {
                coroutineContext.ensureActive()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    useCaches = false
                    connectTimeout = 20_000
                    readTimeout = 45_000
                    requestMethod = "GET"
                    setRequestProperty(
                        "Accept",
                        "application/vnd.android.package-archive, application/zip, application/octet-stream, */*"
                    )
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("User-Agent", "CircleAndroid/${currentVersionName}")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank() || redirects >= MAX_REDIRECTS) {
                        throw IllegalStateException("Update server returned too many redirects.")
                    }
                    val resolved = URL(URL(currentUrl), location).toString()
                    val safeNext = sanitizeHttpsUrl(resolved)
                    if (safeNext.isBlank()) {
                        throw SecurityException("Refused insecure non-HTTPS redirect during update download.")
                    }
                    currentUrl = safeNext
                    redirects++
                    continue
                }
                if (code == 404) {
                    conn.disconnect()
                    throw IllegalStateException("Update asset not found (HTTP 404). Verify the release asset exists and the repository is public.")
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    throw IllegalStateException("Update server responded with HTTP $code.")
                }
                connection = conn
                break
            }

            val conn = requireNotNull(connection)
            val contentType = conn.contentType?.lowercase().orEmpty()
            if (contentType.contains("text/html")) {
                throw IllegalStateException("Update URL returned a web page instead of an APK/ZIP binary. Check the release asset download link.")
            }

            val totalBytes = conn.contentLengthLong.coerceAtLeast(-1L)
            var downloadedBytes = 0L
            var lastReportedAt = 0L

            conn.inputStream.use { input ->
                FileOutputStream(tempDownload).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        val now = System.currentTimeMillis()
                        if (now - lastReportedAt >= 80L || (totalBytes > 0 && downloadedBytes >= totalBytes)) {
                            lastReportedAt = now
                            val fraction = if (totalBytes > 0L) {
                                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                -1f
                            }
                            onProgress(fraction, downloadedBytes, totalBytes, "Downloading update...")
                        }
                    }
                    output.flush()
                }
            }

            onProgress(1f, downloadedBytes, downloadedBytes, "Verifying update package...")
            val prepared = prepareInstallableApk(
                downloadedFile = tempDownload,
                targetApkFile = finalApkFile,
                minBytes = MIN_VALID_APK_BYTES,
                onStatus = { label -> onProgress(1f, downloadedBytes, downloadedBytes, label) }
            ).getOrThrow()

            // Verify Android PackageManager can parse the APK and packageName matches Circle
            validateWithPackageManager(context, prepared).getOrThrow()

            onProgress(1f, prepared.length(), prepared.length(), "Ready to install")
            Result.success(prepared)
        } catch (e: CancellationException) {
            runCatching { tempDownload.delete() }
            runCatching { finalApkFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { tempDownload.delete() }
            runCatching { finalApkFile.delete() }
            Result.failure(e)
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    /**
     * Validates a downloaded file as either:
     * 1. A direct `.apk` archive (ZIP containing `AndroidManifest.xml`), OR
     * 2. A `.zip` archive wrapping an `.apk` (such as GitHub Actions `app-debug.zip`),
     *    in which case the inner `.apk` is extracted to [targetApkFile] and validated.
     */
    internal fun prepareInstallableApk(
        downloadedFile: File,
        targetApkFile: File,
        minBytes: Long = MIN_VALID_APK_BYTES,
        onStatus: (String) -> Unit = {}
    ): Result<File> = runCatching {
        if (!downloadedFile.exists() || downloadedFile.length() < minBytes) {
            throw IllegalStateException("Downloaded update file is incomplete or too small (${downloadedFile.length()} bytes).")
        }
        if (!hasZipMagic(downloadedFile)) {
            throw IllegalStateException("Downloaded file is not a valid APK or ZIP archive.")
        }

        if (isValidApkArchive(downloadedFile)) {
            if (downloadedFile.absolutePath != targetApkFile.absolutePath) {
                if (targetApkFile.exists()) runCatching { targetApkFile.delete() }
                if (!downloadedFile.renameTo(targetApkFile)) {
                    downloadedFile.copyTo(targetApkFile, overwrite = true)
                    runCatching { downloadedFile.delete() }
                }
            }
            return@runCatching targetApkFile
        }

        // Not a direct APK — check if it is a ZIP archive containing an inner .apk (e.g. GitHub Actions artifact)
        onStatus("Extracting APK from ZIP archive...")
        ZipFile(downloadedFile).use { zip ->
            val apkEntries = zip.entries().asSequence()
                .filter { !it.isDirectory }
                .filter { entry ->
                    val name = entry.name.lowercase()
                    name.endsWith(".apk") && !name.startsWith("__macosx/") && !name.contains("../")
                }
                .toList()

            val chosen = apkEntries.firstOrNull { !it.name.lowercase().contains("unsigned") }
                ?: apkEntries.firstOrNull()
                ?: throw IllegalStateException("Downloaded ZIP archive does not contain an Android APK file.")

            if (targetApkFile.exists()) runCatching { targetApkFile.delete() }
            var extractedBytes = 0L
            zip.getInputStream(chosen).use { input ->
                FileOutputStream(targetApkFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        extractedBytes += read
                        if (extractedBytes > MAX_EXTRACTED_APK_BYTES) {
                            throw IllegalStateException("Extracted APK exceeds maximum allowed size.")
                        }
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
        }
        runCatching { downloadedFile.delete() }

        onStatus("Validating extracted APK...")
        if (!targetApkFile.exists() || targetApkFile.length() < minBytes || !isValidApkArchive(targetApkFile)) {
            runCatching { targetApkFile.delete() }
            throw IllegalStateException("Extracted file from ZIP is not a valid Android APK package.")
        }
        targetApkFile
    }

    private fun validateWithPackageManager(context: Context, apkFile: File): Result<Unit> = runCatching {
        val pm = context.packageManager
        val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
        }
            ?: throw IllegalStateException("Android could not parse the downloaded APK. It may be corrupted.")

        if (archiveInfo.packageName != context.packageName) {
            throw IllegalStateException(
                "APK package mismatch (${archiveInfo.packageName} != ${context.packageName}). Refused installation to protect your data."
            )
        }
    }

    fun isValidApkArchive(file: File): Boolean = runCatching {
        if (!file.exists() || !hasZipMagic(file)) return@runCatching false
        ZipFile(file).use { zip ->
            zip.getEntry("AndroidManifest.xml") != null
        }
    }.getOrDefault(false)

    private fun hasZipMagic(file: File): Boolean = runCatching {
        file.inputStream().use { stream ->
            val header = ByteArray(4)
            val count = stream.read(header)
            count == 4 &&
                header[0] == 0x50.toByte() && // 'P'
                header[1] == 0x4B.toByte() && // 'K'
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
        }
    }.getOrDefault(false)

    /**
     * Launches the Android system package installer for a verified downloaded APK via FileProvider.
     */
    fun launchApkInstaller(context: Context, apkFile: File): Result<Unit> {
        if (!apkFile.exists() || !isValidApkArchive(apkFile)) {
            return Result.failure(IllegalStateException("Downloaded update package is missing or corrupted. Please download again."))
        }
        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Unable to launch Android installer."))
        }
    }

    /**
     * Opens the configured official HTTPS release/APK download URL safely in the user's browser.
     */
    fun openUpdateLink(context: Context, url: String): Result<Unit> {
        val safeUrl = sanitizeHttpsUrl(url)
        if (safeUrl.isBlank()) {
            return Result.failure(
                IllegalArgumentException("No valid HTTPS update link is configured for this release yet.")
            )
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (_: ActivityNotFoundException) {
            Result.failure(IllegalStateException("No browser app was found on this device to open the release link."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Unable to open update link."))
        }
    }

    private suspend fun httpGetText(url: String, accept: String): Result<String> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            var currentUrl = sanitizeHttpsUrl(url)
            if (currentUrl.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Invalid HTTPS URL."))
            }
            var redirects = 0
            while (true) {
                coroutineContext.ensureActive()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    useCaches = false
                    connectTimeout = 12_000
                    readTimeout = 15_000
                    requestMethod = "GET"
                    setRequestProperty("Accept", accept)
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("User-Agent", "CircleAndroid/${currentVersionName}")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank() || redirects >= MAX_REDIRECTS) {
                        throw IllegalStateException("Too many redirects while checking for updates.")
                    }
                    val resolved = URL(URL(currentUrl), location).toString()
                    val safeNext = sanitizeHttpsUrl(resolved)
                    if (safeNext.isBlank()) throw SecurityException("Refused insecure non-HTTPS redirect.")
                    currentUrl = safeNext
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    throw IllegalStateException("HTTP $code from ${URI(currentUrl).host ?: "server"}")
                }
                connection = conn
                break
            }
            val body = requireNotNull(connection).inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            Result.success(body)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    private fun readLongField(json: JSONObject, vararg keys: String): Long {
        for (k in keys) {
            if (!json.has(k) || json.isNull(k)) continue
            val raw = json.opt(k)
            val parsed = when (raw) {
                is Number -> raw.toLong()
                is String -> raw.trim().toLongOrNull()
                else -> null
            }
            if (parsed != null && parsed > 0L) return parsed
        }
        return 0L
    }

    private fun readStringField(json: JSONObject, vararg keys: String): String {
        for (k in keys) {
            if (!json.has(k) || json.isNull(k)) continue
            val value = json.optString(k, "").trim()
            if (value.isNotBlank()) return value
        }
        return ""
    }

    private fun readBooleanField(json: JSONObject, vararg keys: String): Boolean {
        for (k in keys) {
            if (!json.has(k) || json.isNull(k)) continue
            val raw = json.opt(k)
            when (raw) {
                is Boolean -> return raw
                is String -> if (raw.equals("true", true)) return true
            }
        }
        return false
    }

    private fun readReleaseNotes(json: JSONObject, vararg keys: String): String {
        for (k in keys) {
            if (!json.has(k) || json.isNull(k)) continue
            val raw = json.opt(k)
            when (raw) {
                is String -> if (raw.trim().isNotBlank()) return raw.trim()
                is JSONArray -> {
                    val lines = (0 until raw.length())
                        .mapNotNull { idx -> raw.optString(idx, "").trim().takeIf { it.isNotBlank() } }
                    if (lines.isNotEmpty()) return lines.joinToString("\n")
                }
            }
        }
        return ""
    }
}
