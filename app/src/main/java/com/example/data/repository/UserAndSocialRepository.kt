package com.example.data.repository

import com.example.core.CloudStorageUploader
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AppSettings
import com.example.data.model.BlockedUser
import com.example.data.model.CommunityPost
import com.example.data.model.GlobalAnnouncement
import com.example.data.model.NotificationItem
import com.example.data.model.PrivateChat
import com.example.data.model.PrivateMessage
import com.example.data.model.PublicProfile
import com.example.data.model.SafetyReport
import com.example.data.model.SavedPost
import com.example.data.model.SocialPost
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class UserAndSocialRepository(private val db: FirebaseFirestore) {

    private fun requireUid(): String =
        Firebase.auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    suspend fun ensureUserProfile(): Result<Unit> = runCatching {
        val user = Firebase.auth.currentUser ?: throw IllegalStateException("Not authenticated.")
        val uid = user.uid
        val docRef = db.collection("users").document(uid)
        val snap = docRef.get().await()
        val rawName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Circle Member"
        val defaultUsername = rawName.lowercase().replace(Regex("[^a-z0-9]"), "").take(18).ifBlank { "member" } +
            "_" + uid.take(4).lowercase()

        if (!snap.exists()) {
            val userMap = hashMapOf(
                "userId" to uid,
                "email" to (user.email ?: ""),
                "username" to defaultUsername,
                "displayName" to rawName.take(60),
                "bio" to "",
                "aboutText" to "",
                "interests" to emptyList<String>(),
                "avatarData" to null,
                "coverData" to null,
                "profileTheme" to "OBSIDIAN_GLASS",
                "profileFrame" to "NONE",
                "profileBadge" to "MEMBER",
                "status" to "ACTIVE",
                "deactivated" to false,
                "accountPrivate" to false,
                "online" to true,
                "showOnlineStatus" to true,
                "showLastSeen" to true,
                "showReadReceipts" to true,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "lastSeenAt" to null,
                "whoCanFriendRequest" to "EVERYONE",
                "whoCanFollow" to "EVERYONE",
                "whoCanSeeFriends" to "EVERYONE",
                "whoCanMessage" to "EVERYONE",
                "whoCanReplyToStories" to "EVERYONE",
                "notifyMessages" to true,
                "notifyPosts" to true,
                "notifyLikes" to true,
                "notifyComments" to true,
                "notifyFriendRequests" to true,
                "notifyInvites" to true,
                "notifyAnnouncements" to true,
                "notifyMentions" to true,
                "friendsCount" to 0L,
                "followersCount" to 0L,
                "followingCount" to 0L,
                "postsCount" to 0L,
                "videosCount" to 0L,
                "warningCount" to 0L,
                "moderationReason" to null,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val publicMap = hashMapOf(
                "userId" to uid,
                "username" to defaultUsername,
                "displayName" to rawName.take(60),
                "bio" to "",
                "avatarData" to null,
                "profileFrame" to "NONE",
                "profileBadge" to "MEMBER",
                "accountPrivate" to false,
                "online" to true,
                "showOnlineStatus" to true,
                "showLastSeen" to true,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "lastSeenAt" to null,
                "whoCanMessage" to "EVERYONE",
                "whoCanFollow" to "EVERYONE",
                "whoCanReplyToStories" to "EVERYONE",
                "followersCount" to 0L,
                "friendsCount" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(docRef, userMap)
            batch.set(db.collection("publicProfiles").document(uid), publicMap)
            batch.commit().await()
        } else {
            val showOnline = snap.getBoolean("showOnlineStatus") ?: true
            val showLastSeen = snap.getBoolean("showLastSeen") ?: true
            val whoCanMsg = snap.getString("whoCanMessage") ?: "EVERYONE"
            val whoCanFollow = snap.getString("whoCanFollow") ?: "EVERYONE"
            val whoCanReply = snap.getString("whoCanReplyToStories") ?: "EVERYONE"
            val batch = db.batch()
            batch.update(
                docRef,
                mapOf(
                    "online" to showOnline,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("publicProfiles").document(uid),
                mapOf(
                    "userId" to uid,
                    "online" to showOnline,
                    "showOnlineStatus" to showOnline,
                    "showLastSeen" to showLastSeen,
                    "whoCanMessage" to whoCanMsg,
                    "whoCanFollow" to whoCanFollow,
                    "whoCanReplyToStories" to whoCanReply,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            batch.commit().await()
        }
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.WRITE, "users/ensureProfile")
    }

    fun observeCurrentUser(uid: String): Flow<UserProfile?> = callbackFlow {
        val reg = db.collection("users").document(uid).addSnapshotListener { snap, err ->
            if (err != null) {
                close(handleFirestoreError(err, OperationType.GET, "users/$uid"))
                return@addSnapshotListener
            }
            trySend(snap?.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        }
        awaitClose { reg.remove() }
    }

    fun observeSavedPosts(uid: String): Flow<List<SavedPost>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("savedPosts")
            .orderBy("savedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "users/$uid/savedPosts"))
                    return@addSnapshotListener
                }
                trySend(
                    snap?.documents?.mapNotNull {
                        it.toObject(SavedPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } ?: emptyList()
                )
            }
        awaitClose { reg.remove() }
    }

    fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("blockedUsers")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "users/$uid/blockedUsers"))
                    return@addSnapshotListener
                }
                trySend(
                    snap?.documents?.mapNotNull {
                        it.toObject(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } ?: emptyList()
                )
            }
        awaitClose { reg.remove() }
    }

    fun observeNotifications(uid: String): Flow<List<NotificationItem>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "users/$uid/notifications"))
                    return@addSnapshotListener
                }
                trySend(
                    snap?.documents?.mapNotNull {
                        it.toObject(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } ?: emptyList()
                )
            }
        awaitClose { reg.remove() }
    }

    fun observeGlobalAnnouncements(uid: String): Flow<List<GlobalAnnouncement>> = callbackFlow {
        val reg = db.collection("globalAnnouncements")
            .whereEqualTo("active", true)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "globalAnnouncements"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(GlobalAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeAppSettings(uid: String): Flow<AppSettings> = callbackFlow {
        val reg = db.collection("appConfig").document("global")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.GET, "appConfig/global"))
                    return@addSnapshotListener
                }
                trySend(snap?.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: AppSettings())
            }
        awaitClose { reg.remove() }
    }

    fun observeDiscoverableProfiles(uid: String): Flow<List<PublicProfile>> = callbackFlow {
        val reg = db.collection("publicProfiles")
            .whereEqualTo("accountPrivate", false)
            .limit(80)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "publicProfiles"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .filter { it.userId != uid }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observePublicProfile(targetUid: String): Flow<PublicProfile?> = callbackFlow {
        if (targetUid.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val reg = db.collection("publicProfiles").document(targetUid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                trySend(snap?.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
        awaitClose { reg.remove() }
    }

    /**
     * Strict privacy-first search: returns ZERO results when query is blank.
     * Queries publicProfiles only after the user types a name or @username.
     */
    suspend fun searchPublicProfiles(query: String, excludeUid: String): Result<List<PublicProfile>> = runCatching {
        val raw = query.trim()
        val normalized = raw.removePrefix("@").trim().lowercase()
        if (normalized.isEmpty()) return@runCatching emptyList()

        val snap = db.collection("publicProfiles")
            .whereEqualTo("accountPrivate", false)
            .limit(120)
            .get()
            .await()

        snap.documents.mapNotNull {
            it.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.filter { p ->
            p.userId != excludeUid && (
                p.displayName.lowercase().contains(normalized) ||
                    p.username.lowercase().contains(normalized)
                )
        }.sortedWith(
            compareByDescending<PublicProfile> { it.username.lowercase() == normalized || it.displayName.lowercase() == normalized }
                .thenByDescending { it.username.lowercase().startsWith(normalized) || it.displayName.lowercase().startsWith(normalized) }
                .thenBy { it.displayName.lowercase() }
        ).take(30)
    }.recoverCatching { e ->
        if (e is kotlinx.coroutines.CancellationException) throw e
        throw handleFirestoreError(e as Exception, OperationType.LIST, "publicProfiles/search")
    }

    fun observeMyReports(uid: String): Flow<List<SafetyReport>> = callbackFlow {
        val reg = db.collection("reports")
            .whereEqualTo("reporterId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "reports"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(SafetyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observePrivateChats(uid: String): Flow<List<PrivateChat>> = callbackFlow {
        val authUid = Firebase.auth.currentUser?.uid
        if (uid.isBlank() || authUid.isNullOrBlank() || authUid != uid) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("privateChats")
            .whereArrayContains("participantUids", uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "privateChats"))
                    return@addSnapshotListener
                }
                val chats = (snap?.documents?.mapNotNull {
                    it.toObject(PrivateChat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .sortedByDescending { (it.updatedAt ?: it.createdAt)?.seconds ?: 0L }
                trySend(chats)
            }
        awaitClose { reg.remove() }
    }

    fun observePrivateMessages(chatId: String, uid: String, limitCount: Long): Flow<List<PrivateMessage>> = callbackFlow {
        val authUid = Firebase.auth.currentUser?.uid
        if (chatId.isBlank() || uid.isBlank() || authUid.isNullOrBlank() || authUid != uid) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = db.collection("privateChats").document(chatId).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(limitCount)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "privateChats/$chatId/messages"))
                    return@addSnapshotListener
                }
                trySend(
                    snap?.documents?.mapNotNull {
                        it.toObject(PrivateMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } ?: emptyList()
                )
            }
        awaitClose { reg.remove() }
    }

    suspend fun openOrCreatePrivateChat(
        myName: String,
        otherUid: String,
        otherName: String,
        isRequest: Boolean = false,
        isFriend: Boolean = true
    ): Result<String> = runCatching {
        val uid = requireUid()
        require(otherUid.isNotBlank() && otherUid != uid) { "Select another member to start a conversation." }
        val sorted = listOf(uid, otherUid).sorted()
        val chatId = "${sorted[0]}_${sorted[1]}"
        val ref = db.collection("privateChats").document(chatId)
        val snap = ref.get().await()
        if (!snap.exists()) {
            // Respect target user's `whoCanMessage` privacy setting for brand-new conversations
            val targetPub = runCatching {
                db.collection("publicProfiles").document(otherUid).get().await()
                    .toObject(PublicProfile::class.java)
            }.getOrNull()
            if (targetPub != null && targetPub.whoCanMessage == "FRIENDS" && !isFriend) {
                throw IllegalStateException("${otherName.ifBlank { "This user" }} only accepts messages from friends.")
            }
            ref.set(
                hashMapOf(
                    "participantUids" to sorted,
                    "participantNames" to mapOf(uid to myName, otherUid to otherName),
                    "isGroup" to false,
                    "groupName" to null,
                    "isRequest" to isRequest,
                    "acceptedByUids" to if (isRequest) listOf(uid) else sorted,
                    "lastMessageText" to "Private conversation started",
                    "lastMessageSenderId" to uid,
                    "typingUid" to null,
                    "typingUpdatedAt" to null,
                    "deliveredByUids" to listOf(uid),
                    "readByUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        chatId
    }.recoverCatching { e ->
        if (e is kotlinx.coroutines.CancellationException) throw e
        throw handleFirestoreError(e as Exception, OperationType.WRITE, "privateChats")
    }

    suspend fun createGroupChat(
        myName: String,
        groupName: String,
        members: Map<String, String>
    ): Result<String> = runCatching {
        val uid = requireUid()
        val cleanName = groupName.trim().take(60)
        require(cleanName.length >= 2) { "Group name must be at least 2 characters." }
        val allNames = members.toMutableMap().apply { put(uid, myName) }
        val allUids = allNames.keys.toList().distinct().take(25)
        require(allUids.size >= 2) { "Select at least 1 other person for a group chat." }
        val ref = db.collection("privateChats").document()
        ref.set(
            hashMapOf(
                "participantUids" to allUids,
                "participantNames" to allNames,
                "isGroup" to true,
                "groupName" to cleanName,
                "isRequest" to false,
                "acceptedByUids" to allUids,
                "lastMessageText" to "$myName created group \"$cleanName\"",
                "lastMessageSenderId" to uid,
                "typingUid" to null,
                "readByUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        ref.id
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.CREATE, "privateChats/group")
    }

    suspend fun acceptMessageRequest(chat: PrivateChat): Result<Unit> = runCatching {
        val uid = requireUid()
        val updated = (chat.acceptedByUids + uid).distinct()
        db.collection("privateChats").document(chat.id).update(
            mapOf("isRequest" to false, "acceptedByUids" to updated, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    suspend fun sendPrivateMessage(
        chat: PrivateChat,
        senderName: String,
        text: String,
        mediaData: String? = null,
        videoUrl: String? = null,
        fileUrl: String? = null,
        fileName: String? = null,
        fileSizeKb: Long = 0L,
        messageType: String = "TEXT",
        replyToId: String? = null,
        replyToSnippet: String? = null
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val clean = text.trim()
        val safeVideoUrl = CloudStorageUploader.sanitizeCloudUrlOrNull(videoUrl)
        val safeFileUrl = CloudStorageUploader.sanitizeCloudUrlOrNull(fileUrl)
        if (messageType == "VIDEO" && safeVideoUrl == null) {
            throw IllegalArgumentException("Video must be uploaded to cloud storage before sending.")
        }
        if (messageType == "FILE" && safeFileUrl == null) {
            throw IllegalArgumentException("File must be uploaded to cloud storage before sending.")
        }
        val msgRef = db.collection("privateChats").document(chat.id).collection("messages").document()
        val chatRef = db.collection("privateChats").document(chat.id)
        val preview = when {
            messageType == "IMAGE" && clean.isBlank() -> "Shared a photo"
            messageType == "VIDEO" && clean.isBlank() -> "Shared a video"
            messageType == "FILE" && clean.isBlank() -> "Shared file: ${fileName?.take(60) ?: "Attachment"}"
            messageType == "SHARED_POST" && clean.isBlank() -> "Shared a post"
            else -> clean.take(120)
        }
        val batch = db.batch()
        batch.set(
            msgRef,
            hashMapOf(
                "chatId" to chat.id,
                "senderId" to uid,
                "senderName" to senderName,
                "text" to clean,
                "mediaData" to mediaData,
                "videoUrl" to safeVideoUrl,
                "fileUrl" to safeFileUrl,
                "fileName" to fileName?.take(120),
                "fileSizeKb" to fileSizeKb.coerceAtLeast(0L),
                "messageType" to messageType,
                "replyToId" to replyToId,
                "replyToSnippet" to replyToSnippet,
                "reaction" to null,
                "deliveredToUids" to listOf(uid),
                "seenByUids" to listOf(uid),
                "edited" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            chatRef,
            mapOf(
                "lastMessageText" to preview,
                "lastMessageSenderId" to uid,
                "typingUid" to null,
                "typingUpdatedAt" to null,
                "deliveredByUids" to listOf(uid),
                "readByUids" to listOf(uid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        chat.participantUids.filter { it != uid }.take(10).forEach { recipient ->
            sendNotification(
                recipientId = recipient,
                senderName = senderName,
                type = if (messageType == "STORY_REPLY") "STORY_REPLY" else "MESSAGE",
                title = if (chat.isGroup) "${chat.groupName ?: "Group"}: $senderName" else "Message from $senderName",
                body = preview,
                targetId = chat.id
            )
        }
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.CREATE, "privateChats/${chat.id}/messages")
    }

    suspend fun editPrivateMessage(chatId: String, messageId: String, newText: String): Result<Unit> = runCatching {
        db.collection("privateChats").document(chatId).collection("messages").document(messageId)
            .update(mapOf("text" to newText.trim().take(2000), "edited" to true)).await()
    }

    suspend fun reactToPrivateMessage(chatId: String, messageId: String, reaction: String): Result<Unit> = runCatching {
        db.collection("privateChats").document(chatId).collection("messages").document(messageId)
            .update("reaction", reaction).await()
    }

    suspend fun deletePrivateMessage(chatId: String, messageId: String): Result<Unit> = runCatching {
        db.collection("privateChats").document(chatId).collection("messages").document(messageId)
            .delete().await()
    }

    suspend fun markChatDelivered(chatId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("privateChats").document(chatId).update(
            "deliveredByUids", FieldValue.arrayUnion(uid)
        ).await()
    }

    suspend fun markChatReadAndTyping(
        chatId: String,
        participantUids: List<String>,
        typing: Boolean,
        sendReadReceipt: Boolean = true
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val updates = mutableMapOf<String, Any?>(
            "typingUid" to if (typing) uid else null,
            "typingUpdatedAt" to if (typing) FieldValue.serverTimestamp() else null,
            "deliveredByUids" to FieldValue.arrayUnion(uid)
        )
        if (sendReadReceipt) {
            updates["readByUids"] = FieldValue.arrayUnion(uid)
        }
        db.collection("privateChats").document(chatId).update(updates).await()
    }

    suspend fun updateProfile(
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
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanName = displayName.trim().take(60).ifBlank { "Circle Member" }
        val cleanUsername = username.trim().lowercase().replace(Regex("[^a-z0-9_]"), "").take(30).ifBlank { "member" }
        val cleanInterests = interests.map { it.trim().take(32) }.filter { it.isNotBlank() }.distinct().take(12)
        val userUpdates = mutableMapOf<String, Any?>(
            "displayName" to cleanName,
            "username" to cleanUsername,
            "bio" to bio.trim().take(280),
            "aboutText" to aboutText.trim().take(600),
            "interests" to cleanInterests,
            "profileTheme" to profileTheme,
            "profileFrame" to profileFrame,
            "profileBadge" to profileBadge,
            "accountPrivate" to accountPrivate,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val pubUpdates = mutableMapOf<String, Any?>(
            "userId" to uid,
            "displayName" to cleanName,
            "username" to cleanUsername,
            "bio" to bio.trim().take(280),
            "profileFrame" to profileFrame,
            "profileBadge" to profileBadge,
            "accountPrivate" to accountPrivate,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (avatarData != null) {
            userUpdates["avatarData"] = avatarData
            pubUpdates["avatarData"] = avatarData
        }
        if (coverData != null) {
            userUpdates["coverData"] = coverData
        }
        val batch = db.batch()
        batch.update(db.collection("users").document(uid), userUpdates)
        batch.set(db.collection("publicProfiles").document(uid), pubUpdates, SetOptions.merge())
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.UPDATE, "users/profile")
    }

    suspend fun updatePrivacySettings(
        accountPrivate: Boolean,
        showOnlineStatus: Boolean,
        showReadReceipts: Boolean,
        whoCanFriendRequest: String,
        whoCanFollow: String,
        whoCanSeeFriends: String,
        whoCanMessage: String,
        showLastSeen: Boolean = true,
        whoCanReplyToStories: String = "EVERYONE"
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val batch = db.batch()
        batch.update(
            db.collection("users").document(uid),
            mapOf(
                "accountPrivate" to accountPrivate,
                "showOnlineStatus" to showOnlineStatus,
                "showLastSeen" to showLastSeen,
                "showReadReceipts" to showReadReceipts,
                "whoCanFriendRequest" to whoCanFriendRequest,
                "whoCanFollow" to whoCanFollow,
                "whoCanSeeFriends" to whoCanSeeFriends,
                "whoCanMessage" to whoCanMessage,
                "whoCanReplyToStories" to whoCanReplyToStories,
                "online" to showOnlineStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("publicProfiles").document(uid),
            mapOf(
                "userId" to uid,
                "accountPrivate" to accountPrivate,
                "online" to showOnlineStatus,
                "showOnlineStatus" to showOnlineStatus,
                "showLastSeen" to showLastSeen,
                "whoCanMessage" to whoCanMessage,
                "whoCanFollow" to whoCanFollow,
                "whoCanReplyToStories" to whoCanReplyToStories,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        batch.commit().await()
    }

    suspend fun updateDetailedNotificationPreferences(
        messages: Boolean,
        posts: Boolean,
        likes: Boolean,
        comments: Boolean,
        friendRequests: Boolean,
        invites: Boolean,
        announcements: Boolean,
        mentions: Boolean
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("users").document(uid).update(
            mapOf(
                "notifyMessages" to messages,
                "notifyPosts" to posts,
                "notifyLikes" to likes,
                "notifyComments" to comments,
                "notifyFriendRequests" to friendRequests,
                "notifyInvites" to invites,
                "notifyAnnouncements" to announcements,
                "notifyMentions" to mentions,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun syncPushSettings(fcmToken: String?, pushEnabled: Boolean): Result<Unit> = runCatching {
        val uid = requireUid()
        val updates = mutableMapOf<String, Any?>(
            "pushEnabled" to pushEnabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!fcmToken.isNullOrBlank()) {
            updates["fcmToken"] = fcmToken
        }
        db.collection("users").document(uid).update(updates).await()
    }

    data class AppSettingsFetchResult(
        val settings: AppSettings,
        val existsInRemote: Boolean
    )

    suspend fun fetchAppSettingsOnce(preferServer: Boolean = false): Result<AppSettingsFetchResult> = runCatching {
        val docRef = db.collection("appConfig").document("global")
        val snap = if (preferServer) {
            docRef.get(Source.SERVER).await()
        } else {
            docRef.get().await()
        }
        val parsed = snap.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: AppSettings()
        AppSettingsFetchResult(settings = parsed, existsInRemote = snap.exists())
    }

    suspend fun setAccountDeactivated(deactivated: Boolean): Result<Unit> = runCatching {
        val uid = requireUid()
        val batch = db.batch()
        batch.update(
            db.collection("users").document(uid),
            mapOf("deactivated" to deactivated, "online" to !deactivated, "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.set(
            db.collection("publicProfiles").document(uid),
            mapOf("userId" to uid, "accountPrivate" to deactivated, "online" to !deactivated),
            SetOptions.merge()
        )
        batch.commit().await()
    }

    suspend fun setOnlineStatus(online: Boolean) {
        val uid = Firebase.auth.currentUser?.uid ?: return
        runCatching {
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "online" to online,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!online) {
                payload["lastSeenAt"] = FieldValue.serverTimestamp()
            }
            val batch = db.batch()
            batch.set(db.collection("users").document(uid), payload, SetOptions.merge())
            batch.set(db.collection("publicProfiles").document(uid), payload, SetOptions.merge())
            batch.commit().await()
        }
    }

    suspend fun toggleSavePost(post: CommunityPost, currentlySaved: Boolean, collectionId: String? = null): Result<Boolean> = runCatching {
        val uid = requireUid()
        val ref = db.collection("users").document(uid).collection("savedPosts").document(post.id)
        if (currentlySaved) {
            ref.delete().await()
            false
        } else {
            ref.set(
                hashMapOf(
                    "postId" to post.id,
                    "communityId" to post.communityId,
                    "communityName" to post.communityName,
                    "postType" to post.postType,
                    "collectionId" to collectionId,
                    "authorName" to post.authorName,
                    "caption" to post.caption.take(240),
                    "savedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            true
        }
    }

    suspend fun toggleSaveSocialPost(post: SocialPost, currentlySaved: Boolean, collectionId: String? = null): Result<Boolean> = runCatching {
        val uid = requireUid()
        val ref = db.collection("users").document(uid).collection("savedPosts").document(post.id)
        if (currentlySaved) {
            ref.delete().await()
            false
        } else {
            ref.set(
                hashMapOf(
                    "postId" to post.id,
                    "communityId" to "",
                    "communityName" to "Social Feed",
                    "postType" to post.postType,
                    "collectionId" to collectionId,
                    "authorName" to post.authorName,
                    "caption" to post.caption.take(240),
                    "savedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            true
        }
    }

    suspend fun assignSavedPostCollection(savedPostId: String, collectionId: String?): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("users").document(uid).collection("savedPosts").document(savedPostId)
            .update("collectionId", collectionId).await()
    }

    suspend fun blockUser(targetUid: String, targetName: String): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("users").document(uid).collection("blockedUsers").document(targetUid).set(
            hashMapOf(
                "blockedUid" to targetUid,
                "blockedUsername" to targetName,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("users").document(uid).collection("blockedUsers").document(targetUid).delete().await()
    }

    suspend fun sendNotification(
        recipientId: String,
        senderName: String,
        type: String,
        title: String,
        body: String,
        targetId: String? = null,
        senderUsername: String = "",
        senderAvatarData: String? = null,
        secondaryTargetId: String? = null,
        dedupeKey: String? = null
    ) {
        val uid = Firebase.auth.currentUser?.uid ?: return
        if (recipientId.isBlank() || recipientId == uid) return
        val payload = hashMapOf(
            "recipientId" to recipientId,
            "senderId" to uid,
            "senderName" to senderName.take(80),
            "senderUsername" to senderUsername.take(40),
            "senderAvatarData" to senderAvatarData,
            "type" to type,
            "title" to title.take(120),
            "body" to body.take(300),
            "targetId" to targetId,
            "secondaryTargetId" to secondaryTargetId,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp()
        )
        runCatching {
            val col = db.collection("users").document(recipientId).collection("notifications")
            val safeKey = dedupeKey?.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")?.take(100)
            if (!safeKey.isNullOrBlank()) {
                col.document(safeKey).set(payload).await()
            } else {
                col.add(payload).await()
            }
        }
    }

    suspend fun markNotificationRead(notificationId: String) {
        val uid = Firebase.auth.currentUser?.uid ?: return
        runCatching {
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update("read", true).await()
        }
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>) {
        val uid = Firebase.auth.currentUser?.uid ?: return
        if (unreadIds.isEmpty()) return
        runCatching {
            val batch = db.batch()
            unreadIds.take(50).forEach { id ->
                batch.update(
                    db.collection("users").document(uid).collection("notifications").document(id),
                    "read", true
                )
            }
            batch.commit().await()
        }
    }

    suspend fun submitReport(
        reporterName: String,
        targetType: String,
        targetId: String,
        communityId: String?,
        targetSummary: String,
        reason: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        db.collection("reports").add(
            hashMapOf(
                "reporterId" to uid,
                "reporterName" to reporterName,
                "targetType" to targetType,
                "targetId" to targetId,
                "communityId" to communityId,
                "targetSummary" to targetSummary.take(180),
                "reason" to reason.trim().take(500),
                "status" to "PENDING",
                "resolutionNote" to null,
                "appealText" to null,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.CREATE, "reports")
    }

    suspend fun submitAppeal(reportId: String, appealText: String): Result<Unit> = runCatching {
        db.collection("reports").document(reportId).update(
            mapOf(
                "appealText" to appealText.trim().take(600),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteAccountData(): Result<Unit> = runCatching {
        val user = Firebase.auth.currentUser ?: throw IllegalStateException("Not authenticated.")
        val uid = user.uid
        val batch = db.batch()
        batch.delete(db.collection("users").document(uid))
        batch.delete(db.collection("publicProfiles").document(uid))
        batch.commit().await()
        user.delete().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.DELETE, "users/deleteAccount")
    }
}
