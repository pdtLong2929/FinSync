package com.finsync.ui.wallets

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.finsync.domain.*
import com.finsync.ui.FinanceState
import com.finsync.ui.components.*
import com.finsync.ui.dashboard.formatVnd
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

data class TransferFailure(val message: String, val mayHaveBeenRecorded: Boolean = false)

@Composable
fun TransferScreen(state: FinanceState, onBack: () -> Unit, onHistory: () -> Unit,
                   availableBalances: Map<String, Long> = emptyMap(),
                   onConfirm: suspend (String, String, String, String, String, LocalDate) -> TransferFailure?) {
    val scope = rememberCoroutineScope()
    val serverLedger = LocalServerLedger.current
    val eligible = state.wallets.filter { !it.archived && it.type != WalletType.CREDIT_CARD }
    var sourceId by rememberSaveable { mutableStateOf(eligible.firstOrNull()?.id.orEmpty()) }
    var destinationId by rememberSaveable { mutableStateOf(eligible.getOrNull(1)?.id.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    val requestId = rememberSaveable { UUID.randomUUID().toString() }
    val transferDate = rememberSaveable { LocalDate.now().toString() }
    var reviewing by rememberSaveable { mutableStateOf(false) }
    var confirmed by rememberSaveable { mutableStateOf(false) }
    var awaitingConfirmation by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    val source = state.wallets.find { it.id == sourceId }
    val destination = state.wallets.find { it.id == destinationId }
    val available = source?.let { availableBalances[it.id] ?: walletBalance(it, state.entries) }
    val dirty = amount.isNotEmpty() || note.isNotEmpty()
    FeaturePage(if (confirmed) "Transfer recorded" else if (reviewing) "Review transfer" else "Transfer between wallets",
        onBack = {
            if (!submitting) {
                if (reviewing && !confirmed && !awaitingConfirmation) { reviewing = false; error = null } else onBack()
            }
        },
        dirty = dirty && !reviewing && !confirmed,
        primaryAction = if (confirmed) null else ({
            ErrorText(error)
            if (submitting) LinearProgressIndicator(Modifier.fillMaxWidth())
            MetalButton(onClick = {
                if (!submitting) {
                    if (!reviewing) {
                        error = transferValidation(source, destination, amount, note, state.entries, available)
                        reviewing = error == null
                    } else {
                        submitting = true
                        awaitingConfirmation = true
                        error = null
                        scope.launch {
                            try {
                                val failure = onConfirm(requestId, sourceId, destinationId, amount, note, LocalDate.parse(transferDate))
                                error = failure?.message
                                confirmed = failure == null
                                awaitingConfirmation = failure?.mayHaveBeenRecorded == true
                            } finally {
                                submitting = false
                            }
                        }
                    }
                }
            }, modifier = Modifier.fillMaxWidth(), enabled = !submitting && (eligible.size >= 2 || awaitingConfirmation)) {
                Text(when {
                    submitting -> "Recording…"
                    awaitingConfirmation -> "Retry confirmation"
                    reviewing -> "Confirm transfer"
                    else -> "Review transfer"
                })
            }
        })) {
        item { Text(if (serverLedger) "Internal bookkeeping only. No payment is sent."
            else "Sample workspace · bookkeeping only · no payment sent.") }
        if (confirmed || reviewing) {
            item { LiquidMetalSurface(Modifier.fillMaxWidth(), refined = true) {
                Text(if (confirmed) "Recorded in your workspace" else "Check before confirming", style = MaterialTheme.typography.titleLarge)
                Text(formatVnd(parseVnd(amount) ?: 0), style = MaterialTheme.typography.headlineMedium)
                Text("From: ${source?.name.orEmpty()}")
                Text("To: ${destination?.name.orEmpty()}")
                if (note.isNotBlank()) Text(note)
                Text("Internal transfer · excluded from reports")
            } }
            if (!confirmed && available != null) item {
                Text("Source available balance after transfer: ${formatVnd(available - (parseVnd(amount) ?: 0))}")
            }
            if (awaitingConfirmation && !submitting && !confirmed) item {
                Text("The transfer may already be recorded. Retry this confirmation or check transfer history before starting another.")
                TextButton(onClick = onHistory) { Text("View transfer history") }
            }
            if (confirmed) item {
                // Keep result actions away from the old Confirm hit target during rapid taps.
                MetalButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Done") }
                TextButton(onClick = onHistory) { Text("View transfer history") }
            }
        } else {
            if (eligible.size < 2) item { Text("Create or restore two eligible wallets in Wallets to make a transfer.") }
            item { OptionPicker("From wallet", source?.name.orEmpty(), eligible.map { it.name }, { name ->
                sourceId = eligible.first { it.name == name }.id; error = null
            }) }
            if (available != null) item { Text("Available balance: ${formatVnd(available)}") }
            item { OptionPicker("To wallet", destination?.name.orEmpty(), eligible.map { it.name }, { name ->
                destinationId = eligible.first { it.name == name }.id; error = null
            }) }
            item { AmountField(amount, { amount = it; error = null }) }
            item { ChromeTextField(note, { note = it; error = null }, Modifier.fillMaxWidth(),
                label = { Text("Transfer note (optional)") }, supportingText = { Text("${note.length}/300") }) }
            item { Text("Cash, bank and e-wallet balances only. Credit cards are excluded. You cannot transfer more than the source balance.") }
        }
    }
}

@Composable
fun TransferHistoryScreen(state: FinanceState, hidden: Boolean, onBack: () -> Unit,
                          mode: LoadState = LoadState.Ready, onRetry: () -> Unit = {}) {
    FeaturePage("Transfer history", onBack) {
        item { Text("Internal bookkeeping only. Transfers are excluded from income and expense reports.") }
        if (mode == LoadState.Offline) item {
            ErrorText("Could not connect to load transfer history.")
            TextButton(onClick = onRetry) { Text("Try again") }
        } else if (mode != LoadState.Ready || state.transfers.isEmpty()) item {
            StateNotice(mode, state.transfers.isEmpty(), "No transfers yet. Recorded transfers will appear here.", onRetry) {}
        }
        items(state.transfers.asReversed(), key = { it.id }) { transfer ->
            val source = state.wallets.find { it.id == transfer.sourceId }?.name ?: "Unavailable wallet"
            val destination = state.wallets.find { it.id == transfer.destinationId }?.name ?: "Unavailable wallet"
            FinanceCard {
                Text("$source → $destination", style = MaterialTheme.typography.titleMedium)
                Text(if (hidden) "Hidden" else formatVnd(transfer.amount), style = MaterialTheme.typography.titleLarge)
                Text("${transfer.date} · Recorded")
                if (transfer.note.isNotBlank()) Text(transfer.note)
            }
        }
    }
}
