package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AppUpdateManager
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
import com.example.ui.components.CircleErrorCard
import com.example.ui.components.CircleLoadingState
import com.example.ui.components.RolePill
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ClassicNavy
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.SuperAdminViewModel

private enum class AdminConsoleTab(val title: String) {
    OVERVIEW("Overview"),
    ADMIN_ROLES("Admin Roles"),
    USERS("Users"),
    POSTS("Posts"),
    COMMUNITIES("Communities"),
    MODERATION("Reports"),
    NOTICES("Notices"),
    CONTROLS("Controls"),
    AUDIT_LOG("Audit Log")
}

@Composable
fun SuperAdminScreen(
    adminUid: String,
    adminName: String,
    accessLevel: AdminAccessLevel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    if (accessLevel is AdminAccessLevel.None) {
        Scaffold(
            topBar = {
                Surface(color = ClassicNavy) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("super_admin_back")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Text("Access Restricted", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    }
                }
            }
        ) { pad ->
            Box(
                modifier = Modifier.fillMaxSize().padding(pad).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                CircleErrorCard("Your account does not hold an active Circle administrative role.")
            }
        }
        return
    }

    val roleKey = when (accessLevel) {
        is AdminAccessLevel.OwnerSuperAdmin -> "OWNER"
        is AdminAccessLevel.CoSuperAdmin -> "CO_${accessLevel.assignment.updatedAt?.seconds ?: 0L}"
        is AdminAccessLevel.AppController -> "CTRL_${accessLevel.assignment.updatedAt?.seconds ?: 0L}"
        AdminAccessLevel.None -> "NONE"
    }

    val adminVm: SuperAdminViewModel = viewModel(
        key = "super_admin_${adminUid}_$roleKey",
        factory = SuperAdminViewModel.provideFactory(adminUid, adminName, accessLevel)
    )

    val adminRolesState by adminVm.adminRolesState.collectAsStateWithLifecycle()
    val usersState by adminVm.allUsersState.collectAsStateWithLifecycle()
    val recentPostsState by adminVm.recentPostsState.collectAsStateWithLifecycle()
    val communitiesState by adminVm.allCommunitiesState.collectAsStateWithLifecycle()
    val reportsState by adminVm.allReportsState.collectAsStateWithLifecycle()
    val announcementsState by adminVm.allAnnouncementsState.collectAsStateWithLifecycle()
    val auditLogsState by adminVm.auditLogsState.collectAsStateWithLifecycle()
    val settings by adminVm.appSettingsState.collectAsStateWithLifecycle()
    val feedback by adminVm.feedback.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        if (!feedback.isNullOrBlank()) {
            snackbarHostState.showSnackbar(feedback!!)
            adminVm.clearFeedback()
        }
    }

    val visibleTabs = remember(adminVm) {
        buildList {
            add(AdminConsoleTab.OVERVIEW)
            if (adminVm.canManageRoles) add(AdminConsoleTab.ADMIN_ROLES)
            if (adminVm.canViewUsers) add(AdminConsoleTab.USERS)
            if (adminVm.canModeratePosts) add(AdminConsoleTab.POSTS)
            if (adminVm.canManageCommunities || adminVm.isOwnerSuperAdmin) add(AdminConsoleTab.COMMUNITIES)
            if (adminVm.canViewReports) add(AdminConsoleTab.MODERATION)
            if (adminVm.canManageAnnouncements) add(AdminConsoleTab.NOTICES)
            if (adminVm.canManageControls) add(AdminConsoleTab.CONTROLS)
            if (adminVm.canViewAuditLogs) add(AdminConsoleTab.AUDIT_LOG)
        }
    }

    var selectedTabIndex by remember(visibleTabs) { mutableIntStateOf(0) }
    val activeTab = visibleTabs.getOrElse(selectedTabIndex) { AdminConsoleTab.OVERVIEW }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(color = ClassicNavy) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("super_admin_back")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = ChampagneGold)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(adminVm.roleDisplayTitle, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(
                                "$adminName · ${adminVm.roleBadgeLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFF6ECDA)
                            )
                        }
                    }
                    ScrollableTabRow(
                        selectedTabIndex = selectedTabIndex.coerceIn(0, (visibleTabs.size - 1).coerceAtLeast(0)),
                        containerColor = ClassicNavy,
                        contentColor = Color.White,
                        edgePadding = 12.dp
                    ) {
                        visibleTabs.forEachIndexed { idx, tab ->
                            Tab(
                                selected = selectedTabIndex == idx,
                                onClick = { selectedTabIndex = idx },
                                text = { Text(tab.title, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (activeTab) {
                AdminConsoleTab.OVERVIEW -> AdminOverviewTab(usersState, communitiesState, reportsState, adminRolesState, adminVm)
                AdminConsoleTab.ADMIN_ROLES -> AdminRolesManagementTab(adminRolesState, usersState, adminVm)
                AdminConsoleTab.USERS -> AdminUsersTab(usersState, adminVm)
                AdminConsoleTab.POSTS -> AdminPostsModerationTab(recentPostsState, adminVm)
                AdminConsoleTab.COMMUNITIES -> AdminCommunitiesTab(communitiesState, adminVm)
                AdminConsoleTab.MODERATION -> AdminModerationTab(reportsState, adminVm)
                AdminConsoleTab.NOTICES -> AdminAnnouncementsTab(announcementsState, adminVm)
                AdminConsoleTab.CONTROLS -> AdminControlsTab(settings, adminVm)
                AdminConsoleTab.AUDIT_LOG -> AdminAuditLogTab(auditLogsState)
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    usersState: UiState<List<UserProfile>>,
    communitiesState: UiState<List<Community>>,
    reportsState: UiState<List<SafetyReport>>,
    adminRolesState: UiState<List<AdminRoleAssignment>>,
    adminVm: SuperAdminViewModel
) {
    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val communities = (communitiesState as? UiState.Success)?.data ?: emptyList()
    val reports = (reportsState as? UiState.Success)?.data ?: emptyList()
    val roles = (adminRolesState as? UiState.Success)?.data ?: emptyList()

    val activeUsers = users.count { it.status == "ACTIVE" }
    val suspendedUsers = users.count { it.status == "SUSPENDED" }
    val bannedUsers = users.count { it.status == "BANNED" }
    val activeCommunities = communities.count { it.status == "ACTIVE" }
    val totalPosts = communities.sumOf { it.postCount }
    val pendingReports = reports.count { it.status == "PENDING" }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Platform Health & Governance", style = MaterialTheme.typography.headlineMedium)

        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Active Access Tier: ${adminVm.roleBadgeLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (adminVm.isOwnerSuperAdmin) {
                            "Primary Owner Authority · ${roles.count { it.active }} active delegated admins · Protected from demotion/ban."
                        } else {
                            "Delegated server-verified role · Actions are permission-gated and logged to the immutable Audit Log."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            AdminStatCard("Total Users", "${users.size}", "$activeUsers active", Modifier.weight(1f))
            AdminStatCard("Moderation", "${suspendedUsers + bannedUsers}", "$suspendedUsers susp · $bannedUsers ban", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            AdminStatCard("Communities", "${communities.size}", "$activeCommunities active", Modifier.weight(1f))
            AdminStatCard("Posts & Reports", "$totalPosts", "$pendingReports pending reports", Modifier.weight(1f))
        }

        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Live Metrics Distribution", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(14.dp))
                val metrics = listOf(
                    Triple("Active Users", activeUsers.toFloat(), EmeraldSuccess),
                    Triple("Communities", communities.size.toFloat(), ClassicNavy),
                    Triple("Posts", totalPosts.toFloat(), ChampagneGold),
                    Triple("Reports", reports.size.toFloat(), CrimsonError)
                )
                val maxVal = metrics.maxOfOrNull { it.second }?.coerceAtLeast(1f) ?: 1f
                Canvas(modifier = Modifier.fillMaxWidth().height(130.dp)) {
                    val barCount = metrics.size
                    val slotWidth = size.width / barCount
                    val barWidth = slotWidth * 0.48f
                    metrics.forEachIndexed { idx, (_, value, color) ->
                        val h = (value / maxVal) * (size.height - 16f)
                        val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(x, size.height - h.coerceAtLeast(8f)),
                            size = Size(barWidth, h.coerceAtLeast(8f)),
                            cornerRadius = CornerRadius(12f, 12f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    metrics.forEach { (label, v, _) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${v.toInt()}", style = MaterialTheme.typography.titleSmall)
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminRolesManagementTab(
    adminRolesState: UiState<List<AdminRoleAssignment>>,
    usersState: UiState<List<UserProfile>>,
    adminVm: SuperAdminViewModel
) {
    var searchQuery by remember { mutableStateOf("") }
    var editingAssignment by remember { mutableStateOf<AdminRoleAssignment?>(null) }

    val activeRoles = (adminRolesState as? UiState.Success)?.data ?: emptyList()
    val allUsers = (usersState as? UiState.Success)?.data ?: emptyList()

    if (editingAssignment != null) {
        val initial = editingAssignment!!
        var roleType by remember(initial) { mutableStateOf(initial.role) }
        var moderatePosts by remember(initial) { mutableStateOf(initial.moderatePosts) }
        var moderateComments by remember(initial) { mutableStateOf(initial.moderateComments) }
        var reviewReports by remember(initial) { mutableStateOf(initial.reviewReports) }
        var viewReports by remember(initial) { mutableStateOf(initial.viewReports) }
        var issueWarnings by remember(initial) { mutableStateOf(initial.issueWarnings) }
        var suspendUsers by remember(initial) { mutableStateOf(initial.suspendUsers) }
        var reviewReportedUsers by remember(initial) { mutableStateOf(initial.reviewReportedUsers) }
        var manageCommunities by remember(initial) { mutableStateOf(initial.manageCommunities) }
        var manageAnnouncements by remember(initial) { mutableStateOf(initial.manageAnnouncements) }
        var reviewModerationActivity by remember(initial) { mutableStateOf(initial.reviewModerationActivity) }

        AlertDialog(
            onDismissRequest = { editingAssignment = null },
            title = { Text("Configure Admin Role: ${initial.targetDisplayName}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "@${initial.targetUsername} · ${initial.targetEmail}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Role Tier", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = roleType == AdminRoleType.CO_SUPER_ADMIN,
                            onClick = {
                                roleType = AdminRoleType.CO_SUPER_ADMIN
                                moderatePosts = true
                                moderateComments = true
                                reviewReports = true
                                viewReports = true
                                issueWarnings = true
                                suspendUsers = true
                                reviewReportedUsers = true
                                manageCommunities = true
                                manageAnnouncements = true
                                reviewModerationActivity = true
                            },
                            label = { Text("Co-Super Admin") }
                        )
                        FilterChip(
                            selected = roleType == AdminRoleType.APP_CONTROLLER,
                            onClick = {
                                roleType = AdminRoleType.APP_CONTROLLER
                                moderatePosts = true
                                moderateComments = true
                                reviewReports = true
                                viewReports = true
                                issueWarnings = true
                                suspendUsers = false
                                reviewReportedUsers = true
                                manageCommunities = false
                                manageAnnouncements = false
                                reviewModerationActivity = false
                            },
                            label = { Text("App Controller") }
                        )
                    }
                    Text(
                        text = "Granular Permissions (Primary Owner controls like Ban, Delete Community, Role Delegation & App Updates remain locked to Owner Super Admin):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PermissionToggleRow("Moderate Posts (Remove violating posts)", moderatePosts) { moderatePosts = it }
                    PermissionToggleRow("Moderate Comments", moderateComments) { moderateComments = it }
                    PermissionToggleRow("View Safety Reports", viewReports) { viewReports = it }
                    PermissionToggleRow("Resolve / Dismiss Reports", reviewReports) { reviewReports = it }
                    PermissionToggleRow("Review Reported Users", reviewReportedUsers) { reviewReportedUsers = it }
                    PermissionToggleRow("Issue User Warnings", issueWarnings) { issueWarnings = it }
                    PermissionToggleRow("Suspend / Restore Users", suspendUsers) { suspendUsers = it }
                    PermissionToggleRow("Manage Communities (Suspend / Override)", manageCommunities) { manageCommunities = it }
                    PermissionToggleRow("Manage Global Announcements", manageAnnouncements) { manageAnnouncements = it }
                    PermissionToggleRow("View Moderation Audit Logs", reviewModerationActivity) { reviewModerationActivity = it }
                }
            },
            confirmButton = {
                Button(onClick = {
                    adminVm.assignAdminRole(
                        initial.copy(
                            role = roleType,
                            active = true,
                            moderatePosts = moderatePosts,
                            moderateComments = moderateComments,
                            reviewReports = reviewReports,
                            viewReports = viewReports,
                            issueWarnings = issueWarnings,
                            suspendUsers = suspendUsers,
                            reviewReportedUsers = reviewReportedUsers,
                            manageCommunities = manageCommunities,
                            manageAnnouncements = manageAnnouncements,
                            reviewModerationActivity = reviewModerationActivity
                        )
                    )
                    editingAssignment = null
                }) { Text("Save Role") }
            },
            dismissButton = {
                TextButton(onClick = { editingAssignment = null }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("3-Tier Admin Hierarchy", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Only the primary Owner Super Admin can appoint Co-Super Admins or App Controllers, adjust their permissions, or revoke access immediately.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = ClassicNavy),
                border = BorderStroke(1.dp, ChampagneGold)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = ChampagneGold)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tier 1 · Primary Owner Super Admin", style = MaterialTheme.typography.titleSmall, color = Color(0xFFF6ECDA), fontWeight = FontWeight.Bold)
                        Text("Protected root authority. Cannot be demoted, suspended, banned, or revoked by any delegated role.", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                    }
                }
            }
        }

        item {
            Text("Active Delegated Admins (${activeRoles.count { it.active }})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        val currentActive = activeRoles.filter { it.active }
        if (currentActive.isEmpty()) {
            item {
                Text(
                    "No Co-Super Admins or App Controllers assigned yet. Search any user below to delegate scoped permissions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(currentActive, key = { it.targetUid }) { role ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(role.targetDisplayName.ifBlank { role.targetUid }, style = MaterialTheme.typography.titleMedium)
                                Text("@${role.targetUsername} · ${role.targetEmail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            RolePill(if (role.role == AdminRoleType.CO_SUPER_ADMIN) "CO_ADMIN" else "CONTROLLER")
                        }
                        val perms = buildList {
                            if (role.moderatePosts) add("Posts")
                            if (role.moderateComments) add("Comments")
                            if (role.viewReports || role.reviewReports) add("Reports")
                            if (role.issueWarnings) add("Warnings")
                            if (role.suspendUsers) add("Suspend")
                            if (role.manageCommunities) add("Communities")
                            if (role.manageAnnouncements) add("Notices")
                            if (role.reviewModerationActivity) add("Audit")
                        }
                        Text(
                            text = "Permissions: ${if (perms.isEmpty()) "Read-Only" else perms.joinToString(" · ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { editingAssignment = role }) { Text("Edit Permissions") }
                            OutlinedButton(
                                onClick = { adminVm.revokeAdminRole(role.targetUid, role.targetDisplayName.ifBlank { role.targetUid }) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) { Text("Revoke Role") }
                        }
                    }
                }
            }
        }

        item {
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Text("Assign Role to User", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search user by name, @username, or email...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_role_user_search")
            )
        }

        val candidates = allUsers.filter { user ->
            !adminVm.isProtectedOwner(user) &&
                (searchQuery.isBlank() ||
                    user.displayName.contains(searchQuery, true) ||
                    user.username.contains(searchQuery, true) ||
                    user.email.contains(searchQuery, true))
        }.take(25)

        items(candidates, key = { "cand_${it.userId}" }) { user ->
            val existing = activeRoles.firstOrNull { it.targetUid == user.userId && it.active }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("@${user.username} · ${user.email}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = {
                            editingAssignment = existing ?: AdminRoleAssignment(
                                targetUid = user.userId,
                                targetDisplayName = user.displayName,
                                targetUsername = user.username,
                                targetEmail = user.email,
                                role = AdminRoleType.APP_CONTROLLER,
                                active = true,
                                viewReports = true,
                                reviewReports = true,
                                moderatePosts = true,
                                moderateComments = true,
                                reviewReportedUsers = true,
                                issueWarnings = true
                            )
                        }
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (existing != null) "Manage" else "Assign")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun AdminPostsModerationTab(
    recentPostsState: UiState<List<SocialPost>>,
    adminVm: SuperAdminViewModel
) {
    var query by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<SocialPost?>(null) }
    var reason by remember { mutableStateOf("") }

    if (deleteTarget != null) {
        val post = deleteTarget!!
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Remove Post by ${post.authorName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = post.caption.ifBlank { "(Media post)" }.take(180),
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(300) },
                        label = { Text("Moderation Reason (logged)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        adminVm.deleteSocialPost(post.id, reason)
                        deleteTarget = null
                        reason = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Remove Post") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Filter posts by author or caption...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        when (recentPostsState) {
            is UiState.Loading -> CircleLoadingState("Loading recent social posts...")
            is UiState.Error -> CircleErrorCard(recentPostsState.message)
            is UiState.Success -> {
                val filtered = recentPostsState.data.filter {
                    query.isBlank() || it.authorName.contains(query, true) || it.caption.contains(query, true)
                }
                if (filtered.isEmpty()) {
                    Text("No matching posts found.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(filtered, key = { it.id }) { post ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(post.authorName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("@${post.authorUsername} · ${formatTimestampShort(post.createdAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        RolePill(post.postType)
                                    }
                                    if (post.caption.isNotBlank()) {
                                        Text(post.caption, style = MaterialTheme.typography.bodySmall, maxLines = 4)
                                    }
                                    Text("${post.likeCount} likes · ${post.commentCount} comments · ${post.audience}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (adminVm.canModeratePosts) {
                                        OutlinedButton(
                                            onClick = { deleteTarget = post },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Remove Violating Post")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStatCard(title: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminUsersTab(usersState: UiState<List<UserProfile>>, adminVm: SuperAdminViewModel) {
    var query by remember { mutableStateOf("") }
    // Triple: (user, newStatus, issueWarningOnly)
    var actionTarget by remember { mutableStateOf<Triple<UserProfile, String, Boolean>?>(null) }
    var reasonInput by remember { mutableStateOf("") }

    if (actionTarget != null) {
        val (user, newStatus, warnOnly) = actionTarget!!
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = {
                Text(
                    if (warnOnly) "Issue Warning to ${user.displayName}"
                    else "Confirm: Set ${user.displayName} to $newStatus"
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This action is recorded in the immutable Admin Audit Log.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { reasonInput = it.take(300) },
                        label = { Text("Moderation Reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val warn = warnOnly || newStatus == "SUSPENDED" || newStatus == "BANNED"
                    adminVm.moderateUser(user.userId, newStatus, warn, reasonInput)
                    actionTarget = null
                    reasonInput = ""
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { actionTarget = null }) { Text("Cancel") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search users by username, name, or UID...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        when (usersState) {
            is UiState.Loading -> CircleLoadingState("Loading users...")
            is UiState.Error -> CircleErrorCard(usersState.message)
            is UiState.Success -> {
                val filtered = usersState.data.filter {
                    query.isBlank() || it.username.contains(query, true) || it.displayName.contains(query, true) || it.userId.contains(query, true)
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.userId }) { user ->
                        val isOwner = adminVm.isProtectedOwner(user)
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, if (isOwner) ChampagneGold else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                                        Text("@${user.username} · ${user.email}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("UID: ${user.userId}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily)
                                        Text("Joined: ${formatTimestampShort(user.createdAt)} · Warnings: ${user.warningCount}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (isOwner) RolePill("OWNER")
                                        RolePill(user.status)
                                    }
                                }
                                if (isOwner) {
                                    Text(
                                        text = "Protected Primary Owner account — cannot be warned, suspended, or banned.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (adminVm.canWarnUsers) {
                                            OutlinedButton(onClick = { actionTarget = Triple(user, user.status, true) }) {
                                                Text("Warn")
                                            }
                                        }
                                        if (adminVm.canSuspendUsers && user.status != "ACTIVE") {
                                            Button(onClick = { actionTarget = Triple(user, "ACTIVE", false) }) { Text("Restore") }
                                        }
                                        if (adminVm.canSuspendUsers && user.status != "SUSPENDED") {
                                            OutlinedButton(onClick = { actionTarget = Triple(user, "SUSPENDED", false) }) { Text("Suspend") }
                                        }
                                        if (adminVm.canBanUsers && user.status != "BANNED") {
                                            OutlinedButton(
                                                onClick = { actionTarget = Triple(user, "BANNED", false) },
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                            ) {
                                                Text("Ban")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminCommunitiesTab(communitiesState: UiState<List<Community>>, adminVm: SuperAdminViewModel) {
    var query by remember { mutableStateOf("") }
    var confirmAction by remember { mutableStateOf<Pair<Community, String>?>(null) }
    var reason by remember { mutableStateOf("") }

    if (confirmAction != null) {
        val (comm, action) = confirmAction!!
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text("Confirm $action: ${comm.name}") },
            text = { OutlinedTextField(value = reason, onValueChange = { reason = it.take(300) }, label = { Text("Reason") }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                Button(onClick = {
                    adminVm.moderateCommunity(comm.id, action, reason)
                    confirmAction = null
                    reason = ""
                }) { Text("Confirm $action") }
            },
            dismissButton = { TextButton(onClick = { confirmAction = null }) { Text("Cancel") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search communities...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        when (communitiesState) {
            is UiState.Loading -> CircleLoadingState("Loading communities...")
            is UiState.Error -> CircleErrorCard(communitiesState.message)
            is UiState.Success -> {
                val filtered = communitiesState.data.filter {
                    query.isBlank() || it.name.contains(query, true) || it.category.contains(query, true)
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(filtered, key = { it.id }) { comm ->
                        Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(comm.name, style = MaterialTheme.typography.titleMedium)
                                        Text("Owner: ${comm.ownerName} · ${comm.memberCount} members · ${comm.postCount} posts", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        RolePill(comm.visibility)
                                        if (comm.adminOnlyMode) RolePill("ADMIN_ONLY")
                                        RolePill(comm.status)
                                    }
                                }
                                if (adminVm.canManageCommunities) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(onClick = {
                                            adminVm.overrideCommunityPermissions(
                                                communityId = comm.id,
                                                adminOnlyMode = !comm.adminOnlyMode,
                                                allowMembersToAddMembers = comm.allowMembersToAddMembers
                                            )
                                        }) {
                                            Text(if (comm.adminOnlyMode) "Allow All Chat" else "Force Admin-Only")
                                        }
                                        if (comm.status == "ACTIVE") OutlinedButton(onClick = { confirmAction = comm to "SUSPEND" }) { Text("Suspend") }
                                        else Button(onClick = { confirmAction = comm to "RESTORE" }) { Text("Restore") }
                                        if (adminVm.canDeleteCommunities) {
                                            OutlinedButton(onClick = { confirmAction = comm to "DELETE" }, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                                                Text("Delete")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminModerationTab(reportsState: UiState<List<SafetyReport>>, adminVm: SuperAdminViewModel) {
    when (reportsState) {
        is UiState.Loading -> CircleLoadingState("Loading safety moderation queue...")
        is UiState.Error -> Box(Modifier.padding(16.dp)) { CircleErrorCard(reportsState.message) }
        is UiState.Success -> {
            if (reportsState.data.isEmpty()) {
                Box(Modifier.padding(24.dp)) {
                    Text("No safety reports in the queue. Private conversations remain strictly private unless reported.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(reportsState.data, key = { it.id }) { rep ->
                        Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("${rep.targetType} Report", style = MaterialTheme.typography.titleMedium)
                                    RolePill(rep.status)
                                }
                                Text("Reporter: ${rep.reporterName}", style = MaterialTheme.typography.labelSmall)
                                Text("Target: ${rep.targetSummary}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text("Reason: ${rep.reason}", style = MaterialTheme.typography.bodySmall)
                                if (!rep.appealText.isNullOrBlank()) {
                                    Text("User Appeal: ${rep.appealText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                if (adminVm.canReviewReports || adminVm.canModeratePosts) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (adminVm.canModeratePosts && (rep.targetType == "POST" || rep.targetType == "VIDEO")) {
                                            Button(onClick = { adminVm.resolveReport(rep, "RESOLVED", "Content removed for policy violation", removePost = true) }) {
                                                Text("Remove Content")
                                            }
                                        }
                                        if (adminVm.canReviewReports) {
                                            OutlinedButton(onClick = { adminVm.resolveReport(rep, "RESOLVED", "Reviewed and actioned") }) { Text("Resolve") }
                                            TextButton(onClick = { adminVm.resolveReport(rep, "DISMISSED", "No policy violation found") }) { Text("Dismiss") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminAnnouncementsTab(
    announcementsState: UiState<List<GlobalAnnouncement>>,
    adminVm: SuperAdminViewModel
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("NOTICE") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Broadcast Global Announcement", style = MaterialTheme.typography.titleLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("NOTICE", "UPDATE", "MAINTENANCE").forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it.take(120) }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it.take(2000) }, label = { Text("Announcement Message") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            adminVm.publishAnnouncement(title, body, category)
                            title = ""
                            body = ""
                        },
                        enabled = title.trim().length >= 2 && body.trim().length >= 2,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Publish to All Users") }
                }
            }
        }
        val list = (announcementsState as? UiState.Success)?.data ?: emptyList()
        items(list, key = { it.id }) { ann ->
            Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("${ann.category} · ${ann.title}", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = ann.active, onCheckedChange = { adminVm.toggleAnnouncement(ann.id, it) })
                    }
                    Text(ann.body, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun AdminControlsTab(settings: AppSettings, adminVm: SuperAdminViewModel) {
    var regEnabled by remember(settings) { mutableStateOf(settings.registrationsEnabled) }
    var commEnabled by remember(settings) { mutableStateOf(settings.communityCreationEnabled) }
    var maintMode by remember(settings) { mutableStateOf(settings.maintenanceMode) }
    var maintMsg by remember(settings) { mutableStateOf(settings.maintenanceMessage) }
    var maxComm by remember(settings) { mutableStateOf(settings.maxCommunitiesPerUser.toString()) }
    var maxUpload by remember(settings) { mutableStateOf(settings.maxUploadSizeKb.toString()) }
    var rateLimit by remember(settings) { mutableStateOf(settings.rateLimitPostsPerHour.toString()) }
    var latestVersionName by remember(settings) { mutableStateOf(settings.latestVersionName) }
    var latestVersionCode by remember(settings) { mutableStateOf(settings.latestVersionCode.toString()) }
    var minSupportedVersionCode by remember(settings) { mutableStateOf(settings.minSupportedVersionCode.toString()) }
    var updateUrl by remember(settings) { mutableStateOf(settings.updateDownloadUrl) }
    var updateNotes by remember(settings) { mutableStateOf(settings.updateReleaseNotes) }
    var forceUpdate by remember(settings) { mutableStateOf(settings.forceUpdate) }
    val trimmedUrl = updateUrl.trim()
    val urlError = trimmedUrl.isNotBlank() && !AppUpdateManager.isValidHttpsUrl(trimmedUrl)

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Global App Controls", style = MaterialTheme.typography.headlineMedium)
        Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Allow New Registrations", modifier = Modifier.weight(1f))
                    Switch(checked = regEnabled, onCheckedChange = { regEnabled = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Allow Community Creation", modifier = Modifier.weight(1f))
                    Switch(checked = commEnabled, onCheckedChange = { commEnabled = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Maintenance Mode Banner", modifier = Modifier.weight(1f))
                    Switch(checked = maintMode, onCheckedChange = { maintMode = it })
                }
                OutlinedTextField(value = maintMsg, onValueChange = { maintMsg = it.take(400) }, label = { Text("Maintenance Message") }, modifier = Modifier.fillMaxWidth())
                HorizontalDivider()
                OutlinedTextField(value = maxComm, onValueChange = { maxComm = it.filter(Char::isDigit).take(3) }, label = { Text("Max Communities per User") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = maxUpload, onValueChange = { maxUpload = it.filter(Char::isDigit).take(5) }, label = { Text("Max Upload Size (KB)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = rateLimit, onValueChange = { rateLimit = it.filter(Char::isDigit).take(3) }, label = { Text("Spam Rate Limit (Posts/Hour)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                HorizontalDivider()
                Text("In-App Update Release (Firestore: appConfig/global)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Installed build: v${AppUpdateManager.currentVersionName} (Code ${AppUpdateManager.currentVersionCode}). Set Latest Version Code higher than installed build to notify users.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = latestVersionName,
                        onValueChange = { latestVersionName = it.take(24) },
                        label = { Text("Latest Version") },
                        placeholder = { Text("1.1.0") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = latestVersionCode,
                        onValueChange = { latestVersionCode = it.filter(Char::isDigit).take(6) },
                        label = { Text("Latest Code") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = minSupportedVersionCode,
                    onValueChange = { minSupportedVersionCode = it.filter(Char::isDigit).take(6) },
                    label = { Text("Minimum Supported Version Code") },
                    supportingText = { Text("Builds below this code will see a mandatory update prompt.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = updateUrl,
                    onValueChange = { updateUrl = it.take(500) },
                    label = { Text("HTTPS APK / Release Download URL") },
                    placeholder = { Text("https://github.com/<owner>/<repo>/releases/download/v1.1.0/circle.apk") },
                    isError = urlError,
                    supportingText = {
                        if (urlError) {
                            Text("URL must start with https:// and include a valid domain.")
                        } else {
                            Text("Direct .apk URLs download and install in-app; release pages open in browser.")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = updateNotes,
                    onValueChange = { updateNotes = it.take(1000) },
                    label = { Text("Release Notes (one bullet per line)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Force Mandatory Update", modifier = Modifier.weight(1f))
                    Switch(checked = forceUpdate, onCheckedChange = { forceUpdate = it })
                }
                Button(
                    onClick = {
                        adminVm.saveAppSettings(
                            settings.copy(
                                registrationsEnabled = regEnabled,
                                communityCreationEnabled = commEnabled,
                                maintenanceMode = maintMode,
                                maintenanceMessage = maintMsg,
                                maxCommunitiesPerUser = maxComm.toLongOrNull() ?: 10L,
                                maxUploadSizeKb = maxUpload.toLongOrNull() ?: 300L,
                                rateLimitPostsPerHour = rateLimit.toLongOrNull() ?: 30L,
                                latestVersionName = latestVersionName.trim().ifBlank { "1.1.0" },
                                latestVersionCode = latestVersionCode.toLongOrNull() ?: 2L,
                                minSupportedVersionCode = minSupportedVersionCode.toLongOrNull() ?: 1L,
                                updateDownloadUrl = trimmedUrl,
                                updateReleaseNotes = updateNotes.trim(),
                                forceUpdate = forceUpdate
                            )
                        )
                    },
                    enabled = !urlError,
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) { Text("Save Global Controls") }
            }
        }
    }
}

@Composable
private fun AdminAuditLogTab(auditLogsState: UiState<List<AdminAuditLog>>) {
    when (auditLogsState) {
        is UiState.Loading -> CircleLoadingState("Loading immutable audit log...")
        is UiState.Error -> Box(Modifier.padding(16.dp)) { CircleErrorCard(auditLogsState.message) }
        is UiState.Success -> {
            if (auditLogsState.data.isEmpty()) {
                Box(Modifier.padding(24.dp)) { Text("No administrative actions logged yet.") }
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(auditLogsState.data, key = { it.id }) { log ->
                        Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(log.action, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFamily)
                                    Text(formatTimestampShort(log.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("Target: ${log.targetType} (${log.targetId})", style = MaterialTheme.typography.bodySmall)
                                Text("Reason: ${log.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Admin: ${log.adminName} (${log.adminRole}) · Result: ${log.result}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}
