package com.example.data.repository

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AdminAuditLog
import com.example.data.model.AppSettings
import com.example.data.model.Community
import com.example.data.model.GlobalAnnouncement
import com.example.data.model.SafetyReport
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class SuperAdminRepository(private val db: FirebaseFirestore) {

    private fun requireUid(): String =
        Firebase.auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    suspend fun verifyServerSuperAdmin(): Boolean {
        val uid = Firebase.auth.currentUser?.uid ?: return false
        return try {
            // Probing adminAuditLogs verifies server-side firestore.rules isSuperAdmin()
            db.collection("adminAuditLogs").limit(1).get().await()
            true
        } catch (_: Exception) {
            try {
                db.collection("superAdmins").document(uid).get().await().exists()
            } catch (_: Exception) {
                false
            }
        }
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
        targetUid: String,
        newStatus: String,
        warn: Boolean,
        reason: String
    ): Result<Unit> = runCatching {
        val updates = mutableMapOf<String, Any?>(
            "status" to newStatus,
            "moderationReason" to reason.trim().ifBlank { null },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (warn) updates["warningCount"] = FieldValue.increment(1L)
        db.collection("users").document(targetUid).update(updates).await()
        appendAuditLog(adminName, "USER_$newStatus", "USER", targetUid, reason.ifBlank { "Status changed to $newStatus" })
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.UPDATE, "users/$targetUid")
    }

    suspend fun moderateCommunity(
        adminName: String,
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
        appendAuditLog(adminName, "COMMUNITY_$action", "COMMUNITY", communityId, reason.ifBlank { action })
    }.recoverCatching { e ->
        throw handleFirestoreError(e as Exception, OperationType.WRITE, "communities/$communityId")
    }

    suspend fun overrideCommunityPermissions(
        adminName: String,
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
        report: SafetyReport,
        status: String,
        note: String,
        removePost: Boolean = false
    ): Result<Unit> = runCatching {
        if (removePost && report.targetType == "POST" && !report.communityId.isNullOrBlank()) {
            runCatching {
                db.collection("communities").document(report.communityId)
                    .collection("posts").document(report.targetId).delete().await()
            }
        }
        db.collection("reports").document(report.id).update(
            mapOf(
                "status" to status,
                "resolutionNote" to note,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        appendAuditLog(adminName, "REPORT_$status", report.targetType, report.targetId, note)
    }

    suspend fun publishAnnouncement(adminName: String, title: String, body: String, category: String): Result<Unit> = runCatching {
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
        appendAuditLog(adminName, "ANNOUNCEMENT_PUBLISHED", "ANNOUNCEMENT", docRef.id, title)
    }

    suspend fun toggleAnnouncementActive(adminName: String, announcementId: String, active: Boolean): Result<Unit> = runCatching {
        db.collection("globalAnnouncements").document(announcementId).update("active", active).await()
        appendAuditLog(adminName, if (active) "ANNOUNCEMENT_ACTIVATED" else "ANNOUNCEMENT_ARCHIVED", "ANNOUNCEMENT", announcementId, "Toggle active=$active")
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
                "latestVersionName" to settings.latestVersionName.trim().take(32).ifBlank { "1.0.0" },
                "minSupportedVersionCode" to settings.minSupportedVersionCode.coerceAtLeast(1L),
                "updateDownloadUrl" to settings.updateDownloadUrl.trim().take(500),
                "updateReleaseNotes" to settings.updateReleaseNotes.trim().take(1000),
                "forceUpdate" to settings.forceUpdate,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        appendAuditLog(adminName, "APP_CONFIG_UPDATED", "CONFIG", "global", "Updated global platform controls & app version config")
    }

    private suspend fun appendAuditLog(
        adminName: String,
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
