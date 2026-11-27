package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.model.AdminAuditLog
import com.example.data.model.AppSettings
import com.example.data.model.Community
import com.example.data.model.GlobalAnnouncement
import com.example.data.model.SafetyReport
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.SuperAdminRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "SuperAdminVM"

class SuperAdminViewModel(
    private val adminUid: String,
    private val adminName: String,
    private val repo: SuperAdminRepository
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    val allUsersState: StateFlow<UiState<List<UserProfile>>> =
        repo.observeAllUsers(adminUid).toAdminStateFlow("users")

    val allCommunitiesState: StateFlow<UiState<List<Community>>> =
        repo.observeAllCommunities(adminUid).toAdminStateFlow("communities")

    val allReportsState: StateFlow<UiState<List<SafetyReport>>> =
        repo.observeAllReports(adminUid).toAdminStateFlow("reports")

    val allAnnouncementsState: StateFlow<UiState<List<GlobalAnnouncement>>> =
        repo.observeAllAnnouncements(adminUid).toAdminStateFlow("announcements")

    val auditLogsState: StateFlow<UiState<List<AdminAuditLog>>> =
        repo.observeAuditLogs(adminUid).toAdminStateFlow("auditLogs")

    val appSettingsState: StateFlow<AppSettings> =
        repo.observeGlobalSettings(adminUid)
            .catch { error ->
                val fe = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fe == null && error is CancellationException) throw error
                emit(AppSettings())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppSettings())

    fun clearFeedback() { _feedback.value = null }

    fun moderateUser(targetUid: String, newStatus: String, warn: Boolean, reason: String) {
        viewModelScope.launch {
            repo.moderateUser(adminName, targetUid, newStatus, warn, reason)
                .onSuccess { _feedback.value = "User updated to $newStatus (logged to audit history)." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update user." }
        }
    }

    fun moderateCommunity(communityId: String, action: String, reason: String) {
        viewModelScope.launch {
            repo.moderateCommunity(adminName, communityId, action, reason)
                .onSuccess { _feedback.value = "Community action $action completed." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to moderate community." }
        }
    }

    fun overrideCommunityPermissions(
        communityId: String,
        adminOnlyMode: Boolean,
        allowMembersToAddMembers: Boolean
    ) {
        viewModelScope.launch {
            repo.overrideCommunityPermissions(adminName, communityId, adminOnlyMode, allowMembersToAddMembers)
                .onSuccess { _feedback.value = "Community permission override applied." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update community permissions." }
        }
    }

    fun resolveReport(report: SafetyReport, status: String, note: String, removePost: Boolean = false) {
        viewModelScope.launch {
            repo.resolveReport(adminName, report, status, note, removePost)
                .onSuccess { _feedback.value = "Report marked as $status." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to resolve report." }
        }
    }

    fun publishAnnouncement(title: String, body: String, category: String) {
        viewModelScope.launch {
            repo.publishAnnouncement(adminName, title, body, category)
                .onSuccess { _feedback.value = "Global announcement published." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to publish announcement." }
        }
    }

    fun toggleAnnouncement(announcementId: String, active: Boolean) {
        viewModelScope.launch {
            repo.toggleAnnouncementActive(adminName, announcementId, active)
                .onSuccess { _feedback.value = if (active) "Announcement activated." else "Announcement archived." }
                .onFailure { _feedback.value = it.localizedMessage ?: "Failed to update announcement." }
        }
    }

    fun saveAppSettings(settings: AppSettings) {
        viewModelScope.launch {
            repo.saveAppSettings(adminName, settings)
                .onSuccess { _feedback.value = "Global app controls saved." }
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
        fun provideFactory(adminUid: String, adminName: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SuperAdminViewModel(adminUid, adminName, SuperAdminRepository(db))
            }
        }
    }
}
