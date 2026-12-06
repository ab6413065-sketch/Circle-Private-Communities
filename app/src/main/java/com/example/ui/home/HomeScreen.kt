package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PublicProfile
import com.example.data.model.StoryItem
import com.example.data.model.UiState
import com.example.data.model.UnifiedFeedItem
import com.example.ui.components.ActiveUploadsBanner
import com.example.ui.components.CircleEmptyState
import com.example.ui.components.CircleInlineVideoPlayer
import com.example.ui.components.CircleLogoMark
import com.example.ui.components.CircleMediaImage
import com.example.ui.components.GlassCard
import com.example.ui.components.MultiStoryViewerDialog
import com.example.ui.components.RolePill
import com.example.ui.components.StoryAvatarWithRing
import com.example.ui.components.UnifiedCommentsBottomSheet
import com.example.ui.components.UnifiedPostCard
import com.example.ui.components.UserAvatar
import com.example.ui.components.UserProfilePreviewDialog
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.MidnightIndigo
import com.example.ui.theme.RoyalEmeraldBright
import com.example.ui.viewmodel.CircleViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: CircleViewModel,
    onOpenCommunity: (String) -> Unit,
    onOpenPrivateChat: (String) -> Unit,
    onNavigateToMessenger: () -> Unit,
    onNavigateToCreate: (Int) -> Unit,
    onNavigateToProfile: () -> Unit = {}
) {
    val unifiedFeed by viewModel.unifiedFeedState.collectAsStateWithLifecycle()
    val storyGroups by viewModel.storyGroupsState.collectAsStateWithLifecycle()
    val storyGroupsByAuthor by viewModel.activeStoryGroupsByAuthorState.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val membershipsState by viewModel.membershipsState.collectAsStateWithLifecycle()
    val savedPostsState by viewModel.savedPostsState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.globalAnnouncementsState.collectAsStateWithLifecycle()
    val commentsState by viewModel.activePostCommentsState.collectAsStateWithLifecycle()
    val friendsState by viewModel.friendsState.collectAsStateWithLifecycle()
    val followingState by viewModel.followingState.collectAsStateWithLifecycle()
    val privateChatsState by viewModel.privateChatsState.collectAsStateWithLifecycle()
    val unreadNotifCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val pendingStoryDeepLink by viewModel.pendingDeepLinkStoryAuthorId.collectAsStateWithLifecycle()
    val pendingPostDeepLink by viewModel.pendingDeepLinkPostId.collectAsStateWithLifecycle()

    val myProfile = (userProfileState as? UiState.Success)?.data
    val myStoryGroup = storyGroupsByAuthor[viewModel.currentUserId]
    val otherStoryGroups = remember(storyGroups, viewModel.currentUserId) {
        storyGroups.filter { it.authorId != viewModel.currentUserId }
    }
    val memberships = (membershipsState as? UiState.Success)?.data ?: emptyList()
    val savedIds = (savedPostsState as? UiState.Success)?.data?.map { it.postId }?.toSet() ?: emptySet()
    val announcements = (announcementsState as? UiState.Success)?.data ?: emptyList()
    val friends = (friendsState as? UiState.Success)?.data ?: emptyList()
    val friendUidSet = remember(friends) { friends.map { it.friendUid }.toSet() }
    val followingUidSet = remember(followingState) {
        ((followingState as? UiState.Success)?.data ?: emptyList()).map { it.userId }.toSet()
    }
    val privateChats = (privateChatsState as? UiState.Success)?.data ?: emptyList()

    var selectedFilter by remember { mutableIntStateOf(0) } // 0 = For You, 1 = Friends, 2 = Communities
    var activeHashtagFilter by remember { mutableStateOf<String?>(null) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var activeCommentItem by remember { mutableStateOf<UnifiedFeedItem?>(null) }
    var viewingStoryAuthorId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingStoryDeepLink, storyGroupsByAuthor) {
        val targetAuthor = pendingStoryDeepLink
        if (!targetAuthor.isNullOrBlank() && storyGroupsByAuthor.containsKey(targetAuthor)) {
            viewingStoryAuthorId = targetAuthor
            viewModel.setDeepLinkStoryAuthor(null)
        }
    }

    LaunchedEffect(pendingPostDeepLink, unifiedFeed) {
        val targetPostId = pendingPostDeepLink
        if (!targetPostId.isNullOrBlank() && unifiedFeed.isNotEmpty()) {
            val matched = unifiedFeed.firstOrNull {
                it.id == targetPostId || it.socialPost?.id == targetPostId || it.communityPost?.id == targetPostId
            }
            if (matched != null) {
                activeCommentItem = matched
                if (matched.socialPost != null) viewModel.openSocialComments(matched.socialPost.id)
                else if (matched.communityPost != null) viewModel.openComments(matched.communityPost.communityId, matched.communityPost.id)
                viewModel.setDeepLinkPostId(null)
            }
        }
    }

    val trendingTags = remember(unifiedFeed) {
        unifiedFeed.flatMap { it.tags }
            .map { it.trim().removePrefix("#").lowercase() }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(8)
            .map { it.key }
    }

    val filteredFeed = remember(unifiedFeed, selectedFilter, activeHashtagFilter, friendUidSet, followingUidSet, viewModel.currentUserId) {
        val base = when (selectedFilter) {
            1 -> unifiedFeed.filter {
                it.source == "SOCIAL" && (it.authorId == viewModel.currentUserId || friendUidSet.contains(it.authorId) || followingUidSet.contains(it.authorId))
            }
            2 -> unifiedFeed.filter { it.source == "COMMUNITY" }
            else -> unifiedFeed
        }
        val tagFilter = activeHashtagFilter?.lowercase()
        if (tagFilter.isNullOrBlank()) base
        else base.filter { item -> item.tags.any { it.equals(tagFilter, ignoreCase = true) } }
    }

    val activeViewingGroup = viewingStoryAuthorId?.let { storyGroupsByAuthor[it] }
    if (activeViewingGroup != null) {
        MultiStoryViewerDialog(
            group = activeViewingGroup,
            currentUserId = viewModel.currentUserId,
            onViewed = { story -> viewModel.markStoryViewed(story) },
            onReact = { story, emoji -> viewModel.reactToStory(story, emoji) },
            onReplyMessage = { story ->
                viewingStoryAuthorId = null
                if (story.authorId != viewModel.currentUserId) {
                    viewModel.openPrivateChatWith(story.authorId, story.authorName) { chatId -> onOpenPrivateChat(chatId) }
                }
            },
            onReplyInline = { story, text -> viewModel.replyToStoryInline(story, text) },
            onDelete = { story -> viewModel.deleteStory(story.id) },
            onAddStory = { onNavigateToCreate(5) },
            onDismiss = { viewingStoryAuthorId = null }
        )
    } else if (viewingStoryAuthorId != null) {
        LaunchedEffect(viewingStoryAuthorId) { viewingStoryAuthorId = null }
    }

    if (activeCommentItem != null) {
        val target = activeCommentItem!!
        UnifiedCommentsBottomSheet(
            commentCount = target.commentCount,
            commentsEnabled = target.commentsEnabled,
            commentsState = commentsState,
            onDismiss = {
                activeCommentItem = null
                viewModel.closeComments()
            },
            onAddComment = { text, replyTo ->
                if (target.socialPost != null) {
                    viewModel.addSocialComment(target.socialPost, text, replyTo)
                } else if (target.communityPost != null) {
                    viewModel.addComment(target.communityPost.communityId, target.communityPost, text, replyTo)
                }
            }
        )
    }

    if (showNotificationsSheet) {
        val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
        val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
        var notifFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Unread, 2 = Social, 3 = Chats
        val filteredNotifs = remember(notifications, notifFilter) {
            when (notifFilter) {
                1 -> notifications.filter { !it.read }
                2 -> notifications.filter {
                    it.type in listOf("LIKE", "COMMENT", "REPLY", "FRIEND_REQUEST", "FRIEND_ACCEPTED", "FOLLOW", "STORY_REACTION", "STORY_REPLY", "POST")
                }
                3 -> notifications.filter { it.type in listOf("MESSAGE", "COMMUNITY_MESSAGE", "INVITE") }
                else -> notifications
            }
        }
        ModalBottomSheet(onDismissRequest = { showNotificationsSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Notifications", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = if (unreadNotifCount > 0) "$unreadNotifCount unread updates" else "All caught up",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (unreadNotifCount > 0) {
                        TextButton(
                            onClick = { viewModel.markAllNotificationsRead() },
                            modifier = Modifier.testTag("notifications_mark_all_read")
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mark all read")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = listOf("All", "Unread ($unreadNotifCount)", "Social", "Chats")
                    items(chips.size) { idx ->
                        FilterChip(
                            selected = notifFilter == idx,
                            onClick = { notifFilter = idx },
                            label = { Text(chips[idx], style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (filteredNotifs.isEmpty()) {
                    Text(
                        if (notifFilter == 1) "No unread notifications right now."
                        else "You're all caught up. Likes, comments, story reactions, friend requests, messages, and community alerts appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(380.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filteredNotifs, key = { it.id }) { notif ->
                            val (typeIcon, typeTint) = when (notif.type.uppercase()) {
                                "LIKE" -> Icons.Default.Favorite to CrimsonError
                                "COMMENT", "REPLY" -> Icons.Default.ChatBubble to MaterialTheme.colorScheme.primary
                                "FRIEND_REQUEST", "FRIEND_ACCEPTED", "FOLLOW", "FOLLOW_REQUEST", "FOLLOW_ACCEPTED" -> Icons.Default.PersonAdd to RoyalEmeraldBright
                                "STORY_REACTION", "STORY_REPLY" -> Icons.Default.AutoAwesome to ChampagneGoldBright
                                "MESSAGE" -> Icons.Default.ChatBubble to MaterialTheme.colorScheme.secondary
                                "COMMUNITY_MESSAGE", "INVITE" -> Icons.Default.Groups to MaterialTheme.colorScheme.primary
                                "ANNOUNCEMENT" -> Icons.Default.Campaign to ChampagneGoldBright
                                else -> Icons.Default.Notifications to MaterialTheme.colorScheme.primary
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (notif.read) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                border = BorderStroke(
                                    1.dp,
                                    if (notif.read) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.markNotificationRead(notif.id)
                                        showNotificationsSheet = false
                                        when (notif.type.uppercase()) {
                                            "MESSAGE" -> {
                                                if (!notif.targetId.isNullOrBlank()) onOpenPrivateChat(notif.targetId)
                                                else onNavigateToMessenger()
                                            }
                                            "INVITE", "COMMUNITY_MESSAGE" -> {
                                                val commId = notif.secondaryTargetId ?: notif.targetId
                                                if (!commId.isNullOrBlank()) onOpenCommunity(commId)
                                                else onNavigateToMessenger()
                                            }
                                            "FRIEND_REQUEST", "FRIEND_ACCEPTED", "FOLLOW", "FOLLOW_REQUEST", "FOLLOW_ACCEPTED" -> onNavigateToProfile()
                                            "STORY_REPLY" -> {
                                                if (!notif.targetId.isNullOrBlank() && notif.targetId.contains("_")) {
                                                    onOpenPrivateChat(notif.targetId)
                                                } else if (storyGroupsByAuthor.containsKey(viewModel.currentUserId)) {
                                                    viewingStoryAuthorId = viewModel.currentUserId
                                                } else {
                                                    onNavigateToMessenger()
                                                }
                                            }
                                            "STORY_REACTION" -> {
                                                val authorTarget = notif.secondaryTargetId?.takeIf { storyGroupsByAuthor.containsKey(it) }
                                                    ?: viewModel.currentUserId.takeIf { storyGroupsByAuthor.containsKey(it) }
                                                if (authorTarget != null) {
                                                    viewingStoryAuthorId = authorTarget
                                                }
                                            }
                                            "COMMENT", "REPLY", "LIKE" -> {
                                                if (!notif.secondaryTargetId.isNullOrBlank()) {
                                                    onOpenCommunity(notif.secondaryTargetId)
                                                } else if (!notif.targetId.isNullOrBlank()) {
                                                    viewModel.setDeepLinkPostId(notif.targetId)
                                                }
                                            }
                                        }
                                    }
                                    .testTag("notification_item_${notif.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(modifier = Modifier.size(44.dp)) {
                                        UserAvatar(
                                            displayName = notif.senderName.ifBlank { "CIRCLE" },
                                            avatarData = notif.senderAvatarData,
                                            size = 40.dp
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier
                                                .size(20.dp)
                                                .align(Alignment.BottomEnd)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = typeIcon,
                                                    contentDescription = null,
                                                    tint = typeTint,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = notif.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (notif.read) FontWeight.Medium else FontWeight.Bold,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!notif.read) {
                                                Spacer(Modifier.width(6.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary)
                                                )
                                            }
                                        }
                                        if (notif.body.isNotBlank()) {
                                            Text(
                                                text = notif.body,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                formatTimestampShort(notif.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (notif.senderUsername.isNotBlank()) {
                                                Text(
                                                    "@${notif.senderUsername}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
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
        }
    }

    if (showSearchSheet) {
        val publicCommunitiesState by viewModel.publicCommunitiesState.collectAsStateWithLifecycle()
        val outgoingReqState by viewModel.outgoingFriendRequestsState.collectAsStateWithLifecycle()
        val friendSearchState by viewModel.friendSearchResults.collectAsStateWithLifecycle()
        val publicCommunities = (publicCommunitiesState as? UiState.Success)?.data ?: emptyList()
        val outgoingReqToUids = remember(outgoingReqState) {
            ((outgoingReqState as? UiState.Success)?.data ?: emptyList()).map { it.toUid }.toSet()
        }
        var searchQuery by remember { mutableStateOf("") }
        var searchTab by remember { mutableIntStateOf(0) } // 0 People, 1 Communities, 2 Posts & Videos
        var previewPerson by remember { mutableStateOf<PublicProfile?>(null) }
        var reportPerson by remember { mutableStateOf<PublicProfile?>(null) }

        if (reportPerson != null) {
            val target = reportPerson!!
            com.example.ui.components.ReportContentDialog(
                targetLabel = "User ${target.displayName}",
                onDismiss = { reportPerson = null },
                onSubmit = { reason ->
                    reportPerson = null
                    viewModel.submitReport("USER", target.userId, null, "${target.displayName} (@${target.username})", reason)
                }
            )
        }

        if (previewPerson != null) {
            val person = previewPerson!!
            val isFriend = friendUidSet.contains(person.userId)
            val isFollowing = followingUidSet.contains(person.userId)
            val reqPending = outgoingReqToUids.contains(person.userId)
            val personStoryGroup = storyGroupsByAuthor[person.userId]
            UserProfilePreviewDialog(
                profile = person,
                isFriend = isFriend,
                isFollowing = isFollowing,
                isRequestPending = reqPending,
                onSendFriendRequest = { viewModel.sendFriendRequest(person) },
                onToggleFollow = {
                    if (isFollowing) viewModel.unfollowUser(person.userId)
                    else viewModel.followUser(person)
                },
                onMessage = {
                    previewPerson = null
                    showSearchSheet = false
                    viewModel.clearFriendSearch()
                    viewModel.openPrivateChatWith(person.userId, person.displayName, onOpenPrivateChat)
                },
                onDismiss = { previewPerson = null },
                onReport = {
                    previewPerson = null
                    reportPerson = person
                },
                hasActiveStory = personStoryGroup != null && personStoryGroup.stories.isNotEmpty(),
                hasUnseenStory = personStoryGroup?.hasUnseen == true,
                onViewStory = if (personStoryGroup != null && personStoryGroup.stories.isNotEmpty()) {
                    {
                        previewPerson = null
                        showSearchSheet = false
                        viewingStoryAuthorId = person.userId
                    }
                } else null
            )
        }

        ModalBottomSheet(onDismissRequest = {
            showSearchSheet = false
            viewModel.clearFriendSearch()
        }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("Explore & Search CIRCLE", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        viewModel.searchFriends(it)
                    },
                    placeholder = { Text("Type name or @username, community, or #tag...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("global_search_input")
                )
                Spacer(Modifier.height(10.dp))
                ScrollableTabRow(selectedTabIndex = searchTab, edgePadding = 0.dp) {
                    Tab(selected = searchTab == 0, onClick = { searchTab = 0 }, text = { Text("People") })
                    Tab(selected = searchTab == 1, onClick = { searchTab = 1 }, text = { Text("Communities") })
                    Tab(selected = searchTab == 2, onClick = { searchTab = 2 }, text = { Text("Posts & Videos") })
                }
                Spacer(Modifier.height(10.dp))
                val q = searchQuery.trim().lowercase()
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    when (searchTab) {
                        0 -> {
                            // STRICT SEARCH PRIVACY: Zero pre-populated user lists or suggestions when search box is empty
                            if (q.removePrefix("@").trim().isEmpty()) {
                                item {
                                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                            Column {
                                                Text("Private Friend Search", style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "Type a person's name or @username above to find their profile and send a friend request. No user accounts are listed until you search.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                when (val s = friendSearchState) {
                                    is UiState.Loading -> {
                                        item {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                                Spacer(Modifier.width(10.dp))
                                                Text("Searching CIRCLE accounts...", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                    is UiState.Error -> {
                                        item { Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                                    }
                                    is UiState.Success -> {
                                        if (s.data.isEmpty()) {
                                            item {
                                                Text(
                                                    "No accounts matched \"$searchQuery\". Check the spelling or @username.",
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        } else {
                                            items(s.data, key = { it.userId }) { person ->
                                                val isFriend = friendUidSet.contains(person.userId)
                                                val isFollowing = followingUidSet.contains(person.userId)
                                                val reqPending = outgoingReqToUids.contains(person.userId)
                                                GlassCard(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { previewPerson = person },
                                                    cornerRadius = 16.dp
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        val personStory = storyGroupsByAuthor[person.userId]
                                                        StoryAvatarWithRing(
                                                            displayName = person.displayName,
                                                            avatarData = person.avatarData,
                                                            size = 44.dp,
                                                            hasActiveStory = personStory != null && personStory.stories.isNotEmpty(),
                                                            hasUnseenStory = personStory?.hasUnseen == true,
                                                            online = person.isEffectivelyOnline(),
                                                            profileFrame = person.profileFrame,
                                                            onClick = if (personStory != null && personStory.stories.isNotEmpty()) {
                                                                {
                                                                    showSearchSheet = false
                                                                    viewingStoryAuthorId = person.userId
                                                                }
                                                            } else null
                                                        )
                                                        Spacer(Modifier.width(10.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(person.displayName, style = MaterialTheme.typography.titleSmall)
                                                            val presence = person.presenceSubtitle()
                                                            Text(
                                                                if (presence.isNotBlank()) "@${person.username} · $presence" else "@${person.username}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = if (person.isEffectivelyOnline()) RoyalEmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                        if (!isFriend && !reqPending) {
                                                            IconButton(onClick = { viewModel.sendFriendRequest(person) }) {
                                                                Icon(Icons.Default.PersonAdd, contentDescription = "Send Friend Request", tint = MaterialTheme.colorScheme.primary)
                                                            }
                                                        } else if (reqPending) {
                                                            RolePill("PENDING")
                                                        } else {
                                                            RolePill("FRIENDS")
                                                        }
                                                        Spacer(Modifier.width(4.dp))
                                                        OutlinedButton(
                                                            onClick = { previewPerson = person },
                                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                        ) { Text("Profile", style = MaterialTheme.typography.labelSmall) }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        1 -> {
                            val joinedIds = memberships.map { it.communityId }.toSet()
                            val matchingComms = publicCommunities.filter {
                                q.isBlank() || it.name.lowercase().contains(q) || it.category.lowercase().contains(q)
                            }
                            if (matchingComms.isEmpty()) {
                                item { Text("No public communities found yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            } else {
                                items(matchingComms, key = { it.id }) { comm ->
                                    val joined = joinedIds.contains(comm.id)
                                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(comm.name, style = MaterialTheme.typography.titleSmall)
                                                    RolePill(comm.visibility)
                                                }
                                                Text(
                                                    "${comm.category} · ${comm.memberCount} members",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (joined) {
                                                OutlinedButton(onClick = {
                                                    showSearchSheet = false
                                                    onOpenCommunity(comm.id)
                                                }) { Text("Open") }
                                            } else {
                                                Button(onClick = {
                                                    viewModel.joinPublicCommunity(comm) { id ->
                                                        showSearchSheet = false
                                                        onOpenCommunity(id)
                                                    }
                                                }) { Text(if (comm.joinApprovalRequired) "Request" else "Join") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            val matchingPosts = unifiedFeed.filter {
                                q.isBlank() ||
                                    it.caption.lowercase().contains(q) ||
                                    it.authorName.lowercase().contains(q) ||
                                    it.tags.any { t -> t.lowercase().contains(q) }
                            }
                            if (matchingPosts.isEmpty()) {
                                item { Text("No matching posts or videos.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            } else {
                                items(matchingPosts.take(25), key = { it.id }) { p ->
                                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text(p.authorName, style = MaterialTheme.typography.titleSmall)
                                                RolePill(p.postType)
                                            }
                                            Text(
                                                p.caption.ifBlank { p.pollQuestion ?: "Media post" },
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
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
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("home_feed_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Glass Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircleLogoMark(size = 38.dp)
                    Column {
                        Text(
                            text = "CIRCLE",
                            style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.8.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Your People. Your Private Space.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showSearchSheet = true },
                        modifier = Modifier.testTag("home_search_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = "Search and explore")
                    }
                    IconButton(onClick = { viewModel.refreshHomeFeed() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh feed")
                    }
                    IconButton(
                        onClick = { showNotificationsSheet = true },
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotifCount > 0) {
                                    Badge(containerColor = CrimsonError) {
                                        Text(
                                            if (unreadNotifCount > 9) "9+" else "$unreadNotifCount",
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                        }
                    }
                }
            }
        }

        // Live Instagram-style Background Upload Queue Progress Banner
        item(key = "active_uploads_banner") {
            ActiveUploadsBanner()
        }

        // 24-Hour Stories Row (Grouped per user, live seen/unseen rings)
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                // Current user's Story slot (shows own active story ring + quick '+' add badge)
                item(key = "your_story_slot") {
                    val hasMyActiveStory = myStoryGroup != null && myStoryGroup.stories.isNotEmpty()
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(72.dp)
                            .clickable {
                                if (hasMyActiveStory) {
                                    viewingStoryAuthorId = viewModel.currentUserId
                                } else {
                                    onNavigateToCreate(5)
                                }
                            }
                            .testTag("add_story_button")
                    ) {
                        Box(
                            modifier = Modifier.size(64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasMyActiveStory) {
                                StoryAvatarWithRing(
                                    displayName = myProfile?.displayName ?: myStoryGroup!!.authorName,
                                    avatarData = myProfile?.avatarData ?: myStoryGroup!!.authorAvatarData,
                                    size = 54.dp,
                                    hasActiveStory = true,
                                    hasUnseenStory = myStoryGroup!!.hasUnseen,
                                    ringWidth = 2.5.dp,
                                    ringPadding = 2.5.dp
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (myProfile != null) {
                                        UserAvatar(myProfile.displayName, myProfile.avatarData, size = 56.dp)
                                    } else {
                                        Icon(Icons.Default.Add, contentDescription = "Add Story", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                                    }
                                }
                            }
                            // Quick '+' button to always allow posting a new story
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(22.dp)
                                    .clickable { onNavigateToCreate(5) }
                                    .testTag("add_story_plus_badge")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.Add,
                                        contentDescription = "Add Story",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (hasMyActiveStory) "Your Story" else "Add Story",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (hasMyActiveStory) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                // Friends, followed, and public users grouped 1 item per author
                items(otherStoryGroups, key = { it.authorId }) { group ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(72.dp)
                            .clickable { viewingStoryAuthorId = group.authorId }
                            .testTag("story_tray_user_${group.authorId}")
                    ) {
                        Box(
                            modifier = Modifier.size(64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            StoryAvatarWithRing(
                                displayName = group.authorName,
                                avatarData = group.authorAvatarData,
                                size = 54.dp,
                                hasActiveStory = true,
                                hasUnseenStory = group.hasUnseen,
                                ringWidth = 2.5.dp,
                                ringPadding = 2.5.dp
                            )
                            if (group.stories.size > 1) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (group.hasUnseen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(20.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${group.stories.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (group.hasUnseen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = group.authorName.substringBefore(" "),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (group.hasUnseen) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (group.hasUnseen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Global Announcements from Super Admin
        if (announcements.isNotEmpty()) {
            item {
                val top = announcements.first()
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Text(top.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                        Text(top.body, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Feed Filters: For You | Friends | Communities + Trending Hashtags
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedFilter == 0,
                        onClick = { selectedFilter = 0 },
                        label = { Text("For You") },
                        modifier = Modifier.testTag("filter_for_you")
                    )
                    FilterChip(
                        selected = selectedFilter == 1,
                        onClick = { selectedFilter = 1 },
                        label = { Text("Friends") },
                        modifier = Modifier.testTag("filter_friends")
                    )
                    FilterChip(
                        selected = selectedFilter == 2,
                        onClick = { selectedFilter = 2 },
                        label = { Text("Communities") },
                        modifier = Modifier.testTag("filter_communities")
                    )
                }
                if (trendingTags.isNotEmpty() || activeHashtagFilter != null) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (activeHashtagFilter != null) {
                            item(key = "clear_tag") {
                                FilterChip(
                                    selected = true,
                                    onClick = { activeHashtagFilter = null },
                                    label = { Text("#$activeHashtagFilter ✕", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        items(trendingTags.filter { !it.equals(activeHashtagFilter, ignoreCase = true) }, key = { "tag_$it" }) { tag ->
                            FilterChip(
                                selected = false,
                                onClick = { activeHashtagFilter = tag },
                                label = { Text("#$tag", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        // Feed Items
        if (filteredFeed.isEmpty()) {
            item {
                CircleEmptyState(
                    title = when (selectedFilter) {
                        1 -> "Connect With Friends"
                        2 -> "No Community Posts Yet"
                        else -> "Your CIRCLE Feed Awaits"
                    },
                    subtitle = when (selectedFilter) {
                        1 -> "Add friends or follow creators via Explore to see their posts, photos, videos, and polls here."
                        2 -> "Join public or private communities in Messenger to see their discussions right here."
                        else -> "Publish your first post, photo, short video, or poll — or explore public communities."
                    },
                    actionLabel = if (selectedFilter == 2) "Open Communities" else "Create First Post",
                    onAction = { if (selectedFilter == 2) onNavigateToMessenger() else onNavigateToCreate(0) }
                )
            }
        } else {
            items(filteredFeed, key = { it.id }) { item ->
                val rawPostId = item.socialPost?.id ?: item.communityPost?.id ?: item.id
                val canMod = item.communityId != null && memberships.any {
                    it.communityId == item.communityId && it.role in listOf("OWNER", "ADMIN", "CO_ADMIN", "MODERATOR")
                }
                val authorStoryGroup = storyGroupsByAuthor[item.authorId]
                val authorHasStory = authorStoryGroup != null && authorStoryGroup.stories.isNotEmpty()
                UnifiedPostCard(
                    item = item,
                    currentUserId = viewModel.currentUserId,
                    isSaved = savedIds.contains(rawPostId),
                    canModerate = canMod,
                    memberships = memberships,
                    privateChats = privateChats,
                    onCommunityClick = onOpenCommunity,
                    onLikeClick = {
                        item.socialPost?.let { viewModel.toggleSocialLike(it) }
                        item.communityPost?.let { viewModel.toggleLike(it) }
                    },
                    onDoubleTapLike = {
                        item.socialPost?.let { viewModel.likeSocialPostIfNeeded(it) }
                        item.communityPost?.let { viewModel.likeCommunityPostIfNeeded(it) }
                    },
                    onCommentClick = {
                        activeCommentItem = item
                        if (item.socialPost != null) viewModel.openSocialComments(item.socialPost.id)
                        else if (item.communityPost != null) viewModel.openComments(item.communityPost.communityId, item.communityPost.id)
                    },
                    onSaveClick = {
                        item.socialPost?.let { viewModel.toggleSaveSocialPost(it, savedIds.contains(it.id)) }
                        item.communityPost?.let { viewModel.toggleSavePost(it, savedIds.contains(it.id)) }
                    },
                    onPinClick = if (item.communityPost != null) {
                        { viewModel.togglePinPost(item.communityPost) }
                    } else null,
                    onEditSubmit = { newCaption, commentsEnabled ->
                        item.socialPost?.let { viewModel.editSocialPost(it.id, newCaption, commentsEnabled) }
                        item.communityPost?.let { viewModel.editCommunityPost(it.communityId, it.id, newCaption, commentsEnabled) }
                    },
                    onVotePoll = { optionIdx ->
                        item.socialPost?.let { viewModel.voteSocialPoll(it, optionIdx) }
                        item.communityPost?.let { viewModel.voteCommunityPoll(it, optionIdx) }
                    },
                    onDeleteClick = {
                        item.socialPost?.let { viewModel.deleteSocialPost(it) }
                        item.communityPost?.let { viewModel.deletePost(it) }
                    },
                    onHideClick = { viewModel.hideFeedItem(rawPostId) },
                    onShareToFeed = { note -> viewModel.sharePostToFeed(item, note) },
                    onShareToCommunity = { target ->
                        viewModel.publishPost(
                            communityId = target.communityId,
                            communityName = target.communityName,
                            caption = "Shared from ${item.authorName}: ${item.caption}",
                            postType = item.postType,
                            mediaData = item.mediaData,
                            videoUrl = item.videoUrl
                        )
                    },
                    onShareToChat = { chat ->
                        viewModel.sendPrivateMessage(
                            chat = chat,
                            text = "Shared post from ${item.authorName}: ${item.caption.take(180)}",
                            mediaData = item.mediaData,
                            videoUrl = item.videoUrl,
                            messageType = "SHARED_POST"
                        )
                        viewModel.showMessage("Shared to chat!")
                    },
                    onReportClick = { reason ->
                        viewModel.submitReport(
                            targetType = if (item.postType.contains("VIDEO")) "VIDEO" else "POST",
                            targetId = rawPostId,
                            communityId = item.communityId,
                            targetSummary = "${item.authorName}: ${item.caption.take(80)}",
                            reason = reason
                        )
                    },
                    onMessageToast = { viewModel.showMessage(it) },
                    authorHasActiveStory = authorHasStory,
                    authorHasUnseenStory = authorStoryGroup?.hasUnseen == true,
                    onAuthorAvatarClick = if (authorHasStory) {
                        { viewingStoryAuthorId = item.authorId }
                    } else null
                )
            }
        }
    }
}
