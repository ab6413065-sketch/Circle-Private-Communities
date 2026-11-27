package com.example.ui.create

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.data.model.AiAspectRatio
import com.example.data.model.AiImageModel
import com.example.data.model.AiImageSize
import com.example.data.model.CommunityCategories
import com.example.data.model.CommunitySecret
import com.example.data.model.CoverPresets
import com.example.data.model.ImageGenUiState
import com.example.data.model.PostDraft
import com.example.data.model.UiState
import com.example.ui.components.CircleErrorCard
import com.example.ui.components.GlassCard
import com.example.ui.components.formatDuration
import com.example.ui.components.rememberBase64Bitmap
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.CircleViewModel
import kotlinx.coroutines.launch

private data class CreationMenuOption(
    val mode: Int,
    val title: String,
    val icon: ImageVector
)

private val CreationOptions = listOf(
    CreationMenuOption(0, "Post / Photo", Icons.Default.PostAdd),
    CreationMenuOption(1, "Short Video", Icons.Default.VideoLibrary),
    CreationMenuOption(2, "Poll", Icons.Default.Poll),
    CreationMenuOption(5, "Story (24h)", Icons.Default.AutoStories),
    CreationMenuOption(3, "AI Studio", Icons.Default.AutoAwesome),
    CreationMenuOption(4, "Community", Icons.Default.Groups)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateScreen(
    viewModel: CircleViewModel,
    initialMode: Int = 0,
    onCommunityCreatedOpen: (String) -> Unit,
    onPostPublished: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val membershipsState by viewModel.membershipsState.collectAsStateWithLifecycle()
    val memberships = (membershipsState as? UiState.Success)?.data ?: emptyList()
    val draftsState by viewModel.draftsState.collectAsStateWithLifecycle()
    val drafts = (draftsState as? UiState.Success)?.data ?: emptyList()

    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()
    val selectedAiModel by viewModel.selectedAiModel.collectAsStateWithLifecycle()
    val selectedAiSize by viewModel.selectedAiSize.collectAsStateWithLifecycle()
    val selectedAiAspectRatio by viewModel.selectedAiAspectRatio.collectAsStateWithLifecycle()

    var mode by remember(initialMode) { mutableIntStateOf(initialMode) }
    var showDraftsDialog by remember { mutableStateOf(false) }

    // Destination: Social Feed vs Community
    var publishToCommunity by remember { mutableStateOf(false) }
    var selectedCommunityId by remember(memberships) { mutableStateOf(memberships.firstOrNull()?.communityId ?: "") }
    var audience by remember { mutableStateOf("PUBLIC") } // PUBLIC, FRIENDS, PRIVATE
    var commentsEnabled by remember { mutableStateOf(true) }

    // Post / Photo fields
    var postCaption by remember { mutableStateOf("") }
    var postTagsText by remember { mutableStateOf("") }
    var postLocation by remember { mutableStateOf("") }
    var isAnnouncement by remember { mutableStateOf(false) }
    var pickedPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var pickedPhotoSizeKb by remember { mutableStateOf(0L) }
    var isProcessingMedia by remember { mutableStateOf(false) }

    // Video fields
    var videoCaption by remember { mutableStateOf("") }
    var videoStreamUrl by remember { mutableStateOf("") }
    var videoThumbBase64 by remember { mutableStateOf<String?>(null) }
    var videoDurationSec by remember { mutableStateOf(0L) }
    var videoSizeKb by remember { mutableStateOf(0L) }
    var videoStatusInfo by remember { mutableStateOf<String?>(null) }
    var isShortVerticalVideo by remember { mutableStateOf(true) }

    // Poll fields
    var pollQuestion by remember { mutableStateOf("") }
    val pollOptions = remember { mutableStateListOf("", "") }
    var pollExpireHours by remember { mutableStateOf("24") }

    // Story fields
    var storyCaption by remember { mutableStateOf("") }
    var storyAudience by remember { mutableStateOf("PUBLIC") }
    var storyPhotoBase64 by remember { mutableStateOf<String?>(null) }
    var storyVideoUrl by remember { mutableStateOf<String?>(null) }
    var storyVideoStatus by remember { mutableStateOf<String?>(null) }

    // AI Studio fields
    var aiPrompt by remember { mutableStateOf("") }
    var aiPublishCaption by remember { mutableStateOf("") }

    // Community Creation fields
    var commName by remember { mutableStateOf("") }
    var commDesc by remember { mutableStateOf("") }
    var commCategory by remember { mutableStateOf(CommunityCategories.first()) }
    var commRules by remember { mutableStateOf("1. Respect every member's privacy.\n2. Keep discussions constructive and authentic.") }
    var commCoverPreset by remember { mutableStateOf(CoverPresets.first()) }
    var commCoverBase64 by remember { mutableStateOf<String?>(null) }
    var commVisibility by remember { mutableStateOf("PRIVATE") }
    var commApprovalRequired by remember { mutableStateOf(false) }
    var commMaxUses by remember { mutableStateOf("0") }
    var commExpireDays by remember { mutableStateOf("") }
    var createdSecretModal by remember { mutableStateOf<Pair<String, CommunitySecret>?>(null) }

    val postPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingMedia = true
                val compressed = MediaUtils.compressUriToBase64(context, uri)
                isProcessingMedia = false
                if (compressed != null) {
                    if (mode == 5) {
                        storyPhotoBase64 = compressed.base64
                        storyVideoUrl = null
                        storyVideoStatus = null
                    } else {
                        pickedPhotoBase64 = compressed.base64
                        pickedPhotoSizeKb = compressed.sizeKb.toLong()
                    }
                } else {
                    viewModel.showMessage("Could not process image. Please try another photo.")
                }
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingMedia = true
                val result = MediaUtils.validateAndExtractVideoMeta(context, uri)
                isProcessingMedia = false
                result.onSuccess { meta ->
                    if (mode == 5) {
                        storyPhotoBase64 = meta.thumbnailBase64
                        storyVideoUrl = meta.uriString
                        storyVideoStatus = "Video ready: ${formatDuration(meta.durationSec)} · ${meta.sizeKb} KB"
                    } else {
                        videoThumbBase64 = meta.thumbnailBase64
                        videoDurationSec = meta.durationSec
                        videoSizeKb = meta.sizeKb
                        videoStreamUrl = meta.uriString
                        videoStatusInfo = "Saved & validated: ${formatDuration(meta.durationSec)} · ${meta.sizeKb} KB"
                    }
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "Invalid video file."
                    if (mode == 5) storyVideoStatus = msg else videoStatusInfo = msg
                    viewModel.showMessage(msg)
                }
            }
        }
    }

    val coverPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = MediaUtils.compressUriToBase64(context, uri, maxDimension = 1080)
                if (compressed != null) commCoverBase64 = compressed.base64
            }
        }
    }

    if (showDraftsDialog) {
        AlertDialog(
            onDismissRequest = { showDraftsDialog = false },
            title = { Text("Saved Drafts (${drafts.size})") },
            text = {
                if (drafts.isEmpty()) {
                    Text("No saved drafts yet. Tap 'Save Draft' while writing to keep your work.", style = MaterialTheme.typography.bodySmall)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        drafts.take(6).forEach { draft ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    postCaption = draft.caption
                                    postTagsText = draft.tagsText
                                    postLocation = draft.location
                                    audience = draft.audience
                                    if (draft.pollQuestion.isNotBlank()) {
                                        pollQuestion = draft.pollQuestion
                                        pollOptions.clear()
                                        pollOptions.addAll(draft.pollOptions.ifEmpty { listOf("", "") })
                                        mode = 2
                                    } else {
                                        mode = 0
                                    }
                                    showDraftsDialog = false
                                    viewModel.showMessage("Draft loaded!")
                                }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(draft.postType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        Text(
                                            draft.caption.ifBlank { draft.pollQuestion.ifBlank { "Untitled draft" } },
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteDraft(draft.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete draft", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDraftsDialog = false }) { Text("Close") } }
        )
    }

    if (createdSecretModal != null) {
        val (commId, secret) = createdSecretModal!!
        val inviteLink = CryptoUtils.buildInviteLink(secret.inviteCode)
        AlertDialog(
            onDismissRequest = {
                createdSecretModal = null
                onCommunityCreatedOpen(commId)
            },
            title = { Text("Community Ready!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Share either the invitation link or passcode with people you trust. Only SHA-256 hashes are stored publicly for verification.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Invitation Link", style = MaterialTheme.typography.labelSmall)
                                Text(inviteLink, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFamily)
                            }
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(inviteLink))
                                viewModel.showMessage("Invite link copied!")
                            }) { Icon(Icons.Default.ContentCopy, contentDescription = "Copy link") }
                        }
                    }
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Unique Passcode", style = MaterialTheme.typography.labelSmall)
                                Text(secret.passcode, style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFamily)
                            }
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(secret.passcode))
                                viewModel.showMessage("Passcode copied!")
                            }) { Icon(Icons.Default.ContentCopy, contentDescription = "Copy passcode") }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    createdSecretModal = null
                    onCommunityCreatedOpen(commId)
                }) { Text("Open Community") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Creation Action Menu Header
        Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), tonalElevation = 2.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Create Studio", style = MaterialTheme.typography.headlineLarge)
                        Text("Posts, Short Videos, Polls, Stories, AI Art & Communities", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { showDraftsDialog = true }, modifier = Modifier.testTag("open_drafts_button")) {
                        Icon(Icons.Default.Drafts, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Drafts (${drafts.size})", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CreationOptions.forEach { opt ->
                        FilterChip(
                            selected = mode == opt.mode,
                            onClick = { mode = opt.mode },
                            leadingIcon = { Icon(opt.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(opt.title, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag("create_tab_${opt.mode}")
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (mode) {
                // 0: PERSONAL / PUBLIC / COMMUNITY POST + PHOTO
                0 -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Publish Destination", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !publishToCommunity,
                                    onClick = { publishToCommunity = false },
                                    label = { Text("Social Feed") }
                                )
                                FilterChip(
                                    selected = publishToCommunity,
                                    onClick = { publishToCommunity = true },
                                    label = { Text("Community (${memberships.size})") }
                                )
                            }

                            if (!publishToCommunity) {
                                Text("Audience", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("PUBLIC" to "Public", "FRIENDS" to "Friends Only", "PRIVATE" to "Only Me").forEach { (key, label) ->
                                        FilterChip(selected = audience == key, onClick = { audience = key }, label = { Text(label) })
                                    }
                                }
                            } else if (memberships.isEmpty()) {
                                Text("Join or create a community first to publish community posts.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            } else {
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    memberships.forEach { m ->
                                        FilterChip(
                                            selected = selectedCommunityId == m.communityId,
                                            onClick = { selectedCommunityId = m.communityId },
                                            label = { Text(m.communityName) }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = postCaption,
                                onValueChange = { postCaption = it.take(2500) },
                                label = { Text("What's on your mind?") },
                                placeholder = { Text("Write a post, story, or photo caption...") },
                                minLines = 4,
                                modifier = Modifier.fillMaxWidth().testTag("post_caption_input")
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = postTagsText,
                                    onValueChange = { postTagsText = it.take(160) },
                                    label = { Text("Tags (comma separated)") },
                                    placeholder = { Text("design, travel") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = postLocation,
                                    onValueChange = { postLocation = it.take(80) },
                                    label = { Text("Location") },
                                    placeholder = { Text("Optional") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { postPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    modifier = Modifier.testTag("pick_post_photo_button")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (pickedPhotoBase64 != null) "Change Photo" else "Upload Photo")
                                }
                                if (pickedPhotoBase64 != null) {
                                    TextButton(onClick = { pickedPhotoBase64 = null; pickedPhotoSizeKb = 0L }) {
                                        Text("Remove ($pickedPhotoSizeKb KB)")
                                    }
                                }
                            }

                            if (isProcessingMedia) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Optimizing media...", style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            val previewBmp = rememberBase64Bitmap(pickedPhotoBase64)
                            if (previewBmp != null) {
                                Image(
                                    bitmap = previewBmp.asImageBitmap(),
                                    contentDescription = "Selected photo preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(14.dp))
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Allow Comments", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = commentsEnabled, onCheckedChange = { commentsEnabled = it })
                            }

                            val activeMembership = memberships.firstOrNull { it.communityId == selectedCommunityId } ?: memberships.firstOrNull()
                            val isAdmin = publishToCommunity && activeMembership != null &&
                                activeMembership.role in listOf("OWNER", "ADMIN", "CO_ADMIN", "MODERATOR")
                            if (isAdmin) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Pin as Announcement", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Switch(checked = isAnnouncement, onCheckedChange = { isAnnouncement = it })
                                }
                            }

                            val parsedTags = postTagsText.split(",", " ").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.saveDraft(
                                            PostDraft(
                                                postType = if (pickedPhotoBase64 != null) "PHOTO" else "TEXT",
                                                audience = audience,
                                                caption = postCaption,
                                                tagsText = postTagsText,
                                                location = postLocation,
                                                communityId = if (publishToCommunity) activeMembership?.communityId else null
                                            )
                                        )
                                    },
                                    enabled = postCaption.isNotBlank(),
                                    modifier = Modifier.height(50.dp)
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Draft")
                                }
                                Button(
                                    onClick = {
                                        if (publishToCommunity && activeMembership != null) {
                                            val postType = when {
                                                isAnnouncement && isAdmin -> "ANNOUNCEMENT"
                                                pickedPhotoBase64 != null -> "PHOTO"
                                                else -> "TEXT"
                                            }
                                            viewModel.publishPost(
                                                communityId = activeMembership.communityId,
                                                communityName = activeMembership.communityName,
                                                caption = postCaption,
                                                postType = postType,
                                                mediaData = pickedPhotoBase64,
                                                mediaSizeKb = pickedPhotoSizeKb,
                                                tags = parsedTags,
                                                location = postLocation,
                                                commentsEnabled = commentsEnabled,
                                                pinned = isAnnouncement && isAdmin,
                                                onPublished = {
                                                    postCaption = ""; postTagsText = ""; postLocation = ""; pickedPhotoBase64 = null; isAnnouncement = false
                                                    onPostPublished()
                                                }
                                            )
                                        } else {
                                            viewModel.publishSocialPost(
                                                caption = postCaption,
                                                postType = if (pickedPhotoBase64 != null) "PHOTO" else "TEXT",
                                                audience = audience,
                                                mediaData = pickedPhotoBase64,
                                                mediaSizeKb = pickedPhotoSizeKb,
                                                tags = parsedTags,
                                                location = postLocation,
                                                commentsEnabled = commentsEnabled,
                                                onPublished = {
                                                    postCaption = ""; postTagsText = ""; postLocation = ""; pickedPhotoBase64 = null
                                                    onPostPublished()
                                                }
                                            )
                                        }
                                    },
                                    enabled = (postCaption.isNotBlank() || pickedPhotoBase64 != null) && (!publishToCommunity || activeMembership != null),
                                    modifier = Modifier.weight(1f).height(50.dp).testTag("publish_post_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (publishToCommunity && activeMembership != null) "Post to ${activeMembership.communityName}" else "Publish Post")
                                }
                            }
                        }
                    }
                }

                // 1: UPLOAD VIDEO / CREATE SHORT VIDEO
                1 -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Upload Video / Short Video", style = MaterialTheme.typography.headlineMedium)
                            Text(
                                "Pick a video from your device (up to 3 min / 100 MB) to auto-extract a crisp thumbnail, or paste a direct HTTPS MP4 URL for cross-device streaming in CIRCLE Videos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = isShortVerticalVideo, onClick = { isShortVerticalVideo = true }, label = { Text("Short Vertical Video") })
                                FilterChip(selected = !isShortVerticalVideo, onClick = { isShortVerticalVideo = false }, label = { Text("Standard Video Post") })
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("PUBLIC" to "Public", "FRIENDS" to "Friends Only").forEach { (key, label) ->
                                    FilterChip(selected = audience == key, onClick = { audience = key }, label = { Text(label) })
                                }
                            }

                            OutlinedButton(
                                onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                modifier = Modifier.fillMaxWidth().testTag("pick_video_button")
                            ) {
                                Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (videoThumbBase64 != null) "Change Device Video" else "Select Video from Device")
                            }

                            if (isProcessingMedia) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Validating video size, duration & extracting frame...", style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            if (!videoStatusInfo.isNullOrBlank()) {
                                Text(videoStatusInfo!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }

                            val thumbBmp = rememberBase64Bitmap(videoThumbBase64)
                            if (thumbBmp != null) {
                                Image(
                                    bitmap = thumbBmp.asImageBitmap(),
                                    contentDescription = "Video thumbnail preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp))
                                )
                            }

                            OutlinedTextField(
                                value = videoStreamUrl,
                                onValueChange = { videoStreamUrl = it.take(500) },
                                label = { Text("Streamable Video URL (optional HTTPS MP4)") },
                                placeholder = { Text("https://.../clip.mp4") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = videoCaption,
                                onValueChange = { videoCaption = it.take(1500) },
                                label = { Text("Video Caption") },
                                placeholder = { Text("Describe your video...") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth().testTag("video_caption_input")
                            )

                            OutlinedTextField(
                                value = postTagsText,
                                onValueChange = { postTagsText = it.take(160) },
                                label = { Text("Hashtags (comma separated)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Allow Comments", style = MaterialTheme.typography.bodyMedium)
                                Switch(checked = commentsEnabled, onCheckedChange = { commentsEnabled = it })
                            }

                            Button(
                                onClick = {
                                    val tags = postTagsText.split(",", " ").map { it.trim().removePrefix("#") }.filter { it.isNotBlank() }
                                    viewModel.publishSocialPost(
                                        caption = videoCaption,
                                        postType = if (isShortVerticalVideo) "SHORT_VIDEO" else "VIDEO",
                                        audience = audience,
                                        mediaData = videoThumbBase64,
                                        videoUrl = videoStreamUrl.ifBlank { null },
                                        videoDurationSec = videoDurationSec,
                                        mediaSizeKb = videoSizeKb,
                                        tags = tags,
                                        commentsEnabled = commentsEnabled,
                                        onPublished = {
                                            videoCaption = ""; videoStreamUrl = ""; videoThumbBase64 = null; videoDurationSec = 0L; videoStatusInfo = null
                                            onPostPublished()
                                        }
                                    )
                                },
                                enabled = videoCaption.isNotBlank() || videoThumbBase64 != null || videoStreamUrl.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("publish_video_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Publish Video")
                            }
                        }
                    }
                }

                // 2: CREATE POLL
                2 -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Create Interactive Poll", style = MaterialTheme.typography.headlineMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = !publishToCommunity, onClick = { publishToCommunity = false }, label = { Text("Social Feed") })
                                FilterChip(selected = publishToCommunity, onClick = { publishToCommunity = true }, label = { Text("Community") })
                            }
                            if (publishToCommunity && memberships.isNotEmpty()) {
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    memberships.forEach { m ->
                                        FilterChip(selected = selectedCommunityId == m.communityId, onClick = { selectedCommunityId = m.communityId }, label = { Text(m.communityName) })
                                    }
                                }
                            } else if (!publishToCommunity) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("PUBLIC" to "Public", "FRIENDS" to "Friends").forEach { (k, l) ->
                                        FilterChip(selected = audience == k, onClick = { audience = k }, label = { Text(l) })
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = pollQuestion,
                                onValueChange = { pollQuestion = it.take(240) },
                                label = { Text("Poll Question") },
                                placeholder = { Text("Ask your people a question...") },
                                modifier = Modifier.fillMaxWidth().testTag("poll_question_input")
                            )

                            pollOptions.forEachIndexed { idx, value ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = value,
                                        onValueChange = { pollOptions[idx] = it.take(100) },
                                        label = { Text("Option ${idx + 1}") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (pollOptions.size > 2) {
                                        IconButton(onClick = { pollOptions.removeAt(idx) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove option")
                                        }
                                    }
                                }
                            }

                            if (pollOptions.size < 6) {
                                OutlinedButton(onClick = { pollOptions.add("") }) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Option")
                                }
                            }

                            OutlinedTextField(
                                value = pollExpireHours,
                                onValueChange = { pollExpireHours = it.filter { ch -> ch.isDigit() }.take(3) },
                                label = { Text("Poll Duration (hours)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            val validOpts = pollOptions.map { it.trim() }.filter { it.isNotBlank() }
                            val activeComm = memberships.firstOrNull { it.communityId == selectedCommunityId } ?: memberships.firstOrNull()
                            Button(
                                onClick = {
                                    val hrs = pollExpireHours.toIntOrNull() ?: 24
                                    if (publishToCommunity && activeComm != null) {
                                        viewModel.publishPost(
                                            communityId = activeComm.communityId,
                                            communityName = activeComm.communityName,
                                            caption = pollQuestion,
                                            postType = "POLL",
                                            pollQuestion = pollQuestion,
                                            pollOptions = validOpts,
                                            pollExpiresInHours = hrs,
                                            onPublished = {
                                                pollQuestion = ""; pollOptions.clear(); pollOptions.addAll(listOf("", ""))
                                                onPostPublished()
                                            }
                                        )
                                    } else {
                                        viewModel.publishSocialPost(
                                            caption = pollQuestion,
                                            postType = "POLL",
                                            audience = audience,
                                            pollQuestion = pollQuestion,
                                            pollOptions = validOpts,
                                            pollExpiresInHours = hrs,
                                            onPublished = {
                                                pollQuestion = ""; pollOptions.clear(); pollOptions.addAll(listOf("", ""))
                                                onPostPublished()
                                            }
                                        )
                                    }
                                },
                                enabled = pollQuestion.isNotBlank() && validOpts.size >= 2 && (!publishToCommunity || activeComm != null),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("publish_poll_button")
                            ) {
                                Icon(Icons.Default.Poll, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Publish Poll")
                            }
                        }
                    }
                }

                // 3: AI ART STUDIO (PRESERVED + ENHANCED FOR SOCIAL & COMMUNITIES)
                3 -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("CIRCLE AI Art Studio", style = MaterialTheme.typography.headlineMedium)
                                    Text(
                                        "Generate artwork with Firebase AI Logic and share to your feed or communities.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text("Generation Model", style = MaterialTheme.typography.titleSmall)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AiImageModel.entries.forEach { modelChoice ->
                                    FilterChip(
                                        selected = selectedAiModel == modelChoice,
                                        onClick = { viewModel.selectAiModel(modelChoice) },
                                        label = {
                                            Column(modifier = Modifier.padding(vertical = 2.dp)) {
                                                Text(modelChoice.displayName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                                Text(modelChoice.subtitle, style = MaterialTheme.typography.labelSmall)
                                            }
                                        },
                                        modifier = Modifier.weight(1f).testTag("ai_model_${modelChoice.name}")
                                    )
                                }
                            }

                            Text("Resolution", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AiImageSize.entries.forEach { sizeOption ->
                                    FilterChip(
                                        selected = selectedAiSize == sizeOption,
                                        onClick = { viewModel.selectAiSize(sizeOption) },
                                        label = { Text(sizeOption.label, fontFamily = JetBrainsMonoFamily) }
                                    )
                                }
                            }

                            Text("Aspect Ratio", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AiAspectRatio.entries.forEach { ratio ->
                                    FilterChip(
                                        selected = selectedAiAspectRatio == ratio,
                                        onClick = { viewModel.selectAiAspectRatio(ratio) },
                                        label = { Text(ratio.label, fontFamily = JetBrainsMonoFamily) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = aiPrompt,
                                onValueChange = { aiPrompt = it.take(600) },
                                label = { Text("Describe your artwork") },
                                placeholder = { Text("Midnight obsidian skyline with golden aurora reflections...") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth().testTag("ai_prompt_input")
                            )

                            Button(
                                onClick = { viewModel.generateAiArtwork(aiPrompt) },
                                enabled = aiPrompt.trim().length >= 3 && imageGenState !is ImageGenUiState.Loading,
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_ai_image_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Generate ${selectedAiSize.label} (${selectedAiAspectRatio.label})")
                            }
                        }
                    }

                    when (val gen = imageGenState) {
                        is ImageGenUiState.Idle -> Unit
                        is ImageGenUiState.Loading -> {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator()
                                    Spacer(Modifier.height(12.dp))
                                    Text("Synthesizing ${selectedAiSize.label} artwork...", style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                        is ImageGenUiState.Error -> {
                            CircleErrorCard(
                                message = gen.message,
                                onRetry = { if (aiPrompt.trim().length >= 3) viewModel.generateAiArtwork(aiPrompt) }
                            )
                        }
                        is ImageGenUiState.Success -> {
                            GlassCard(modifier = Modifier.fillMaxWidth(), borderColor = MaterialTheme.colorScheme.secondary) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("${gen.modelLabel} · ${gen.imageSize.label} · ${gen.aspectRatio.label}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                    Image(
                                        bitmap = gen.bitmap.asImageBitmap(),
                                        contentDescription = "Generated AI Artwork",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                    )
                                    OutlinedTextField(
                                        value = aiPublishCaption,
                                        onValueChange = { aiPublishCaption = it.take(500) },
                                        label = { Text("Caption (optional)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    MediaUtils.saveBitmapToGallery(context, gen.bitmap, "CIRCLE_AI")
                                                        .onSuccess { viewModel.showMessage("Saved $it to Pictures/Circle") }
                                                        .onFailure { viewModel.showMessage("Save failed: ${it.localizedMessage}") }
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Save")
                                        }
                                        Button(
                                            onClick = {
                                                viewModel.publishAiArtworkToSocialFeed(
                                                    audience = "PUBLIC",
                                                    caption = aiPublishCaption.ifBlank { gen.prompt },
                                                    onPublished = { aiPublishCaption = ""; onPostPublished() }
                                                )
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Post to Feed") }
                                    }
                                    if (memberships.isNotEmpty()) {
                                        val target = memberships.firstOrNull { it.communityId == selectedCommunityId } ?: memberships.first()
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.publishAiArtworkToCommunity(
                                                    communityId = target.communityId,
                                                    communityName = target.communityName,
                                                    caption = aiPublishCaption.ifBlank { gen.prompt },
                                                    onPublished = { aiPublishCaption = ""; onPostPublished() }
                                                )
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("Share to ${target.communityName}") }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4: CREATE COMMUNITY (PUBLIC OR PRIVATE + OPEN OR APPROVAL)
                4 -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Create Community", style = MaterialTheme.typography.headlineMedium)
                            Text("Launch a Public discoverable hub or a Private invite/passcode circle.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                            Text("Visibility", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = commVisibility == "PUBLIC", onClick = { commVisibility = "PUBLIC" }, label = { Text("Public Community") })
                                FilterChip(selected = commVisibility == "PRIVATE", onClick = { commVisibility = "PRIVATE" }, label = { Text("Private Circle") })
                            }

                            if (commVisibility == "PUBLIC") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Require Admin Approval", style = MaterialTheme.typography.titleSmall)
                                        Text("Approve join requests before new members enter", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = commApprovalRequired, onCheckedChange = { commApprovalRequired = it })
                                }
                            }

                            OutlinedTextField(
                                value = commName,
                                onValueChange = { commName = it.take(80) },
                                label = { Text("Community Name") },
                                placeholder = { Text("e.g., Founders & Creators") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("create_community_name_input")
                            )

                            OutlinedTextField(
                                value = commDesc,
                                onValueChange = { commDesc = it.take(600) },
                                label = { Text("Description") },
                                placeholder = { Text("What brings this community together?") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth().testTag("create_community_desc_input")
                            )

                            Text("Category", style = MaterialTheme.typography.titleSmall)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CommunityCategories.forEach { cat ->
                                    FilterChip(selected = commCategory == cat, onClick = { commCategory = cat }, label = { Text(cat) })
                                }
                            }

                            Text("Cover Style", style = MaterialTheme.typography.titleSmall)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CoverPresets.forEach { preset ->
                                    FilterChip(
                                        selected = commCoverPreset == preset && commCoverBase64 == null,
                                        onClick = { commCoverPreset = preset; commCoverBase64 = null },
                                        label = { Text(preset.lowercase().replaceFirstChar { it.uppercase() }) }
                                    )
                                }
                                OutlinedButton(onClick = {
                                    coverPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (commCoverBase64 != null) "Cover Selected" else "Upload Cover")
                                }
                            }

                            OutlinedTextField(
                                value = commRules,
                                onValueChange = { commRules = it.take(2000) },
                                label = { Text("Community Rules") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = commMaxUses,
                                    onValueChange = { commMaxUses = it.filter { ch -> ch.isDigit() }.take(5) },
                                    label = { Text("Invite Max Uses (0=∞)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = commExpireDays,
                                    onValueChange = { commExpireDays = it.filter { ch -> ch.isDigit() }.take(3) },
                                    label = { Text("Expire Days (optional)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Button(
                                onClick = {
                                    viewModel.createCommunity(
                                        name = commName,
                                        description = commDesc,
                                        category = commCategory,
                                        rulesText = commRules,
                                        coverPreset = commCoverPreset,
                                        coverData = commCoverBase64,
                                        maxUses = commMaxUses.toLongOrNull() ?: 0L,
                                        expiresInDays = commExpireDays.toIntOrNull(),
                                        visibility = commVisibility,
                                        joinApprovalRequired = commApprovalRequired,
                                        onCreated = { commId, secret ->
                                            commName = ""; commDesc = ""; commCoverBase64 = null
                                            createdSecretModal = commId to secret
                                        }
                                    )
                                },
                                enabled = commName.trim().length >= 2,
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("submit_create_community_button")
                            ) {
                                Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (commVisibility == "PUBLIC") "Create Public Community" else "Create Private Circle")
                            }
                        }
                    }
                }

                // 5: CREATE 24-HOUR STORY
                else -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Create 24-Hour Story", style = MaterialTheme.typography.headlineMedium)
                            Text("Share a photo, video clip, or thought that stays live at the top of Home for 24 hours.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = storyAudience == "PUBLIC", onClick = { storyAudience = "PUBLIC" }, label = { Text("Public") })
                                FilterChip(selected = storyAudience == "FRIENDS", onClick = { storyAudience = "FRIENDS" }, label = { Text("Friends Only") })
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { postPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    modifier = Modifier.weight(1f).testTag("pick_story_photo_button")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (storyPhotoBase64 != null && storyVideoUrl == null) "Change Photo" else "Photo")
                                }
                                OutlinedButton(
                                    onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                    modifier = Modifier.weight(1f).testTag("pick_story_video_button")
                                ) {
                                    Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (storyVideoUrl != null) "Change Video" else "Video")
                                }
                            }

                            if (isProcessingMedia) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Saving media...", style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            if (!storyVideoStatus.isNullOrBlank()) {
                                Text(storyVideoStatus!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }

                            val storyBmp = rememberBase64Bitmap(storyPhotoBase64)
                            if (storyBmp != null) {
                                Image(
                                    bitmap = storyBmp.asImageBitmap(),
                                    contentDescription = "Story preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(14.dp))
                                )
                            }

                            OutlinedTextField(
                                value = storyCaption,
                                onValueChange = { storyCaption = it.take(280) },
                                label = { Text("Story Caption") },
                                placeholder = { Text("Say something for the next 24 hours...") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth().testTag("story_caption_input")
                            )

                            Button(
                                onClick = {
                                    val isVideoStory = !storyVideoUrl.isNullOrBlank()
                                    viewModel.createStory(
                                        mediaData = storyPhotoBase64,
                                        videoUrl = storyVideoUrl,
                                        mediaType = if (isVideoStory) "VIDEO" else "PHOTO",
                                        caption = storyCaption,
                                        audience = storyAudience,
                                        onDone = {
                                            storyCaption = ""
                                            storyPhotoBase64 = null
                                            storyVideoUrl = null
                                            storyVideoStatus = null
                                            onPostPublished()
                                        }
                                    )
                                },
                                enabled = storyCaption.isNotBlank() || storyPhotoBase64 != null || !storyVideoUrl.isNullOrBlank(),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("publish_story_button")
                            ) {
                                Icon(Icons.Default.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Share Story (24h)")
                            }
                        }
                    }
                }
            }
        }
    }
}
