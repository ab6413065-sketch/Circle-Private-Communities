package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.MediaUtils
import com.example.data.model.CommunityPost
import com.example.data.model.PostComment
import com.example.data.model.PrivateChat
import com.example.data.model.UiState
import com.example.data.model.UnifiedFeedItem
import com.example.data.model.UserMembership
import com.example.data.model.toUnified
import com.example.ui.theme.CrimsonError
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnifiedPostCard(
    item: UnifiedFeedItem,
    currentUserId: String,
    isSaved: Boolean,
    canModerate: Boolean,
    memberships: List<UserMembership>,
    privateChats: List<PrivateChat> = emptyList(),
    onCommunityClick: (String) -> Unit,
    onLikeClick: () -> Unit,
    onDoubleTapLike: (() -> Unit)? = null,
    onCommentClick: () -> Unit,
    onSaveClick: () -> Unit,
    onPinClick: (() -> Unit)? = null,
    onEditSubmit: ((String, Boolean) -> Unit)? = null,
    onVotePoll: ((Int) -> Unit)? = null,
    onDeleteClick: () -> Unit,
    onHideClick: (() -> Unit)? = null,
    onShareToFeed: ((String) -> Unit)? = null,
    onShareToCommunity: (UserMembership) -> Unit,
    onShareToChat: ((PrivateChat) -> Unit)? = null,
    onReportClick: (String) -> Unit,
    onMessageToast: (String) -> Unit,
    authorHasActiveStory: Boolean = false,
    authorHasUnseenStory: Boolean = false,
    onAuthorAvatarClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isLiked = item.likedByUids.contains(currentUserId)
    val isMine = item.authorId == currentUserId
    val mediaBitmap = rememberBase64Bitmap(item.mediaData)
    val hasMediaImage = !item.mediaData.isNullOrBlank()
    val playableVideoUrl = remember(item.videoUrl, item.caption) {
        extractPlayableVideoUrl(item.videoUrl, item.caption)
    }
    val isVideo = item.postType == "VIDEO" || item.postType == "SHORT_VIDEO" || playableVideoUrl != null

    var menuExpanded by remember { mutableStateOf(false) }
    var showFullMedia by remember { mutableStateOf(false) }
    var showVideoPlayer by remember { mutableStateOf(false) }
    var fullscreenVideoStartMs by remember { mutableLongStateOf(0L) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var heartBurstTrigger by remember(item.id) { mutableIntStateOf(0) }

    fun triggerDoubleTapLike() {
        heartBurstTrigger++
        if (!isLiked) {
            if (onDoubleTapLike != null) {
                onDoubleTapLike()
            } else {
                onLikeClick()
            }
        }
    }

    if (showFullMedia && !item.mediaData.isNullOrBlank()) {
        FullScreenCloudMediaDialog(
            mediaSource = item.mediaData,
            caption = item.caption,
            sizeInfo = "${item.mediaSizeKb} KB · ${item.postType}",
            onDismiss = { showFullMedia = false },
            onDownloadSuccess = onMessageToast
        )
    }

    if (showVideoPlayer) {
        NativeVideoPlayerDialog(
            videoUrl = playableVideoUrl,
            thumbnailBase64 = item.mediaData,
            caption = item.caption,
            initialPositionMs = fullscreenVideoStartMs,
            onDismiss = {
                showVideoPlayer = false
                fullscreenVideoStartMs = 0L
            }
        )
    }

    if (showEditDialog && onEditSubmit != null) {
        var editedCaption by remember(item.caption) { mutableStateOf(item.caption) }
        var editedCommentsEnabled by remember(item.commentsEnabled) { mutableStateOf(item.commentsEnabled) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Post") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editedCaption,
                        onValueChange = { editedCaption = it.take(2500) },
                        label = { Text("Caption") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Allow Comments", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = editedCommentsEnabled, onCheckedChange = { editedCommentsEnabled = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showEditDialog = false
                    onEditSubmit(editedCaption, editedCommentsEnabled)
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } }
        )
    }

    if (showShareDialog) {
        var shareNote by remember { mutableStateOf("") }
        val otherCircles = memberships.filter { it.communityId != item.communityId }
        AlertDialog(
            onDismissRequest = { showShareDialog = false },
            title = { Text("Share Post") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onShareToFeed != null) {
                        OutlinedTextField(
                            value = shareNote,
                            onValueChange = { shareNote = it.take(200) },
                            label = { Text("Add a thought (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                showShareDialog = false
                                onShareToFeed(shareNote)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Re-share to My Feed") }
                    }
                    if (onShareToChat != null && privateChats.isNotEmpty()) {
                        Text("Send in Messenger", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        privateChats.take(4).forEach { chat ->
                            val title = if (chat.isGroup) chat.groupName ?: "Group Chat"
                            else chat.participantNames.entries.firstOrNull { it.key != currentUserId }?.value ?: "Chat"
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showShareDialog = false
                                        onShareToChat(chat)
                                    }
                            ) {
                                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                    if (otherCircles.isNotEmpty()) {
                        Text("Share to Community", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        otherCircles.take(4).forEach { target ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showShareDialog = false
                                        onShareToCommunity(target)
                                    }
                            ) {
                                Text(target.communityName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showShareDialog = false }) { Text("Close") } }
        )
    }

    if (showReportDialog) {
        ReportContentDialog(
            targetLabel = if (isVideo) "Video" else "Post",
            onDismiss = { showReportDialog = false },
            onSubmit = { reason ->
                showReportDialog = false
                onReportClick(reason)
            }
        )
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("post_card_${item.id}"),
        borderWidth = if (item.pinned) 1.5.dp else 1.dp,
        borderColor = if (item.pinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            if (item.pinned || item.postType in listOf("ANNOUNCEMENT", "AI_ART", "POLL", "SHARED")) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    if (item.pinned) {
                        Icon(Icons.Default.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(14.dp))
                        Text("Pinned", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                    }
                    if (item.postType == "ANNOUNCEMENT") {
                        Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        Text("Announcement", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                    if (item.postType == "AI_ART") {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(14.dp))
                        Text("CIRCLE AI Studio", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                    }
                    if (item.postType == "POLL") {
                        Icon(Icons.Default.Poll, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
                        Text("Interactive Poll", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.SemiBold)
                    }
                    if (item.postType == "SHARED") {
                        Icon(Icons.Default.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        Text("Shared Post", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Author & Audience Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                StoryAvatarWithRing(
                    displayName = item.authorName,
                    avatarData = item.authorAvatarData,
                    size = if (authorHasActiveStory) 38.dp else 42.dp,
                    hasActiveStory = authorHasActiveStory,
                    hasUnseenStory = authorHasUnseenStory,
                    ringWidth = 2.dp,
                    ringPadding = 2.dp,
                    onClick = if (authorHasActiveStory && onAuthorAvatarClick != null) onAuthorAvatarClick else null
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(item.authorName, style = MaterialTheme.typography.titleMedium)
                        if (item.authorUsername.isNotBlank()) {
                            Text("@${item.authorUsername}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!item.communityId.isNullOrBlank() && !item.communityName.isNullOrBlank()) {
                            Text(
                                text = item.communityName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { onCommunityClick(item.communityId) }
                            )
                        } else {
                            RolePill(item.audience)
                        }
                        Text(
                            text = "· ${formatTimestampShort(item.createdAt)}${if (item.edited) " · edited" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Post options")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    if (isMine && onEditSubmit != null) {
                        DropdownMenuItem(
                            text = { Text("Edit Post") },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            onClick = { menuExpanded = false; showEditDialog = true }
                        )
                    }
                    if (canModerate && onPinClick != null) {
                        DropdownMenuItem(
                            text = { Text(if (item.pinned) "Unpin Post" else "Pin Post") },
                            leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null) },
                            onClick = { menuExpanded = false; onPinClick() }
                        )
                    }
                    if (mediaBitmap != null && !isVideo) {
                        DropdownMenuItem(
                            text = { Text("Download Photo") },
                            leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                scope.launch {
                                    MediaUtils.saveBitmapToGallery(context, mediaBitmap, "CIRCLE_POST")
                                        .onSuccess { onMessageToast("Saved $it to Pictures/Circle") }
                                        .onFailure { onMessageToast("Download failed: ${it.localizedMessage}") }
                                }
                            }
                        )
                    }
                    if (!isMine && onHideClick != null) {
                        DropdownMenuItem(
                            text = { Text("Hide Post") },
                            leadingIcon = { Icon(Icons.Default.VisibilityOff, contentDescription = null) },
                            onClick = { menuExpanded = false; onHideClick() }
                        )
                    }
                    if (!isMine) {
                        DropdownMenuItem(
                            text = { Text("Report Content") },
                            leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null) },
                            onClick = { menuExpanded = false; showReportDialog = true }
                        )
                    }
                    if (isMine || canModerate) {
                        DropdownMenuItem(
                            text = { Text("Delete Post", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onDeleteClick() }
                        )
                    }
                }
            }

            if (!item.location.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(14.dp))
                    Text(item.location, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (item.caption.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(item.id, isLiked) {
                            detectTapGestures(onDoubleTap = { triggerDoubleTapLike() })
                        }
                ) {
                    Text(item.caption, style = MaterialTheme.typography.bodyLarge)
                    if (!isVideo && !hasMediaImage) {
                        DoubleTapHeartOverlay(
                            burstTrigger = heartBurstTrigger,
                            modifier = Modifier.matchParentSize(),
                            heartSize = 72.dp
                        )
                    }
                }
            }

            if (item.tags.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item.tags.forEach { tag ->
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            // Interactive Poll Widget
            if (!item.pollQuestion.isNullOrBlank() && item.pollOptions.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(item.pollQuestion, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val totalVotes = item.pollVotes.size
                        val myVote = item.pollVotes[currentUserId]?.toInt()
                        item.pollOptions.forEachIndexed { idx, optionLabel ->
                            val count = item.pollVotes.values.count { it.toInt() == idx }
                            val fraction = if (totalVotes > 0) count.toFloat() / totalVotes.toFloat() else 0f
                            val isSelected = myVote == idx
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onVotePoll?.invoke(idx) }
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (isSelected) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                            }
                                            Text(optionLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal)
                                        }
                                        if (totalVotes > 0) {
                                            Text("${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (totalVotes > 0) {
                                        LinearProgressIndicator(
                                            progress = { fraction },
                                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = "$totalVotes vote${if (totalVotes == 1) "" else "s"} · Tap any option to vote",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Video, Photo, or Cloud File Media with Instagram-style Double-Tap to Like
            if (isVideo) {
                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    CircleInlineVideoPlayer(
                        videoUrl = playableVideoUrl,
                        thumbnailBase64 = item.mediaData,
                        durationSec = item.videoDurationSec,
                        defaultAspectRatio = if (item.postType == "SHORT_VIDEO") 4f / 5f else 16f / 9f,
                        cornerRadius = 16.dp,
                        onExpandFullscreen = { posMs: Long ->
                            fullscreenVideoStartMs = posMs
                            showVideoPlayer = true
                        },
                        onDoubleTap = { triggerDoubleTapLike() }
                    )
                    DoubleTapHeartOverlay(
                        burstTrigger = heartBurstTrigger,
                        modifier = Modifier.matchParentSize()
                    )
                }
            } else if (hasMediaImage) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(235.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .pointerInput(item.id, isLiked) {
                            detectTapGestures(
                                onTap = { showFullMedia = true },
                                onDoubleTap = { triggerDoubleTapLike() }
                            )
                        }
                        .testTag("post_photo_media_${item.id}")
                ) {
                    CircleMediaImage(
                        source = item.mediaData,
                        contentDescription = "Post media",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    DoubleTapHeartOverlay(
                        burstTrigger = heartBurstTrigger,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }

            if (!item.fileUrl.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                FileAttachmentCard(
                    fileUrl = item.fileUrl,
                    fileName = item.mediaFileName,
                    fileSizeKb = item.mediaSizeKb,
                    onError = onMessageToast
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onLikeClick) {
                    Icon(
                        imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Like post",
                        tint = if (isLiked) CrimsonError else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text("${item.likeCount}", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = {
                    if (item.commentsEnabled) onCommentClick()
                    else onMessageToast("Comments are turned off for this post.")
                }) {
                    Icon(
                        Icons.Default.ChatBubbleOutline,
                        contentDescription = "Comment",
                        tint = if (item.commentsEnabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline
                    )
                }
                Text("${item.commentCount}", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = { showShareDialog = true }) {
                    Icon(Icons.Default.Share, contentDescription = "Share post", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (item.shareCount > 0) {
                    Text("${item.shareCount}", style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onSaveClick) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Save post",
                        tint = if (isSaved) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun PostCard(
    post: CommunityPost,
    currentUserId: String,
    isSaved: Boolean,
    canModerate: Boolean,
    memberships: List<UserMembership>,
    onCommunityClick: (String) -> Unit,
    onLikeClick: () -> Unit,
    onDoubleTapLike: (() -> Unit)? = null,
    onCommentClick: () -> Unit,
    onSaveClick: () -> Unit,
    onPinClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onShareToCommunity: (UserMembership) -> Unit,
    onReportClick: (String) -> Unit,
    onMessageToast: (String) -> Unit,
    onEditSubmit: ((String, Boolean) -> Unit)? = null,
    onVotePoll: ((Int) -> Unit)? = null
) {
    UnifiedPostCard(
        item = post.toUnified(),
        currentUserId = currentUserId,
        isSaved = isSaved,
        canModerate = canModerate,
        memberships = memberships,
        onCommunityClick = onCommunityClick,
        onLikeClick = onLikeClick,
        onDoubleTapLike = onDoubleTapLike,
        onCommentClick = onCommentClick,
        onSaveClick = onSaveClick,
        onPinClick = onPinClick,
        onEditSubmit = onEditSubmit,
        onVotePoll = onVotePoll,
        onDeleteClick = onDeleteClick,
        onShareToCommunity = onShareToCommunity,
        onReportClick = onReportClick,
        onMessageToast = onMessageToast
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    post: CommunityPost,
    commentsState: UiState<List<PostComment>>,
    onDismiss: () -> Unit,
    onAddComment: (String, PostComment?) -> Unit
) {
    UnifiedCommentsBottomSheet(
        commentCount = post.commentCount,
        commentsEnabled = post.commentsEnabled,
        commentsState = commentsState,
        onDismiss = onDismiss,
        onAddComment = onAddComment
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedCommentsBottomSheet(
    commentCount: Long,
    commentsEnabled: Boolean = true,
    commentsState: UiState<List<PostComment>>,
    onDismiss: () -> Unit,
    onAddComment: (String, PostComment?) -> Unit
) {
    var commentText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<PostComment?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Text("Comments ($commentCount)", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(10.dp))

            when (commentsState) {
                is UiState.Loading -> CircleLoadingState("Loading discussion...")
                is UiState.Error -> CircleErrorCard(commentsState.message)
                is UiState.Success -> {
                    if (commentsState.data.isEmpty()) {
                        Text(
                            "Start the conversation on CIRCLE.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().height(260.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(commentsState.data, key = { it.id }) { comment ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(comment.authorName, style = MaterialTheme.typography.titleSmall)
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(formatTimestampShort(comment.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Spacer(Modifier.width(8.dp))
                                                Icon(
                                                    Icons.AutoMirrored.Filled.Reply,
                                                    contentDescription = "Reply to comment",
                                                    modifier = Modifier.size(16.dp).clickable { replyTarget = comment }
                                                )
                                            }
                                        }
                                        if (!comment.replyToAuthorName.isNullOrBlank()) {
                                            Text("↪ Replying to ${comment.replyToAuthorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(comment.text, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (replyTarget != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Replying to ${replyTarget!!.authorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    TextButton(onClick = { replyTarget = null }) { Text("Cancel") }
                }
            }

            if (!commentsEnabled) {
                Text(
                    "Comments are turned off for this post.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 24.dp, top = 8.dp)
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 22.dp, top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { commentText = it.take(1000) },
                        placeholder = { Text("Add a comment...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(onClick = {
                        if (commentText.isNotBlank()) {
                            onAddComment(commentText, replyTarget)
                            commentText = ""
                            replyTarget = null
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Post comment", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
