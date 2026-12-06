package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.BackgroundUploadKind
import com.example.core.BackgroundUploadManager
import com.example.core.BackgroundUploadStatus
import com.example.core.BackgroundUploadTask
import com.example.ui.theme.EmeraldSuccess
import kotlinx.coroutines.delay
import java.io.File

/**
 * Instagram-style live upload progress banner displayed across the app while background
 * WorkManager uploads run. Users can browse Home, Messages, and Profile uninterrupted and
 * retry or cancel failed/in-progress uploads at any time.
 */
@Composable
fun ActiveUploadsBanner(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tasks by BackgroundUploadManager.tasks.collectAsStateWithLifecycle()

    // Auto-dismiss succeeded tasks after 3.5 seconds so the banner stays crisp
    val succeededIds = tasks.filter { it.status == BackgroundUploadStatus.SUCCEEDED }.map { it.clientUploadId }
    LaunchedEffect(succeededIds) {
        if (succeededIds.isNotEmpty()) {
            delay(3500L)
            succeededIds.forEach { BackgroundUploadManager.dismissTask(it) }
        }
    }

    AnimatedVisibility(visible = tasks.isNotEmpty(), modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("active_uploads_banner"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tasks.forEach { task ->
                ActiveUploadRow(
                    task = task,
                    onRetry = { BackgroundUploadManager.retryUpload(context, task.clientUploadId) },
                    onCancel = {
                        if (task.status == BackgroundUploadStatus.SUCCEEDED || task.status == BackgroundUploadStatus.FAILED) {
                            BackgroundUploadManager.dismissTask(task.clientUploadId)
                        } else {
                            BackgroundUploadManager.cancelUpload(context, task.clientUploadId)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ActiveUploadRow(
    task: BackgroundUploadTask,
    onRetry: () -> Unit,
    onCancel: () -> Unit
) {
    val isFailed = task.status == BackgroundUploadStatus.FAILED
    val isDone = task.status == BackgroundUploadStatus.SUCCEEDED
    val bgColor = when {
        isFailed -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
        isDone -> EmeraldSuccess.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)
    }
    val borderColor = when {
        isFailed -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
        isDone -> EmeraldSuccess.copy(alpha = 0.6f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    }
    val kindLabel = when (task.kind) {
        BackgroundUploadKind.STORY -> "Story"
        BackgroundUploadKind.COMMUNITY_POST -> task.communityName ?: "Community Post"
        BackgroundUploadKind.SOCIAL_POST -> if (task.mediaType == "SHORT_VIDEO" || task.mediaType == "VIDEO") "Reel" else "Post"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val previewFile = File(task.localFilePath)
                if (previewFile.exists() && !task.mediaType.contains("VIDEO", ignoreCase = true)) {
                    AsyncImage(
                        model = previewFile,
                        contentDescription = "Uploading media preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp))
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = when {
                                isFailed -> Icons.Default.ErrorOutline
                                isDone -> Icons.Default.CheckCircle
                                else -> Icons.Default.CloudUpload
                            },
                            contentDescription = null,
                            tint = when {
                                isFailed -> MaterialTheme.colorScheme.error
                                isDone -> EmeraldSuccess
                                else -> MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$kindLabel · ${task.statusLabel}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isFailed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when {
                        isFailed -> task.errorMessage ?: "Tap Retry to try again."
                        task.caption.isNotBlank() -> task.caption
                        else -> task.originalFileName
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFailed) MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isFailed) {
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("upload_retry_${task.clientUploadId}")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Retry", fontWeight = FontWeight.Bold)
                    }
                }
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.size(32.dp).testTag("upload_cancel_${task.clientUploadId}")
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = if (isDone || isFailed) "Dismiss" else "Cancel upload",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (!isFailed && !isDone) {
                LinearProgressIndicator(
                    progress = { task.progress.coerceIn(0.04f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp))
                )
            }
        }
    }
}
