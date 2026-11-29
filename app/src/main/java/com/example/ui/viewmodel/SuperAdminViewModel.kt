package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.model.AdminAccessLevel
import com.example.data.model.AdminAuditLog
import com.example.data.model.AdminRoleAssignment
import com.example.data.model.AdminRoleType
import com.example.data.model.AppSettings
import com.example.data.model.Community
import com.example.data.model.GlobalAnnouncement
import com.example.data.model.SafetyReport
import com.example.data.model.SocialPost
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.SuperAdminRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "SuperAdminVM"

class SuperAdminViewModel(
    private val adminUid: String,
    private val adminName: String,
    val accessLevel: AdminAccessLevel,
    private val repo: SuperAdminRepository
) : ViewModel() {

    val isOwnerSuperAdmin: Boolean = accessLevel is AdminAccessLevel.OwnerSuperAdmin

    val delegatedAssignment: AdminRoleAssignment? = when (accessLevel) {
        is AdminAccessLevel.CoSuperAdmin -> accessLevel.assignment
        is AdminAccessLevel.AppController -> accessLevel.assignment
        else -> null
    }

    val roleCode: String = when (accessLevel) {
        is AdminAccessLevel.OwnerSuperAdmin -> AdminRoleType.SUPER_ADMIN
        is AdminAccessLevel.CoSuperAdmin -> AdminRoleType.CO_SUPER_ADMIN
        is AdminAccessLevel.AppController -> AdminRoleType.APP_CONTROLLER
        AdminAccessLevel.None -> "NONE"
    }

    val roleDisplayTitle: String = when (accessLevel) {
        is AdminAccessLevel.OwnerSuperAdmin -> "SUPER ADMIN DASHBOARD"
        is AdminAccessLevel.CoSuperAdmin -> "CO-SUPER ADMIN CONSOLE"
        is AdminAccessLevel.AppController -> "APP CONTROLLER CONSOLE"
        AdminAccessLevel.None -> "ACCESS RESTRICTED"
    }

    val roleBadgeLabel: String = when (accessLevel) {
        is AdminAccessLevel.OwnerSuperAdmin -> "OWNER SUPER ADMIN"
        is AdminAccessLevel.CoSuperAdmin -> "CO-SUPER ADMIN"
        is AdminAccessLevel.AppController -> "APP CONTROLLER"
        AdminAccessLevel.None -> "RESTRICTED"
    }

    // Permission checks aligned with zero-trust firestore.rules
    val canManageRoles: Boolean = isOwnerSuperAdmin
    val canManageControls: Boolean = isOwnerSuperAdmin
    val canBanUsers: Boolean = isOwnerSuperAdmin
    val canDeleteCommunities: Boolean = isOwnerSuperAdmin
    val canViewUsers: Boolean = isOwnerSuperAdmin ||
        delegatedAssignment?.reviewReportedUsers == true ||
        delegatedAssignment?.issueWarnings == true ||
        delegatedAssignment?.suspendUsers == true
    val canWarnUsers: Boolean = isOwnerSuperAdmin || delegatedAssignment?.issueWarnings == true
    val canSuspendUsers: Boolean = isOwnerSuperAdmin || delegatedAssignment?.suspendUsers == true
    val canManageCommunities: Boolean = isOwnerSuperAdmin || delegatedAssignment?.manageCommunities == true
    val canViewReports: Boolean = isOwnerSuperAdmin ||
        delegatedAssignment?.viewReports == true ||
        delegatedAssignment?.reviewReports == true
    val canReviewReports: Boolean = isOwnerSuperAdmin || delegatedAssignment?.reviewReports == true
    val canModeratePosts: Boolean = isOwnerSuperAdmin || delegatedAssignment?.moderatePosts == true
    val canModerateComments: Boolean = isOwnerSuperAdmin || delegatedAssignment?.moderateComments == true
    val canManageAnnouncements: Boolean = isOwnerSuperAdmin || delegatedAssignment?.manageAnnouncements == true
    val canViewAuditLogs: Boolean = isOwnerSuperAdmin || delegatedAssignment?.reviewModerationActivity == true

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    val adminRolesState: StateFlow<UiState<List<AdminRoleAssignment>>> =
        if (canManageRoles) repo.observeAdminRoles().toAdminStateFlow("adminRoles")
        else flowOf<UiState<List<AdminRoleAssignment>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val allUsersState: StateFlow<UiState<List<UserProfile>>> =
        if (canViewUsers) repo.observeAllUsers(adminUid).toAdminStateFlow("users")
        else flowOf<UiState<List<UserProfile>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val allCommunitiesState: StateFlow<UiState<List<Community>>> =
        if (canManageCommunities || isOwnerSuperAdmin) repo.observeAllCommunities(adminUid).toAdminStateFlow("communities")
        else flowOf<UiState<List<Community>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val allReportsState: StateFlow<UiState<List<SafetyReport>>> =
        if (canViewReports) repo.observeAllReports(adminUid).toAdminStateFlow("reports")
        else flowOf<UiState<List<SafetyReport>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val recentPostsState: StateFlow<UiState<List<SocialPost>>> =
        if (canModeratePosts || canViewReports) repo.observeRecentSocialPosts().toAdminStateFlow("socialPosts")
        else flowOf<UiState<List<SocialPost>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val allAnnouncementsState: StateFlow<UiState<List<GlobalAnnouncement>>> =
        if (canManageAnnouncements) repo.observeAllAnnouncements(adminUid).toAdminStateFlow("announcements")
        else flowOf<UiState<List<GlobalAnnouncement>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val auditLogsState: StateFlow<UiState<List<AdminAuditLog>>> =
        if (canViewAuditLogs) repo.observeAuditLogs(adminUid).toAdminStateFlow("auditLogs")
        else flowOf<UiState<List<AdminAuditLog>>>(UiState.Success(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val appSettingsState: StateFlow<AppSettings> =
        if (canManageControls) {
            repo.observeGlobalSettings(adminUid)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(AppSettings())
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppSettings())
        } else {
            flowOf(AppSettings()).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppSettings())
        }

    fun isProtectedOwner(user: UserProfile): Boolean = repo.isProtectedOwnerProfile(user)

    fun clearFeedback() { _feedback.value = null }

    fun assignAdminRole(assignment: AdminRoleAssignment) {
        if (!canManageRoles) {
            _feedback.value = "Only the primary Owner Super Admin can manage admin roles."
            return
        }
        viewModelScope.launch {
            repo.assignAdminRole(adminName, assignment)
                .onSuccess {
                    val label = if (assignment.role == AdminRoleType.CO_SUPER_ADMIN) "Co-Super Admin" else "App Controller"
                    _feedback.value = "${assignment.targetDisplayName} updated as $label."
                }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to save role assignment." }
        }
    }

    fun revokeAdminRole(targetUid: String, targetName: String) {
        if (!canManageRoles) {
            _feedback.value = "Only the primary Owner Super Admin can revoke admin roles."
            return
        }
        viewModelScope.launch {
            repo.revokeAdminRole(adminName, targetUid, targetName)
                .onSuccess { _feedback.value = "Revoked delegated admin access for $targetName." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to revoke role." }
        }
    }

    fun moderateUser(targetUid: String, newStatus: String, warn: Boolean, reason: String) {
        if (newStatus == "BANNED" && !canBanUsers) {
            _feedback.value = "Only the Owner Super Admin can permanently ban accounts."
            return
        }
        if ((newStatus == "SUSPENDED" || newStatus == "ACTIVE") && !warn && !canSuspendUsers) {
            _feedback.value = "Your role does not include Suspend Users permission."
            return
        }
        if (warn && !canWarnUsers && !canSuspendUsers) {
            _feedback.value = "Your role does not include Issue Warnings permission."
            return
        }
        viewModelScope.launch {
            repo.moderateUser(adminName, roleCode, targetUid, newStatus, warn, reason)
                .onSuccess {
                    val msg = if (warn && newStatus == "ACTIVE") {
                        "Warning issued and recorded in audit log."
                    } else {
                        "User updated to $newStatus (logged to audit history)."
                    }
                    _feedback.value = msg
                }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update user." }
        }
    }

    fun deleteSocialPost(postId: String, reason: String) {
        if (!canModeratePosts) {
            _feedback.value = "Your role does not include Moderate Posts permission."
            return
        }
        viewModelScope.launch {
            repo.deleteSocialPostAsAdmin(adminName, roleCode, postId, reason)
                .onSuccess { _feedback.value = "Post removed and recorded in audit log." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to remove post." }
        }
    }

    fun moderateCommunity(communityId: String, action: String, reason: String) {
        if (action == "DELETE" && !canDeleteCommunities) {
            _feedback.value = "Only the Owner Super Admin can permanently delete communities."
            return
        }
        if (!canManageCommunities) {
            _feedback.value = "Your role does not include Manage Communities permission."
            return
        }
        viewModelScope.launch {
            repo.moderateCommunity(adminName, roleCode, communityId, action, reason)
                .onSuccess { _feedback.value = "Community action $action completed." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to moderate community." }
        }
    }

    fun overrideCommunityPermissions(
        communityId: String,
        adminOnlyMode: Boolean,
        allowMembersToAddMembers: Boolean
    ) {
        if (!canManageCommunities) {
            _feedback.value = "Your role does not include Manage Communities permission."
            return
        }
        viewModelScope.launch {
            repo.overrideCommunityPermissions(adminName, roleCode, communityId, adminOnlyMode, allowMembersToAddMembers)
                .onSuccess { _feedback.value = "Community permission override applied." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update community permissions." }
        }
    }

    fun resolveReport(report: SafetyReport, status: String, note: String, removePost: Boolean = false) {
        if (!canReviewReports && !canModeratePosts) {
            _feedback.value = "Your role does not include Review Reports permission."
            return
        }
        viewModelScope.launch {
            repo.resolveReport(adminName, roleCode, report, status, note, removePost && canModeratePosts)
                .onSuccess { _feedback.value = "Report marked as $status." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to resolve report." }
        }
    }

    fun publishAnnouncement(title: String, body: String, category: String) {
        if (!canManageAnnouncements) {
            _feedback.value = "Your role does not include Manage Announcements permission."
            return
        }
        viewModelScope.launch {
            repo.publishAnnouncement(adminName, roleCode, title, body, category)
                .onSuccess { _feedback.value = "Global announcement published." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to publish announcement." }
        }
    }

    fun toggleAnnouncement(announcementId: String, active: Boolean) {
        if (!canManageAnnouncements) {
            _feedback.value = "Your role does not include Manage Announcements permission."
            return
        }
        viewModelScope.launch {
            repo.toggleAnnouncementActive(adminName, roleCode, announcementId, active)
                .onSuccess { _feedback.value = if (active) "Announcement activated." else "Announcement archived." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update announcement." }
        }
    }

    fun saveAppSettings(settings: AppSettings) {
        if (!canManageControls) {
            _feedback.value = "Only the Owner Super Admin can modify global app controls & updates."
            return
        }
        viewModelScope.launch {
            repo.saveAppSettings(adminName, settings)
                .onSuccess { _feedback.value = "Global app controls & release version saved." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to save settings." }
        }
    }

    private fun <T> Flow<T>.toAdminStateFlow(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fe == null && error is CancellationException) throw error
                val root = fe ?: error
                Log.w(TAG, "Admin stream error ($label)", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    companion object {
        fun provideFactory(
            adminUid: String,
            adminName: String,
            accessLevel: AdminAccessLevel
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), app.getString(R.string.firestore_database_id))
                SuperAdminViewModel(adminUid, adminName, accessLevel, SuperAdminRepository(db))
            }
        }
    }
}
