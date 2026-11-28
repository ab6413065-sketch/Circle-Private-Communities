package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.data.model.AppSettings
import com.example.data.model.Community
import com.example.data.model.SafetyReport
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

@Composable
fun SuperAdminScreen(
    adminUid: String,
    adminName: String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val adminVm: SuperAdminViewModel = viewModel(
        key = "super_admin_$adminUid",
        factory = SuperAdminViewModel.provideFactory(adminUid, adminName)
    )

    val usersState by adminVm.allUsersState.collectAsStateWithLifecycle()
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

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Overview", "Users", "Communities", "Moderation", "Notices", "Controls", "Audit Log")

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
                        Column {
                            Text("SUPER ADMIN DASHBOARD", style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text("ABU HURAIRA KHAN · Verified Server Governance", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF6ECDA))
                        }
                    }
                    ScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = ClassicNavy,
                        contentColor = Color.White,
                        edgePadding = 12.dp
                    ) {
                        tabs.forEachIndexed { idx, title ->
                            Tab(
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                                text = { Text(title, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("admin_tab_$idx")
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (selectedTab) {
                0 -> AdminOverviewTab(usersState, communitiesState, reportsState)
                1 -> AdminUsersTab(usersState, adminVm)
                2 -> AdminCommunitiesTab(communitiesState, adminVm)
                3 -> AdminModerationTab(reportsState, adminVm)
                4 -> AdminAnnouncementsTab(announcementsState, adminVm)
                5 -> AdminControlsTab(settings, adminVm)
                6 -> AdminAuditLogTab(auditLogsState)
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    usersState: UiState<List<UserProfile>>,
    communitiesState: UiState<List<Community>>,
    reportsState: UiState<List<SafetyReport>>
) {
    val users = (usersState as? UiState.Success)?.data ?: emptyList()
    val communities = (communitiesState as? UiState.Success)?.data ?: emptyList()
    val reports = (reportsState as? UiState.Success)?.data ?: emptyList()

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
        Text("Platform Health Overview", style = MaterialTheme.typography.headlineMedium)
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
    var actionTarget by remember { mutableStateOf<Pair<UserProfile, String>?>(null) }
    var reasonInput by remember { mutableStateOf("") }

    if (actionTarget != null) {
        val (user, newStatus) = actionTarget!!
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text("Confirm: Set ${user.displayName} to $newStatus") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This action is recorded in the immutable Admin Audit Log.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = reasonInput, onValueChange = { reasonInput = it.take(300) }, label = { Text("Moderation Reason") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val warn = newStatus == "SUSPENDED" || newStatus == "BANNED"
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
                        Card(shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                                        Text("@${user.username} · ${user.email}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("UID: ${user.userId}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFamily)
                                        Text("Joined: ${formatTimestampShort(user.createdAt)} · Warnings: ${user.warningCount}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    RolePill(user.status)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (user.status != "ACTIVE") Button(onClick = { actionTarget = user to "ACTIVE" }) { Text("Restore") }
                                    if (user.status != "SUSPENDED") OutlinedButton(onClick = { actionTarget = user to "SUSPENDED" }) { Text("Suspend") }
                                    if (user.status != "BANNED") {
                                        OutlinedButton(onClick = { actionTarget = user to "BANNED" }, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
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
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (rep.targetType == "POST" && !rep.communityId.isNullOrBlank()) {
                                        Button(onClick = { adminVm.resolveReport(rep, "RESOLVED", "Post removed for policy violation", removePost = true) }) { Text("Remove Post") }
                                    }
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

@Composable
private fun AdminAnnouncementsTab(
    announcementsState: UiState<List<com.example.data.model.GlobalAnnouncement>>,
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
    val urlError = trimmedUrl.isNotBlank() && !com.example.core.AppUpdateManager.isValidHttpsUrl(trimmedUrl)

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
                    text = "Installed build: v${com.example.core.AppUpdateManager.currentVersionName} (Code ${com.example.core.AppUpdateManager.currentVersionCode}). Set Latest Version Code higher than installed build to notify users.",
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
                    placeholder = { Text("https://github.com/<owner>/<repo>/releases/latest") },
                    isError = urlError,
                    supportingText = {
                        if (urlError) {
                            Text("URL must start with https:// and include a valid domain.")
                        } else {
                            Text("Paste your official GitHub Release or direct HTTPS APK link.")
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
                                latestVersionName = latestVersionName.trim().ifBlank { "1.0.0" },
                                latestVersionCode = latestVersionCode.toLongOrNull() ?: 1L,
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
private fun AdminAuditLogTab(auditLogsState: UiState<List<com.example.data.model.AdminAuditLog>>) {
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
                                Text("Admin: ${log.adminName} · Result: ${log.result}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}
