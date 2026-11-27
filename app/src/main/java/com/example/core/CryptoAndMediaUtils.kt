package com.example.core

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

object CryptoUtils {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun generateInviteCode(): String {
        return "CIR-${randomBlock(4)}-${randomBlock(4)}"
    }

    fun generatePasscode(): String {
        return "${randomBlock(4)}-${randomBlock(4)}"
    }

    fun hashInviteCode(rawInput: String): String {
        val code = extractInviteCodeFromInput(rawInput).uppercase()
        return sha256Hex("INVITE:$code")
    }

    fun hashPasscode(rawPasscode: String): String {
        val normalized = rawPasscode.trim().uppercase().replace(" ", "")
        return sha256Hex("PASSCODE:$normalized")
    }

    fun buildInviteLink(inviteCode: String): String = "https://circle.app/invite/${inviteCode.trim().uppercase()}"

    fun extractInviteCodeFromInput(rawInput: String): String {
        val trimmed = rawInput.trim()
        val marker = "/invite/"
        val idx = trimmed.indexOf(marker, ignoreCase = true)
        return if (idx >= 0) {
            trimmed.substring(idx + marker.length).trim('/').substringBefore('?').trim()
        } else {
            trimmed
        }
    }

    private fun randomBlock(length: Int): String {
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(ALPHABET[secureRandom.nextInt(ALPHABET.length)])
        }
        return sb.toString()
    }
}

data class CompressedMediaResult(
    val base64: String,
    val sizeKb: Int
)

data class VideoValidationResult(
    val uriString: String,
    val thumbnailBase64: String?,
    val durationSec: Long,
    val sizeKb: Long,
    val fileName: String
)

object MediaUtils {

    suspend fun compressUriToBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = 960,
        maxChars: Int = 300_000
    ): CompressedMediaResult? = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri) ?: return@withContext null
            val original = stream.use { BitmapFactory.decodeStream(it) } ?: return@withContext null
            compressBitmapToBase64(original, maxDimension, maxChars)
        } catch (_: Exception) {
            null
        }
    }

    private const val PERSISTENT_VIDEO_DIR = "circle_videos"

    private fun getPersistentVideosDir(context: Context): File {
        val dir = File(context.filesDir, PERSISTENT_VIDEO_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun resolveVideoExtension(context: Context, uri: Uri, displayName: String): String {
        val fromName = displayName.substringAfterLast('.', "").lowercase()
            .takeIf { it in setOf("mp4", "m4v", "webm", "mov", "mkv", "3gp") }
        if (fromName != null) return fromName
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
        return when {
            mime.contains("webm") -> "webm"
            mime.contains("quicktime") -> "mov"
            mime.contains("3gpp") -> "3gp"
            mime.contains("x-matroska") -> "mkv"
            else -> "mp4"
        }
    }

    private fun persistPickedVideoToInternalStorage(
        context: Context,
        uri: Uri,
        displayName: String,
        maxSizeBytes: Long
    ): File {
        val videosDir = getPersistentVideosDir(context)

        // If already a readable file inside our persistent directory, reuse it directly.
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val existingPath = uri.path
            if (!existingPath.isNullOrBlank()) {
                val existingFile = File(existingPath)
                if (existingFile.exists() && existingFile.canRead() && existingFile.length() > 0L) {
                    val canonicalDir = runCatching { videosDir.canonicalPath }.getOrNull()
                    val canonicalFile = runCatching { existingFile.canonicalPath }.getOrNull()
                    if (canonicalDir != null && canonicalFile != null && canonicalFile.startsWith(canonicalDir)) {
                        return existingFile
                    }
                }
            }
        }

        val ext = resolveVideoExtension(context, uri, displayName)
        val destFile = File(videosDir, "vid_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext")

        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Unable to read selected video stream.")
            input.use { src ->
                FileOutputStream(destFile).use { dst ->
                    val buffer = ByteArray(64 * 1024)
                    var totalCopied = 0L
                    while (true) {
                        val read = src.read(buffer)
                        if (read <= 0) break
                        totalCopied += read
                        if (totalCopied > maxSizeBytes) {
                            throw IllegalArgumentException("Video exceeds ${maxSizeBytes / (1024L * 1024L)}MB limit.")
                        }
                        dst.write(buffer, 0, read)
                    }
                    dst.flush()
                }
            }
            if (!destFile.exists() || destFile.length() <= 0L) {
                throw IllegalStateException("Saved video file is empty.")
            }
            return destFile
        } catch (e: Exception) {
            runCatching { destFile.delete() }
            throw e
        }
    }

    suspend fun validateAndExtractVideoMeta(
        context: Context,
        uri: Uri,
        maxDurationSec: Long = 180L,
        maxSizeMb: Long = 100L
    ): Result<VideoValidationResult> = withContext(Dispatchers.IO) {
        var persistedFile: File? = null
        var createdNewFile = false
        try {
            var fileName = "circle_video.mp4"
            var fileSizeBytes = 0L
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                        if (sizeIdx >= 0) fileSizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
            val maxSizeBytes = maxSizeMb * 1024L * 1024L
            if (fileSizeBytes > maxSizeBytes) {
                return@withContext Result.failure(IllegalArgumentException("Video exceeds ${maxSizeMb}MB limit."))
            }

            // Copy picked content:// video immediately into persistent app-internal storage
            // so playback permission never expires across screen transitions or app restarts.
            val videosDir = getPersistentVideosDir(context)
            val alreadyPersistedPath = if (uri.scheme.equals("file", ignoreCase = true)) {
                val p = uri.path
                if (!p.isNullOrBlank() && File(p).canonicalPath.startsWith(videosDir.canonicalPath)) p else null
            } else null

            persistedFile = persistPickedVideoToInternalStorage(context, uri, fileName, maxSizeBytes)
            createdNewFile = alreadyPersistedPath == null

            val actualBytes = persistedFile.length().coerceAtLeast(fileSizeBytes)
            val sizeKb = (actualBytes / 1024L).coerceAtLeast(1L)

            val retriever = MediaMetadataRetriever()
            var durationSec = 0L
            var thumbBase64: String? = null
            try {
                retriever.setDataSource(persistedFile.absolutePath)
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                durationSec = (durationMs / 1000L).coerceAtLeast(1L)
                if (durationSec > maxDurationSec) {
                    if (createdNewFile) runCatching { persistedFile.delete() }
                    return@withContext Result.failure(IllegalArgumentException("Video exceeds ${maxDurationSec}s duration limit."))
                }
                val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
                if (frame != null) {
                    thumbBase64 = compressBitmapToBase64(frame, maxDimension = 720, maxChars = 180_000)?.base64
                }
            } finally {
                runCatching { retriever.release() }
            }

            Result.success(
                VideoValidationResult(
                    uriString = Uri.fromFile(persistedFile).toString(),
                    thumbnailBase64 = thumbBase64,
                    durationSec = durationSec,
                    sizeKb = sizeKb,
                    fileName = fileName
                )
            )
        } catch (e: Exception) {
            if (createdNewFile) {
                runCatching { persistedFile?.delete() }
            }
            Result.failure(IllegalStateException(e.localizedMessage ?: "Unable to process selected video."))
        }
    }

    suspend fun compressBitmapToBase64(
        bitmap: Bitmap,
        maxDimension: Int = 960,
        maxChars: Int = 300_000
    ): CompressedMediaResult? = withContext(Dispatchers.IO) {
        try {
            val maxSide = max(bitmap.width, bitmap.height)
            val scaled = if (maxSide > maxDimension) {
                val ratio = maxDimension.toFloat() / maxSide.toFloat()
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * ratio).roundToInt().coerceAtLeast(1),
                    (bitmap.height * ratio).roundToInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }

            var quality = 82
            var encoded: String
            var byteSize: Int
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val bytes = out.toByteArray()
                byteSize = bytes.size
                encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                quality -= 12
            } while (encoded.length > maxChars && quality >= 30)

            CompressedMediaResult(
                base64 = encoded,
                sizeKb = (byteSize / 1024).coerceAtLeast(1)
            )
        } catch (_: Exception) {
            null
        }
    }

    private val decodedBitmapCache: LruCache<String, Bitmap> by lazy {
        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L)
            .toInt()
            .coerceIn(4 * 1024, 24 * 1024)
        object : LruCache<String, Bitmap>(maxKb) {
            override fun sizeOf(key: String, value: Bitmap): Int =
                (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    private fun cacheKeyForBase64(base64: String): String {
        val len = base64.length
        val prefix = base64.take(24)
        val suffix = if (len > 24) base64.takeLast(24) else ""
        return "$len:${base64.hashCode()}:$prefix:$suffix"
    }

    fun getCachedBase64Bitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        val bmp = decodedBitmapCache.get(cacheKeyForBase64(base64))
        return if (bmp != null && !bmp.isRecycled) bmp else null
    }

    fun clearBitmapCache() {
        decodedBitmapCache.evictAll()
    }

    suspend fun decodeBase64BitmapAsync(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        getCachedBase64Bitmap(base64)?.let { return it }
        return withContext(Dispatchers.Default) {
            decodeBase64Bitmap(base64)
        }
    }

    fun decodeBase64Bitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        val key = cacheKeyForBase64(base64)
        decodedBitmapCache.get(key)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (decoded != null) {
                decodedBitmapCache.put(key, decoded)
            }
            decoded
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        filePrefix: String = "CIRCLE"
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val fileName = "${filePrefix}_${System.currentTimeMillis()}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Circle")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Could not create MediaStore entry."))

            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
            } ?: return@withContext Result.failure(IllegalStateException("Could not open output stream."))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success(fileName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
