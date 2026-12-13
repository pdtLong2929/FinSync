package com.finsync.mobile.ui.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.ExpenseGroup
import com.finsync.mobile.domain.model.GroupExpense
import com.finsync.mobile.domain.model.GroupInvitation
import com.finsync.mobile.domain.model.GroupMember

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailsScreen(
    group: ExpenseGroup?,
    invitations: List<GroupInvitation>,
    latestInvitationToken: String?,
    isLoading: Boolean,
    error: String?,
    onAddGuestMember: (String) -> Unit,
    onCreateInvitation: (targetMemberId: Long?) -> Unit,
    onRevokeInvitation: (invitationId: String) -> Unit,
    onArchiveGroup: () -> Unit,
    onRestoreGroup: () -> Unit,
    onRemoveMember: (memberId: String) -> Unit,
    onTransferOwnership: (memberId: String) -> Unit,
    onBack: () -> Unit,
    expenses: List<GroupExpense> = emptyList(),
    onAddExpense: (() -> Unit)? = null,
    onOpenBalances: (() -> Unit)? = null,
) {
    var showAddGuestDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(group?.name ?: "Group Details") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("group-details-back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (isLoading && group == null) {
            Column(
                modifier = Modifier.padding(innerPadding).fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(modifier = Modifier.testTag("group-details-loading"))
            }
            return@Scaffold
        }

        if (group == null) {
            Column(
                modifier = Modifier.padding(innerPadding).fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(error ?: "Group not available.", color = MaterialTheme.colorScheme.error)
            }
            return@Scaffold
        }

        val isOwner = group.currentUserRole == "OWNER"

        LazyColumn(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            error?.let { err ->
                item {
                    Text(err, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("group-details-error"))
                }
            }

            if (group.archived) {
                item {
                    Card(modifier = Modifier.fillMaxWidth().testTag("group-archived-banner")) {
                        Text(
                            "This group is archived and read-only.",
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }

            // Shared wallet summary
            item {
                Card(modifier = Modifier.fillMaxWidth().testTag("group-shared-wallet-card")) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(group.sharedWallet.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${group.sharedWallet.currency} ${group.sharedWallet.balance}",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text("Currency: ${group.currency} • Your role: ${group.currentUserRole}")
                        if (!group.archived && onAddExpense != null) {
                            Button(
                                onClick = onAddExpense,
                                modifier = Modifier.testTag("group-add-expense-button"),
                            ) {
                                Text("Add expense")
                            }
                        }
                        if (onOpenBalances != null) {
                            OutlinedButton(
                                onClick = onOpenBalances,
                                modifier = Modifier.testTag("group-open-balances-button"),
                            ) {
                                Text("Balances & settlements")
                            }
                        }
                    }
                }
            }

            // Role-gated Owner controls
            if (isOwner) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().testTag("group-owner-controls"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!group.archived) {
                            Button(
                                onClick = { showAddGuestDialog = true },
                                modifier = Modifier.testTag("group-add-guest-button"),
                            ) {
                                Text("Add guest")
                            }
                            OutlinedButton(
                                onClick = { onCreateInvitation(null) },
                                modifier = Modifier.testTag("group-create-invite-button"),
                            ) {
                                Text("Invite")
                            }
                            OutlinedButton(
                                onClick = onArchiveGroup,
                                modifier = Modifier.testTag("group-archive-button"),
                            ) {
                                Text("Archive")
                            }
                        } else {
                            Button(
                                onClick = onRestoreGroup,
                                modifier = Modifier.testTag("group-restore-button"),
                            ) {
                                Text("Restore group")
                            }
                        }
                    }
                }
            }

            latestInvitationToken?.let { token ->
                item {
                    Card(modifier = Modifier.fillMaxWidth().testTag("group-latest-token-card")) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("New invitation token (copy now):", fontWeight = FontWeight.SemiBold)
                            Text(token, modifier = Modifier.testTag("group-latest-token"))
                        }
                    }
                }
            }

            item {
                Text("Members", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }

            items(group.members, key = { "member:${it.id}" }) { member ->
                MemberCard(
                    member = member,
                    isViewerOwner = isOwner && !group.archived,
                    onInviteGuest = { onCreateInvitation(member.id.toLongOrNull()) },
                    onMakeOwner = { onTransferOwnership(member.id) },
                    onRemove = { onRemoveMember(member.id) },
                )
            }

            if (expenses.isNotEmpty()) {
                item {
                    Text("Expenses", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                items(expenses, key = { "expense:${it.id}" }) { exp ->
                    Card(modifier = Modifier.fillMaxWidth().testTag("group-expense-${exp.id}")) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(exp.title, fontWeight = FontWeight.SemiBold)
                                Text("${exp.amount.currency} ${exp.amount.amount}")
                            }
                            Text(
                                "${exp.expenseDate} • ${exp.splitMode} • ${exp.paidByDisplayName ?: "Shared fund"}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }

            if (isOwner && invitations.isNotEmpty()) {
                item {
                    Text("Invitations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                items(invitations, key = { "invitation:${it.id}" }) { inv ->
                    Card(modifier = Modifier.fillMaxWidth().testTag("group-invite-${inv.id}")) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Uses: ${inv.useCount}/${inv.maxUses}")
                                Text(
                                    if (inv.revoked) "Revoked" else "Expires: ${inv.expiresAt}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            if (!inv.revoked && !group.archived) {
                                TextButton(
                                    onClick = { onRevokeInvitation(inv.id) },
                                    modifier = Modifier.testTag("group-revoke-invite-${inv.id}"),
                                ) {
                                    Text("Revoke", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddGuestDialog) {
        var guestName by rememberSaveable { mutableStateOf("") }
        var guestError by rememberSaveable { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAddGuestDialog = false },
            title = { Text("Add Guest Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = guestName,
                        onValueChange = { guestName = it },
                        label = { Text("Display name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("guest-name-input"),
                    )
                    guestError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (guestName.isBlank()) {
                            guestError = "Display name is required."
                            return@Button
                        }
                        onAddGuestMember(guestName.trim())
                        showAddGuestDialog = false
                    },
                    modifier = Modifier.testTag("guest-save-button"),
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddGuestDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun MemberCard(
    member: GroupMember,
    isViewerOwner: Boolean,
    onInviteGuest: () -> Unit,
    onMakeOwner: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("group-member-${member.id}"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(member.displayName, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Badge { Text(member.role) }
                    if (member.isGuest) {
                        Badge(containerColor = MaterialTheme.colorScheme.tertiary) { Text("GUEST") }
                    }
                    if (member.status != "ACTIVE") {
                        Badge(containerColor = MaterialTheme.colorScheme.secondary) { Text(member.status) }
                    }
                }
            }
            if (isViewerOwner && member.status == "ACTIVE" && member.role != "OWNER") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (member.isGuest) {
                        TextButton(
                            onClick = onInviteGuest,
                            modifier = Modifier.testTag("member-invite-guest-${member.id}"),
                        ) {
                            Text("Link via invite")
                        }
                    } else {
                        TextButton(
                            onClick = onMakeOwner,
                            modifier = Modifier.testTag("member-make-owner-${member.id}"),
                        ) {
                            Text("Make owner")
                        }
                    }
                    TextButton(
                        onClick = onRemove,
                        modifier = Modifier.testTag("member-remove-${member.id}"),
                    ) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
