package com.example.core

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.Date

/**
 * WorkManager CoroutineWorker that executes Instagram-style background media uploads:
 * 1. Uploads staged local photo/video to Cloudinary unsigned preset (`circle_upload`).
 * 2. Streams real-time progress to [BackgroundUploadManager] (in-app top banner) AND Android Notification Bar.
 * 3. Automatically publishes the Social Post, Community Post, or Story to Firestore using
 *    deterministic document ID = `clientUploadId` so retries NEVER create duplicates.
 */
class BackgroundMediaUploadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val rawJson = inputData.getString(BackgroundUploadManager.KEY_TASK_JSON)
        val uploadId = inputData.getString(BackgroundUploadManager.KEY_UPLOAD_ID)
        val task = BackgroundUploadManager.findTask(uploadId.orEmpty())
            ?: rawJson?.let { BackgroundUploadTask.fromJson(it) }
            ?: return Result.failure()

        BackgroundUploadManager.upsertTask(task)

        val localFile = File(task.localFilePath)
        if (!localFile.exists() || localFile.length() == 0L) {
            val errMsg = "Staged media file is missing. Please select the media again."
            BackgroundUploadManager.markTaskFailed(task.clientUploadId, errMsg)
            CircleNotificationManager.showUploadProgressNotification(
                context = applicationContext,
                uploadId = task.clientUploadId,
                title = "CIRCLE Upload Failed",
                status = errMsg,
                progressPercent = 0,
                ongoing = false
            )
            return Result.failure()
        }

        val isVideo = task.mediaType.equals("VIDEO", ignoreCase = true) ||
            task.mediaType.equals("SHORT_VIDEO", ignoreCase = true)
        val notifTitle = when (task.kind) {
            BackgroundUploadKind.STORY -> "Sharing Story to CIRCLE"
            BackgroundUploadKind.COMMUNITY_POST -> "Posting to ${task.communityName ?: "Community"}"
            BackgroundUploadKind.SOCIAL_POST -> if (isVideo) "Uploading Reel / Video" else "Sharing Photo Post"
        }

        try {
            BackgroundUploadManager.updateTaskProgress(
                clientUploadId = task.clientUploadId,
                progress = 0.08f,
                status = BackgroundUploadStatus.UPLOADING,
                statusLabel = if (isVideo) "Uploading video to cloud..." else "Uploading photo to cloud..."
            )
            CircleNotificationManager.showUploadProgressNotification(
                context = applicationContext,
                uploadId = task.clientUploadId,
                title = notifTitle,
                status = "Uploading media...",
                progressPercent = 10,
                ongoing = true
            )

            val fileUri = Uri.fromFile(localFile)
            val folderPath = when (task.kind) {
                BackgroundUploadKind.STORY -> "stories/${task.authorId}"
                BackgroundUploadKind.COMMUNITY_POST -> "communities/${task.communityId ?: "general"}/posts"
                BackgroundUploadKind.SOCIAL_POST -> "social/${task.authorId}/posts"
            }

            var lastNotifPct = 10
            val uploadedMedia: UploadedMediaPayload = if (isVideo) {
                val vidRes = CloudStorageUploader.uploadVideoUri(
                    context = applicationContext,
                    sourceUri = fileUri,
                    folderPath = folderPath,
                    durationSec = task.videoDurationSec,
                    onProgress = { p ->
                        val mapped = (0.08f + p * 0.80f).coerceIn(0.08f, 0.90f)
                        val pct = (mapped * 100).toInt()
                        BackgroundUploadManager.updateTaskProgress(
                            clientUploadId = task.clientUploadId,
                            progress = mapped,
                            status = BackgroundUploadStatus.UPLOADING,
                            statusLabel = "Uploading video... $pct%"
                        )
                        if (pct - lastNotifPct >= 10 || pct >= 85) {
                            lastNotifPct = pct
                            CircleNotificationManager.showUploadProgressNotification(
                                context = applicationContext,
                                uploadId = task.clientUploadId,
                                title = notifTitle,
                                status = "Uploading video... $pct%",
                                progressPercent = pct,
                                ongoing = true
                            )
                        }
                    }
                ).getOrElse { err ->
                    throw IllegalStateException(err.localizedMessage ?: "Cloud video upload failed.")
                }
                UploadedMediaPayload(
                    downloadUrl = vidRes.videoDownloadUrl,
                    thumbnailUrl = vidRes.thumbnailDownloadUrl,
                    fileName = vidRes.fileName,
                    sizeKb = vidRes.sizeKb,
                    durationSec = vidRes.durationSec
                )
            } else {
                val imgRes = CloudStorageUploader.uploadImageUri(
                    context = applicationContext,
                    uri = fileUri,
                    folderPath = folderPath,
                    maxDimension = if (task.kind == BackgroundUploadKind.STORY) 1280 else 1600,
                    onProgress = { p ->
                        val mapped = (0.08f + p * 0.80f).coerceIn(0.08f, 0.90f)
                        val pct = (mapped * 100).toInt()
                        BackgroundUploadManager.updateTaskProgress(
                            clientUploadId = task.clientUploadId,
                            progress = mapped,
                            status = BackgroundUploadStatus.UPLOADING,
                            statusLabel = "Uploading photo... $pct%"
                        )
                        if (pct - lastNotifPct >= 15 || pct >= 85) {
                            lastNotifPct = pct
                            CircleNotificationManager.showUploadProgressNotification(
                                context = applicationContext,
                                uploadId = task.clientUploadId,
                                title = notifTitle,
                                status = "Uploading photo... $pct%",
                                progressPercent = pct,
                                ongoing = true
                            )
                        }
                    }
                ).getOrElse { err ->
                    throw IllegalStateException(err.localizedMessage ?: "Cloud photo upload failed.")
                }
                UploadedMediaPayload(
                    downloadUrl = imgRes.downloadUrl,
                    thumbnailUrl = null,
                    fileName = imgRes.fileName,
                    sizeKb = imgRes.sizeKb,
                    durationSec = 0L
                )
            }

            BackgroundUploadManager.updateTaskProgress(
                clientUploadId = task.clientUploadId,
                progress = 0.92f,
                status = BackgroundUploadStatus.PUBLISHING,
                statusLabel = "Publishing to CIRCLE..."
            )
            CircleNotificationManager.showUploadProgressNotification(
                context = applicationContext,
                uploadId = task.clientUploadId,
                title = notifTitle,
                status = "Finalizing post...",
                progressPercent = 94,
                ongoing = true
            )

            publishToFirestore(task, uploadedMedia, isVideo)

            val doneMsg = when (task.kind) {
                BackgroundUploadKind.STORY -> "Story is live!"
                BackgroundUploadKind.COMMUNITY_POST -> "Posted to ${task.communityName ?: "Community"}!"
                BackgroundUploadKind.SOCIAL_POST -> if (isVideo) "Reel published!" else "Post shared!"
            }
            BackgroundUploadManager.markTaskSucceeded(task.clientUploadId, doneMsg)
            CircleNotificationManager.showUploadProgressNotification(
                context = applicationContext,
                uploadId = task.clientUploadId,
                title = "CIRCLE",
                status = doneMsg,
                progressPercent = 100,
                ongoing = false
            )
            return Result.success()
        } catch (e: CancellationException) {
            CircleNotificationManager.cancelUploadNotification(applicationContext, task.clientUploadId)
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Background upload failed for ${task.clientUploadId}", e)
            val errMsg = e.localizedMessage ?: "Upload failed. Check your internet and tap Retry."
            BackgroundUploadManager.markTaskFailed(task.clientUploadId, errMsg)
            CircleNotificationManager.showUploadProgressNotification(
                context = applicationContext,
                uploadId = task.clientUploadId,
                title = "Upload Failed",
                status = errMsg,
                progressPercent = 0,
                ongoing = false
            )
            return Result.failure()
        }
    }

    private data class UploadedMediaPayload(
        val downloadUrl: String,
        val thumbnailUrl: String?,
        val fileName: String,
        val sizeKb: Long,
        val durationSec: Long
    )

    private suspend fun publishToFirestore(
        task: BackgroundUploadTask,
        uploaded: UploadedMediaPayload,
        isVideo: Boolean
    ) {
        if (!FirebaseInitHelper.ensureInitialized(applicationContext)) {
            throw IllegalStateException("Firebase is not initialized.")
        }
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: throw IllegalStateException("Please sign in to publish.")
        val databaseId = applicationContext.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), databaseId)

        val safeTags = task.tags.map { it.trim().removePrefix("#").lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(15)
        val resolvedDurationSec = uploaded.durationSec.takeIf { it > 0L } ?: task.videoDurationSec.coerceAtLeast(0L)

        when (task.kind) {
            BackgroundUploadKind.STORY -> {
                val expiry = Timestamp(Date(System.currentTimeMillis() + 86_400_000L))
                val storyDoc = hashMapOf<String, Any?>(
                    "authorId" to uid,
                    "authorName" to task.authorName,
                    "authorAvatarData" to task.authorAvatarData,
                    "mediaData" to if (isVideo) uploaded.thumbnailUrl else uploaded.downloadUrl,
                    "videoUrl" to if (isVideo) uploaded.downloadUrl else null,
                    "mediaType" to if (isVideo) "VIDEO" else "PHOTO",
                    "caption" to task.caption.take(300),
                    "audience" to task.audience,
                    "allowedViewerUids" to if (task.audience == "CLOSE_FRIENDS") task.allowedViewerUids else emptyList<String>(),
                    "viewerUids" to emptyList<String>(),
                    "viewerNames" to emptyMap<String, String>(),
                    "reactions" to emptyMap<String, String>(),
                    "reactionNames" to emptyMap<String, String>(),
                    "musicTrackId" to task.musicTrackId,
                    "musicTitle" to task.musicTitle,
                    "musicArtist" to task.musicArtist,
                    "musicStartSec" to task.musicStartSec,
                    "musicClipDurationSec" to task.musicClipDurationSec,
                    "clientUploadId" to task.clientUploadId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "expiresAt" to expiry
                )
                // Deterministic ID guarantees idempotency across retries
                db.collection("stories").document(task.clientUploadId).set(storyDoc).await()
            }

            BackgroundUploadKind.SOCIAL_POST -> {
                val resolvedPostType = when {
                    task.mediaType.equals("SHORT_VIDEO", ignoreCase = true) -> "SHORT_VIDEO"
                    isVideo -> "VIDEO"
                    else -> "PHOTO"
                }
                val postDoc = hashMapOf<String, Any?>(
                    "authorId" to uid,
                    "authorName" to task.authorName,
                    "authorUsername" to task.authorUsername,
                    "authorAvatarData" to task.authorAvatarData,
                    "caption" to task.caption.take(3000),
                    "postType" to resolvedPostType,
                    "audience" to task.audience,
                    "mediaData" to if (isVideo) uploaded.thumbnailUrl else uploaded.downloadUrl,
                    "videoUrl" to if (isVideo) uploaded.downloadUrl else null,
                    "videoDurationSec" to resolvedDurationSec,
                    "fileUrl" to null,
                    "mediaFileName" to uploaded.fileName.take(120),
                    "mediaSizeKb" to uploaded.sizeKb.coerceAtLeast(0L),
                    "tags" to safeTags,
                    "location" to task.location?.take(120),
                    "commentsEnabled" to task.commentsEnabled,
                    "pollQuestion" to null,
                    "pollOptions" to emptyList<String>(),
                    "pollVotes" to emptyMap<String, Long>(),
                    "likedByUids" to emptyList<String>(),
                    "likeCount" to 0L,
                    "commentCount" to 0L,
                    "shareCount" to 0L,
                    "viewCount" to 0L,
                    "edited" to false,
                    "musicTrackId" to task.musicTrackId,
                    "musicTitle" to task.musicTitle,
                    "musicArtist" to task.musicArtist,
                    "musicStartSec" to task.musicStartSec,
                    "musicClipDurationSec" to task.musicClipDurationSec,
                    "clientUploadId" to task.clientUploadId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val postRef = db.collection("socialPosts").document(task.clientUploadId)
                val alreadyExists = runCatching { postRef.get().await().exists() }.getOrDefault(false)
                postRef.set(postDoc).await()
                if (!alreadyExists) {
                    val userUpdates = hashMapOf<String, Any>(
                        "postsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (isVideo) {
                        userUpdates["videosCount"] = FieldValue.increment(1L)
                    }
                    runCatching { db.collection("users").document(uid).update(userUpdates).await() }
                }
            }

            BackgroundUploadKind.COMMUNITY_POST -> {
                val commId = task.communityId
                    ?: throw IllegalStateException("Community target missing.")
                val postDoc = hashMapOf<String, Any?>(
                    "communityId" to commId,
                    "communityName" to (task.communityName ?: "Community"),
                    "authorId" to uid,
                    "authorName" to task.authorName,
                    "authorUsername" to task.authorUsername,
                    "authorAvatarData" to task.authorAvatarData,
                    "caption" to task.caption.take(3000),
                    "postType" to if (isVideo) "VIDEO" else "PHOTO",
                    "mediaData" to if (isVideo) uploaded.thumbnailUrl else uploaded.downloadUrl,
                    "videoUrl" to if (isVideo) uploaded.downloadUrl else null,
                    "videoDurationSec" to resolvedDurationSec,
                    "fileUrl" to null,
                    "mediaFileName" to uploaded.fileName.take(120),
                    "mediaSizeKb" to uploaded.sizeKb.coerceAtLeast(0L),
                    "mediaAspectRatio" to null,
                    "tags" to safeTags,
                    "location" to task.location?.take(120),
                    "commentsEnabled" to task.commentsEnabled,
                    "pollQuestion" to null,
                    "pollOptions" to emptyList<String>(),
                    "pollVotes" to emptyMap<String, Long>(),
                    "pinned" to false,
                    "edited" to false,
                    "likedByUids" to emptyList<String>(),
                    "likeCount" to 0L,
                    "commentCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val postRef = db.collection("communities").document(commId)
                    .collection("posts").document(task.clientUploadId)
                val alreadyExists = runCatching { postRef.get().await().exists() }.getOrDefault(false)
                postRef.set(postDoc).await()
                if (!alreadyExists) {
                    runCatching {
                        db.collection("communities").document(commId)
                            .update("postCount", FieldValue.increment(1L)).await()
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "CircleBgUploadWorker"
    }
}
