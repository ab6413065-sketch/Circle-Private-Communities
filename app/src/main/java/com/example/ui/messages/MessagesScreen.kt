package com.example.ui.messages

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.MediaUtils
import com.example.data.model.PrivateMessage
import com.example.data.model.UiState
import com.example.ui.components.CircleEmptyState
import com.example.ui.components.CircleErrorCard
import com.example.ui.components.CircleInlineVideoPlayer
import com.example.ui.components.CircleLoadingState
import com.example.ui.components.CommunityCoverBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.NativeVideoPlayerDialog
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.RolePill
import com.example.ui.components.UserAvatar
import com.example.ui.components.extractPlayableVideoUrl
import com.example.ui.components.rememberBase64Bitmap
import com.example.ui.components.formatTimestampShort
import com.example.ui.viewmodel.CircleViewModel
import kotlinx.coroutines.launch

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
    val profilesState by viewModel.discoverableProfilesState.collectAsStateWithLifecycle()
    val blockedState by viewModel.blockedUsersState.collectAsStateWithLifecycle()
    val membershipsState by viewModel.membershipsState.collectAsStateWithLifecycle()
    val publicCommunitiesState by viewModel.publicCommunitiesState.collectAsStateWithLifecycle()

    val blockedIds = remember(blockedState) {
        ((blockedState as? UiState.Success)?.data ?: emptyList()).map { it.blockedUid }.toSet()
    }
    val profiles = remember(profilesState, blockedIds) {
        ((profilesState as? UiState.Success)?.data ?: emptyList()).filter { !blockedIds.contains(it.userId) }
    }
    val memberships = (membershipsState as? UiState.Success)?.data ?: emptyList()
    val publicCommunities = (publicCommunitiesState as? UiState.Success)?.data ?: emptyList()

    var selectedMainTab by remember { mutableIntStateOf(if (!initialInviteCode.isNullOrBlank()) 1 else 0) }
    var showNewChatDialog by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var showJoinPrivateDialog by remember { mutableStateOf(!initialInviteCode.isNullOrBlank()) }
    var joinInput by remember { mutableStateOf(initialInviteCode ?: "") }
    var joinByInviteLink by remember { mutableStateOf(true) }

    LaunchedEffect(initialInviteCode) {
        if (!initialInviteCode.isNullOrBlank()) {
            selectedMainTab = 1
            joinInput = initialInviteCode
            joinByInviteLink = true
            showJoinPrivateDialog = true
            onConsumeInitialInvite()
        }
    }

    if (showNewChatDialog) {
        AlertDialog(
            onDismissRequest = { showNewChatDialog = false },
            title = { Text("Start Personal Chat") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Personal messages are strictly isolated to participants in Firestore rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (profiles.isEmpty()) {
                        Text("No other discoverable members yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(profiles, key = { it.userId }) { person ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        showNewChatDialog = false
                                        viewModel.openPrivateChatWith(person.userId, person.displayName, onOpenChat)
                                    }
                                ) {
                                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        UserAvatar(person.displayName, person.avatarData, size = 38.dp, online = person.online)
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(person.displayName, style = MaterialTheme.typography.titleSmall)
                                            Text("@${person.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showNewChatDialog = false }) { Text("Close") } }
        )
    }

    if (showNewGroupDialog) {
        var groupName by remember { mutableStateOf("") }
        val selectedMembers = remember { mutableStateMapOf<String, String>() }
        AlertDialog(
            onDismissRequest = { showNewGroupDialog = false },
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
                    if (profiles.isEmpty()) {
                        Text("No members available to add yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyColumn(modifier = Modifier.height(210.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(profiles, key = { it.userId }) { person ->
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
                                    Text(person.displayName, style = MaterialTheme.typography.bodyMedium)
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
                        viewModel.createGroupChat(groupName, selectedMembers.toMap(), onOpenChat)
                    },
                    enabled = groupName.trim().length >= 2 && selectedMembers.isNotEmpty()
                ) { Text("Create Group") }
            },
            dismissButton = { TextButton(onClick = { showNewGroupDialog = false }) { Text("Cancel") } }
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

    Column(modifier = Modifier.fillMaxSize()) {
        // Glass Header + Two Primary Messenger Tabs
        Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), tonalElevation = 2.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Messenger", style = MaterialTheme.typography.headlineLarge)
                        Text("Personal, Group & Community Spaces", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (selectedMainTab == 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { showNewGroupDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("new_group_chat_button")
                            ) {
                                Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Group", style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                onClick = { showNewChatDialog = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("new_private_chat_button")
                            ) {
                                Icon(Icons.Default.AddComment, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Chat", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { showJoinPrivateDialog = true },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("join_private_circle_button")
                            ) {
                                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Join Key", style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                onClick = onNavigateToCreateCommunity,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("messenger_create_community_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("New", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
                TabRow(selectedTabIndex = selectedMainTab, containerColor = Color.Transparent) {
                    Tab(
                        selected = selectedMainTab == 0,
                        onClick = { selectedMainTab = 0 },
                        text = { Text("Personal Messages") },
                        modifier = Modifier.testTag("messenger_tab_personal")
                    )
                    Tab(
                        selected = selectedMainTab == 1,
                        onClick = { selectedMainTab = 1 },
                        text = { Text("Community Messages") },
                        modifier = Modifier.testTag("messenger_tab_communities")
                    )
                }
            }
        }

        if (selectedMainTab == 0) {
            // TAB A: PERSONAL & GROUP MESSAGES + MESSAGE REQUESTS
            when (val state = chatsState) {
                is UiState.Loading -> CircleLoadingState("Loading conversations...")
                is UiState.Error -> Box(Modifier.padding(16.dp)) {
                    CircleErrorCard(
                        message = state.message,
                        onRetry = { viewModel.retryPrivateChats() }
                    )
                }
                is UiState.Success -> {
                    val visibleChats = state.data.filter { chat ->
                        if (chat.isGroup) true
                        else {
                            val other = chat.participantUids.firstOrNull { it != viewModel.currentUserId }
                            other == null || !blockedIds.contains(other)
                        }
                    }
                    val requestChats = visibleChats.filter {
                        it.isRequest && !it.acceptedByUids.contains(viewModel.currentUserId)
                    }
                    val inboxChats = visibleChats.filterNot { requestChats.contains(it) }

                    if (visibleChats.isEmpty()) {
                        Box(Modifier.padding(16.dp)) {
                            CircleEmptyState(
                                title = "No Personal Messages Yet",
                                subtitle = "Start a 1-to-1 chat or group conversation with friends and members on CIRCLE.",
                                actionLabel = "Start a Conversation",
                                onAction = { showNewChatDialog = true }
                            )
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (requestChats.isNotEmpty()) {
                                item {
                                    Text(
                                        "Message Requests (${requestChats.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                items(requestChats, key = { "req_${it.id}" }) { chat ->
                                    val otherUid = chat.participantUids.firstOrNull { it != viewModel.currentUserId } ?: ""
                                    val title = chat.participantNames[otherUid] ?: "Circle Member"
                                    GlassCard(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            viewModel.selectPrivateChat(chat.id)
                                            onOpenChat(chat.id)
                                        },
                                        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f),
                                        cornerRadius = 16.dp
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            UserAvatar(title, size = 44.dp)
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(title, style = MaterialTheme.typography.titleSmall)
                                                Text(chat.lastMessageText, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Button(onClick = { viewModel.acceptMessageRequest(chat) }) { Text("Accept") }
                                        }
                                    }
                                }
                            }

                            items(inboxChats, key = { it.id }) { chat ->
                                val otherUid = chat.participantUids.firstOrNull { it != viewModel.currentUserId } ?: ""
                                val title = if (chat.isGroup) chat.groupName ?: "Group Chat"
                                else chat.participantNames[otherUid] ?: "Circle Member"
                                val isTyping = !chat.typingUid.isNullOrBlank() && chat.typingUid != viewModel.currentUserId
                                val hasUnread = chat.lastMessageSenderId != viewModel.currentUserId && !chat.readByUids.contains(viewModel.currentUserId)
                                val otherOnline = !chat.isGroup && profiles.any { it.userId == otherUid && it.online }

                                GlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.selectPrivateChat(chat.id)
                                            onOpenChat(chat.id)
                                        }
                                        .testTag("private_chat_row_${chat.id}"),
                                    cornerRadius = 18.dp,
                                    borderColor = if (hasUnread) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        UserAvatar(title, size = 46.dp, online = otherOnline)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.SemiBold)
                                                    if (chat.isGroup) RolePill("GROUP")
                                                }
                                                Text(formatTimestampShort(chat.updatedAt ?: chat.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = if (isTyping) "Typing..." else chat.lastMessageText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isTyping) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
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
        } else {
            // TAB B: COMMUNITY MESSAGES (ORGANIZED INTO PUBLIC & PRIVATE COMMUNITIES + DISCOVERY)
            val myPublic = memberships.filter { it.visibility == "PUBLIC" }
            val myPrivate = memberships.filter { it.visibility != "PUBLIC" }
            val joinedIds = memberships.map { it.communityId }.toSet()
            val discoverablePublic = publicCommunities.filter { !joinedIds.contains(it.id) }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (myPrivate.isNotEmpty()) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                            Text("Private Communities (${myPrivate.size})", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    items(myPrivate, key = { "priv_${it.communityId}" }) { m ->
                        CommunityMessengerRow(
                            name = m.communityName,
                            category = m.category,
                            coverPreset = m.coverPreset,
                            role = m.role,
                            visibility = "PRIVATE",
                            onClick = { onOpenCommunity(m.communityId) }
                        )
                    }
                }

                if (myPublic.isNotEmpty()) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text("My Public Communities (${myPublic.size})", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    items(myPublic, key = { "pub_${it.communityId}" }) { m ->
                        CommunityMessengerRow(
                            name = m.communityName,
                            category = m.category,
                            coverPreset = m.coverPreset,
                            role = m.role,
                            visibility = "PUBLIC",
                            onClick = { onOpenCommunity(m.communityId) }
                        )
                    }
                }

                if (memberships.isEmpty()) {
                    item {
                        CircleEmptyState(
                            title = "Join or Create a Community",
                            subtitle = "Private circles use SHA-256 invite links & passcodes. Public communities can be discovered and joined below.",
                            actionLabel = "Create Community",
                            onAction = onNavigateToCreateCommunity
                        )
                    }
                }

                item {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                        Text("Discover Public Communities", style = MaterialTheme.typography.titleMedium)
                    }
                }

                if (discoverablePublic.isEmpty()) {
                    item {
                        Text(
                            "No other public communities to discover right now. Create a Public Community to welcome new members!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(discoverablePublic, key = { "disc_${it.id}" }) { comm ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                CommunityCoverBanner(
                                    coverPreset = comm.coverPreset,
                                    coverData = comm.coverData,
                                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(comm.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        RolePill("PUBLIC")
                                    }
                                    Text(
                                        "${comm.category} · ${comm.memberCount} members",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(onClick = {
                                    viewModel.joinPublicCommunity(comm) { id -> onOpenCommunity(id) }
                                }) {
                                    Text(if (comm.joinApprovalRequired) "Request" else "Join")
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
private fun CommunityMessengerRow(
    name: String,
    category: String,
    coverPreset: String,
    role: String,
    visibility: String,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        cornerRadius = 18.dp
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CommunityCoverBanner(
                coverPreset = coverPreset,
                coverData = null,
                modifier = Modifier.size(50.dp).clip(RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RolePill(role)
                RolePill(visibility)
            }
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

    LaunchedEffect(chatId) { viewModel.selectPrivateChat(chatId) }

    val activeChat = ((chatsState as? UiState.Success)?.data ?: emptyList()).firstOrNull { it.id == chatId }
    val otherUid = activeChat?.participantUids?.firstOrNull { it != viewModel.currentUserId } ?: ""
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
    var editingMessage by remember { mutableStateOf<PrivateMessage?>(null) }
    var showVideoUrlDialog by remember { mutableStateOf(false) }
    var fullscreenVideoMessage by remember { mutableStateOf<Pair<String?, PrivateMessage>?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val chat = activeChat ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val compressed = MediaUtils.compressUriToBase64(context, uri, maxDimension = 840)
                if (compressed != null) {
                    viewModel.sendPrivateMessage(
                        chat = chat,
                        text = input,
                        mediaData = compressed.base64,
                        messageType = "IMAGE",
                        replyTo = replyTarget
                    )
                    input = ""
                    replyTarget = null
                }
            }
        }
    }

    val chatVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val chat = activeChat ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                viewModel.showMessage("Saving video for playback...")
                MediaUtils.validateAndExtractVideoMeta(context, uri)
                    .onSuccess { meta ->
                        viewModel.sendPrivateMessage(
                            chat = chat,
                            text = input,
                            mediaData = meta.thumbnailBase64,
                            videoUrl = meta.uriString,
                            messageType = "VIDEO",
                            replyTo = replyTarget
                        )
                        input = ""
                        replyTarget = null
                    }
                    .onFailure { err ->
                        viewModel.showMessage(err.localizedMessage ?: "Unable to attach video.")
                    }
            }
        }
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
            targetLabel = "Reported Message",
            onDismiss = { reportTarget = null },
            onSubmit = { reason ->
                reportTarget = null
                viewModel.submitReport("MESSAGE", m.id, null, "${m.senderName}: ${m.text.take(80)}", reason)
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
            title = { Text("Send Video") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            showVideoUrlDialog = false
                            chatVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        modifier = Modifier.fillMaxWidth().testTag("chat_pick_device_video_button")
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Video from Device")
                    }
                    Text(
                        text = "Or paste a direct HTTPS video link:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("private_chat_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                UserAvatar(headerTitle, size = 38.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(headerTitle, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = when {
                            otherTyping -> "Typing..."
                            activeChat?.isGroup == true -> "${activeChat.participantUids.size} participants"
                            else -> "Private Conversation"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (otherTyping) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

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
                            subtitle = "Say hello to start this private conversation. Only authorized participants can see messages here."
                        )
                    }
                } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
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
                        val bmp = rememberBase64Bitmap(msg.mediaData)

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                border = if (!isMine) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                                modifier = Modifier.fillMaxWidth(0.84f)
                            ) {
                                val fg = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                Column(modifier = Modifier.padding(12.dp)) {
                                    if (activeChat?.isGroup == true && !isMine) {
                                        Text(msg.senderName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(2.dp))
                                    }
                                    if (!msg.replyToSnippet.isNullOrBlank()) {
                                        Text("↪ ${msg.replyToSnippet}", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(4.dp))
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
                                    } else if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Shared photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(10.dp))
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
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!msg.reaction.isNullOrBlank()) Text(msg.reaction)
                                        listOf("👍", "❤️", "😂").forEach { emoji ->
                                            Text(emoji, modifier = Modifier.clickable { viewModel.reactToPrivateMessage(chatId, msg.id, emoji) })
                                        }
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            text = "${formatTimestampShort(msg.createdAt)}${if (msg.edited) " · edited" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fg.copy(alpha = 0.7f)
                                        )
                                        if (isMine) {
                                            Icon(
                                                Icons.Default.DoneAll,
                                                contentDescription = "Read receipt",
                                                tint = if ((activeChat?.readByUids?.size ?: 0) >= 2) Color(0xFF81D4FA) else fg.copy(alpha = 0.6f),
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
                                                modifier = Modifier.size(15.dp).clickable { viewModel.deletePrivateMessage(chatId, msg.id) }
                                            )
                                        } else {
                                            Icon(
                                                Icons.AutoMirrored.Filled.Reply,
                                                contentDescription = "Reply",
                                                tint = fg.copy(alpha = 0.75f),
                                                modifier = Modifier.size(15.dp).clickable { replyTarget = msg }
                                            )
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

        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                if (replyTarget != null) {
                    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Replying to ${replyTarget!!.senderName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        TextButton(onClick = { replyTarget = null }) { Text("Cancel") }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Share photo")
                    }
                    IconButton(
                        onClick = { showVideoUrlDialog = true },
                        modifier = Modifier.testTag("private_message_attach_video")
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = "Share video URL")
                    }
                    OutlinedTextField(
                        value = input,
                        onValueChange = { newVal ->
                            input = newVal.take(2000)
                            activeChat?.let { viewModel.updateTypingIndicator(it, newVal.isNotBlank()) }
                        },
                        placeholder = { Text("Write a message...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("private_message_input")
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            val chat = activeChat ?: return@IconButton
                            if (input.isNotBlank()) {
                                viewModel.sendPrivateMessage(chat, input, replyTo = replyTarget)
                                input = ""
                                replyTarget = null
                            }
                        },
                        modifier = Modifier.testTag("private_message_send")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
