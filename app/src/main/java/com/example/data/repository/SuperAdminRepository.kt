package com.example.data.repository

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AdminAccessLevel
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminRoleAssignment
import com.example.data.model.AdminRoleType
import com.example.data.model.AppSettings
import com.example.data.model.Community
import com.example.data.model.GlobalAnnouncement
import com.example.data.model.SafetyReport
import com.example.data.model.SocialPost
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

private const val OWNER_SUPER_ADMIN_EMAIL = "ab6413065@gmail.com"

class SuperAdminRepository(private val db: FirebaseFirestore) {

    private fun requireUid(): String =
        Firebase.auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    fun isProtectedOwnerProfile(user: UserProfile): Boolean {
        return user.email.equals(OWNER_SUPER_ADMIN_EMAIL, ignoreCase = true)
    }

    private suspend fun isProtectedOwnerUid(targetUid: String): Boolean {
        if (targetUid.isBlank()) return false
        val inSuperAdmins = runCatching {
            db.collection("superAdmins").document(targetUid).get().await().exists()
        }.getOrDefault(false)
        if (inSuperAdmins) return true
        val userEmail = runCatching {
            db.collection("users").document(targetUid).get().await().getString("email")
        }.getOrNull()
        return userEmail.equals(OWNER_SUPER_ADMIN_EMAIL, ignoreCase = true)
    }

    /**
     * Resolves the current user's server-verified 3-tier admin level:
     * 1. OwnerSuperAdmin (immutable platform owner / superAdmins roster)
     * 2. CoSuperAdmin (delegated via adminRoles/{uid} with active == true)
     * 3. AppController (delegated via adminRoles/{uid} with active == true)
     * 4. None
     */
    suspend fun resolveAdminAccessLevel(): AdminAccessLevel {
        val currentUser = Firebase.auth.currentUser ?: return AdminAccessLevel.None
        val uid = currentUser.uid

        // 1. Check Owner Super Admin
        val isOwnerByEmail = currentUser.email.equals(OWNER_SUPER_ADMIN_EMAIL, ignoreCase = true) &&
            currentUser.isEmailVerified
        val isOwnerByRoster = runCatching {
            db.collection("superAdmins").document(uid).get().await().exists()
        }.getOrDefault(false)
        val isOwnerByRolesListProbe = if (isOwnerByEmail || isOwnerByRoster) {
            true
        } else {
            runCatching {
                db.collection("adminRoles").limit(1).get().await()
                true
            }.getOrDefault(false)
        }
        if (isOwnerByRolesListProbe) {
            return AdminAccessLevel.OwnerSuperAdmin
        }

        // 2. Check delegated Co-Super Admin or App Controller role
        val roleAssignment = runCatching {
            db.collection("adminRoles").document(uid).get().await()
                .toObject(AdminRoleAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull()

        if (roleAssignment != null && roleAssignment.active && roleAssignment.hasAnyPermission()) {
            return when (roleAssignment.role.uppercase()) {
                AdminRoleType.CO_SUPER_ADMIN -> AdminAccessLevel.CoSuperAdmin(roleAssignment)
                AdminRoleType.APP_CONTROLLER -> AdminAccessLevel.AppController(roleAssignment)
                else -> AdminAccessLevel.None
            }
        }
        return AdminAccessLevel.None
    }

    suspend fun verifyServerSuperAdmin(): Boolean {
        return resolveAdminAccessLevel() !is AdminAccessLevel.None
    }

    fun observeAdminRoles(): Flow<List<AdminRoleAssignment>> = callbackFlow {
        val reg = db.collection("adminRoles").limit(100).addSnapshotListener { snap, err ->
            if (err != null) {
                close(handleFirestoreError(err, OperationType.LIST, "adminRoles"))
                return@addSnapshotListener
            }
            val list = (snap?.documents?.mapNotNull {
                it.toObject(AdminRoleAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } ?: emptyList())
                .sortedWith(
                    compareByDescending<AdminRoleAssignment> { it.active }
                        .thenBy { if (it.role == AdminRoleType.CO_SUPER_ADMIN) 0 else 1 }
                        .thenBy { it.targetDisplayName.lowercase() }
                )
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun assignAdminRole(
        adminName: String,
        assignment: AdminRoleAssignment
    ): Result<Unit> = runCatching {
        val ownerUid = requireUid()
        val targetUid = assignment.targetUid.trim()
        require(targetUid.isNotBlank()) { "Please select a valid user account." }
        require(targetUid != ownerUid && !isProtectedOwnerUid(targetUid)) {
            "The primary Owner Super Admin account is permanently protected and cannot be reassigned."
        }
        require(assignment.role == AdminRoleType.CO_SUPER_ADMIN || assignment.role == AdminRoleType.APP_CONTROLLER) {
            "Invalid admin role type."
        }
        require(assignment.hasAnyPermission() || !assignment.active) {
            "Enable at least one moderation permission before activating this role."
        }

        val payload = hashMapOf(
            "targetUid" to targetUid,
            "targetDisplayName" to assignment.targetDisplayName.trim().take(80),
            "targetUsername" to assignment.targetUsername.trim().take(40),
            "targetEmail" to assignment.targetEmail.trim().take(120),
            "role" to assignment.role,
            "active" to assignment.active,
            "assignedByUid" to ownerUid,
            "assignedByName" to adminName,
            "viewReports" to assignment.viewReports,
            "reviewReports" to assignment.reviewReports,
            "moderatePosts" to assignment.moderatePosts,
            "moderateComments" to assignment.moderateComments,
            "manageCommunities" to assignment.manageCommunities,
            "reviewReportedUsers" to assignment.reviewReportedUsers,
            "issueWarnings" to assignment.issueWarnings,
            "suspendUsers" to assignment.suspendUsers,
            "reviewModerationActivity" to assignment.reviewModerationActivity,
            "manageAnnouncements" to assignment.manageAnnouncements,
            "updatedAt" to FieldValue.serverTimestamp(),
            "createdAt" to (assignment.createdAt ?: FieldValue.serverTimestamp())
        )
        db.collection("adminRoles").document(targetUid).set(payload).await()
        appendAuditLog(
            adminName = adminName,
            adminRole = AdminRoleType.SUPER_ADMIN,
            action = "ROLE_${assignment.role}_${if (assignment.active) "ASSIGNED" else "PAUSED"}",
            targetType = "ADMIN_ROLE",
            targetId = targetUid,
            reason = "${assignment.targetDisplayName} (@${assignment.targetUsername}): ${assignment.enabledPermissionLabels().joinToString(", ")}"
        )
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.WRITE, "adminRoles/${assignment.targetUid}")
    }

    suspend fun revokeAdminRole(
        adminName: String,
        targetUid: String,
        targetName: String
    ): Result<Unit> = runCatching {
        val ownerUid = requireUid()
        require(targetUid != ownerUid && !isProtectedOwnerUid(targetUid)) {
            "The primary Owner Super Admin account is permanently protected and cannot be revoked."
        }
        db.collection("adminRoles").document(targetUid).delete().await()
        appendAuditLog(
            adminName = adminName,
            adminRole = AdminRoleType.SUPER_ADMIN,
            action = "ROLE_REVOKED",
            targetType = "ADMIN_ROLE",
            targetId = targetUid,
            reason = "Revoked delegated admin access for $targetName"
        )
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.DELETE, "adminRoles/$targetUid")
    }

    fun observeAllUsers(adminUid: String): Flow<List<UserProfile>> = callbackFlow {
        val reg = db.collection("users").limit(100).addSnapshotListener { snap, err ->
            if (err != null) {
                close(handleFirestoreError(err, OperationType.LIST, "users"))
                return@addSnapshotListener
            }
            trySend(snap?.documents?.mapNotNull { it.toObject(UserProfile::class.java) } ?: emptyList())
        }
        awaitClose { reg.remove() }
    }

    fun observeAllCommunities(adminUid: String): Flow<List<Community>> = callbackFlow {
        val reg = db.collection("communities").limit(100).addSnapshotListener { snap, err ->
            if (err != null) {
                close(handleFirestoreError(err, OperationType.LIST, "communities"))
                return@addSnapshotListener
            }
            trySend(snap?.documents?.mapNotNull { it.toObject(Community::class.java) } ?: emptyList())
        }
        awaitClose { reg.remove() }
    }

    fun observeAllReports(adminUid: String): Flow<List<SafetyReport>> = callbackFlow {
        val reg = db.collection("reports").orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "reports"))
                    return@addSnapshotListener
                }
                trySend(snap?.documents?.mapNotNull { it.toObject(SafetyReport::class.java) } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    fun observeRecentSocialPosts(): Flow<List<SocialPost>> = callbackFlow {
        val reg = db.collection("socialPosts").limit(60).addSnapshotListener { snap, err ->
            if (err != null) {
                close(handleFirestoreError(err, OperationType.LIST, "socialPosts"))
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

    fun observeAllAnnouncements(adminUid: String): Flow<List<GlobalAnnouncement>> = callbackFlow {
        val reg = db.collection("globalAnnouncements").orderBy("createdAt", Query.Direction.DESCENDING).limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "globalAnnouncements"))
                    return@addSnapshotListener
                }
                trySend(snap?.documents?.mapNotNull { it.toObject(GlobalAnnouncement::class.java) } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    fun observeAuditLogs(adminUid: String): Flow<List<AdminAuditLog>> = callbackFlow {
        val reg = db.collection("adminAuditLogs").orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(handleFirestoreError(err, OperationType.LIST, "adminAuditLogs"))
                    return@addSnapshotListener
                }
                trySend(snap?.documents?.mapNotNull { it.toObject(AdminAuditLog::class.java) } ?: emptyList())
            }
        awaitClose { reg.remove() }
    }

    fun observeGlobalSettings(adminUid: String): Flow<AppSettings> = callbackFlow {
        val reg = db.collection("appConfig").document("global").addSnapshotListener { snap, err ->
            if (err != null) {
                close(handleFirestoreError(err, OperationType.GET, "appConfig/global"))
                return@addSnapshotListener
            }
            trySend(snap?.toObject(AppSettings::class.java) ?: AppSettings())
        }
        awaitClose { reg.remove() }
    }

    suspend fun moderateUser(
        adminName: String,
        adminRole: String = AdminRoleType.SUPER_ADMIN,
        targetUid: String,
        newStatus: String,
        warn: Boolean,
        reason: String
    ): Result<Unit> = runCatching {
        if (isProtectedOwnerUid(targetUid)) {
            throw SecurityException("Protected Owner Super Admin account cannot be warned, suspended, or banned.")
        }
        val updates = mutableMapOf<String, Any?>(
            "status" to newStatus,
            "moderationReason" to reason.trim().ifBlank { null },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (warn) updates["warningCount"] = FieldValue.increment(1L)
        db.collection("users").document(targetUid).update(updates).await()
        val actionLabel = if (warn && newStatus == "ACTIVE") "USER_WARNING_ISSUED" else "USER_$newStatus"
        appendAuditLog(
            adminName = adminName,
            adminRole = adminRole,
            action = actionLabel,
            targetType = "USER",
            targetId = targetUid,
            reason = reason.ifBlank { "Status changed to $newStatus" }
        )
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.UPDATE, "users/$targetUid")
    }

    suspend fun deleteSocialPostAsAdmin(
        adminName: String,
        adminRole: String = AdminRoleType.SUPER_ADMIN,
        postId: String,
        reason: String
    ): Result<Unit> = runCatching {
        db.collection("socialPosts").document(postId).delete().await()
        appendAuditLog(
            adminName = adminName,
            adminRole = adminRole,
            action = "SOCIAL_POST_REMOVED",
            targetType = "POST",
            targetId = postId,
            reason = reason.ifBlank { "Removed by moderation team" }
        )
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.DELETE, "socialPosts/$postId")
    }

    suspend fun moderateCommunity(
        adminName: String,
        adminRole: String = AdminRoleType.SUPER_ADMIN,
        communityId: String,
        action: String,
        reason: String
    ): Result<Unit> = runCatching {
        val ref = db.collection("communities").document(communityId)
        when (action) {
            "DELETE" -> ref.delete().await()
            "SUSPEND" -> ref.update(mapOf("status" to "SUSPENDED", "updatedAt" to FieldValue.serverTimestamp())).await()
            "RESTORE" -> ref.update(mapOf("status" to "ACTIVE", "updatedAt" to FieldValue.serverTimestamp())).await()
        }
        appendAuditLog(adminName, adminRole, "COMMUNITY_$action", "COMMUNITY", communityId, reason.ifBlank { action })
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.WRITE, "communities/$communityId")
    }

    suspend fun overrideCommunityPermissions(
        adminName: String,
        adminRole: String = AdminRoleType.SUPER_ADMIN,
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
        appendAuditLog(
            adminName = adminName,
            adminRole = adminRole,
            action = "COMMUNITY_PERMISSIONS_OVERRIDE",
            targetType = "COMMUNITY",
            targetId = communityId,
            reason = "adminOnlyMode=$adminOnlyMode, allowMembersToAddMembers=$allowMembersToAddMembers"
        )
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.UPDATE, "communities/$communityId/permissions")
    }

    suspend fun resolveReport(
        adminName: String,
        adminRole: String = AdminRoleType.SUPER_ADMIN,
        report: SafetyReport,
        status: String,
        note: String,
        removePost: Boolean = false
    ): Result<Unit> = runCatching {
        if (removePost && (report.targetType == "POST" || report.targetType == "VIDEO")) {
            if (!report.communityId.isNullOrBlank()) {
                runCatching {
                    db.collection("communities").document(report.communityId)
                        .collection("posts").document(report.targetId).delete().await()
                }
            } else {
                runCatching {
                    db.collection("socialPosts").document(report.targetId).delete().await()
                }
            }
        }
        db.collection("reports").document(report.id).update(
            mapOf(
                "status" to status,
                "resolutionNote" to note,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        appendAuditLog(adminName, adminRole, "REPORT_$status", report.targetType, report.targetId, note)
    }

    suspend fun publishAnnouncement(
        adminName: String,
        adminRole: String = AdminRoleType.SUPER_ADMIN,
        title: String,
        body: String,
        category: String
    ): Result<Unit> = runCatching {
        val docRef = db.collection("globalAnnouncements").add(
            hashMapOf(
                "title" to title.trim().take(120),
                "body" to body.trim().take(2000),
                "category" to category,
                "active" to true,
                "authorName" to adminName,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        appendAuditLog(adminName, adminRole, "ANNOUNCEMENT_PUBLISHED", "ANNOUNCEMENT", docRef.id, title)
    }

    suspend fun toggleAnnouncementActive(
        adminName: String,
        adminRole: String = AdminRoleType.SUPER_ADMIN,
        announcementId: String,
        active: Boolean
    ): Result<Unit> = runCatching {
        db.collection("globalAnnouncements").document(announcementId).update("active", active).await()
        appendAuditLog(
            adminName = adminName,
            adminRole = adminRole,
            action = if (active) "ANNOUNCEMENT_ACTIVATED" else "ANNOUNCEMENT_ARCHIVED",
            targetType = "ANNOUNCEMENT",
            targetId = announcementId,
            reason = "Toggle active=$active"
        )
    }

    suspend fun saveAppSettings(adminName: String, settings: AppSettings): Result<Unit> = runCatching {
        db.collection("appConfig").document("global").set(
            hashMapOf(
                "registrationsEnabled" to settings.registrationsEnabled,
                "communityCreationEnabled" to settings.communityCreationEnabled,
                "maintenanceMode" to settings.maintenanceMode,
                "maintenanceMessage" to settings.maintenanceMessage.trim().take(400),
                "maxCommunitiesPerUser" to settings.maxCommunitiesPerUser.coerceAtLeast(1L),
                "maxUploadSizeKb" to settings.maxUploadSizeKb.coerceIn(100L, 10240L),
                "rateLimitPostsPerHour" to settings.rateLimitPostsPerHour.coerceAtLeast(1L),
                "latestVersionCode" to settings.latestVersionCode.coerceAtLeast(1L),
                "latestVersionName" to settings.latestVersionName.trim().take(32).ifBlank { "1.1.0" },
                "minSupportedVersionCode" to settings.minSupportedVersionCode.coerceAtLeast(1L),
                "updateDownloadUrl" to settings.updateDownloadUrl.trim().take(500),
                "updateReleaseNotes" to settings.updateReleaseNotes.trim().take(1000),
                "forceUpdate" to settings.forceUpdate,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        appendAuditLog(
            adminName = adminName,
            adminRole = AdminRoleType.SUPER_ADMIN,
            action = "APP_CONFIG_UPDATED",
            targetType = "CONFIG",
            targetId = "global",
            reason = "Updated global platform controls & app version config (v${settings.latestVersionName} #${settings.latestVersionCode})"
        )
    }

    private suspend fun appendAuditLog(
        adminName: String,
        adminRole: String,
        action: String,
        targetType: String,
        targetId: String,
        reason: String
    ) {
        val uid = requireUid()
        db.collection("adminAuditLogs").add(
            hashMapOf(
                "adminUid" to uid,
                "adminName" to adminName,
                "adminRole" to adminRole,
                "action" to action,
                "targetType" to targetType,
                "targetId" to targetId,
                "reason" to reason.take(400),
                "result" to "SUCCESS",
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }
}
