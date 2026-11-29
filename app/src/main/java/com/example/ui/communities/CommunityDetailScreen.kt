package com.example.ui.communities

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.CameraCaptureHelper
import com.example.core.CloudStorageUploader
import com.example.core.CryptoUtils
import com.example.core.MediaUtils
import com.example.data.model.Community
import com.example.data.model.CommunityMember
import com.example.data.model.CommunityMessage
import com.example.data.model.CommunityPost
import com.example.data.model.CommunitySecret
import com.example.data.model.FriendRecord
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.ui.components.ChatAttachmentSheet
import com.example.ui.components.CircleEmptyState
import com.example.ui.components.CircleErrorCard
import com.example.ui.components.CircleInlineVideoPlayer
import com.example.ui.components.CircleLoadingState
import com.example.ui.components.CircleMediaImage
import com.example.ui.components.CommentsBottomSheet
import com.example.ui.components.CommunityCoverBanner
import com.example.ui.components.FileAttachmentCard
import com.example.ui.components.FullScreenCloudMediaDialog
import com.example.ui.components.NativeVideoPlayerDialog
import com.example.ui.components.PostCard
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.RolePill
import com.example.ui.components.UserAvatar
import com.example.ui.components.extractPlayableVideoUrl
import com.example.ui.components.formatChatListTime
import com.example.ui.components.isValidVideoWebUrl
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.CircleViewModel
import kotlinx.coroutines.launch

private data class ContributorStat(
    val userId: String,
    val displayName: String,
    val avatarData: String?,
    val role: String,
    val postsCount: Int,
    val messagesCount: Int
) {
    val total: Int get() = postsCount + messagesCount
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val friendsState by viewModel.friendsState.collectAsStateWithLifecycle()

    val memberships = (membershipsState as? UiState.Success)?.data ?: emptyList()
    val friends = (friendsState as? UiState.Success)?.data ?: emptyList()
    val savedIds = remember(savedState) {
        ((savedState as? UiState.Success)?.data ?: emptyList()).map { it.postId }.toSet()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Feed", "Chat", "Gallery", "Members", "Admin")
    var activeCommentPost by remember { mutableStateOf<CommunityPost?>(null) }
    var showGroupInfoSheet by remember { mutableStateOf(false) }
    var showAddFriendsDialog by remember { mutableStateOf(false) }
    var showReportCommunityDialog by remember { mutableStateOf(false) }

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
            is UiState.Loading -> CircleLoadingState("Opening community...")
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
                    val membersList = (membersState as? UiState.Success)?.data ?: emptyList()
                    val postsList = (postsState as? UiState.Success)?.data ?: emptyList()
                    val messagesList = (messagesState as? UiState.Success)?.data ?: emptyList()
                    val existingMemberIds = remember(membersList) { membersList.map { it.userId }.toSet() }

                    val currentMember = membersList.firstOrNull { it.userId == viewModel.currentUserId }
                    val isOwner = community.ownerId == viewModel.currentUserId
                    val isCoAdmin = community.coAdminId == viewModel.currentUserId || currentMember?.role == "CO_ADMIN"
                    val isAdmin = isOwner || isCoAdmin
                    val isMuted = currentMember?.muted == true
                    val canAddMembers = isOwner || isCoAdmin || (!isMuted && community.visibility == "PUBLIC" && community.allowMembersToAddMembers)

                    // Lightweight Activity Analytics computed cleanly from live community streams
                    val analytics = remember(membersList, postsList, messagesList) {
                        val cutoffMs = System.currentTimeMillis() - 86_400_000L
                        val postsToday = postsList.count { (it.createdAt?.toDate()?.time ?: 0L) >= cutoffMs }
                        val messagesToday = messagesList.count { (it.createdAt?.toDate()?.time ?: 0L) >= cutoffMs }
                        val postCounts = postsList.groupingBy { it.authorId }.eachCount()
                        val msgCounts = messagesList.groupingBy { it.senderId }.eachCount()
                        val activeUids = (postCounts.keys + msgCounts.keys).filter { it.isNotBlank() }
                        val activeCount = activeUids.size.coerceAtLeast(if (membersList.isNotEmpty()) 1 else 0)
                        val memberMap = membersList.associateBy { it.userId }
                        val topContributors = activeUids.map { uid ->
                            val mem = memberMap[uid]
                            val fallbackName = postsList.firstOrNull { it.authorId == uid }?.authorName
                                ?: messagesList.firstOrNull { it.senderId == uid }?.senderName
                                ?: "Member"
                            ContributorStat(
                                userId = uid,
                                displayName = mem?.displayName ?: fallbackName,
                                avatarData = mem?.avatarData,
                                role = mem?.role ?: "MEMBER",
                                postsCount = postCounts[uid] ?: 0,
                                messagesCount = msgCounts[uid] ?: 0
                            )
                        }.sortedByDescending { it.total }.take(3)
                        Triple(activeCount, postsToday to messagesToday, topContributors)
                    }
                    val activeMembersCount = analytics.first
                    val (postsTodayCount, messagesTodayCount) = analytics.second
                    val topContributors = analytics.third

                    if (showAddFriendsDialog) {
                        AddFriendsToCommunityDialog(
                            community = community,
                            friends = friends,
                            existingMemberIds = existingMemberIds,
                            viewModel = viewModel,
                            onDismiss = {
                                showAddFriendsDialog = false
                                viewModel.clearFriendSearch()
                            }
                        )
                    }

                    if (showReportCommunityDialog) {
                        ReportContentDialog(
                            targetLabel = "Community ${community.name}",
                            onDismiss = { showReportCommunityDialog = false },
                            onSubmit = { reason ->
                                showReportCommunityDialog = false
                                viewModel.submitReport("COMMUNITY", community.id, community.id, community.name, reason)
                            }
                        )
                    }

                    // Telegram-Style Group Info, Admin Controls & Activity Analytics Sheet
                    if (showGroupInfoSheet) {
                        ModalBottomSheet(
                            onDismissRequest = { showGroupInfoSheet = false },
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 18.dp, vertical = 6.dp)
                                    .navigationBarsPadding(),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Cover & Header
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(124.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                ) {
                                    CommunityCoverBanner(
                                        coverPreset = community.coverPreset,
                                        coverData = community.coverData,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.44f))
                                    )
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = community.name,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            RolePill(community.visibility)
                                            if (community.adminOnlyMode) RolePill("ADMIN_ONLY")
                                        }
                                        Text(
                                            text = "${community.category} · ${community.memberCount} members · ${community.postCount} posts",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White.copy(alpha = 0.9f)
                                        )
                                    }
                                }

                                // Quick Actions Bar
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (canAddMembers) {
                                        Button(
                                            onClick = {
                                                showGroupInfoSheet = false
                                                showAddFriendsDialog = true
                                            },
                                            modifier = Modifier.weight(1f).testTag("group_info_add_friends_btn")
                                        ) {
                                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Add Friends")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            showGroupInfoSheet = false
                                            selectedTab = 3
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Members (${membersList.size})")
                                    }
                                    if (!isOwner) {
                                        IconButton(
                                            onClick = {
                                                showGroupInfoSheet = false
                                                showReportCommunityDialog = true
                                            }
                                        ) {
                                            Icon(Icons.Default.Flag, contentDescription = "Report community", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                // Member Activity Analytics Card
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Analytics,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                "Community Activity Analytics",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            AnalyticsMetricTile(
                                                value = "$activeMembersCount",
                                                label = "Active Members",
                                                modifier = Modifier.weight(1f)
                                            )
                                            AnalyticsMetricTile(
                                                value = "${postsTodayCount + messagesTodayCount}",
                                                label = "Activity Today",
                                                modifier = Modifier.weight(1f)
                                            )
                                            AnalyticsMetricTile(
                                                value = "${postsList.size + messagesList.size}",
                                                label = "Total Items",
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Text(
                                            text = "Last 24h: $postsTodayCount posts · $messagesTodayCount chat messages",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (topContributors.isNotEmpty()) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            Text(
                                                "Top Contributors",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            topContributors.forEachIndexed { idx, stat ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "#${idx + 1}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.width(26.dp)
                                                    )
                                                    UserAvatar(stat.displayName, stat.avatarData, size = 32.dp)
                                                    Spacer(Modifier.width(8.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            stat.displayName,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            "${stat.postsCount} posts · ${stat.messagesCount} msgs",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    RolePill(stat.role)
                                                }
                                            }
                                        }
                                    }
                                }

                                // Quick Owner/Admin Permission Toggles inside Group Info Sheet
                                if (isOwner || isCoAdmin) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.AdminPanelSettings,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    "Admin Quick Controls",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("Admin-Only Mode", style = MaterialTheme.typography.titleSmall)
                                                    Text(
                                                        if (community.adminOnlyMode) "Locked: only Owner & Co-Admins can chat or post."
                                                        else "Unlocked: all non-muted members can chat & post.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Switch(
                                                    checked = community.adminOnlyMode,
                                                    onCheckedChange = { adminOnly ->
                                                        viewModel.updateCommunityPermissions(
                                                            communityId = community.id,
                                                            adminOnlyMode = adminOnly,
                                                            allowMembersToAddMembers = community.allowMembersToAddMembers
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("group_info_admin_only_switch")
                                                )
                                            }
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("Allow Members to Add Others", style = MaterialTheme.typography.titleSmall)
                                                    Text(
                                                        if (community.allowMembersToAddMembers) "Members can add friends directly."
                                                        else "Only Owner & Co-Admins can add new members.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Switch(
                                                    checked = community.allowMembersToAddMembers,
                                                    onCheckedChange = { allowAdd ->
                                                        viewModel.updateCommunityPermissions(
                                                            communityId = community.id,
                                                            adminOnlyMode = community.adminOnlyMode,
                                                            allowMembersToAddMembers = allowAdd
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("group_info_allow_add_switch")
                                                )
                                            }
                                        }
                                    }
                                }

                                // About & Rules Summary
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("About", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        community.description.ifBlank { "No community description set." },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (community.rulesText.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text("Rules", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            community.rulesText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }

                    // Telegram-Style Compact Top Bar
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("community_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showGroupInfoSheet = true }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                                    .testTag("community_header_info_trigger"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CommunityCoverBanner(
                                    coverPreset = community.coverPreset,
                                    coverData = community.coverData,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = community.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (community.visibility == "PRIVATE") {
                                            Icon(
                                                Icons.Default.Lock,
                                                contentDescription = "Private community",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        if (community.adminOnlyMode) {
                                            Icon(
                                                Icons.Default.AdminPanelSettings,
                                                contentDescription = "Admin-only mode",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        if (isMuted) {
                                            Icon(
                                                Icons.Default.VolumeOff,
                                                contentDescription = "You are muted",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${community.memberCount} members · $activeMembersCount active",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (canAddMembers) {
                                IconButton(
                                    onClick = { showAddFriendsDialog = true },
                                    modifier = Modifier.testTag("community_topbar_add_friends")
                                ) {
                                    Icon(
                                        Icons.Default.PersonAdd,
                                        contentDescription = "Add friends to community",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showGroupInfoSheet = true },
                                modifier = Modifier.testTag("community_topbar_info")
                            ) {
                                Icon(Icons.Default.Info, contentDescription = "Community info and analytics")
                            }
                            if (!isOwner) {
                                IconButton(
                                    onClick = { showReportCommunityDialog = true },
                                    modifier = Modifier.testTag("community_topbar_report")
                                ) {
                                    Icon(
                                        Icons.Default.Flag,
                                        contentDescription = "Report community",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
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
                            isMuted = isMuted,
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
                            isMuted = isMuted,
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
                            canAddMembers = canAddMembers,
                            viewModel = viewModel,
                            onOpenAddFriends = { showAddFriendsDialog = true },
                            onOpenPrivateChat = onOpenPrivateChat
                        )
                        4 -> CommunitySettingsAndAdminTab(
                            community = community,
                            secret = secret,
                            isOwner = isOwner,
                            isCoAdmin = isCoAdmin,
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
private fun AnalyticsMetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AddFriendsToCommunityDialog(
    community: Community,
    friends: List<FriendRecord>,
    existingMemberIds: Set<String>,
    viewModel: CircleViewModel,
    onDismiss: () -> Unit
) {
    val friendSearchState by viewModel.friendSearchResults.collectAsStateWithLifecycle()
    var addQuery by remember { mutableStateOf("") }
    var addedUids by remember { mutableStateOf(setOf<String>()) }

    val availableFriends = remember(friends, existingMemberIds, addedUids) {
        friends.filter { !existingMemberIds.contains(it.friendUid) && !addedUids.contains(it.friendUid) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Friends to ${community.name}") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (availableFriends.isNotEmpty()) {
                    Text(
                        "Your Friends",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 170.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(availableFriends, key = { it.friendUid }) { friend ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(friend.displayName, friend.avatarData, size = 36.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            friend.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "@${friend.username}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val target = PublicProfile(
                                                id = friend.friendUid,
                                                userId = friend.friendUid,
                                                username = friend.username,
                                                displayName = friend.displayName,
                                                avatarData = friend.avatarData
                                            )
                                            addedUids = addedUids + friend.friendUid
                                            viewModel.addMemberToCommunity(community, target)
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("add_friend_${friend.friendUid}")
                                    ) {
                                        Text("Add", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Text(
                    "Or Search by Name / @username",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = addQuery,
                    onValueChange = {
                        addQuery = it
                        viewModel.searchFriends(it)
                    },
                    placeholder = { Text("Type name or @username...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("community_add_member_search")
                )
                if (addQuery.trim().removePrefix("@").trim().isEmpty()) {
                    if (availableFriends.isEmpty()) {
                        Text(
                            "Type a name or @username to add someone. For privacy, non-friend accounts are never suggested until you type.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    when (val s = friendSearchState) {
                        is UiState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Searching accounts...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        is UiState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        is UiState.Success -> {
                            val candidates = s.data.filter { !existingMemberIds.contains(it.userId) && !addedUids.contains(it.userId) }
                            if (candidates.isEmpty()) {
                                Text("No new matching users found.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(candidates, key = { it.userId }) { person ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                UserAvatar(person.displayName, person.avatarData, size = 36.dp)
                                                Spacer(Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(person.displayName, style = MaterialTheme.typography.titleSmall)
                                                    Text("@${person.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                Button(
                                                    onClick = {
                                                        addedUids = addedUids + person.userId
                                                        viewModel.addMemberToCommunity(community, person)
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                                ) { Text("Add", style = MaterialTheme.typography.labelSmall) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun CommunityFeedTab(
    community: Community,
    postsState: UiState<List<CommunityPost>>,
    memberships: List<com.example.data.model.UserMembership>,
    savedIds: Set<String>,
    isAdmin: Boolean,
    isMuted: Boolean,
    viewModel: CircleViewModel,
    onOpenComments: (CommunityPost) -> Unit
) {
    var search by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize()) {
        if (!isAdmin && (community.adminOnlyMode || isMuted)) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        if (isMuted) Icons.Default.VolumeOff else Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isMuted) "You have been muted by an admin and cannot post or comment right now."
                        else "Admin-Only Mode: Only community admins can post or chat right now.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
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
                            subtitle = "Use the Create tab to publish photos, videos, updates, announcements, or AI artwork into ${community.name}."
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
                                onDoubleTapLike = { viewModel.likeCommunityPostIfNeeded(post) },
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
    isMuted: Boolean,
    viewModel: CircleViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val canChat = isAdmin || (!community.adminOnlyMode && !isMuted)

    var messageInput by remember { mutableStateOf("") }
    var sendAsAnnouncement by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<CommunityMessage?>(null) }
    var deleteMsgConfirm by remember { mutableStateOf<CommunityMessage?>(null) }
    var reportMsgTarget by remember { mutableStateOf<CommunityMessage?>(null) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showVideoUrlDialog by remember { mutableStateOf(false) }
    var fullscreenVideoMsg by remember { mutableStateOf<Pair<String?, CommunityMessage>?>(null) }
    var fullscreenVideoStartMs by remember { mutableLongStateOf(0L) }
    var fullscreenImageMsg by remember { mutableStateOf<CommunityMessage?>(null) }
    var isUploadingMedia by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    var uploadStatusText by remember { mutableStateOf<String?>(null) }
    var failedUploadMessage by remember { mutableStateOf<String?>(null) }
    var retryUploadAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingCameraPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraVideoUri by remember { mutableStateOf<Uri?>(null) }

    fun uploadAndSendPhoto(uri: Uri) {
        if (!canChat) return
        scope.launch {
            isUploadingMedia = true
            failedUploadMessage = null
            retryUploadAction = null
            uploadProgress = 0.1f
            uploadStatusText = "Uploading photo to cloud..."
            CloudStorageUploader.uploadImageUri(
                context = context,
                uri = uri,
                folderPath = "communities/${community.id}/chat/images",
                onProgress = { uploadProgress = it }
            ).onSuccess { uploaded ->
                viewModel.sendCommunityMessage(
                    communityId = community.id,
                    text = messageInput,
                    mediaData = uploaded.downloadUrl,
                    messageType = "IMAGE",
                    replyTo = replyTarget
                )
                messageInput = ""
                replyTarget = null
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Cloud photo upload failed."
                failedUploadMessage = msg
                retryUploadAction = { uploadAndSendPhoto(uri) }
                viewModel.showMessage(msg)
            }
            isUploadingMedia = false
            uploadStatusText = null
        }
    }

    fun uploadAndSendVideo(uri: Uri) {
        if (!canChat) return
        scope.launch {
            isUploadingMedia = true
            failedUploadMessage = null
            retryUploadAction = null
            uploadProgress = 0.05f
            uploadStatusText = "Preparing video for cloud upload..."
            MediaUtils.validateAndExtractVideoMeta(context, uri)
                .onSuccess { meta ->
                    val persistedUri = Uri.parse(meta.uriString)
                    uploadStatusText = "Uploading video to cloud..."
                    CloudStorageUploader.uploadVideoUri(
                        context = context,
                        sourceUri = persistedUri,
                        folderPath = "communities/${community.id}/chat/videos",
                        durationSec = meta.durationSec,
                        thumbnailBase64 = meta.thumbnailBase64,
                        onProgress = { uploadProgress = it }
                    ).onSuccess { cloud ->
                        viewModel.sendCommunityMessage(
                            communityId = community.id,
                            text = messageInput,
                            mediaData = cloud.thumbnailDownloadUrl ?: meta.thumbnailBase64,
                            videoUrl = cloud.videoDownloadUrl,
                            messageType = "VIDEO",
                            replyTo = replyTarget
                        )
                        messageInput = ""
                        replyTarget = null
                    }.onFailure { err ->
                        val msg = err.localizedMessage ?: "Cloud video upload failed."
                        failedUploadMessage = msg
                        retryUploadAction = { uploadAndSendVideo(persistedUri) }
                        viewModel.showMessage(msg)
                    }
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Unable to attach video."
                    failedUploadMessage = msg
                    viewModel.showMessage(msg)
                }
            isUploadingMedia = false
            uploadStatusText = null
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) uploadAndSendPhoto(uri)
    }

    val communityVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) uploadAndSendVideo(uri)
    }

    val cameraPhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = pendingCameraPhotoUri
        pendingCameraPhotoUri = null
        if (saved && uri != null) uploadAndSendPhoto(uri)
    }

    val cameraVideoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { saved ->
        val uri = pendingCameraVideoUri
        pendingCameraVideoUri = null
        if (saved && uri != null) uploadAndSendVideo(uri)
    }

    fun uploadAndSendFile(uri: Uri) {
        if (!canChat) return
        scope.launch {
            isUploadingMedia = true
            failedUploadMessage = null
            retryUploadAction = null
            uploadProgress = 0.1f
            uploadStatusText = "Uploading document to cloud..."
            CloudStorageUploader.uploadFileUri(
                context = context,
                uri = uri,
                folderPath = "communities/${community.id}/chat/files",
                onProgress = { uploadProgress = it }
            ).onSuccess { uploaded ->
                viewModel.sendCommunityMessage(
                    communityId = community.id,
                    text = messageInput,
                    fileUrl = uploaded.downloadUrl,
                    fileName = uploaded.fileName,
                    fileSizeKb = uploaded.sizeKb,
                    messageType = "FILE",
                    replyTo = replyTarget
                )
                messageInput = ""
                replyTarget = null
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Cloud file upload failed."
                failedUploadMessage = msg
                retryUploadAction = { uploadAndSendFile(uri) }
                viewModel.showMessage(msg)
            }
            isUploadingMedia = false
            uploadStatusText = null
        }
    }

    val communityFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && canChat) uploadAndSendFile(uri)
    }

    if (showAttachmentSheet && canChat) {
        ChatAttachmentSheet(
            onDismiss = { showAttachmentSheet = false },
            onTakePhoto = {
                CameraCaptureHelper.createPhotoUri(context)
                    .onSuccess { uri ->
                        pendingCameraPhotoUri = uri
                        cameraPhotoLauncher.launch(uri)
                    }
                    .onFailure { viewModel.showMessage("Unable to open camera.") }
            },
            onRecordVideo = {
                CameraCaptureHelper.createVideoUri(context)
                    .onSuccess { uri ->
                        pendingCameraVideoUri = uri
                        cameraVideoLauncher.launch(uri)
                    }
                    .onFailure { viewModel.showMessage("Unable to open video camera.") }
            },
            onPickGalleryPhoto = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onPickGalleryVideo = {
                communityVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            },
            onPickDocument = {
                communityFilePicker.launch(arrayOf("*/*"))
            },
            onPasteVideoLink = {
                showVideoUrlDialog = true
            }
        )
    }

    if (deleteMsgConfirm != null) {
        val target = deleteMsgConfirm!!
        AlertDialog(
            onDismissRequest = { deleteMsgConfirm = null },
            title = { Text("Delete Message?") },
            text = { Text("Remove this message from ${community.name} for everyone?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        deleteMsgConfirm = null
                        viewModel.deleteCommunityMessage(community.id, target.id)
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteMsgConfirm = null }) { Text("Cancel") }
            }
        )
    }

    if (fullscreenImageMsg != null && !fullscreenImageMsg!!.mediaData.isNullOrBlank()) {
        val m = fullscreenImageMsg!!
        FullScreenCloudMediaDialog(
            mediaSource = m.mediaData!!,
            caption = m.text,
            sizeInfo = community.name,
            onDismiss = { fullscreenImageMsg = null },
            onDownloadSuccess = { viewModel.showMessage(it) }
        )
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
            title = { Text("Share Cloud Video") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            showVideoUrlDialog = false
                            communityVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("community_chat_pick_device_video")
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick & Upload Video from Device")
                    }
                    Text(
                        "Or paste a direct HTTPS video link:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = videoUrlInput,
                        onValueChange = { videoUrlInput = it.take(1000) },
                        label = { Text("Video URL (HTTPS MP4 / WebM / Firebase)") },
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
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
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
                                "Real-time chat for ${community.name}. Swipe right on any message to reply!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp, horizontal = 8.dp)
                            )
                        }
                    }
                    items(messagesState.data, key = { it.id }) { msg ->
                        val isMine = msg.senderId == viewModel.currentUserId
                        val isAnn = msg.messageType == "ANNOUNCEMENT"
                        val bubbleShape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomStart = if (isMine) 16.dp else 4.dp,
                            bottomEnd = if (isMine) 4.dp else 16.dp
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(msg.id, canChat) {
                                    if (!canChat) return@pointerInput
                                    var totalDrag = 0f
                                    detectHorizontalDragGestures(
                                        onDragEnd = {
                                            if (totalDrag > 75f) replyTarget = msg
                                            totalDrag = 0f
                                        },
                                        onDragCancel = { totalDrag = 0f }
                                    ) { _, dragAmount ->
                                        if (dragAmount > 0f) totalDrag += dragAmount
                                    }
                                },
                            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                        ) {
                            Surface(
                                shape = bubbleShape,
                                color = when {
                                    isAnn -> MaterialTheme.colorScheme.secondaryContainer
                                    isMine -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.surface
                                },
                                border = if (!isMine && !isAnn) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                                modifier = Modifier.fillMaxWidth(0.84f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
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
                                            color = if (isMine) textColor.copy(alpha = 0.88f) else MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = formatChatListTime(msg.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = textColor.copy(alpha = 0.65f)
                                        )
                                    }
                                    if (!msg.replyToSnippet.isNullOrBlank()) {
                                        Spacer(Modifier.height(5.dp))
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.Black.copy(alpha = if (isMine) 0.16f else 0.06f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(3.dp)
                                                        .height(22.dp)
                                                        .clip(RoundedCornerShape(2.dp))
                                                        .background(if (isMine) textColor else MaterialTheme.colorScheme.primary)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = msg.replyToSnippet,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = textColor.copy(alpha = 0.86f),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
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
                                    } else if (!msg.fileUrl.isNullOrBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        FileAttachmentCard(
                                            fileUrl = msg.fileUrl,
                                            fileName = msg.fileName,
                                            fileSizeKb = msg.fileSizeKb,
                                            onError = { viewModel.showMessage(it) }
                                        )
                                    } else if (!msg.mediaData.isNullOrBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        CircleMediaImage(
                                            source = msg.mediaData,
                                            contentDescription = "Chat image",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(175.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { fullscreenImageMsg = msg }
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
                                        if (canChat) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Reply,
                                                contentDescription = "Reply",
                                                tint = textColor.copy(alpha = 0.82f),
                                                modifier = Modifier.size(16.dp).clickable { replyTarget = msg }
                                            )
                                        }
                                        if (!isMine) {
                                            Icon(
                                                Icons.Default.Flag,
                                                contentDescription = "Report message",
                                                tint = textColor.copy(alpha = 0.72f),
                                                modifier = Modifier.size(15.dp).clickable { reportMsgTarget = msg }
                                            )
                                        }
                                        if (isMine || isAdmin) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Delete message",
                                                tint = textColor.copy(alpha = 0.82f),
                                                modifier = Modifier.size(16.dp).clickable { deleteMsgConfirm = msg }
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

        // WhatsApp / Telegram-Style Bottom Composer
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
            if (!canChat) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        if (isMuted) Icons.Default.VolumeOff else Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = if (isMuted) "You have been muted by an admin. You can read messages but cannot reply."
                        else "Admin-Only Mode is active. Only community admins can send messages.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
                    if (isUploadingMedia) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                uploadStatusText ?: "Uploading cloud media...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            LinearProgressIndicator(
                                progress = { uploadProgress.coerceIn(0.05f, 1f) },
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                            )
                        }
                    } else if (!failedUploadMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = failedUploadMessage!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                retryUploadAction?.let { retry ->
                                    TextButton(onClick = retry) {
                                        Text("Retry", fontWeight = FontWeight.Bold)
                                    }
                                }
                                IconButton(
                                    onClick = { failedUploadMessage = null; retryUploadAction = null },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss upload error", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    if (replyTarget != null) {
                        val rt = replyTarget!!
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Replying to ${rt.senderName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        rt.text.ifBlank { rt.fileName ?: rt.messageType },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { replyTarget = null },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    if (isAdmin) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(6.dp))
                            Text("Admin Announcement", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                            Switch(checked = sendAsAnnouncement, onCheckedChange = { sendAsAnnouncement = it })
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showAttachmentSheet = true },
                            enabled = !isUploadingMedia,
                            modifier = Modifier.testTag("community_chat_attach_sheet")
                        ) {
                            Icon(
                                Icons.Default.AddCircleOutline,
                                contentDescription = "Attach camera, gallery, or document",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedTextField(
                            value = messageInput,
                            onValueChange = { messageInput = it.take(2000) },
                            placeholder = { Text("Message ${community.name}...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.weight(1f).testTag("community_chat_input")
                        )
                        IconButton(
                            onClick = {
                                CameraCaptureHelper.createPhotoUri(context)
                                    .onSuccess { uri ->
                                        pendingCameraPhotoUri = uri
                                        cameraPhotoLauncher.launch(uri)
                                    }
                                    .onFailure { viewModel.showMessage("Unable to open camera.") }
                            },
                            enabled = !isUploadingMedia,
                            modifier = Modifier.testTag("community_chat_quick_camera")
                        ) {
                            Icon(
                                Icons.Default.CameraAlt,
                                contentDescription = "Quick camera photo",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        ) {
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
                                enabled = !isUploadingMedia && messageInput.isNotBlank(),
                                modifier = Modifier.testTag("community_chat_send")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send message",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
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
        } else if (!post.mediaData.isNullOrBlank()) {
            FullScreenCloudMediaDialog(
                mediaSource = post.mediaData,
                caption = post.caption,
                sizeInfo = "${post.mediaSizeKb} KB · ${post.postType}",
                onDismiss = { viewerPost = null },
                onDownloadSuccess = { viewModel.showMessage(it) }
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL" to "All Media", "PHOTO" to "Photos", "VIDEO" to "Videos", "AI_ART" to "AI Studio").forEach { (key, label) ->
                FilterChip(selected = filter == key, onClick = { filter = key }, label = { Text(label) })
            }
        }
        Spacer(Modifier.height(10.dp))

        when (postsState) {
            is UiState.Loading -> CircleLoadingState("Loading media gallery...")
            is UiState.Error -> CircleErrorCard(postsState.message)
            is UiState.Success -> {
                val mediaPosts = postsState.data.filter { post ->
                    val hasMedia = !post.mediaData.isNullOrBlank() || !post.videoUrl.isNullOrBlank()
                    val matchesFilter = when (filter) {
                        "ALL" -> true
                        "VIDEO" -> post.postType == "VIDEO" || post.postType == "SHORT_VIDEO" || !post.videoUrl.isNullOrBlank()
                        else -> post.postType == filter
                    }
                    hasMedia && matchesFilter
                }
                if (mediaPosts.isEmpty()) {
                    CircleEmptyState(
                        title = "Gallery is Empty",
                        subtitle = "Photos, videos, and AI artwork posted in this community are automatically organized here."
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(mediaPosts, key = { it.id }) { post ->
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clickable { viewerPost = post }
                            ) {
                                Box(Modifier.fillMaxSize()) {
                                    CircleMediaImage(
                                        source = post.mediaData,
                                        contentDescription = "Gallery item",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (post.postType == "VIDEO" || post.postType == "SHORT_VIDEO" || !post.videoUrl.isNullOrBlank()) {
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.6f),
                                            shape = CircleShape,
                                            modifier = Modifier.align(Alignment.Center).size(34.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.Videocam, contentDescription = "Video", tint = Color.White, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                    if (isAdmin || post.authorId == viewModel.currentUserId) {
                                        IconButton(
                                            onClick = { viewModel.deletePost(post) },
                                            modifier = Modifier.align(Alignment.TopEnd).size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete media", tint = Color.White, modifier = Modifier.size(16.dp))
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
    canAddMembers: Boolean,
    viewModel: CircleViewModel,
    onOpenAddFriends: () -> Unit,
    onOpenPrivateChat: (String) -> Unit
) {
    var reportMember by remember { mutableStateOf<CommunityMember?>(null) }
    var transferTarget by remember { mutableStateOf<CommunityMember?>(null) }

    if (transferTarget != null) {
        val target = transferTarget!!
        AlertDialog(
            onDismissRequest = { transferTarget = null },
            title = { Text("Transfer Ownership?") },
            text = {
                Text(
                    "Transfer full ownership of ${community.name} to ${target.displayName} (@${target.username})?\n\n" +
                        "They will gain full Owner controls (including Access Vault & deleting the community), and your role will become Co-Admin."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val t = target
                        transferTarget = null
                        viewModel.transferCommunityOwnership(community, t)
                    },
                    modifier = Modifier.testTag("confirm_transfer_ownership_btn")
                ) { Text("Transfer Ownership") }
            },
            dismissButton = { TextButton(onClick = { transferTarget = null }) { Text("Cancel") } }
        )
    }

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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Members (${membersState.data.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Hierarchy: Owner · Co-Admin · Moderator · Member",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canAddMembers) {
                            Button(
                                onClick = onOpenAddFriends,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("community_add_member_button")
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Friends", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                items(membersState.data, key = { it.userId }) { member ->
                    val isMe = member.userId == viewModel.currentUserId
                    val canMuteOrRemove = (isOwner && member.role != "OWNER") ||
                        (isCoAdmin && member.role in listOf("MEMBER", "MODERATOR"))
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
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (member.muted) RolePill("MUTED")
                                    RolePill(member.role)
                                }
                            }
                            if (!isMe) {
                                if (canMuteOrRemove) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(
                                                Icons.Default.VolumeOff,
                                                contentDescription = null,
                                                tint = if (member.muted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = if (member.muted) "Restricted (Muted from Chat & Posts)" else "Mute / Restrict Member",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (member.muted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = member.muted,
                                            onCheckedChange = { wantMuted ->
                                                viewModel.setMemberMuted(community.id, member, wantMuted)
                                            },
                                            modifier = Modifier.testTag("toggle_mute_${member.userId}")
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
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
                                                if (isCurrentCoAdmin) "Remove Co-Admin" else "Make Co-Admin",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                        OutlinedButton(onClick = {
                                            viewModel.assignMemberRole(community, member.userId, if (isMod) "MEMBER" else "MODERATOR")
                                        }) {
                                            Text(if (isMod) "Remove Mod" else "Make Mod", style = MaterialTheme.typography.labelSmall)
                                        }
                                        OutlinedButton(
                                            onClick = { transferTarget = member },
                                            modifier = Modifier.testTag("transfer_ownership_${member.userId}")
                                        ) {
                                            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Transfer Owner", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    if (canMuteOrRemove) {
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
    isCoAdmin: Boolean,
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

        if (isOwner || isCoAdmin) {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Granular Permission Controls", style = MaterialTheme.typography.titleLarge)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Admin-Only Mode", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (community.adminOnlyMode) "Locked: only Owner & Co-Admins can post or chat."
                                else "Unlocked: all non-muted members can post and chat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = community.adminOnlyMode,
                            onCheckedChange = { adminOnly ->
                                viewModel.updateCommunityPermissions(
                                    communityId = community.id,
                                    adminOnlyMode = adminOnly,
                                    allowMembersToAddMembers = community.allowMembersToAddMembers
                                )
                            },
                            modifier = Modifier.testTag("community_allow_all_chat_switch")
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow Members to Add Others", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (community.allowMembersToAddMembers) "Both admins and members can add new people."
                                else "Restricted: only Owner & Co-Admins can add new members.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = community.allowMembersToAddMembers,
                            onCheckedChange = { allowAdd ->
                                viewModel.updateCommunityPermissions(
                                    communityId = community.id,
                                    adminOnlyMode = community.adminOnlyMode,
                                    allowMembersToAddMembers = allowAdd
                                )
                            },
                            modifier = Modifier.testTag("community_allow_member_add_switch")
                        )
                    }
                }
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
                    Text("Report")
                }
                OutlinedButton(
                    onClick = {
                        viewModel.removeOrLeaveCommunity(community.id, viewModel.currentUserId, onLeftOrDeleted)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Leave")
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
