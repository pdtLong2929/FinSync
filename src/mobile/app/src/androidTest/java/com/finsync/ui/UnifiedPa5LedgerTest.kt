package com.finsync.ui

import android.accessibilityservice.AccessibilityService
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.finsync.BuildConfig
import com.finsync.auth.*
import com.finsync.domain.monthlyReport
import com.finsync.domain.EntryType
import com.finsync.domain.personalNetWorth
import com.finsync.domain.walletBalance
import com.finsync.ui.dashboard.*
import com.finsync.ui.theme.FinSyncTheme
import com.finsync.ui.wallets.*
import com.finsync.domain.WalletType
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

class UnifiedPa5LedgerTest {
    @get:Rule val compose = createComposeRule()

    private fun account(baseUrl: String = BuildConfig.AUTH_BASE_URL): HttpAuthRepository = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("runPa5Unified") == "true")
        val id = UUID.randomUUID().toString()
        val email = "unified-$id@example.test"
        val password = "Pa5!$id"
        val auth = HttpAuthRepository(baseUrl, true)
        assertTrue(auth.register(email, password, "PA5 unified QA") is AuthResult.Registered)
        auth.acceptSession((auth.signIn(email, password) as AuthResult.SignedIn).session)
        auth
    }

    private fun show(auth: HttpAuthRepository) {
        compose.setContent {
            CompositionLocalProvider(LocalPersonalAccount provides auth,
                com.finsync.ui.reports.LocalAiAccount provides auth) {
                FinSyncTheme { FinSyncApp(DashboardUiState.Content(DemoDashboard.data)) }
            }
        }
    }

    private fun reach(text: String): SemanticsNodeInteraction {
        val node = compose.onNodeWithText(text)
        if (runCatching { node.assertIsDisplayed() }.isFailure) {
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text))
        }
        return node
    }

    private fun waitText(text: String) = compose.waitUntil(20_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun longServerHistoryRestoresScrollAfterOpeningDetails() {
        val auth = account()
        val server = ServerPersonal(auth)
        runBlocking {
            server.saveWallet(null, null, "PA5 Scroll Wallet", WalletType.CASH, "500000")
            val wallet = server.load().state.wallets.single()
            val category = server.expenseCategories().first()
            repeat(34) { index ->
                server.saveEntry(null, null, UUID.randomUUID().toString(), "1000", wallet.id,
                    EntryType.EXPENSE, category.id, LocalDate.now().minusDays(index.toLong()).toString(),
                    "PA5 history row ${index + 1}")
            }
            assertEquals(34, server.load().state.entries.size)
        }
        show(auth)
        compose.onNodeWithText("Wallets", useUnmergedTree = true).performClick()
        waitText("PA5 Scroll Wallet")
        reach("All personal transactions").performClick()
        val label = "PA5 history row 27"
        val row = reach(label)
        val previousTop = row.fetchSemanticsNode().boundsInRoot.top
        row.performClick()
        waitText("Transaction details")
        reach("Back").performClick()
        waitText("Personal transactions")
        row.assertIsDisplayed()
        assertEquals(previousTop, row.fetchSemanticsNode().boundsInRoot.top, 1f)
    }

    @Test fun saveRetryRetainsDraftAndDoesNotDuplicateAfterLostResponse() {
        val proxy = InstrumentationRegistry.getArguments().getString("pa5SaveFaultProxy")
        assumeTrue(!proxy.isNullOrBlank())
        val auth = account(requireNotNull(proxy))
        val server = ServerPersonal(auth)
        runBlocking {
            server.saveWallet(null, null, "PA5 Retry Wallet", WalletType.CASH, "500000")
            assertEquals("PA5 Retry Wallet", server.load().state.wallets.single().name)
        }
        val note = "PA5 save interruption ${UUID.randomUUID()}"
        val error = "Could not complete the server request. Check your connection and refresh the ledger before retrying."
        show(auth)
        waitText("Personal net worth")
        compose.onNodeWithContentDescription("Add expense").performClick()
        waitText("Amount (VND)")
        reach("Amount (VND)").performTextInput("45678")
        reach("Notes (optional)").performTextInput(note)
        fun assertDraft() {
            waitText(error)
            val displayed = reach("Amount (VND)").fetchSemanticsNode().config[
                androidx.compose.ui.semantics.SemanticsProperties.EditableText]
            assertEquals("45678", displayed.text.filter(Char::isDigit))
            reach("Notes (optional)").assertTextContains(note)
            reach("Save transaction").assertIsEnabled()
        }
        reach("Save transaction").performClick()
        assertDraft()
        assertTrue(runBlocking { server.load().state.entries.isEmpty() })

        reach("Save transaction").performClick()
        assertDraft()
        val committed = runBlocking { server.load().state.entries.single() }
        assertEquals(note, committed.note)

        reach("Save transaction").performClick()
        waitText("Transaction saved")
        reach(note).assertIsDisplayed()
        val saved = runBlocking { server.load().state.entries.single() }
        assertEquals(committed.id, saved.id)
        assertEquals(45_678L, saved.amount)
    }

    @Test fun quickExpenseAppearsAcrossTheServerWorkspace() {
        val auth = account()
        val server = ServerPersonal(auth)
        val category = runBlocking {
            server.saveWallet(null, null, "QA Shared Ledger", WalletType.CASH, "500000")
            server.expenseCategories().first()
        }
        val marker = "QA Taxi ${UUID.randomUUID().toString().take(6)}"
        fun reach(text: String): SemanticsNodeInteraction {
            val node = compose.onNodeWithText(text)
            if (runCatching { node.assertIsDisplayed() }.isFailure) {
                compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text))
            }
            return node
        }
        fun waitText(text: String) = compose.waitUntil(20_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        show(auth)
        compose.onNodeWithContentDescription("Add expense").performClick()
        waitText("Amount (VND)")
        reach("All categories").performClick()
        waitText("Choose category")
        reach("Search categories").performTextInput("zzz-no-matching-category")
        reach("No matching categories. Try a different search.").assertIsDisplayed()
        compose.onNodeWithText("Create category").assertDoesNotExist()
        compose.onNodeWithText("New category name").assertDoesNotExist()
        reach("Search categories").performTextReplacement(category.name)
        val choice = compose.onNode(hasText(category.name) and hasClickAction() and !hasSetTextAction())
        choice.assertIsDisplayed()
        compose.onNodeWithText("Style ${category.name}").assertDoesNotExist()
        choice.performClick()
        reach("Amount (VND)").performTextInput("67890")
        reach("Notes (optional)").performTextInput(marker)
        reach("Save transaction").performClick()
        waitText("Personal transactions")
        waitText("Transaction saved")
        compose.onNodeWithText("Transaction saved").assertIsDisplayed()
        val saved = runBlocking { server.load().state.entries.single() }
        assertEquals(marker, saved.note)
        assertEquals(67_890L, saved.amount)
        assertEquals(category.id, saved.categoryId)
        reach("Back").performClick()
        compose.waitUntil(20_000) {
            runCatching { reach(marker).assertExists() }.isSuccess
        }
        reach(marker).assertIsDisplayed()
        compose.onNodeWithText("Wallets", useUnmergedTree = true).performClick()
        waitText("QA Shared Ledger")
        reach("QA Shared Ledger").performClick()
        reach(marker).assertIsDisplayed()
        reach("Back").performClick()
        compose.onNodeWithText("Reports", useUnmergedTree = true).performClick()
        compose.waitUntil(20_000) { runCatching { reach("Income & dates").assertExists() }.isSuccess }
        reach("Income & dates").performClick()
        compose.waitUntil(20_000) { runCatching { reach("View period transactions").assertExists() }.isSuccess }
        reach("View period transactions").performClick()
        reach(marker).performClick()
        waitText("Transaction details")
        reach(marker).assertIsDisplayed()
        assertEquals(saved.id, runBlocking { server.load().state.entries.single().id })
    }

    @Test fun editDeleteAndUndoKeepServerHistorySearchAndFilters() {
        val auth = account()
        val server = ServerPersonal(auth)
        val marker = "PA5 acceptance"
        val initialNote = "$marker original"
        val editedNote = "$marker updated"
        val transactionId = runBlocking {
            server.saveWallet(null, null, "PA5 history QA", WalletType.CASH, "500000")
            val state = server.load().state
            val walletId = state.wallets.single().id
            val date = LocalDate.now().toString()
            server.saveEntry(null, null, UUID.randomUUID().toString(), "80000", walletId,
                EntryType.INCOME, state.categories.first { it.type == EntryType.INCOME }.id, date, "$marker income")
            server.saveEntry(null, null, UUID.randomUUID().toString(), "12345", walletId,
                EntryType.EXPENSE, state.categories.first { it.type == EntryType.EXPENSE }.id, date, initialNote)
        }
        fun reach(text: String): SemanticsNodeInteraction {
            val node = compose.onNodeWithText(text)
            if (runCatching { node.assertIsDisplayed() }.isFailure) {
                compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text))
            }
            return node
        }
        fun waitFor(text: String) = compose.waitUntil(20_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        fun setText(label: String, value: String) = reach(label).performSemanticsAction(SemanticsActions.SetText) {
            it(AnnotatedString(value))
        }
        fun assertHistory() {
            waitFor("Personal transactions")
            reach("Search transactions").assertTextContains(marker)
            reach("Filters · 1 active").assertIsDisplayed()
            compose.onNodeWithText("$marker income").assertDoesNotExist()
        }
        show(auth)
        compose.onNodeWithText("Wallets", useUnmergedTree = true).performClick()
        waitFor("PA5 history QA")
        reach("All personal transactions").performClick()
        setText("Search transactions", marker)
        reach("Filters").performClick()
        compose.onNodeWithText("Expense").performClick()
        compose.onNodeWithText("Apply").performClick()
        assertHistory()
        reach(initialNote).performClick()
        reach("Edit transaction").performClick()
        setText("Amount (VND)", "24680")
        setText("Notes (optional)", editedNote)
        reach("Back").performClick()
        compose.onNodeWithText("Keep editing").performClick()
        reach("Notes (optional)").assertTextContains(editedNote)
        reach("Save transaction").performClick()
        waitFor("Transaction details")
        reach(editedNote).assertIsDisplayed()
        assertEquals(24_680L, runBlocking { server.load().state.entries.single { it.id == transactionId }.amount })
        reach("Back").performClick()
        assertHistory()
        reach(editedNote).performClick()
        reach("Delete transaction").performClick()
        compose.onNodeWithText("Cancel").performClick()
        reach(editedNote).assertIsDisplayed()
        reach("Delete transaction").performClick()
        compose.onNodeWithText("Delete").performClick()
        waitFor("Transaction deleted")
        assertHistory()
        compose.onNodeWithText(editedNote).assertDoesNotExist()
        assertTrue(runBlocking { server.load().state.entries.none { it.id == transactionId } })
        compose.onNodeWithText("Undo").performClick()
        waitFor("Transaction restored")
        assertHistory()
        reach(editedNote).assertIsDisplayed()
        val restored = runBlocking { server.load().state.entries.single { it.id == transactionId } }
        assertEquals(24_680L, restored.amount)
        assertEquals(editedNote, restored.note)
    }

    @Test fun exportReportsThroughAndroidFilesAndOpenPdf() {
        val arguments = InstrumentationRegistry.getArguments()
        val suffix = arguments.getString("pa5ExportFileSuffix")
        assumeTrue(!suffix.isNullOrBlank())
        val auth = account()
        val server = ServerPersonal(auth)
        runBlocking {
            server.saveWallet(null, null, "QA export wallet", WalletType.CASH, "500000")
            val wallet = server.load().state.wallets.single().id
            server.saveEntry(null, null, UUID.randomUUID().toString(), "24680", wallet,
                EntryType.EXPENSE, server.expenseCategories().first().id, LocalDate.now().toString(), "PA5 export verification")
        }
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        fun find(node: AccessibilityNodeInfo?, match: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
            if (node == null || match(node)) return node
            return (0 until node.childCount).firstNotNullOfOrNull { find(node.getChild(it), match) }
        }
        fun save(label: String, extension: String) {
            compose.onNodeWithText(label).performClick()
            compose.waitUntil(20_000) {
                find(automation.rootInActiveWindow) { it.isEditable && it.text?.endsWith(".$extension") == true } != null
            }
            val filename = requireNotNull(find(automation.rootInActiveWindow) { it.isEditable })
            assertTrue(filename.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "FinSync-PA5-$suffix.$extension")
            }))
            val button = requireNotNull(find(automation.rootInActiveWindow) {
                it.isClickable && it.text?.toString().equals("Save", ignoreCase = true)
            })
            assertTrue(button.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            compose.waitUntil(20_000) { compose.onAllNodesWithText("Report saved.").fetchSemanticsNodes().isNotEmpty() }
        }
        show(auth)
        compose.onNodeWithText("Reports", useUnmergedTree = true).performClick()
        compose.waitUntil(20_000) { compose.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Export PDF or Excel"))
        compose.onNodeWithText("Export PDF or Excel").performClick()
        save("Export PDF", "pdf")
        compose.onNodeWithText("Open PDF").performClick()
        compose.waitUntil(20_000) {
            automation.rootInActiveWindow?.packageName?.toString() == "com.google.android.apps.docs"
        }
        assertTrue(automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
        compose.waitUntil(15_000) { automation.rootInActiveWindow?.packageName?.toString() == BuildConfig.APPLICATION_ID }
        save("Export Excel", "xlsx")
        compose.onNodeWithText("Open Excel").performClick()
        if (arguments.getString("noPa5ExcelViewer") == "true") {
            compose.onNodeWithText("No app can open this Excel file. The report is saved. Install a viewer and try again.").assertIsDisplayed()
        } else {
            compose.waitUntil(15_000) {
                automation.rootInActiveWindow?.packageName?.toString()?.let { it != BuildConfig.APPLICATION_ID } == true
            }
        }
    }

    @Test fun advisorShowsBasicAnalysisFromPa5() {
        val auth = account()
        val server = ServerPersonal(auth)
        runBlocking {
            server.saveWallet(null, null, "QA Advisor Wallet", WalletType.CASH, "500000")
            val wallet = server.load().state.wallets.single()
            val category = server.expenseCategories().first()
            val priorMonth = YearMonth.now().minusMonths(1).atDay(10)
            server.saveEntry(null, null, UUID.randomUUID().toString(), "120000", wallet.id,
                category.type, category.id, priorMonth.toString(), "QA advisor expense")
        }
        compose.setContent {
            CompositionLocalProvider(com.finsync.ui.reports.LocalAiAccount provides auth) {
                FinSyncTheme { com.finsync.ui.reports.AiAdvisorScreen {} }
            }
        }
        compose.onNodeWithText("Analyze spending").performClick()
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText("Basic server analysis").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Basic server analysis").assertIsDisplayed()
    }

    @Test fun newAccountUsesEmptyServerWallets() {
        val auth = account()
        val initial = runBlocking { ServerPersonal(auth).load().state }
        assertTrue(initial.wallets.isEmpty() && initial.entries.isEmpty() && initial.budgets.isEmpty())
        show(auth)
        compose.onNodeWithText("Wallets", useUnmergedTree = true).performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("No wallets found.", substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Server wallets · VND").assertIsDisplayed()
    }

    @Test fun walletTransferUsesPa5BalancesAndStaysOutOfCashFlow() {
        val auth = account()
        val server = ServerPersonal(auth)
        val today = LocalDate.now()
        val sourceName = "A Source wallet"
        val targetName = "B Target wallet"
        val before = runBlocking {
            server.saveWallet(null, null, sourceName, WalletType.CASH, "200000")
            server.saveWallet(null, null, targetName, WalletType.BANK_ACCOUNT, "0")
            val source = server.load().state.wallets.single { it.name == sourceName }
            val goal = server.saveGoal(null, null, "Reserve QA", 200_000, today, today.plusMonths(2))
            server.contribute(goal.getString("id"), UUID.randomUUID().toString(), source.id, true, 150_000, today)
            server.load().state
        }
        fun reach(text: String): SemanticsNodeInteraction {
            val node = compose.onNodeWithText(text)
            compose.waitUntil(20_000) {
                runCatching {
                    if (runCatching { node.assertIsDisplayed() }.isFailure) {
                        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text))
                    }
                    node.assertIsDisplayed()
                }.isSuccess
            }
            return node
        }
        show(auth)
        compose.onNodeWithText("Wallets", useUnmergedTree = true).performClick()
        reach("Transfer between wallets").performClick()
        reach("Available balance: ${formatVnd(50_000)}")
        reach("Amount (VND)").performTextInput("60000")
        compose.onNodeWithText("Review transfer").performClick()
        compose.onNodeWithText("Insufficient balance in the source wallet.").assertIsDisplayed()
        reach("Amount (VND)").performTextReplacement("45000")
        compose.onNodeWithText("Review transfer").performClick()
        reach("Source available balance after transfer: ${formatVnd(5_000)}")
        reach("Confirm transfer").performTouchInput { doubleClick() }
        reach("Transfer recorded")
        reach("View transfer history").performClick()
        reach("$sourceName → $targetName")
        reach(formatVnd(45_000))

        runBlocking {
            val transfer = server.transferHistory().single()
            val after = server.load()
            val state = after.state
            val source = state.wallets.single { it.name == sourceName }
            val target = state.wallets.single { it.name == targetName }
            assertEquals(source.id, transfer.sourceId)
            assertEquals(target.id, transfer.destinationId)
            assertEquals(45_000L, transfer.amount)
            assertEquals(155_000L, walletBalance(source, state.entries))
            assertEquals(45_000L, walletBalance(target, state.entries))
            assertEquals(5_000L, after.walletAvailable.getValue(source.id))
            assertEquals(personalNetWorth(before.wallets, before.entries), personalNetWorth(state.wallets, state.entries))
            assertEquals(monthlyReport(before.entries, YearMonth.from(today)), monthlyReport(state.entries, YearMonth.from(today)))
        }
    }

    @Test fun unreachableServerShowsRetryInsteadOfSamples() {
        val healthy = account()
        val unreachable = HttpAuthRepository("http://10.0.2.2:1", true)
        unreachable.acceptSession(requireNotNull(healthy.sessions.get()))
        show(unreachable)
        val message = "Could not load your server ledger. Check your connection."
        compose.waitUntil(15_000) { compose.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(message).assertIsDisplayed()
        compose.onNodeWithText("Retry").performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Sample workspace").assertDoesNotExist()
    }
}
