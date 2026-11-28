package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.UUID
import kotlin.math.min
import kotlin.math.roundToLong

data class CloudImageUploadResult(
    val downloadUrl: String,
    val fileName: String,
    val sizeKb: Long,
    val publicId: String = "",
    val resourceType: String = "image"
)

data class CloudVideoUploadResult(
    val videoDownloadUrl: String,
    val thumbnailDownloadUrl: String?,
    val durationSec: Long,
    val fileName: String,
    val sizeKb: Long,
    val publicId: String = "",
    val resourceType: String = "video"
)

data class CloudFileUploadResult(
    val downloadUrl: String,
    val fileName: String,
    val mimeType: String,
    val sizeKb: Long,
    val publicId: String = "",
    val resourceType: String = "raw"
)

private data class CloudinaryResponse(
    val secureUrl: String,
    val publicId: String,
    val resourceType: String,
    val bytes: Long,
    val durationSec: Long,
    val done: Boolean
)

private class CloudinaryHttpException(
    val httpCode: Int,
    override val message: String
) : IOException(message)

/**
 * 100% Cloud Media Uploader backed by Cloudinary Unsigned Uploads.
 * Works completely on the Firebase Spark (free) plan without Firebase Storage.
 * Uses only the public Cloud Name and unsigned Upload Preset — zero API secrets in app code.
 */
object CloudStorageUploader {

    private const val TAG = "CloudinaryUploader"

    const val CLOUDINARY_CLOUD_NAME = "zulao25y"
    const val CLOUDINARY_UPLOAD_PRESET = "circle_upload"
    const val CLOUDINARY_ASSET_FOLDER = "circle_media"

    private const val MAX_IMAGE_BYTES = 10L * 1024L * 1024L       // 10 MB (Cloudinary free image limit)
    private const val MAX_VIDEO_BYTES = 100L * 1024L * 1024L      // 100 MB (Cloudinary free video limit)
    private const val MAX_RAW_FILE_BYTES = 10L * 1024L * 1024L    // 10 MB (Cloudinary free raw file limit)

    // Videos/files above 10 MB use Cloudinary chunked upload (6 MB chunks >= 5 MB minimum)
    private const val CHUNKED_THRESHOLD_BYTES = 10L * 1024L * 1024L
    private const val CHUNK_SIZE_BYTES = 6 * 1024 * 1024
    private const val STREAM_BUFFER_SIZE = 64 * 1024

    private const val CONNECT_TIMEOUT_MS = 30_000
    private const val IMAGE_READ_TIMEOUT_MS = 60_000
    private const val LARGE_MEDIA_READ_TIMEOUT_MS = 180_000
    private const val MAX_RETRY_ATTEMPTS = 3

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
     * Uploads a compressed JPEG image from a content/file URI to Cloudinary (`image/upload`)
     * and returns its secure HTTPS URL.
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
            onProgress(0.05f)
            val resolver = context.contentResolver
            val rawName = resolveDisplayName(context, uri) ?: "photo_${System.currentTimeMillis()}.jpg"
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

            val sampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected image."))

            val scaled = scaleBitmapIfNeeded(decoded, maxDimension)
            val bytes = compressBitmapUnderLimit(scaled, jpegQuality, MAX_IMAGE_BYTES)
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()

            val fileName = "${UUID.randomUUID().toString().take(10)}_${sanitizeFileName(rawName, "jpg")}"
            val assetFolder = resolveAssetFolder(folderPath)
            val response = uploadBytesWithRetry(
                resourceType = "image",
                assetFolder = assetFolder,
                fileName = fileName,
                mimeType = "image/jpeg",
                bytes = bytes,
                readTimeoutMs = IMAGE_READ_TIMEOUT_MS,
                onProgress = onProgress
            )

            Result.success(
                CloudImageUploadResult(
                    downloadUrl = response.secureUrl,
                    fileName = rawName,
                    sizeKb = (response.bytes.coerceAtLeast(bytes.size.toLong()) / 1024L).coerceAtLeast(1L),
                    publicId = response.publicId,
                    resourceType = response.resourceType.ifBlank { "image" }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image upload failed", e)
            Result.failure(Exception("Cloud photo upload failed: ${friendlyErrorMessage(e)}"))
        }
    }

    /**
     * Uploads an in-memory Bitmap (such as AI Studio artwork or a video thumbnail) to Cloudinary (`image/upload`).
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
            onProgress(0.05f)
            val scaled = scaleBitmapIfNeeded(bitmap, maxDimension)
            val bytes = compressBitmapUnderLimit(scaled, jpegQuality, MAX_IMAGE_BYTES)
            if (scaled !== bitmap) scaled.recycle()

            val fileName = "${filePrefix}_${UUID.randomUUID().toString().take(10)}.jpg"
            val assetFolder = resolveAssetFolder(folderPath)
            val response = uploadBytesWithRetry(
                resourceType = "image",
                assetFolder = assetFolder,
                fileName = fileName,
                mimeType = "image/jpeg",
                bytes = bytes,
                readTimeoutMs = IMAGE_READ_TIMEOUT_MS,
                onProgress = onProgress
            )

            Result.success(
                CloudImageUploadResult(
                    downloadUrl = response.secureUrl,
                    fileName = fileName,
                    sizeKb = (response.bytes.coerceAtLeast(bytes.size.toLong()) / 1024L).coerceAtLeast(1L),
                    publicId = response.publicId,
                    resourceType = response.resourceType.ifBlank { "image" }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Bitmap upload failed", e)
            Result.failure(Exception("Cloud image upload failed: ${friendlyErrorMessage(e)}"))
        }
    }

    /**
     * Uploads a video (from local persisted file:// or content:// URI) to Cloudinary (`video/upload`)
     * using streaming multipart (<= 10 MB) or resumable 6 MB chunked upload (> 10 MB, up to 100 MB),
     * plus uploads its thumbnail (or derives Cloudinary's automatic video poster JPEG URL).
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
        var tempFile: File? = null
        try {
            onProgress(0.03f)
            val cleanName = resolveDisplayName(context, sourceUri) ?: fallbackFileName
            val mimeType = context.contentResolver.getType(sourceUri)
                ?.takeIf { it.startsWith("video/") }
                ?: inferVideoMimeType(cleanName)

            val uploadFile: File = resolveLocalFileOrCopyToTemp(
                context = context,
                uri = sourceUri,
                maxBytes = MAX_VIDEO_BYTES,
                limitLabel = "Video exceeds the 100 MB Cloudinary upload limit.",
                tempPrefix = "vid"
            ) { createdTemp -> tempFile = createdTemp }

            val fileSizeBytes = uploadFile.length()
            if (fileSizeBytes <= 0L) {
                return@withContext Result.failure(IllegalStateException("Video file is empty or unreadable."))
            }
            if (fileSizeBytes > MAX_VIDEO_BYTES) {
                return@withContext Result.failure(IllegalArgumentException("Video exceeds the 100 MB Cloudinary upload limit."))
            }

            val uploadFileName = "${UUID.randomUUID().toString().take(8)}_${sanitizeFileName(cleanName, "mp4")}"
            val assetFolder = resolveAssetFolder(folderPath)

            val response = if (fileSizeBytes > CHUNKED_THRESHOLD_BYTES) {
                uploadFileChunkedWithRetry(
                    file = uploadFile,
                    resourceType = "video",
                    assetFolder = assetFolder,
                    fileName = uploadFileName,
                    mimeType = mimeType,
                    onProgress = { pct -> onProgress((0.04f + pct * 0.86f).coerceIn(0.04f, 0.90f)) }
                )
            } else {
                uploadFileSingleWithRetry(
                    file = uploadFile,
                    resourceType = "video",
                    assetFolder = assetFolder,
                    fileName = uploadFileName,
                    mimeType = mimeType,
                    readTimeoutMs = LARGE_MEDIA_READ_TIMEOUT_MS,
                    onProgress = { pct -> onProgress((0.04f + pct * 0.86f).coerceIn(0.04f, 0.90f)) }
                )
            }

            if (!isCloudHttpUrl(response.secureUrl)) {
                return@withContext Result.failure(IllegalStateException("Cloudinary did not return a valid HTTPS video URL."))
            }

            onProgress(0.92f)

            // Upload extracted video thumbnail to Cloudinary image endpoint; fallback to Cloudinary auto poster URL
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
            if (thumbUrl.isNullOrBlank()) {
                thumbUrl = deriveCloudinaryVideoPosterUrl(response.secureUrl)
            }

            onProgress(1f)

            val resolvedDuration = when {
                durationSec > 0L -> durationSec
                response.durationSec > 0L -> response.durationSec
                else -> 1L
            }
            val uploadedSizeKb = (response.bytes.coerceAtLeast(fileSizeBytes) / 1024L).coerceAtLeast(1L)

            Result.success(
                CloudVideoUploadResult(
                    videoDownloadUrl = response.secureUrl,
                    thumbnailDownloadUrl = thumbUrl,
                    durationSec = resolvedDuration,
                    fileName = cleanName,
                    sizeKb = uploadedSizeKb,
                    publicId = response.publicId,
                    resourceType = response.resourceType.ifBlank { "video" }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Video upload failed", e)
            Result.failure(Exception("Cloud video upload failed: ${friendlyErrorMessage(e)}"))
        } finally {
            tempFile?.let { runCatching { it.delete() } }
        }
    }

    /**
     * Uploads any document or file attachment (PDF, DOCX, ZIP, audio, image, video, etc.)
     * to Cloudinary (`image`, `video`, or `auto` resource type) and returns its secure HTTPS URL + metadata.
     */
    suspend fun uploadFileUri(
        context: Context,
        uri: Uri,
        folderPath: String,
        onProgress: (Float) -> Unit = {}
    ): Result<CloudFileUploadResult> = withContext(Dispatchers.IO) {
        var tempFile: File? = null
        try {
            onProgress(0.04f)
            val resolver = context.contentResolver
            val fileName = resolveDisplayName(context, uri) ?: "attachment_${System.currentTimeMillis()}"
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"

            val resourceType = when {
                mimeType.startsWith("video/", ignoreCase = true) -> "video"
                mimeType.startsWith("image/", ignoreCase = true) -> "image"
                else -> "auto"
            }
            val maxAllowedBytes = if (resourceType == "video") MAX_VIDEO_BYTES else MAX_RAW_FILE_BYTES
            val limitLabel = if (resourceType == "video") {
                "Video file exceeds the 100 MB Cloudinary upload limit."
            } else {
                "File exceeds the 10 MB Cloudinary free-plan attachment limit."
            }

            val uploadFile = resolveLocalFileOrCopyToTemp(
                context = context,
                uri = uri,
                maxBytes = maxAllowedBytes,
                limitLabel = limitLabel,
                tempPrefix = "file"
            ) { createdTemp -> tempFile = createdTemp }

            val fileSizeBytes = uploadFile.length()
            if (fileSizeBytes <= 0L) {
                return@withContext Result.failure(IllegalArgumentException("Selected file is empty or unreadable."))
            }

            val ext = fileName.substringAfterLast('.', "").take(8).ifBlank { "bin" }
            val safeUploadName = "${UUID.randomUUID().toString().take(8)}_${sanitizeFileName(fileName, ext)}"
            val assetFolder = resolveAssetFolder(folderPath)

            val response = if (resourceType == "video" && fileSizeBytes > CHUNKED_THRESHOLD_BYTES) {
                uploadFileChunkedWithRetry(
                    file = uploadFile,
                    resourceType = "video",
                    assetFolder = assetFolder,
                    fileName = safeUploadName,
                    mimeType = mimeType,
                    onProgress = { pct -> onProgress((0.05f + pct * 0.93f).coerceIn(0.05f, 0.98f)) }
                )
            } else {
                uploadFileSingleWithRetry(
                    file = uploadFile,
                    resourceType = resourceType,
                    assetFolder = assetFolder,
                    fileName = safeUploadName,
                    mimeType = mimeType,
                    readTimeoutMs = LARGE_MEDIA_READ_TIMEOUT_MS,
                    onProgress = { pct -> onProgress((0.05f + pct * 0.93f).coerceIn(0.05f, 0.98f)) }
                )
            }

            if (!isCloudHttpUrl(response.secureUrl)) {
                return@withContext Result.failure(IllegalStateException("Cloudinary did not return a valid HTTPS URL."))
            }
            onProgress(1f)

            val finalKb = (response.bytes.coerceAtLeast(fileSizeBytes) / 1024L).coerceAtLeast(1L)
            Result.success(
                CloudFileUploadResult(
                    downloadUrl = response.secureUrl,
                    fileName = fileName,
                    mimeType = mimeType,
                    sizeKb = finalKb,
                    publicId = response.publicId,
                    resourceType = response.resourceType.ifBlank { resourceType }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "File upload failed", e)
            Result.failure(Exception("Cloud file upload failed: ${friendlyErrorMessage(e)}"))
        } finally {
            tempFile?.let { runCatching { it.delete() } }
        }
    }

    // -------------------------------------------------------------------------
    // CLOUDINARY MULTIPART & CHUNKED HTTP UPLOAD ENGINE
    // -------------------------------------------------------------------------

    private fun buildEndpointUrl(resourceType: String): String =
        "https://api.cloudinary.com/v1_1/$CLOUDINARY_CLOUD_NAME/$resourceType/upload"

    /**
     * Maps logical app folder paths cleanly under Cloudinary's configured `circle_media` asset folder.
     */
    private fun resolveAssetFolder(folderPath: String): String {
        val lower = folderPath.lowercase()
        val sub = when {
            lower.contains("avatar") -> "avatars"
            lower.contains("cover") -> "covers"
            lower.contains("thumb") -> "thumbs"
            lower.contains("storie") -> "stories"
            lower.contains("privatechat") -> "private_chats"
            lower.contains("communit") && lower.contains("chat") -> "community_chats"
            lower.contains("communit") -> "communities"
            lower.contains("video") -> "videos"
            lower.contains("file") -> "files"
            lower.contains("photo") -> "photos"
            else -> ""
        }
        return if (sub.isBlank()) CLOUDINARY_ASSET_FOLDER else "$CLOUDINARY_ASSET_FOLDER/$sub"
    }

    private suspend fun uploadBytesWithRetry(
        resourceType: String,
        assetFolder: String?,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        readTimeoutMs: Int,
        onProgress: (Float) -> Unit
    ): CloudinaryResponse {
        var includeFolder = !assetFolder.isNullOrBlank()
        var lastError: Exception? = null

        for (attempt in 1..MAX_RETRY_ATTEMPTS) {
            currentCoroutineContext().ensureActive()
            try {
                return executeMultipartRequest(
                    endpoint = buildEndpointUrl(resourceType),
                    assetFolder = if (includeFolder) assetFolder else null,
                    fileName = fileName,
                    mimeType = mimeType,
                    payloadLength = bytes.size.toLong(),
                    extraHeaders = emptyMap(),
                    readTimeoutMs = readTimeoutMs,
                    writePayload = { out, onBytesWritten ->
                        var offset = 0
                        while (offset < bytes.size) {
                            currentCoroutineContext().ensureActive()
                            val chunkLen = min(STREAM_BUFFER_SIZE, bytes.size - offset)
                            out.write(bytes, offset, chunkLen)
                            offset += chunkLen
                            onBytesWritten(offset.toLong())
                        }
                    },
                    onProgress = onProgress
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: CloudinaryHttpException) {
                lastError = e
                if (includeFolder && isFolderParameterRejected(e)) {
                    Log.w(TAG, "Retrying unsigned upload without explicit asset_folder (using preset default): ${e.message}")
                    includeFolder = false
                    continue
                }
                if (!isRetryableHttpStatus(e.httpCode) || attempt == MAX_RETRY_ATTEMPTS) {
                    throw e
                }
                delay(retryDelayMs(attempt))
            } catch (e: IOException) {
                lastError = e
                if (attempt == MAX_RETRY_ATTEMPTS) throw e
                delay(retryDelayMs(attempt))
            }
        }
        throw lastError ?: IOException("Upload failed after $MAX_RETRY_ATTEMPTS attempts.")
    }

    private suspend fun uploadFileSingleWithRetry(
        file: File,
        resourceType: String,
        assetFolder: String?,
        fileName: String,
        mimeType: String,
        readTimeoutMs: Int,
        onProgress: (Float) -> Unit
    ): CloudinaryResponse {
        val totalLength = file.length()
        var includeFolder = !assetFolder.isNullOrBlank()
        var lastError: Exception? = null

        for (attempt in 1..MAX_RETRY_ATTEMPTS) {
            currentCoroutineContext().ensureActive()
            try {
                return executeMultipartRequest(
                    endpoint = buildEndpointUrl(resourceType),
                    assetFolder = if (includeFolder) assetFolder else null,
                    fileName = fileName,
                    mimeType = mimeType,
                    payloadLength = totalLength,
                    extraHeaders = emptyMap(),
                    readTimeoutMs = readTimeoutMs,
                    writePayload = { out, onBytesWritten ->
                        FileInputStream(file).use { input ->
                            val buffer = ByteArray(STREAM_BUFFER_SIZE)
                            var written = 0L
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read <= 0) break
                                out.write(buffer, 0, read)
                                written += read
                                onBytesWritten(written)
                            }
                        }
                    },
                    onProgress = onProgress
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: CloudinaryHttpException) {
                lastError = e
                if (includeFolder && isFolderParameterRejected(e)) {
                    Log.w(TAG, "Retrying unsigned upload without explicit asset_folder: ${e.message}")
                    includeFolder = false
                    continue
                }
                if (!isRetryableHttpStatus(e.httpCode) || attempt == MAX_RETRY_ATTEMPTS) {
                    throw e
                }
                delay(retryDelayMs(attempt))
            } catch (e: IOException) {
                lastError = e
                if (attempt == MAX_RETRY_ATTEMPTS) throw e
                delay(retryDelayMs(attempt))
            }
        }
        throw lastError ?: IOException("File upload failed after $MAX_RETRY_ATTEMPTS attempts.")
    }

    /**
     * Cloudinary Unsigned Chunked Upload using `X-Unique-Upload-Id` and `Content-Range`.
     * Streams each 6 MB chunk directly from disk with per-chunk retry so large videos never OOM
     * and recover cleanly from mobile network hiccups.
     */
    private suspend fun uploadFileChunkedWithRetry(
        file: File,
        resourceType: String,
        assetFolder: String?,
        fileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit
    ): CloudinaryResponse {
        val totalSize = file.length()
        val uniqueUploadId = UUID.randomUUID().toString()
        val endpoint = buildEndpointUrl(resourceType)
        var includeFolder = !assetFolder.isNullOrBlank()
        var offset = 0L
        var finalResponse: CloudinaryResponse? = null

        while (offset < totalSize) {
            currentCoroutineContext().ensureActive()
            val remaining = totalSize - offset
            val chunkLength = min(CHUNK_SIZE_BYTES.toLong(), remaining)
            val chunkEnd = offset + chunkLength - 1L
            val headers = mapOf(
                "X-Unique-Upload-Id" to uniqueUploadId,
                "Content-Range" to "bytes $offset-$chunkEnd/$totalSize"
            )

            var chunkResponse: CloudinaryResponse? = null
            var chunkError: Exception? = null

            for (attempt in 1..MAX_RETRY_ATTEMPTS) {
                currentCoroutineContext().ensureActive()
                try {
                    chunkResponse = executeMultipartRequest(
                        endpoint = endpoint,
                        assetFolder = if (includeFolder) assetFolder else null,
                        fileName = fileName,
                        mimeType = mimeType,
                        payloadLength = chunkLength,
                        extraHeaders = headers,
                        readTimeoutMs = LARGE_MEDIA_READ_TIMEOUT_MS,
                        writePayload = { out, onChunkBytes ->
                            RandomAccessFile(file, "r").use { raf ->
                                raf.seek(offset)
                                val buffer = ByteArray(STREAM_BUFFER_SIZE)
                                var chunkWritten = 0L
                                while (chunkWritten < chunkLength) {
                                    currentCoroutineContext().ensureActive()
                                    val toRead = min(buffer.size.toLong(), chunkLength - chunkWritten).toInt()
                                    val read = raf.read(buffer, 0, toRead)
                                    if (read <= 0) break
                                    out.write(buffer, 0, read)
                                    chunkWritten += read
                                    onChunkBytes(chunkWritten)
                                }
                            }
                        },
                        onProgress = { chunkFraction ->
                            val overall = ((offset.toDouble() + chunkFraction * chunkLength.toDouble()) / totalSize.toDouble())
                                .toFloat()
                                .coerceIn(0f, 0.99f)
                            onProgress(overall)
                        }
                    )
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: CloudinaryHttpException) {
                    chunkError = e
                    if (includeFolder && isFolderParameterRejected(e)) {
                        Log.w(TAG, "Chunk rejected asset_folder; retrying with preset default folder: ${e.message}")
                        includeFolder = false
                        continue
                    }
                    if (!isRetryableHttpStatus(e.httpCode) || attempt == MAX_RETRY_ATTEMPTS) {
                        throw e
                    }
                    delay(retryDelayMs(attempt))
                } catch (e: IOException) {
                    chunkError = e
                    if (attempt == MAX_RETRY_ATTEMPTS) throw e
                    delay(retryDelayMs(attempt))
                }
            }

            val resp = chunkResponse ?: throw (chunkError ?: IOException("Chunk upload failed."))
            offset += chunkLength
            if (resp.secureUrl.isNotBlank()) {
                finalResponse = resp
            }
        }

        val completed = finalResponse
            ?: throw IllegalStateException("Cloudinary chunked upload completed without returning a secure_url.")
        onProgress(1f)
        return completed
    }

    private suspend fun executeMultipartRequest(
        endpoint: String,
        assetFolder: String?,
        fileName: String,
        mimeType: String,
        payloadLength: Long,
        extraHeaders: Map<String, String>,
        readTimeoutMs: Int,
        writePayload: suspend (BufferedOutputStream, (Long) -> Unit) -> Unit,
        onProgress: (Float) -> Unit
    ): CloudinaryResponse {
        val boundary = "----CircleCloudinary${UUID.randomUUID().toString().replace("-", "")}"
        val crlf = "\r\n"
        val safeName = fileName.replace("\"", "_")

        val preamble = buildString {
            append("--").append(boundary).append(crlf)
            append("Content-Disposition: form-data; name=\"upload_preset\"").append(crlf).append(crlf)
            append(CLOUDINARY_UPLOAD_PRESET).append(crlf)

            if (!assetFolder.isNullOrBlank()) {
                append("--").append(boundary).append(crlf)
                append("Content-Disposition: form-data; name=\"asset_folder\"").append(crlf).append(crlf)
                append(assetFolder).append(crlf)
            }

            append("--").append(boundary).append(crlf)
            append("Content-Disposition: form-data; name=\"file\"; filename=\"").append(safeName).append("\"").append(crlf)
            append("Content-Type: ").append(mimeType).append(crlf).append(crlf)
        }.toByteArray(Charsets.UTF_8)

        val epilogue = "$crlf--$boundary--$crlf".toByteArray(Charsets.UTF_8)
        val totalRequestBytes = preamble.size.toLong() + payloadLength + epilogue.size.toLong()

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            doInput = true
            useCaches = false
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = readTimeoutMs
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            setRequestProperty("Accept", "application/json")
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            if (totalRequestBytes > 0L) {
                setFixedLengthStreamingMode(totalRequestBytes)
            } else {
                setChunkedStreamingMode(STREAM_BUFFER_SIZE)
            }
        }

        try {
            BufferedOutputStream(conn.outputStream, STREAM_BUFFER_SIZE).use { out ->
                out.write(preamble)
                writePayload(out) { written ->
                    if (payloadLength > 0L) {
                        val frac = (written.toDouble() / payloadLength.toDouble()).toFloat().coerceIn(0f, 0.94f)
                        onProgress(frac)
                    }
                }
                out.write(epilogue)
                out.flush()
            }

            onProgress(0.96f)
            val statusCode = conn.responseCode
            val responseStream: InputStream? = if (statusCode in 200..299) conn.inputStream else conn.errorStream
            val bodyText = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (statusCode !in 200..299) {
                val parsedError = extractCloudinaryErrorMessage(bodyText, statusCode)
                throw CloudinaryHttpException(statusCode, parsedError)
            }

            val parsed = parseCloudinaryResponse(bodyText)
            onProgress(1f)
            return parsed
        } finally {
            conn.disconnect()
        }
    }

    private fun parseCloudinaryResponse(jsonText: String): CloudinaryResponse {
        val json = JSONObject(jsonText)
        val secureUrl = json.optString("secure_url", "").trim()
        val fallbackUrl = json.optString("url", "").trim()
            .let { if (it.startsWith("http://")) "https://${it.removePrefix("http://")}" else it }
        val finalUrl = secureUrl.ifBlank { fallbackUrl }
        val publicId = json.optString("public_id", "").trim()
        val resourceType = json.optString("resource_type", "").trim()
        val bytes = json.optLong("bytes", 0L)
        val durationSec = json.optDouble("duration", 0.0).takeIf { !it.isNaN() && it > 0.0 }?.roundToLong() ?: 0L
        val done = if (json.has("done")) json.optBoolean("done", true) else true
        return CloudinaryResponse(
            secureUrl = finalUrl,
            publicId = publicId,
            resourceType = resourceType,
            bytes = bytes,
            durationSec = durationSec,
            done = done
        )
    }

    private fun extractCloudinaryErrorMessage(bodyText: String, statusCode: Int): String {
        val fromJson = runCatching {
            val root = JSONObject(bodyText)
            root.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: root.optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()
        return fromJson ?: "Cloudinary upload rejected (HTTP $statusCode)."
    }

    private fun isFolderParameterRejected(e: CloudinaryHttpException): Boolean {
        if (e.httpCode != 400) return false
        val lower = e.message.lowercase()
        return lower.contains("asset_folder") ||
            lower.contains("folder") ||
            lower.contains("not allowed") ||
            lower.contains("fixed folder")
    }

    private fun isRetryableHttpStatus(code: Int): Boolean =
        code == 408 || code == 429 || code in 500..599

    private fun retryDelayMs(attempt: Int): Long = when (attempt) {
        1 -> 1200L
        else -> 2800L
    }

    private fun friendlyErrorMessage(e: Exception): String = when (e) {
        is SocketTimeoutException -> "Upload timed out. Check your connection and tap Retry."
        is CloudinaryHttpException -> e.message
        is IllegalArgumentException -> e.message ?: "Invalid media file."
        is IllegalStateException -> e.message ?: "Unable to read media file."
        else -> e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Check your internet connection and try again."
    }

    /**
     * Derives a fast JPEG poster image URL directly from a Cloudinary video delivery URL
     * as a fallback if local thumbnail extraction/upload fails.
     */
    private fun deriveCloudinaryVideoPosterUrl(videoUrl: String): String? {
        if (!videoUrl.contains("res.cloudinary.com", ignoreCase = true)) return null
        val marker = "/video/upload/"
        val idx = videoUrl.indexOf(marker)
        if (idx < 0) return null
        val before = videoUrl.substring(0, idx + marker.length)
        val after = videoUrl.substring(idx + marker.length).substringBefore('?')
        val lastDot = after.lastIndexOf('.')
        val jpgPath = if (lastDot > after.lastIndexOf('/')) {
            after.substring(0, lastDot) + ".jpg"
        } else {
            "$after.jpg"
        }
        return "${before}so_0,f_jpg,q_auto/$jpgPath"
    }

    // -------------------------------------------------------------------------
    // LOCAL FILE & BITMAP HELPERS
    // -------------------------------------------------------------------------

    private fun resolveLocalFileOrCopyToTemp(
        context: Context,
        uri: Uri,
        maxBytes: Long,
        limitLabel: String,
        tempPrefix: String,
        onTempCreated: (File) -> Unit
    ): File {
        if (uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank()) {
            val direct = File(uri.path!!)
            if (direct.exists() && direct.canRead() && direct.length() > 0L) {
                if (direct.length() > maxBytes) {
                    throw IllegalArgumentException(limitLabel)
                }
                return direct
            }
        }

        val declaredSize = resolveUriSizeBytes(context, uri)
        if (declaredSize > maxBytes) {
            throw IllegalArgumentException(limitLabel)
        }

        val cacheDir = File(context.cacheDir, "cloudinary_tmp").apply { if (!exists()) mkdirs() }
        val tmp = File(cacheDir, "${tempPrefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.tmp")
        onTempCreated(tmp)

        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Unable to read selected file.")

        input.use { src ->
            FileOutputStream(tmp).use { dst ->
                val buffer = ByteArray(STREAM_BUFFER_SIZE)
                var copied = 0L
                while (true) {
                    val read = src.read(buffer)
                    if (read <= 0) break
                    copied += read
                    if (copied > maxBytes) {
                        throw IllegalArgumentException(limitLabel)
                    }
                    dst.write(buffer, 0, read)
                }
                dst.flush()
            }
        }
        return tmp
    }

    private fun compressBitmapUnderLimit(bitmap: Bitmap, startQuality: Int, maxBytes: Long): ByteArray {
        var quality = startQuality.coerceIn(40, 95)
        var bytes: ByteArray
        do {
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            bytes = baos.toByteArray()
            quality -= 10
        } while (bytes.size > maxBytes && quality >= 35)
        if (bytes.size > maxBytes) {
            throw IllegalArgumentException("Image exceeds the 10 MB Cloudinary upload limit.")
        }
        return bytes
    }

    private fun inferVideoMimeType(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
        "webm" -> "video/webm"
        "mov" -> "video/quicktime"
        "mkv" -> "video/x-matroska"
        "3gp" -> "video/3gpp"
        else -> "video/mp4"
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
