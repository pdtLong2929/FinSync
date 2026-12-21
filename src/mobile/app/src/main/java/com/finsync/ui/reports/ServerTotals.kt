package com.finsync.ui.reports

import androidx.compose.runtime.*
import com.finsync.domain.MonthlyReport
import com.finsync.ui.components.LocalServerLedger
import com.finsync.ui.wallets.LocalPersonalAccount
import com.finsync.ui.wallets.ServerPersonal
import com.finsync.ui.wallets.rows
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.YearMonth

internal data class ServerTotals(val report: MonthlyReport? = null, val previousExpenses: Long? = null,
                                 val failed: Boolean = false)

@Composable
internal fun rememberServerReport(start: LocalDate, end: LocalDate, month: YearMonth?): ServerTotals {
    val account = LocalPersonalAccount.current ?: return ServerTotals()
    if (!LocalServerLedger.current) return ServerTotals()
    val session = account.sessions.get() ?: return ServerTotals()
    val server = remember(account, session.familyId) { ServerPersonal(account) }
    var totals by remember(server, start, end, month) { mutableStateOf(ServerTotals()) }
    LaunchedEffect(server, start, end, month) {
        try {
            val flow = server.cashflow(start, end)
            val report = flow?.let {
                MonthlyReport(it.money("totalIncome"), it.money("totalExpense"),
                    it.rows("expenseByCategory").groupBy { row -> row.getString("categoryName") }
                        .mapValues { (_, rows) -> rows.sumOf { row -> row.money("amount") } })
            }
            val previous = month?.let { server.comparison(it).money("previousExpense") }
            totals = ServerTotals(report, previous)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            totals = ServerTotals(failed = true)
        }
    }
    return totals
}

private fun org.json.JSONObject.money(key: String) = getString(key).toBigDecimal().longValueExact()
