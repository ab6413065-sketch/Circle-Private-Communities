package com.example.ui.messages

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.CameraCaptureHelper
import com.example.core.CloudStorageUploader
import com.example.core.MediaUtils
import com.example.data.model.PrivateChat
import com.example.data.model.PrivateMessage
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.data.model.UserMembership
import com.example.data.model.UserStoryGroup
import com.example.ui.components.ChatAttachmentSheet
import com.example.ui.components.CircleEmptyState
import com.example.ui.components.CircleErrorCard
import com.example.ui.components.CircleInlineVideoPlayer
import com.example.ui.components.CircleLoadingState
import com.example.ui.components.CircleMediaImage
import com.example.ui.components.CommunityCoverBanner
import com.example.ui.components.FileAttachmentCard
import com.example.ui.components.FullScreenCloudMediaDialog
import com.example.ui.components.MultiStoryViewerDialog
import com.example.ui.components.NativeVideoPlayerDialog
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.RolePill
import com.example.ui.components.StoryAvatarWithRing
import com.example.ui.components.UserAvatar
import com.example.ui.components.UserProfilePreviewDialog
import com.example.ui.components.extractPlayableVideoUrl
import com.example.ui.components.formatChatListTime
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.CircleViewModel
import kotlinx.coroutines.launch

private enum class MessengerFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    PERSONAL("Personal"),
    COMMUNITIES("Communities"),
    ARCHIVED("Archived")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MessagesScreen(
    viewModel: CircleViewModel,
    initialInviteCode: String? = null,
    onConsumeInitialInvite: () -> Unit = {},
    onOpenChat: (String) -> Unit,
    onOpenCommunity: (String) -> Unit = {},
    onNavigateToCreateCommunity: () -> Unit = {}
) {
    val chatsState by viewModel.privateChatsState.collectAsStateWithLifecycle()
    val blockedState by viewModel.blockedUsersState.collectAsStateWithLifecycle()
    val membershipsState by viewModel.membershipsState.collectAsStateWithLifecycle()
    val publicCommunitiesState by viewModel.publicCommunitiesState.collectAsStateWithLifecycle()
    val friendSearchState by viewModel.friendSearchResults.collectAsStateWithLifecycle()
    val friendsState by viewModel.friendsState.collectAsStateWithLifecycle()
    val followingState by viewModel.followingState.collectAsStateWithLifecycle()
    val outgoingReqState by viewModel.outgoingFriendRequestsState.collectAsStateWithLifecycle()
    val discoverableState by viewModel.discoverableProfilesState.collectAsStateWithLifecycle()
    val storyGroupsByAuthor by viewModel.activeStoryGroupsByAuthorState.collectAsStateWithLifecycle()
    var viewingStoryAuthorId by remember { mutableStateOf<String?>(null) }

    val blockedIds = remember(blockedState) {
        ((blockedState as? UiState.Success)?.data ?: emptyList()).map { it.blockedUid }.toSet()
    }
    val friendUidSet = remember(friendsState) {
        ((friendsState as? UiState.Success)?.data ?: emptyList()).map { it.friendUid }.toSet()
    }
    val followingUidSet = remember(followingState) {
        ((followingState as? UiState.Success)?.data ?: emptyList()).map { it.userId }.toSet()
    }
    val outgoingReqUids = remember(outgoingReqState) {
        ((outgoingReqState as? UiState.Success)?.data ?: emptyList()).map { it.toUid }.toSet()
    }
    val profileByUid = remember(discoverableState) {
        ((discoverableState as? UiState.Success)?.data ?: emptyList()).associateBy { it.userId }
    }
    val memberships = (membershipsState as? UiState.Success)?.data ?: emptyList()
    val publicCommunities = (publicCommunitiesState as? UiState.Success)?.data ?: emptyList()

    var selectedFilter by rememberSaveable {
        mutableStateOf(if (!initialInviteCode.isNullOrBlank()) MessengerFilter.COMMUNITIES else MessengerFilter.ALL)
    }
    var searchQuery by remember { mutableStateOf("") }
    var archivedChatIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var showFabSheet by remember { mutableStateOf(false) }
    var showNewChatDialog by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var showJoinPrivateDialog by remember { mutableStateOf(!initialInviteCode.isNullOrBlank()) }
    var joinInput by remember { mutableStateOf(initialInviteCode ?: "") }
    var joinByInviteLink by remember { mutableStateOf(true) }
    var reportPerson by remember { mutableStateOf<PublicProfile?>(null) }

    LaunchedEffect(initialInviteCode) {
        if (!initialInviteCode.isNullOrBlank()) {
            selectedFilter = MessengerFilter.COMMUNITIES
            joinInput = initialInviteCode
            joinByInviteLink = true
            showJoinPrivateDialog = true
            onConsumeInitialInvite()
        }
    }

    val activeStoryGroup = viewingStoryAuthorId?.let { storyGroupsByAuthor[it] }
    if (activeStoryGroup != null) {
        MultiStoryViewerDialog(
            group = activeStoryGroup,
            currentUserId = viewModel.currentUserId,
            onViewed = { story -> viewModel.markStoryViewed(story) },
            onReact = { story, emoji -> viewModel.reactToStory(story, emoji) },
            onReplyMessage = { story ->
                viewingStoryAuthorId = null
                if (story.authorId != viewModel.currentUserId) {
                    viewModel.openPrivateChatWith(story.authorId, story.authorName) { chatId -> onOpenChat(chatId) }
                }
            },
            onReplyInline = { story, text -> viewModel.replyToStoryInline(story, text) },
            onDelete = { story -> viewModel.deleteStory(story.id) },
            onDismiss = { viewingStoryAuthorId = null }
        )
    } else if (viewingStoryAuthorId != null) {
        LaunchedEffect(viewingStoryAuthorId) { viewingStoryAuthorId = null }
    }

    if (reportPerson != null) {
        val target = reportPerson!!
        ReportContentDialog(
            targetLabel = "User ${target.displayName}",
            onDismiss = { reportPerson = null },
            onSubmit = { reason ->
                reportPerson = null
                viewModel.submitReport("USER", target.userId, null, "${target.displayName} (@${target.username})", reason)
            }
        )
    }

    if (showFabSheet) {
        ModalBottomSheet(onDismissRequest = { showFabSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Start Conversation", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                MessengerQuickActionItem(
                    icon = Icons.Default.AddComment,
                    title = "New Personal Chat",
                    subtitle = "Search by name or @username to message someone",
                    testTagName = "fab_action_new_chat"
                ) {
                    showFabSheet = false
                    showNewChatDialog = true
                }
                MessengerQuickActionItem(
                    icon = Icons.Default.GroupAdd,
                    title = "New Group Conversation",
                    subtitle = "Create a private multi-person group chat",
                    testTagName = "fab_action_new_group"
                ) {
                    showFabSheet = false
                    showNewGroupDialog = true
                }
                MessengerQuickActionItem(
                    icon = Icons.Default.Key,
                    title = "Join Private Circle",
                    subtitle = "Enter an invite link or SHA-256 verified passcode",
                    testTagName = "fab_action_join_key"
                ) {
                    showFabSheet = false
                    showJoinPrivateDialog = true
                }
                MessengerQuickActionItem(
                    icon = Icons.Default.Groups,
                    title = "Create Community",
                    subtitle = "Launch a Public hub or Private invite-only circle",
                    testTagName = "fab_action_create_community"
                ) {
                    showFabSheet = false
                    onNavigateToCreateCommunity()
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showNewChatDialog) {
        var chatSearchQuery by remember { mutableStateOf("") }
        var previewPerson by remember { mutableStateOf<PublicProfile?>(null) }

        if (previewPerson != null) {
            val person = previewPerson!!
            UserProfilePreviewDialog(
                profile = person,
                isFriend = friendUidSet.contains(person.userId),
                isFollowing = followingUidSet.contains(person.userId),
                isRequestPending = outgoingReqUids.contains(person.userId),
                onSendFriendRequest = { viewModel.sendFriendRequest(person) },
                onToggleFollow = {
                    if (followingUidSet.contains(person.userId)) viewModel.unfollowUser(person.userId)
                    else viewModel.followUser(person)
                },
                onMessage = {
                    previewPerson = null
                    showNewChatDialog = false
                    viewModel.clearFriendSearch()
                    viewModel.openPrivateChatWith(person.userId, person.displayName, onOpenChat)
                },
                onDismiss = { previewPerson = null },
                onReport = {
                    previewPerson = null
                    reportPerson = person
                }
            )
        }

        AlertDialog(
            onDismissRequest = {
                showNewChatDialog = false
                viewModel.clearFriendSearch()
            },
            title = { Text("Start Personal Chat") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = chatSearchQuery,
                        onValueChange = {
                            chatSearchQuery = it
                            viewModel.searchFriends(it)
                        },
                        placeholder = { Text("Search by name or @username...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_chat_search_input")
                    )
                    // STRICT SEARCH PRIVACY: Zero initial suggestions when search box is empty
                    if (chatSearchQuery.trim().removePrefix("@").trim().isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                Text(
                                    "Type a name or @username to find a user, view their profile, send a friend request, or start a chat.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        when (val s = friendSearchState) {
                            is UiState.Loading -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Searching accounts...", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            is UiState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            is UiState.Success -> {
                                val results = s.data.filter { !blockedIds.contains(it.userId) }
                                if (results.isEmpty()) {
                                    Text("No matching accounts found.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    LazyColumn(modifier = Modifier.height(230.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(results, key = { it.userId }) { person ->
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.fillMaxWidth().clickable { previewPerson = person }
                                            ) {
                                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    UserAvatar(person.displayName, person.avatarData, size = 38.dp, online = person.isEffectivelyOnline())
                                                    Spacer(Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(person.displayName, style = MaterialTheme.typography.titleSmall)
                                                        Text("@${person.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    TextButton(onClick = {
                                                        showNewChatDialog = false
                                                        viewModel.clearFriendSearch()
                                                        viewModel.openPrivateChatWith(person.userId, person.displayName, onOpenChat)
                                                    }) { Text("Chat") }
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
                TextButton(onClick = {
                    showNewChatDialog = false
                    viewModel.clearFriendSearch()
                }) { Text("Close") }
            }
        )
    }

    if (showNewGroupDialog) {
        var groupName by remember { mutableStateOf("") }
        var groupSearchQuery by remember { mutableStateOf("") }
        val selectedMembers = remember { mutableStateMapOf<String, String>() }
        AlertDialog(
            onDismissRequest = {
                showNewGroupDialog = false
                viewModel.clearFriendSearch()
            },
            title = { Text("Create Group Conversation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it.take(60) },
                        label = { Text("Group Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = groupSearchQuery,
                        onValueChange = {
                            groupSearchQuery = it
                            viewModel.searchFriends(it)
                        },
                        placeholder = { Text("Search members by name or @username...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("new_group_search_input")
                    )
                    if (selectedMembers.isNotEmpty()) {
                        Text(
                            "Selected (${selectedMembers.size}): ${selectedMembers.values.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (groupSearchQuery.trim().removePrefix("@").trim().isEmpty()) {
                        Text(
                            "Type a name or @username above to find people to add to your group.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        when (val s = friendSearchState) {
                            is UiState.Loading -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Searching...", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            is UiState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            is UiState.Success -> {
                                val results = s.data.filter { !blockedIds.contains(it.userId) }
                                if (results.isEmpty()) {
                                    Text("No matching accounts found.", style = MaterialTheme.typography.bodySmall)
                                } else {
                                    LazyColumn(modifier = Modifier.height(190.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(results, key = { it.userId }) { person ->
                                            val checked = selectedMembers.containsKey(person.userId)
                                            Row(
                                                modifier = Modifier.fillMaxWidth().clickable {
                                                    if (checked) selectedMembers.remove(person.userId)
                                                    else selectedMembers[person.userId] = person.displayName
                                                }.padding(vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(checked = checked, onCheckedChange = {
                                                    if (it) selectedMembers[person.userId] = person.displayName
                                                    else selectedMembers.remove(person.userId)
                                                })
                                                UserAvatar(person.displayName, person.avatarData, size = 32.dp)
                                                Spacer(Modifier.width(8.dp))
                                                Column {
                                                    Text(person.displayName, style = MaterialTheme.typography.bodyMedium)
                                                    Text("@${person.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Button(
                    onClick = {
                        showNewGroupDialog = false
                        viewModel.clearFriendSearch()
                        viewModel.createGroupChat(groupName, selectedMembers.toMap(), onOpenChat)
                    },
                    enabled = groupName.trim().length >= 2 && selectedMembers.isNotEmpty()
                ) { Text("Create Group") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNewGroupDialog = false
                    viewModel.clearFriendSearch()
                }) { Text("Cancel") }
            }
        )
    }

    if (showJoinPrivateDialog) {
        AlertDialog(
            onDismissRequest = { showJoinPrivateDialog = false },
            title = { Text("Join Private Circle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = joinByInviteLink,
                            onClick = { joinByInviteLink = true },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            icon = { Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        ) { Text("Invite Link") }
                        SegmentedButton(
                            selected = !joinByInviteLink,
                            onClick = { joinByInviteLink = false },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            icon = { Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        ) { Text("Passcode") }
                    }
                    OutlinedTextField(
                        value = joinInput,
                        onValueChange = { joinInput = it.take(120) },
                        label = { Text(if (joinByInviteLink) "Invite URL or Code" else "Community Passcode") },
                        placeholder = { Text(if (joinByInviteLink) "circle.app/invite/..." else "e.g. A7K9-M2P4") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("join_private_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val raw = joinInput.trim()
                        showJoinPrivateDialog = false
                        viewModel.joinCommunity(raw, joinByInviteLink) { commId ->
                            joinInput = ""
                            onOpenCommunity(commId)
                        }
                    },
                    enabled = joinInput.trim().length >= 4
                ) { Text("Verify & Join") }
            },
            dismissButton = { TextButton(onClick = { showJoinPrivateDialog = false }) { Text("Cancel") } }
        )
    }

    val allChats = ((chatsState as? UiState.Success)?.data ?: emptyList()).filter { chat ->
        if (chat.isGroup) true
        else {
            val other = chat.participantUids.firstOrNull { it != viewModel.currentUserId }
            other == null || !blockedIds.contains(other)
        }
    }
    val unreadPersonalCount = remember(allChats, archivedChatIds) {
        allChats.count { chat ->
            !archivedChatIds.contains(chat.id) &&
                chat.lastMessageSenderId != viewModel.currentUserId &&
                chat.lastMessageSenderId.isNotBlank() &&
                !chat.readByUids.contains(viewModel.currentUserId)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sleek WhatsApp/Telegram Messenger Header + Search Bar + Filter Chips
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Messages",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(
                                onClick = { showJoinPrivateDialog = true },
                                modifier = Modifier.testTag("join_private_circle_button")
                            ) {
                                Icon(Icons.Default.Key, contentDescription = "Join circle by key")
                            }
                            IconButton(
                                onClick = { showNewGroupDialog = true },
                                modifier = Modifier.testTag("new_group_chat_button")
                            ) {
                                Icon(Icons.Default.GroupAdd, contentDescription = "New group chat")
                            }
                        }
                    }

                    // Compact Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it.take(80) },
                        placeholder = { Text("Search chats & communities...", style = MaterialTheme.typography.bodyMedium) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        trailingIcon = if (searchQuery.isNotBlank()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("messenger_search_input")
                    )

                    // Filter Chips: All | Unread | Personal | Communities | Archived
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MessengerFilter.entries.forEach { filter ->
                            val chipLabel = when (filter) {
                                MessengerFilter.UNREAD -> if (unreadPersonalCount > 0) "Unread ($unreadPersonalCount)" else "Unread"
                                MessengerFilter.ARCHIVED -> if (archivedChatIds.isNotEmpty()) "Archived (${archivedChatIds.size})" else "Archived"
                                else -> filter.label
                            }
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(chipLabel, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("messenger_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            when (val state = chatsState) {
                is UiState.Loading -> CircleLoadingState("Loading conversations...")
                is UiState.Error -> Box(Modifier.padding(16.dp)) {
                    CircleErrorCard(
                        message = state.message,
                        onRetry = { viewModel.retryPrivateChats() }
                    )
                }
                is UiState.Success -> {
                    val query = searchQuery.trim()
                    val requestChats = allChats.filter {
                        it.isRequest && !it.acceptedByUids.contains(viewModel.currentUserId) && !archivedChatIds.contains(it.id)
                    }
                    val activePersonalChats = allChats
                        .filterNot { requestChats.contains(it) }
                        .filter { chat ->
                            val isArch = archivedChatIds.contains(chat.id)
                            when (selectedFilter) {
                                MessengerFilter.ARCHIVED -> isArch
                                MessengerFilter.UNREAD -> !isArch &&
                                    chat.lastMessageSenderId != viewModel.currentUserId &&
                                    chat.lastMessageSenderId.isNotBlank() &&
                                    !chat.readByUids.contains(viewModel.currentUserId)
                                MessengerFilter.PERSONAL, MessengerFilter.ALL -> !isArch
                                MessengerFilter.COMMUNITIES -> false
                            }
                        }
                        .filter { chat ->
                            if (query.isBlank()) true
                            else {
                                val otherUid = chat.participantUids.firstOrNull { it != viewModel.currentUserId } ?: ""
                                val title = if (chat.isGroup) chat.groupName.orEmpty() else chat.participantNames[otherUid].orEmpty()
                                title.contains(query, ignoreCase = true) || chat.lastMessageText.contains(query, ignoreCase = true)
                            }
                        }

                    val showCommunities = selectedFilter == MessengerFilter.ALL || selectedFilter == MessengerFilter.COMMUNITIES
                    val filteredMemberships = if (showCommunities) {
                        memberships.filter {
                            query.isBlank() ||
                                it.communityName.contains(query, ignoreCase = true) ||
                                it.category.contains(query, ignoreCase = true)
                        }
                    } else emptyList()

                    val joinedIds = memberships.map { it.communityId }.toSet()
                    val discoverablePublic = if (selectedFilter == MessengerFilter.COMMUNITIES) {
                        publicCommunities.filter {
                            !joinedIds.contains(it.id) &&
                                (query.isBlank() || it.name.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true))
                        }
                    } else emptyList()

                    val isCompletelyEmpty = activePersonalChats.isEmpty() &&
                        filteredMemberships.isEmpty() &&
                        discoverablePublic.isEmpty() &&
                        (selectedFilter != MessengerFilter.ALL && selectedFilter != MessengerFilter.PERSONAL || requestChats.isEmpty())

                    if (isCompletelyEmpty) {
                        Box(Modifier.padding(20.dp)) {
                            CircleEmptyState(
                                title = when (selectedFilter) {
                                    MessengerFilter.UNREAD -> "All Caught Up"
                                    MessengerFilter.ARCHIVED -> "No Archived Chats"
                                    MessengerFilter.COMMUNITIES -> "No Communities Found"
                                    else -> "No Conversations Yet"
                                },
                                subtitle = when (selectedFilter) {
                                    MessengerFilter.UNREAD -> "You have zero unread messages right now."
                                    MessengerFilter.ARCHIVED -> "Long-press any personal chat to archive or unarchive it."
                                    MessengerFilter.COMMUNITIES -> "Create a community or join a private circle with an invite key."
                                    else -> "Tap the + button below to search someone by name or @username and start chatting."
                                },
                                actionLabel = if (selectedFilter == MessengerFilter.COMMUNITIES) "Create Community" else "Start Chat",
                                onAction = {
                                    if (selectedFilter == MessengerFilter.COMMUNITIES) onNavigateToCreateCommunity()
                                    else showNewChatDialog = true
                                }
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 88.dp)
                        ) {
                            // Pending Message Requests
                            if ((selectedFilter == MessengerFilter.ALL || selectedFilter == MessengerFilter.PERSONAL) && requestChats.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "MESSAGE REQUESTS (${requestChats.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                                items(requestChats, key = { "req_${it.id}" }) { chat ->
                                    val otherUid = chat.participantUids.firstOrNull { it != viewModel.currentUserId } ?: ""
                                    val title = chat.participantNames[otherUid] ?: "Circle Member"
                                    val otherProfile = profileByUid[otherUid]
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.selectPrivateChat(chat.id)
                                                onOpenChat(chat.id)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UserAvatar(title, otherProfile?.avatarData, size = 48.dp, online = otherProfile?.isEffectivelyOnline() == true)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                chat.lastMessageText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Button(
                                            onClick = { viewModel.acceptMessageRequest(chat) },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                        ) { Text("Accept", style = MaterialTheme.typography.labelSmall) }
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 76.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    )
                                }
                            }

                            // Personal & Group Chats (WhatsApp-style high-density flat list)
                            items(activePersonalChats, key = { "chat_${it.id}" }) { chat ->
                                val otherUid = chat.participantUids.firstOrNull { it != viewModel.currentUserId } ?: ""
                                val otherProfile = if (!chat.isGroup) profileByUid[otherUid] else null
                                val otherStoryGroup = if (!chat.isGroup && otherUid.isNotBlank()) storyGroupsByAuthor[otherUid] else null
                                val isArchived = archivedChatIds.contains(chat.id)
                                WhatsAppChatListRow(
                                    chat = chat,
                                    currentUserId = viewModel.currentUserId,
                                    avatarData = otherProfile?.avatarData ?: otherStoryGroup?.authorAvatarData,
                                    isOnline = otherProfile?.isEffectivelyOnline() == true,
                                    isArchived = isArchived,
                                    storyGroup = otherStoryGroup,
                                    onStoryClick = if (otherStoryGroup != null && otherStoryGroup.stories.isNotEmpty()) {
                                        { viewingStoryAuthorId = otherUid }
                                    } else null,
                                    onClick = {
                                        viewModel.selectPrivateChat(chat.id)
                                        onOpenChat(chat.id)
                                    },
                                    onLongClick = {
                                        archivedChatIds = if (isArchived) archivedChatIds - chat.id else archivedChatIds + chat.id
                                        viewModel.showMessage(if (isArchived) "Conversation unarchived." else "Conversation archived.")
                                    }
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 76.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                            }

                            // Joined Communities (Telegram-style flat rows)
                            if (filteredMemberships.isNotEmpty()) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "COMMUNITIES (${filteredMemberships.size})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        TextButton(
                                            onClick = onNavigateToCreateCommunity,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(2.dp))
                                            Text("New Circle", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                items(filteredMemberships, key = { "comm_${it.communityId}" }) { m ->
                                    TelegramCommunityListRow(
                                        membership = m,
                                        onClick = { onOpenCommunity(m.communityId) }
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 76.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    )
                                }
                            }

                            // Discover Public Communities (when on Communities filter)
                            if (selectedFilter == MessengerFilter.COMMUNITIES && discoverablePublic.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "DISCOVER PUBLIC COMMUNITIES",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                    )
                                }
                                items(discoverablePublic, key = { "disc_${it.id}" }) { comm ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CommunityCoverBanner(
                                            coverPreset = comm.coverPreset,
                                            coverData = comm.coverData,
                                            modifier = Modifier.size(48.dp).clip(CircleShape)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(comm.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                RolePill("PUBLIC")
                                            }
                                            Text(
                                                "${comm.category} · ${comm.memberCount} members",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Button(
                                            onClick = { viewModel.joinPublicCommunity(comm) { id -> onOpenCommunity(id) } },
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                        ) {
                                            Text(if (comm.joinApprovalRequired) "Request" else "Join", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 76.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom-Right WhatsApp-Style FAB
        FloatingActionButton(
            onClick = { showFabSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("messenger_fab_new_chat")
        ) {
            Icon(Icons.Default.AddComment, contentDescription = "Start new conversation")
        }
    }
}

@Composable
private fun MessengerQuickActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    testTagName: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WhatsAppChatListRow(
    chat: PrivateChat,
    currentUserId: String,
    avatarData: String?,
    isOnline: Boolean,
    isArchived: Boolean,
    storyGroup: UserStoryGroup? = null,
    onStoryClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val otherUid = chat.participantUids.firstOrNull { it != currentUserId } ?: ""
    val title = if (chat.isGroup) chat.groupName?.takeIf { it.isNotBlank() } ?: "Group Chat"
    else chat.participantNames[otherUid] ?: "Circle Member"
    val isTyping = !chat.typingUid.isNullOrBlank() && chat.typingUid != currentUserId
    val sentByMe = chat.lastMessageSenderId == currentUserId && chat.lastMessageSenderId.isNotBlank()
    val hasUnread = !sentByMe && chat.lastMessageSenderId.isNotBlank() && !chat.readByUids.contains(currentUserId)
    val isReadByOther = sentByMe && chat.readByUids.size >= 2

    val senderPrefix = when {
        isTyping -> ""
        sentByMe -> "You: "
        chat.isGroup && chat.lastMessageSenderId.isNotBlank() -> {
            val senderName = chat.participantNames[chat.lastMessageSenderId]?.substringBefore(" ")
            if (!senderName.isNullOrBlank()) "$senderName: " else ""
        }
        else -> ""
    }

    val hasStory = storyGroup != null && storyGroup.stories.isNotEmpty()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .testTag("private_chat_row_${chat.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StoryAvatarWithRing(
            displayName = title,
            avatarData = avatarData,
            size = if (hasStory) 44.dp else 48.dp,
            hasActiveStory = hasStory,
            hasUnseenStory = storyGroup?.hasUnseen == true,
            online = isOnline,
            ringWidth = 2.dp,
            ringPadding = 2.dp,
            onClick = if (hasStory && onStoryClick != null) onStoryClick else null
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (chat.isGroup) {
                        RolePill("GROUP")
                    }
                    if (isArchived) {
                        Icon(
                            Icons.Default.Archive,
                            contentDescription = "Archived",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatChatListTime(chat.updatedAt ?: chat.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.Normal
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (sentByMe && !isTyping) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = if (isReadByOther) "Read" else "Sent",
                            tint = if (isReadByOther) Color(0xFF4FC3F7) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = if (isTyping) "typing..." else "$senderPrefix${chat.lastMessageText.ifBlank { "Tap to chat" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = when {
                            isTyping -> EmeraldSuccess
                            hasUnread -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (hasUnread || isTyping) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hasUnread) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "1",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramCommunityListRow(
    membership: UserMembership,
    onClick: () -> Unit
) {
    val isPublic = membership.visibility == "PUBLIC"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp)
            .testTag("community_messenger_row_${membership.communityId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(48.dp)) {
            CommunityCoverBanner(
                coverPreset = membership.coverPreset,
                coverData = null,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(18.dp).align(Alignment.BottomEnd)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPublic) Icons.Default.Public else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (isPublic) EmeraldSuccess else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = membership.communityName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                RolePill(membership.role)
            }
            Text(
                text = "${membership.category} · ${if (isPublic) "Public Community" else "Private Circle"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PrivateChatDetailScreen(
    chatId: String,
    viewModel: CircleViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val chatsState by viewModel.privateChatsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.activePrivateMessagesState.collectAsStateWithLifecycle()
    val discoverableState by viewModel.discoverableProfilesState.collectAsStateWithLifecycle()

    LaunchedEffect(chatId) {
        viewModel.selectPrivateChat(chatId)
        viewModel.markChatDelivered(chatId)
    }

    val activeChat = ((chatsState as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == chatId }
    val otherUid = activeChat?.participantUids?.firstOrNull { it != viewModel.currentUserId } ?: ""
    val cachedOtherProfile = remember(discoverableState, otherUid) {
        ((discoverableState as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.userId == otherUid }
    }
    val liveOtherProfile by remember(otherUid) {
        viewModel.observePublicProfile(otherUid)
    }.collectAsStateWithLifecycle(initialValue = cachedOtherProfile)
    val otherProfile = liveOtherProfile ?: cachedOtherProfile
    val headerTitle = when {
        activeChat == null -> "Chat"
        activeChat.isGroup -> activeChat.groupName ?: "Group Chat"
        else -> activeChat.participantNames[otherUid] ?: "Private Chat"
    }
    val otherTyping = activeChat != null && !activeChat.typingUid.isNullOrBlank() && activeChat.typingUid != viewModel.currentUserId
    val isPendingRequest = activeChat != null && activeChat.isRequest && !activeChat.acceptedByUids.contains(viewModel.currentUserId)

    var input by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<PrivateMessage?>(null) }
    var reportTarget by remember { mutableStateOf<PrivateMessage?>(null) }
    var showReportOtherUser by remember { mutableStateOf(false) }
    var showHeaderMenu by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<PrivateMessage?>(null) }
    var deleteConfirmMsg by remember { mutableStateOf<PrivateMessage?>(null) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showVideoUrlDialog by remember { mutableStateOf(false) }
    var fullscreenVideoMessage by remember { mutableStateOf<Pair<String?, PrivateMessage>?>(null) }
    var fullscreenImageMessage by remember { mutableStateOf<PrivateMessage?>(null) }
    var isUploadingMedia by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    var uploadStatusText by remember { mutableStateOf<String?>(null) }
    var failedUploadMessage by remember { mutableStateOf<String?>(null) }
    var retryUploadAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingCameraPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraVideoUri by remember { mutableStateOf<Uri?>(null) }

    fun uploadAndSendPhoto(uri: Uri) {
        val chat = activeChat ?: return
        scope.launch {
            isUploadingMedia = true
            failedUploadMessage = null
            retryUploadAction = null
            uploadProgress = 0.1f
            uploadStatusText = "Uploading photo to cloud..."
            CloudStorageUploader.uploadImageUri(
                context = context,
                uri = uri,
                folderPath = "privateChats/$chatId/images",
                onProgress = { uploadProgress = it }
            ).onSuccess { uploaded ->
                viewModel.sendPrivateMessage(
                    chat = chat,
                    text = input,
                    mediaData = uploaded.downloadUrl,
                    messageType = "IMAGE",
                    replyTo = replyTarget
                )
                input = ""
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
        val chat = activeChat ?: return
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
                        folderPath = "privateChats/$chatId/videos",
                        durationSec = meta.durationSec,
                        thumbnailBase64 = meta.thumbnailBase64,
                        onProgress = { uploadProgress = it }
                    ).onSuccess { cloud ->
                        viewModel.sendPrivateMessage(
                            chat = chat,
                            text = input,
                            mediaData = cloud.thumbnailDownloadUrl ?: meta.thumbnailBase64,
                            videoUrl = cloud.videoDownloadUrl,
                            messageType = "VIDEO",
                            replyTo = replyTarget
                        )
                        input = ""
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

    val chatVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) uploadAndSendVideo(uri)
    }

    val takePhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = pendingCameraPhotoUri
        pendingCameraPhotoUri = null
        if (saved && uri != null) uploadAndSendPhoto(uri)
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { saved ->
        val uri = pendingCameraVideoUri
        pendingCameraVideoUri = null
        if (saved && uri != null) uploadAndSendVideo(uri)
    }

    fun uploadAndSendFile(uri: Uri) {
        val chat = activeChat ?: return
        scope.launch {
            isUploadingMedia = true
            failedUploadMessage = null
            retryUploadAction = null
            uploadProgress = 0.1f
            uploadStatusText = "Uploading file attachment..."
            CloudStorageUploader.uploadFileUri(
                context = context,
                uri = uri,
                folderPath = "privateChats/$chatId/files",
                onProgress = { uploadProgress = it }
            ).onSuccess { uploaded ->
                viewModel.sendPrivateMessage(
                    chat = chat,
                    text = input,
                    fileUrl = uploaded.downloadUrl,
                    fileName = uploaded.fileName,
                    fileSizeKb = uploaded.sizeKb,
                    messageType = "FILE",
                    replyTo = replyTarget
                )
                input = ""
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

    val chatFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) uploadAndSendFile(uri)
    }

    fun launchCameraPhoto() {
        CameraCaptureHelper.createPhotoUri(context)
            .onSuccess { uri ->
                pendingCameraPhotoUri = uri
                runCatching { takePhotoLauncher.launch(uri) }
                    .onFailure { viewModel.showMessage("No camera app available on this device.") }
            }
            .onFailure { viewModel.showMessage("Unable to open camera.") }
    }

    fun launchCameraVideo() {
        CameraCaptureHelper.createVideoUri(context)
            .onSuccess { uri ->
                pendingCameraVideoUri = uri
                runCatching { captureVideoLauncher.launch(uri) }
                    .onFailure { viewModel.showMessage("No video camera app available on this device.") }
            }
            .onFailure { viewModel.showMessage("Unable to open video camera.") }
    }

    if (showAttachmentSheet) {
        ChatAttachmentSheet(
            onDismiss = { showAttachmentSheet = false },
            onTakePhoto = { launchCameraPhoto() },
            onRecordVideo = { launchCameraVideo() },
            onPickGalleryPhoto = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onPickGalleryVideo = { chatVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
            onPickDocument = { chatFilePicker.launch(arrayOf("*/*")) },
            onPasteVideoLink = { showVideoUrlDialog = true }
        )
    }

    if (fullscreenImageMessage != null && !fullscreenImageMessage!!.mediaData.isNullOrBlank()) {
        val m = fullscreenImageMessage!!
        FullScreenCloudMediaDialog(
            mediaSource = m.mediaData!!,
            caption = m.text,
            sizeInfo = "Private Chat Photo",
            onDismiss = { fullscreenImageMessage = null },
            onDownloadSuccess = { viewModel.showMessage(it) }
        )
    }

    if (deleteConfirmMsg != null) {
        val m = deleteConfirmMsg!!
        AlertDialog(
            onDismissRequest = { deleteConfirmMsg = null },
            title = { Text("Delete Message?") },
            text = { Text("This message will be permanently removed from this conversation.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deletePrivateMessage(chatId, m.id)
                    deleteConfirmMsg = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmMsg = null }) { Text("Cancel") } }
        )
    }

    if (editingMessage != null) {
        val m = editingMessage!!
        var editedText by remember(m.id) { mutableStateOf(m.text) }
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit Message") },
            text = {
                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it.take(2000) },
                    label = { Text("Message") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.editPrivateMessage(chatId, m.id, editedText)
                        editingMessage = null
                    },
                    enabled = editedText.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingMessage = null }) { Text("Cancel") } }
        )
    }

    if (reportTarget != null) {
        val m = reportTarget!!
        ReportContentDialog(
            targetLabel = "Message from ${m.senderName}",
            onDismiss = { reportTarget = null },
            onSubmit = { reason ->
                reportTarget = null
                viewModel.submitReport("MESSAGE", m.id, null, "${m.senderName}: ${m.text.take(80)}", reason)
            }
        )
    }

    if (showReportOtherUser && otherUid.isNotBlank()) {
        ReportContentDialog(
            targetLabel = "User $headerTitle",
            onDismiss = { showReportOtherUser = false },
            onSubmit = { reason ->
                showReportOtherUser = false
                viewModel.submitReport("USER", otherUid, null, headerTitle, reason)
            }
        )
    }

    if (fullscreenVideoMessage != null) {
        val (url, msg) = fullscreenVideoMessage!!
        NativeVideoPlayerDialog(
            videoUrl = url,
            thumbnailBase64 = msg.mediaData,
            caption = msg.text,
            onDismiss = { fullscreenVideoMessage = null }
        )
    }

    if (showVideoUrlDialog) {
        var videoUrlInput by remember { mutableStateOf("") }
        var videoCaptionInput by remember { mutableStateOf(input) }
        AlertDialog(
            onDismissRequest = { showVideoUrlDialog = false },
            title = { Text("Send Video Link") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = videoUrlInput,
                        onValueChange = { videoUrlInput = it.take(1000) },
                        label = { Text("Video URL (HTTPS MP4 / Firebase)") },
                        placeholder = { Text("https://.../video.mp4") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("chat_video_url_input")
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
                        val chat = activeChat
                        val cleanedUrl = videoUrlInput.trim()
                        if (chat != null && cleanedUrl.isNotBlank()) {
                            viewModel.sendPrivateMessage(
                                chat = chat,
                                text = videoCaptionInput.trim(),
                                videoUrl = cleanedUrl,
                                messageType = "VIDEO",
                                replyTo = replyTarget
                            )
                            input = ""
                            replyTarget = null
                            showVideoUrlDialog = false
                        }
                    },
                    enabled = videoUrlInput.trim().startsWith("http://", ignoreCase = true) ||
                        videoUrlInput.trim().startsWith("https://", ignoreCase = true)
                ) { Text("Send") }
            },
            dismissButton = {
                TextButton(onClick = { showVideoUrlDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // WhatsApp-style compact top bar
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("private_chat_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                val isOtherLiveOnline = otherProfile?.isEffectivelyOnline() == true
                val presenceText = otherProfile?.presenceSubtitle().orEmpty()
                UserAvatar(
                    displayName = headerTitle,
                    avatarData = otherProfile?.avatarData,
                    size = 40.dp,
                    online = isOtherLiveOnline
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            otherTyping -> "typing..."
                            activeChat?.isGroup == true -> "${activeChat.participantUids.size} participants"
                            presenceText.isNotBlank() -> presenceText
                            else -> "Private Conversation"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (otherTyping || isOtherLiveOnline) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (activeChat?.isGroup != true && otherUid.isNotBlank()) {
                    Box {
                        IconButton(
                            onClick = { showHeaderMenu = true },
                            modifier = Modifier.testTag("private_chat_more_menu")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Chat options")
                        }
                        DropdownMenu(
                            expanded = showHeaderMenu,
                            onDismissRequest = { showHeaderMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Report User") },
                                leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showHeaderMenu = false
                                    showReportOtherUser = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Block User") },
                                leadingIcon = { Icon(Icons.Default.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showHeaderMenu = false
                                    viewModel.blockUser(otherUid, headerTitle)
                                    onBack()
                                }
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        if (isPendingRequest && activeChat != null) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Message Request", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Button(onClick = { viewModel.acceptMessageRequest(activeChat) }) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Accept")
                    }
                }
            }
        }

        when (val state = messagesState) {
            is UiState.Loading -> Box(Modifier.weight(1f).fillMaxWidth()) { CircleLoadingState("Loading messages...") }
            is UiState.Error -> Box(Modifier.weight(1f).padding(16.dp)) {
                CircleErrorCard(
                    message = state.message,
                    onRetry = { viewModel.selectPrivateChat(chatId) }
                )
            }
            is UiState.Success -> {
                if (state.data.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircleEmptyState(
                            title = "No Messages Yet",
                            subtitle = "Say hello or tap + to share photos, live camera shots, videos, or documents."
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.data.size >= 50) {
                            item {
                                TextButton(onClick = { viewModel.loadMorePrivateMessages() }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Load earlier messages")
                                }
                            }
                        }
                        items(state.data, key = { it.id }) { msg ->
                            val isMine = msg.senderId == viewModel.currentUserId
                            val bubbleShape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (isMine) 18.dp else 4.dp,
                                bottomEnd = if (isMine) 4.dp else 18.dp
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(msg.id) {
                                        var totalDrag = 0f
                                        detectHorizontalDragGestures(
                                            onDragEnd = {
                                                if (totalDrag > 70f) replyTarget = msg
                                                totalDrag = 0f
                                            },
                                            onDragCancel = { totalDrag = 0f },
                                            onHorizontalDrag = { _, dragAmount ->
                                                if (dragAmount > 0f) totalDrag += dragAmount
                                            }
                                        )
                                    },
                                horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                            ) {
                                Surface(
                                    shape = bubbleShape,
                                    color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    border = if (!isMine) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                                    shadowElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth(0.84f)
                                ) {
                                    val fg = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        if (activeChat?.isGroup == true && !isMine) {
                                            Text(
                                                msg.senderName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(Modifier.height(2.dp))
                                        }
                                        // WhatsApp-style left-accented quoted reply snippet
                                        if (!msg.replyToSnippet.isNullOrBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isMine) Color.Black.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                                            ) {
                                                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(3.dp)
                                                            .height(22.dp)
                                                            .background(
                                                                if (isMine) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary,
                                                                RoundedCornerShape(2.dp)
                                                            )
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        text = msg.replyToSnippet,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = fg.copy(alpha = 0.88f),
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
                                            CircleInlineVideoPlayer(
                                                videoUrl = chatVideoUrl,
                                                thumbnailBase64 = msg.mediaData,
                                                cornerRadius = 12.dp,
                                                onExpandFullscreen = { fullscreenVideoMessage = chatVideoUrl to msg }
                                            )
                                            Spacer(Modifier.height(6.dp))
                                        } else if (!msg.fileUrl.isNullOrBlank()) {
                                            FileAttachmentCard(
                                                fileUrl = msg.fileUrl,
                                                fileName = msg.fileName,
                                                fileSizeKb = msg.fileSizeKb,
                                                onError = { viewModel.showMessage(it) }
                                            )
                                            Spacer(Modifier.height(6.dp))
                                        } else if (!msg.mediaData.isNullOrBlank()) {
                                            CircleMediaImage(
                                                source = msg.mediaData,
                                                contentDescription = "Shared photo",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(190.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { fullscreenImageMessage = msg }
                                            )
                                            Spacer(Modifier.height(4.dp))
                                        }
                                        if (msg.messageType == "VOICE_NOTE") {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Mic, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = fg, fontWeight = FontWeight.Medium)
                                            }
                                        } else if (msg.text.isNotBlank() && msg.text.trim() != chatVideoUrl) {
                                            Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = fg)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (!msg.reaction.isNullOrBlank()) Text(msg.reaction)
                                            listOf("👍", "❤️", "😂").forEach { emoji ->
                                                Text(emoji, modifier = Modifier.clickable { viewModel.reactToPrivateMessage(chatId, msg.id, emoji) })
                                            }
                                            Spacer(Modifier.weight(1f))
                                            Text(
                                                text = "${formatChatListTime(msg.createdAt)}${if (msg.edited) " · edited" else ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = fg.copy(alpha = 0.7f)
                                            )
                                            Icon(
                                                Icons.AutoMirrored.Filled.Reply,
                                                contentDescription = "Reply",
                                                tint = fg.copy(alpha = 0.75f),
                                                modifier = Modifier.size(15.dp).clickable { replyTarget = msg }
                                            )
                                            if (isMine) {
                                                val seenByOther = activeChat?.readByUids?.any { it != viewModel.currentUserId } == true
                                                val deliveredToOther = seenByOther ||
                                                    activeChat?.deliveredByUids?.any { it != viewModel.currentUserId } == true
                                                Icon(
                                                    imageVector = if (deliveredToOther) Icons.Default.DoneAll else Icons.Default.Done,
                                                    contentDescription = when {
                                                        seenByOther -> "Seen"
                                                        deliveredToOther -> "Delivered"
                                                        else -> "Sent"
                                                    },
                                                    tint = when {
                                                        seenByOther -> Color(0xFF38BDF8)
                                                        deliveredToOther -> fg.copy(alpha = 0.72f)
                                                        else -> fg.copy(alpha = 0.55f)
                                                    },
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                if (msg.text.isNotBlank()) {
                                                    Icon(
                                                        Icons.Default.Edit,
                                                        contentDescription = "Edit own message",
                                                        tint = fg.copy(alpha = 0.75f),
                                                        modifier = Modifier.size(15.dp).clickable { editingMessage = msg }
                                                    )
                                                }
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Delete own message",
                                                    tint = fg.copy(alpha = 0.75f),
                                                    modifier = Modifier.size(15.dp).clickable { deleteConfirmMsg = msg }
                                                )
                                            } else {
                                                Icon(
                                                    Icons.Default.Flag,
                                                    contentDescription = "Report message",
                                                    tint = fg.copy(alpha = 0.75f),
                                                    modifier = Modifier.size(15.dp).clickable { reportTarget = msg }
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

        // WhatsApp/Telegram Bottom Message Composer with + Attachment Sheet & Quick Camera
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                if (isUploadingMedia) {
                    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(uploadStatusText ?: "Uploading cloud media...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        LinearProgressIndicator(
                            progress = { uploadProgress.coerceIn(0.05f, 1f) },
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
                        )
                    }
                } else if (!failedUploadMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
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
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Replying to ${replyTarget!!.senderName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    replyTarget!!.text.ifBlank { replyTarget!!.fileName ?: replyTarget!!.messageType },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { replyTarget = null }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "Cancel reply", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { showAttachmentSheet = true },
                        enabled = !isUploadingMedia,
                        modifier = Modifier.testTag("private_message_attach_menu")
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = "Attach camera, gallery, or document", tint = MaterialTheme.colorScheme.primary)
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { newVal ->
                            input = newVal.take(2000)
                            activeChat?.let { viewModel.updateTypingIndicator(it, newVal.isNotBlank()) }
                        },
                        placeholder = { Text("Message...") },
                        trailingIcon = {
                            IconButton(
                                onClick = { launchCameraPhoto() },
                                enabled = !isUploadingMedia,
                                modifier = Modifier.testTag("private_message_quick_camera")
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = "Quick camera photo", modifier = Modifier.size(20.dp))
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f).testTag("private_message_input")
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (input.isNotBlank() && !isUploadingMedia) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(46.dp)
                    ) {
                        IconButton(
                            onClick = {
                                val chat = activeChat ?: return@IconButton
                                if (input.isNotBlank()) {
                                    viewModel.sendPrivateMessage(chat, input, replyTo = replyTarget)
                                    input = ""
                                    replyTarget = null
                                }
                            },
                            enabled = !isUploadingMedia && input.isNotBlank(),
                            modifier = Modifier.testTag("private_message_send")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = if (input.isNotBlank() && !isUploadingMedia) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
