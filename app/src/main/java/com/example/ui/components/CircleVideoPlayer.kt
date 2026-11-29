package com.example.ui.components

import android.graphics.Outline
import android.media.MediaPlayer
import android.net.Uri
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

private val VIDEO_URL_REGEX = Regex(
    """https?://[^\s<>"]+(?:\.(?:mp4|m4v|webm|mov|m3u8|mkv|3gp)(?:\?[^\s<>"]*)?|res\.cloudinary\.com/[^\s<>"]*/video/upload/[^\s<>"]+)""",
    RegexOption.IGNORE_CASE
)

fun extractPlayableVideoUrl(explicitVideoUrl: String?, fallbackText: String? = null): String? {
    val direct = explicitVideoUrl?.trim()?.takeIf { it.isNotBlank() }
    if (direct != null) return direct
    val text = fallbackText?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return VIDEO_URL_REGEX.find(text)?.value?.trimEnd('.', ',', ')', ']')
}

fun isValidVideoWebUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isBlank()) return false
    val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase().orEmpty()
    return (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
}

suspend fun validateVideoUriSource(
    context: android.content.Context,
    rawUrl: String
): Result<Uri> = withContext(Dispatchers.IO) {
    try {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Video URL is empty."))
        }
        val uri = Uri.parse(trimmed)
        val scheme = uri.scheme?.lowercase().orEmpty()
        when (scheme) {
            "http", "https" -> {
                if (uri.host.isNullOrBlank()) {
                    Result.failure(IllegalArgumentException("Invalid video web URL."))
                } else {
                    Result.success(uri)
                }
            }
            "file" -> {
                val path = uri.path
                if (path.isNullOrBlank()) {
                    return@withContext Result.failure(IllegalStateException("Local video file path is invalid."))
                }
                val file = File(path)
                if (!file.exists() || !file.isFile || !file.canRead() || file.length() <= 0L) {
                    Result.failure(IllegalStateException("Saved local video is unavailable on this device."))
                } else {
                    Result.success(uri)
                }
            }
            "content" -> {
                try {
                    val afd = context.contentResolver.openAssetFileDescriptor(uri, "r")
                        ?: return@withContext Result.failure(
                            IllegalStateException("Video file is no longer accessible on this device.")
                        )
                    afd.close()
                    Result.success(uri)
                } catch (_: SecurityException) {
                    Result.failure(
                        SecurityException("Temporary gallery permission expired for this legacy clip. Showing thumbnail preview.")
                    )
                }
            }
            else -> Result.failure(IllegalArgumentException("Unsupported video URL format."))
        }
    } catch (se: SecurityException) {
        Result.failure(SecurityException("Permission denied while accessing this video. Showing thumbnail preview."))
    } catch (e: Exception) {
        Result.failure(IllegalStateException(e.localizedMessage ?: "Video source is unavailable on this device."))
    }
}

internal fun attachValidatedUriToVideoView(videoView: VideoView, uri: Uri) {
    if (uri.scheme.equals("file", ignoreCase = true) && !uri.path.isNullOrBlank()) {
        videoView.setVideoPath(uri.path)
    } else {
        videoView.setVideoURI(uri)
    }
}

/**
 * Reusable inline video player backed by Android's built-in [VideoView] + [MediaController]
 * inside [AndroidView], with rounded clipping, dynamic aspect ratio, buffering indicator,
 * thumbnail cover until first frame, and error retry.
 */
@Composable
fun CircleInlineVideoPlayer(
    videoUrl: String?,
    thumbnailBase64: String? = null,
    durationSec: Long = 0L,
    defaultAspectRatio: Float = 16f / 9f,
    cornerRadius: Dp = 16.dp,
    autoPlay: Boolean = false,
    onExpandFullscreen: ((Long) -> Unit)? = null,
    onDoubleTap: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val cornerRadiusPx = remember(cornerRadius, density) { with(density) { cornerRadius.toPx() } }
    val thumbnailBitmap = rememberBase64Bitmap(thumbnailBase64)
    val hasThumbnail = thumbnailBitmap != null || !thumbnailBase64.isNullOrBlank()
    val cleanUrl = remember(videoUrl) { videoUrl?.trim()?.takeIf { it.isNotBlank() } }

    var isActivated by remember(cleanUrl, autoPlay) { mutableStateOf(autoPlay && cleanUrl != null) }
    var aspectRatio by remember(cleanUrl, defaultAspectRatio) {
        mutableFloatStateOf(defaultAspectRatio.coerceIn(0.6f, 2.2f))
    }
    var validatedUri by remember(cleanUrl) { mutableStateOf<Uri?>(null) }
    var isValidating by remember(cleanUrl) { mutableStateOf(false) }
    var isLoading by remember(cleanUrl) { mutableStateOf(false) }
    var isBuffering by remember(cleanUrl) { mutableStateOf(false) }
    var firstFrameRendered by remember(cleanUrl) { mutableStateOf(false) }
    var playbackError by remember(cleanUrl) { mutableStateOf<String?>(null) }
    var isMuted by remember(cleanUrl) { mutableStateOf(false) }
    var retryNonce by remember(cleanUrl) { mutableIntStateOf(0) }

    var mediaPlayerRef by remember(cleanUrl) { mutableStateOf<MediaPlayer?>(null) }
    var videoViewRef by remember(cleanUrl) { mutableStateOf<VideoView?>(null) }
    var mediaControllerRef by remember(cleanUrl) { mutableStateOf<MediaController?>(null) }

    // Validate the video URI off the main thread once playback is activated
    LaunchedEffect(isActivated, cleanUrl, retryNonce) {
        if (!isActivated) return@LaunchedEffect
        if (cleanUrl == null) {
            playbackError = "No playable video URL attached."
            isLoading = false
            return@LaunchedEffect
        }
        isValidating = true
        isLoading = true
        isBuffering = false
        firstFrameRendered = false
        playbackError = null
        validatedUri = null

        validateVideoUriSource(context, cleanUrl)
            .onSuccess { uri ->
                validatedUri = uri
                isValidating = false
            }
            .onFailure { err ->
                isValidating = false
                isLoading = false
                playbackError = err.message ?: "Video source is unavailable on this device."
            }
    }

    // Fallback reveal if a device/codec starts playing without emitting MEDIA_INFO_VIDEO_RENDERING_START
    LaunchedEffect(isLoading, playbackError, isActivated) {
        if (isActivated && !isLoading && playbackError == null && !firstFrameRendered) {
            delay(350)
            firstFrameRendered = true
        }
    }

    DisposableEffect(cleanUrl, retryNonce) {
        onDispose {
            runCatching { mediaControllerRef?.hide() }
            runCatching { videoViewRef?.stopPlayback() }
            mediaControllerRef = null
            mediaPlayerRef = null
            videoViewRef = null
        }
    }

    val shape = RoundedCornerShape(cornerRadius)

    Surface(
        shape = shape,
        color = Color(0xFF0A0F1D),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .clip(shape)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isActivated && validatedUri != null && playbackError == null) {
                key(validatedUri.toString(), retryNonce) {
                    AndroidView(
                        factory = { ctx ->
                            val container = FrameLayout(ctx).apply {
                                setBackgroundColor(android.graphics.Color.BLACK)
                                outlineProvider = object : ViewOutlineProvider() {
                                    override fun getOutline(view: View, outline: Outline) {
                                        outline.setRoundRect(0, 0, view.width, view.height, cornerRadiusPx)
                                    }
                                }
                                clipToOutline = true
                            }

                            val controller = MediaController(ctx)
                            val videoView = VideoView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    Gravity.CENTER
                                )
                                setZOrderMediaOverlay(false)
                                keepScreenOn = true
                            }

                            container.addView(videoView)
                            controller.setAnchorView(container)
                            videoView.setMediaController(controller)

                            if (onDoubleTap != null) {
                                val gestureDetector = GestureDetector(
                                    ctx,
                                    object : GestureDetector.SimpleOnGestureListener() {
                                        override fun onDoubleTap(e: MotionEvent): Boolean {
                                            onDoubleTap.invoke()
                                            return true
                                        }
                                    }
                                )
                                videoView.setOnTouchListener { _, event ->
                                    gestureDetector.onTouchEvent(event)
                                    false
                                }
                            }

                            mediaControllerRef = controller
                            videoViewRef = videoView

                            videoView.setOnPreparedListener { mp ->
                                mediaPlayerRef = mp
                                val vw = mp.videoWidth
                                val vh = mp.videoHeight
                                if (vw > 0 && vh > 0) {
                                    aspectRatio = (vw.toFloat() / vh.toFloat()).coerceIn(0.6f, 2.2f)
                                }
                                mp.isLooping = true
                                mp.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                                mp.setOnInfoListener { _, what, _ ->
                                    when (what) {
                                        MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> {
                                            firstFrameRendered = true
                                            isLoading = false
                                            isBuffering = false
                                        }
                                        MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                                            isBuffering = true
                                        }
                                        MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                                            isBuffering = false
                                        }
                                    }
                                    false
                                }
                                isLoading = false
                                runCatching { videoView.start() }
                            }

                            videoView.setOnErrorListener { _, _, _ ->
                                runCatching { controller.hide() }
                                isLoading = false
                                isBuffering = false
                                playbackError = "Unable to play this video URL."
                                true
                            }

                            runCatching {
                                attachValidatedUriToVideoView(videoView, validatedUri!!)
                                videoView.requestFocus()
                            }.onFailure { err ->
                                isLoading = false
                                playbackError = if (err is SecurityException) {
                                    "Video permission expired for this legacy clip. Showing preview."
                                } else {
                                    "Unable to load this video."
                                }
                            }

                            container
                        },
                        onRelease = { container ->
                            runCatching { mediaControllerRef?.hide() }
                            val vv = container.getChildAt(0) as? VideoView
                            runCatching {
                                vv?.setMediaController(null)
                                vv?.stopPlayback()
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Thumbnail or clean dark gradient backdrop while idle, loading, or failed
            val showBackdrop = !isActivated || !firstFrameRendered || playbackError != null
            if (showBackdrop) {
                if (hasThumbnail) {
                    CircleMediaImage(
                        source = thumbnailBase64,
                        contentDescription = "Video thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF0E162B),
                                        Color(0xFF1A2847),
                                        Color(0xFF0B1221)
                                    )
                                )
                            )
                    )
                }
            }

            // Idle tap-to-play & double-tap-to-like overlay
            if (!isActivated && playbackError == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f))
                        .pointerInput(cleanUrl, onDoubleTap) {
                            detectTapGestures(
                                onTap = {
                                    if (cleanUrl != null) {
                                        isActivated = true
                                    } else {
                                        onExpandFullscreen?.invoke(0L)
                                    }
                                },
                                onDoubleTap = {
                                    onDoubleTap?.invoke()
                                }
                            )
                        }
                        .testTag("inline_video_play_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.68f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Play video",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                // Bottom-left video indicator pill
                Surface(
                    color = Color.Black.copy(alpha = 0.68f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (durationSec > 0) formatDuration(durationSec) else "VIDEO",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Loading / buffering spinner
            if (isActivated && (isValidating || isLoading || isBuffering) && playbackError == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (!firstFrameRendered) Color.Black.copy(alpha = 0.35f) else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (isBuffering) "Buffering..." else "Loading video...",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            // Error state with fallback thumbnail preserved cleanly behind a compact overlay
            if (playbackError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (hasThumbnail) Color.Black.copy(alpha = 0.32f)
                            else Color.Black.copy(alpha = 0.72f)
                        )
                        .padding(12.dp),
                    contentAlignment = if (hasThumbnail) Alignment.BottomCenter else Alignment.Center
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = "Video playback error",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = playbackError ?: "Unable to play video.",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (cleanUrl != null) {
                                FilledTonalButton(
                                    onClick = {
                                        playbackError = null
                                        retryNonce++
                                    },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = Color.White.copy(alpha = 0.2f),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("inline_video_retry_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
            }

            // Top-right quick controls (Mute while active + Fullscreen expand)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isActivated && playbackError == null) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = CircleShape
                    ) {
                        IconButton(
                            onClick = {
                                isMuted = !isMuted
                                runCatching {
                                    mediaPlayerRef?.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                                }
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("inline_video_mute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute video" else "Mute video",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (onExpandFullscreen != null) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = CircleShape
                    ) {
                        IconButton(
                            onClick = {
                                val currentPosMs = runCatching {
                                    videoViewRef?.currentPosition?.toLong() ?: 0L
                                }.getOrDefault(0L).coerceAtLeast(0L)
                                runCatching {
                                    mediaControllerRef?.hide()
                                    videoViewRef?.pause()
                                }
                                onExpandFullscreen(currentPosMs)
                            },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("inline_video_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fullscreen,
                                contentDescription = "Open fullscreen video",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fullscreen video playback dialog built on Android's built-in [VideoView] + [MediaController]
 * inside [AndroidView], with proper aspect ratio, buffering indicator, and safe cleanup.
 */
@Composable
fun CircleFullscreenVideoDialog(
    videoUrl: String?,
    thumbnailBase64: String?,
    caption: String,
    initialPositionMs: Long = 0L,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val thumb = rememberBase64Bitmap(thumbnailBase64)
    val cleanUrl = remember(videoUrl) { videoUrl?.trim()?.takeIf { it.isNotBlank() } }

    var validatedUri by remember(cleanUrl) { mutableStateOf<Uri?>(null) }
    var aspectRatio by remember(cleanUrl) { mutableFloatStateOf(16f / 9f) }
    var isMuted by remember(cleanUrl) { mutableStateOf(false) }
    var isLoading by remember(cleanUrl) { mutableStateOf(cleanUrl != null) }
    var isBuffering by remember(cleanUrl) { mutableStateOf(false) }
    var firstFrameRendered by remember(cleanUrl) { mutableStateOf(false) }
    var playbackError by remember(cleanUrl) { mutableStateOf<String?>(null) }
    var retryNonce by remember(cleanUrl) { mutableIntStateOf(0) }

    var mediaPlayerRef by remember(cleanUrl) { mutableStateOf<MediaPlayer?>(null) }
    var videoViewRef by remember(cleanUrl) { mutableStateOf<VideoView?>(null) }
    var mediaControllerRef by remember(cleanUrl) { mutableStateOf<MediaController?>(null) }

    LaunchedEffect(cleanUrl, retryNonce) {
        if (cleanUrl == null) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        isBuffering = false
        firstFrameRendered = false
        playbackError = null
        validatedUri = null

        validateVideoUriSource(context, cleanUrl)
            .onSuccess { uri ->
                validatedUri = uri
            }
            .onFailure { err ->
                isLoading = false
                playbackError = err.message ?: "Video source is unavailable on this device."
            }
    }

    LaunchedEffect(isLoading, playbackError) {
        if (!isLoading && playbackError == null && !firstFrameRendered && cleanUrl != null) {
            delay(350)
            firstFrameRendered = true
        }
    }

    DisposableEffect(cleanUrl, retryNonce) {
        onDispose {
            runCatching { mediaControllerRef?.hide() }
            runCatching { videoViewRef?.stopPlayback() }
            mediaControllerRef = null
            mediaPlayerRef = null
            videoViewRef = null
        }
    }

    Dialog(
        onDismissRequest = {
            runCatching { mediaControllerRef?.hide() }
            runCatching { videoViewRef?.stopPlayback() }
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (validatedUri != null && playbackError == null) {
                    key(validatedUri.toString(), retryNonce) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(aspectRatio)
                                .align(Alignment.Center)
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    val container = FrameLayout(ctx).apply {
                                        setBackgroundColor(android.graphics.Color.BLACK)
                                    }
                                    val controller = MediaController(ctx)
                                    val videoView = VideoView(ctx).apply {
                                        layoutParams = FrameLayout.LayoutParams(
                                            FrameLayout.LayoutParams.MATCH_PARENT,
                                            FrameLayout.LayoutParams.MATCH_PARENT,
                                            Gravity.CENTER
                                        )
                                        setZOrderMediaOverlay(true)
                                        keepScreenOn = true
                                    }

                                    container.addView(videoView)
                                    controller.setAnchorView(container)
                                    videoView.setMediaController(controller)

                                    mediaControllerRef = controller
                                    videoViewRef = videoView

                                    videoView.setOnPreparedListener { mp ->
                                        mediaPlayerRef = mp
                                        val vw = mp.videoWidth
                                        val vh = mp.videoHeight
                                        if (vw > 0 && vh > 0) {
                                            aspectRatio = (vw.toFloat() / vh.toFloat()).coerceIn(0.45f, 2.35f)
                                        }
                                        mp.isLooping = true
                                        mp.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                                        mp.setOnInfoListener { _, what, _ ->
                                            when (what) {
                                                MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> {
                                                    firstFrameRendered = true
                                                    isLoading = false
                                                    isBuffering = false
                                                }
                                                MediaPlayer.MEDIA_INFO_BUFFERING_START -> isBuffering = true
                                                MediaPlayer.MEDIA_INFO_BUFFERING_END -> isBuffering = false
                                            }
                                            false
                                        }
                                        isLoading = false
                                        if (initialPositionMs > 0L) {
                                            runCatching {
                                                videoView.seekTo(
                                                    initialPositionMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                                                )
                                            }
                                        }
                                        runCatching { videoView.start() }
                                    }

                                    videoView.setOnErrorListener { _, _, _ ->
                                        runCatching { controller.hide() }
                                        isLoading = false
                                        isBuffering = false
                                        playbackError = "Video source is unavailable on this device."
                                        true
                                    }

                                    runCatching {
                                        attachValidatedUriToVideoView(videoView, validatedUri!!)
                                        videoView.requestFocus()
                                    }.onFailure { err ->
                                        isLoading = false
                                        playbackError = if (err is SecurityException) {
                                            "Temporary gallery permission expired for this legacy clip."
                                        } else {
                                            "Unable to load this video."
                                        }
                                    }

                                    container
                                },
                                onRelease = { container ->
                                    runCatching { mediaControllerRef?.hide() }
                                    val vv = container.getChildAt(0) as? VideoView
                                    runCatching {
                                        vv?.setMediaController(null)
                                        vv?.stopPlayback()
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                if ((!firstFrameRendered || playbackError != null || cleanUrl == null) && (!thumbnailBase64.isNullOrBlank() || thumb != null)) {
                    CircleMediaImage(
                        source = thumbnailBase64,
                        contentDescription = "Video preview thumbnail",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if ((isLoading || isBuffering) && playbackError == null) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color.White
                    )
                }

                if (playbackError != null || cleanUrl == null) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Text(
                                text = playbackError
                                    ?: "No video URL attached to this post. Attach an HTTPS MP4 video URL to stream across devices.",
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center
                            )
                            if (cleanUrl != null) {
                                FilledTonalButton(
                                    onClick = {
                                        playbackError = null
                                        retryNonce++
                                    },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = Color.White.copy(alpha = 0.2f),
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }

                // Top overlay bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                            )
                        )
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        runCatching { mediaControllerRef?.hide() }
                        runCatching { videoViewRef?.stopPlayback() }
                        onDismiss()
                    }) {
                        Icon(Icons.Default.Close, contentDescription = "Close video", tint = Color.White)
                    }
                    IconButton(onClick = {
                        isMuted = !isMuted
                        runCatching {
                            mediaPlayerRef?.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                        }
                    }) {
                        Icon(
                            if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) "Unmute" else "Mute",
                            tint = Color.White
                        )
                    }
                }

                if (caption.isNotBlank()) {
                    Text(
                        text = caption,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }
        }
    }
}
