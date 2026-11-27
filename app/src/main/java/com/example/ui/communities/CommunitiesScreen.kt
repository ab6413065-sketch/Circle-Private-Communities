package com.example.ui.communities

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.data.model.UserMembership
import com.example.ui.components.CircleEmptyState
import com.example.ui.components.CircleErrorCard
import com.example.ui.components.CircleLoadingState
import com.example.ui.components.CommunityCoverBanner
import com.example.ui.components.RolePill
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.CircleViewModel

@Composable
fun CommunitiesScreen(
    viewModel: CircleViewModel,
    initialInviteCode: String? = null,
    onConsumeInitialInvite: () -> Unit = {},
    onOpenCommunity: (String) -> Unit,
    onNavigateToCreateCommunity: () -> Unit
) {
    val membershipsState by viewModel.membershipsState.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var showJoinDialog by remember { mutableStateOf(false) }
    var joinByInviteLink by remember { mutableStateOf(true) }
    var joinInput by remember { mutableStateOf("") }

    LaunchedEffect(initialInviteCode) {
        if (!initialInviteCode.isNullOrBlank()) {
            joinByInviteLink = true
            joinInput = initialInviteCode
            showJoinDialog = true
            onConsumeInitialInvite()
        }
    }

    if (showJoinDialog) {
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("Join a Private Circle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Enter a valid invitation link or community passcode. Access keys are verified via SHA-256 hash—passcodes are never exposed in plain text.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = joinByInviteLink,
                            onClick = { joinByInviteLink = true },
                            label = { Text("Invite Link") },
                            leadingIcon = { Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("join_method_invite")
                        )
                        FilterChip(
                            selected = !joinByInviteLink,
                            onClick = { joinByInviteLink = false },
                            label = { Text("Passcode") },
                            leadingIcon = { Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.testTag("join_method_passcode")
                        )
                    }
                    OutlinedTextField(
                        value = joinInput,
                        onValueChange = { joinInput = it },
                        label = { Text(if (joinByInviteLink) "Invite Link or Code" else "Community Passcode") },
                        placeholder = {
                            Text(
                                if (joinByInviteLink) "https://circle.app/invite/CIR-XXXX-XXXX"
                                else "XXXX-XXXX",
                                fontFamily = JetBrainsMonoFamily
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("join_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val code = joinInput.trim()
                        showJoinDialog = false
                        viewModel.joinCommunity(code, isInviteLink = joinByInviteLink) { commId ->
                            joinInput = ""
                            onOpenCommunity(commId)
                        }
                    },
                    enabled = joinInput.trim().length >= 6,
                    modifier = Modifier.testTag("confirm_join_button")
                ) {
                    Text("Verify & Join")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) { Text("Cancel") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Communities", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Public hubs & invite-only private circles",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showJoinDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("open_join_dialog_button")
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Join")
                        }
                        Button(
                            onClick = onNavigateToCreateCommunity,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("create_community_shortcut")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New")
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search your communities...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().testTag("communities_search_input")
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        when (val state = membershipsState) {
            is UiState.Loading -> CircleLoadingState("Loading your communities...")
            is UiState.Error -> Box(Modifier.padding(16.dp)) { CircleErrorCard(state.message) }
            is UiState.Success -> {
                val filtered = state.data.filter {
                    searchQuery.isBlank() ||
                        it.communityName.contains(searchQuery, ignoreCase = true) ||
                        it.category.contains(searchQuery, ignoreCase = true)
                }
                if (state.data.isEmpty()) {
                    Box(Modifier.padding(16.dp)) {
                        CircleEmptyState(
                            title = "No Circles Joined Yet",
                            subtitle = "Create a community for your family, studio, or team—or enter an invitation link / passcode to join an existing one.",
                            actionLabel = "Join with Invite or Passcode",
                            onAction = { showJoinDialog = true }
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(filtered, key = { it.communityId }) { membership ->
                            CommunityTelegramRow(
                                membership = membership,
                                onClick = { onOpenCommunity(membership.communityId) }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 76.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityTelegramRow(
    membership: UserMembership,
    onClick: () -> Unit
) {
    val isPublic = membership.visibility == "PUBLIC"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("community_card_${membership.communityId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(48.dp)) {
            CommunityCoverBanner(
                coverPreset = membership.coverPreset,
                coverData = null,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(18.dp).align(Alignment.BottomEnd)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPublic) Icons.Default.Public else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (isPublic) EmeraldSuccess else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    membership.communityName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                RolePill(membership.role)
            }
            Text(
                "${membership.category} · ${if (isPublic) "Public" else "Private"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.Default.ChevronRight, contentDescription = "Open community", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
