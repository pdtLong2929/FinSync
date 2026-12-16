package com.finsync.mobile.ui.groups

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.ExpenseGroup
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.DockTokens
import com.finsync.mobile.ui.theme.LiquidTokens
import com.finsync.mobile.ui.theme.Space

@Composable
fun GroupListScreen(
    state: GroupUiState,
    onLoadGroups: () -> Unit,
    onCreateGroup: (name: String, currency: String, description: String?) -> Unit,
    onSelectGroup: (ExpenseGroup) -> Unit,
    onOpenJoinInvitation: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.liquidAtmosphere(),
        containerColor = Color.Transparent,
        topBar = {
            LiquidTopHeader(
                title = "Expense Groups",
                onBack = onBack,
                backTestTag = "groups-back",
                trailing = {
                    MetalOutlineButton(
                        onClick = onOpenJoinInvitation,
                        modifier = Modifier.testTag("groups-join-button"),
                    ) {
                        Text("Join")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = LiquidTokens.violet,
                contentColor = DockTokens.onAction,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("groups-create-fab"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create group")
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(
                        color = LiquidTokens.violet,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag("groups-loading"),
                    )
                }
                state.error != null && state.groups.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        FinanceCard {
                            Text(state.error, color = MaterialTheme.colorScheme.error)
                            ChromeButton(onClick = onLoadGroups) { Text("Retry") }
                        }
                    }
                }
                state.groups.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(20.dp)
                            .testTag("groups-empty-state"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        LiquidCard(foil = true) {
                            Text("No groups yet", style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
                            Text(
                                "Create a group to track shared expenses or join with an invitation token.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LiquidTokens.mutedLight,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChromeButton(
                                    onClick = { showCreateDialog = true },
                                    modifier = Modifier.weight(1f).testTag("groups-create-first"),
                                ) {
                                    Text("Create group")
                                }
                                MetalOutlineButton(
                                    onClick = onOpenJoinInvitation,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text("Join with invitation")
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = Space.medium),
                        contentPadding = PaddingValues(top = Space.small, bottom = Space.fabClearance),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.groups, key = { it.id }) { group ->
                            GroupCard(
                                group = group,
                                onClick = { onSelectGroup(group) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateGroupDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, currency, description ->
                onCreateGroup(name, currency, description)
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun GroupCard(
    group: ExpenseGroup,
    onClick: () -> Unit,
) {
    LiquidCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("group-card-${group.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(group.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(group.currentUserRole, accent = group.currentUserRole == "OWNER")
                if (group.archived) {
                    StatusPill("ARCHIVED", warning = true)
                }
            }
        }
        group.description?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
        }
        HorizontalDivider(color = LiquidTokens.lineLight)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Shared fund: ${group.currency} ${group.sharedWallet.balance}", style = MaterialTheme.typography.bodyMedium, color = LiquidTokens.ink)
            Text("${group.members.count { it.status == "ACTIVE" }} active members", style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
        }
    }
}

@Composable
private fun CreateGroupDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String?) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf("VND") }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    MetalDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Expense Group", style = MaterialTheme.typography.titleLarge, color = LiquidTokens.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChromeTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Group name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("group-name-input"),
                )
                ChromeTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    modifier = Modifier.fillMaxWidth().testTag("group-description-input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("VND", "USD").forEach { cur ->
                        FilterChip(
                            selected = currency == cur,
                            onClick = { currency = cur },
                            label = { Text(cur) },
                            modifier = Modifier.testTag("group-currency-$cur"),
                        )
                    }
                }
                validationError?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("group-validation-error"),
                    )
                }
            }
        },
        confirmButton = {
            ChromeButton(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        validationError = "Group name is required."
                        return@ChromeButton
                    }
                    onCreate(trimmed, currency, description.trim().ifEmpty { null })
                },
                modifier = Modifier.testTag("group-save-button"),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
