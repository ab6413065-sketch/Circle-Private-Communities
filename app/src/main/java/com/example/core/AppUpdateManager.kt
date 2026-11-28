package com.example.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.example.data.model.AppSettings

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
}

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersionName: String) : AppUpdateState
    data class UpdateAvailable(val info: AppUpdateInfo) : AppUpdateState
    data class Error(val message: String) : AppUpdateState
}

object AppUpdateManager {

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
     * Compares two semantic version strings (e.g. "1.2.0" vs "1.0.0").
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
