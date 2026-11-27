package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.google.firebase.Firebase
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

data class CloudImageUploadResult(
    val downloadUrl: String,
    val fileName: String,
    val sizeKb: Long
)

data class CloudVideoUploadResult(
    val videoDownloadUrl: String,
    val thumbnailDownloadUrl: String?,
    val durationSec: Long,
    val fileName: String,
    val sizeKb: Long
)

data class CloudFileUploadResult(
    val downloadUrl: String,
    val fileName: String,
    val mimeType: String,
    val sizeKb: Long
)

/**
 * 100% Cloud Media Uploader backed by Firebase Storage.
 * Guarantees every photo, video, story, thumbnail, and file attachment saved to Firestore
 * uses a public HTTPS Firebase Storage download URL (never local file:// or content:// URIs).
 */
object CloudStorageUploader {

    private const val MAX_VIDEO_BYTES = 100L * 1024L * 1024L // 100 MB
    private const val MAX_FILE_BYTES = 35L * 1024L * 1024L   // 35 MB

    fun isCloudHttpUrl(url: String?): Boolean {
        val trimmed = url?.trim().orEmpty()
        if (trimmed.isBlank()) return false
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        return (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
    }

    /**
     * Ensures no local file:// or content:// URI is ever written into Firestore.
     */
    fun sanitizeCloudUrlOrNull(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        return if (isCloudHttpUrl(trimmed)) trimmed else null
    }

    /**
     * Uploads a compressed JPEG image from a content/file URI to Firebase Storage and returns its HTTPS download URL.
     */
    suspend fun uploadImageUri(
        context: Context,
        uri: Uri,
        folderPath: String,
        maxDimension: Int = 1440,
        jpegQuality: Int = 84,
        onProgress: (Float) -> Unit = {}
    ): Result<CloudImageUploadResult> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val rawName = resolveDisplayName(context, uri) ?: "photo_${System.currentTimeMillis()}.jpg"
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

            val sampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected image."))

            val scaled = scaleBitmapIfNeeded(decoded, maxDimension)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality, baos)
            val bytes = baos.toByteArray()
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()

            val fileName = "${UUID.randomUUID().toString().take(10)}_${sanitizeFileName(rawName, "jpg")}"
            val downloadUrl = uploadBytes(
                folderPath = folderPath,
                fileName = fileName,
                bytes = bytes,
                contentType = "image/jpeg",
                onProgress = onProgress
            )
            Result.success(
                CloudImageUploadResult(
                    downloadUrl = downloadUrl,
                    fileName = rawName,
                    sizeKb = (bytes.size / 1024L).coerceAtLeast(1L)
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception("Cloud photo upload failed: ${e.localizedMessage ?: "Check network connection."}"))
        }
    }

    /**
     * Uploads an in-memory Bitmap (such as AI Studio artwork or a video thumbnail) to Firebase Storage.
     */
    suspend fun uploadBitmap(
        bitmap: Bitmap,
        folderPath: String,
        filePrefix: String = "img",
        maxDimension: Int = 1440,
        jpegQuality: Int = 85,
        onProgress: (Float) -> Unit = {}
    ): Result<CloudImageUploadResult> = withContext(Dispatchers.IO) {
        try {
            val scaled = scaleBitmapIfNeeded(bitmap, maxDimension)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality, baos)
            val bytes = baos.toByteArray()
            if (scaled !== bitmap) scaled.recycle()

            val fileName = "${filePrefix}_${UUID.randomUUID().toString().take(10)}.jpg"
            val downloadUrl = uploadBytes(
                folderPath = folderPath,
                fileName = fileName,
                bytes = bytes,
                contentType = "image/jpeg",
                onProgress = onProgress
            )
            Result.success(
                CloudImageUploadResult(
                    downloadUrl = downloadUrl,
                    fileName = fileName,
                    sizeKb = (bytes.size / 1024L).coerceAtLeast(1L)
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception("Cloud image upload failed: ${e.localizedMessage ?: "Check network connection."}"))
        }
    }

    /**
     * Uploads a video (from local persisted file:// or content:// URI) plus its extracted thumbnail
     * to Firebase Storage, returning public HTTPS download URLs playable across all devices.
     */
    suspend fun uploadVideoUri(
        context: Context,
        sourceUri: Uri,
        folderPath: String,
        durationSec: Long = 0L,
        thumbnailBase64: String? = null,
        fallbackFileName: String = "video.mp4",
        onProgress: (Float) -> Unit = {}
    ): Result<CloudVideoUploadResult> = withContext(Dispatchers.IO) {
        try {
            val cleanName = resolveDisplayName(context, sourceUri) ?: fallbackFileName
            val mimeType = context.contentResolver.getType(sourceUri)?.takeIf { it.startsWith("video/") }
                ?: "video/mp4"

            // Resolve byte size & validate limit
            val sizeBytes = resolveUriSizeBytes(context, sourceUri)
            if (sizeBytes > MAX_VIDEO_BYTES) {
                return@withContext Result.failure(IllegalArgumentException("Video exceeds the 100 MB cloud upload limit."))
            }

            val storageRef = Firebase.storage.reference
                .child(folderPath.trim('/'))
                .child("${UUID.randomUUID().toString().take(10)}_${sanitizeFileName(cleanName, "mp4")}")

            val metadata = StorageMetadata.Builder()
                .setContentType(mimeType)
                .build()

            val uploadTask = if (sourceUri.scheme.equals("file", ignoreCase = true) && !sourceUri.path.isNullOrBlank()) {
                val file = File(sourceUri.path!!)
                if (!file.exists() || !file.canRead()) {
                    return@withContext Result.failure(IllegalStateException("Video file could not be read for upload."))
                }
                storageRef.putFile(Uri.fromFile(file), metadata)
            } else {
                // Stream directly from content resolver (or fallback putFile)
                val stream = context.contentResolver.openInputStream(sourceUri)
                if (stream != null) {
                    storageRef.putStream(stream, metadata)
                } else {
                    storageRef.putFile(sourceUri, metadata)
                }
            }

            uploadTask.addOnProgressListener { snap ->
                val total = snap.totalByteCount
                if (total > 0L) {
                    val pct = (snap.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 0.92f)
                    onProgress(pct)
                }
            }

            val snapshot = uploadTask.await()
            val videoUrl = storageRef.downloadUrl.await().toString()
            if (!isCloudHttpUrl(videoUrl)) {
                return@withContext Result.failure(IllegalStateException("Cloud Storage did not return a valid HTTPS URL."))
            }

            // Upload thumbnail to Storage as well so it is served via HTTPS cleanly
            var thumbUrl: String? = null
            if (!thumbnailBase64.isNullOrBlank()) {
                val thumbBmp = MediaUtils.decodeBase64Bitmap(thumbnailBase64)
                if (thumbBmp != null) {
                    thumbUrl = uploadBitmap(
                        bitmap = thumbBmp,
                        folderPath = "$folderPath/thumbs",
                        filePrefix = "thumb",
                        maxDimension = 720,
                        jpegQuality = 78
                    ).getOrNull()?.downloadUrl
                }
            }
            onProgress(1f)

            val uploadedSizeKb = (snapshot.totalByteCount.coerceAtLeast(sizeBytes) / 1024L).coerceAtLeast(1L)
            Result.success(
                CloudVideoUploadResult(
                    videoDownloadUrl = videoUrl,
                    thumbnailDownloadUrl = thumbUrl,
                    durationSec = durationSec,
                    fileName = cleanName,
                    sizeKb = uploadedSizeKb
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception("Cloud video upload failed: ${e.localizedMessage ?: "Check network connection."}"))
        }
    }

    /**
     * Uploads any document or file attachment (PDF, DOCX, ZIP, audio, etc.) to Firebase Storage
     * and returns its HTTPS download URL + metadata.
     */
    suspend fun uploadFileUri(
        context: Context,
        uri: Uri,
        folderPath: String,
        onProgress: (Float) -> Unit = {}
    ): Result<CloudFileUploadResult> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val fileName = resolveDisplayName(context, uri) ?: "attachment_${System.currentTimeMillis()}"
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            val sizeBytes = resolveUriSizeBytes(context, uri)
            if (sizeBytes > MAX_FILE_BYTES) {
                return@withContext Result.failure(IllegalArgumentException("File exceeds the 35 MB cloud sharing limit."))
            }

            val ext = fileName.substringAfterLast('.', "").take(8).ifBlank { "bin" }
            val storageRef = Firebase.storage.reference
                .child(folderPath.trim('/'))
                .child("${UUID.randomUUID().toString().take(10)}_${sanitizeFileName(fileName, ext)}")

            val metadata = StorageMetadata.Builder()
                .setContentType(mimeType)
                .build()

            val stream = resolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected file."))

            val uploadTask = storageRef.putStream(stream, metadata)
            uploadTask.addOnProgressListener { snap ->
                val total = snap.totalByteCount
                if (total > 0L) {
                    onProgress((snap.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 0.98f))
                }
            }

            val snapshot = uploadTask.await()
            val downloadUrl = storageRef.downloadUrl.await().toString()
            if (!isCloudHttpUrl(downloadUrl)) {
                return@withContext Result.failure(IllegalStateException("Cloud Storage did not return a valid HTTPS URL."))
            }
            onProgress(1f)

            val finalKb = (snapshot.totalByteCount.coerceAtLeast(sizeBytes) / 1024L).coerceAtLeast(1L)
            Result.success(
                CloudFileUploadResult(
                    downloadUrl = downloadUrl,
                    fileName = fileName,
                    mimeType = mimeType,
                    sizeKb = finalKb
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception("Cloud file upload failed: ${e.localizedMessage ?: "Check network connection."}"))
        }
    }

    private suspend fun uploadBytes(
        folderPath: String,
        fileName: String,
        bytes: ByteArray,
        contentType: String,
        onProgress: (Float) -> Unit
    ): String {
        val ref = Firebase.storage.reference
            .child(folderPath.trim('/'))
            .child(fileName)
        val metadata = StorageMetadata.Builder()
            .setContentType(contentType)
            .build()
        val task = ref.putBytes(bytes, metadata)
        task.addOnProgressListener { snap ->
            val total = snap.totalByteCount
            if (total > 0L) {
                onProgress((snap.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 0.98f))
            }
        }
        task.await()
        val url = ref.downloadUrl.await().toString()
        onProgress(1f)
        if (!isCloudHttpUrl(url)) {
            throw IllegalStateException("Firebase Storage did not return a valid HTTPS URL.")
        }
        return url
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            return uri.path?.let { File(it).name }
        }
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() } else null
            }
        }.getOrNull()
    }

    private fun resolveUriSizeBytes(context: Context, uri: Uri): Long {
        if (uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank()) {
            return runCatching { File(uri.path!!).length() }.getOrDefault(0L)
        }
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            } ?: 0L
        }.getOrDefault(0L)
    }

    private fun sanitizeFileName(raw: String, defaultExt: String): String {
        val clean = raw.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(48)
        return if (clean.contains('.')) clean else "${clean.ifBlank { "media" }}.$defaultExt"
    }

    private fun computeSampleSize(w: Int, h: Int, req: Int): Int {
        if (w <= 0 || h <= 0) return 1
        var s = 1
        while (w / s > req * 2 || h / s > req * 2) s *= 2
        return s
    }

    private fun scaleBitmapIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bmp.width, bmp.height)
        if (maxSide <= maxDim) return bmp
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        return Bitmap.createScaledBitmap(
            bmp,
            (bmp.width * ratio).toInt().coerceAtLeast(1),
            (bmp.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
