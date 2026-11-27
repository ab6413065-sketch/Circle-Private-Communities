package com.example.ui.communities

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.CryptoUtils
import com.example.core.MediaUtils
import com.example.data.model.Community
import com.example.data.model.CommunityMember
import com.example.data.model.CommunityMessage
import com.example.data.model.CommunityPost
import com.example.data.model.CommunitySecret
import com.example.data.model.UiState
import com.example.ui.components.CircleEmptyState
import com.example.ui.components.CircleErrorCard
import com.example.ui.components.CircleInlineVideoPlayer
import com.example.ui.components.CircleLoadingState
import com.example.ui.components.CommentsBottomSheet
import com.example.ui.components.CommunityCoverBanner
import com.example.ui.components.FullScreenMediaViewerDialog
import com.example.ui.components.NativeVideoPlayerDialog
import com.example.ui.components.PostCard
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.RolePill
import com.example.ui.components.UserAvatar
import com.example.ui.components.extractPlayableVideoUrl
import com.example.ui.components.isValidVideoWebUrl
import com.example.ui.components.rememberBase64Bitmap
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.CircleViewModel
import kotlinx.coroutines.launch

@Composable
fun CommunityDetailScreen(
    communityId: String,
    viewModel: CircleViewModel,
    onBack: () -> Unit,
    onOpenPrivateChat: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(communityId) {
        viewModel.selectCommunity(communityId)
    }

    val communityState by viewModel.activeCommunityState.collectAsStateWithLifecycle()
    val secret by viewModel.activeCommunitySecretsState.collectAsStateWithLifecycle()
    val membersState by viewModel.activeCommunityMembersState.collectAsStateWithLifecycle()
    val postsState by viewModel.activeCommunityPostsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeCommunityMessagesState.collectAsStateWithLifecycle()
    val commentsState by viewModel.activePostCommentsState.collectAsStateWithLifecycle()
    val membershipsState by viewModel.membershipsState.collectAsStateWithLifecycle()
    val savedState by viewModel.savedPostsState.collectAsStateWithLifecycle()
    val joinRequests by viewModel.activeCommunityJoinRequestsState.collectAsStateWithLifecycle()

    val memberships = (membershipsState as? UiState.Success)?.data ?: emptyList()
    val savedIds = remember(savedState) {
        ((savedState as? UiState.Success)?.data ?: emptyList()).map { it.postId }.toSet()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Feed", "Chat", "Gallery", "Members", "Admin")
    var activeCommentPost by remember { mutableStateOf<CommunityPost?>(null) }

    if (activeCommentPost != null) {
        val post = activeCommentPost!!
        CommentsBottomSheet(
            post = post,
            commentsState = commentsState,
            onDismiss = {
                activeCommentPost = null
                viewModel.closeComments()
            },
            onAddComment = { text, replyTo ->
                viewModel.addComment(communityId, post, text, replyTo)
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        when (val cState = communityState) {
            is UiState.Loading -> CircleLoadingState("Opening private community...")
            is UiState.Error -> {
                Column(Modifier.padding(16.dp)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    CircleErrorCard(cState.message)
                }
            }
            is UiState.Success -> {
                val community = cState.data
                if (community == null) {
                    Column(Modifier.padding(16.dp)) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        CircleEmptyState(
                            title = "Community Unavailable",
                            subtitle = "This private community may have been deleted or you are no longer a member."
                        )
                    }
                } else {
                    val isOwner = community.ownerId == viewModel.currentUserId
                    val isCoAdmin = community.coAdminId == viewModel.currentUserId
                    val isAdmin = isOwner || isCoAdmin

                    Box(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                        CommunityCoverBanner(
                            coverPreset = community.coverPreset,
                            coverData = community.coverData,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.42f))
                        )
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .testTag("community_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = community.name,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                RolePill(community.visibility)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${community.category} · ${community.memberCount} members · ${community.postCount} posts",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }

                    ScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        edgePadding = 12.dp,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        tabs.forEachIndexed { idx, title ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                text = { Text(title, style = MaterialTheme.typography.labelLarge) },
                                modifier = Modifier.testTag("community_tab_$idx")
                            )
                        }
                    }

                    when (selectedTab) {
                        0 -> CommunityFeedTab(
                            community = community,
                            postsState = postsState,
                            memberships = memberships,
                            savedIds = savedIds,
                            isAdmin = isAdmin,
                            viewModel = viewModel,
                            onOpenComments = { post ->
                                activeCommentPost = post
                                viewModel.openComments(community.id, post.id)
                            }
                        )
                        1 -> CommunityChatTab(
                            community = community,
                            messagesState = messagesState,
                            isAdmin = isAdmin,
                            viewModel = viewModel
                        )
                        2 -> CommunityGalleryTab(
                            postsState = postsState,
                            isAdmin = isAdmin,
                            viewModel = viewModel
                        )
                        3 -> CommunityMembersTab(
                            community = community,
                            membersState = membersState,
                            joinRequests = joinRequests,
                            isOwner = isOwner,
                            isCoAdmin = isCoAdmin,
                            viewModel = viewModel,
                            onOpenPrivateChat = onOpenPrivateChat
                        )
                        4 -> CommunitySettingsAndAdminTab(
                            community = community,
                            secret = secret,
                            isOwner = isOwner,
                            viewModel = viewModel,
                            onLeftOrDeleted = onBack
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityFeedTab(
    community: Community,
    postsState: UiState<List<CommunityPost>>,
    memberships: List<com.example.data.model.UserMembership>,
    savedIds: Set<String>,
    isAdmin: Boolean,
    viewModel: CircleViewModel,
    onOpenComments: (CommunityPost) -> Unit
) {
    var search by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search inside ${community.name}...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
        )
        when (postsState) {
            is UiState.Loading -> CircleLoadingState("Loading community feed...")
            is UiState.Error -> Box(Modifier.padding(16.dp)) { CircleErrorCard(postsState.message) }
            is UiState.Success -> {
                val filtered = postsState.data.filter {
                    search.isBlank() || it.caption.contains(search, ignoreCase = true) || it.authorName.contains(search, ignoreCase = true)
                }
                if (filtered.isEmpty()) {
                    Box(Modifier.padding(16.dp)) {
                        CircleEmptyState(
                            title = "No Posts Here Yet",
                            subtitle = "Use the Create tab to publish photos, updates, announcements, or AI artwork into ${community.name}."
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { post ->
                            PostCard(
                                post = post,
                                currentUserId = viewModel.currentUserId,
                                isSaved = savedIds.contains(post.id),
                                canModerate = isAdmin,
                                memberships = memberships,
                                onCommunityClick = {},
                                onLikeClick = { viewModel.toggleLike(post) },
                                onCommentClick = { onOpenComments(post) },
                                onSaveClick = { viewModel.toggleSavePost(post, savedIds.contains(post.id)) },
                                onPinClick = { viewModel.togglePinPost(post) },
                                onDeleteClick = { viewModel.deletePost(post) },
                                onShareToCommunity = { target ->
                                    viewModel.publishPost(
                                        communityId = target.communityId,
                                        communityName = target.communityName,
                                        caption = "Shared from ${community.name}: ${post.caption}",
                                        postType = post.postType,
                                        mediaData = post.mediaData,
                                        videoUrl = post.videoUrl,
                                        mediaSizeKb = post.mediaSizeKb
                                    )
                                },
                                onReportClick = { reason ->
                                    viewModel.submitReport("POST", post.id, community.id, post.caption.take(80), reason)
                                },
                                onMessageToast = { viewModel.showMessage(it) },
                                onEditSubmit = { newCaption, commentsEnabled ->
                                    viewModel.editCommunityPost(community.id, post.id, newCaption, commentsEnabled)
                                },
                                onVotePoll = { optIdx -> viewModel.voteCommunityPoll(post, optIdx) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityChatTab(
    community: Community,
    messagesState: UiState<List<CommunityMessage>>,
    isAdmin: Boolean,
    viewModel: CircleViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var messageInput by remember { mutableStateOf("") }
    var sendAsAnnouncement by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<CommunityMessage?>(null) }
    var reportMsgTarget by remember { mutableStateOf<CommunityMessage?>(null) }
    var showVideoUrlDialog by remember { mutableStateOf(false) }
    var fullscreenVideoMsg by remember { mutableStateOf<Pair<String?, CommunityMessage>?>(null) }
    var fullscreenVideoStartMs by remember { mutableLongStateOf(0L) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = MediaUtils.compressUriToBase64(context, uri, maxDimension = 840)
                if (compressed != null) {
                    viewModel.sendCommunityMessage(
                        communityId = community.id,
                        text = messageInput,
                        mediaData = compressed.base64,
                        messageType = "IMAGE",
                        replyTo = replyTarget
                    )
                    messageInput = ""
                    replyTarget = null
                }
            }
        }
    }

    if (fullscreenVideoMsg != null) {
        val (url, msg) = fullscreenVideoMsg!!
        NativeVideoPlayerDialog(
            videoUrl = url,
            thumbnailBase64 = msg.mediaData,
            caption = msg.text,
            initialPositionMs = fullscreenVideoStartMs,
            onDismiss = {
                fullscreenVideoMsg = null
                fullscreenVideoStartMs = 0L
            }
        )
    }

    if (showVideoUrlDialog) {
        var videoUrlInput by remember { mutableStateOf("") }
        var videoCaptionInput by remember { mutableStateOf(messageInput) }
        AlertDialog(
            onDismissRequest = { showVideoUrlDialog = false },
            title = { Text("Send Video URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = videoUrlInput,
                        onValueChange = { videoUrlInput = it.take(1000) },
                        label = { Text("Video URL (HTTP/HTTPS MP4 / WebM / Firebase)") },
                        placeholder = { Text("https://.../video.mp4") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("community_chat_video_url_input")
                    )
                    OutlinedTextField(
                        value = videoCaptionInput,
                        onValueChange = { videoCaptionInput = it.take(500) },
                        label = { Text("Caption (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanedUrl = videoUrlInput.trim()
                        if (isValidVideoWebUrl(cleanedUrl)) {
                            viewModel.sendCommunityMessage(
                                communityId = community.id,
                                text = videoCaptionInput.trim(),
                                videoUrl = cleanedUrl,
                                messageType = "VIDEO",
                                replyTo = replyTarget
                            )
                            messageInput = ""
                            replyTarget = null
                            showVideoUrlDialog = false
                        }
                    },
                    enabled = isValidVideoWebUrl(videoUrlInput)
                ) { Text("Send") }
            },
            dismissButton = {
                TextButton(onClick = { showVideoUrlDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (reportMsgTarget != null) {
        val target = reportMsgTarget!!
        ReportContentDialog(
            targetLabel = "Community Message",
            onDismiss = { reportMsgTarget = null },
            onSubmit = { reason ->
                reportMsgTarget = null
                viewModel.submitReport("MESSAGE", target.id, community.id, "${target.senderName}: ${target.text.take(80)}", reason)
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        when (messagesState) {
            is UiState.Loading -> Box(Modifier.weight(1f).fillMaxWidth()) { CircleLoadingState("Connecting to real-time chat...") }
            is UiState.Error -> Box(Modifier.weight(1f).padding(16.dp)) { CircleErrorCard(messagesState.message) }
            is UiState.Success -> {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (messagesState.data.size >= 50) {
                        item {
                            TextButton(
                                onClick = { viewModel.loadMoreCommunityMessages() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Load earlier messages")
                            }
                        }
                    }
                    if (messagesState.data.isEmpty()) {
                        item {
                            Text(
                                "Real-time chat for ${community.name}. Say hello to your private circle!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp)
                            )
                        }
                    }
                    items(messagesState.data, key = { it.id }) { msg ->
                        val isMine = msg.senderId == viewModel.currentUserId
                        val isAnn = msg.messageType == "ANNOUNCEMENT"
                        val bmp = rememberBase64Bitmap(msg.mediaData)

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    isAnn -> MaterialTheme.colorScheme.secondaryContainer
                                    isMine -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.surface
                                },
                                border = if (!isMine && !isAnn) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                                modifier = Modifier.fillMaxWidth(0.84f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    val textColor = when {
                                        isAnn -> MaterialTheme.colorScheme.onSecondaryContainer
                                        isMine -> MaterialTheme.colorScheme.onPrimary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isAnn) "Announcement · ${msg.senderName}" else msg.senderName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = textColor.copy(alpha = 0.85f)
                                        )
                                        Text(
                                            text = formatTimestampShort(msg.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = textColor.copy(alpha = 0.65f)
                                        )
                                    }
                                    if (!msg.replyToSnippet.isNullOrBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "↪ ${msg.replyToSnippet}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = textColor.copy(alpha = 0.75f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val chatVideoUrl = remember(msg.videoUrl, msg.text) {
                                        extractPlayableVideoUrl(msg.videoUrl, msg.text)
                                    }
                                    val isVideoMessage = msg.messageType == "VIDEO" || chatVideoUrl != null
                                    if (isVideoMessage) {
                                        Spacer(Modifier.height(6.dp))
                                        CircleInlineVideoPlayer(
                                            videoUrl = chatVideoUrl,
                                            thumbnailBase64 = msg.mediaData,
                                            cornerRadius = 10.dp,
                                            onExpandFullscreen = { posMs: Long ->
                                                fullscreenVideoStartMs = posMs
                                                fullscreenVideoMsg = chatVideoUrl to msg
                                            }
                                        )
                                    } else if (bmp != null) {
                                        Spacer(Modifier.height(6.dp))
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Chat image",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                    if (msg.text.isNotBlank() && msg.text.trim() != chatVideoUrl) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = textColor)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (!msg.reaction.isNullOrBlank()) {
                                            Surface(shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.12f)) {
                                                Text(msg.reaction, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                        listOf("👍", "❤️", "🎉").forEach { emoji ->
                                            Text(
                                                text = emoji,
                                                modifier = Modifier.clickable {
                                                    viewModel.reactToCommunityMessage(community.id, msg.id, emoji)
                                                }
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                        Icon(
                                            Icons.AutoMirrored.Filled.Reply,
                                            contentDescription = "Reply",
                                            tint = textColor.copy(alpha = 0.8f),
                                            modifier = Modifier.size(16.dp).clickable { replyTarget = msg }
                                        )
                                        if (!isMine) {
                                            Icon(
                                                Icons.Default.Flag,
                                                contentDescription = "Report message",
                                                tint = textColor.copy(alpha = 0.7f),
                                                modifier = Modifier.size(15.dp).clickable { reportMsgTarget = msg }
                                            )
                                        }
                                        if (isMine || isAdmin) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Delete message",
                                                tint = textColor.copy(alpha = 0.8f),
                                                modifier = Modifier.size(16.dp).clickable {
                                                    viewModel.deleteCommunityMessage(community.id, msg.id)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                if (replyTarget != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Replying to ${replyTarget!!.senderName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        TextButton(onClick = { replyTarget = null }) { Text("Cancel") }
                    }
                }
                if (isAdmin) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(6.dp))
                        Text("Admin Announcement", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        Switch(checked = sendAsAnnouncement, onCheckedChange = { sendAsAnnouncement = it })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Send photo")
                    }
                    IconButton(
                        onClick = { showVideoUrlDialog = true },
                        modifier = Modifier.testTag("community_chat_attach_video")
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = "Send video URL")
                    }
                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it.take(2000) },
                        placeholder = { Text("Message ${community.name}...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("community_chat_input")
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (messageInput.isNotBlank()) {
                                val detectedVideoUrl = extractPlayableVideoUrl(null, messageInput)
                                viewModel.sendCommunityMessage(
                                    communityId = community.id,
                                    text = messageInput,
                                    videoUrl = detectedVideoUrl,
                                    messageType = when {
                                        sendAsAnnouncement && isAdmin -> "ANNOUNCEMENT"
                                        detectedVideoUrl != null -> "VIDEO"
                                        else -> "TEXT"
                                    },
                                    replyTo = replyTarget
                                )
                                messageInput = ""
                                replyTarget = null
                            }
                        },
                        modifier = Modifier.testTag("community_chat_send")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityGalleryTab(
    postsState: UiState<List<CommunityPost>>,
    isAdmin: Boolean,
    viewModel: CircleViewModel
) {
    var filter by remember { mutableStateOf("ALL") }
    var viewerPost by remember { mutableStateOf<CommunityPost?>(null) }

    if (viewerPost != null) {
        val post = viewerPost!!
        val videoUrl = extractPlayableVideoUrl(post.videoUrl, post.caption)
        if (post.postType == "VIDEO" || post.postType == "SHORT_VIDEO" || videoUrl != null) {
            NativeVideoPlayerDialog(
                videoUrl = videoUrl,
                thumbnailBase64 = post.mediaData,
                caption = post.caption,
                onDismiss = { viewerPost = null }
            )
        } else {
            val bmp = rememberBase64Bitmap(post.mediaData)
            if (bmp != null) {
                FullScreenMediaViewerDialog(
                    bitmap = bmp,
                    caption = post.caption,
                    sizeInfo = "${post.mediaSizeKb} KB · ${post.postType}",
                    onDismiss = { viewerPost = null },
                    onDownloadSuccess = { viewModel.showMessage(it) }
                )
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL" to "All Media", "PHOTO" to "Photos", "AI_ART" to "AI Studio").forEach { (key, label) ->
                FilterChip(selected = filter == key, onClick = { filter = key }, label = { Text(label) })
            }
        }
        Spacer(Modifier.height(10.dp))

        when (postsState) {
            is UiState.Loading -> CircleLoadingState("Loading private media gallery...")
            is UiState.Error -> CircleErrorCard(postsState.message)
            is UiState.Success -> {
                val mediaPosts = postsState.data.filter { post ->
                    !post.mediaData.isNullOrBlank() && (filter == "ALL" || post.postType == filter)
                }
                if (mediaPosts.isEmpty()) {
                    CircleEmptyState(
                        title = "Private Gallery is Empty",
                        subtitle = "Photos and AI artwork posted in this community are automatically organized here with member-only access."
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(mediaPosts, key = { it.id }) { post ->
                            val bmp = rememberBase64Bitmap(post.mediaData)
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clickable { viewerPost = post }
                            ) {
                                Box(Modifier.fillMaxSize()) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Gallery item",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                                    ) {
                                        Text(
                                            text = "${post.mediaSizeKb} KB",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (isAdmin || post.authorId == viewModel.currentUserId) {
                                        IconButton(
                                            onClick = { viewModel.deletePost(post) },
                                            modifier = Modifier.align(Alignment.TopEnd)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete media", tint = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityMembersTab(
    community: Community,
    membersState: UiState<List<CommunityMember>>,
    joinRequests: List<com.example.data.model.CommunityJoinRequest>,
    isOwner: Boolean,
    isCoAdmin: Boolean,
    viewModel: CircleViewModel,
    onOpenPrivateChat: (String) -> Unit
) {
    var reportMember by remember { mutableStateOf<CommunityMember?>(null) }

    if (reportMember != null) {
        val m = reportMember!!
        ReportContentDialog(
            targetLabel = "User ${m.displayName}",
            onDismiss = { reportMember = null },
            onSubmit = { reason ->
                reportMember = null
                viewModel.submitReport("USER", m.userId, community.id, "${m.displayName} (@${m.username})", reason)
            }
        )
    }

    when (membersState) {
        is UiState.Loading -> CircleLoadingState("Loading member directory...")
        is UiState.Error -> Box(Modifier.padding(16.dp)) { CircleErrorCard(membersState.message) }
        is UiState.Success -> {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if ((isOwner || isCoAdmin) && joinRequests.isNotEmpty()) {
                    item {
                        Text("Pending Join Requests (${joinRequests.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                    }
                    items(joinRequests, key = { "req_${it.userId}" }) { req ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(req.displayName, req.avatarData, size = 40.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text("@${req.username}", style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(onClick = { viewModel.resolveJoinRequest(community, req, approve = false) }) { Text("Decline") }
                                Button(onClick = { viewModel.resolveJoinRequest(community, req, approve = true) }) { Text("Approve") }
                            }
                        }
                    }
                }
                item {
                    Text("Member Directory (${membersState.data.size})", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Roles: Owner · Admin/Co-Admin · Moderator · Member",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(membersState.data, key = { it.userId }) { member ->
                    val isMe = member.userId == viewModel.currentUserId
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                UserAvatar(member.displayName, member.avatarData, size = 44.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isMe) "${member.displayName} (You)" else member.displayName,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text("@${member.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                RolePill(member.role)
                            }
                            if (!isMe) {
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(onClick = {
                                        viewModel.openPrivateChatWith(member.userId, member.displayName, onOpenPrivateChat)
                                    }) {
                                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Message", style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (isOwner && member.role != "OWNER") {
                                        val isCurrentCoAdmin = member.role == "CO_ADMIN" || member.role == "ADMIN"
                                        val isMod = member.role == "MODERATOR"
                                        OutlinedButton(onClick = {
                                            viewModel.assignMemberRole(community, member.userId, if (isCurrentCoAdmin) "MEMBER" else "CO_ADMIN")
                                        }) {
                                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                if (isCurrentCoAdmin) "Remove Admin" else "Make Admin",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        OutlinedButton(onClick = {
                                            viewModel.assignMemberRole(community, member.userId, if (isMod) "MEMBER" else "MODERATOR")
                                        }) {
                                            Text(if (isMod) "Remove Mod" else "Make Mod", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    if ((isOwner && member.role != "OWNER") || (isCoAdmin && member.role in listOf("MEMBER", "MODERATOR"))) {
                                        IconButton(onClick = { viewModel.removeOrLeaveCommunity(community.id, member.userId) }) {
                                            Icon(Icons.Default.PersonRemove, contentDescription = "Remove member", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    IconButton(onClick = { viewModel.blockUser(member.userId, member.displayName) }) {
                                        Icon(Icons.Default.Block, contentDescription = "Block user", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { reportMember = member }) {
                                        Icon(Icons.Default.Flag, contentDescription = "Report user", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunitySettingsAndAdminTab(
    community: Community,
    secret: CommunitySecret?,
    isOwner: Boolean,
    viewModel: CircleViewModel,
    onLeftOrDeleted: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var editName by remember(community.id) { mutableStateOf(community.name) }
    var editDesc by remember(community.id) { mutableStateOf(community.description) }
    var editRules by remember(community.id) { mutableStateOf(community.rulesText) }
    var editVisibility by remember(community.id) { mutableStateOf(community.visibility) }
    var editApproval by remember(community.id) { mutableStateOf(community.joinApprovalRequired) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showReportCommunity by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${community.name}?") },
            text = { Text("This permanently deletes the community and revokes its invitation link and passcode. This action cannot be undone.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteCommunity(community.id, secret, onLeftOrDeleted)
                    }
                ) { Text("Delete Permanently") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showReportCommunity) {
        ReportContentDialog(
            targetLabel = "Community ${community.name}",
            onDismiss = { showReportCommunity = false },
            onSubmit = { reason ->
                showReportCommunity = false
                viewModel.submitReport("COMMUNITY", community.id, community.id, community.name, reason)
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("About & Rules", style = MaterialTheme.typography.titleLarge)
                Text(community.description.ifBlank { "No description set." }, style = MaterialTheme.typography.bodyMedium)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Community Rules", style = MaterialTheme.typography.titleSmall)
                Text(community.rulesText.ifBlank { "Be respectful and honor community privacy." }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (isOwner && secret != null) {
            val inviteLink = CryptoUtils.buildInviteLink(secret.inviteCode)
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Key, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text("Owner Access Vault", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        "Only you can view plain codes. Members verify against non-enumerable SHA-256 hashes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (secret.inviteRevoked) "Invitation Link (REVOKED)" else "Invitation Link", style = MaterialTheme.typography.labelSmall)
                                Text(if (secret.inviteRevoked) "Revoked — generate a new link below" else inviteLink, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFamily)
                            }
                            if (!secret.inviteRevoked) {
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString(inviteLink))
                                    viewModel.showMessage("Invite link copied!")
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy invite link")
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.revokeOrRegenerateInvite(community, secret, regenerateNew = false) },
                            enabled = !secret.inviteRevoked,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Revoke Link")
                        }
                        Button(
                            onClick = { viewModel.revokeOrRegenerateInvite(community, secret, regenerateNew = true) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Link")
                        }
                    }
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Unique Passcode", style = MaterialTheme.typography.labelSmall)
                                Text(secret.passcode, style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFamily)
                            }
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(secret.passcode))
                                viewModel.showMessage("Passcode copied!")
                            }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy passcode")
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { viewModel.regeneratePasscode(community, secret) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Regenerate Passcode")
                    }
                }
            }

            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Edit Community Settings", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(value = editName, onValueChange = { editName = it.take(80) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editDesc, onValueChange = { editDesc = it.take(600) }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editRules, onValueChange = { editRules = it.take(2000) }, label = { Text("Rules") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = editVisibility == "PUBLIC", onClick = { editVisibility = "PUBLIC" }, label = { Text("Public") })
                        FilterChip(selected = editVisibility == "PRIVATE", onClick = { editVisibility = "PRIVATE" }, label = { Text("Private") })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Require Admin Approval to Join", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = editApproval, onCheckedChange = { editApproval = it })
                    }
                    Button(
                        onClick = {
                            viewModel.updateCommunityInfo(
                                communityId = community.id,
                                name = editName,
                                description = editDesc,
                                category = community.category,
                                rulesText = editRules,
                                coverPreset = community.coverPreset,
                                visibility = editVisibility,
                                joinApprovalRequired = editApproval
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Settings") }
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Community")
                    }
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { showReportCommunity = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Report Circle")
                }
                OutlinedButton(
                    onClick = { viewModel.removeOrLeaveCommunity(community.id, viewModel.currentUserId, onLeftOrDeleted) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Leave Circle")
                }
            }
        }
    }
}
