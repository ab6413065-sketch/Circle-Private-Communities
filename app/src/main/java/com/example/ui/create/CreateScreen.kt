package com.example.ui.create

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Drafts
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import coil.compose.AsyncImage
import com.example.core.BackgroundUploadKind
import com.example.core.CameraCaptureHelper
import com.example.core.CloudStorageUploader
import com.example.core.CryptoUtils
import com.example.core.MediaUtils
import com.example.core.SelectedMusicClip
import com.example.data.model.AiAspectRatio
import com.example.data.model.AiImageModel
import com.example.data.model.AiImageSize
import com.example.data.model.CommunityCategories
import com.example.data.model.CommunitySecret
import com.example.data.model.CoverPresets
import com.example.data.model.ImageGenUiState
import com.example.data.model.PostDraft
import com.example.data.model.UiState
import com.example.data.model.UserMembership
import com.example.ui.components.CircleErrorCard
import com.example.ui.components.CircleInlineVideoPlayer
import com.example.ui.components.CircleMediaImage
import com.example.ui.components.FileAttachmentCard
import com.example.ui.components.GlassCard
import com.example.ui.components.MusicPickerBottomSheet
import com.example.ui.components.MusicStickerPill
import com.example.ui.components.NativeVideoPlayerDialog
import com.example.ui.components.formatDuration
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.CircleViewModel
import kotlinx.coroutines.launch

private data class CreationMenuOption(
    val mode: Int,
    val title: String,
    val icon: ImageVector
)

private val CreationOptions = listOf(
    CreationMenuOption(0, "Post", Icons.Default.PostAdd),
    CreationMenuOption(1, "Video / Reel", Icons.Default.VideoLibrary),
    CreationMenuOption(5, "Story", Icons.Default.AutoStories),
    CreationMenuOption(2, "Poll", Icons.Default.Poll),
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
    val aiChatMessages by viewModel.aiChatMessages.collectAsStateWithLifecycle()
    val aiChatLoading by viewModel.aiChatLoading.collectAsStateWithLifecycle()
    val aiChatError by viewModel.aiChatError.collectAsStateWithLifecycle()
    val aiConversations by viewModel.aiConversationsState.collectAsStateWithLifecycle()

    var mode by remember(initialMode) { mutableIntStateOf(initialMode) }
    var aiStudioSubTab by remember { mutableIntStateOf(0) } // 0 = AI Assistant, 1 = AI Art Studio
    var aiChatInput by remember { mutableStateOf("") }
    var showDraftsDialog by remember { mutableStateOf(false) }
    var showAiHistoryDialog by remember { mutableStateOf(false) }

    // Unified Audience / Destination: Social Feed (PUBLIC / FRIENDS / PRIVATE) OR Specific Community
    var publishToCommunity by remember { mutableStateOf(false) }
    var selectedCommunityId by remember(memberships) { mutableStateOf(memberships.firstOrNull()?.communityId ?: "") }
    var audience by remember { mutableStateOf("PUBLIC") }
    var commentsEnabled by remember { mutableStateOf(true) }

    // Post / Photo / File fields (Instagram-style local staging; uploads in background on Share)
    var postCaption by remember { mutableStateOf("") }
    var postTagsText by remember { mutableStateOf("") }
    var postLocation by remember { mutableStateOf("") }
    var isAnnouncement by remember { mutableStateOf(false) }
    var localPostPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pickedPhotoUrl by remember { mutableStateOf<String?>(null) }
    var pickedPhotoSizeKb by remember { mutableStateOf(0L) }
    var pickedFileUrl by remember { mutableStateOf<String?>(null) }
    var pickedFileName by remember { mutableStateOf<String?>(null) }
    var pickedFileSizeKb by remember { mutableStateOf(0L) }
    var isProcessingMedia by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    var uploadStatusLabel by remember { mutableStateOf<String?>(null) }
    var uploadErrorMessage by remember { mutableStateOf<String?>(null) }
    var retryUploadAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    // Video / Reel fields (local preview -> background WorkManager upload on Publish)
    var videoCaption by remember { mutableStateOf("") }
    var localVideoUri by remember { mutableStateOf<Uri?>(null) }
    var videoStreamUrl by remember { mutableStateOf("") }
    var videoThumbUrl by remember { mutableStateOf<String?>(null) }
    var videoDurationSec by remember { mutableStateOf(0L) }
    var videoSizeKb by remember { mutableStateOf(0L) }
    var videoStatusInfo by remember { mutableStateOf<String?>(null) }
    var isShortVerticalVideo by remember { mutableStateOf(true) }
    var showFullscreenVideoPreview by remember { mutableStateOf(false) }
    var videoMusicClip by remember { mutableStateOf<SelectedMusicClip?>(null) }

    // Poll fields
    var pollQuestion by remember { mutableStateOf("") }
    val pollOptions = remember { mutableStateListOf("", "") }
    var pollExpireHours by remember { mutableStateOf("24") }

    // Story fields (local preview -> background WorkManager upload on Share)
    var storyCaption by remember { mutableStateOf("") }
    var storyAudience by remember { mutableStateOf("PUBLIC") }
    var localStoryMediaUri by remember { mutableStateOf<Uri?>(null) }
    var localStoryIsVideo by remember { mutableStateOf(false) }
    var localStoryDurationSec by remember { mutableStateOf(0L) }
    var storyPhotoUrl by remember { mutableStateOf<String?>(null) }
    var storyVideoUrl by remember { mutableStateOf<String?>(null) }
    var storyVideoStatus by remember { mutableStateOf<String?>(null) }
    var storyMusicClip by remember { mutableStateOf<SelectedMusicClip?>(null) }
    var showMusicPickerForMode by remember { mutableStateOf<Int?>(null) }

    // AI Studio fields
    var aiPrompt by remember { mutableStateOf("") }
    var aiPublishCaption by remember { mutableStateOf("") }

    // Community Creation fields
    var commName by remember { mutableStateOf("") }
    var commDesc by remember { mutableStateOf("") }
    var commCategory by remember { mutableStateOf(CommunityCategories.first()) }
    var commRules by remember { mutableStateOf("1. Respect every member's privacy.\n2. Keep discussions constructive and authentic.") }
    var commCoverPreset by remember { mutableStateOf(CoverPresets.first()) }
    var commCoverUrl by remember { mutableStateOf<String?>(null) }
    var commVisibility by remember { mutableStateOf("PRIVATE") }
    var commApprovalRequired by remember { mutableStateOf(false) }
    var commAdminOnlyMode by remember { mutableStateOf(false) }
    var commAllowMembersToAdd by remember { mutableStateOf(true) }
    var commMaxUses by remember { mutableStateOf("0") }
    var commExpireDays by remember { mutableStateOf("") }
    var createdSecretModal by remember { mutableStateOf<Pair<String, CommunitySecret>?>(null) }

    // Live Camera Capture pending FileProvider URIs
    var pendingCameraPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraVideoUri by remember { mutableStateOf<Uri?>(null) }

    // Instagram-style local preview: NEVER upload until user taps Share / Publish
    fun handlePickedPhotoUri(uri: Uri) {
        uploadErrorMessage = null
        retryUploadAction = null
        if (mode == 5) {
            localStoryMediaUri = uri
            localStoryIsVideo = false
            localStoryDurationSec = 0L
            storyPhotoUrl = null
            storyVideoUrl = null
            storyVideoStatus = "Photo selected · will upload in background when you share"
        } else {
            localPostPhotoUri = uri
            pickedPhotoUrl = null
            pickedPhotoSizeKb = 0L
        }
    }

    fun handlePickedVideoUri(uri: Uri) {
        scope.launch {
            isProcessingMedia = true
            uploadErrorMessage = null
            retryUploadAction = null
            uploadProgress = 0.25f
            uploadStatusLabel = "Preparing local video preview..."
            val metaResult = MediaUtils.validateAndExtractVideoMeta(context, uri)
            isProcessingMedia = false
            uploadStatusLabel = null
            metaResult.onSuccess { meta ->
                val persistedUri = Uri.parse(meta.uriString)
                if (mode == 5) {
                    localStoryMediaUri = persistedUri
                    localStoryIsVideo = true
                    localStoryDurationSec = meta.durationSec
                    storyPhotoUrl = meta.thumbnailBase64
                    storyVideoUrl = null
                    storyVideoStatus = "Video ready (${formatDuration(meta.durationSec)}) · uploads in background on Share"
                } else {
                    localVideoUri = persistedUri
                    videoThumbUrl = meta.thumbnailBase64
                    videoDurationSec = meta.durationSec
                    videoSizeKb = meta.sizeKb
                    videoStreamUrl = ""
                    videoStatusInfo = "Video ready (${formatDuration(meta.durationSec)} · ${meta.sizeKb} KB) · uploads in background on Publish"
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Invalid video file."
                uploadErrorMessage = msg
                if (mode == 5) storyVideoStatus = msg else videoStatusInfo = msg
                viewModel.showMessage(msg)
            }
        }
    }

    val postPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) handlePickedPhotoUri(uri)
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) handlePickedVideoUri(uri)
    }

    val cameraPhotoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = pendingCameraPhotoUri
        pendingCameraPhotoUri = null
        if (saved && uri != null) handlePickedPhotoUri(uri)
    }

    val cameraVideoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { saved ->
        val uri = pendingCameraVideoUri
        pendingCameraVideoUri = null
        if (saved && uri != null) handlePickedVideoUri(uri)
    }

    fun launchLiveCameraPhoto() {
        CameraCaptureHelper.createPhotoUri(context)
            .onSuccess { uri ->
                pendingCameraPhotoUri = uri
                cameraPhotoLauncher.launch(uri)
            }
            .onFailure { viewModel.showMessage("Unable to open camera on this device.") }
    }

    fun launchLiveCameraVideo() {
        CameraCaptureHelper.createVideoUri(context)
            .onSuccess { uri ->
                pendingCameraVideoUri = uri
                cameraVideoLauncher.launch(uri)
            }
            .onFailure { viewModel.showMessage("Unable to open video camera on this device.") }
    }

    fun handlePickedFileUri(uri: Uri) {
        scope.launch {
            isProcessingMedia = true
            uploadErrorMessage = null
            retryUploadAction = null
            uploadProgress = 0.08f
            uploadStatusLabel = "Uploading file attachment to cloud..."
            val result = CloudStorageUploader.uploadFileUri(
                context = context,
                uri = uri,
                folderPath = "social/${viewModel.currentUserId}/files",
                onProgress = { uploadProgress = it }
            )
            isProcessingMedia = false
            uploadStatusLabel = null
            result.onSuccess { uploaded ->
                pickedFileUrl = uploaded.downloadUrl
                pickedFileName = uploaded.fileName
                pickedFileSizeKb = uploaded.sizeKb
                viewModel.showMessage("File uploaded: ${uploaded.fileName}")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "File upload failed."
                uploadErrorMessage = msg
                retryUploadAction = { handlePickedFileUri(uri) }
                viewModel.showMessage(msg)
            }
        }
    }

    val postFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handlePickedFileUri(uri)
    }

    fun handlePickedCoverUri(uri: Uri) {
        scope.launch {
            isProcessingMedia = true
            uploadErrorMessage = null
            retryUploadAction = null
            uploadProgress = 0.1f
            uploadStatusLabel = "Uploading cover photo..."
            val res = CloudStorageUploader.uploadImageUri(
                context = context,
                uri = uri,
                folderPath = "users/${viewModel.currentUserId}/covers",
                maxDimension = 1200,
                onProgress = { uploadProgress = it }
            )
            isProcessingMedia = false
            uploadStatusLabel = null
            res.onSuccess { commCoverUrl = it.downloadUrl }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Cover upload failed."
                    uploadErrorMessage = msg
                    retryUploadAction = { handlePickedCoverUri(uri) }
                    viewModel.showMessage(msg)
                }
        }
    }

    val coverPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) handlePickedCoverUri(uri)
    }

    if (showFullscreenVideoPreview && videoStreamUrl.isNotBlank()) {
        NativeVideoPlayerDialog(
            videoUrl = videoStreamUrl,
            thumbnailBase64 = videoThumbUrl,
            caption = videoCaption,
            onDismiss = { showFullscreenVideoPreview = false }
        )
    }

    val musicPickerTarget = showMusicPickerForMode
    if (musicPickerTarget != null) {
        MusicPickerBottomSheet(
            initialSelection = if (musicPickerTarget == 5) storyMusicClip else videoMusicClip,
            clipDurationSec = if (musicPickerTarget == 5) 15 else 20,
            onSelect = { clip ->
                if (musicPickerTarget == 5) storyMusicClip = clip else videoMusicClip = clip
                showMusicPickerForMode = null
            },
            onDismiss = { showMusicPickerForMode = null }
        )
    }

    if (showAiHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showAiHistoryDialog = false },
            title = { Text("CIRCLE AI History (${aiConversations.size})") },
            text = {
                if (aiConversations.isEmpty()) {
                    Text("No saved AI conversations yet. Start chatting and your threads will sync automatically.", style = MaterialTheme.typography.bodySmall)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        aiConversations.take(12).forEach { convo ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    viewModel.loadAiConversation(convo)
                                    showAiHistoryDialog = false
                                }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(convo.title.ifBlank { "CIRCLE AI Chat" }, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${convo.messages.size} messages", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { viewModel.deleteAiConversation(convo.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete conversation", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.startNewAiConversation()
                    showAiHistoryDialog = false
                }) { Text("New Chat") }
            },
            dismissButton = {
                TextButton(onClick = { showAiHistoryDialog = false }) { Text("Close") }
            }
        )
    }

    if (showDraftsDialog) {
        AlertDialog(
            onDismissRequest = { showDraftsDialog = false },
            title = { Text("Saved Drafts (${drafts.size})") },
            text = {
                if (drafts.isEmpty()) {
                    Text("No saved drafts yet. Tap 'Draft' while writing to keep your work.", style = MaterialTheme.typography.bodySmall)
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

    val activeMembership = memberships.firstOrNull { it.communityId == selectedCommunityId } ?: memberships.firstOrNull()

    Column(modifier = Modifier.fillMaxSize()) {
        // Clean Studio Header & Mode Tabs
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Create Studio", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Capture live camera media or upload from gallery",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                // 0: POST WITH LIVE CAMERA, GALLERY & ONE-TAP AUDIENCE SELECTOR
                0 -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OneTapAudienceSelector(
                                publishToCommunity = publishToCommunity,
                                audience = audience,
                                selectedCommunityId = selectedCommunityId,
                                memberships = memberships,
                                includePrivateOption = true,
                                onSelectSocial = { aud ->
                                    publishToCommunity = false
                                    audience = aud
                                },
                                onSelectCommunity = { commId ->
                                    publishToCommunity = true
                                    selectedCommunityId = commId
                                }
                            )

                            // Prominent Gallery & Camera Action Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { launchLiveCameraPhoto() },
                                    enabled = !isProcessingMedia,
                                    modifier = Modifier.weight(1f).testTag("create_post_camera_button")
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Camera", style = MaterialTheme.typography.labelLarge)
                                }
                                FilledTonalButton(
                                    onClick = { postPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    enabled = !isProcessingMedia,
                                    modifier = Modifier.weight(1f).testTag("pick_post_photo_button")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Gallery", style = MaterialTheme.typography.labelLarge)
                                }
                                OutlinedButton(
                                    onClick = { postFilePicker.launch(arrayOf("*/*")) },
                                    enabled = !isProcessingMedia,
                                    modifier = Modifier.testTag("pick_post_file_button")
                                ) {
                                    Icon(Icons.Default.AttachFile, contentDescription = "Attach file", modifier = Modifier.size(18.dp))
                                }
                            }

                            if (isProcessingMedia) {
                                UploadProgressCard(uploadStatusLabel ?: "Uploading media to cloud...", uploadProgress)
                            } else if (!uploadErrorMessage.isNullOrBlank()) {
                                UploadRetryCard(
                                    message = uploadErrorMessage!!,
                                    onRetry = retryUploadAction,
                                    onDismiss = { uploadErrorMessage = null; retryUploadAction = null }
                                )
                            }

                            if (localPostPhotoUri != null) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    AsyncImage(
                                        model = localPostPhotoUri,
                                        contentDescription = "Selected photo preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(14.dp))
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Preview ready · uploads in background on Publish", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                        TextButton(onClick = { localPostPhotoUri = null }) {
                                            Text("Remove")
                                        }
                                    }
                                }
                            } else if (!pickedPhotoUrl.isNullOrBlank()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    CircleMediaImage(
                                        source = pickedPhotoUrl,
                                        contentDescription = "Selected photo preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(14.dp))
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Cloud photo ready ($pickedPhotoSizeKb KB)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                        TextButton(onClick = { pickedPhotoUrl = null; pickedPhotoSizeKb = 0L }) {
                                            Text("Remove")
                                        }
                                    }
                                }
                            }

                            if (!pickedFileUrl.isNullOrBlank()) {
                                FileAttachmentCard(
                                    fileUrl = pickedFileUrl!!,
                                    fileName = pickedFileName,
                                    fileSizeKb = pickedFileSizeKb,
                                    onError = { viewModel.showMessage(it) }
                                )
                                TextButton(onClick = { pickedFileUrl = null; pickedFileName = null; pickedFileSizeKb = 0L }) {
                                    Text("Remove Attached File")
                                }
                            }

                            OutlinedTextField(
                                value = postCaption,
                                onValueChange = { postCaption = it.take(2500) },
                                label = { Text("What's on your mind?") },
                                placeholder = { Text("Write a caption, update, or photo story...") },
                                minLines = 3,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("post_caption_input")
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = postTagsText,
                                    onValueChange = { postTagsText = it.take(160) },
                                    label = { Text("Tags") },
                                    placeholder = { Text("design, travel") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = postLocation,
                                    onValueChange = { postLocation = it.take(80) },
                                    label = { Text("Location") },
                                    placeholder = { Text("Optional") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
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
                                                postType = when {
                                                    pickedPhotoUrl != null -> "PHOTO"
                                                    pickedFileUrl != null -> "FILE"
                                                    else -> "TEXT"
                                                },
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
                                        val stagedPhoto = localPostPhotoUri
                                        if (stagedPhoto != null) {
                                            viewModel.enqueueBackgroundUpload(
                                                context = context,
                                                sourceUri = stagedPhoto,
                                                kind = if (publishToCommunity && activeMembership != null) BackgroundUploadKind.COMMUNITY_POST else BackgroundUploadKind.SOCIAL_POST,
                                                mediaType = "PHOTO",
                                                caption = postCaption,
                                                audience = audience,
                                                communityId = if (publishToCommunity) activeMembership?.communityId else null,
                                                communityName = if (publishToCommunity) activeMembership?.communityName else null,
                                                tags = parsedTags,
                                                location = postLocation.ifBlank { null },
                                                commentsEnabled = commentsEnabled,
                                                onQueued = {
                                                    postCaption = ""; postTagsText = ""; postLocation = ""
                                                    localPostPhotoUri = null
                                                    pickedPhotoUrl = null; pickedPhotoSizeKb = 0L
                                                    pickedFileUrl = null; pickedFileName = null; pickedFileSizeKb = 0L
                                                    isAnnouncement = false
                                                    onPostPublished()
                                                }
                                            )
                                            return@Button
                                        }
                                        val finalSizeKb = if (pickedPhotoSizeKb > 0L) pickedPhotoSizeKb else pickedFileSizeKb
                                        if (publishToCommunity && activeMembership != null) {
                                            val postType = when {
                                                isAnnouncement && isAdmin -> "ANNOUNCEMENT"
                                                pickedPhotoUrl != null -> "PHOTO"
                                                pickedFileUrl != null -> "FILE"
                                                else -> "TEXT"
                                            }
                                            viewModel.publishPost(
                                                communityId = activeMembership.communityId,
                                                communityName = activeMembership.communityName,
                                                caption = postCaption,
                                                postType = postType,
                                                mediaData = pickedPhotoUrl,
                                                fileUrl = pickedFileUrl,
                                                mediaFileName = pickedFileName,
                                                mediaSizeKb = finalSizeKb,
                                                tags = parsedTags,
                                                location = postLocation,
                                                commentsEnabled = commentsEnabled,
                                                pinned = isAnnouncement && isAdmin,
                                                onPublished = {
                                                    postCaption = ""; postTagsText = ""; postLocation = ""
                                                    pickedPhotoUrl = null; pickedPhotoSizeKb = 0L
                                                    pickedFileUrl = null; pickedFileName = null; pickedFileSizeKb = 0L
                                                    isAnnouncement = false
                                                    onPostPublished()
                                                }
                                            )
                                        } else {
                                            val postType = when {
                                                pickedPhotoUrl != null -> "PHOTO"
                                                pickedFileUrl != null -> "FILE"
                                                else -> "TEXT"
                                            }
                                            viewModel.publishSocialPost(
                                                caption = postCaption,
                                                postType = postType,
                                                audience = audience,
                                                mediaData = pickedPhotoUrl,
                                                fileUrl = pickedFileUrl,
                                                mediaFileName = pickedFileName,
                                                mediaSizeKb = finalSizeKb,
                                                tags = parsedTags,
                                                location = postLocation,
                                                commentsEnabled = commentsEnabled,
                                                onPublished = {
                                                    postCaption = ""; postTagsText = ""; postLocation = ""
                                                    pickedPhotoUrl = null; pickedPhotoSizeKb = 0L
                                                    pickedFileUrl = null; pickedFileName = null; pickedFileSizeKb = 0L
                                                    onPostPublished()
                                                }
                                            )
                                        }
                                    },
                                    enabled = !isProcessingMedia &&
                                        (postCaption.isNotBlank() || localPostPhotoUri != null || pickedPhotoUrl != null || pickedFileUrl != null) &&
                                        (!publishToCommunity || activeMembership != null),
                                    modifier = Modifier.weight(1f).height(50.dp).testTag("publish_post_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (publishToCommunity && activeMembership != null) "Post to ${activeMembership.communityName}"
                                        else "Publish Post",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // 1: VIDEO / REEL STUDIO WITH RECORD CAMERA + GALLERY + LIVE PREVIEW + AUDIENCE SELECTOR
                1 -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Video / Reel Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "Record live with your camera or pick from gallery. Videos upload straight to cloud storage for instant cross-device streaming.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = isShortVerticalVideo, onClick = { isShortVerticalVideo = true }, label = { Text("Short Reel") })
                                FilterChip(selected = !isShortVerticalVideo, onClick = { isShortVerticalVideo = false }, label = { Text("Standard Video") })
                            }

                            OneTapAudienceSelector(
                                publishToCommunity = publishToCommunity,
                                audience = audience,
                                selectedCommunityId = selectedCommunityId,
                                memberships = memberships,
                                includePrivateOption = false,
                                onSelectSocial = { aud ->
                                    publishToCommunity = false
                                    audience = aud
                                },
                                onSelectCommunity = { commId ->
                                    publishToCommunity = true
                                    selectedCommunityId = commId
                                }
                            )

                            // Prominent Record Video (Camera) & Gallery Video Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { launchLiveCameraVideo() },
                                    enabled = !isProcessingMedia,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("record_video_camera_button")
                                ) {
                                    Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Record Video")
                                }
                                FilledTonalButton(
                                    onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                    enabled = !isProcessingMedia,
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("pick_video_button")
                                ) {
                                    Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Gallery")
                                }
                            }

                            if (isProcessingMedia) {
                                UploadProgressCard(uploadStatusLabel ?: "Uploading video to cloud...", uploadProgress)
                            } else if (!uploadErrorMessage.isNullOrBlank()) {
                                UploadRetryCard(
                                    message = uploadErrorMessage!!,
                                    onRetry = retryUploadAction,
                                    onDismiss = { uploadErrorMessage = null; retryUploadAction = null }
                                )
                            }

                            if (!videoStatusInfo.isNullOrBlank()) {
                                Text(videoStatusInfo!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }

                            val hasValidCloudUrl = CloudStorageUploader.isCloudHttpUrl(videoStreamUrl)
                            if (localVideoUri != null && !videoThumbUrl.isNullOrBlank()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    CircleMediaImage(
                                        source = videoThumbUrl,
                                        contentDescription = "Local video preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(14.dp))
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Duration ${formatDuration(videoDurationSec)} · ${videoSizeKb} KB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                        TextButton(onClick = { localVideoUri = null; videoThumbUrl = null; videoDurationSec = 0L; videoSizeKb = 0L; videoStatusInfo = null }) {
                                            Text("Remove")
                                        }
                                    }
                                }
                            } else if (hasValidCloudUrl) {
                                CircleInlineVideoPlayer(
                                    videoUrl = videoStreamUrl,
                                    thumbnailBase64 = videoThumbUrl,
                                    cornerRadius = 14.dp,
                                    onExpandFullscreen = { showFullscreenVideoPreview = true }
                                )
                            } else if (!videoThumbUrl.isNullOrBlank()) {
                                CircleMediaImage(
                                    source = videoThumbUrl,
                                    contentDescription = "Video thumbnail preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(14.dp))
                                )
                            }

                            // Royalty-Free Soundtrack Picker for Reels / Videos
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { showMusicPickerForMode = 1 },
                                    modifier = Modifier.testTag("pick_video_music_button")
                                ) {
                                    Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (videoMusicClip != null) "Change Music" else "Add Music")
                                }
                                if (videoMusicClip != null) {
                                    MusicStickerPill(
                                        title = videoMusicClip!!.track.title,
                                        artist = videoMusicClip!!.track.artist,
                                        isMuted = false,
                                        onToggleMute = { showMusicPickerForMode = 1 },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = videoStreamUrl,
                                onValueChange = { videoStreamUrl = it.take(1000) },
                                label = { Text("Optional Direct Cloud HTTPS Video URL") },
                                placeholder = { Text("https://.../clip.mp4") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = videoCaption,
                                onValueChange = { videoCaption = it.take(1500) },
                                label = { Text("Video Caption") },
                                placeholder = { Text("Describe your video or reel...") },
                                minLines = 2,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("video_caption_input")
                            )

                            OutlinedTextField(
                                value = postTagsText,
                                onValueChange = { postTagsText = it.take(160) },
                                label = { Text("Hashtags (comma separated)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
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
                                    val vPostType = if (isShortVerticalVideo) "SHORT_VIDEO" else "VIDEO"
                                    val stagedVideo = localVideoUri
                                    if (stagedVideo != null) {
                                        viewModel.enqueueBackgroundUpload(
                                            context = context,
                                            sourceUri = stagedVideo,
                                            kind = if (publishToCommunity && activeMembership != null) BackgroundUploadKind.COMMUNITY_POST else BackgroundUploadKind.SOCIAL_POST,
                                            mediaType = vPostType,
                                            caption = videoCaption,
                                            audience = audience,
                                            communityId = if (publishToCommunity) activeMembership?.communityId else null,
                                            communityName = if (publishToCommunity) activeMembership?.communityName else null,
                                            tags = tags,
                                            commentsEnabled = commentsEnabled,
                                            music = videoMusicClip,
                                            videoDurationSec = videoDurationSec,
                                            onQueued = {
                                                videoCaption = ""; localVideoUri = null; videoStreamUrl = ""; videoThumbUrl = null
                                                videoDurationSec = 0L; videoSizeKb = 0L; videoStatusInfo = null; videoMusicClip = null
                                                onPostPublished()
                                            }
                                        )
                                        return@Button
                                    }
                                    val cleanVideoUrl = CloudStorageUploader.sanitizeCloudUrlOrNull(videoStreamUrl)
                                    if (publishToCommunity && activeMembership != null) {
                                        viewModel.publishPost(
                                            communityId = activeMembership.communityId,
                                            communityName = activeMembership.communityName,
                                            caption = videoCaption,
                                            postType = vPostType,
                                            mediaData = videoThumbUrl,
                                            videoUrl = cleanVideoUrl,
                                            videoDurationSec = videoDurationSec,
                                            mediaSizeKb = videoSizeKb,
                                            tags = tags,
                                            commentsEnabled = commentsEnabled,
                                            onPublished = {
                                                videoCaption = ""; videoStreamUrl = ""; videoThumbUrl = null; videoDurationSec = 0L; videoStatusInfo = null; videoMusicClip = null
                                                onPostPublished()
                                            }
                                        )
                                    } else {
                                        viewModel.publishSocialPost(
                                            caption = videoCaption,
                                            postType = vPostType,
                                            audience = audience,
                                            mediaData = videoThumbUrl,
                                            videoUrl = cleanVideoUrl,
                                            videoDurationSec = videoDurationSec,
                                            mediaSizeKb = videoSizeKb,
                                            tags = tags,
                                            commentsEnabled = commentsEnabled,
                                            music = videoMusicClip,
                                            onPublished = {
                                                videoCaption = ""; videoStreamUrl = ""; videoThumbUrl = null; videoDurationSec = 0L; videoStatusInfo = null; videoMusicClip = null
                                                onPostPublished()
                                            }
                                        )
                                    }
                                },
                                enabled = !isProcessingMedia && (localVideoUri != null || hasValidCloudUrl || videoCaption.isNotBlank()) && (!publishToCommunity || activeMembership != null),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("publish_video_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (publishToCommunity && activeMembership != null) "Publish Video to ${activeMembership.communityName}"
                                    else "Publish Video / Reel",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 2: CREATE POLL
                2 -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Create Interactive Poll", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            OneTapAudienceSelector(
                                publishToCommunity = publishToCommunity,
                                audience = audience,
                                selectedCommunityId = selectedCommunityId,
                                memberships = memberships,
                                includePrivateOption = false,
                                onSelectSocial = { aud ->
                                    publishToCommunity = false
                                    audience = aud
                                },
                                onSelectCommunity = { commId ->
                                    publishToCommunity = true
                                    selectedCommunityId = commId
                                }
                            )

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
                            Button(
                                onClick = {
                                    val hrs = pollExpireHours.toIntOrNull() ?: 24
                                    if (publishToCommunity && activeMembership != null) {
                                        viewModel.publishPost(
                                            communityId = activeMembership.communityId,
                                            communityName = activeMembership.communityName,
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
                                enabled = pollQuestion.isNotBlank() && validOpts.size >= 2 && (!publishToCommunity || activeMembership != null),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("publish_poll_button")
                            ) {
                                Icon(Icons.Default.Poll, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Publish Poll")
                            }
                        }
                    }
                }

                // 3: CIRCLE AI STUDIO (AI Assistant + AI Art Studio)
                3 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = aiStudioSubTab == 0,
                            onClick = { aiStudioSubTab = 0 },
                            leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("AI Assistant") },
                            modifier = Modifier.weight(1f).testTag("ai_subtab_assistant")
                        )
                        FilterChip(
                            selected = aiStudioSubTab == 1,
                            onClick = { aiStudioSubTab = 1 },
                            leadingIcon = { Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("AI Art Studio") },
                            modifier = Modifier.weight(1f).testTag("ai_subtab_art")
                        )
                    }

                    if (aiStudioSubTab == 0) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text("CIRCLE AI Assistant", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                            Text(
                                                "Free on Spark · Captions, bios, ideas & Q&A",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        IconButton(
                                            onClick = { showAiHistoryDialog = true },
                                            modifier = Modifier.testTag("ai_assistant_history")
                                        ) {
                                            Icon(Icons.Default.History, contentDescription = "AI chat history")
                                        }
                                        TextButton(
                                            onClick = { viewModel.startNewAiConversation() },
                                            modifier = Modifier.testTag("ai_assistant_clear")
                                        ) {
                                            Text(if (aiChatMessages.isNotEmpty()) "New" else "Reset")
                                        }
                                    }
                                }

                                if (aiChatMessages.isEmpty()) {
                                    Text("Quick Starters", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                    val starters = listOf(
                                        "Write 3 engaging captions for a sunset photo with friends",
                                        "Suggest 5 fun poll ideas for a tech & creators community",
                                        "Help me write a clean, memorable bio for my CIRCLE profile",
                                        "Brainstorm 3 short video ideas I can film in 30 seconds"
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        starters.forEachIndexed { idx, promptText ->
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier
                                                    .clickable(enabled = !aiChatLoading) {
                                                        viewModel.sendAiAssistantPrompt(promptText)
                                                    }
                                                    .testTag("ai_starter_$idx")
                                            ) {
                                                Text(
                                                    text = promptText,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        aiChatMessages.forEach { msg ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = if (msg.isUser) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                                                    border = if (msg.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                    modifier = Modifier.fillMaxWidth(0.92f)
                                                ) {
                                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Text(
                                                            text = if (msg.isUser) "You" else "CIRCLE AI",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                                            else MaterialTheme.colorScheme.secondary
                                                        )
                                                        Text(
                                                            text = if (msg.text.isBlank() && msg.isStreaming) "Thinking..." else msg.text,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary
                                                            else MaterialTheme.colorScheme.onSurface
                                                        )
                                                        if (!msg.isUser && !msg.isStreaming && msg.text.isNotBlank()) {
                                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                                TextButton(
                                                                    onClick = {
                                                                        clipboard.setText(AnnotatedString(msg.text))
                                                                        viewModel.showMessage("AI response copied!")
                                                                    }
                                                                ) {
                                                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                                                    Spacer(Modifier.width(4.dp))
                                                                    Text("Copy", style = MaterialTheme.typography.labelSmall)
                                                                }
                                                                TextButton(
                                                                    onClick = {
                                                                        postCaption = msg.text.take(2500)
                                                                        mode = 0
                                                                        viewModel.showMessage("Copied into Post composer!")
                                                                    }
                                                                ) {
                                                                    Icon(Icons.Default.PostAdd, contentDescription = null, modifier = Modifier.size(14.dp))
                                                                    Spacer(Modifier.width(4.dp))
                                                                    Text("Use in Post", style = MaterialTheme.typography.labelSmall)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (!aiChatError.isNullOrBlank()) {
                                    CircleErrorCard(
                                        message = aiChatError!!,
                                        onRetry = { viewModel.retryLastAiAssistantPrompt() }
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = aiChatInput,
                                        onValueChange = { aiChatInput = it.take(1200) },
                                        placeholder = { Text("Ask CIRCLE AI anything...") },
                                        maxLines = 4,
                                        enabled = !aiChatLoading,
                                        modifier = Modifier.weight(1f).testTag("ai_assistant_input")
                                    )
                                    Button(
                                        onClick = {
                                            val q = aiChatInput.trim()
                                            if (q.isNotBlank()) {
                                                aiChatInput = ""
                                                viewModel.sendAiAssistantPrompt(q)
                                            }
                                        },
                                        enabled = aiChatInput.isNotBlank() && !aiChatLoading,
                                        modifier = Modifier.height(52.dp).testTag("ai_assistant_send_button")
                                    ) {
                                        if (aiChatLoading) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                        } else {
                                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send to AI")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("CIRCLE AI Art Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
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
                                    if (activeMembership != null) {
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.publishAiArtworkToCommunity(
                                                    communityId = activeMembership.communityId,
                                                    communityName = activeMembership.communityName,
                                                    caption = aiPublishCaption.ifBlank { gen.prompt },
                                                    onPublished = { aiPublishCaption = ""; onPostPublished() }
                                                )
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("Share to ${activeMembership.communityName}") }
                                    }
                                }
                            }
                        }
                    }
                    }
                }

                // 4: CREATE COMMUNITY
                4 -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Create Community", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Allow All Members to Chat & Post", style = MaterialTheme.typography.titleSmall)
                                        Text("Turn off for Admin-Only broadcast mode", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = !commAdminOnlyMode, onCheckedChange = { commAdminOnlyMode = !it })
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Allow Members to Add Friends", style = MaterialTheme.typography.titleSmall)
                                        Text("Let regular members invite/add new people", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = commAllowMembersToAdd, onCheckedChange = { commAllowMembersToAdd = it })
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
                                        selected = commCoverPreset == preset && commCoverUrl == null,
                                        onClick = { commCoverPreset = preset; commCoverUrl = null },
                                        label = { Text(preset.lowercase().replaceFirstChar { it.uppercase() }) }
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        coverPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    enabled = !isProcessingMedia
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (commCoverUrl != null) "Cloud Cover Ready" else "Upload Cover")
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
                                        coverData = commCoverUrl,
                                        maxUses = commMaxUses.toLongOrNull() ?: 0L,
                                        expiresInDays = commExpireDays.toIntOrNull(),
                                        visibility = commVisibility,
                                        joinApprovalRequired = commApprovalRequired,
                                        adminOnlyMode = if (commVisibility == "PUBLIC") commAdminOnlyMode else false,
                                        allowMembersToAddMembers = if (commVisibility == "PUBLIC") commAllowMembersToAdd else false,
                                        onCreated = { commId, secret ->
                                            commName = ""; commDesc = ""; commCoverUrl = null
                                            createdSecretModal = commId to secret
                                        }
                                    )
                                },
                                enabled = commName.trim().length >= 2 && !isProcessingMedia,
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("submit_create_community_button")
                            ) {
                                Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (commVisibility == "PUBLIC") "Create Public Community" else "Create Private Circle")
                            }
                        }
                    }
                }

                // 5: 24-HOUR STORY STUDIO WITH LIVE CAMERA + GALLERY
                else -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Create 24-Hour Story", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                "Snap a live photo, record a quick video, or pick from your gallery to share at the top of Home for 24 hours.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = storyAudience == "PUBLIC",
                                    onClick = { storyAudience = "PUBLIC" },
                                    leadingIcon = { Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("Public") }
                                )
                                FilterChip(
                                    selected = storyAudience == "FRIENDS",
                                    onClick = { storyAudience = "FRIENDS" },
                                    leadingIcon = { Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("Friends") }
                                )
                                FilterChip(
                                    selected = storyAudience == "CLOSE_FRIENDS",
                                    onClick = { storyAudience = "CLOSE_FRIENDS" },
                                    leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("Close Friends") },
                                    modifier = Modifier.testTag("story_audience_close_friends")
                                )
                            }

                            // Prominent Camera Row (Take Photo / Record Video)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { launchLiveCameraPhoto() },
                                    enabled = !isProcessingMedia,
                                    modifier = Modifier.weight(1f).testTag("story_camera_photo_button")
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Take Photo")
                                }
                                Button(
                                    onClick = { launchLiveCameraVideo() },
                                    enabled = !isProcessingMedia,
                                    modifier = Modifier.weight(1f).testTag("story_camera_video_button")
                                ) {
                                    Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Record Video")
                                }
                            }

                            // Gallery Pickers Row
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                FilledTonalButton(
                                    onClick = { postPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    enabled = !isProcessingMedia,
                                    modifier = Modifier.weight(1f).testTag("pick_story_photo_button")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Gallery Photo")
                                }
                                FilledTonalButton(
                                    onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                                    enabled = !isProcessingMedia,
                                    modifier = Modifier.weight(1f).testTag("pick_story_video_button")
                                ) {
                                    Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Gallery Video")
                                }
                            }

                            if (isProcessingMedia) {
                                UploadProgressCard(uploadStatusLabel ?: "Preparing story preview...", uploadProgress)
                            } else if (!uploadErrorMessage.isNullOrBlank()) {
                                UploadRetryCard(
                                    message = uploadErrorMessage!!,
                                    onRetry = retryUploadAction,
                                    onDismiss = { uploadErrorMessage = null; retryUploadAction = null }
                                )
                            }

                            if (!storyVideoStatus.isNullOrBlank()) {
                                Text(storyVideoStatus!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            }

                            if (localStoryMediaUri != null) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (!localStoryIsVideo) {
                                        AsyncImage(
                                            model = localStoryMediaUri,
                                            contentDescription = "Story photo preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(14.dp))
                                        )
                                    } else if (!storyPhotoUrl.isNullOrBlank()) {
                                        CircleMediaImage(
                                            source = storyPhotoUrl,
                                            contentDescription = "Story video preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(14.dp))
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (localStoryIsVideo) "Video story ready" else "Photo story ready",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        TextButton(onClick = {
                                            localStoryMediaUri = null; localStoryIsVideo = false; localStoryDurationSec = 0L
                                            storyPhotoUrl = null; storyVideoUrl = null; storyVideoStatus = null
                                        }) { Text("Remove") }
                                    }
                                }
                            } else if (!storyPhotoUrl.isNullOrBlank()) {
                                CircleMediaImage(
                                    source = storyPhotoUrl,
                                    contentDescription = "Story preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(14.dp))
                                )
                            }

                            // Music Picker for Story
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { showMusicPickerForMode = 5 },
                                    modifier = Modifier.testTag("pick_story_music_button")
                                ) {
                                    Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (storyMusicClip != null) "Change Music" else "Add Music")
                                }
                                if (storyMusicClip != null) {
                                    MusicStickerPill(
                                        title = storyMusicClip!!.track.title,
                                        artist = storyMusicClip!!.track.artist,
                                        isMuted = false,
                                        onToggleMute = { showMusicPickerForMode = 5 },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = storyCaption,
                                onValueChange = { storyCaption = it.take(280) },
                                label = { Text("Story Caption") },
                                placeholder = { Text("Say something for the next 24 hours...") },
                                minLines = 2,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("story_caption_input")
                            )

                            Button(
                                onClick = {
                                    val stagedStory = localStoryMediaUri
                                    if (stagedStory != null) {
                                        viewModel.enqueueBackgroundUpload(
                                            context = context,
                                            sourceUri = stagedStory,
                                            kind = BackgroundUploadKind.STORY,
                                            mediaType = if (localStoryIsVideo) "VIDEO" else "PHOTO",
                                            caption = storyCaption,
                                            audience = storyAudience,
                                            music = storyMusicClip,
                                            videoDurationSec = localStoryDurationSec,
                                            onQueued = {
                                                storyCaption = ""
                                                localStoryMediaUri = null; localStoryIsVideo = false; localStoryDurationSec = 0L
                                                storyPhotoUrl = null; storyVideoUrl = null; storyVideoStatus = null; storyMusicClip = null
                                                onPostPublished()
                                            }
                                        )
                                        return@Button
                                    }
                                    val isVideoStory = !storyVideoUrl.isNullOrBlank()
                                    viewModel.createStory(
                                        mediaData = storyPhotoUrl,
                                        videoUrl = CloudStorageUploader.sanitizeCloudUrlOrNull(storyVideoUrl),
                                        mediaType = if (isVideoStory) "VIDEO" else "PHOTO",
                                        caption = storyCaption,
                                        audience = storyAudience,
                                        music = storyMusicClip,
                                        onDone = {
                                            storyCaption = ""
                                            storyPhotoUrl = null
                                            storyVideoUrl = null
                                            storyVideoStatus = null
                                            storyMusicClip = null
                                            onPostPublished()
                                        }
                                    )
                                },
                                enabled = !isProcessingMedia && (storyCaption.isNotBlank() || localStoryMediaUri != null || storyPhotoUrl != null || !storyVideoUrl.isNullOrBlank()),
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

@Composable
private fun OneTapAudienceSelector(
    publishToCommunity: Boolean,
    audience: String,
    selectedCommunityId: String,
    memberships: List<UserMembership>,
    includePrivateOption: Boolean,
    onSelectSocial: (String) -> Unit,
    onSelectCommunity: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Audience / Destination",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !publishToCommunity && audience == "PUBLIC",
                onClick = { onSelectSocial("PUBLIC") },
                leadingIcon = { Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Public") },
                modifier = Modifier.testTag("audience_chip_public")
            )
            FilterChip(
                selected = !publishToCommunity && audience == "FRIENDS",
                onClick = { onSelectSocial("FRIENDS") },
                leadingIcon = { Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Friends") },
                modifier = Modifier.testTag("audience_chip_friends")
            )
            if (includePrivateOption) {
                FilterChip(
                    selected = !publishToCommunity && audience == "PRIVATE",
                    onClick = { onSelectSocial("PRIVATE") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Only Me") },
                    modifier = Modifier.testTag("audience_chip_private")
                )
            }
            memberships.forEach { m ->
                FilterChip(
                    selected = publishToCommunity && selectedCommunityId == m.communityId,
                    onClick = { onSelectCommunity(m.communityId) },
                    leadingIcon = { Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(m.communityName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("audience_chip_comm_${m.communityId}")
                )
            }
        }
    }
}

@Composable
private fun UploadProgressCard(
    label: String,
    progress: Float
) {
    val pct = (progress.coerceIn(0.05f, 1f) * 100).toInt()
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("$pct%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0.05f, 1f) },
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))
            )
        }
    }
}

@Composable
private fun UploadRetryCard(
    message: String,
    onRetry: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry) {
                    Text("Retry", fontWeight = FontWeight.Bold)
                }
            }
            TextButton(onClick = onDismiss) {
                Text("Dismiss")
            }
        }
    }
}
