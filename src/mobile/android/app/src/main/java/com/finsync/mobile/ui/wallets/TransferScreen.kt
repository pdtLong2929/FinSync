package com.finsync.mobile.ui.wallets

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.TransferDraft
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LiquidTokens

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

    LiquidPage(title = "Transfer between wallets", onBack = onBack) {
        state.error?.let { err ->
            item {
                FinanceCard {
                    Text(err, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        state.message?.let { msg ->
            item {
                FinanceCard(emphasized = true) {
                    Text(msg, color = LiquidTokens.ink)
                    MetalOutlineButton(onClick = onDismissMessage) { Text("Dismiss") }
                }
            }
        }

        item {
            LiquidCard {
                Text("From wallet", style = MaterialTheme.typography.labelLarge, color = LiquidTokens.mutedLight)
                Box {
                    MetalOutlineButton(onClick = { sourceMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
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
                }

                Text("To wallet", style = MaterialTheme.typography.labelLarge, color = LiquidTokens.mutedLight)
                Box {
                    MetalOutlineButton(onClick = { destinationMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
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
                }

                ChromeTextField(
                    value = draft.amount,
                    onValueChange = { changeDraft(draft.copy(amount = it)) },
                    label = { Text("Amount") },
                    modifier = Modifier.fillMaxWidth().testTag("transfer-amount"),
                    singleLine = true,
                )
                ChromeTextField(
                    value = draft.transferDate,
                    onValueChange = { changeDraft(draft.copy(transferDate = it)) },
                    label = { Text("Transfer date (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }
        }

        if (localPreview == null) {
            item {
                ChromeButton(
                    onClick = { onPreview(draft) },
                    enabled = canReview && !state.isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (state.isBusy) "Loading preview..." else "Review transfer")
                }
            }
        } else {
            val preview = localPreview!!
            item {
                FinanceCard(emphasized = true) {
                    Text("Review transfer", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider(color = LiquidTokens.lineLight)
                    Text("Source before: ${preview.sourceBalanceBefore.amount} ${preview.sourceBalanceBefore.currency}")
                    Text("Source after: ${preview.sourceBalanceAfter.amount} ${preview.sourceBalanceAfter.currency}", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Destination before: ${preview.destinationBalanceBefore.amount} " +
                            preview.destinationBalanceBefore.currency,
                    )
                    Text(
                        "Destination after: ${preview.destinationBalanceAfter.amount} " +
                            preview.destinationBalanceAfter.currency,
                        fontWeight = FontWeight.SemiBold,
                    )
                    preview.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetalOutlineButton(
                            onClick = onCancelReview,
                            enabled = !state.isBusy,
                            modifier = Modifier.weight(1f),
                        ) { Text("Cancel review") }
                        ChromeButton(
                            onClick = onConfirm,
                            enabled = preview.canConfirm && !state.isBusy,
                            modifier = Modifier.weight(1f),
                        ) { Text(if (state.isBusy) "Transferring..." else "Confirm transfer") }
                    }
                }
            }
        }
    }
}
