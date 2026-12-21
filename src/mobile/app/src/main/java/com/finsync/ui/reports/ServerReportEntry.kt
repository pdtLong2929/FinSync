package com.finsync.ui.reports

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.finsync.domain.Budget
import com.finsync.domain.BudgetCycle
import com.finsync.domain.Wallet
import com.finsync.domain.parseVnd
import com.finsync.ui.FinanceState
import com.finsync.ui.components.*
import com.finsync.ui.dashboard.formatVnd
import com.finsync.ui.theme.LocalFinanceColors
import com.finsync.ui.wallets.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

private data class ServerBudget(val budget: Budget, val categoryId: String, val version: Long,
    val start: String, val end: String, val spent: Long, val remaining: Long, val alert: String, val archived: Boolean)

private fun JSONObject.money(key: String) = getString(key).toBigDecimal().longValueExact()

private fun JSONObject.toServerBudget() = ServerBudget(
    Budget(getString("id"), getString("categoryName"), money("limitAmount"),
        if (getString("periodType") == "WEEKLY") BudgetCycle.Weekly else BudgetCycle.Monthly),
    getString("categoryId"), getLong("version"), getString("periodStart"), getString("periodEnd"),
    money("spentAmount"), money("remainingAmount"), getString("alertLevel"), getBoolean("archived"),
)

@Composable
internal fun ServerReportEntry(initialRoute: String = "home", onBack: () -> Unit) {
    val account = LocalPersonalAccount.current
    val session = account?.sessions?.get()
    val server = remember(account, session?.familyId) {
        if (account != null && session != null) ServerPersonal(account) else null
    }
    if (server == null) {
        FeaturePage("Server reports", onBack) { item { Text("Sign in to view your server records.") } }
        return
    }
    var route by rememberSaveable { mutableStateOf(initialRoute) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var budgets by remember { mutableStateOf<List<ServerBudget>>(emptyList()) }
    var goals by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var ledger by remember { mutableStateOf<FinanceState?>(null) }
    var detail by remember { mutableStateOf<JSONObject?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var loadedRoute by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(server, route, selected, refresh) {
        error = null
        loadedRoute = null
        loading = true
        try {
            when (route) {
                "budgets" -> budgets = server.budgets(includeArchived = true).map { it.toServerBudget() }
                "budget-form" -> {
                    budgets = server.budgets().map { it.toServerBudget() }
                    ledger = FinanceState(categories = server.expenseCategories())
                }
                "goals" -> goals = server.goals(includeArchived = true)
                "goal-form", "goal-detail", "contribution" -> {
                    detail = selected?.let { server.goal(it) }
                    if (route == "contribution") ledger = server.load().state
                }
            }
            loadedRoute = route
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = reportError(failure)
        } finally {
            loading = false
        }
    }

    val back: () -> Unit = {
        route = when (route) {
            "budget-form" -> "budgets"
            "goal-form", "goal-detail" -> "goals"
            "contribution" -> "goal-detail"
            else -> if (initialRoute == "home") "home" else { onBack(); route }
        }
    }
    CompositionLocalProvider(LocalServerLedger provides true) {
        key(route) {
            if (route != "home" && route != "export" && loadedRoute != route) {
                FeaturePage("Server reports · VND", back) {
                    item {
                        if (loading || error == null) LinearProgressIndicator()
                        else {
                            ErrorText(error)
                            TextButton(onClick = { refresh++ }) { Text("Retry") }
                        }
                    }
                }
            } else when (route) {
                "budgets" -> FeaturePage("Server budgets · VND", back) {
                    item { MetalButton(onClick = { selected = null; route = "budget-form" }) { Text("Create budget") } }
                    if (budgets.isEmpty()) item { Text("No server budgets yet.") }
                    items(budgets, key = { it.budget.id }) { row -> FinanceCard {
                        val budget = row.budget
                        val color = when (row.alert) {
                            "EXCEEDED" -> MaterialTheme.colorScheme.error
                            "WARNING" -> LocalFinanceColors.current.warning
                            else -> LocalFinanceColors.current.income
                        }
                        Text("${budget.category} · ${budget.cycle}", style = MaterialTheme.typography.titleLarge)
                        Text("${row.start} – ${row.end}")
                        Text("${formatVnd(row.spent)} of ${formatVnd(budget.limit)}")
                        MetalProgress(progress = { (row.spent.toDouble() / budget.limit).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(), accent = color)
                        Text(when (row.alert) {
                            "EXCEEDED" -> "Limit reached (100% or more)"
                            "WARNING" -> "Near limit (80% or more)"
                            else -> "Within budget"
                        }, color = color)
                        Text("Remaining: ${formatVnd(row.remaining)}")
                        ArchivePlan(server, true, budget.id, row.archived) { refresh++ }
                        if (!row.archived) MetalOutlineButton(onClick = { selected = budget.id; route = "budget-form" }) {
                            Text("Edit ${budget.category} budget")
                        }
                    } }
                }
                "budget-form" -> {
                    val existing = budgets.firstOrNull { it.budget.id == selected }
                    val state = ledger
                    if (state != null && (selected == null || existing != null)) {
                        BudgetForm(state, existing?.budget, back, fixedPeriod = existing != null) { id, name, limit, cycle ->
                            val category = existing?.categoryId ?: state.categories.firstOrNull { it.name == name }?.id
                            val amount = parseVnd(limit)
                            if (category == null || amount == null || amount <= 0) "Choose an expense category and enter a positive VND limit."
                            else change(onSuccess = back) {
                                server.saveBudget(id, existing?.version, category, cycle, amount, LocalDate.now())
                            }
                        }
                    } else FeaturePage("Budget unavailable", back) { item { Text("The server budget is no longer available.") } }
                }
                "goals" -> FeaturePage("Server savings goals · VND", back) {
                    item { MetalButton(onClick = { selected = null; route = "goal-form" }) { Text("Create savings goal") } }
                    if (goals.isEmpty()) item { Text("No server savings goals yet.") }
                    items(goals, key = { it.getString("id") }) { goal -> FinanceCard {
                        GoalSummary(goal)
                        ArchivePlan(server, false, goal.getString("id"), goal.getBoolean("archived")) { refresh++ }
                        if (!goal.getBoolean("archived")) MetalOutlineButton(onClick = { selected = goal.getString("id"); route = "goal-detail" }) {
                            Text("View savings goal")
                        }
                    } }
                }
                "goal-form" -> ServerGoalForm(detail?.getJSONObject("goal"), back) { id, version, name, target, date ->
                    change(onSuccess = back) { server.saveGoal(id, version, name, target, LocalDate.now(), date) }
                }
                "goal-detail" -> {
                    val payload = requireNotNull(detail)
                    val goal = payload.getJSONObject("goal")
                    FeaturePage("Savings goal", back) {
                        item { FinanceCard { GoalSummary(goal) } }
                        item { MetalButton(onClick = { route = "contribution" }) { Text("Allocate or release savings") } }
                        item { MetalOutlineButton(onClick = { route = "goal-form" }) { Text("Edit savings goal") } }
                        val allocations = payload.rows("walletAllocations")
                        if (allocations.isNotEmpty()) item { SectionHeading("Reserved by wallet") }
                        items(allocations) {
                            LedgerRow(it.getString("walletName"), "Reserved", formatVnd(it.money("reservedAmount")))
                        }
                        val history = payload.rows("contributions")
                        if (history.isNotEmpty()) item { SectionHeading("Savings activity") }
                        items(history, key = { it.getString("id") }) {
                            val action = if (it.getString("type") == "ALLOCATE") "Allocated" else "Released"
                            LedgerRow("$action · ${it.getString("walletName")}", it.getString("entryDate"), formatVnd(it.money("amount")))
                        }
                    }
                }
                "contribution" -> {
                    val payload = requireNotNull(detail)
                    val goalId = payload.getJSONObject("goal").getString("id")
                    val reserved = payload.rows("walletAllocations").map { it.getString("walletId") }.toSet()
                    val wallets = ledger?.wallets.orEmpty()
                    ContributionForm(wallets.filterNot { it.archived }, wallets.filter { it.id in reserved }, back) { id, walletId, allocate, amount ->
                        change(onSuccess = back) { server.contribute(goalId, id, walletId, allocate, amount, LocalDate.now()) }
                    }
                }
                "export" -> ServerExportScreen(server, back)
                else -> FeaturePage("Server reports · VND", onBack) {
                    item { DemoNotice() }
                    item { MetalButton(onClick = { route = "budgets" }) { Text("Manage server budgets") } }
                    item { MetalOutlineButton(onClick = { route = "goals" }) { Text("Server savings goals") } }
                    item { MetalOutlineButton(onClick = { route = "export" }) { Text("Export personal report") } }
                }
            }
        }
    }
}

@Composable
private fun GoalSummary(goal: JSONObject) {
    val target = goal.money("targetAmount")
    val saved = goal.money("savedAmount")
    Text(goal.getString("name"), style = MaterialTheme.typography.titleLarge)
    Text("${formatVnd(saved)} of ${formatVnd(target)}")
    MetalProgress(progress = { (saved.toDouble() / target).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
    if (!goal.isNull("targetDate")) Text("Due ${goal.getString("targetDate")}")
    Text(if (goal.getBoolean("completed")) "Goal reached" else "Remaining: ${formatVnd(goal.money("remainingAmount"))}")
}

@Composable
private fun ServerGoalForm(goal: JSONObject?, back: () -> Unit,
    save: suspend (String?, Long?, String, Long, LocalDate?) -> String?) {
    val initialName = goal?.getString("name").orEmpty()
    val initialTarget = goal?.money("targetAmount")?.toString().orEmpty()
    val initialDate = goal?.takeUnless { it.isNull("targetDate") }?.getString("targetDate").orEmpty()
    var name by rememberSaveable { mutableStateOf(initialName) }
    var target by rememberSaveable { mutableStateOf(initialTarget) }
    var date by rememberSaveable { mutableStateOf(initialDate) }
    SaveReportForm(if (goal == null) "Create savings goal" else "Edit savings goal", back,
        name != initialName || target != initialTarget || date != initialDate, "Save goal", save = {
            val amount = parseVnd(target)
            val deadline = runCatching { LocalDate.parse(date) }.getOrNull()
            when {
                name.isBlank() || name.trim().length > 150 || amount == null || amount <= 0 -> "Enter a goal name and a positive target."
                date.isNotBlank() && deadline == null -> "Enter a valid deadline or leave it blank."
                else -> save(goal?.getString("id"), goal?.getLong("version"), name, amount, deadline)
            }
        }) {
        item { ChromeTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Goal title") }) }
        item { AmountField(target, { target = it }, "Target (VND)") }
        item { DateField(date, { date = it }, "Deadline (optional)") }
    }
}

@Composable
private fun ContributionForm(active: List<Wallet>, allocated: List<Wallet>, back: () -> Unit,
    save: suspend (String, String, Boolean, Long) -> String?) {
    var allocate by rememberSaveable { mutableStateOf(true) }
    var walletId by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var requestId by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var lastPayload by rememberSaveable { mutableStateOf("") }
    val wallets = if (allocate) active else allocated
    val wallet = wallets.firstOrNull { it.id == walletId } ?: wallets.firstOrNull()
    SaveReportForm("Record savings", back, amount.isNotBlank(), "Save savings activity", save = {
        val value = parseVnd(amount)
        if (wallet == null || value == null || value <= 0) "Choose a wallet and enter a positive VND amount."
        else {
            val payload = "${wallet.id}/$allocate/$value"
            if (lastPayload.isNotEmpty() && lastPayload != payload) requestId = UUID.randomUUID().toString()
            lastPayload = payload
            save(requestId, wallet.id, allocate, value)
        }
    }) {
        item { ChoiceChips(listOf("Allocate", "Release"), if (allocate) "Allocate" else "Release") {
            allocate = it == "Allocate"
            walletId = ""
        } }
        item {
            if (wallet == null) Text("No eligible server wallet.")
            else OptionPicker("Wallet", wallet.name, wallets.map { it.name }) { name ->
                walletId = wallets.first { it.name == name }.id
            }
        }
        item { AmountField(amount, { amount = it }, "Amount (VND)") }
        item { Text("Allocating reserves money in this wallet. Releasing makes it available again.") }
    }
}

@Composable
private fun SaveReportForm(title: String, back: () -> Unit, dirty: Boolean, action: String,
    save: suspend () -> String?, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    FeaturePage(title, { if (!busy) back() }, dirty = dirty && !busy, primaryAction = {
        ErrorText(error)
        MetalButton(onClick = {
            if (!busy) {
                busy = true
                scope.launch {
                    try { error = save() } finally { busy = false }
                }
            }
        }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(action) }
    }, content = content)
}

@Composable
private fun ServerExportScreen(server: ServerPersonal, back: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val months = remember { (0L..11).map { YearMonth.now().minusMonths(it).toString() } }
    var month by rememberSaveable { mutableStateOf(months.first()) }
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var savedUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var savedFormat by rememberSaveable { mutableStateOf<PersonalExport?>(null) }
    fun saveFile(uri: Uri?, format: PersonalExport) {
        val bytes = pending
        pending = null
        if (uri != null && bytes != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
                    }
                    savedUri = uri
                    savedFormat = format
                    message = "Report saved."
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    error = "Could not write the report to this location."
                } finally { busy = false }
            }
        } else {
            busy = false
            if (uri != null) error = "The report expired. Export it again."
        }
    }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PersonalExport.PDF.mimeType)) {
        saveFile(it, PersonalExport.PDF)
    }
    val excel = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PersonalExport.EXCEL.mimeType)) {
        saveFile(it, PersonalExport.EXCEL)
    }
    fun export(format: PersonalExport) {
        if (busy) return
        busy = true
        error = null
        message = null
        savedUri = null
        savedFormat = null
        scope.launch {
            try {
                pending = server.export(YearMonth.parse(month), format)
                val filename = "FinSync-personal-$month.${format.extension}"
                if (format == PersonalExport.PDF) pdf.launch(filename) else excel.launch(filename)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                pending = null
                error = reportError(failure)
                busy = false
            }
        }
    }
    FeaturePage("Export personal report", { if (!busy) back() }) {
        item { Text("Download the selected month of your VND server ledger.") }
        item { if (!busy) OptionPicker("Report month", month, months) { month = it } else Text(month) }
        item { MetalButton(onClick = { export(PersonalExport.PDF) }, enabled = !busy) { Text("Export PDF") } }
        item { MetalOutlineButton(onClick = { export(PersonalExport.EXCEL) }, enabled = !busy) { Text("Export Excel") } }
        if (busy) item { LinearProgressIndicator() }
        message?.let { item { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } }
        val document = savedUri
        val format = savedFormat
        if (document != null && format != null) item {
            val label = if (format == PersonalExport.PDF) "PDF" else "Excel"
            MetalOutlineButton(onClick = {
                error = null
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(document, format.mimeType)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    })
                } catch (_: ActivityNotFoundException) {
                    error = "No app can open this $label file. The report is saved. Install a viewer and try again."
                } catch (_: SecurityException) {
                    error = "Could not open this report. Open it from Files or export it again."
                }
            }) { Text("Open $label") }
        }
        error?.let { item { ErrorText(it) } }
    }
}

private suspend fun change(onSuccess: () -> Unit, request: suspend () -> Unit): String? = try {
    request()
    onSuccess()
    null
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: Exception) {
    reportError(failure)
}

private fun reportError(failure: Exception): String = when ((failure as? PersonalApiFailure)?.status) {
    401, 403 -> "Sign in again to use server reports."
    404 -> "This record or PA5 endpoint is unavailable."
    409 -> "The request conflicts with a server record. Go back and reopen it before retrying."
    400, 422 -> "The server rejected this request. Check the amount, dates and the wallet's available or reserved balance."
    else -> "Could not complete the request. Check your connection and try again."
}

@Composable
private fun ArchivePlan(server: ServerPersonal, budget: Boolean, id: String, archived: Boolean, reload: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val action = if (archived) "Restore" else "Archive"
    val name = if (budget) "budget" else "savings goal"
    if (archived) Text("Archived")
    TextButton(enabled = !busy, onClick = { confirm = true }) { Text("$action $name") }
    ErrorText(error)
    if (confirm) MetalDialog(onDismissRequest = { confirm = false },
        title = { Text("$action this $name?") },
        text = { Text("Your transaction history will be kept.") },
        confirmButton = { TextButton(onClick = {
            confirm = false
            busy = true
            scope.launch {
                try { error = change(reload) { server.archivePlan(budget, id, !archived) } }
                finally { busy = false }
            }
        }) { Text(action) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
}
