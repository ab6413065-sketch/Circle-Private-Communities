package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

val CommunityCategories = listOf(
    "Family & Friends",
    "Architecture & Design",
    "Study & Research",
    "Founders & Teams",
    "Photography & Art",
    "Wellness & Sports",
    "Book Club",
    "Neighborhood",
    "Gaming & Tech",
    "Music & Film"
)

val CoverPresets = listOf("CLASSIC", "NAVY", "EMERALD", "ESPRESSO")

val ProfileThemes = listOf("OBSIDIAN_GLASS", "MIDNIGHT_AURORA", "CHAMPAGNE_NOIR", "EMERALD_SILK", "ROSE_VELVET")
val ProfileFrames = listOf("NONE", "GOLD_RING", "AURORA_HALO", "ROYAL_CREST")
val ProfileBadges = listOf("MEMBER", "CREATOR", "FOUNDER", "VERIFIED")

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val aboutText: String = "",
    val interests: List<String> = emptyList(),
    val avatarData: String? = null,
    val coverData: String? = null,
    val profileTheme: String = "OBSIDIAN_GLASS",
    val profileFrame: String = "NONE",
    val profileBadge: String = "MEMBER",
    val featuredPostId: String? = null,
    val featuredVideoId: String? = null,
    val status: String = "ACTIVE", // ACTIVE, SUSPENDED, BANNED
    val deactivated: Boolean = false,
    val accountPrivate: Boolean = false,
    val online: Boolean = true,
    val showOnlineStatus: Boolean = true,
    val showLastSeen: Boolean = true,
    val showReadReceipts: Boolean = true,
    val lastSeenAt: Timestamp? = null,
    val lastActiveAt: Timestamp? = null,
    val whoCanFriendRequest: String = "EVERYONE", // EVERYONE, FRIENDS_OF_FRIENDS, NOBODY
    val whoCanFollow: String = "EVERYONE", // EVERYONE, APPROVAL
    val whoCanSeeFriends: String = "EVERYONE", // EVERYONE, FRIENDS, ONLY_ME
    val whoCanMessage: String = "EVERYONE", // EVERYONE, FRIENDS
    val whoCanReplyToStories: String = "EVERYONE", // EVERYONE, FRIENDS, OFF
    val notifyMessages: Boolean = true,
    val notifyPosts: Boolean = true,
    val notifyLikes: Boolean = true,
    val notifyComments: Boolean = true,
    val notifyFriendRequests: Boolean = true,
    val notifyInvites: Boolean = true,
    val notifyAnnouncements: Boolean = true,
    val notifyMentions: Boolean = true,
    val pushEnabled: Boolean = true,
    val fcmToken: String? = null,
    val friendsCount: Long = 0L,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    val videosCount: Long = 0L,
    val warningCount: Long = 0L,
    val moderationReason: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

const val PRESENCE_STALE_WINDOW_MS = 120_000L

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarData: String? = null,
    val profileFrame: String = "NONE",
    val profileBadge: String = "MEMBER",
    val accountPrivate: Boolean = false,
    val online: Boolean = false,
    val showOnlineStatus: Boolean = true,
    val showLastSeen: Boolean = true,
    val lastSeenAt: Timestamp? = null,
    val lastActiveAt: Timestamp? = null,
    val whoCanMessage: String = "EVERYONE",
    val whoCanFollow: String = "EVERYONE",
    val whoCanReplyToStories: String = "EVERYONE",
    val followersCount: Long = 0L,
    val friendsCount: Long = 0L,
    val updatedAt: Timestamp? = null
) {
    fun isEffectivelyOnline(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!online || !showOnlineStatus) return false
        val refMs = (lastActiveAt ?: updatedAt)?.toDate()?.time ?: return false
        val ageMs = nowMs - refMs
        return ageMs in -30_000L..PRESENCE_STALE_WINDOW_MS
    }

    fun presenceSubtitle(nowMs: Long = System.currentTimeMillis()): String {
        if (isEffectivelyOnline(nowMs)) return "Online"
        if (!showLastSeen) return "Offline"
        val refMs = (lastSeenAt ?: lastActiveAt ?: updatedAt)?.toDate()?.time ?: return "Offline"
        val diffSec = ((nowMs - refMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "Last seen just now"
            diffSec < 3600L -> "Last seen ${diffSec / 60L}m ago"
            diffSec < 86_400L -> "Last seen ${diffSec / 3600L}h ago"
            diffSec < 604_800L -> "Last seen ${diffSec / 86_400L}d ago"
            else -> "Last seen recently"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val fromUsername: String = "",
    val fromAvatarData: String? = null,
    val toUid: String = "",
    val toName: String = "",
    val status: String = "PENDING", // PENDING, ACCEPTED, REJECTED, CANCELLED
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendRecord(
    @DocumentId val id: String = "",
    val friendUid: String = "",
    val displayName: String = "",
    val username: String = "",
    val avatarData: String? = null,
    val since: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val avatarData: String? = null,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val fromUsername: String = "",
    val fromAvatarData: String? = null,
    val toUid: String = "",
    val toName: String = "",
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloseFriendRecord(
    @DocumentId val id: String = "",
    val friendUid: String = "",
    val displayName: String = "",
    val username: String = "",
    val avatarData: String? = null,
    val addedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SocialPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatarData: String? = null,
    val caption: String = "",
    val postType: String = "TEXT", // TEXT, PHOTO, VIDEO, SHORT_VIDEO, FILE, POLL, SHARED, AI_ART
    val audience: String = "PUBLIC", // PUBLIC, FRIENDS, PRIVATE
    val mediaData: String? = null,
    val videoUrl: String? = null,
    val videoDurationSec: Long = 0L,
    val fileUrl: String? = null,
    val mediaFileName: String? = null,
    val mediaSizeKb: Long = 0L,
    val tags: List<String> = emptyList(),
    val location: String? = null,
    val commentsEnabled: Boolean = true,
    val pollQuestion: String? = null,
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, Long> = emptyMap(),
    val pollExpiresAt: Timestamp? = null,
    val sharedFromAuthor: String? = null,
    val likedByUids: List<String> = emptyList(),
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val shareCount: Long = 0L,
    val viewCount: Long = 0L,
    val edited: Boolean = false,
    val musicTrackId: String? = null,
    val musicTitle: String? = null,
    val musicArtist: String? = null,
    val musicStartSec: Int = 0,
    val musicClipDurationSec: Int = 30,
    val clientUploadId: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoryItem(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatarData: String? = null,
    val mediaData: String? = null,
    val videoUrl: String? = null,
    val mediaType: String = "PHOTO", // PHOTO, VIDEO
    val caption: String = "",
    val audience: String = "PUBLIC", // PUBLIC, FRIENDS, CLOSE_FRIENDS
    val allowedViewerUids: List<String> = emptyList(),
    val viewerUids: List<String> = emptyList(),
    val viewerNames: Map<String, String> = emptyMap(),
    val reactions: Map<String, String> = emptyMap(),
    val reactionNames: Map<String, String> = emptyMap(),
    val musicTrackId: String? = null,
    val musicTitle: String? = null,
    val musicArtist: String? = null,
    val musicStartSec: Int = 0,
    val musicClipDurationSec: Int = 15,
    val clientUploadId: String? = null,
    val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null
)

fun StoryItem.isActiveAt(nowSec: Long = System.currentTimeMillis() / 1000L): Boolean {
    val expirySec = expiresAt?.seconds ?: ((createdAt?.seconds ?: nowSec) + 86_400L)
    return expirySec > nowSec
}

data class UserStoryGroup(
    val authorId: String,
    val authorName: String,
    val authorAvatarData: String? = null,
    val stories: List<StoryItem> = emptyList(),
    val hasUnseen: Boolean = false,
    val latestCreatedAtSec: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class SavedCollection(
    @DocumentId val id: String = "",
    val name: String = "",
    val itemCount: Long = 0L,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostDraft(
    @DocumentId val id: String = "",
    val postType: String = "TEXT",
    val audience: String = "PUBLIC",
    val caption: String = "",
    val tagsText: String = "",
    val location: String = "",
    val communityId: String? = null,
    val pollQuestion: String = "",
    val pollOptions: List<String> = emptyList(),
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserMembership(
    @DocumentId val id: String = "",
    val communityId: String = "",
    val communityName: String = "",
    val category: String = "",
    val coverPreset: String = "CLASSIC",
    val visibility: String = "PRIVATE", // PRIVATE, PUBLIC
    val role: String = "MEMBER", // OWNER, ADMIN, CO_ADMIN, MODERATOR, MEMBER
    val joinedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Community(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val coAdminId: String? = null,
    val name: String = "",
    val description: String = "",
    val category: String = "Family & Friends",
    val rulesText: String = "",
    val coverPreset: String = "CLASSIC",
    val coverData: String? = null,
    val visibility: String = "PRIVATE", // PRIVATE, PUBLIC
    val joinApprovalRequired: Boolean = false,
    val adminOnlyMode: Boolean = false, // false = All members can chat/post; true = Admins/Owner only
    val allowMembersToAddMembers: Boolean = true, // Public communities allow members to add friends unless restricted by admin
    val status: String = "ACTIVE", // ACTIVE, SUSPENDED
    val memberCount: Long = 1L,
    val postCount: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityJoinRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val avatarData: String? = null,
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunitySecret(
    @DocumentId val id: String = "",
    val inviteCode: String = "",
    val inviteKeyHash: String = "",
    val inviteRevoked: Boolean = false,
    val passcode: String = "",
    val passcodeKeyHash: String = "",
    val maxUses: Long = 0L,
    val expiresAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AccessKeyRecord(
    @DocumentId val id: String = "",
    val keyHash: String = "",
    val communityId: String = "",
    val communityName: String = "",
    val category: String = "",
    val coverPreset: String = "CLASSIC",
    val ownerId: String = "",
    val keyType: String = "INVITE", // INVITE or PASSCODE
    val active: Boolean = true,
    val maxUses: Long = 0L,
    val usedCount: Long = 0L,
    val expiresAt: Timestamp? = null,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarData: String? = null,
    val role: String = "MEMBER", // OWNER, ADMIN, CO_ADMIN, MODERATOR, MEMBER
    val muted: Boolean = false, // Per-member chat/post restriction controlled by Owner/Co-Admin
    val joinedViaKeyHash: String? = null,
    val joinedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityPost(
    @DocumentId val id: String = "",
    val communityId: String = "",
    val communityName: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatarData: String? = null,
    val caption: String = "",
    val postType: String = "TEXT", // TEXT, PHOTO, VIDEO, FILE, POLL, ANNOUNCEMENT, AI_ART
    val mediaData: String? = null,
    val videoUrl: String? = null,
    val videoDurationSec: Long = 0L,
    val fileUrl: String? = null,
    val mediaFileName: String? = null,
    val mediaSizeKb: Long = 0L,
    val mediaAspectRatio: String? = null,
    val tags: List<String> = emptyList(),
    val location: String? = null,
    val commentsEnabled: Boolean = true,
    val pollQuestion: String? = null,
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, Long> = emptyMap(),
    val pollExpiresAt: Timestamp? = null,
    val pinned: Boolean = false,
    val edited: Boolean = false,
    val likedByUids: List<String> = emptyList(),
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    val replyToCommentId: String? = null,
    val replyToAuthorName: String? = null,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityMessage(
    @DocumentId val id: String = "",
    val communityId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val mediaData: String? = null,
    val videoUrl: String? = null,
    val fileUrl: String? = null,
    val fileName: String? = null,
    val fileSizeKb: Long = 0L,
    val messageType: String = "TEXT", // TEXT, IMAGE, VIDEO, FILE, ANNOUNCEMENT
    val replyToId: String? = null,
    val replyToSnippet: String? = null,
    val reaction: String? = null,
    val edited: Boolean = false,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivateChat(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    @get:com.google.firebase.firestore.PropertyName("isGroup")
    @com.google.firebase.firestore.PropertyName("isGroup")
    val isGroup: Boolean = false,
    val groupName: String? = null,
    @get:com.google.firebase.firestore.PropertyName("isRequest")
    @com.google.firebase.firestore.PropertyName("isRequest")
    val isRequest: Boolean = false,
    val acceptedByUids: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val typingUid: String? = null,
    val typingUpdatedAt: Timestamp? = null,
    val deliveredByUids: List<String> = emptyList(),
    val readByUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivateMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val mediaData: String? = null,
    val videoUrl: String? = null,
    val fileUrl: String? = null,
    val fileName: String? = null,
    val fileSizeKb: Long = 0L,
    val messageType: String = "TEXT", // TEXT, IMAGE, VIDEO, FILE, SHARED_POST, VOICE_NOTE, STORY_REPLY
    val replyToId: String? = null,
    val replyToSnippet: String? = null,
    val reaction: String? = null,
    val deliveredToUids: List<String> = emptyList(),
    val seenByUids: List<String> = emptyList(),
    val edited: Boolean = false,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedPost(
    @DocumentId val id: String = "",
    val postId: String = "",
    val communityId: String = "", // blank for socialPosts
    val communityName: String = "",
    val postType: String = "TEXT",
    val collectionId: String? = null,
    val authorName: String = "",
    val caption: String = "",
    val savedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val blockedUid: String = "",
    val blockedUsername: String = "",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderUsername: String = "",
    val senderAvatarData: String? = null,
    val type: String = "INFO", // FRIEND_REQUEST, FRIEND_ACCEPTED, LIKE, COMMENT, REPLY, STORY_REACTION, STORY_REPLY, MENTION, MESSAGE, COMMUNITY_MESSAGE, INVITE, ANNOUNCEMENT, FOLLOW, SHARE
    val title: String = "",
    val body: String = "",
    val targetId: String? = null,
    val secondaryTargetId: String? = null,
    val read: Boolean = false,
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafetyReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val targetType: String = "POST", // POST, VIDEO, MESSAGE, USER, COMMUNITY
    val targetId: String = "",
    val communityId: String? = null,
    val targetSummary: String = "",
    val reason: String = "",
    val status: String = "PENDING", // PENDING, RESOLVED, DISMISSED
    val resolutionNote: String? = null,
    val appealText: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GlobalAnnouncement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "NOTICE", // NOTICE, UPDATE, MAINTENANCE
    val active: Boolean = true,
    val authorName: String = "ABU HURAIRA KHAN",
    val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "global",
    val registrationsEnabled: Boolean = true,
    val communityCreationEnabled: Boolean = true,
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val maxCommunitiesPerUser: Long = 10L,
    val maxUploadSizeKb: Long = 300L,
    val rateLimitPostsPerHour: Long = 30L,
    val latestVersionCode: Long = 1L,
    val latestVersionName: String = "1.0.0",
    val minSupportedVersionCode: Long = 1L,
    val updateDownloadUrl: String = "",
    val updateReleaseNotes: String = "",
    val forceUpdate: Boolean = false,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminName: String = "",
    val adminRole: String = "SUPER_ADMIN",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val reason: String = "",
    val result: String = "SUCCESS",
    val createdAt: Timestamp? = null
)

object AdminRoleType {
    const val SUPER_ADMIN = "SUPER_ADMIN"
    const val CO_SUPER_ADMIN = "CO_SUPER_ADMIN"
    const val APP_CONTROLLER = "APP_CONTROLLER"
}

@Keep
@IgnoreExtraProperties
data class AdminRoleAssignment(
    @DocumentId val id: String = "",
    val targetUid: String = "",
    val targetDisplayName: String = "",
    val targetUsername: String = "",
    val targetEmail: String = "",
    val role: String = AdminRoleType.APP_CONTROLLER, // CO_SUPER_ADMIN or APP_CONTROLLER
    val active: Boolean = true,
    val assignedByUid: String = "",
    val assignedByName: String = "",
    val viewReports: Boolean = true,
    val reviewReports: Boolean = true,
    val moderatePosts: Boolean = false,
    val moderateComments: Boolean = false,
    val manageCommunities: Boolean = false,
    val reviewReportedUsers: Boolean = false,
    val issueWarnings: Boolean = false,
    val suspendUsers: Boolean = false,
    val reviewModerationActivity: Boolean = false,
    val manageAnnouncements: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun hasAnyPermission(): Boolean =
        viewReports || reviewReports || moderatePosts || moderateComments ||
            manageCommunities || reviewReportedUsers || issueWarnings ||
            suspendUsers || reviewModerationActivity || manageAnnouncements

    fun enabledPermissionLabels(): List<String> = buildList {
        if (viewReports) add("View Reports")
        if (reviewReports) add("Review Reports")
        if (moderatePosts) add("Moderate Posts")
        if (moderateComments) add("Moderate Comments")
        if (manageCommunities) add("Manage Communities")
        if (reviewReportedUsers) add("Review Reported Users")
        if (issueWarnings) add("Issue Warnings")
        if (suspendUsers) add("Suspend Users")
        if (reviewModerationActivity) add("Moderation Activity")
        if (manageAnnouncements) add("Manage Announcements")
    }
}

sealed interface AdminAccessLevel {
    data object None : AdminAccessLevel
    data object OwnerSuperAdmin : AdminAccessLevel
    data class CoSuperAdmin(val assignment: AdminRoleAssignment) : AdminAccessLevel
    data class AppController(val assignment: AdminRoleAssignment) : AdminAccessLevel
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class AiConversationSummary(
    val id: String,
    val title: String,
    val preview: String,
    val messages: List<AiChatMessage> = emptyList(),
    val updatedAt: Timestamp? = null
)

// AI Studio Enums
enum class AiImageModel(val modelId: String, val displayName: String, val subtitle: String) {
    STUDIO_PRO("gemini-3-pro-image-preview", "Studio Pro", "gemini-3-pro-image-preview"),
    FAST_STANDARD("gemini-nano-banana-2.1", "Fast Studio", "gemini-nano-banana-2.1")
}

enum class AiImageSize(val label: String) {
    SIZE_1K("1K"),
    SIZE_2K("2K"),
    SIZE_4K("4K")
}

enum class AiAspectRatio(val label: String) {
    RATIO_1_1("1:1"),
    RATIO_2_3("2:3"),
    RATIO_3_2("3:2"),
    RATIO_3_4("3:4"),
    RATIO_4_3("4:3"),
    RATIO_9_16("9:16"),
    RATIO_16_9("16:9"),
    RATIO_21_9("21:9")
}

// Unified Feed Wrapper (merges SocialPosts and CommunityPosts cleanly for Home)
data class UnifiedFeedItem(
    val id: String,
    val source: String, // "SOCIAL" or "COMMUNITY"
    val communityId: String? = null,
    val communityName: String? = null,
    val audience: String = "PUBLIC",
    val authorId: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatarData: String? = null,
    val caption: String = "",
    val postType: String = "TEXT",
    val mediaData: String? = null,
    val videoUrl: String? = null,
    val videoDurationSec: Long = 0L,
    val fileUrl: String? = null,
    val mediaFileName: String? = null,
    val mediaSizeKb: Long = 0L,
    val tags: List<String> = emptyList(),
    val location: String? = null,
    val commentsEnabled: Boolean = true,
    val pollQuestion: String? = null,
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, Long> = emptyMap(),
    val pollExpiresAt: Timestamp? = null,
    val pinned: Boolean = false,
    val edited: Boolean = false,
    val likedByUids: List<String> = emptyList(),
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    val shareCount: Long = 0L,
    val viewCount: Long = 0L,
    val musicTrackId: String? = null,
    val musicTitle: String? = null,
    val musicArtist: String? = null,
    val musicStartSec: Int = 0,
    val musicClipDurationSec: Int = 30,
    val createdAt: Timestamp? = null,
    val socialPost: SocialPost? = null,
    val communityPost: CommunityPost? = null
)

fun SocialPost.toUnified(): UnifiedFeedItem = UnifiedFeedItem(
    id = "social_$id",
    source = "SOCIAL",
    audience = audience,
    authorId = authorId,
    authorName = authorName,
    authorUsername = authorUsername,
    authorAvatarData = authorAvatarData,
    caption = caption,
    postType = postType,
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
    pollVotes = pollVotes,
    pollExpiresAt = pollExpiresAt,
    edited = edited,
    likedByUids = likedByUids,
    likeCount = likeCount,
    commentCount = commentCount,
    shareCount = shareCount,
    viewCount = viewCount,
    musicTrackId = musicTrackId,
    musicTitle = musicTitle,
    musicArtist = musicArtist,
    musicStartSec = musicStartSec,
    musicClipDurationSec = musicClipDurationSec,
    createdAt = createdAt,
    socialPost = this
)

fun CommunityPost.toUnified(): UnifiedFeedItem = UnifiedFeedItem(
    id = "comm_${communityId}_$id",
    source = "COMMUNITY",
    communityId = communityId,
    communityName = communityName,
    audience = "COMMUNITY",
    authorId = authorId,
    authorName = authorName,
    authorUsername = authorUsername,
    authorAvatarData = authorAvatarData,
    caption = caption,
    postType = postType,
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
    pollVotes = pollVotes,
    pollExpiresAt = pollExpiresAt,
    pinned = pinned,
    edited = edited,
    likedByUids = likedByUids,
    likeCount = likeCount,
    commentCount = commentCount,
    createdAt = createdAt,
    communityPost = this
)
