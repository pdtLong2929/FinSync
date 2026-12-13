package com.finsync.mobile.ui.wallets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.TransferDraft
import com.finsync.mobile.domain.model.Wallet

@Composable
fun TransferScreen(
    state: TransferUiState,
    onPreview: (TransferDraft) -> Unit,
    onConfirm: () -> Unit,
    onCancelReview: () -> Unit,
    onDismissMessage: () -> Unit,
    onBack: () -> Unit,
    onDraftChanged: (TransferDraft) -> Unit = {},
) {
    val activeWallets = state.wallets.filterNot(Wallet::archived)
    val initialDraft = remember(state.draft, activeWallets) {
        val source = activeWallets.firstOrNull { it.id == state.draft.fromWalletId }
            ?: activeWallets.firstOrNull()
        val destination = activeWallets.firstOrNull {
            it.id == state.draft.toWalletId && it.id != source?.id && it.currency == source?.currency
        } ?: activeWallets.firstOrNull {
            it.id != source?.id && it.currency == source?.currency
        } ?: activeWallets.firstOrNull { it.id != source?.id }
        state.draft.copy(
            fromWalletId = source?.id.orEmpty(),
            toWalletId = destination?.id.orEmpty(),
            currency = source?.currency ?: state.draft.currency,
        )
    }
    var draft by remember(initialDraft) { mutableStateOf(initialDraft) }
    var localPreview by remember(state.preview, draft) { mutableStateOf(state.preview) }
    var sourceMenuExpanded by remember { mutableStateOf(false) }
    var destinationMenuExpanded by remember { mutableStateOf(false) }

    fun changeDraft(updated: TransferDraft) {
        draft = updated
        localPreview = null
        onDraftChanged(updated)
    }

    val source = activeWallets.firstOrNull { it.id == draft.fromWalletId }
    val destination = activeWallets.firstOrNull { it.id == draft.toWalletId }
    val canReview = source != null &&
        destination != null &&
        source.id != destination.id &&
        source.currency == destination.currency &&
        draft.amount.isNotBlank() &&
        draft.transferDate.isNotBlank()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBack) { Text("Back") }
            Text("Transfer between wallets", fontWeight = FontWeight.Bold)
        }
        state.error?.let { Text(it) }
        state.message?.let {
            Text(it)
            OutlinedButton(onClick = onDismissMessage) { Text("Dismiss") }
        }

        Text("From wallet")
        OutlinedButton(onClick = { sourceMenuExpanded = true }) {
            Text(source?.let { "${it.name} (${it.currency})" } ?: "Choose source wallet")
        }
        DropdownMenu(
            expanded = sourceMenuExpanded,
            onDismissRequest = { sourceMenuExpanded = false },
        ) {
            activeWallets.forEach { wallet ->
                DropdownMenuItem(
                    text = { Text("${wallet.name} (${wallet.currency})") },
                    onClick = {
                        val nextDestination = activeWallets.firstOrNull {
                            it.id != wallet.id && it.currency == wallet.currency
                        }
                        changeDraft(
                            draft.copy(
                                fromWalletId = wallet.id,
                                toWalletId = nextDestination?.id.orEmpty(),
                                currency = wallet.currency,
                            ),
                        )
                        sourceMenuExpanded = false
                    },
                )
            }
        }

        Text("To wallet")
        OutlinedButton(onClick = { destinationMenuExpanded = true }) {
            Text(destination?.let { "${it.name} (${it.currency})" } ?: "Choose destination wallet")
        }
        DropdownMenu(
            expanded = destinationMenuExpanded,
            onDismissRequest = { destinationMenuExpanded = false },
        ) {
            activeWallets.filter { it.id != source?.id && it.currency == source?.currency }
                .forEach { wallet ->
                    DropdownMenuItem(
                        text = { Text("${wallet.name} (${wallet.currency})") },
                        onClick = {
                            changeDraft(
                                draft.copy(toWalletId = wallet.id, currency = wallet.currency),
                            )
                            destinationMenuExpanded = false
                        },
                    )
                }
        }

        OutlinedTextField(
            value = draft.amount,
            onValueChange = { changeDraft(draft.copy(amount = it)) },
            label = { Text("Amount") },
            modifier = Modifier.fillMaxWidth().testTag("transfer-amount"),
            singleLine = true,
        )
        OutlinedTextField(
            value = draft.transferDate,
            onValueChange = { changeDraft(draft.copy(transferDate = it)) },
            label = { Text("Transfer date (YYYY-MM-DD)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        if (localPreview == null) {
            Button(
                onClick = { onPreview(draft) },
                enabled = canReview && !state.isBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.isBusy) "Loading preview..." else "Review transfer")
            }
        } else {
            val preview = localPreview!!
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Review transfer", fontWeight = FontWeight.Bold)
                    Text("Source before: ${preview.sourceBalanceBefore.amount} ${preview.sourceBalanceBefore.currency}")
                    Text("Source after: ${preview.sourceBalanceAfter.amount} ${preview.sourceBalanceAfter.currency}")
                    Text(
                        "Destination before: ${preview.destinationBalanceBefore.amount} " +
                            preview.destinationBalanceBefore.currency,
                    )
                    Text(
                        "Destination after: ${preview.destinationBalanceAfter.amount} " +
                            preview.destinationBalanceAfter.currency,
                    )
                    preview.message?.let { Text(it) }
                }
            }
            Button(
                onClick = onConfirm,
                enabled = preview.canConfirm && !state.isBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.isBusy) "Confirming..." else "Confirm transfer")
            }
            OutlinedButton(
                onClick = {
                    localPreview = null
                    onCancelReview()
                },
                enabled = !state.isBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Cancel review")
            }
        }

        if (state.isLoading) {
            Text("Loading transfer history...")
        }
        state.historyError?.let { Text(it) }
        if (state.transfers.isNotEmpty()) {
            Text("Recent transfers", fontWeight = FontWeight.Bold)
            state.transfers.forEach { transfer ->
                val fromName = state.wallets.firstOrNull { it.id == transfer.fromWalletId }?.name
                    ?: "Wallet ${transfer.fromWalletId}"
                val toName = state.wallets.firstOrNull { it.id == transfer.toWalletId }?.name
                    ?: "Wallet ${transfer.toWalletId}"
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("$fromName → $toName")
                        Text("${transfer.amount.amount} ${transfer.amount.currency} · ${transfer.transferDate}")
                    }
                }
            }
        }
    }
}
