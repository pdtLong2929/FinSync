package com.finsync.mobile.ui.groups

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.ExpenseGroup
import com.finsync.mobile.domain.model.GroupExpense
import com.finsync.mobile.domain.model.GroupInvitation
import com.finsync.mobile.domain.model.GroupMember
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LiquidTokens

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

    if (isLoading && group == null) {
        LiquidPage(title = "Group Details", onBack = onBack, backTestTag = "group-details-back") {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = LiquidTokens.violet,
                        modifier = Modifier.testTag("group-details-loading"),
                    )
                }
            }
        }
        return
    }

    if (group == null) {
        LiquidPage(title = "Group Details", onBack = onBack, backTestTag = "group-details-back") {
            item {
                FinanceCard {
                    Text(error ?: "Group not available.", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        return
    }

    val isOwner = group.currentUserRole == "OWNER"

    LiquidPage(
        title = group.name,
        onBack = onBack,
        backTestTag = "group-details-back",
        trailing = {
            StatusPill(group.currentUserRole, accent = isOwner)
        },
    ) {
        error?.let { err ->
            item {
                FinanceCard {
                    Text(err, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("group-details-error"))
                }
            }
        }

        if (group.archived) {
            item {
                FinanceCard(emphasized = true, modifier = Modifier.testTag("group-archived-banner")) {
                    Text(
                        "This group is archived and read-only.",
                        color = LiquidTokens.expenseLight,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        item {
            LiquidCard(modifier = Modifier.fillMaxWidth().testTag("group-shared-wallet-card"), foil = true) {
                Text(group.sharedWallet.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
                Text(
                    "${group.sharedWallet.currency} ${group.sharedWallet.balance}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = LiquidTokens.ink,
                )
                Text(
                    "Currency: ${group.currency} • Your role: ${group.currentUserRole}",
                    style = MaterialTheme.typography.bodySmall,
                    color = LiquidTokens.mutedLight,
                )
                if (!group.archived && onAddExpense != null) {
                    ChromeButton(
                        onClick = onAddExpense,
                        modifier = Modifier.fillMaxWidth().testTag("group-add-expense-button"),
                    ) {
                        Text("Add expense")
                    }
                }
                if (onOpenBalances != null) {
                    MetalOutlineButton(
                        onClick = onOpenBalances,
                        modifier = Modifier.fillMaxWidth().testTag("group-open-balances-button"),
                    ) {
                        Text("Balances & settlements")
                    }
                }
            }
        }

        if (isOwner) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().testTag("group-owner-controls"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!group.archived) {
                        ChromeButton(
                            onClick = { showAddGuestDialog = true },
                            modifier = Modifier.weight(1f).testTag("group-add-guest-button"),
                        ) {
                            Text("Add guest")
                        }
                        MetalOutlineButton(
                            onClick = { onCreateInvitation(null) },
                            modifier = Modifier.weight(1f).testTag("group-create-invite-button"),
                        ) {
                            Text("Invite")
                        }
                        MetalOutlineButton(
                            onClick = onArchiveGroup,
                            modifier = Modifier.weight(1f).testTag("group-archive-button"),
                        ) {
                            Text("Archive")
                        }
                    } else {
                        ChromeButton(
                            onClick = onRestoreGroup,
                            modifier = Modifier.fillMaxWidth().testTag("group-restore-button"),
                        ) {
                            Text("Restore group")
                        }
                    }
                }
            }
        }

        latestInvitationToken?.let { token ->
            item {
                FinanceCard(emphasized = true, modifier = Modifier.fillMaxWidth().testTag("group-latest-token-card")) {
                    Text("New invitation token (copy now):", fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                    Text(token, color = LiquidTokens.violet, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("group-latest-token"))
                }
            }
        }

        item {
            Text("Members", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
        }

        group.members.forEach { member ->
            item(key = "member:${member.id}") {
                MemberCard(
                    member = member,
                    isViewerOwner = isOwner && !group.archived,
                    onInviteGuest = { onCreateInvitation(member.id.toLongOrNull()) },
                    onMakeOwner = { onTransferOwnership(member.id) },
                    onRemove = { onRemoveMember(member.id) },
                )
            }
        }

        if (expenses.isNotEmpty()) {
            item {
                Text("Expenses", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
            }
            expenses.forEach { exp ->
                item(key = "expense:${exp.id}") {
                    LiquidCard(modifier = Modifier.fillMaxWidth().testTag("group-expense-${exp.id}")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(exp.title, fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                            Text("${exp.amount.currency} ${exp.amount.amount}", fontWeight = FontWeight.Bold, color = LiquidTokens.expenseLight)
                        }
                        Text(
                            "${exp.expenseDate} • ${exp.splitMode} • ${exp.paidByDisplayName ?: "Shared fund"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = LiquidTokens.mutedLight,
                        )
                    }
                }
            }
        }

        if (isOwner && invitations.isNotEmpty()) {
            item {
                Text("Invitations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
            }
            invitations.forEach { inv ->
                item(key = "invitation:${inv.id}") {
                    LiquidCard(modifier = Modifier.fillMaxWidth().testTag("group-invite-${inv.id}")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Uses: ${inv.useCount}/${inv.maxUses}", color = LiquidTokens.ink)
                                Text(
                                    if (inv.revoked) "Revoked" else "Expires: ${inv.expiresAt}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LiquidTokens.mutedLight,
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
        MetalDialog(
            onDismissRequest = { showAddGuestDialog = false },
            title = { Text("Add Guest Member", style = MaterialTheme.typography.titleLarge, color = LiquidTokens.ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChromeTextField(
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
                ChromeButton(
                    onClick = {
                        if (guestName.isBlank()) {
                            guestError = "Display name is required."
                            return@ChromeButton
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
    LiquidCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("group-member-${member.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(member.displayName, fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(member.role, accent = member.role == "OWNER")
                if (member.isGuest) {
                    StatusPill("GUEST", warning = true)
                }
                if (member.status != "ACTIVE") {
                    StatusPill(member.status, error = true)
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
