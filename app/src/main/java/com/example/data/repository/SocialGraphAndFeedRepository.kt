package com.example.data.repository

import android.util.Log
import com.example.core.CloudStorageUploader
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.CloseFriendRecord
import com.example.data.model.FollowRecord
import com.example.data.model.FollowRequest
import com.example.data.model.FriendRecord
import com.example.data.model.FriendRequest
import com.example.data.model.PostComment
import com.example.data.model.PostDraft
import com.example.data.model.PublicProfile
import com.example.data.model.SavedCollection
import com.example.data.model.SocialPost
import com.example.data.model.StoryItem
import com.example.data.model.UserProfile
import com.example.data.model.isActiveAt
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.concurrent.ConcurrentHashMap

class SocialGraphAndFeedRepository(private val db: FirebaseFirestore) {

    private fun requireUid(): String =
        Firebase.auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    // -------------------------------------------------------------------------
    // SOCIAL POSTS, SHORT VIDEOS & POLLS
    // -------------------------------------------------------------------------

    fun observePublicSocialPosts(): Flow<List<SocialPost>> = callbackFlow {
        val reg = db.collection("socialPosts")
            .whereEqualTo("audience", "PUBLIC")
            .limit(80)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "socialPosts/public"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(SocialPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeMySocialPosts(uid: String): Flow<List<SocialPost>> = callbackFlow {
        val reg = db.collection("socialPosts")
            .whereEqualTo("authorId", uid)
            .limit(60)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "socialPosts/mine"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(SocialPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun fetchFriendsSocialPosts(friendUids: List<String>): Result<List<SocialPost>> = runCatching {
        if (friendUids.isEmpty()) return@runCatching emptyList()
        val combined = mutableListOf<SocialPost>()
        for (fUid in friendUids.take(20)) {
            runCatching {
                val snap = db.collection("socialPosts")
                    .whereEqualTo("authorId", fUid)
                    .whereEqualTo("audience", "FRIENDS")
                    .limit(15)
                    .get().await()
                combined.addAll(
                    snap.documents.mapNotNull {
                        it.toObject(SocialPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                )
            }
        }
        combined.sortedByDescending { it.createdAt?.seconds ?: 0L }
    }

    fun observeSocialPostComments(postId: String): Flow<List<PostComment>> = callbackFlow {
        val reg = db.collection("socialPosts").document(postId).collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "socialPosts/$postId/comments"))
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull {
                    it.toObject(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createSocialPost(
        profile: UserProfile,
        caption: String,
        postType: String,
        audience: String,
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
        musicTrackId: String? = null,
        musicTitle: String? = null,
        musicArtist: String? = null,
        musicStartSec: Int = 0,
        musicClipDurationSec: Int = 30
    ): Result<String> = runCatching {
        val uid = requireUid()
        val safeVideoUrl = CloudStorageUploader.sanitizeCloudUrlOrNull(videoUrl)
        val safeFileUrl = CloudStorageUploader.sanitizeCloudUrlOrNull(fileUrl)
        if ((postType == "VIDEO" || postType == "SHORT_VIDEO") && safeVideoUrl == null) {
            throw IllegalArgumentException("Video must be uploaded to cloud storage (HTTPS URL) before publishing.")
        }
        val postRef = db.collection("socialPosts").document()
        val pollExpiresAt = pollExpiresInHours?.takeIf { it > 0 }?.let { hrs ->
            Timestamp(Date(System.currentTimeMillis() + hrs * 3_600_000L))
        }
        val isVideo = postType == "VIDEO" || postType == "SHORT_VIDEO"
        val cleanTags = tags.map { it.trim().removePrefix("#").take(28) }.filter { it.isNotBlank() }.distinct().take(10)

        val batch = db.batch()
        batch.set(
            postRef,
            hashMapOf(
                "authorId" to uid,
                "authorName" to profile.displayName,
                "authorUsername" to profile.username,
                "authorAvatarData" to profile.avatarData,
                "caption" to caption.trim().take(2500),
                "postType" to postType,
                "audience" to audience,
                "mediaData" to mediaData,
                "videoUrl" to safeVideoUrl,
                "videoDurationSec" to videoDurationSec,
                "fileUrl" to safeFileUrl,
                "mediaFileName" to mediaFileName,
                "mediaSizeKb" to mediaSizeKb,
                "tags" to cleanTags,
                "location" to location?.trim()?.take(80)?.takeIf { it.isNotBlank() },
                "commentsEnabled" to commentsEnabled,
                "pollQuestion" to pollQuestion?.trim()?.take(240)?.takeIf { it.isNotBlank() },
                "pollOptions" to pollOptions.map { it.trim().take(100) }.filter { it.isNotBlank() }.take(6),
                "pollVotes" to emptyMap<String, Long>(),
                "pollExpiresAt" to pollExpiresAt,
                "sharedFromAuthor" to sharedFromAuthor,
                "likedByUids" to emptyList<String>(),
                "likeCount" to 0L,
                "commentCount" to 0L,
                "shareCount" to 0L,
                "viewCount" to 0L,
                "edited" to false,
                "musicTrackId" to musicTrackId,
                "musicTitle" to musicTitle,
                "musicArtist" to musicArtist,
                "musicStartSec" to musicStartSec,
                "musicClipDurationSec" to musicClipDurationSec,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val userCounters = mutableMapOf<String, Any>(
            "postsCount" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isVideo) {
            userCounters["videosCount"] = FieldValue.increment(1L)
        }
        batch.update(db.collection("users").document(uid), userCounters)
        batch.commit().await()
        postRef.id
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.CREATE, "socialPosts")
    }

    suspend fun editSocialPost(postId: String, newCaption: String, commentsEnabled: Boolean): Result<Unit> = runCatching {
        db.collection("socialPosts").document(postId).update(
            mapOf(
                "caption" to newCaption.trim().take(2500),
                "commentsEnabled" to commentsEnabled,
                "edited" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.UPDATE, "socialPosts/$postId")
    }

    suspend fun deleteSocialPost(post: SocialPost): Result<Unit> = runCatching {
        val uid = requireUid()
        val batch = db.batch()
        batch.delete(db.collection("socialPosts").document(post.id))
        if (post.authorId == uid) {
            val counters = mutableMapOf<String, Any>(
                "postsCount" to FieldValue.increment(-1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (post.postType == "VIDEO" || post.postType == "SHORT_VIDEO") {
                counters["videosCount"] = FieldValue.increment(-1L)
            }
            batch.update(db.collection("users").document(uid), counters)
        }
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.DELETE, "socialPosts/${post.id}")
    }

    suspend fun toggleSocialPostLike(post: SocialPost): Result<Unit> = runCatching {
        val uid = requireUid()
        val currentlyLiked = post.likedByUids.contains(uid)
        val updatedList = if (currentlyLiked) post.likedByUids - uid else (post.likedByUids + uid).distinct()
        db.collection("socialPosts").document(post.id).update(
            mapOf(
                "likedByUids" to updatedList,
                "likeCount" to updatedList.size.toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    /**
     * Idempotent like used by Instagram-style double-tap.
     * Returns true if a new like was added, false if the user had already liked the post.
     */
    suspend fun ensureSocialPostLiked(post: SocialPost): Result<Boolean> = runCatching {
        val uid = requireUid()
        if (post.likedByUids.contains(uid)) return@runCatching false
        val postRef = db.collection("socialPosts").document(post.id)
        db.runTransaction { tx ->
            val snap = tx.get(postRef)
            val currentLikes = (snap.get("likedByUids") as? List<*>)
                ?.filterIsInstance<String>()
                ?: post.likedByUids
            if (currentLikes.contains(uid)) {
                false
            } else {
                val updated = (currentLikes + uid).distinct()
                tx.update(
                    postRef,
                    mapOf(
                        "likedByUids" to updated,
                        "likeCount" to updated.size.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                true
            }
        }.await()
    }

    suspend fun voteSocialPoll(post: SocialPost, optionIndex: Int): Result<Unit> = runCatching {
        val uid = requireUid()
        val updatedVotes = post.pollVotes.toMutableMap()
        updatedVotes[uid] = optionIndex.toLong()
        db.collection("socialPosts").document(post.id).update(
            mapOf(
                "pollVotes" to updatedVotes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun incrementSocialPostView(postId: String) {
        runCatching {
            db.collection("socialPosts").document(postId)
                .update("viewCount", FieldValue.increment(1L)).await()
        }
    }

    suspend fun incrementSocialPostShare(postId: String) {
        runCatching {
            db.collection("socialPosts").document(postId)
                .update("shareCount", FieldValue.increment(1L)).await()
        }
    }

    suspend fun addSocialPostComment(
        postId: String,
        authorName: String,
        text: String,
        replyToCommentId: String? = null,
        replyToAuthorName: String? = null
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val postRef = db.collection("socialPosts").document(postId)
        val commentRef = postRef.collection("comments").document()
        val batch = db.batch()
        batch.set(
            commentRef,
            hashMapOf(
                "postId" to postId,
                "authorId" to uid,
                "authorName" to authorName,
                "text" to text.trim().take(1000),
                "replyToCommentId" to replyToCommentId,
                "replyToAuthorName" to replyToAuthorName,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(postRef, mapOf("commentCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
        batch.commit().await()
    }

    // -------------------------------------------------------------------------
    // 24-HOUR STORIES
    // -------------------------------------------------------------------------

    fun observePublicStories(): Flow<List<StoryItem>> = callbackFlow {
        val reg = db.collection("stories")
            .whereEqualTo("audience", "PUBLIC")
            .limit(120)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "stories/public"))
                    return@addSnapshotListener
                }
                val nowSec = System.currentTimeMillis() / 1000L
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(StoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .filter { it.isActiveAt(nowSec) }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeMyStories(uid: String): Flow<List<StoryItem>> = callbackFlow {
        val reg = db.collection("stories")
            .whereEqualTo("authorId", uid)
            .limit(30)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "stories/mine"))
                    return@addSnapshotListener
                }
                val nowSec = System.currentTimeMillis() / 1000L
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(StoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .filter { it.isActiveAt(nowSec) }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    /**
     * Real-time observer for active stories authored by the current user's mutual friends
     * (both FRIENDS-only and PUBLIC audiences) and followed creators (PUBLIC audience).
     * Each per-author query matches firestore.rules predicates 1:1 without requiring
     * undeployed composite indexes.
     */
    fun observeFriendsAndFollowingStories(
        friendUids: List<String>,
        followingUids: List<String>
    ): Flow<List<StoryItem>> = callbackFlow {
        val distinctFriends = friendUids.filter { it.isNotBlank() }.distinct().take(40)
        val friendSet = distinctFriends.toSet()
        val distinctFollowingOnly = followingUids
            .filter { it.isNotBlank() && !friendSet.contains(it) }
            .distinct()
            .take(30)

        trySend(emptyList())
        if (distinctFriends.isEmpty() && distinctFollowingOnly.isEmpty()) {
            awaitClose { }
            return@callbackFlow
        }

        val buckets = ConcurrentHashMap<String, List<StoryItem>>()
        val registrations = mutableListOf<ListenerRegistration>()

        fun emitCombined() {
            val nowSec = System.currentTimeMillis() / 1000L
            val merged = buckets.values
                .flatten()
                .distinctBy { it.id }
                .filter { it.isActiveAt(nowSec) }
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
            trySend(merged)
        }

        fun attachStoryQuery(bucketKey: String, authorUid: String, audience: String) {
            val reg = db.collection("stories")
                .whereEqualTo("authorId", authorUid)
                .whereEqualTo("audience", audience)
                .limit(20)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w("CircleStories", "Story listener [$bucketKey] skipped: ${err.message}")
                        buckets.remove(bucketKey)
                        emitCombined()
                        return@addSnapshotListener
                    }
                    val nowSec = System.currentTimeMillis() / 1000L
                    val items = (snap?.documents?.mapNotNull {
                        it.toObject(StoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } ?: emptyList()).filter { it.isActiveAt(nowSec) }
                    buckets[bucketKey] = items
                    emitCombined()
                }
            registrations.add(reg)
        }

        distinctFriends.forEach { friendUid ->
            attachStoryQuery("fr_friends_$friendUid", friendUid, "FRIENDS")
            attachStoryQuery("fr_public_$friendUid", friendUid, "PUBLIC")
        }
        distinctFollowingOnly.forEach { followUid ->
            attachStoryQuery("fl_public_$followUid", followUid, "PUBLIC")
        }

        // Also observe CLOSE_FRIENDS stories explicitly shared with the signed-in user
        val myUid = Firebase.auth.currentUser?.uid
        if (!myUid.isNullOrBlank()) {
            val cfReg = db.collection("stories")
                .whereArrayContains("allowedViewerUids", myUid)
                .limit(30)
                .addSnapshotListener { snap, err ->
                    if (err != null) {
                        Log.w("CircleStories", "Close friends story listener skipped: ${err.message}")
                        buckets.remove("close_friends_shared")
                        emitCombined()
                        return@addSnapshotListener
                    }
                    val nowSec = System.currentTimeMillis() / 1000L
                    val items = (snap?.documents?.mapNotNull {
                        it.toObject(StoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } ?: emptyList()).filter { it.isActiveAt(nowSec) }
                    buckets["close_friends_shared"] = items
                    emitCombined()
                }
            registrations.add(cfReg)
        }

        awaitClose {
            registrations.forEach { runCatching { it.remove() } }
        }
    }

    suspend fun createStory(
        profile: UserProfile,
        mediaData: String?,
        videoUrl: String?,
        mediaType: String,
        caption: String,
        audience: String,
        allowedViewerUids: List<String> = emptyList(),
        musicTrackId: String? = null,
        musicTitle: String? = null,
        musicArtist: String? = null,
        musicStartSec: Int = 0,
        musicClipDurationSec: Int = 15
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val safeVideoUrl = CloudStorageUploader.sanitizeCloudUrlOrNull(videoUrl)
        if (mediaType == "VIDEO" && safeVideoUrl == null) {
            throw IllegalArgumentException("Story video must be uploaded to cloud storage before sharing.")
        }
        val normalizedAudience = when (audience.uppercase()) {
            "FRIENDS" -> "FRIENDS"
            "CLOSE_FRIENDS" -> "CLOSE_FRIENDS"
            else -> "PUBLIC"
        }
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + 86_400_000L))
        db.collection("stories").add(
            hashMapOf(
                "authorId" to uid,
                "authorName" to profile.displayName.ifBlank { "Circle Member" },
                "authorAvatarData" to profile.avatarData,
                "mediaData" to mediaData,
                "videoUrl" to safeVideoUrl,
                "mediaType" to mediaType,
                "caption" to caption.trim().take(280),
                "audience" to normalizedAudience,
                "allowedViewerUids" to if (normalizedAudience == "CLOSE_FRIENDS") allowedViewerUids.distinct() else emptyList<String>(),
                "viewerUids" to emptyList<String>(),
                "viewerNames" to emptyMap<String, String>(),
                "reactions" to emptyMap<String, String>(),
                "reactionNames" to emptyMap<String, String>(),
                "musicTrackId" to musicTrackId,
                "musicTitle" to musicTitle,
                "musicArtist" to musicArtist,
                "musicStartSec" to musicStartSec,
                "musicClipDurationSec" to musicClipDurationSec,
                "createdAt" to FieldValue.serverTimestamp(),
                "expiresAt" to expiresAt
            )
        ).await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.CREATE, "stories")
    }

    suspend fun markStoryViewed(story: StoryItem, viewerName: String = "Circle Member") {
        val uid = Firebase.auth.currentUser?.uid ?: return
        if (story.id.isBlank() || story.authorId == uid || story.viewerUids.contains(uid)) return
        runCatching {
            val cleanName = viewerName.trim().take(60).ifBlank { "Circle Member" }
            db.collection("stories")
                .document(story.id)
                .update(
                    mapOf(
                        "viewerUids" to FieldValue.arrayUnion(uid),
                        "viewerNames.$uid" to cleanName
                    )
                )
                .await()
        }
    }

    /**
     * Atomically toggles, changes, or removes the current user's emoji reaction on [story].
     * Tapping the same emoji again removes the reaction (returns `null`).
     * Tapping a different emoji replaces the user's reaction cleanly without overwriting other users.
     */
    suspend fun reactToStory(
        story: StoryItem,
        emoji: String,
        reactorName: String = "Circle Member"
    ): Result<String?> = runCatching {
        val uid = requireUid()
        val cleanName = reactorName.trim().take(60).ifBlank { "Circle Member" }
        val ref = db.collection("stories").document(story.id)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val existingReactions = (snap.get("reactions") as? Map<*, *>)
                ?.entries
                ?.mapNotNull { (k, v) ->
                    val ks = k as? String
                    val vs = v as? String
                    if (ks != null && vs != null) ks to vs else null
                }
                ?.toMap()
                ?.toMutableMap()
                ?: story.reactions.toMutableMap()
            val existingNames = (snap.get("reactionNames") as? Map<*, *>)
                ?.entries
                ?.mapNotNull { (k, v) ->
                    val ks = k as? String
                    val vs = v as? String
                    if (ks != null && vs != null) ks to vs else null
                }
                ?.toMap()
                ?.toMutableMap()
                ?: story.reactionNames.toMutableMap()

            val previous = existingReactions[uid]
            val resultingEmoji: String? = if (previous == emoji) {
                existingReactions.remove(uid)
                existingNames.remove(uid)
                null
            } else {
                existingReactions[uid] = emoji
                existingNames[uid] = cleanName
                emoji
            }
            tx.update(
                ref,
                mapOf(
                    "reactions" to existingReactions,
                    "reactionNames" to existingNames
                )
            )
            resultingEmoji
        }.await()
    }

    suspend fun deleteStory(storyId: String): Result<Unit> = runCatching {
        db.collection("stories").document(storyId).delete().await()
    }

    // -------------------------------------------------------------------------
    // CLOSE FRIENDS & PRIVATE ACCOUNT FOLLOW REQUESTS
    // -------------------------------------------------------------------------

    fun observeCloseFriends(uid: String): Flow<List<CloseFriendRecord>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("closeFriends")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(CloseFriendRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList()).sortedBy { it.displayName.lowercase() }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun setCloseFriend(friend: FriendRecord, isCloseFriend: Boolean): Result<Unit> = runCatching {
        val uid = requireUid()
        val fUid = friend.friendUid.ifBlank { friend.id }
        val ref = db.collection("users").document(uid).collection("closeFriends").document(fUid)
        if (isCloseFriend) {
            ref.set(
                hashMapOf(
                    "friendUid" to fUid,
                    "displayName" to friend.displayName,
                    "username" to friend.username,
                    "avatarData" to friend.avatarData,
                    "addedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            ref.delete().await()
        }
    }

    fun observeIncomingFollowRequests(uid: String): Flow<List<FollowRequest>> = callbackFlow {
        val reg = db.collection("followRequests")
            .whereEqualTo("toUid", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(FollowRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .filter { it.status == "PENDING" }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeOutgoingFollowRequests(uid: String): Flow<List<FollowRequest>> = callbackFlow {
        val reg = db.collection("followRequests")
            .whereEqualTo("fromUid", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(FollowRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .filter { it.status == "PENDING" }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendFollowRequest(myProfile: UserProfile, target: PublicProfile): Result<Unit> = runCatching {
        val uid = requireUid()
        val reqId = "${uid}_${target.userId}"
        db.collection("followRequests").document(reqId).set(
            hashMapOf(
                "fromUid" to uid,
                "fromName" to myProfile.displayName,
                "fromUsername" to myProfile.username,
                "fromAvatarData" to myProfile.avatarData,
                "toUid" to target.userId,
                "toName" to target.displayName,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.CREATE, "followRequests")
    }

    suspend fun approveFollowRequest(myProfile: UserProfile, request: FollowRequest): Result<Unit> = runCatching {
        val uid = requireUid()
        val batch = db.batch()
        batch.update(
            db.collection("followRequests").document(request.id),
            mapOf("status" to "APPROVED", "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.set(
            db.collection("users").document(uid).collection("followers").document(request.fromUid),
            hashMapOf(
                "userId" to request.fromUid,
                "displayName" to request.fromName,
                "username" to request.fromUsername,
                "avatarData" to request.fromAvatarData,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("users").document(request.fromUid).collection("following").document(uid),
            hashMapOf(
                "userId" to uid,
                "displayName" to myProfile.displayName,
                "username" to myProfile.username,
                "avatarData" to myProfile.avatarData,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("users").document(uid),
            mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.update(
            db.collection("publicProfiles").document(uid),
            mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.WRITE, "followRequests/approve")
    }

    suspend fun rejectFollowRequest(requestId: String): Result<Unit> = runCatching {
        db.collection("followRequests").document(requestId).update(
            mapOf("status" to "REJECTED", "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    // -------------------------------------------------------------------------
    // FRIENDS & FOLLOWING SOCIAL GRAPH
    // -------------------------------------------------------------------------

    fun observeIncomingFriendRequests(uid: String): Flow<List<FriendRequest>> = callbackFlow {
        val reg = db.collection("friendRequests")
            .whereEqualTo("toUid", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "friendRequests/incoming"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .filter { it.status == "PENDING" }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeOutgoingFriendRequests(uid: String): Flow<List<FriendRequest>> = callbackFlow {
        val reg = db.collection("friendRequests")
            .whereEqualTo("fromUid", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "friendRequests/outgoing"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .filter { it.status == "PENDING" }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeFriends(uid: String): Flow<List<FriendRecord>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("friends")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "users/$uid/friends"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(FriendRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .sortedBy { it.displayName.lowercase() }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeFollowing(uid: String): Flow<List<FollowRecord>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("following")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "users/$uid/following"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(FollowRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .sortedBy { it.displayName.lowercase() }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeFollowers(uid: String): Flow<List<FollowRecord>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("followers")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "users/$uid/followers"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(FollowRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .sortedBy { it.displayName.lowercase() }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendFriendRequest(myProfile: UserProfile, target: PublicProfile): Result<Unit> = runCatching {
        val uid = requireUid()
        val reqId = "${uid}_${target.userId}"
        db.collection("friendRequests").document(reqId).set(
            hashMapOf(
                "fromUid" to uid,
                "fromName" to myProfile.displayName,
                "fromUsername" to myProfile.username,
                "fromAvatarData" to myProfile.avatarData,
                "toUid" to target.userId,
                "toName" to target.displayName,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.CREATE, "friendRequests")
    }

    suspend fun acceptFriendRequest(myProfile: UserProfile, request: FriendRequest): Result<Unit> = runCatching {
        val uid = requireUid()
        val batch = db.batch()
        batch.update(
            db.collection("friendRequests").document(request.id),
            mapOf("status" to "ACCEPTED", "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.set(
            db.collection("users").document(uid).collection("friends").document(request.fromUid),
            hashMapOf(
                "friendUid" to request.fromUid,
                "displayName" to request.fromName,
                "username" to request.fromUsername,
                "avatarData" to request.fromAvatarData,
                "since" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("users").document(request.fromUid).collection("friends").document(uid),
            hashMapOf(
                "friendUid" to uid,
                "displayName" to myProfile.displayName,
                "username" to myProfile.username,
                "avatarData" to myProfile.avatarData,
                "since" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("users").document(uid),
            mapOf("friendsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.update(
            db.collection("publicProfiles").document(uid),
            mapOf("friendsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.update(
            db.collection("users").document(request.fromUid),
            mapOf("friendsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.update(
            db.collection("publicProfiles").document(request.fromUid),
            mapOf("friendsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.WRITE, "friendRequests/accept")
    }

    suspend fun updateFriendRequestStatus(requestId: String, status: String): Result<Unit> = runCatching {
        db.collection("friendRequests").document(requestId).update(
            mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Unit
    }

    suspend fun removeFriend(friendUid: String): Result<Unit> = runCatching {
        val uid = requireUid()
        val batch = db.batch()
        batch.delete(db.collection("users").document(uid).collection("friends").document(friendUid))
        batch.delete(db.collection("users").document(friendUid).collection("friends").document(uid))
        batch.update(
            db.collection("users").document(uid),
            mapOf("friendsCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.update(
            db.collection("publicProfiles").document(uid),
            mapOf("friendsCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.update(
            db.collection("users").document(friendUid),
            mapOf("friendsCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.update(
            db.collection("publicProfiles").document(friendUid),
            mapOf("friendsCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.DELETE, "friends/$friendUid")
    }

    suspend fun followUser(myProfile: UserProfile, target: PublicProfile): Result<Unit> = runCatching {
        val uid = requireUid()
        val batch = db.batch()
        batch.set(
            db.collection("users").document(uid).collection("following").document(target.userId),
            hashMapOf(
                "userId" to target.userId,
                "displayName" to target.displayName,
                "username" to target.username,
                "avatarData" to target.avatarData,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("users").document(target.userId).collection("followers").document(uid),
            hashMapOf(
                "userId" to uid,
                "displayName" to myProfile.displayName,
                "username" to myProfile.username,
                "avatarData" to myProfile.avatarData,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("users").document(uid),
            mapOf("followingCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.update(
            db.collection("users").document(target.userId),
            mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.update(
            db.collection("publicProfiles").document(target.userId),
            mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.WRITE, "follow/${target.userId}")
    }

    suspend fun unfollowUser(targetUid: String): Result<Unit> = runCatching {
        val uid = requireUid()
        val batch = db.batch()
        batch.delete(db.collection("users").document(uid).collection("following").document(targetUid))
        batch.delete(db.collection("users").document(targetUid).collection("followers").document(uid))
        batch.update(
            db.collection("users").document(uid),
            mapOf("followingCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.update(
            db.collection("users").document(targetUid),
            mapOf("followersCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.update(
            db.collection("publicProfiles").document(targetUid),
            mapOf("followersCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.DELETE, "unfollow/$targetUid")
    }

    // -------------------------------------------------------------------------
    // COLLECTIONS, DRAFTS, HIDDEN POSTS & RESTRICTED USERS
    // -------------------------------------------------------------------------

    fun observeCollections(uid: String): Flow<List<SavedCollection>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("collections")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "users/$uid/collections"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(SavedCollection::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList()).sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createCollection(name: String): Result<Unit> = runCatching {
        val uid = requireUid()
        val clean = name.trim().take(50)
        require(clean.isNotBlank()) { "Collection name cannot be empty." }
        db.collection("users").document(uid).collection("collections").add(
            hashMapOf(
                "name" to clean,
                "itemCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }

    suspend fun renameCollection(collectionId: String, newName: String): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("users").document(uid).collection("collections").document(collectionId)
            .update("name", newName.trim().take(50)).await()
    }

    suspend fun deleteCollection(collectionId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("users").document(uid).collection("collections").document(collectionId).delete().await()
    }

    fun observeDrafts(uid: String): Flow<List<PostDraft>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("drafts")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "users/$uid/drafts"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(PostDraft::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList()).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun saveDraft(draft: PostDraft): Result<Unit> = runCatching {
        val uid = requireUid()
        val col = db.collection("users").document(uid).collection("drafts")
        val ref = if (draft.id.isNotBlank()) col.document(draft.id) else col.document()
        ref.set(
            hashMapOf(
                "postType" to draft.postType,
                "audience" to draft.audience,
                "caption" to draft.caption.take(2500),
                "tagsText" to draft.tagsText.take(200),
                "location" to draft.location.take(80),
                "communityId" to draft.communityId,
                "pollQuestion" to draft.pollQuestion.take(240),
                "pollOptions" to draft.pollOptions.take(6),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }

    suspend fun deleteDraft(draftId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("users").document(uid).collection("drafts").document(draftId).delete().await()
    }

    fun observeHiddenPostIds(uid: String): Flow<Set<String>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("hiddenPosts")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "users/$uid/hiddenPosts"))
                    return@addSnapshotListener
                }
                trySend(snap?.documents?.map { it.id }?.toSet() ?: emptySet())
            }
        awaitClose { reg.remove() }
    }

    suspend fun hidePost(postId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("users").document(uid).collection("hiddenPosts").document(postId)
            .set(mapOf("hiddenAt" to FieldValue.serverTimestamp())).await()
    }

    suspend fun unhidePost(postId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("users").document(uid).collection("hiddenPosts").document(postId).delete().await()
    }

    fun observeRestrictedUsers(uid: String): Flow<Map<String, String>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("restrictedUsers")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "users/$uid/restrictedUsers"))
                    return@addSnapshotListener
                }
                val map = snap?.documents?.associate { it.id to (it.getString("displayName") ?: "User") } ?: emptyMap()
                trySend(map)
            }
        awaitClose { reg.remove() }
    }

    suspend fun restrictUser(targetUid: String, displayName: String): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("users").document(uid).collection("restrictedUsers").document(targetUid)
            .set(mapOf("userId" to targetUid, "displayName" to displayName, "createdAt" to FieldValue.serverTimestamp())).await()
    }

    suspend fun unrestrictUser(targetUid: String): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("users").document(uid).collection("restrictedUsers").document(targetUid).delete().await()
    }
}
