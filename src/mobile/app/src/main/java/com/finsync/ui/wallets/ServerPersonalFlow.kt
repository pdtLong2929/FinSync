package com.finsync.ui.wallets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import com.finsync.auth.AccountApiException
import com.finsync.auth.AuthFailure
import com.finsync.domain.EntryType
import com.finsync.domain.WalletTransfer
import com.finsync.domain.walletValidation
import com.finsync.ui.FinanceState
import com.finsync.ui.components.*
import com.finsync.ui.transactions.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import java.util.UUID

@Composable
internal fun ServerPersonalFlow(server: ServerPersonal, hidden: Boolean, onPrivacy: () -> Unit,
    exit: () -> Unit, onTransfer: () -> Unit, onTransferHistory: () -> Unit, initialRoute: String = "wallets") {
    val scope = rememberCoroutineScope()
    val feedback = remember { SnackbarHostState() }
    val saved = rememberSaveableStateHolder()
    var route by rememberSaveable(initialRoute) { mutableStateOf(initialRoute) }
    var origin by rememberSaveable { mutableStateOf("transactions") }
    var snapshot by remember(server) { mutableStateOf<ServerPersonalSnapshot?>(null) }
    var loading by remember { mutableStateOf(true) }
    var writing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var recentWallet by rememberSaveable { mutableStateOf("") }
    var recentCategory by rememberSaveable { mutableStateOf("") }

    suspend fun reload() {
        try {
            snapshot = server.load()
            error = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = explain(failure)
        } finally {
            loading = false
        }
    }

    suspend fun write(action: suspend () -> Unit): String? {
        if (writing) return "Wait for the current request to finish."
        writing = true
        return try {
            action()
            reload()
            null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            explain(failure)
        } finally {
            writing = false
        }
    }

    LaunchedEffect(server) { reload() }
    val current = snapshot
    if (current == null) {
        FeaturePage("Server wallets · VND", exit) {
            item {
                if (loading) LinearProgressIndicator()
                Text(if (loading) "Loading server ledger…" else error ?: "Could not load server ledger.")
                if (!loading) TextButton(onClick = { loading = true; scope.launch { reload() } }) { Text("Retry") }
            }
        }
        return
    }
    val state = current.state.copy(
        recentWalletId = recentWallet,
        recentExpenseCategory = recentCategory.ifBlank { current.state.recentExpenseCategory },
    )
    val wallet = state.wallets.find { it.id == route.substringAfterLast('/') }
    val entry = state.entries.find { it.id == route.substringAfterLast('/') }
    fun go(next: String) { if (!writing) route = next }
    fun openEntry(id: String) { origin = route; go("entry/$id") }

    Column(Modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
            val screen: @Composable () -> Unit = {
                when {
                    route == "wallets" -> WalletListScreen(state, hidden, onPrivacy,
                        { go("wallet/$it") }, { go("wallet-new") }, onHistory = { go("transactions") },
                        onTransfer = onTransfer, onTransferHistory = onTransferHistory,
                        onBack = if (initialRoute == "wallets") null else exit)
                    route == "transfer-new" -> TransferScreen(state, exit, onTransferHistory,
                        current.walletAvailable) { request, source, target, amount, note, date ->
                        try {
                            server.saveTransfer(request, source, target, amount, note, date)
                            reload()
                            null
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            when {
                                failure is PersonalApiFailure && failure.code in setOf("INSUFFICIENT_WALLET_BALANCE", "SAVINGS_RESERVE_EXCEEDED") -> {
                                    reload()
                                    TransferFailure("The source wallet no longer has enough available balance. Go back to adjust the amount.")
                                }
                                failure is PersonalApiFailure && failure.status in 400..499 && failure.status != 409 ->
                                    TransferFailure(explain(failure))
                                failure is AccountApiException && failure.reason == AuthFailure.SessionExpired ->
                                    TransferFailure("Sign in again and check your transfer history before submitting another transfer.", true)
                                else -> TransferFailure("Could not confirm this transfer. Retry with the same details or check transfer history.", true)
                            }
                        }
                    }
                    route == "transfer-history" -> ServerTransferHistory(server, state, hidden, exit)
                    route == "wallet-new" || route.startsWith("wallet-edit/") -> WalletFormScreen(wallet,
                        { go(wallet?.let { "wallet/${it.id}" } ?: "wallets") }) { name, type, opening ->
                        val validation = walletValidation(name, opening, state.wallets, wallet?.id)
                        validation ?: write { server.saveWallet(wallet, current.walletVersions[wallet?.id], name, type, opening) }
                            .also { if (it == null) go("wallets") }
                    }
                    route.startsWith("wallet-history/") && wallet != null -> WalletHistoryScreen(wallet, state.entries,
                        hidden, { go("wallet/${wallet.id}") }, ::openEntry)
                    route.startsWith("wallet/") && wallet != null -> WalletDetailsScreen(wallet, state.entries, hidden, onPrivacy,
                        { go("wallets") }, { go("wallet-edit/${wallet.id}") }, { go("wallet-history/${wallet.id}") }, {
                            scope.launch { write { server.archive(wallet) }?.let { feedback.showSnackbar(it) } }
                        })
                    route == "entry-new" || route.startsWith("entry-edit/") -> {
                        val requestId = rememberSaveable { UUID.randomUUID().toString() }
                        TransactionFormScreen(state, entry, {
                            go(entry?.let { "entry/${it.id}" } ?: "transactions")
                        }, { amount, walletId, kind, category, date, note ->
                            val id = state.categories.firstOrNull { it.type == kind && it.name == category }?.id
                            if (id == null) "Choose a server category."
                            else write { server.saveEntry(entry, current.transactionVersions[entry?.id],
                                requestId, amount, walletId, kind, id, date, note) }.also { failure ->
                                if (failure == null) {
                                    recentWallet = walletId
                                    if (kind == EntryType.EXPENSE) recentCategory = category
                                    go(entry?.let { "entry/${it.id}" } ?: "transactions")
                                    scope.launch { feedback.showSnackbar("Transaction saved") }
                                }
                            }
                        },
                            today = LocalDate.now())
                    }
                    route.startsWith("entry/") && entry != null ->
                        TransactionDetailsScreen(entry, state.wallets.find { it.id == entry.walletId }, hidden,
                            { go(origin) }, { go("entry-edit/${entry.id}") }, {
                                scope.launch {
                                    val failure = write { server.delete(entry.id) }
                                    if (failure != null) feedback.showSnackbar(failure)
                                    else {
                                        go(origin)
                                        if (feedback.showSnackbar("Transaction deleted", actionLabel = "Undo") == SnackbarResult.ActionPerformed) {
                                            val undoFailure = write { server.undo(entry.id) }
                                            feedback.showSnackbar(undoFailure ?: "Transaction restored")
                                        }
                                    }
                                }
                            })
                    else -> TransactionHistoryScreen(state, hidden, onPrivacy,
                        { if (initialRoute == "wallets") go("wallets") else exit() }, ::openEntry, { go("entry-new") })
                }
            }
            CompositionLocalProvider(LocalServerLedger provides true) {
            key(route) {
                if (route == "wallets" || route == "transactions" || route.startsWith("wallet-history/")) {
                    saved.SaveableStateProvider(route, screen)
                } else screen()
            }
            }
        }
        if (writing || loading) LinearProgressIndicator()
        if (error != null) {
            ErrorText(error)
            TextButton(onClick = { if (!loading && !writing) { loading = true; scope.launch { reload() } } }) {
                Text("Refresh server ledger")
            }
        }
        SnackbarHost(feedback)
    }
}

@Composable
private fun ServerTransferHistory(server: ServerPersonal, state: FinanceState, hidden: Boolean, onBack: () -> Unit) {
    var transfers by remember(server) { mutableStateOf(emptyList<WalletTransfer>()) }
    var mode by remember(server) { mutableStateOf(LoadState.Loading) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(server, retry) {
        mode = LoadState.Loading
        try {
            transfers = server.transferHistory()
            mode = LoadState.Ready
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            mode = LoadState.Offline
        } catch (_: Exception) {
            mode = LoadState.Error
        }
    }
    TransferHistoryScreen(state.copy(transfers = transfers), hidden, onBack, mode) { retry++ }
}

private fun explain(failure: Exception): String = when {
    failure is AccountApiException && failure.reason == AuthFailure.SessionExpired -> "Sign in again to open the server ledger."
    failure is PersonalApiFailure && failure.status == 404 -> "The record or PA5 endpoint is unavailable on this server."
    failure is PersonalApiFailure && failure.status == 409 -> "The server record changed or the request conflicts. Refresh the server ledger before retrying."
    failure is PersonalApiFailure && failure.status in setOf(400, 422) -> "The server rejected these details. Check the wallet, category, date and amount."
    else -> "Could not complete the server request. Check your connection and refresh the ledger before retrying."
}
