package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.AppUpdateDownloadState
import com.example.core.AppUpdateInfo
import com.example.core.AppUpdateManager
import com.example.core.AppUpdateState
import com.example.core.BackgroundNotificationWorker
import com.example.core.BackgroundUploadKind
import com.example.core.BackgroundUploadManager
import com.example.core.CircleNotificationManager
import com.example.core.CloudStorageUploader
import com.example.core.MediaUtils
import com.example.core.PresenceManager
import com.example.core.SelectedMusicClip
import com.example.data.model.AdminAccessLevel
import com.example.data.model.AiAspectRatio
import com.example.data.model.AiChatMessage
import com.example.data.model.AiConversationSummary
import com.example.data.model.AiImageModel
import com.example.data.model.AiImageSize
import com.example.data.model.AppSettings
import com.example.data.model.BlockedUser
import com.example.data.model.CloseFriendRecord
import com.example.data.model.Community
import com.example.data.model.CommunityJoinRequest
import com.example.data.model.CommunityMember
import com.example.data.model.CommunityMessage
import com.example.data.model.CommunityPost
import com.example.data.model.CommunitySecret
import com.example.data.model.FollowRecord
import com.example.data.model.FollowRequest
import com.example.data.model.FriendRecord
import com.example.data.model.FriendRequest
import com.example.data.model.GlobalAnnouncement
import com.example.data.model.ImageGenUiState
import com.example.data.model.NotificationItem
import com.example.data.model.PostComment
import com.example.data.model.PostDraft
import com.example.data.model.PrivateChat
import com.example.data.model.PrivateMessage
import com.example.data.model.PublicProfile
import com.example.data.model.SafetyReport
import com.example.data.model.SavedCollection
import com.example.data.model.SavedPost
import com.example.data.model.SocialPost
import com.example.data.model.StoryItem
import com.example.data.model.UiState
import com.example.data.model.UnifiedFeedItem
import com.example.data.model.UserMembership
import com.example.data.model.UserProfile
import com.example.data.model.UserStoryGroup
import com.example.data.model.isActiveAt
import com.example.data.model.toUnified
import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.AiImageRepository
import com.example.data.repository.CommunityRepository
import com.example.data.repository.SocialGraphAndFeedRepository
import com.example.data.repository.SuperAdminRepository
import com.example.data.repository.UserAndSocialRepository
import java.io.File
import java.util.UUID
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val TAG = "CircleViewModel"
private const val STOP_TIMEOUT_MS = 5000L

sealed class CommentTarget {
    data class CommunityTarget(val communityId: String, val postId: String) : CommentTarget()
    data class SocialTarget(val postId: String) : CommentTarget()
}

@OptIn(ExperimentalCoroutinesApi::class)
class CircleViewModel(
    val currentUserId: String,
    private val userRepo: UserAndSocialRepository,
    private val communityRepo: CommunityRepository,
    private val socialRepo: SocialGraphAndFeedRepository,
    private val superAdminRepo: SuperAdminRepository,
    private val aiImageRepo: AiImageRepository,
    private val aiAssistantRepo: AiAssistantRepository = AiAssistantRepository()
) : ViewModel() {

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _adminAccessLevel = MutableStateFlow<AdminAccessLevel>(AdminAccessLevel.None)
    val adminAccessLevel: StateFlow<AdminAccessLevel> = _adminAccessLevel.asStateFlow()

    private val _isSuperAdmin = MutableStateFlow(false)
    val isSuperAdmin: StateFlow<Boolean> = _isSuperAdmin.asStateFlow()

    val isOwnerSuperAdmin: StateFlow<Boolean> = _adminAccessLevel
        .map { it is AdminAccessLevel.OwnerSuperAdmin }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    private val _locallyViewedStoryIds = MutableStateFlow<Set<String>>(emptySet())

    private val _homeFeedState = MutableStateFlow<UiState<List<CommunityPost>>>(UiState.Loading)
    val homeFeedState: StateFlow<UiState<List<CommunityPost>>> = _homeFeedState.asStateFlow()

    private val _friendsSocialPosts = MutableStateFlow<List<SocialPost>>(emptyList())

    private val _selectedCommunityId = MutableStateFlow<String?>(null)
    val selectedCommunityId: StateFlow<String?> = _selectedCommunityId.asStateFlow()

    private val _communityChatLimit = MutableStateFlow(50L)

    private val _selectedPrivateChatId = MutableStateFlow<String?>(null)
    val selectedPrivateChatId: StateFlow<String?> = _selectedPrivateChatId.asStateFlow()

    private val _privateChatLimit = MutableStateFlow(50L)

    private val _privateChatsRetryTrigger = MutableStateFlow(0)

    private val _activeCommentTarget = MutableStateFlow<CommentTarget?>(null)
    val activeCommentTarget: StateFlow<CommentTarget?> = _activeCommentTarget.asStateFlow()

    private val _imageGenState = MutableStateFlow<ImageGenUiState>(ImageGenUiState.Idle)
    val imageGenState: StateFlow<ImageGenUiState> = _imageGenState.asStateFlow()

    private val _selectedAiModel = MutableStateFlow(AiImageModel.STUDIO_PRO)
    val selectedAiModel: StateFlow<AiImageModel> = _selectedAiModel.asStateFlow()

    private val _selectedAiSize = MutableStateFlow(AiImageSize.SIZE_1K)
    val selectedAiSize: StateFlow<AiImageSize> = _selectedAiSize.asStateFlow()

    private val _selectedAiAspectRatio = MutableStateFlow(AiAspectRatio.RATIO_1_1)
    val selectedAiAspectRatio: StateFlow<AiAspectRatio> = _selectedAiAspectRatio.asStateFlow()

    private val _appUpdateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val appUpdateState: StateFlow<AppUpdateState> = _appUpdateState.asStateFlow()

    private val _updatePromptDismissed = MutableStateFlow(false)
    val updatePromptDismissed: StateFlow<Boolean> = _updatePromptDismissed.asStateFlow()

    private val _updateDownloadState = MutableStateFlow<AppUpdateDownloadState>(AppUpdateDownloadState.Idle)
    val updateDownloadState: StateFlow<AppUpdateDownloadState> = _updateDownloadState.asStateFlow()

    private var updateDownloadJob: Job? = null

    private val _aiChatMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiChatMessages: StateFlow<List<AiChatMessage>> = _aiChatMessages.asStateFlow()

    private val _activeAiConversationId = MutableStateFlow("ai_${UUID.randomUUID().toString().take(12)}")
    val activeAiConversationId: StateFlow<String> = _activeAiConversationId.asStateFlow()

    private val _aiChatLoading = MutableStateFlow(false)
    val aiChatLoading: StateFlow<Boolean> = _aiChatLoading.asStateFlow()

    private val _aiChatError = MutableStateFlow<String?>(null)
    val aiChatError: StateFlow<String?> = _aiChatError.asStateFlow()

    private var lastAiPrompt: String? = null
    private var aiChatJob: Job? = null
    private var typingClearJob: Job? = null

    private val _pendingDeepLinkStoryAuthorId = MutableStateFlow<String?>(null)
    val pendingDeepLinkStoryAuthorId: StateFlow<String?> = _pendingDeepLinkStoryAuthorId.asStateFlow()

    private val _pendingDeepLinkPostId = MutableStateFlow<String?>(null)
    val pendingDeepLinkPostId: StateFlow<String?> = _pendingDeepLinkPostId.asStateFlow()

    fun setDeepLinkStoryAuthor(authorId: String?) { _pendingDeepLinkStoryAuthorId.value = authorId }
    fun setDeepLinkPostId(postId: String?) { _pendingDeepLinkPostId.value = postId }

    // Strict Privacy-First Friend Search (ZERO initial suggestions when blank)
    private val _friendSearchQuery = MutableStateFlow("")
    val friendSearchQuery: StateFlow<String> = _friendSearchQuery.asStateFlow()

    private val _friendSearchResults = MutableStateFlow<UiState<List<PublicProfile>>>(UiState.Success(emptyList()))
    val friendSearchResults: StateFlow<UiState<List<PublicProfile>>> = _friendSearchResults.asStateFlow()

    private var friendSearchJob: Job? = null

    // Core User & Settings Streams
    val userProfileState: StateFlow<UiState<UserProfile?>> =
        userRepo.observeCurrentUser(currentUserId).toUiStateFlow("profile")

    val membershipsState: StateFlow<UiState<List<UserMembership>>> =
        communityRepo.observeMyMemberships(currentUserId).toUiStateFlow("memberships")

    val publicCommunitiesState: StateFlow<UiState<List<Community>>> =
        communityRepo.observePublicCommunities().toUiStateFlow("publicCommunities")

    val savedPostsState: StateFlow<UiState<List<SavedPost>>> =
        userRepo.observeSavedPosts(currentUserId).toUiStateFlow("savedPosts")

    val collectionsState: StateFlow<UiState<List<SavedCollection>>> =
        socialRepo.observeCollections(currentUserId).toUiStateFlow("collections")

    val draftsState: StateFlow<UiState<List<PostDraft>>> =
        socialRepo.observeDrafts(currentUserId).toUiStateFlow("drafts")

    val hiddenPostIdsState: StateFlow<Set<String>> =
        socialRepo.observeHiddenPostIds(currentUserId)
            .catch { unwrapAndRethrowIfPureCancel(it, "hiddenPosts"); emit(emptySet()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val blockedUsersState: StateFlow<UiState<List<BlockedUser>>> =
        userRepo.observeBlockedUsers(currentUserId).toUiStateFlow("blockedUsers")

    val restrictedUsersState: StateFlow<Map<String, String>> =
        socialRepo.observeRestrictedUsers(currentUserId)
            .catch { unwrapAndRethrowIfPureCancel(it, "restrictedUsers"); emit(emptyMap()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> =
        userRepo.observeNotifications(currentUserId).toUiStateFlow("notifications")

    val globalAnnouncementsState: StateFlow<UiState<List<GlobalAnnouncement>>> =
        userRepo.observeGlobalAnnouncements(currentUserId).toUiStateFlow("announcements")

    val appSettingsState: StateFlow<AppSettings> =
        userRepo.observeAppSettings(currentUserId)
            .catch { error ->
                unwrapAndRethrowIfPureCancel(error, "appSettings")
                emit(AppSettings())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppSettings())

    val myReportsState: StateFlow<UiState<List<SafetyReport>>> =
        userRepo.observeMyReports(currentUserId).toUiStateFlow("reports")

    val discoverableProfilesState: StateFlow<UiState<List<PublicProfile>>> =
        userRepo.observeDiscoverableProfiles(currentUserId).toUiStateFlow("publicProfiles")

    val privateChatsState: StateFlow<UiState<List<PrivateChat>>> =
        _privateChatsRetryTrigger.flatMapLatest {
            userRepo.observePrivateChats(currentUserId).toUiStateRaw("privateChats")
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun retryPrivateChats() {
        _privateChatsRetryTrigger.value += 1
    }

    // Social Graph Streams
    val friendsState: StateFlow<UiState<List<FriendRecord>>> =
        socialRepo.observeFriends(currentUserId).toUiStateFlow("friends")

    val incomingFriendRequestsState: StateFlow<UiState<List<FriendRequest>>> =
        socialRepo.observeIncomingFriendRequests(currentUserId).toUiStateFlow("incomingFriendRequests")

    val outgoingFriendRequestsState: StateFlow<UiState<List<FriendRequest>>> =
        socialRepo.observeOutgoingFriendRequests(currentUserId).toUiStateFlow("outgoingFriendRequests")

    val followingState: StateFlow<UiState<List<FollowRecord>>> =
        socialRepo.observeFollowing(currentUserId).toUiStateFlow("following")

    val followersState: StateFlow<UiState<List<FollowRecord>>> =
        socialRepo.observeFollowers(currentUserId).toUiStateFlow("followers")

    val closeFriendsState: StateFlow<List<CloseFriendRecord>> =
        socialRepo.observeCloseFriends(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val incomingFollowRequestsState: StateFlow<List<FollowRequest>> =
        socialRepo.observeIncomingFollowRequests(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val outgoingFollowRequestsState: StateFlow<List<FollowRequest>> =
        socialRepo.observeOutgoingFollowRequests(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val aiConversationsState: StateFlow<List<AiConversationSummary>> =
        aiAssistantRepo.observeConversations(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val blockedUidSetState: StateFlow<Set<String>> =
        blockedUsersState.map { st ->
            ((st as? UiState.Success)?.data ?: emptyList())
                .map { it.blockedUid.ifBlank { it.id } }
                .filter { it.isNotBlank() }
                .toSet()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    fun observePublicProfile(targetUid: String): Flow<PublicProfile?> =
        userRepo.observePublicProfile(targetUid)

    // Social Posts & Stories Streams
    val publicSocialPostsState: StateFlow<List<SocialPost>> =
        socialRepo.observePublicSocialPosts()
            .catch { unwrapAndRethrowIfPureCancel(it, "publicSocialPosts"); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val mySocialPostsState: StateFlow<List<SocialPost>> =
        socialRepo.observeMySocialPosts(currentUserId)
            .catch { unwrapAndRethrowIfPureCancel(it, "mySocialPosts"); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val friendsAndFollowingStoriesFlow: Flow<List<StoryItem>> =
        combine(friendsState, followingState) { frState, flState ->
            val friendUids = ((frState as? UiState.Success)?.data ?: emptyList())
                .map { it.friendUid.ifBlank { it.id } }
                .filter { it.isNotBlank() && it != currentUserId }
                .distinct()
                .sorted()
            val followingUids = ((flState as? UiState.Success)?.data ?: emptyList())
                .map { it.userId.ifBlank { it.id } }
                .filter { it.isNotBlank() && it != currentUserId }
                .distinct()
                .sorted()
            friendUids to followingUids
        }
            .distinctUntilChanged()
            .flatMapLatest { (friendUids, followingUids) ->
                socialRepo.observeFriendsAndFollowingStories(friendUids, followingUids)
                    .catch {
                        unwrapAndRethrowIfPureCancel(it, "friendsStories")
                        emit(emptyList())
                    }
            }

    val storiesState: StateFlow<List<StoryItem>> =
        combine(
            socialRepo.observeMyStories(currentUserId).catch { unwrapAndRethrowIfPureCancel(it, "myStories"); emit(emptyList()) },
            friendsAndFollowingStoriesFlow,
            socialRepo.observePublicStories().catch { unwrapAndRethrowIfPureCancel(it, "publicStories"); emit(emptyList()) },
            _locallyViewedStoryIds,
            blockedUidSetState
        ) { mine, friendsStories, pub, localViewedIds, blockedUids ->
            val nowSec = System.currentTimeMillis() / 1000L
            (mine + friendsStories + pub)
                .distinctBy { it.id }
                .filter { it.isActiveAt(nowSec) && !blockedUids.contains(it.authorId) }
                .map { story ->
                    if (localViewedIds.contains(story.id) && !story.viewerUids.contains(currentUserId)) {
                        story.copy(viewerUids = (story.viewerUids + currentUserId).distinct())
                    } else {
                        story
                    }
                }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val storyClockTickFlow: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis() / 1000L)
            delay(60_000L)
        }
    }

    val storyGroupsState: StateFlow<List<UserStoryGroup>> =
        combine(storiesState, friendsState, followingState, storyClockTickFlow) { allStories, frState, flState, nowSec ->
            val friendUids = ((frState as? UiState.Success)?.data ?: emptyList())
                .map { it.friendUid.ifBlank { it.id } }
                .filter { it.isNotBlank() }
                .toSet()
            val followingUids = ((flState as? UiState.Success)?.data ?: emptyList())
                .map { it.userId.ifBlank { it.id } }
                .filter { it.isNotBlank() }
                .toSet()
            val socialCircleUids = friendUids + followingUids

            allStories
                .filter { it.isActiveAt(nowSec) && it.authorId.isNotBlank() }
                .groupBy { it.authorId }
                .map { (authorId, rawGroup) ->
                    // Chronological oldest -> newest for smooth sequential playback
                    val orderedStories = rawGroup.sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                    val newest = orderedStories.last()
                    val latestSec = orderedStories.maxOfOrNull { it.createdAt?.seconds ?: 0L } ?: 0L
                    val hasUnseen = if (authorId == currentUserId) {
                        true
                    } else {
                        orderedStories.any { !it.viewerUids.contains(currentUserId) }
                    }
                    UserStoryGroup(
                        authorId = authorId,
                        authorName = newest.authorName.ifBlank { "Circle Member" },
                        authorAvatarData = newest.authorAvatarData,
                        stories = orderedStories,
                        hasUnseen = hasUnseen,
                        latestCreatedAtSec = latestSec
                    )
                }
                .sortedWith(
                    compareByDescending<UserStoryGroup> { it.hasUnseen }
                        .thenByDescending { socialCircleUids.contains(it.authorId) }
                        .thenByDescending { it.latestCreatedAtSec }
                )
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val activeStoryGroupsByAuthorState: StateFlow<Map<String, UserStoryGroup>> =
        storyGroupsState
            .map { groups -> groups.associateBy { it.authorId } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    // Unified Home Feed (SocialPosts + Friends SocialPosts + CommunityPosts, filtered by hidden & blocked)
    val unifiedFeedState: StateFlow<List<UnifiedFeedItem>> =
        combine(
            combine(publicSocialPostsState, mySocialPostsState, _friendsSocialPosts) { pub, mine, fr ->
                (pub + mine + fr).distinctBy { it.id }
            },
            _homeFeedState,
            hiddenPostIdsState,
            blockedUidSetState
        ) { allSocial, commState, hiddenIds, blockedUids ->
            val commPosts = (commState as? UiState.Success)?.data ?: emptyList()
            val merged = allSocial.map { it.toUnified() } + commPosts.map { it.toUnified() }
            merged
                .filterNot { item ->
                    blockedUids.contains(item.authorId) ||
                        hiddenIds.contains(item.id) ||
                        hiddenIds.contains(item.socialPost?.id ?: "") ||
                        hiddenIds.contains(item.communityPost?.id ?: "")
                }
                .sortedWith(
                    compareByDescending<UnifiedFeedItem> { it.pinned }
                        .thenByDescending { it.createdAt?.seconds ?: 0L }
                )
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Dedicated Vertical Short-Video Feed (filtered by hidden & blocked)
    val videoFeedState: StateFlow<List<SocialPost>> =
        combine(publicSocialPostsState, mySocialPostsState, _friendsSocialPosts, hiddenPostIdsState, blockedUidSetState) { pub, mine, fr, hidden, blockedUids ->
            (pub + mine + fr)
                .distinctBy { it.id }
                .filter { it.postType == "SHORT_VIDEO" || it.postType == "VIDEO" }
                .filterNot { blockedUids.contains(it.authorId) || hidden.contains(it.id) || hidden.contains("social_${it.id}") }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    // Live Unread Badges
    val unreadNotificationsCount: StateFlow<Int> =
        notificationsState.map { st ->
            (st as? UiState.Success)?.data?.count { !it.read } ?: 0
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val unreadMessagesCount: StateFlow<Int> =
        privateChatsState.map { st ->
            (st as? UiState.Success)?.data?.count {
                it.lastMessageSenderId != currentUserId && !it.readByUids.contains(currentUserId)
            } ?: 0
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val pendingFriendRequestsCount: StateFlow<Int> =
        incomingFriendRequestsState.map { st ->
            (st as? UiState.Success)?.data?.size ?: 0
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    // Active Community Streams
    val activeCommunityState: StateFlow<UiState<Community?>> =
        _selectedCommunityId.flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(UiState.Success(null))
            else communityRepo.observeCommunity(id, currentUserId).toUiStateRaw("community")
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeCommunitySecretsState: StateFlow<CommunitySecret?> =
        _selectedCommunityId.flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(null)
            else communityRepo.observeCommunitySecrets(id, currentUserId).catch {
                unwrapAndRethrowIfPureCancel(it, "communitySecrets")
                emit(null)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val activeCommunityMembersState: StateFlow<UiState<List<CommunityMember>>> =
        _selectedCommunityId.flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else communityRepo.observeCommunityMembers(id, currentUserId).toUiStateRaw("members")
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeCommunityJoinRequestsState: StateFlow<List<CommunityJoinRequest>> =
        _selectedCommunityId.flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(emptyList())
            else communityRepo.observeJoinRequests(id).catch { emit(emptyList()) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val activeCommunityPostsState: StateFlow<UiState<List<CommunityPost>>> =
        _selectedCommunityId.flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else communityRepo.observeCommunityPosts(id, currentUserId).toUiStateRaw("communityPosts")
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activeCommunityMessagesState: StateFlow<UiState<List<CommunityMessage>>> =
        _selectedCommunityId.flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else _communityChatLimit.flatMapLatest { lim ->
                communityRepo.observeCommunityMessages(id, currentUserId, lim).toUiStateRaw("communityMessages")
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activePostCommentsState: StateFlow<UiState<List<PostComment>>> =
        _activeCommentTarget.flatMapLatest { target ->
            when (target) {
                null -> flowOf(UiState.Success(emptyList()))
                is CommentTarget.CommunityTarget ->
                    communityRepo.observePostComments(target.communityId, target.postId, currentUserId).toUiStateRaw("comments")
                is CommentTarget.SocialTarget ->
                    socialRepo.observeSocialPostComments(target.postId).toUiStateRaw("socialComments")
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    val activePrivateMessagesState: StateFlow<UiState<List<PrivateMessage>>> =
        _selectedPrivateChatId.flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else _privateChatLimit.flatMapLatest { lim ->
                userRepo.observePrivateMessages(chatId, currentUserId, lim).toUiStateRaw("privateMessages")
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    init {
        bootstrapSession()
        viewModelScope.launch {
            membershipsState.collect { state ->
                when (state) {
                    is UiState.Success -> refreshHomeFeed(state.data.map { it.communityId })
                    is UiState.Error -> _homeFeedState.value = UiState.Error(state.message)
                    is UiState.Loading -> Unit
                }
            }
        }
        viewModelScope.launch {
            friendsState.collect { state ->
                if (state is UiState.Success) {
                    socialRepo.fetchFriendsSocialPosts(state.data.map { it.friendUid })
                        .onSuccess { _friendsSocialPosts.value = it }
                }
            }
        }
        // Automatic startup check: query BOTH GitHub (apk.json -> Releases API) AND Firestore appConfig/global in parallel
        viewModelScope.launch {
            coroutineScope {
                val firestoreDeferred = async { userRepo.fetchAppSettingsOnce(preferServer = false) }
                val githubDeferred = async { AppUpdateManager.fetchGitHubUpdateMetadata() }

                val firestoreSettings = firestoreDeferred.await().getOrNull()?.settings
                val githubMeta = githubDeferred.await().getOrNull()

                AppUpdateManager.evaluateBestUpdate(
                    firestoreSettings = firestoreSettings,
                    githubMetadata = githubMeta
                )?.let { updateInfo ->
                    _appUpdateState.value = AppUpdateState.UpdateAvailable(updateInfo)
                }
            }
        }
        // Keep real-time Firestore appConfig/global listener active without clobbering a newer GitHub release
        viewModelScope.launch {
            appSettingsState.collect { settings ->
                val firestoreUpdate = AppUpdateManager.evaluateSettings(settings)
                val existing = (_appUpdateState.value as? AppUpdateState.UpdateAvailable)?.info
                if (firestoreUpdate != null) {
                    val merged = if (existing != null && existing.latestVersionCode > firestoreUpdate.latestVersionCode) {
                        existing
                    } else {
                        firestoreUpdate
                    }
                    _appUpdateState.value = AppUpdateState.UpdateAvailable(merged)
                } else if (existing != null && existing.source == com.example.core.UpdateSource.FIRESTORE) {
                    _appUpdateState.value = AppUpdateState.UpToDate(AppUpdateManager.currentVersionName)
                }
            }
        }
    }

    private fun bootstrapSession() {
        viewModelScope.launch {
            userRepo.ensureUserProfile().onFailure { err ->
                showMessage(err.localizedMessage ?: "Failed to initialize user profile.")
            }
            val level = superAdminRepo.resolveAdminAccessLevel()
            _adminAccessLevel.value = level
            _isSuperAdmin.value = level !is AdminAccessLevel.None
        }
    }

    fun checkForUpdatesManually() {
        if (_appUpdateState.value is AppUpdateState.Checking) return
        viewModelScope.launch {
            _appUpdateState.value = AppUpdateState.Checking
            coroutineScope {
                val firestoreDeferred = async { userRepo.fetchAppSettingsOnce(preferServer = true) }
                val githubDeferred = async { AppUpdateManager.fetchGitHubUpdateMetadata() }

                val firestoreResult = firestoreDeferred.await()
                val githubResult = githubDeferred.await()

                val firestoreSettings = firestoreResult.getOrNull()?.settings
                val githubMeta = githubResult.getOrNull()

                val bestUpdate = AppUpdateManager.evaluateBestUpdate(
                    firestoreSettings = firestoreSettings,
                    githubMetadata = githubMeta
                )

                if (bestUpdate != null) {
                    _updatePromptDismissed.value = false
                    _appUpdateState.value = AppUpdateState.UpdateAvailable(bestUpdate)
                    return@coroutineScope
                }

                // Fallback to cached Firestore settings if live fetch failed
                val cachedUpdate = AppUpdateManager.evaluateSettings(appSettingsState.value)
                if (cachedUpdate != null) {
                    _updatePromptDismissed.value = false
                    _appUpdateState.value = AppUpdateState.UpdateAvailable(cachedUpdate)
                    return@coroutineScope
                }

                val githubSucceeded = githubResult.isSuccess
                val firestoreHasPublishedConfig = firestoreResult.getOrNull()?.existsInRemote == true &&
                    (firestoreSettings?.latestVersionCode ?: 0L) > 0L &&
                    !firestoreSettings?.updateDownloadUrl.isNullOrBlank()

                if (githubSucceeded || firestoreHasPublishedConfig) {
                    _appUpdateState.value = AppUpdateState.UpToDate(AppUpdateManager.currentVersionName)
                    showMessage("Circle v${AppUpdateManager.currentVersionName} (#${AppUpdateManager.currentVersionCode}) is up to date.")
                } else {
                    val githubError = githubResult.exceptionOrNull()?.message
                    val firestoreError = firestoreResult.exceptionOrNull()?.message
                    val diagnostic = githubError ?: firestoreError ?: "Could not reach the update feed."
                    _appUpdateState.value = AppUpdateState.Error(diagnostic)
                    showMessage(diagnostic)
                }
            }
        }
    }

    fun dismissUpdatePrompt() {
        val current = _appUpdateState.value as? AppUpdateState.UpdateAvailable
        if (current?.info?.isMandatory == true) return
        _updatePromptDismissed.value = true
    }

    fun resetUpdateDownloadState() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _updateDownloadState.value = AppUpdateDownloadState.Idle
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _updateDownloadState.value = AppUpdateDownloadState.Idle
    }

    fun startInAppApkUpdate(context: Context, info: AppUpdateInfo) {
        val appContext = context.applicationContext
        if (!info.hasValidDownloadUrl) {
            showMessage("No valid HTTPS update link is configured for this release yet.")
            return
        }
        // Only fall back immediately to browser if the link is neither an APK, a ZIP, nor a GitHub Release URL
        if (!info.isDirectApkLink) {
            AppUpdateManager.openUpdateLink(context, info.downloadUrl)
                .onFailure { err -> showMessage(err.message ?: "Unable to open update link.") }
            return
        }
        if (_updateDownloadState.value is AppUpdateDownloadState.Downloading) return
        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            _updateDownloadState.value = AppUpdateDownloadState.Downloading(
                progress = 0f,
                downloadedBytes = 0L,
                totalBytes = -1L,
                statusLabel = "Connecting to release server..."
            )
            AppUpdateManager.downloadApkUpdate(
                context = appContext,
                url = info.downloadUrl,
                versionCode = info.latestVersionCode,
                onProgress = { progress, downloaded, total, statusLabel ->
                    _updateDownloadState.value = AppUpdateDownloadState.Downloading(
                        progress = progress,
                        downloadedBytes = downloaded,
                        totalBytes = total,
                        statusLabel = statusLabel
                    )
                }
            ).onSuccess { apkFile ->
                if (AppUpdateManager.canInstallPackages(appContext)) {
                    _updateDownloadState.value = AppUpdateDownloadState.ReadyToInstall(apkFile.absolutePath)
                    AppUpdateManager.launchApkInstaller(context, apkFile)
                        .onFailure { err ->
                            _updateDownloadState.value = AppUpdateDownloadState.Error(
                                err.message ?: "Unable to open Android installer."
                            )
                        }
                } else {
                    _updateDownloadState.value = AppUpdateDownloadState.NeedsInstallPermission(apkFile.absolutePath)
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _updateDownloadState.value = AppUpdateDownloadState.Error(
                    err.message ?: "Update download failed. Try again or open in browser."
                )
            }
        }
    }

    fun installDownloadedUpdate(context: Context) {
        val apkPath = when (val st = _updateDownloadState.value) {
            is AppUpdateDownloadState.ReadyToInstall -> st.apkFilePath
            is AppUpdateDownloadState.NeedsInstallPermission -> st.apkFilePath
            else -> return
        }
        if (!AppUpdateManager.canInstallPackages(context)) {
            AppUpdateManager.openUnknownSourcesSettings(context)
                .onSuccess {
                    showMessage("Enable \"Allow from this source\" for Circle, then return and tap Install Update.")
                }
                .onFailure {
                    showMessage("Open Settings to allow Circle to install app updates.")
                }
            return
        }
        val apkFile = File(apkPath)
        _updateDownloadState.value = AppUpdateDownloadState.ReadyToInstall(apkPath)
        AppUpdateManager.launchApkInstaller(context, apkFile)
            .onFailure { err ->
                _updateDownloadState.value = AppUpdateDownloadState.Error(
                    err.message ?: "Could not launch installer."
                )
            }
    }

    fun syncPushNotifications(context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            CircleNotificationManager.createNotificationChannels(appContext)
            val osPermitted = CircleNotificationManager.hasNotificationPermission(appContext)
            val token = runCatching {
                FirebaseMessaging.getInstance().token.await()
            }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: CircleNotificationManager.getCachedFcmToken(appContext)

            if (!token.isNullOrBlank()) {
                CircleNotificationManager.saveCachedFcmToken(appContext, token)
            }
            runCatching {
                FirebaseMessaging.getInstance().subscribeToTopic("circle_announcements").await()
            }
            val profile = (userProfileState.value as? UiState.Success)?.data
            val currentPref = profile?.pushEnabled ?: true
            val effectiveEnabled = currentPref && osPermitted
            CircleNotificationManager.setLocalPushEnabled(appContext, effectiveEnabled)
            if (effectiveEnabled) {
                BackgroundNotificationWorker.schedule(appContext)
            } else {
                BackgroundNotificationWorker.cancel(appContext)
            }
            PresenceManager.onUserSignedIn(
                showOnlineStatus = profile?.showOnlineStatus ?: true,
                showLastSeen = profile?.showLastSeen ?: true
            )
            userRepo.syncPushSettings(
                fcmToken = token,
                pushEnabled = effectiveEnabled
            )
        }
    }

    fun setPushEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val token = CircleNotificationManager.getCachedFcmToken(appContext)
            CircleNotificationManager.setLocalPushEnabled(appContext, enabled)
            if (enabled) BackgroundNotificationWorker.schedule(appContext)
            else BackgroundNotificationWorker.cancel(appContext)
            userRepo.syncPushSettings(fcmToken = token, pushEnabled = enabled)
                .onSuccess {
                    runCatching {
                        val fm = FirebaseMessaging.getInstance()
                        if (enabled) fm.subscribeToTopic("circle_announcements").await()
                        else fm.unsubscribeFromTopic("circle_announcements").await()
                    }
                    showMessage(if (enabled) "Push notifications enabled." else "Push notifications paused.")
                }
                .onFailure { showMessage("Could not update push notification preference.") }
        }
    }

    fun clearSnackbar() { _snackbarMessage.value = null }
    fun showMessage(msg: String) { _snackbarMessage.value = msg }

    fun refreshHomeFeed(communityIds: List<String>? = null) {
        val ids = communityIds
            ?: (membershipsState.value as? UiState.Success)?.data?.map { it.communityId }
            ?: emptyList()
        viewModelScope.launch {
            _homeFeedState.value = UiState.Loading
            communityRepo.fetchRecentPostsForCommunities(ids)
                .onSuccess { _homeFeedState.value = UiState.Success(it) }
                .onFailure { err ->
                    _homeFeedState.value = UiState.Error(err.localizedMessage ?: "Failed to load feed.")
                }
            val friendUids = (friendsState.value as? UiState.Success)?.data?.map { it.friendUid } ?: emptyList()
            if (friendUids.isNotEmpty()) {
                socialRepo.fetchFriendsSocialPosts(friendUids).onSuccess { _friendsSocialPosts.value = it }
            }
        }
    }

    fun selectCommunity(communityId: String?) {
        _selectedCommunityId.value = communityId
        _communityChatLimit.value = 50L
    }

    fun loadMoreCommunityMessages() {
        _communityChatLimit.value = (_communityChatLimit.value + 40L).coerceAtMost(250L)
    }

    fun selectPrivateChat(chatId: String?) {
        _selectedPrivateChatId.value = chatId
        _privateChatLimit.value = 50L
    }

    fun loadMorePrivateMessages() {
        _privateChatLimit.value = (_privateChatLimit.value + 40L).coerceAtMost(250L)
    }

    fun openComments(communityId: String, postId: String) {
        _activeCommentTarget.value = CommentTarget.CommunityTarget(communityId, postId)
    }

    fun openSocialComments(postId: String) {
        _activeCommentTarget.value = CommentTarget.SocialTarget(postId)
    }

    fun closeComments() { _activeCommentTarget.value = null }

    private fun currentProfileOrFallback(): UserProfile =
        (userProfileState.value as? UiState.Success)?.data
            ?: UserProfile(id = currentUserId, userId = currentUserId, username = "member", displayName = "Circle Member")

    fun searchFriends(query: String) {
        _friendSearchQuery.value = query
        friendSearchJob?.cancel()
        val trimmed = query.trim().removePrefix("@").trim()
        if (trimmed.isEmpty()) {
            _friendSearchResults.value = UiState.Success(emptyList())
            return
        }
        friendSearchJob = viewModelScope.launch {
            _friendSearchResults.value = UiState.Loading
            delay(220L)
            userRepo.searchPublicProfiles(query, currentUserId)
                .onSuccess { list ->
                    val blocked = blockedUidSetState.value
                    _friendSearchResults.value = UiState.Success(list.filter { it.userId !in blocked })
                }
                .onFailure { err ->
                    _friendSearchResults.value = UiState.Error(err.localizedMessage ?: "Search failed.")
                }
        }
    }

    fun clearFriendSearch() {
        friendSearchJob?.cancel()
        _friendSearchQuery.value = ""
        _friendSearchResults.value = UiState.Success(emptyList())
    }

    // -------------------------------------------------------------------------
    // SOCIAL POSTS, VIDEOS, POLLS & STORIES ACTIONS
    // -------------------------------------------------------------------------

    fun publishSocialPost(
        caption: String,
        postType: String,
        audience: String = "PUBLIC",
        mediaData: String? = null,
        videoUrl: String? = null,
        videoDurationSec: Long = 0L,
        fileUrl: String? = null,
        mediaFileName: String? = null,
        mediaSizeKb: Long = 0L,
        tags: List<String> = emptyList(),
        location: String? = null,
        commentsEnabled: Boolean = true,
        pollQuestion: String? = null,
        pollOptions: List<String> = emptyList(),
        pollExpiresInHours: Int? = null,
        sharedFromAuthor: String? = null,
        music: SelectedMusicClip? = null,
        onPublished: () -> Unit = {}
    ) {
        viewModelScope.launch {
            socialRepo.createSocialPost(
                profile = currentProfileOrFallback(),
                caption = caption,
                postType = postType,
                audience = audience,
                mediaData = mediaData,
                videoUrl = videoUrl,
                videoDurationSec = videoDurationSec,
                fileUrl = fileUrl,
                mediaFileName = mediaFileName,
                mediaSizeKb = mediaSizeKb,
                tags = tags,
                location = location,
                commentsEnabled = commentsEnabled,
                pollQuestion = pollQuestion,
                pollOptions = pollOptions,
                pollExpiresInHours = pollExpiresInHours,
                sharedFromAuthor = sharedFromAuthor,
                musicTrackId = music?.track?.id,
                musicTitle = music?.track?.title,
                musicArtist = music?.track?.artist,
                musicStartSec = music?.startSec ?: 0,
                musicClipDurationSec = music?.clipDurationSec ?: 15
            ).onSuccess {
                showMessage(
                    when (postType) {
                        "SHORT_VIDEO", "VIDEO" -> "Video published to CIRCLE!"
                        "FILE" -> "File shared to CIRCLE!"
                        "POLL" -> "Poll published!"
                        "SHARED" -> "Shared to your feed!"
                        else -> "Post published!"
                    }
                )
                onPublished()
            }.onFailure { showMessage(it.localizedMessage ?: "Failed to publish post.") }
        }
    }

    fun editSocialPost(postId: String, newCaption: String, commentsEnabled: Boolean) {
        viewModelScope.launch {
            socialRepo.editSocialPost(postId, newCaption, commentsEnabled)
                .onSuccess { showMessage("Post updated.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to edit post.") }
        }
    }

    fun deleteSocialPost(post: SocialPost) {
        viewModelScope.launch {
            socialRepo.deleteSocialPost(post)
                .onSuccess { showMessage("Post deleted.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete post.") }
        }
    }

    fun toggleSocialLike(post: SocialPost) {
        viewModelScope.launch {
            val wasLiked = post.likedByUids.contains(currentUserId)
            socialRepo.toggleSocialPostLike(post)
                .onSuccess {
                    if (!wasLiked && post.authorId != currentUserId) {
                        val me = currentProfileOrFallback()
                        userRepo.sendNotification(
                            recipientId = post.authorId,
                            senderName = me.displayName,
                            senderUsername = me.username,
                            senderAvatarData = me.avatarData,
                            type = "LIKE",
                            title = "${me.displayName} liked your post",
                            body = post.caption.take(120).ifBlank { "Liked your ${post.postType.lowercase().replace("_", " ")}" },
                            targetId = post.id,
                            dedupeKey = "like_social_${post.id}_$currentUserId"
                        )
                    }
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not update like.") }
        }
    }

    /**
     * Instagram-style double-tap-to-like: idempotently likes the post/video without
     * ever unliking or creating duplicate likes/notifications.
     */
    fun likeSocialPostIfNeeded(post: SocialPost) {
        if (post.likedByUids.contains(currentUserId)) return
        viewModelScope.launch {
            socialRepo.ensureSocialPostLiked(post)
                .onSuccess { newlyLiked ->
                    if (newlyLiked && post.authorId != currentUserId) {
                        val me = currentProfileOrFallback()
                        userRepo.sendNotification(
                            recipientId = post.authorId,
                            senderName = me.displayName,
                            senderUsername = me.username,
                            senderAvatarData = me.avatarData,
                            type = "LIKE",
                            title = "${me.displayName} liked your ${if (post.postType.contains("VIDEO")) "video" else "post"}",
                            body = post.caption.take(120).ifBlank { "Double-tapped your ${post.postType.lowercase().replace("_", " ")}" },
                            targetId = post.id,
                            dedupeKey = "like_social_${post.id}_$currentUserId"
                        )
                    }
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not like post.") }
        }
    }

    fun voteSocialPoll(post: SocialPost, optionIndex: Int) {
        viewModelScope.launch {
            socialRepo.voteSocialPoll(post, optionIndex)
                .onSuccess { showMessage("Vote recorded.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to record vote.") }
        }
    }

    fun recordVideoView(postId: String) {
        viewModelScope.launch { socialRepo.incrementSocialPostView(postId) }
    }

    fun sharePostToFeed(item: UnifiedFeedItem, note: String) {
        viewModelScope.launch {
            item.socialPost?.let { socialRepo.incrementSocialPostShare(it.id) }
            val combinedCaption = buildString {
                if (note.isNotBlank()) append(note.trim()).append("\n\n")
                append("Shared from ${item.authorName}: ${item.caption}")
            }
            publishSocialPost(
                caption = combinedCaption,
                postType = "SHARED",
                audience = "PUBLIC",
                mediaData = item.mediaData,
                videoUrl = item.videoUrl,
                videoDurationSec = item.videoDurationSec,
                sharedFromAuthor = item.authorName
            )
        }
    }

    fun addSocialComment(post: SocialPost, text: String, replyTo: PostComment? = null) {
        viewModelScope.launch {
            val me = currentProfileOrFallback()
            socialRepo.addSocialPostComment(
                postId = post.id,
                authorName = me.displayName,
                text = text,
                replyToCommentId = replyTo?.id,
                replyToAuthorName = replyTo?.authorName
            ).onSuccess {
                if (post.authorId != currentUserId) {
                    userRepo.sendNotification(
                        recipientId = post.authorId,
                        senderName = me.displayName,
                        senderUsername = me.username,
                        senderAvatarData = me.avatarData,
                        type = if (replyTo != null) "REPLY" else "COMMENT",
                        title = "${me.displayName} commented on your post",
                        body = text.take(140),
                        targetId = post.id
                    )
                }
                if (replyTo != null && replyTo.authorId != currentUserId && replyTo.authorId != post.authorId) {
                    userRepo.sendNotification(
                        recipientId = replyTo.authorId,
                        senderName = me.displayName,
                        senderUsername = me.username,
                        senderAvatarData = me.avatarData,
                        type = "REPLY",
                        title = "${me.displayName} replied to your comment",
                        body = text.take(140),
                        targetId = post.id
                    )
                }
            }.onFailure { showMessage(it.localizedMessage ?: "Could not add comment.") }
        }
    }

    fun toggleSaveSocialPost(post: SocialPost, currentlySaved: Boolean, collectionId: String? = null) {
        viewModelScope.launch {
            userRepo.toggleSaveSocialPost(post, currentlySaved, collectionId)
                .onSuccess { saved -> showMessage(if (saved) "Saved to collection." else "Removed from saved.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update bookmark.") }
        }
    }

    fun hideFeedItem(postId: String) {
        viewModelScope.launch {
            socialRepo.hidePost(postId).onSuccess { showMessage("Post hidden from your feed.") }
        }
    }

    fun unhideFeedItem(postId: String) {
        viewModelScope.launch {
            socialRepo.unhidePost(postId).onSuccess { showMessage("Post restored to feed.") }
        }
    }

    // Stories & Background Media Upload Enqueue
    fun enqueueBackgroundUpload(
        context: Context,
        sourceUri: Uri,
        kind: BackgroundUploadKind,
        mediaType: String,
        caption: String,
        audience: String,
        communityId: String? = null,
        communityName: String? = null,
        tags: List<String> = emptyList(),
        location: String? = null,
        commentsEnabled: Boolean = true,
        music: SelectedMusicClip? = null,
        videoDurationSec: Long = 0L,
        onQueued: () -> Unit = {}
    ) {
        val me = currentProfileOrFallback()
        val closeUids = if (audience == "CLOSE_FRIENDS") {
            closeFriendsState.value.map { it.friendUid.ifBlank { it.id } }.filter { it.isNotBlank() }
        } else {
            emptyList()
        }
        viewModelScope.launch {
            BackgroundUploadManager.stageAndEnqueue(
                context = context,
                sourceUri = sourceUri,
                kind = kind,
                mediaType = mediaType,
                authorId = currentUserId,
                authorName = me.displayName,
                authorUsername = me.username,
                authorAvatarData = me.avatarData,
                caption = caption,
                audience = audience,
                communityId = communityId,
                communityName = communityName,
                tags = tags,
                location = location,
                commentsEnabled = commentsEnabled,
                musicTrackId = music?.track?.id,
                musicTitle = music?.track?.title,
                musicArtist = music?.track?.artist,
                musicStartSec = music?.startSec ?: 0,
                musicClipDurationSec = music?.clipDurationSec ?: 15,
                allowedViewerUids = closeUids,
                videoDurationSec = videoDurationSec
            ).onSuccess {
                showMessage("Uploading in background — keep browsing CIRCLE!")
                onQueued()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Could not prepare media for upload.")
            }
        }
    }

    fun createStory(
        mediaData: String?,
        videoUrl: String? = null,
        mediaType: String = "PHOTO",
        caption: String = "",
        audience: String = "PUBLIC",
        music: SelectedMusicClip? = null,
        onDone: () -> Unit = {}
    ) {
        val closeUids = if (audience == "CLOSE_FRIENDS") {
            closeFriendsState.value.map { it.friendUid.ifBlank { it.id } }.filter { it.isNotBlank() }
        } else {
            emptyList()
        }
        viewModelScope.launch {
            socialRepo.createStory(
                profile = currentProfileOrFallback(),
                mediaData = mediaData,
                videoUrl = videoUrl,
                mediaType = mediaType,
                caption = caption,
                audience = audience,
                allowedViewerUids = closeUids,
                musicTrackId = music?.track?.id,
                musicTitle = music?.track?.title,
                musicArtist = music?.track?.artist,
                musicStartSec = music?.startSec ?: 0,
                musicClipDurationSec = music?.clipDurationSec ?: 15
            )
                .onSuccess {
                    showMessage("Story live for 24 hours!")
                    onDone()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to post story.") }
        }
    }

    fun markStoryViewed(story: StoryItem) {
        if (story.id.isBlank() || story.authorId == currentUserId) return
        if (!_locallyViewedStoryIds.value.contains(story.id)) {
            _locallyViewedStoryIds.value = _locallyViewedStoryIds.value + story.id
        }
        val viewerName = currentProfileOrFallback().displayName
        viewModelScope.launch { socialRepo.markStoryViewed(story, viewerName) }
    }

    fun reactToStory(story: StoryItem, emoji: String) {
        viewModelScope.launch {
            val me = currentProfileOrFallback()
            socialRepo.reactToStory(story, emoji, me.displayName)
                .onSuccess { resultingEmoji ->
                    if (resultingEmoji == null) {
                        showMessage("Reaction removed")
                    } else {
                        if (story.authorId != currentUserId) {
                            userRepo.sendNotification(
                                recipientId = story.authorId,
                                senderName = me.displayName,
                                senderUsername = me.username,
                                senderAvatarData = me.avatarData,
                                type = "STORY_REACTION",
                                title = "${me.displayName} reacted $resultingEmoji to your story",
                                body = story.caption.take(100).ifBlank { "Reacted $resultingEmoji to your 24h story" },
                                targetId = story.id,
                                secondaryTargetId = story.authorId,
                                dedupeKey = "story_react_${story.id}_$currentUserId"
                            )
                        }
                        showMessage("Reacted $resultingEmoji")
                    }
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not update story reaction.") }
        }
    }

    fun replyToStoryInline(story: StoryItem, replyText: String) {
        val clean = replyText.trim()
        if (clean.isBlank() || story.authorId == currentUserId) return
        viewModelScope.launch {
            val me = currentProfileOrFallback()
            val isFriend = (friendsState.value as? UiState.Success)?.data?.any { it.friendUid == story.authorId } == true
            userRepo.openOrCreatePrivateChat(
                myName = me.displayName,
                otherUid = story.authorId,
                otherName = story.authorName,
                isRequest = !isFriend,
                isFriend = isFriend
            ).onSuccess { chatId ->
                val chatStub = PrivateChat(
                    id = chatId,
                    participantUids = listOf(currentUserId, story.authorId).sorted(),
                    participantNames = mapOf(currentUserId to me.displayName, story.authorId to story.authorName),
                    isGroup = false
                )
                userRepo.sendPrivateMessage(
                    chat = chatStub,
                    senderName = me.displayName,
                    text = clean,
                    messageType = "STORY_REPLY",
                    replyToId = story.id,
                    replyToSnippet = "Story: ${story.caption.take(50).ifBlank { story.mediaType }}"
                ).onSuccess {
                    userRepo.sendNotification(
                        recipientId = story.authorId,
                        senderName = me.displayName,
                        senderUsername = me.username,
                        senderAvatarData = me.avatarData,
                        type = "STORY_REPLY",
                        title = "${me.displayName} replied to your story",
                        body = clean.take(140),
                        targetId = chatId,
                        secondaryTargetId = story.authorId
                    )
                    showMessage("Reply sent to ${story.authorName}!")
                }.onFailure { showMessage(it.localizedMessage ?: "Could not send story reply.") }
            }.onFailure { showMessage(it.localizedMessage ?: "Unable to reply to this story.") }
        }
    }

    fun toggleCloseFriend(friend: FriendRecord, isCloseFriend: Boolean) {
        viewModelScope.launch {
            socialRepo.setCloseFriend(friend, isCloseFriend)
                .onSuccess {
                    showMessage(
                        if (isCloseFriend) "Added ${friend.displayName} to Close Friends."
                        else "Removed ${friend.displayName} from Close Friends."
                    )
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not update Close Friends.") }
        }
    }

    fun deleteStory(storyId: String) {
        viewModelScope.launch {
            socialRepo.deleteStory(storyId).onSuccess { showMessage("Story deleted.") }
        }
    }

    // Friends & Follow
    fun sendFriendRequest(target: PublicProfile) {
        viewModelScope.launch {
            val me = currentProfileOrFallback()
            socialRepo.sendFriendRequest(me, target)
                .onSuccess {
                    userRepo.sendNotification(
                        recipientId = target.userId,
                        senderName = me.displayName,
                        senderUsername = me.username,
                        senderAvatarData = me.avatarData,
                        type = "FRIEND_REQUEST",
                        title = "New Friend Request",
                        body = "${me.displayName} (@${me.username}) wants to be your friend.",
                        targetId = currentUserId,
                        dedupeKey = "friend_req_$currentUserId"
                    )
                    showMessage("Friend request sent to ${target.displayName}.")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not send friend request.") }
        }
    }

    fun acceptFriendRequest(request: FriendRequest) {
        viewModelScope.launch {
            val me = currentProfileOrFallback()
            socialRepo.acceptFriendRequest(me, request)
                .onSuccess {
                    userRepo.sendNotification(
                        recipientId = request.fromUid,
                        senderName = me.displayName,
                        senderUsername = me.username,
                        senderAvatarData = me.avatarData,
                        type = "FRIEND_ACCEPTED",
                        title = "Friend Request Accepted",
                        body = "You and ${me.displayName} are now friends on CIRCLE!",
                        targetId = currentUserId,
                        dedupeKey = "friend_acc_$currentUserId"
                    )
                    showMessage("You are now friends with ${request.fromName}!")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to accept request.") }
        }
    }

    fun rejectFriendRequest(requestId: String) {
        viewModelScope.launch {
            socialRepo.updateFriendRequestStatus(requestId, "REJECTED")
                .onSuccess { showMessage("Friend request declined.") }
        }
    }

    fun cancelFriendRequest(requestId: String) {
        viewModelScope.launch {
            socialRepo.updateFriendRequestStatus(requestId, "CANCELLED")
                .onSuccess { showMessage("Friend request cancelled.") }
        }
    }

    fun removeFriend(friendUid: String, friendName: String) {
        viewModelScope.launch {
            socialRepo.removeFriend(friendUid)
                .onSuccess { showMessage("Removed $friendName from friends.") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not remove friend.") }
        }
    }

    fun followUser(target: PublicProfile) {
        viewModelScope.launch {
            val me = currentProfileOrFallback()
            val needsApproval = target.accountPrivate || target.whoCanFollow == "APPROVAL"
            if (needsApproval) {
                socialRepo.sendFollowRequest(me, target)
                    .onSuccess {
                        userRepo.sendNotification(
                            recipientId = target.userId,
                            senderName = me.displayName,
                            senderUsername = me.username,
                            senderAvatarData = me.avatarData,
                            type = "FOLLOW_REQUEST",
                            title = "Follow Request",
                            body = "${me.displayName} (@${me.username}) requested to follow your private account.",
                            targetId = currentUserId,
                            dedupeKey = "follow_req_$currentUserId"
                        )
                        showMessage("Follow request sent to ${target.displayName}.")
                    }
                    .onFailure { showMessage(it.localizedMessage ?: "Could not send follow request.") }
            } else {
                socialRepo.followUser(me, target)
                    .onSuccess {
                        userRepo.sendNotification(
                            recipientId = target.userId,
                            senderName = me.displayName,
                            senderUsername = me.username,
                            senderAvatarData = me.avatarData,
                            type = "FOLLOW",
                            title = "New Follower",
                            body = "${me.displayName} started following you.",
                            targetId = currentUserId,
                            dedupeKey = "follow_$currentUserId"
                        )
                        showMessage("Following ${target.displayName}.")
                    }
                    .onFailure { showMessage(it.localizedMessage ?: "Failed to follow user.") }
            }
        }
    }

    fun approveFollowRequest(request: FollowRequest) {
        viewModelScope.launch {
            val me = currentProfileOrFallback()
            socialRepo.approveFollowRequest(me, request)
                .onSuccess {
                    userRepo.sendNotification(
                        recipientId = request.fromUid,
                        senderName = me.displayName,
                        senderUsername = me.username,
                        senderAvatarData = me.avatarData,
                        type = "FOLLOW_ACCEPTED",
                        title = "Follow Request Approved",
                        body = "${me.displayName} approved your follow request.",
                        targetId = currentUserId
                    )
                    showMessage("Approved ${request.fromName}'s follow request.")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to approve follow request.") }
        }
    }

    fun rejectFollowRequest(requestId: String) {
        viewModelScope.launch {
            socialRepo.rejectFollowRequest(requestId)
                .onSuccess { showMessage("Follow request declined.") }
        }
    }

    fun unfollowUser(targetUid: String) {
        viewModelScope.launch {
            socialRepo.unfollowUser(targetUid).onSuccess { showMessage("Unfollowed.") }
        }
    }

    // Collections & Drafts
    fun createCollection(name: String) {
        viewModelScope.launch {
            socialRepo.createCollection(name)
                .onSuccess { showMessage("Collection \"$name\" created.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to create collection.") }
        }
    }

    fun renameCollection(collectionId: String, newName: String) {
        viewModelScope.launch {
            socialRepo.renameCollection(collectionId, newName).onSuccess { showMessage("Collection renamed.") }
        }
    }

    fun deleteCollection(collectionId: String) {
        viewModelScope.launch {
            socialRepo.deleteCollection(collectionId).onSuccess { showMessage("Collection deleted.") }
        }
    }

    fun moveSavedToCollection(savedPostId: String, collectionId: String?) {
        viewModelScope.launch {
            userRepo.assignSavedPostCollection(savedPostId, collectionId)
                .onSuccess { showMessage("Updated saved item folder.") }
        }
    }

    fun saveDraft(draft: PostDraft) {
        viewModelScope.launch {
            socialRepo.saveDraft(draft).onSuccess { showMessage("Draft saved.") }
        }
    }

    fun deleteDraft(draftId: String) {
        viewModelScope.launch {
            socialRepo.deleteDraft(draftId).onSuccess { showMessage("Draft deleted.") }
        }
    }

    fun restrictUser(targetUid: String, name: String) {
        viewModelScope.launch {
            socialRepo.restrictUser(targetUid, name).onSuccess { showMessage("Restricted $name.") }
        }
    }

    fun unrestrictUser(targetUid: String) {
        viewModelScope.launch {
            socialRepo.unrestrictUser(targetUid).onSuccess { showMessage("Removed restriction.") }
        }
    }

    // -------------------------------------------------------------------------
    // COMMUNITIES (PUBLIC + PRIVATE)
    // -------------------------------------------------------------------------

    fun createCommunity(
        name: String,
        description: String,
        category: String,
        rulesText: String,
        coverPreset: String,
        coverData: String?,
        maxUses: Long,
        expiresInDays: Int?,
        visibility: String = "PRIVATE",
        joinApprovalRequired: Boolean = false,
        adminOnlyMode: Boolean = false,
        allowMembersToAddMembers: Boolean = (visibility == "PUBLIC"),
        onCreated: (String, CommunitySecret) -> Unit
    ) {
        val settings = appSettingsState.value
        val currentCount = (membershipsState.value as? UiState.Success)?.data?.count { it.role == "OWNER" } ?: 0
        if (!settings.communityCreationEnabled && !_isSuperAdmin.value) {
            showMessage("Community creation is temporarily paused by the administrator.")
            return
        }
        if (currentCount >= settings.maxCommunitiesPerUser && !_isSuperAdmin.value) {
            showMessage("Community limit reached (${settings.maxCommunitiesPerUser} owned circles).")
            return
        }
        viewModelScope.launch {
            communityRepo.createCommunity(
                profile = currentProfileOrFallback(),
                name = name,
                description = description,
                category = category,
                rulesText = rulesText,
                coverPreset = coverPreset,
                coverData = coverData,
                maxUses = maxUses,
                expiresInDays = expiresInDays,
                visibility = visibility,
                joinApprovalRequired = joinApprovalRequired,
                adminOnlyMode = adminOnlyMode,
                allowMembersToAddMembers = allowMembersToAddMembers
            ).onSuccess { (commId, secret) ->
                showMessage(
                    if (visibility == "PUBLIC") "Public community created!"
                    else "Private circle created! Share your invite link or passcode."
                )
                onCreated(commId, secret)
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Failed to create community.")
            }
        }
    }

    fun joinPublicCommunity(community: Community, onJoined: (String) -> Unit = {}) {
        viewModelScope.launch {
            communityRepo.joinPublicCommunity(currentProfileOrFallback(), community)
                .onSuccess { result ->
                    if (result == "REQUESTED") {
                        showMessage("Join request sent to ${community.name} admins.")
                    } else {
                        showMessage("Joined ${community.name}!")
                        onJoined(result)
                    }
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not join community.") }
        }
    }

    fun resolveJoinRequest(community: Community, request: CommunityJoinRequest, approve: Boolean) {
        viewModelScope.launch {
            communityRepo.resolveJoinRequest(community, request, approve)
                .onSuccess {
                    showMessage(if (approve) "Approved ${request.displayName}." else "Declined ${request.displayName}.")
                    if (approve) {
                        userRepo.sendNotification(
                            recipientId = request.userId,
                            senderName = community.name,
                            type = "INVITE",
                            title = "Community Request Approved",
                            body = "You are now a member of ${community.name}!",
                            targetId = community.id
                        )
                    }
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not update join request.") }
        }
    }

    fun joinCommunity(rawInput: String, isInviteLink: Boolean, onJoined: (String) -> Unit) {
        viewModelScope.launch {
            communityRepo.joinCommunityByKey(
                profile = currentProfileOrFallback(),
                rawInput = rawInput,
                isInviteLinkMethod = isInviteLink
            ).onSuccess { commId ->
                showMessage("Welcome to the circle!")
                onJoined(commId)
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Unable to join community.")
            }
        }
    }

    fun updateCommunityInfo(
        communityId: String,
        name: String,
        description: String,
        category: String,
        rulesText: String,
        coverPreset: String,
        coverData: String? = null,
        visibility: String = "PRIVATE",
        joinApprovalRequired: Boolean = false,
        adminOnlyMode: Boolean? = null,
        allowMembersToAddMembers: Boolean? = null
    ) {
        viewModelScope.launch {
            communityRepo.updateCommunityInfo(
                communityId, name, description, category, rulesText, coverPreset, coverData,
                visibility, joinApprovalRequired, adminOnlyMode, allowMembersToAddMembers
            )
                .onSuccess { showMessage("Community settings saved.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update community.") }
        }
    }

    fun updateCommunityPermissions(
        communityId: String,
        adminOnlyMode: Boolean,
        allowMembersToAddMembers: Boolean
    ) {
        viewModelScope.launch {
            communityRepo.updateCommunityPermissions(communityId, adminOnlyMode, allowMembersToAddMembers)
                .onSuccess {
                    showMessage(
                        if (adminOnlyMode) "Admin-Only Mode enabled."
                        else "Community permissions updated."
                    )
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update permissions.") }
        }
    }

    fun setMemberMuted(communityId: String, member: CommunityMember, muted: Boolean) {
        viewModelScope.launch {
            communityRepo.setMemberMuted(communityId, member.userId, muted)
                .onSuccess {
                    showMessage(
                        if (muted) "${member.displayName} muted from posting & chatting."
                        else "${member.displayName} unmuted."
                    )
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update mute status.") }
        }
    }

    fun addMemberToCommunity(community: Community, targetProfile: PublicProfile, onAdded: () -> Unit = {}) {
        viewModelScope.launch {
            communityRepo.addMemberToCommunity(community, targetProfile)
                .onSuccess {
                    val me = currentProfileOrFallback().displayName
                    userRepo.sendNotification(
                        recipientId = targetProfile.userId,
                        senderName = me,
                        type = "INVITE",
                        title = "Added to ${community.name}",
                        body = "$me added you to ${community.name}.",
                        targetId = community.id
                    )
                    showMessage("${targetProfile.displayName} added to ${community.name}!")
                    onAdded()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not add member.") }
        }
    }

    fun transferCommunityOwnership(community: Community, targetMember: CommunityMember, onTransferred: () -> Unit = {}) {
        viewModelScope.launch {
            communityRepo.transferCommunityOwnership(community, targetMember)
                .onSuccess {
                    val me = currentProfileOrFallback().displayName
                    userRepo.sendNotification(
                        recipientId = targetMember.userId,
                        senderName = me,
                        type = "INVITE",
                        title = "You are now Owner of ${community.name}",
                        body = "$me transferred full ownership of ${community.name} to you.",
                        targetId = community.id
                    )
                    showMessage("Ownership transferred to ${targetMember.displayName}. You are now a Co-Admin.")
                    onTransferred()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Ownership transfer failed.") }
        }
    }

    fun regeneratePasscode(community: Community, secret: CommunitySecret) {
        viewModelScope.launch {
            communityRepo.regeneratePasscode(community, secret)
                .onSuccess { showMessage("New passcode generated: $it") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to regenerate passcode.") }
        }
    }

    fun revokeOrRegenerateInvite(
        community: Community,
        secret: CommunitySecret,
        regenerateNew: Boolean,
        maxUses: Long = 0L,
        expiresInDays: Int? = null
    ) {
        viewModelScope.launch {
            communityRepo.revokeOrRegenerateInvite(community, secret, regenerateNew, maxUses, expiresInDays)
                .onSuccess { res ->
                    showMessage(if (res == "REVOKED") "Invitation link revoked." else "New invite link created!")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update invitation.") }
        }
    }

    fun assignMemberRole(community: Community, targetMemberUid: String, role: String) {
        viewModelScope.launch {
            communityRepo.assignMemberRole(community, targetMemberUid, role)
                .onSuccess { showMessage("Updated role to $role.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update member role.") }
        }
    }

    fun assignCoAdmin(community: Community, targetMemberUid: String?) {
        viewModelScope.launch {
            communityRepo.assignCoAdmin(community, targetMemberUid)
                .onSuccess {
                    showMessage(if (targetMemberUid != null) "Co-Admin assigned." else "Co-Admin removed.")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update Co-Admin.") }
        }
    }

    fun removeOrLeaveCommunity(communityId: String, targetUid: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            communityRepo.removeOrLeaveMember(communityId, targetUid)
                .onSuccess {
                    showMessage(if (targetUid == currentUserId) "You left the community." else "Member removed.")
                    onDone()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Action failed.") }
        }
    }

    fun deleteCommunity(communityId: String, secret: CommunitySecret?, onDeleted: () -> Unit) {
        viewModelScope.launch {
            communityRepo.deleteCommunity(communityId, secret)
                .onSuccess {
                    showMessage("Community deleted permanently.")
                    onDeleted()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete community.") }
        }
    }

    fun publishPost(
        communityId: String,
        communityName: String,
        caption: String,
        postType: String,
        mediaData: String? = null,
        videoUrl: String? = null,
        videoDurationSec: Long = 0L,
        fileUrl: String? = null,
        mediaFileName: String? = null,
        mediaSizeKb: Long = 0L,
        mediaAspectRatio: String? = null,
        tags: List<String> = emptyList(),
        location: String? = null,
        commentsEnabled: Boolean = true,
        pollQuestion: String? = null,
        pollOptions: List<String> = emptyList(),
        pollExpiresInHours: Int? = null,
        pinned: Boolean = false,
        onPublished: () -> Unit = {}
    ) {
        viewModelScope.launch {
            communityRepo.createPost(
                profile = currentProfileOrFallback(),
                communityId = communityId,
                communityName = communityName,
                caption = caption,
                postType = postType,
                mediaData = mediaData,
                videoUrl = videoUrl,
                videoDurationSec = videoDurationSec,
                fileUrl = fileUrl,
                mediaFileName = mediaFileName,
                mediaSizeKb = mediaSizeKb,
                mediaAspectRatio = mediaAspectRatio,
                tags = tags,
                location = location,
                commentsEnabled = commentsEnabled,
                pollQuestion = pollQuestion,
                pollOptions = pollOptions,
                pollExpiresInHours = pollExpiresInHours,
                pinned = pinned
            ).onSuccess {
                showMessage("Published to $communityName.")
                refreshHomeFeed()
                onPublished()
            }.onFailure { showMessage(it.localizedMessage ?: "Failed to publish post.") }
        }
    }

    fun editCommunityPost(communityId: String, postId: String, newCaption: String, commentsEnabled: Boolean) {
        viewModelScope.launch {
            communityRepo.editCommunityPost(communityId, postId, newCaption, commentsEnabled)
                .onSuccess { showMessage("Post updated."); refreshHomeFeed() }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to edit post.") }
        }
    }

    fun voteCommunityPoll(post: CommunityPost, optionIndex: Int) {
        viewModelScope.launch {
            communityRepo.voteCommunityPoll(post, optionIndex)
                .onSuccess { showMessage("Vote recorded."); refreshHomeFeed() }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to record vote.") }
        }
    }

    fun toggleLike(post: CommunityPost) {
        viewModelScope.launch {
            val wasLiked = post.likedByUids.contains(currentUserId)
            communityRepo.togglePostLike(post)
                .onSuccess {
                    if (!wasLiked && post.authorId != currentUserId) {
                        val me = currentProfileOrFallback()
                        userRepo.sendNotification(
                            recipientId = post.authorId,
                            senderName = me.displayName,
                            senderUsername = me.username,
                            senderAvatarData = me.avatarData,
                            type = "LIKE",
                            title = "${me.displayName} liked your post",
                            body = post.caption.take(120).ifBlank { "Liked your media in ${post.communityName}" },
                            targetId = post.id,
                            secondaryTargetId = post.communityId,
                            dedupeKey = "like_comm_${post.id}_$currentUserId"
                        )
                    }
                    refreshHomeFeed()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not update like.") }
        }
    }

    fun likeCommunityPostIfNeeded(post: CommunityPost) {
        if (post.likedByUids.contains(currentUserId)) return
        viewModelScope.launch {
            communityRepo.ensurePostLiked(post)
                .onSuccess { newlyLiked ->
                    if (newlyLiked && post.authorId != currentUserId) {
                        val me = currentProfileOrFallback()
                        userRepo.sendNotification(
                            recipientId = post.authorId,
                            senderName = me.displayName,
                            senderUsername = me.username,
                            senderAvatarData = me.avatarData,
                            type = "LIKE",
                            title = "${me.displayName} liked your post",
                            body = post.caption.take(120).ifBlank { "Double-tapped your post in ${post.communityName}" },
                            targetId = post.id,
                            secondaryTargetId = post.communityId,
                            dedupeKey = "like_comm_${post.id}_$currentUserId"
                        )
                    }
                    if (newlyLiked) refreshHomeFeed()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Could not like post.") }
        }
    }

    fun togglePinPost(post: CommunityPost) {
        viewModelScope.launch {
            communityRepo.togglePinPost(post.communityId, post.id, !post.pinned)
                .onSuccess {
                    showMessage(if (!post.pinned) "Post pinned." else "Post unpinned.")
                    refreshHomeFeed()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update pin.") }
        }
    }

    fun deletePost(post: CommunityPost) {
        viewModelScope.launch {
            communityRepo.deletePost(post.communityId, post.id)
                .onSuccess {
                    showMessage("Post deleted.")
                    refreshHomeFeed()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete post.") }
        }
    }

    fun toggleSavePost(post: CommunityPost, currentlySaved: Boolean, collectionId: String? = null) {
        viewModelScope.launch {
            userRepo.toggleSavePost(post, currentlySaved, collectionId)
                .onSuccess { saved -> showMessage(if (saved) "Post bookmarked." else "Removed from saved posts.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update bookmark.") }
        }
    }

    fun addComment(communityId: String, post: CommunityPost, text: String, replyTo: PostComment? = null) {
        viewModelScope.launch {
            val me = currentProfileOrFallback()
            communityRepo.addComment(
                communityId = communityId,
                postId = post.id,
                authorName = me.displayName,
                text = text,
                replyToCommentId = replyTo?.id,
                replyToAuthorName = replyTo?.authorName
            ).onSuccess {
                if (post.authorId != currentUserId) {
                    userRepo.sendNotification(
                        recipientId = post.authorId,
                        senderName = me.displayName,
                        senderUsername = me.username,
                        senderAvatarData = me.avatarData,
                        type = if (replyTo != null) "REPLY" else "COMMENT",
                        title = "${me.displayName} commented on your post",
                        body = text.take(140),
                        targetId = post.id,
                        secondaryTargetId = communityId
                    )
                }
                if (replyTo != null && replyTo.authorId != currentUserId && replyTo.authorId != post.authorId) {
                    userRepo.sendNotification(
                        recipientId = replyTo.authorId,
                        senderName = me.displayName,
                        senderUsername = me.username,
                        senderAvatarData = me.avatarData,
                        type = "REPLY",
                        title = "${me.displayName} replied to your comment",
                        body = text.take(140),
                        targetId = post.id,
                        secondaryTargetId = communityId
                    )
                }
            }.onFailure { showMessage(it.localizedMessage ?: "Could not add comment.") }
        }
    }

    fun sendCommunityMessage(
        communityId: String,
        text: String,
        mediaData: String? = null,
        videoUrl: String? = null,
        fileUrl: String? = null,
        fileName: String? = null,
        fileSizeKb: Long = 0L,
        messageType: String = "TEXT",
        replyTo: CommunityMessage? = null
    ) {
        viewModelScope.launch {
            communityRepo.sendCommunityMessage(
                communityId = communityId,
                senderName = currentProfileOrFallback().displayName,
                text = text,
                mediaData = mediaData,
                videoUrl = videoUrl,
                fileUrl = fileUrl,
                fileName = fileName,
                fileSizeKb = fileSizeKb,
                messageType = messageType,
                replyToId = replyTo?.id,
                replyToSnippet = replyTo?.let { "${it.senderName}: ${it.text.take(60)}" }
            ).onFailure { showMessage(it.localizedMessage ?: "Failed to send message.") }
        }
    }

    fun editCommunityMessage(communityId: String, messageId: String, newText: String) {
        viewModelScope.launch {
            communityRepo.editCommunityMessage(communityId, messageId, newText)
                .onSuccess { showMessage("Message edited.") }
        }
    }

    fun reactToCommunityMessage(communityId: String, messageId: String, reaction: String) {
        viewModelScope.launch { communityRepo.reactToCommunityMessage(communityId, messageId, reaction) }
    }

    fun deleteCommunityMessage(communityId: String, messageId: String) {
        viewModelScope.launch {
            communityRepo.deleteCommunityMessage(communityId, messageId)
                .onSuccess { showMessage("Message deleted.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to delete message.") }
        }
    }

    // -------------------------------------------------------------------------
    // PERSONAL & GROUP MESSAGING
    // -------------------------------------------------------------------------

    fun openPrivateChatWith(otherUid: String, otherName: String, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            val isFriend = (friendsState.value as? UiState.Success)?.data?.any { it.friendUid == otherUid } == true
            userRepo.openOrCreatePrivateChat(
                myName = currentProfileOrFallback().displayName,
                otherUid = otherUid,
                otherName = otherName,
                isRequest = !isFriend,
                isFriend = isFriend
            ).onSuccess { chatId ->
                selectPrivateChat(chatId)
                onOpened(chatId)
            }.onFailure { showMessage(it.localizedMessage ?: "Unable to open private chat.") }
        }
    }

    fun createGroupChat(groupName: String, memberMap: Map<String, String>, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            userRepo.createGroupChat(currentProfileOrFallback().displayName, groupName, memberMap)
                .onSuccess { chatId ->
                    selectPrivateChat(chatId)
                    showMessage("Group \"$groupName\" created!")
                    onCreated(chatId)
                }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to create group chat.") }
        }
    }

    fun acceptMessageRequest(chat: PrivateChat) {
        viewModelScope.launch {
            userRepo.acceptMessageRequest(chat).onSuccess { showMessage("Message request accepted.") }
        }
    }

    fun sendPrivateMessage(
        chat: PrivateChat,
        text: String,
        mediaData: String? = null,
        videoUrl: String? = null,
        fileUrl: String? = null,
        fileName: String? = null,
        fileSizeKb: Long = 0L,
        messageType: String = "TEXT",
        replyTo: PrivateMessage? = null
    ) {
        viewModelScope.launch {
            userRepo.sendPrivateMessage(
                chat = chat,
                senderName = currentProfileOrFallback().displayName,
                text = text,
                mediaData = mediaData,
                videoUrl = videoUrl,
                fileUrl = fileUrl,
                fileName = fileName,
                fileSizeKb = fileSizeKb,
                messageType = messageType,
                replyToId = replyTo?.id,
                replyToSnippet = replyTo?.let { "${it.senderName}: ${it.text.take(60)}" }
            ).onFailure { showMessage(it.localizedMessage ?: "Failed to send message.") }
        }
    }

    fun editPrivateMessage(chatId: String, messageId: String, newText: String) {
        viewModelScope.launch {
            userRepo.editPrivateMessage(chatId, messageId, newText).onSuccess { showMessage("Message edited.") }
        }
    }

    fun reactToPrivateMessage(chatId: String, messageId: String, reaction: String) {
        viewModelScope.launch { userRepo.reactToPrivateMessage(chatId, messageId, reaction) }
    }

    fun deletePrivateMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            userRepo.deletePrivateMessage(chatId, messageId).onSuccess { showMessage("Message deleted.") }
        }
    }

    fun markChatDelivered(chatId: String) {
        viewModelScope.launch { userRepo.markChatDelivered(chatId) }
    }

    fun updateTypingIndicator(chat: PrivateChat, typing: Boolean) {
        val sendReadReceipt = (userProfileState.value as? UiState.Success)?.data?.showReadReceipts ?: true
        typingClearJob?.cancel()
        viewModelScope.launch {
            userRepo.markChatReadAndTyping(chat.id, chat.participantUids, typing, sendReadReceipt)
        }
        if (typing) {
            typingClearJob = viewModelScope.launch {
                delay(4_500L)
                userRepo.markChatReadAndTyping(chat.id, chat.participantUids, typing = false, sendReadReceipt = sendReadReceipt)
            }
        }
    }

    // -------------------------------------------------------------------------
    // PROFILE, PRIVACY, NOTIFICATIONS & SAFETY
    // -------------------------------------------------------------------------

    fun updateUserProfile(
        displayName: String,
        username: String,
        bio: String,
        aboutText: String = "",
        interests: List<String> = emptyList(),
        profileTheme: String = "OBSIDIAN_GLASS",
        profileFrame: String = "NONE",
        profileBadge: String = "MEMBER",
        accountPrivate: Boolean,
        avatarData: String? = null,
        coverData: String? = null
    ) {
        viewModelScope.launch {
            userRepo.updateProfile(
                displayName, username, bio, aboutText, interests, profileTheme, profileFrame, profileBadge,
                accountPrivate, avatarData, coverData
            )
                .onSuccess { showMessage("Profile updated.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to update profile.") }
        }
    }

    fun updatePrivacySettings(
        accountPrivate: Boolean,
        showOnlineStatus: Boolean,
        showReadReceipts: Boolean,
        whoCanFriendRequest: String,
        whoCanFollow: String,
        whoCanSeeFriends: String,
        whoCanMessage: String,
        showLastSeen: Boolean = true,
        whoCanReplyToStories: String = "EVERYONE"
    ) {
        viewModelScope.launch {
            userRepo.updatePrivacySettings(
                accountPrivate = accountPrivate,
                showOnlineStatus = showOnlineStatus,
                showReadReceipts = showReadReceipts,
                whoCanFriendRequest = whoCanFriendRequest,
                whoCanFollow = whoCanFollow,
                whoCanSeeFriends = whoCanSeeFriends,
                whoCanMessage = whoCanMessage,
                showLastSeen = showLastSeen,
                whoCanReplyToStories = whoCanReplyToStories
            ).onSuccess {
                PresenceManager.updatePrivacyPrefs(showOnlineStatus, showLastSeen)
                showMessage("Privacy settings saved.")
            }
        }
    }

    fun updateDetailedNotificationPrefs(
        messages: Boolean,
        posts: Boolean,
        likes: Boolean,
        comments: Boolean,
        friendRequests: Boolean,
        invites: Boolean,
        announcements: Boolean,
        mentions: Boolean
    ) {
        viewModelScope.launch {
            userRepo.updateDetailedNotificationPreferences(
                messages, posts, likes, comments, friendRequests, invites, announcements, mentions
            ).onSuccess { showMessage("Notification preferences saved.") }
        }
    }

    fun setAccountDeactivated(deactivated: Boolean) {
        viewModelScope.launch {
            userRepo.setAccountDeactivated(deactivated)
                .onSuccess {
                    showMessage(if (deactivated) "Account deactivated. You can reactivate anytime." else "Account reactivated!")
                }
        }
    }

    fun blockUser(targetUid: String, targetName: String) {
        viewModelScope.launch {
            userRepo.blockUser(targetUid, targetName)
                .onSuccess { showMessage("Blocked $targetName.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to block user.") }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            userRepo.unblockUser(targetUid).onSuccess { showMessage("User unblocked.") }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch { userRepo.markNotificationRead(notificationId) }
    }

    fun markAllNotificationsRead() {
        val unread = (notificationsState.value as? UiState.Success)?.data?.filter { !it.read }?.map { it.id } ?: return
        if (unread.isEmpty()) return
        viewModelScope.launch {
            userRepo.markAllNotificationsRead(unread)
            showMessage("All notifications marked as read.")
        }
    }

    fun submitReport(targetType: String, targetId: String, communityId: String?, targetSummary: String, reason: String) {
        viewModelScope.launch {
            userRepo.submitReport(
                reporterName = currentProfileOrFallback().displayName,
                targetType = targetType,
                targetId = targetId,
                communityId = communityId,
                targetSummary = targetSummary,
                reason = reason
            ).onSuccess { showMessage("Report submitted to safety moderation queue.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to submit report.") }
        }
    }

    fun submitAppeal(reportId: String, appealText: String) {
        viewModelScope.launch {
            userRepo.submitAppeal(reportId, appealText)
                .onSuccess { showMessage("Appeal submitted for Super Admin review.") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to submit appeal.") }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            userRepo.deleteAccountData()
                .onSuccess {
                    showMessage("Account deleted.")
                    onDeleted()
                }
                .onFailure { showMessage(it.localizedMessage ?: "Please sign in again recently before deleting your account.") }
        }
    }

    suspend fun setOfflineBeforeSignOut() {
        PresenceManager.onUserSigningOut()
        userRepo.setOnlineStatus(false)
    }

    // -------------------------------------------------------------------------
    // CIRCLE AI ASSISTANT (REAL STREAMING FIREBASE AI LOGIC + PERSISTED THREADS)
    // -------------------------------------------------------------------------

    fun clearAiAssistantError() { _aiChatError.value = null }

    fun startNewAiConversation() {
        aiChatJob?.cancel()
        aiChatJob = null
        _aiChatLoading.value = false
        _aiChatError.value = null
        _aiChatMessages.value = emptyList()
        _activeAiConversationId.value = "ai_${UUID.randomUUID().toString().take(12)}"
        lastAiPrompt = null
    }

    fun clearAiAssistantChat() {
        startNewAiConversation()
    }

    fun loadAiConversation(summary: AiConversationSummary) {
        aiChatJob?.cancel()
        aiChatJob = null
        _aiChatLoading.value = false
        _aiChatError.value = null
        _activeAiConversationId.value = summary.id
        _aiChatMessages.value = summary.messages
    }

    fun deleteAiConversation(conversationId: String) {
        viewModelScope.launch {
            aiAssistantRepo.deleteConversation(currentUserId, conversationId)
            if (_activeAiConversationId.value == conversationId) {
                startNewAiConversation()
            }
            showMessage("Conversation deleted.")
        }
    }

    fun retryLastAiAssistantPrompt() {
        val retryText = lastAiPrompt ?: return
        // Remove any trailing unanswered user turn before retrying
        val trimmed = _aiChatMessages.value.dropLastWhile { it.isUser || it.text.isBlank() }
        _aiChatMessages.value = trimmed
        sendAiAssistantPrompt(retryText)
    }

    fun sendAiAssistantPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank() || _aiChatLoading.value) return
        lastAiPrompt = clean
        val priorHistory = _aiChatMessages.value
        val userMsg = AiChatMessage(
            id = "u_${UUID.randomUUID()}",
            isUser = true,
            text = clean
        )
        val assistantMsgId = "a_${UUID.randomUUID()}"
        val assistantPlaceholder = AiChatMessage(
            id = assistantMsgId,
            isUser = false,
            text = "",
            isStreaming = true
        )
        _aiChatError.value = null
        _aiChatLoading.value = true
        _aiChatMessages.value = priorHistory + userMsg + assistantPlaceholder

        aiChatJob?.cancel()
        aiChatJob = viewModelScope.launch {
            try {
                aiAssistantRepo.streamReply(priorHistory, clean).collect { accumulated ->
                    _aiChatMessages.value = _aiChatMessages.value.map { msg ->
                        if (msg.id == assistantMsgId) msg.copy(text = accumulated, isStreaming = true)
                        else msg
                    }
                }
                val completedList = _aiChatMessages.value.map { msg ->
                    if (msg.id == assistantMsgId) msg.copy(isStreaming = false) else msg
                }
                _aiChatMessages.value = completedList
                // Persist completed conversation thread to Firestore (Spark-compatible)
                aiAssistantRepo.saveConversation(
                    userId = currentUserId,
                    conversationId = _activeAiConversationId.value,
                    messages = completedList
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Assistant streaming error", e)
                _aiChatMessages.value = _aiChatMessages.value.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                _aiChatError.value = e.localizedMessage ?: "CIRCLE AI Assistant request failed."
            } finally {
                _aiChatLoading.value = false
            }
        }
    }

    // -------------------------------------------------------------------------
    // AI ART STUDIO (FIREBASE AI LOGIC)
    // -------------------------------------------------------------------------

    fun selectAiModel(model: AiImageModel) { _selectedAiModel.value = model }
    fun selectAiSize(size: AiImageSize) { _selectedAiSize.value = size }
    fun selectAiAspectRatio(ratio: AiAspectRatio) { _selectedAiAspectRatio.value = ratio }
    fun resetAiImageState() { _imageGenState.value = ImageGenUiState.Idle }

    fun generateAiArtwork(prompt: String) {
        val model = _selectedAiModel.value
        val size = _selectedAiSize.value
        val ratio = _selectedAiAspectRatio.value
        viewModelScope.launch {
            _imageGenState.value = ImageGenUiState.Loading
            aiImageRepo.generateArtwork(prompt, model, size, ratio)
                .onSuccess { bmp ->
                    _imageGenState.value = ImageGenUiState.Success(
                        bitmap = bmp,
                        prompt = prompt.trim(),
                        modelLabel = model.displayName,
                        aspectRatio = ratio,
                        imageSize = size
                    )
                }
                .onFailure { err ->
                    _imageGenState.value = ImageGenUiState.Error(err.localizedMessage ?: "Image generation failed.")
                }
        }
    }

    fun publishAiArtworkToCommunity(
        communityId: String,
        communityName: String,
        caption: String,
        onPublished: () -> Unit
    ) {
        val current = _imageGenState.value as? ImageGenUiState.Success ?: return
        viewModelScope.launch {
            showMessage("Uploading artwork to CIRCLE Cloud...")
            val uploaded = CloudStorageUploader.uploadBitmap(
                bitmap = current.bitmap,
                folderPath = "communities/$communityId/ai_art",
                filePrefix = "circle_ai"
            ).getOrElse { err ->
                showMessage(err.localizedMessage ?: "Failed to upload artwork to cloud storage.")
                return@launch
            }
            publishPost(
                communityId = communityId,
                communityName = communityName,
                caption = caption.ifBlank { current.prompt },
                postType = "AI_ART",
                mediaData = uploaded.downloadUrl,
                mediaFileName = "circle_ai_${current.aspectRatio.label.replace(":", "x")}_${current.imageSize.label}.jpg",
                mediaSizeKb = uploaded.sizeKb,
                mediaAspectRatio = current.aspectRatio.label,
                onPublished = onPublished
            )
        }
    }

    fun publishAiArtworkToSocialFeed(
        audience: String,
        caption: String,
        onPublished: () -> Unit
    ) {
        val current = _imageGenState.value as? ImageGenUiState.Success ?: return
        viewModelScope.launch {
            showMessage("Uploading artwork to CIRCLE Cloud...")
            val uploaded = CloudStorageUploader.uploadBitmap(
                bitmap = current.bitmap,
                folderPath = "social/$currentUserId/ai_art",
                filePrefix = "circle_ai"
            ).getOrElse { err ->
                showMessage(err.localizedMessage ?: "Failed to upload artwork to cloud storage.")
                return@launch
            }
            publishSocialPost(
                caption = caption.ifBlank { current.prompt },
                postType = "AI_ART",
                audience = audience,
                mediaData = uploaded.downloadUrl,
                mediaFileName = "circle_ai_${current.aspectRatio.label.replace(":", "x")}_${current.imageSize.label}.jpg",
                mediaSizeKb = uploaded.sizeKb,
                onPublished = onPublished
            )
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        this.toUiStateRaw(label).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private fun <T> Flow<T>.toUiStateRaw(label: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val friendly = generateSequence(error) { it.cause }
                    .filterIsInstance<com.example.core.FriendlyFirestoreException>()
                    .firstOrNull()
                val root = unwrapAndRethrowIfPureCancel(error, label)
                val displayMessage = friendly?.userMessage
                    ?: if (root is FirebaseFirestoreException && root.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        "You do not have permission to view this content."
                    } else {
                        root.message ?: "Failed to load $label"
                    }
                emit(UiState.Error(displayMessage))
            }

    private fun unwrapAndRethrowIfPureCancel(error: Throwable, label: String): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Error observing $label", root)
        return root
    }

    companion object {
        fun provideFactory(currentUserId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), databaseId)
                CircleViewModel(
                    currentUserId = currentUserId,
                    userRepo = UserAndSocialRepository(db),
                    communityRepo = CommunityRepository(db),
                    socialRepo = SocialGraphAndFeedRepository(db),
                    superAdminRepo = SuperAdminRepository(db),
                    aiImageRepo = AiImageRepository(),
                    aiAssistantRepo = AiAssistantRepository(db)
                )
            }
        }
    }
}
