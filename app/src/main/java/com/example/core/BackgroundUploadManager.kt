package com.example.core

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

enum class BackgroundUploadKind {
    SOCIAL_POST,
    COMMUNITY_POST,
    STORY
}

enum class BackgroundUploadStatus {
    QUEUED,
    UPLOADING,
    PUBLISHING,
    SUCCEEDED,
    FAILED,
    CANCELLED
}

data class BackgroundUploadTask(
    val clientUploadId: String,
    val kind: BackgroundUploadKind,
    val mediaType: String, // PHOTO or VIDEO or SHORT_VIDEO
    val localFilePath: String,
    val originalFileName: String,
    val authorId: String,
    val authorName: String,
    val authorUsername: String,
    val authorAvatarData: String? = null,
    val caption: String = "",
    val audience: String = "PUBLIC", // PUBLIC, FRIENDS, PRIVATE, CLOSE_FRIENDS
    val communityId: String? = null,
    val communityName: String? = null,
    val tags: List<String> = emptyList(),
    val location: String? = null,
    val commentsEnabled: Boolean = true,
    val musicTrackId: String? = null,
    val musicTitle: String? = null,
    val musicArtist: String? = null,
    val musicStartSec: Int = 0,
    val musicClipDurationSec: Int = 15,
    val allowedViewerUids: List<String> = emptyList(),
    val videoDurationSec: Long = 0L,
    val status: BackgroundUploadStatus = BackgroundUploadStatus.QUEUED,
    val progress: Float = 0f,
    val statusLabel: String = "Queued for upload...",
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    fun toJson(): String = JSONObject().apply {
        put("clientUploadId", clientUploadId)
        put("kind", kind.name)
        put("mediaType", mediaType)
        put("localFilePath", localFilePath)
        put("originalFileName", originalFileName)
        put("authorId", authorId)
        put("authorName", authorName)
        put("authorUsername", authorUsername)
        put("authorAvatarData", authorAvatarData ?: JSONObject.NULL)
        put("caption", caption)
        put("audience", audience)
        put("communityId", communityId ?: JSONObject.NULL)
        put("communityName", communityName ?: JSONObject.NULL)
        put("tags", JSONArray(tags))
        put("location", location ?: JSONObject.NULL)
        put("commentsEnabled", commentsEnabled)
        put("musicTrackId", musicTrackId ?: JSONObject.NULL)
        put("musicTitle", musicTitle ?: JSONObject.NULL)
        put("musicArtist", musicArtist ?: JSONObject.NULL)
        put("musicStartSec", musicStartSec)
        put("musicClipDurationSec", musicClipDurationSec)
        put("allowedViewerUids", JSONArray(allowedViewerUids))
        put("videoDurationSec", videoDurationSec)
    }.toString()

    companion object {
        fun fromJson(raw: String): BackgroundUploadTask? = runCatching {
            val obj = JSONObject(raw)
            val tagsJson = obj.optJSONArray("tags")
            val tagsList = buildList {
                if (tagsJson != null) {
                    for (i in 0 until tagsJson.length()) {
                        val v = tagsJson.optString(i)
                        if (v.isNotBlank()) add(v)
                    }
                }
            }
            val viewersJson = obj.optJSONArray("allowedViewerUids")
            val viewersList = buildList {
                if (viewersJson != null) {
                    for (i in 0 until viewersJson.length()) {
                        val v = viewersJson.optString(i)
                        if (v.isNotBlank()) add(v)
                    }
                }
            }
            BackgroundUploadTask(
                clientUploadId = obj.getString("clientUploadId"),
                kind = BackgroundUploadKind.valueOf(obj.getString("kind")),
                mediaType = obj.getString("mediaType"),
                localFilePath = obj.getString("localFilePath"),
                originalFileName = obj.optString("originalFileName", "circle_media"),
                authorId = obj.getString("authorId"),
                authorName = obj.optString("authorName", "Member"),
                authorUsername = obj.optString("authorUsername", "member"),
                authorAvatarData = obj.optString("authorAvatarData").takeIf { it.isNotBlank() && it != "null" },
                caption = obj.optString("caption", ""),
                audience = obj.optString("audience", "PUBLIC"),
                communityId = obj.optString("communityId").takeIf { it.isNotBlank() && it != "null" },
                communityName = obj.optString("communityName").takeIf { it.isNotBlank() && it != "null" },
                tags = tagsList,
                location = obj.optString("location").takeIf { it.isNotBlank() && it != "null" },
                commentsEnabled = obj.optBoolean("commentsEnabled", true),
                musicTrackId = obj.optString("musicTrackId").takeIf { it.isNotBlank() && it != "null" },
                musicTitle = obj.optString("musicTitle").takeIf { it.isNotBlank() && it != "null" },
                musicArtist = obj.optString("musicArtist").takeIf { it.isNotBlank() && it != "null" },
                musicStartSec = obj.optInt("musicStartSec", 0),
                musicClipDurationSec = obj.optInt("musicClipDurationSec", 15),
                allowedViewerUids = viewersList,
                videoDurationSec = obj.optLong("videoDurationSec", 0L)
            )
        }.getOrNull()
    }
}

/**
 * Coordinates Instagram-style non-blocking background uploads via Android WorkManager.
 *
 * Step flow:
 * 1. User picks/captures photo or video -> local preview ONLY (no upload yet).
 * 2. User fills caption, hashtags, location, privacy, and optional music -> taps Share/Post.
 * 3. [stageAndEnqueue] persists a local copy of the selected URI inside `cacheDir/pending_uploads`,
 *    registers the task with a deterministic `clientUploadId` (preventing duplicates on retry),
 *    and dispatches [BackgroundMediaUploadWorker] to WorkManager.
 * 4. User immediately returns to Home/Profile/Messages while upload & Firestore publishing finish
 *    in the background with live in-app banner + Android status bar progress!
 */
object BackgroundUploadManager {

    private const val TAG = "CircleBgUploadMgr"
    const val KEY_TASK_JSON = "circle_upload_task_json"
    const val KEY_UPLOAD_ID = "circle_upload_id"

    private val _tasks = MutableStateFlow<List<BackgroundUploadTask>>(emptyList())
    val tasks: StateFlow<List<BackgroundUploadTask>> = _tasks.asStateFlow()

    suspend fun stageAndEnqueue(
        context: Context,
        sourceUri: Uri,
        kind: BackgroundUploadKind,
        mediaType: String,
        authorId: String,
        authorName: String,
        authorUsername: String,
        authorAvatarData: String?,
        caption: String,
        audience: String,
        communityId: String? = null,
        communityName: String? = null,
        tags: List<String> = emptyList(),
        location: String? = null,
        commentsEnabled: Boolean = true,
        musicTrackId: String? = null,
        musicTitle: String? = null,
        musicArtist: String? = null,
        musicStartSec: Int = 0,
        musicClipDurationSec: Int = 15,
        allowedViewerUids: List<String> = emptyList(),
        videoDurationSec: Long = 0L
    ): Result<BackgroundUploadTask> = withContext(Dispatchers.IO) {
        runCatching {
            val clientUploadId = "upl_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val isVideo = mediaType.equals("VIDEO", ignoreCase = true) ||
                mediaType.equals("SHORT_VIDEO", ignoreCase = true)
            val originalName = resolveDisplayName(context, sourceUri)
                ?: if (isVideo) "$clientUploadId.mp4" else "$clientUploadId.jpg"
            val ext = originalName.substringAfterLast('.', if (isVideo) "mp4" else "jpg")
                .lowercase()
                .take(6)
                .ifBlank { if (isVideo) "mp4" else "jpg" }

            val dir = File(context.cacheDir, "pending_uploads").apply { mkdirs() }
            val stagedFile = File(dir, "$clientUploadId.$ext")

            val inputStream = context.contentResolver.openInputStream(sourceUri)
                ?: throw IllegalStateException("Could not open selected media file. Please pick it again.")
            inputStream.use { input ->
                FileOutputStream(stagedFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            if (!stagedFile.exists() || stagedFile.length() == 0L) {
                throw IllegalStateException("Selected media file is empty.")
            }

            val task = BackgroundUploadTask(
                clientUploadId = clientUploadId,
                kind = kind,
                mediaType = mediaType,
                localFilePath = stagedFile.absolutePath,
                originalFileName = originalName,
                authorId = authorId,
                authorName = authorName,
                authorUsername = authorUsername,
                authorAvatarData = authorAvatarData,
                caption = caption.trim(),
                audience = audience,
                communityId = communityId,
                communityName = communityName,
                tags = tags,
                location = location?.trim()?.takeIf { it.isNotBlank() },
                commentsEnabled = commentsEnabled,
                musicTrackId = musicTrackId,
                musicTitle = musicTitle,
                musicArtist = musicArtist,
                musicStartSec = musicStartSec,
                musicClipDurationSec = musicClipDurationSec,
                allowedViewerUids = allowedViewerUids,
                videoDurationSec = videoDurationSec,
                status = BackgroundUploadStatus.QUEUED,
                progress = 0.04f,
                statusLabel = if (isVideo) "Preparing video upload..." else "Preparing photo upload..."
            )

            upsertTask(task)
            enqueueWork(context.applicationContext, task)
            task
        }
    }

    fun retryUpload(context: Context, clientUploadId: String) {
        val existing = _tasks.value.firstOrNull { it.clientUploadId == clientUploadId } ?: return
        val stagedFile = File(existing.localFilePath)
        if (!stagedFile.exists() || stagedFile.length() == 0L) {
            markTaskFailed(clientUploadId, "Original media file was cleared from cache. Please re-select it.")
            return
        }
        val reset = existing.copy(
            status = BackgroundUploadStatus.QUEUED,
            progress = 0.05f,
            statusLabel = "Retrying upload...",
            errorMessage = null
        )
        upsertTask(reset)
        enqueueWork(context.applicationContext, reset)
    }

    fun cancelUpload(context: Context, clientUploadId: String) {
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork("upload_$clientUploadId")
        }
        CircleNotificationManager.cancelUploadNotification(context.applicationContext, clientUploadId)
        val existing = _tasks.value.firstOrNull { it.clientUploadId == clientUploadId }
        if (existing != null) {
            runCatching { File(existing.localFilePath).delete() }
        }
        _tasks.update { list -> list.filterNot { it.clientUploadId == clientUploadId } }
    }

    fun dismissTask(clientUploadId: String) {
        _tasks.update { list -> list.filterNot { it.clientUploadId == clientUploadId } }
    }

    fun findTask(clientUploadId: String): BackgroundUploadTask? =
        _tasks.value.firstOrNull { it.clientUploadId == clientUploadId }

    fun updateTaskProgress(
        clientUploadId: String,
        progress: Float,
        status: BackgroundUploadStatus,
        statusLabel: String
    ) {
        _tasks.update { list ->
            list.map { item ->
                if (item.clientUploadId == clientUploadId) {
                    item.copy(
                        status = status,
                        progress = progress.coerceIn(0f, 1f),
                        statusLabel = statusLabel,
                        errorMessage = null
                    )
                } else {
                    item
                }
            }
        }
    }

    fun markTaskSucceeded(clientUploadId: String, statusLabel: String = "Shared to CIRCLE!") {
        val existing = _tasks.value.firstOrNull { it.clientUploadId == clientUploadId }
        if (existing != null) {
            runCatching { File(existing.localFilePath).delete() }
        }
        _tasks.update { list ->
            list.map { item ->
                if (item.clientUploadId == clientUploadId) {
                    item.copy(
                        status = BackgroundUploadStatus.SUCCEEDED,
                        progress = 1f,
                        statusLabel = statusLabel,
                        errorMessage = null
                    )
                } else {
                    item
                }
            }
        }
    }

    fun markTaskFailed(clientUploadId: String, errorMessage: String) {
        _tasks.update { list ->
            list.map { item ->
                if (item.clientUploadId == clientUploadId) {
                    item.copy(
                        status = BackgroundUploadStatus.FAILED,
                        statusLabel = "Upload failed",
                        errorMessage = errorMessage
                    )
                } else {
                    item
                }
            }
        }
    }

    internal fun upsertTask(task: BackgroundUploadTask) {
        _tasks.update { list ->
            val idx = list.indexOfFirst { it.clientUploadId == task.clientUploadId }
            if (idx >= 0) {
                list.toMutableList().also { it[idx] = task }
            } else {
                listOf(task) + list
            }
        }
    }

    private fun enqueueWork(context: Context, task: BackgroundUploadTask) {
        val inputData = Data.Builder()
            .putString(KEY_UPLOAD_ID, task.clientUploadId)
            .putString(KEY_TASK_JSON, task.toJson())
            .build()

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = OneTimeWorkRequestBuilder<BackgroundMediaUploadWorker>()
            .setInputData(inputData)
            .setConstraints(constraints)
            .addTag("circle_media_upload")
            .build()

        runCatching {
            WorkManager.getInstance(context)
                .enqueueUniqueWork(
                    "upload_${task.clientUploadId}",
                    ExistingWorkPolicy.REPLACE,
                    workRequest
                )
        }.onFailure { err ->
            Log.e(TAG, "Failed to enqueue WorkManager upload: ${err.message}", err)
            markTaskFailed(task.clientUploadId, err.localizedMessage ?: "Failed to schedule background upload.")
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }
}
