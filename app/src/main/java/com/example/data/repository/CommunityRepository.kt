package com.example.data.repository

import com.example.core.CloudStorageUploader
import com.example.core.CryptoUtils
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AccessKeyRecord
import com.example.data.model.Community
import com.example.data.model.CommunityJoinRequest
import com.example.data.model.CommunityMember
import com.example.data.model.CommunityMessage
import com.example.data.model.CommunityPost
import com.example.data.model.CommunitySecret
import com.example.data.model.PostComment
import com.example.data.model.PublicProfile
import com.example.data.model.UserMembership
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date

class CommunityRepository(private val db: FirebaseFirestore) {

    private fun requireUid(): String =
        Firebase.auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    fun observeMyMemberships(uid: String): Flow<List<UserMembership>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("memberships")
            .orderBy("joinedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "users/$uid/memberships"))
                    return@addSnapshotListener
                }
                trySend(
                    snap?.documents?.mapNotNull {
                        it.toObject(UserMembership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } ?: emptyList()
                )
            }
        awaitClose { reg.remove() }
    }

    fun observePublicCommunities(): Flow<List<Community>> = callbackFlow {
        val reg = db.collection("communities")
            .whereEqualTo("visibility", "PUBLIC")
            .whereEqualTo("status", "ACTIVE")
            .limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "communities/public"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(Community::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .sortedByDescending { it.memberCount }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeCommunity(communityId: String, uid: String): Flow<Community?> = callbackFlow {
        val reg = db.collection("communities").document(communityId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.GET, "communities/$communityId"))
                    return@addSnapshotListener
                }
                trySend(snap?.toObject(Community::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
        awaitClose { reg.remove() }
    }

    fun observeCommunitySecrets(communityId: String, uid: String): Flow<CommunitySecret?> = callbackFlow {
        val reg = db.collection("communities").document(communityId)
            .collection("secrets").document("access")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                trySend(snap?.toObject(CommunitySecret::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
        awaitClose { reg.remove() }
    }

    fun observeCommunityMembers(communityId: String, uid: String): Flow<List<CommunityMember>> = callbackFlow {
        val reg = db.collection("communities").document(communityId).collection("members")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "communities/$communityId/members"))
                    return@addSnapshotListener
                }
                val sorted = (snap?.documents?.mapNotNull {
                    it.toObject(CommunityMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .sortedWith(compareBy({ roleRank(it.role) }, { it.displayName.lowercase() }))
                trySend(sorted)
            }
        awaitClose { reg.remove() }
    }

    fun observeJoinRequests(communityId: String): Flow<List<CommunityJoinRequest>> = callbackFlow {
        val reg = db.collection("communities").document(communityId).collection("joinRequests")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(CommunityJoinRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .filter { it.status == "PENDING" }
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeCommunityPosts(communityId: String, uid: String): Flow<List<CommunityPost>> = callbackFlow {
        val reg = db.collection("communities").document(communityId).collection("posts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(60)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "communities/$communityId/posts"))
                    return@addSnapshotListener
                }
                val list = (snap?.documents?.mapNotNull {
                    it.toObject(CommunityPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } ?: emptyList())
                    .sortedWith(compareByDescending<CommunityPost> { it.pinned }.thenByDescending { it.createdAt?.seconds ?: 0L })
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observePostComments(communityId: String, postId: String, uid: String): Flow<List<PostComment>> = callbackFlow {
        val reg = db.collection("communities").document(communityId)
            .collection("posts").document(postId).collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "posts/$postId/comments"))
                    return@addSnapshotListener
                }
                trySend(
                    snap?.documents?.mapNotNull {
                        it.toObject(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } ?: emptyList()
                )
            }
        awaitClose { reg.remove() }
    }

    fun observeCommunityMessages(communityId: String, uid: String, limitCount: Long): Flow<List<CommunityMessage>> = callbackFlow {
        val reg = db.collection("communities").document(communityId).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(limitCount)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "communities/$communityId/messages"))
                    return@addSnapshotListener
                }
                trySend(
                    snap?.documents?.mapNotNull {
                        it.toObject(CommunityMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } ?: emptyList()
                )
            }
        awaitClose { reg.remove() }
    }

    suspend fun fetchRecentPostsForCommunities(communityIds: List<String>): Result<List<CommunityPost>> = runCatching {
        if (communityIds.isEmpty()) return@runCatching emptyList()
        val combined = mutableListOf<CommunityPost>()
        for (cid in communityIds.take(15)) {
            runCatching {
                val snap = db.collection("communities").document(cid).collection("posts")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(15)
                    .get().await()
                combined.addAll(
                    snap.documents.mapNotNull {
                        it.toObject(CommunityPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                )
            }
        }
        combined.sortedWith(
            compareByDescending<CommunityPost> { it.pinned }.thenByDescending { it.createdAt?.seconds ?: 0L }
        )
    }

    suspend fun createCommunity(
        profile: UserProfile,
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
        allowMembersToAddMembers: Boolean = (visibility == "PUBLIC")
    ): Result<Pair<String, CommunitySecret>> = runCatching {
        val uid = requireUid()
        val cleanName = name.trim().take(80)
        require(cleanName.length >= 2) { "Community name must be at least 2 characters." }

        val commRef = db.collection("communities").document()
        val commId = commRef.id

        val inviteCode = CryptoUtils.generateInviteCode()
        val passcode = CryptoUtils.generatePasscode()
        val inviteHash = CryptoUtils.hashInviteCode(inviteCode)
        val passcodeHash = CryptoUtils.hashPasscode(passcode)
        val expiresAt = expiresInDays?.takeIf { it > 0 }?.let { days ->
            Timestamp(Date(System.currentTimeMillis() + days * 86_400_000L))
        }

        commRef.set(
            hashMapOf(
                "ownerId" to uid,
                "ownerName" to profile.displayName,
                "coAdminId" to null,
                "name" to cleanName,
                "description" to description.trim().take(600),
                "category" to category,
                "rulesText" to rulesText.trim().take(2000),
                "coverPreset" to coverPreset,
                "coverData" to coverData,
                "visibility" to visibility,
                "joinApprovalRequired" to joinApprovalRequired,
                "adminOnlyMode" to adminOnlyMode,
                "allowMembersToAddMembers" to allowMembersToAddMembers,
                "status" to "ACTIVE",
                "memberCount" to 1L,
                "postCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val secret = CommunitySecret(
            id = "access",
            inviteCode = inviteCode,
            inviteKeyHash = inviteHash,
            inviteRevoked = false,
            passcode = passcode,
            passcodeKeyHash = passcodeHash,
            maxUses = maxUses.coerceAtLeast(0L),
            expiresAt = expiresAt
        )

        val batch = db.batch()
        batch.set(
            commRef.collection("members").document(uid),
            hashMapOf(
                "userId" to uid,
                "username" to profile.username,
                "displayName" to profile.displayName,
                "avatarData" to profile.avatarData,
                "role" to "OWNER",
                "muted" to false,
                "joinedViaKeyHash" to null,
                "joinedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("users").document(uid).collection("memberships").document(commId),
            hashMapOf(
                "communityId" to commId,
                "communityName" to cleanName,
                "category" to category,
                "coverPreset" to coverPreset,
                "visibility" to visibility,
                "role" to "OWNER",
                "joinedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            commRef.collection("secrets").document("access"),
            hashMapOf(
                "inviteCode" to inviteCode,
                "inviteKeyHash" to inviteHash,
                "inviteRevoked" to false,
                "passcode" to passcode,
                "passcodeKeyHash" to passcodeHash,
                "maxUses" to maxUses.coerceAtLeast(0L),
                "expiresAt" to expiresAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("accessKeys").document(inviteHash),
            hashMapOf(
                "keyHash" to inviteHash,
                "communityId" to commId,
                "communityName" to cleanName,
                "category" to category,
                "coverPreset" to coverPreset,
                "ownerId" to uid,
                "keyType" to "INVITE",
                "active" to true,
                "maxUses" to maxUses.coerceAtLeast(0L),
                "usedCount" to 0L,
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("accessKeys").document(passcodeHash),
            hashMapOf(
                "keyHash" to passcodeHash,
                "communityId" to commId,
                "communityName" to cleanName,
                "category" to category,
                "coverPreset" to coverPreset,
                "ownerId" to uid,
                "keyType" to "PASSCODE",
                "active" to true,
                "maxUses" to 0L,
                "usedCount" to 0L,
                "expiresAt" to null,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        commId to secret
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.CREATE, "communities")
    }

    suspend fun joinPublicCommunity(profile: UserProfile, community: Community): Result<String> = runCatching {
        val uid = requireUid()
        val existing = db.collection("users").document(uid).collection("memberships").document(community.id).get().await()
        if (existing.exists()) return@runCatching community.id

        if (community.joinApprovalRequired) {
            db.collection("communities").document(community.id).collection("joinRequests").document(uid).set(
                hashMapOf(
                    "userId" to uid,
                    "displayName" to profile.displayName,
                    "username" to profile.username,
                    "avatarData" to profile.avatarData,
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            return@runCatching "REQUESTED"
        }

        val batch = db.batch()
        batch.set(
            db.collection("communities").document(community.id).collection("members").document(uid),
            hashMapOf(
                "userId" to uid,
                "username" to profile.username,
                "displayName" to profile.displayName,
                "avatarData" to profile.avatarData,
                "role" to "MEMBER",
                "muted" to false,
                "joinedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("users").document(uid).collection("memberships").document(community.id),
            hashMapOf(
                "communityId" to community.id,
                "communityName" to community.name,
                "category" to community.category,
                "coverPreset" to community.coverPreset,
                "visibility" to community.visibility,
                "role" to "MEMBER",
                "joinedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("communities").document(community.id),
            mapOf("memberCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
        community.id
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.WRITE, "communities/${community.id}/joinPublic")
    }

    suspend fun resolveJoinRequest(community: Community, request: CommunityJoinRequest, approve: Boolean): Result<Unit> = runCatching {
        val commRef = db.collection("communities").document(community.id)
        val batch = db.batch()
        batch.update(commRef.collection("joinRequests").document(request.userId), "status", if (approve) "APPROVED" else "REJECTED")
        if (approve) {
            batch.set(
                commRef.collection("members").document(request.userId),
                hashMapOf(
                    "userId" to request.userId,
                    "username" to request.username,
                    "displayName" to request.displayName,
                    "avatarData" to request.avatarData,
                    "role" to "MEMBER",
                    "muted" to false,
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(request.userId).collection("memberships").document(community.id),
                hashMapOf(
                    "communityId" to community.id,
                    "communityName" to community.name,
                    "category" to community.category,
                    "coverPreset" to community.coverPreset,
                    "visibility" to community.visibility,
                    "role" to "MEMBER",
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(commRef, mapOf("memberCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
        }
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.WRITE, "communities/${community.id}/joinRequests")
    }

    suspend fun joinCommunityByKey(
        profile: UserProfile,
        rawInput: String,
        isInviteLinkMethod: Boolean
    ): Result<String> = runCatching {
        val uid = requireUid()
        val keyHash = if (isInviteLinkMethod) {
            CryptoUtils.hashInviteCode(rawInput)
        } else {
            CryptoUtils.hashPasscode(rawInput)
        }

        val keyRef = db.collection("accessKeys").document(keyHash)
        val keySnap = keyRef.get().await()
        if (!keySnap.exists()) {
            throw IllegalArgumentException(
                if (isInviteLinkMethod) "Invitation link is invalid or revoked."
                else "Invalid community passcode."
            )
        }
        val keyRec = keySnap.toObject(AccessKeyRecord::class.java)
            ?: throw IllegalArgumentException("Unable to read access key.")
        if (!keyRec.active) {
            throw IllegalStateException("This invitation or passcode has been revoked.")
        }
        if (keyRec.expiresAt != null && keyRec.expiresAt.toDate().before(Date())) {
            throw IllegalStateException("This invitation link has expired.")
        }
        if (keyRec.maxUses > 0 && keyRec.usedCount >= keyRec.maxUses) {
            throw IllegalStateException("This invitation has reached its maximum usage limit.")
        }

        val commId = keyRec.communityId
        val existingMembership = db.collection("users").document(uid)
            .collection("memberships").document(commId).get().await()
        if (existingMembership.exists()) {
            return@runCatching commId
        }

        val batch = db.batch()
        batch.set(
            db.collection("communities").document(commId).collection("members").document(uid),
            hashMapOf(
                "userId" to uid,
                "username" to profile.username,
                "displayName" to profile.displayName,
                "avatarData" to profile.avatarData,
                "role" to "MEMBER",
                "muted" to false,
                "joinedViaKeyHash" to keyHash,
                "joinedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("users").document(uid).collection("memberships").document(commId),
            hashMapOf(
                "communityId" to commId,
                "communityName" to keyRec.communityName,
                "category" to keyRec.category,
                "coverPreset" to keyRec.coverPreset,
                "visibility" to "PRIVATE",
                "role" to "MEMBER",
                "joinedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(keyRef, "usedCount", FieldValue.increment(1L))
        batch.update(
            db.collection("communities").document(commId),
            mapOf("memberCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
        commId
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.WRITE, "accessKeys/join")
    }

    suspend fun updateCommunityInfo(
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
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val updates = mutableMapOf<String, Any?>(
            "name" to name.trim().take(80),
            "description" to description.trim().take(600),
            "category" to category,
            "rulesText" to rulesText.trim().take(2000),
            "coverPreset" to coverPreset,
            "visibility" to visibility,
            "joinApprovalRequired" to joinApprovalRequired,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (coverData != null) updates["coverData"] = coverData
        if (adminOnlyMode != null) updates["adminOnlyMode"] = adminOnlyMode
        if (allowMembersToAddMembers != null) updates["allowMembersToAddMembers"] = allowMembersToAddMembers
        val batch = db.batch()
        batch.update(db.collection("communities").document(communityId), updates)
        batch.update(
            db.collection("users").document(uid).collection("memberships").document(communityId),
            mapOf(
                "communityName" to name.trim().take(80),
                "category" to category,
                "coverPreset" to coverPreset,
                "visibility" to visibility
            )
        )
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.UPDATE, "communities/$communityId")
    }

    suspend fun updateCommunityPermissions(
        communityId: String,
        adminOnlyMode: Boolean,
        allowMembersToAddMembers: Boolean
    ): Result<Unit> = runCatching {
        db.collection("communities").document(communityId).update(
            mapOf(
                "adminOnlyMode" to adminOnlyMode,
                "allowMembersToAddMembers" to allowMembersToAddMembers,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.UPDATE, "communities/$communityId/permissions")
    }

    suspend fun setMemberMuted(
        communityId: String,
        targetMemberUid: String,
        muted: Boolean
    ): Result<Unit> = runCatching {
        db.collection("communities").document(communityId)
            .collection("members").document(targetMemberUid)
            .update("muted", muted)
            .await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.UPDATE, "communities/$communityId/members/$targetMemberUid/mute")
    }

    suspend fun addMemberToCommunity(
        community: Community,
        targetProfile: PublicProfile
    ): Result<Unit> = runCatching {
        require(targetProfile.userId.isNotBlank()) { "Invalid user account selected." }
        val commRef = db.collection("communities").document(community.id)
        val existing = commRef.collection("members").document(targetProfile.userId).get().await()
        if (existing.exists()) {
            throw IllegalStateException("${targetProfile.displayName} is already a member of ${community.name}.")
        }
        val batch = db.batch()
        batch.set(
            commRef.collection("members").document(targetProfile.userId),
            hashMapOf(
                "userId" to targetProfile.userId,
                "username" to targetProfile.username,
                "displayName" to targetProfile.displayName,
                "avatarData" to targetProfile.avatarData,
                "role" to "MEMBER",
                "muted" to false,
                "joinedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("users").document(targetProfile.userId).collection("memberships").document(community.id),
            hashMapOf(
                "communityId" to community.id,
                "communityName" to community.name,
                "category" to community.category,
                "coverPreset" to community.coverPreset,
                "visibility" to community.visibility,
                "role" to "MEMBER",
                "joinedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            commRef,
            mapOf("memberCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
        )
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.WRITE, "communities/${community.id}/addMember")
    }

    /**
     * Transfers full OWNER control from current owner to target member/co-admin,
     * atomically demoting the previous owner to CO_ADMIN.
     */
    suspend fun transferCommunityOwnership(
        community: Community,
        targetMember: CommunityMember
    ): Result<Unit> = runCatching {
        val currentOwnerUid = requireUid()
        require(community.ownerId == currentOwnerUid) { "Only the current community Owner can transfer ownership." }
        require(targetMember.userId.isNotBlank() && targetMember.userId != currentOwnerUid) {
            "Select another member or Co-Admin to transfer ownership to."
        }
        val commRef = db.collection("communities").document(community.id)
        val batch = db.batch()
        batch.update(
            commRef,
            mapOf(
                "ownerId" to targetMember.userId,
                "ownerName" to targetMember.displayName,
                "coAdminId" to currentOwnerUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            commRef.collection("members").document(targetMember.userId),
            mapOf("role" to "OWNER", "muted" to false)
        )
        batch.update(
            db.collection("users").document(targetMember.userId).collection("memberships").document(community.id),
            "role", "OWNER"
        )
        batch.update(
            commRef.collection("members").document(currentOwnerUid),
            "role", "CO_ADMIN"
        )
        batch.update(
            db.collection("users").document(currentOwnerUid).collection("memberships").document(community.id),
            "role", "CO_ADMIN"
        )
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.UPDATE, "communities/${community.id}/transferOwnership")
    }

    suspend fun regeneratePasscode(community: Community, secret: CommunitySecret): Result<String> = runCatching {
        val uid = requireUid()
        val newPasscode = CryptoUtils.generatePasscode()
        val newHash = CryptoUtils.hashPasscode(newPasscode)
        val batch = db.batch()
        if (secret.passcodeKeyHash.isNotBlank()) {
            batch.delete(db.collection("accessKeys").document(secret.passcodeKeyHash))
        }
        batch.set(
            db.collection("accessKeys").document(newHash),
            hashMapOf(
                "keyHash" to newHash,
                "communityId" to community.id,
                "communityName" to community.name,
                "category" to community.category,
                "coverPreset" to community.coverPreset,
                "ownerId" to uid,
                "keyType" to "PASSCODE",
                "active" to true,
                "maxUses" to 0L,
                "usedCount" to 0L,
                "expiresAt" to null,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("communities").document(community.id).collection("secrets").document("access"),
            mapOf(
                "passcode" to newPasscode,
                "passcodeKeyHash" to newHash,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        newPasscode
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.UPDATE, "communities/${community.id}/secrets")
    }

    suspend fun revokeOrRegenerateInvite(
        community: Community,
        secret: CommunitySecret,
        regenerateNew: Boolean,
        maxUses: Long = 0L,
        expiresInDays: Int? = null
    ): Result<String> = runCatching {
        val uid = requireUid()
        val batch = db.batch()
        if (secret.inviteKeyHash.isNotBlank()) {
            batch.delete(db.collection("accessKeys").document(secret.inviteKeyHash))
        }
        if (!regenerateNew) {
            batch.update(
                db.collection("communities").document(community.id).collection("secrets").document("access"),
                mapOf("inviteRevoked" to true, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            return@runCatching "REVOKED"
        }

        val newCode = CryptoUtils.generateInviteCode()
        val newHash = CryptoUtils.hashInviteCode(newCode)
        val expiresAt = expiresInDays?.takeIf { it > 0 }?.let { days ->
            Timestamp(Date(System.currentTimeMillis() + days * 86_400_000L))
        }
        batch.set(
            db.collection("accessKeys").document(newHash),
            hashMapOf(
                "keyHash" to newHash,
                "communityId" to community.id,
                "communityName" to community.name,
                "category" to community.category,
                "coverPreset" to community.coverPreset,
                "ownerId" to uid,
                "keyType" to "INVITE",
                "active" to true,
                "maxUses" to maxUses.coerceAtLeast(0L),
                "usedCount" to 0L,
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("communities").document(community.id).collection("secrets").document("access"),
            mapOf(
                "inviteCode" to newCode,
                "inviteKeyHash" to newHash,
                "inviteRevoked" to false,
                "maxUses" to maxUses.coerceAtLeast(0L),
                "expiresAt" to expiresAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        newCode
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.UPDATE, "communities/${community.id}/invite")
    }

    suspend fun assignMemberRole(community: Community, targetMemberUid: String, newRole: String): Result<Unit> = runCatching {
        val batch = db.batch()
        val commRef = db.collection("communities").document(community.id)
        batch.update(commRef.collection("members").document(targetMemberUid), "role", newRole)
        batch.update(
            db.collection("users").document(targetMemberUid).collection("memberships").document(community.id),
            "role", newRole
        )
        if (newRole == "CO_ADMIN" || newRole == "ADMIN") {
            batch.update(commRef, mapOf("coAdminId" to targetMemberUid, "updatedAt" to FieldValue.serverTimestamp()))
        } else if (community.coAdminId == targetMemberUid) {
            batch.update(commRef, mapOf("coAdminId" to null, "updatedAt" to FieldValue.serverTimestamp()))
        }
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.UPDATE, "communities/${community.id}/role")
    }

    suspend fun assignCoAdmin(community: Community, targetMemberUid: String?): Result<Unit> = runCatching {
        val batch = db.batch()
        val commRef = db.collection("communities").document(community.id)
        if (!community.coAdminId.isNullOrBlank() && community.coAdminId != targetMemberUid) {
            batch.update(commRef.collection("members").document(community.coAdminId), "role", "MEMBER")
            batch.update(
                db.collection("users").document(community.coAdminId).collection("memberships").document(community.id),
                "role", "MEMBER"
            )
        }
        batch.update(commRef, mapOf("coAdminId" to targetMemberUid, "updatedAt" to FieldValue.serverTimestamp()))
        if (!targetMemberUid.isNullOrBlank()) {
            batch.update(commRef.collection("members").document(targetMemberUid), "role", "CO_ADMIN")
            batch.update(
                db.collection("users").document(targetMemberUid).collection("memberships").document(community.id),
                "role", "CO_ADMIN"
            )
        }
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.UPDATE, "communities/${community.id}/coAdmin")
    }

    suspend fun removeOrLeaveMember(communityId: String, targetUid: String): Result<Unit> = runCatching {
        val batch = db.batch()
        val commRef = db.collection("communities").document(communityId)
        batch.delete(commRef.collection("members").document(targetUid))
        batch.delete(db.collection("users").document(targetUid).collection("memberships").document(communityId))
        batch.update(commRef, mapOf("memberCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()))
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.DELETE, "communities/$communityId/members/$targetUid")
    }

    suspend fun deleteCommunity(communityId: String, secret: CommunitySecret?): Result<Unit> = runCatching {
        val uid = requireUid()
        val batch = db.batch()
        if (secret != null) {
            if (secret.inviteKeyHash.isNotBlank()) batch.delete(db.collection("accessKeys").document(secret.inviteKeyHash))
            if (secret.passcodeKeyHash.isNotBlank()) batch.delete(db.collection("accessKeys").document(secret.passcodeKeyHash))
        }
        batch.delete(db.collection("communities").document(communityId).collection("secrets").document("access"))
        batch.delete(db.collection("communities").document(communityId).collection("members").document(uid))
        batch.delete(db.collection("users").document(uid).collection("memberships").document(communityId))
        batch.delete(db.collection("communities").document(communityId))
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.DELETE, "communities/$communityId")
    }

    suspend fun createPost(
        profile: UserProfile,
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
        pinned: Boolean = false
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val safeVideoUrl = CloudStorageUploader.sanitizeCloudUrlOrNull(videoUrl)
        val safeFileUrl = CloudStorageUploader.sanitizeCloudUrlOrNull(fileUrl)
        if (postType == "VIDEO" && safeVideoUrl == null) {
            throw IllegalArgumentException("Video must be uploaded to cloud storage before posting.")
        }
        val commRef = db.collection("communities").document(communityId)
        val postRef = commRef.collection("posts").document()
        val pollExpiresAt = pollExpiresInHours?.takeIf { it > 0 }?.let { hrs ->
            Timestamp(Date(System.currentTimeMillis() + hrs * 3_600_000L))
        }
        val cleanTags = tags.map { it.trim().removePrefix("#").take(28) }.filter { it.isNotBlank() }.distinct().take(10)
        val batch = db.batch()
        batch.set(
            postRef,
            hashMapOf(
                "communityId" to communityId,
                "communityName" to communityName,
                "authorId" to uid,
                "authorName" to profile.displayName,
                "authorUsername" to profile.username,
                "authorAvatarData" to profile.avatarData,
                "caption" to caption.trim().take(2000),
                "postType" to postType,
                "mediaData" to mediaData,
                "videoUrl" to safeVideoUrl,
                "videoDurationSec" to videoDurationSec,
                "fileUrl" to safeFileUrl,
                "mediaFileName" to mediaFileName,
                "mediaSizeKb" to mediaSizeKb,
                "mediaAspectRatio" to mediaAspectRatio,
                "tags" to cleanTags,
                "location" to location?.trim()?.take(80)?.takeIf { it.isNotBlank() },
                "commentsEnabled" to commentsEnabled,
                "pollQuestion" to pollQuestion?.trim()?.take(240)?.takeIf { it.isNotBlank() },
                "pollOptions" to pollOptions.map { it.trim().take(100) }.filter { it.isNotBlank() }.take(6),
                "pollVotes" to emptyMap<String, Long>(),
                "pollExpiresAt" to pollExpiresAt,
                "pinned" to pinned,
                "edited" to false,
                "likedByUids" to emptyList<String>(),
                "likeCount" to 0L,
                "commentCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(commRef, mapOf("postCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
        batch.commit().await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.CREATE, "communities/$communityId/posts")
    }

    suspend fun editCommunityPost(communityId: String, postId: String, newCaption: String, commentsEnabled: Boolean): Result<Unit> = runCatching {
        db.collection("communities").document(communityId).collection("posts").document(postId).update(
            mapOf(
                "caption" to newCaption.trim().take(2000),
                "commentsEnabled" to commentsEnabled,
                "edited" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun voteCommunityPoll(post: CommunityPost, optionIndex: Int): Result<Unit> = runCatching {
        val uid = requireUid()
        val updated = post.pollVotes.toMutableMap()
        updated[uid] = optionIndex.toLong()
        db.collection("communities").document(post.communityId).collection("posts").document(post.id).update(
            mapOf("pollVotes" to updated, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    suspend fun togglePostLike(post: CommunityPost): Result<Unit> = runCatching {
        val uid = requireUid()
        val ref = db.collection("communities").document(post.communityId).collection("posts").document(post.id)
        val currentlyLiked = post.likedByUids.contains(uid)
        val updatedList = if (currentlyLiked) post.likedByUids - uid else (post.likedByUids + uid).distinct()
        ref.update(
            mapOf(
                "likedByUids" to updatedList,
                "likeCount" to updatedList.size.toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    /**
     * Idempotent like used by double-tap-to-like on community posts.
     * Returns true if newly liked, false if already liked (prevents duplicate likes).
     */
    suspend fun ensurePostLiked(post: CommunityPost): Result<Boolean> = runCatching {
        val uid = requireUid()
        if (post.likedByUids.contains(uid)) return@runCatching false
        val ref = db.collection("communities").document(post.communityId).collection("posts").document(post.id)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val currentLikes = (snap.get("likedByUids") as? List<*>)
                ?.filterIsInstance<String>()
                ?: post.likedByUids
            if (currentLikes.contains(uid)) {
                false
            } else {
                val updated = (currentLikes + uid).distinct()
                tx.update(
                    ref,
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

    suspend fun togglePinPost(communityId: String, postId: String, pinned: Boolean): Result<Unit> = runCatching {
        db.collection("communities").document(communityId).collection("posts").document(postId)
            .update(mapOf("pinned" to pinned, "updatedAt" to FieldValue.serverTimestamp())).await()
    }

    suspend fun deletePost(communityId: String, postId: String): Result<Unit> = runCatching {
        val commRef = db.collection("communities").document(communityId)
        val batch = db.batch()
        batch.delete(commRef.collection("posts").document(postId))
        batch.update(commRef, mapOf("postCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()))
        batch.commit().await()
    }

    suspend fun addComment(
        communityId: String,
        postId: String,
        authorName: String,
        text: String,
        replyToCommentId: String? = null,
        replyToAuthorName: String? = null
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val postRef = db.collection("communities").document(communityId).collection("posts").document(postId)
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

    suspend fun sendCommunityMessage(
        communityId: String,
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
        val safeVideoUrl = CloudStorageUploader.sanitizeCloudUrlOrNull(videoUrl)
        val safeFileUrl = CloudStorageUploader.sanitizeCloudUrlOrNull(fileUrl)
        if (messageType == "VIDEO" && safeVideoUrl == null) {
            throw IllegalArgumentException("Video must be uploaded to cloud storage before sending.")
        }
        if (messageType == "FILE" && safeFileUrl == null) {
            throw IllegalArgumentException("File must be uploaded to cloud storage before sending.")
        }
        db.collection("communities").document(communityId).collection("messages").add(
            hashMapOf(
                "communityId" to communityId,
                "senderId" to uid,
                "senderName" to senderName,
                "text" to text.trim().take(2000),
                "mediaData" to mediaData,
                "videoUrl" to safeVideoUrl,
                "fileUrl" to safeFileUrl,
                "fileName" to fileName?.take(120),
                "fileSizeKb" to fileSizeKb.coerceAtLeast(0L),
                "messageType" to messageType,
                "replyToId" to replyToId,
                "replyToSnippet" to replyToSnippet,
                "reaction" to null,
                "edited" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Unit
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.CREATE, "communities/$communityId/messages")
    }

    suspend fun editCommunityMessage(communityId: String, messageId: String, newText: String): Result<Unit> = runCatching {
        db.collection("communities").document(communityId).collection("messages").document(messageId)
            .update(mapOf("text" to newText.trim().take(2000), "edited" to true)).await()
    }

    suspend fun reactToCommunityMessage(communityId: String, messageId: String, reaction: String): Result<Unit> = runCatching {
        db.collection("communities").document(communityId).collection("messages").document(messageId)
            .update("reaction", reaction).await()
    }

    suspend fun deleteCommunityMessage(communityId: String, messageId: String): Result<Unit> = runCatching {
        db.collection("communities").document(communityId).collection("messages").document(messageId)
            .delete().await()
    }

    private fun roleRank(role: String): Int = when (role) {
        "OWNER" -> 0
        "ADMIN", "CO_ADMIN" -> 1
        "MODERATOR" -> 2
        else -> 3
    }
}
