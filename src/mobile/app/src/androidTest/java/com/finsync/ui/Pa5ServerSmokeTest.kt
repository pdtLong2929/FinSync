package com.finsync.ui

import androidx.test.platform.app.InstrumentationRegistry
import com.finsync.BuildConfig
import com.finsync.auth.AuthResult
import com.finsync.auth.HttpAuthRepository
import com.finsync.domain.EntryType
import com.finsync.domain.WalletType
import com.finsync.domain.BudgetCycle
import com.finsync.ui.wallets.PersonalExport
import com.finsync.ui.wallets.ServerPersonal
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.YearMonth
import java.time.LocalDate
import java.util.zip.ZipInputStream
import java.util.UUID

/** Opt in only against an isolated PA5 runtime. Creates one disposable account. */
class Pa5ServerSmokeTest {
    @Test fun budgetsSavingsAndExportsUsePa5Backend() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("runPa5ServerSmoke") == "true")
        val run = UUID.randomUUID()
        val email = "pa5-$run@example.test"
        val password = "Pa5!$run"
        val auth = HttpAuthRepository(BuildConfig.AUTH_BASE_URL, allowLocalHttp = true)
        assertTrue(auth.register(email, password, "PA5 Reports QA") is AuthResult.Registered)
        auth.acceptSession((auth.signIn(email, password) as AuthResult.SignedIn).session)
        val server = ServerPersonal(auth)
        val today = LocalDate.now()
        server.saveWallet(null, null, "PA5 savings QA", WalletType.BANK_ACCOUNT, "1000000")
        val wallet = server.load().state.wallets.single()
        val category = server.expenseCategories().first()
        val budget = server.saveBudget(null, null, category.id, BudgetCycle.Monthly, 100_000, today)
        val budgetId = budget.getString("id")
        assertEquals("OK", budget.getString("alertLevel"))

        server.saveEntry(null, null, UUID.randomUUID().toString(), "80000", wallet.id, EntryType.EXPENSE,
            category.id, today.toString(), "PA5 export data")
        val warning = server.budgets().single()
        assertEquals("WARNING", warning.getString("alertLevel"))
        val exceeded = server.saveBudget(budgetId, warning.getLong("version"), category.id, BudgetCycle.Monthly, 80_000, today)
        assertEquals("EXCEEDED", exceeded.getString("alertLevel"))

        val goal = server.saveGoal(null, null, "Reserve QA", 300_000, today, today.plusMonths(6))
        val goalId = goal.getString("id")
        val changed = server.saveGoal(goalId, goal.getLong("version"), "Edited reserve QA", 350_000, today, null)
        assertTrue(changed.isNull("targetDate"))
        val allocationId = UUID.randomUUID().toString()
        server.contribute(goalId, allocationId, wallet.id, true, 150_000, today)
        server.contribute(goalId, allocationId, wallet.id, true, 150_000, today)
        server.contribute(goalId, UUID.randomUUID().toString(), wallet.id, false, 50_000, today)
        val detail = server.goal(goalId)
        assertEquals(100_000L, detail.getJSONObject("goal").getString("savedAmount").toBigDecimal().longValueExact())
        assertEquals(2, detail.getJSONArray("contributions").length())
        assertEquals(100_000L, detail.getJSONArray("walletAllocations").getJSONObject(0)
            .getString("reservedAmount").toBigDecimal().longValueExact())

        val month = YearMonth.from(today)
        val pdf = server.export(month, PersonalExport.PDF)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = java.io.File.createTempFile("pa5-test", ".pdf", context.cacheDir)
        try {
            file.writeBytes(pdf)
            android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                android.graphics.pdf.PdfRenderer(descriptor).use { renderer -> assertTrue(renderer.pageCount >= 1) }
            }
        } finally { file.delete() }
        val excel = server.export(month, PersonalExport.EXCEL)
        val names = ZipInputStream(excel.inputStream()).use { zip ->
            generateSequence { zip.nextEntry }.map { it.name }.toSet()
        }
        assertTrue("xl/workbook.xml" in names)
        assertTrue(names.any { it.startsWith("xl/worksheets/sheet") })
        Unit
    }

    @Test fun retrofitLedgerAndAdvisorUsePa5Backend() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("runPa5ServerSmoke") == "true")
        val run = UUID.randomUUID().toString()
        val email = "pa5-$run@example.test"
        val password = "Pa5!$run"
        val auth = HttpAuthRepository(BuildConfig.AUTH_BASE_URL, allowLocalHttp = true)
        assertTrue(auth.register(email, password, "PA5 instrumented QA") is AuthResult.Registered)
        val login = auth.signIn(email, password) as AuthResult.SignedIn
        auth.acceptSession(login.session)
        val server = ServerPersonal(auth)
        val month = YearMonth.now()
        val request = JSONObject().put("month", month.toString()).put("currencyCode", "VND").put("regenerate", false)
        val empty = auth.aiRequest("ai/analyses", request)
        assertEquals(422, empty.status)
        assertEquals("INSUFFICIENT_FINANCIAL_DATA", empty.body.getString("code"))

        server.saveWallet(null, null, "PA5 wallet", WalletType.BANK_ACCOUNT, "1000000")
        val initial = server.load()
        val wallet = initial.state.wallets.single()
        assertEquals(WalletType.BANK_ACCOUNT, wallet.type)
        val category = initial.state.categories.first { it.type == EntryType.EXPENSE }
        val date = month.minusMonths(1).atDay(10).toString()
        val entryRequest = UUID.randomUUID().toString()
        server.saveEntry(null, null, entryRequest, "120000", wallet.id, EntryType.EXPENSE, category.id, date, "PA5 test")
        server.saveEntry(null, null, entryRequest, "120000", wallet.id, EntryType.EXPENSE, category.id, date, "PA5 test")
        val withEntry = server.load()
        val entry = withEntry.state.entries.single()
        assertEquals(880_000L, withEntry.state.wallets.single().serverBalance)
        server.saveEntry(entry, withEntry.transactionVersions.getValue(entry.id), entryRequest, "130000", wallet.id,
            EntryType.EXPENSE, category.id, date, entry.note)
        server.delete(entry.id)
        assertTrue(server.load().state.entries.isEmpty())
        server.undo(entry.id)
        val restored = server.load()
        assertEquals(130_000L, restored.state.entries.single().amount)
        server.saveWallet(wallet, restored.walletVersions.getValue(wallet.id), "Updated PA5 wallet", wallet.type, "0")
        server.archive(wallet)
        val archived = server.load().state.wallets.single()
        assertTrue(archived.archived)
        server.archive(archived)
        assertEquals("Updated PA5 wallet", server.load().state.wallets.single().name)

        val analysis = auth.aiRequest("ai/analyses", request).checked()
        assertTrue(analysis.getString("source") in setOf("AI", "BASIC"))
        assertEquals(0, auth.monthlyBudgetsForAi(month.toString(), "VND").checked().getJSONArray("items").length())
        val suggestion = analysis.getJSONObject("result").getJSONArray("budget_suggestions").getJSONObject(0)
        val item = JSONObject().put("categoryId", suggestion.getString("category_id"))
            .put("limitAmount", suggestion.getString("suggested_limit").toBigDecimal())
        val body = JSONObject().put("requestId", UUID.randomUUID().toString())
            .put("analysisVersion", analysis.getLong("version")).put("generationNumber", analysis.getInt("generationNumber"))
            .put("overIncomeConfirmed", true).put("items", JSONArray().put(item))
        val path = "ai/analyses/${analysis.getString("id")}/apply"
        auth.aiRequest(path, body).checked()
        auth.aiRequest(path, body).checked()
        assertEquals(1, auth.monthlyBudgetsForAi(month.toString(), "VND").checked().getJSONArray("items").length())
        Unit
    }
}
