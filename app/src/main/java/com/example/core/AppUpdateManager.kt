package com.example.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.model.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

data class AppUpdateInfo(
    val currentVersionName: String,
    val currentVersionCode: Int,
    val latestVersionName: String,
    val latestVersionCode: Long,
    val downloadUrl: String,
    val releaseNotes: String,
    val isMandatory: Boolean
) {
    val hasValidDownloadUrl: Boolean
        get() = downloadUrl.isNotBlank()

    val isDirectApkLink: Boolean
        get() = AppUpdateManager.isDirectApkUrl(downloadUrl)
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
        val totalBytes: Long
    ) : AppUpdateDownloadState
    data class ReadyToInstall(val apkFilePath: String) : AppUpdateDownloadState
    data class NeedsInstallPermission(val apkFilePath: String) : AppUpdateDownloadState
    data class Error(val message: String, val fallbackToBrowser: Boolean = true) : AppUpdateDownloadState
}

object AppUpdateManager {

    private const val UPDATES_SUBDIR = "updates"
    private const val MAX_REDIRECTS = 6
    private const val MIN_VALID_APK_BYTES = 100_000L

    val currentVersionCode: Int
        get() = BuildConfig.VERSION_CODE

    val currentVersionName: String
        get() = BuildConfig.VERSION_NAME

    /**
     * Evaluates Firestore [AppSettings] against the currently installed build version.
     * Returns null when the app is already up to date, or [AppUpdateInfo] when a newer
     * release is published. Safe offline and never throws.
     */
    fun evaluateSettings(settings: AppSettings): AppUpdateInfo? {
        val currentCode = currentVersionCode.toLong()
        val currentName = currentVersionName.trim()
        val remoteCode = settings.latestVersionCode
        val remoteName = settings.latestVersionName.trim()

        val newerByCode = remoteCode > currentCode
        val newerByName = remoteName.isNotBlank() && compareVersionNames(remoteName, currentName) > 0
        if (!newerByCode && !newerByName) return null

        val isMandatory = settings.forceUpdate ||
            (settings.minSupportedVersionCode > currentCode)

        val safeUrl = sanitizeHttpsUrl(settings.updateDownloadUrl)
        val notes = settings.updateReleaseNotes.trim().ifBlank {
            "Performance improvements, stability fixes, and new features for Circle."
        }

        return AppUpdateInfo(
            currentVersionName = currentName,
            currentVersionCode = currentVersionCode,
            latestVersionName = remoteName.ifBlank { "v$remoteCode" },
            latestVersionCode = remoteCode.coerceAtLeast(currentCode),
            downloadUrl = safeUrl,
            releaseNotes = notes,
            isMandatory = isMandatory
        )
    }

    /**
     * Compares two semantic version strings (e.g. "1.2.0" vs "1.1.0").
     * Returns > 0 if [remote] is newer than [local], 0 if equal, < 0 if older.
     */
    fun compareVersionNames(remote: String, local: String): Int {
        val rParts = remote.trim().removePrefix("v").removePrefix("V").split(".")
            .map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val lParts = local.trim().removePrefix("v").removePrefix("V").split(".")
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
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return ""
        val scheme = uri.scheme?.lowercase()
        val host = uri.host
        return if (scheme == "https" && !host.isNullOrBlank() && host.contains(".")) trimmed else ""
    }

    fun isValidHttpsUrl(rawUrl: String): Boolean = sanitizeHttpsUrl(rawUrl).isNotBlank()

    fun isDirectApkUrl(rawUrl: String): Boolean {
        val safe = sanitizeHttpsUrl(rawUrl)
        if (safe.isBlank()) return false
        val path = runCatching { Uri.parse(safe).path?.lowercase().orEmpty() }.getOrDefault("")
        return path.endsWith(".apk") || safe.lowercase().contains(".apk?")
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
     * Streams a direct HTTPS APK release into cacheDir/updates/ with real progress reporting,
     * redirect handling, and APK archive header verification (PK\x03\x04).
     */
    suspend fun downloadApkUpdate(
        context: Context,
        url: String,
        versionCode: Long,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val safeUrl = sanitizeHttpsUrl(url)
        if (safeUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("No valid HTTPS update link is configured for this release.")
            )
        }

        val updatesDir = File(context.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
        // Clean stale APK files from previous update downloads
        updatesDir.listFiles()?.forEach { old ->
            if (old.isFile && old.name.endsWith(".apk")) {
                runCatching { old.delete() }
            }
        }

        val tempFile = File(updatesDir, "circle_v${versionCode}_tmp.apk")
        val finalFile = File(updatesDir, "circle_v${versionCode}.apk")
        if (tempFile.exists()) runCatching { tempFile.delete() }
        if (finalFile.exists()) runCatching { finalFile.delete() }

        var connection: HttpURLConnection? = null
        try {
            var currentUrl = safeUrl
            var redirects = 0
            while (true) {
                coroutineContext.ensureActive()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 20_000
                    readTimeout = 45_000
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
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
                throw IllegalStateException("This link points to a web page instead of a direct APK file. Tap Open in Browser to download.")
            }

            val totalBytes = conn.contentLengthLong.coerceAtLeast(-1L)
            var downloadedBytes = 0L
            var lastReportedAt = 0L

            conn.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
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
                            onProgress(fraction, downloadedBytes, totalBytes)
                        }
                    }
                    output.flush()
                }
            }

            // Verify APK integrity (size + ZIP/APK magic header PK\x03\x04)
            if (!tempFile.exists() || tempFile.length() < MIN_VALID_APK_BYTES || !hasApkZipMagic(tempFile)) {
                runCatching { tempFile.delete() }
                throw IllegalStateException("Downloaded file is not a valid Android APK package. Tap Open in Browser to download manually.")
            }

            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                runCatching { tempFile.delete() }
            }

            onProgress(1f, finalFile.length(), finalFile.length())
            Result.success(finalFile)
        } catch (e: kotlinx.coroutines.CancellationException) {
            runCatching { tempFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            Result.failure(e)
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    private fun hasApkZipMagic(file: File): Boolean = runCatching {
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
        if (!apkFile.exists() || !hasApkZipMagic(apkFile)) {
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
     * Android handles downloading and prompts the user to confirm APK installation manually.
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
}
