package com.finsync.ui

import androidx.activity.compose.setContent
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.UiAutomation
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.finsync.BuildConfig
import com.finsync.MainActivity
import com.finsync.auth.*
import com.finsync.domain.*
import com.finsync.groups.*
import com.finsync.ui.dashboard.*
import com.finsync.ui.theme.FinSyncTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

/** Real authenticated Android → PA4 backend → PostgreSQL. Dedicated QA accounts. */
class ServerGroupIntegrationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val keyboard = TestKeyboard()
    private val password = "QA-Group-Password-2026"
    private fun account(name: String): HttpAuthRepository = runBlocking {
        val auth = HttpAuthRepository(BuildConfig.AUTH_BASE_URL, true)
        val email = "pa4-${UUID.randomUUID()}@example.test"
        assertTrue(auth.register(email, password, name) is AuthResult.Registered)
        val login = auth.signIn(email, password) as AuthResult.SignedIn
        auth.acceptSession(login.session)
        auth
    }
    private fun click(text: String) {
        keyboard.close(compose)
        if (runCatching { compose.onNodeWithText(text).assertIsDisplayed() }.isFailure)
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text))
        compose.onNodeWithText(text).performClick()
    }
    private fun input(label: String, value: String) {
        keyboard.close(compose)
        compose.waitUntil(15_000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(label))
        compose.onNodeWithText(label).performTextReplacement(value)
        keyboard.close(compose)
    }
    private fun accessibilityNode(matches: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        val automation = InstrumentationRegistry.getInstrumentation()
            .getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        val info = automation.serviceInfo
        if (info.flags and AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS == 0) {
            info.flags = info.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            automation.serviceInfo = info
        }
        fun find(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
            if (node.isVisibleToUser && matches(node)) return node
            for (index in 0 until node.childCount) {
                node.getChild(index)?.let { child -> find(child)?.let { return it } }
            }
            return null
        }
        val deadline = android.os.SystemClock.uptimeMillis() + 8_000
        do {
            automation.rootInActiveWindow?.let(::find)?.let { return it }
            automation.windows.forEach { window -> window.root?.let(::find)?.let { return it } }
            android.os.SystemClock.sleep(100)
        } while (android.os.SystemClock.uptimeMillis() < deadline)
        fun describe(node: AccessibilityNodeInfo): List<String> {
            return listOfNotNull(node.text?.toString(), node.contentDescription?.toString()) +
                (0 until node.childCount).flatMap { node.getChild(it)?.let(::describe).orEmpty() }
        }
        error("Expected accessibility node. Window labels: ${automation.rootInActiveWindow?.let(::describe)}")
    }

    private fun verifyTalkBackDebtOrder() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val manager = instrumentation.targetContext.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        assertTrue(manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_SPOKEN)
            .any { it.id.contains("TalkBackService") })
        val automation = instrumentation.getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasContentDescription("Outstanding.", substring = true))
        val summary = requireNotNull(accessibilityNode { it.contentDescription?.contains(" owes ") == true &&
            it.contentDescription?.endsWith(". Outstanding.") == true })
        val focusEvent = automation.executeAndWaitForEvent(
            { assertTrue(summary.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)) },
            { it.eventType == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED }, 5_000,
        )
        assertTrue(focusEvent.source?.contentDescription?.contains(" owes ") == true)
        val summaryBounds = android.graphics.Rect().also(summary::getBoundsInScreen)
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Record payment"))
        val payment = requireNotNull(accessibilityNode { it.contentDescription?.startsWith("Record payment from ") == true })
        val actionBounds = android.graphics.Rect().also(payment::getBoundsInScreen)
        assertTrue("Debt summary must precede the payment action", summaryBounds.top < actionBounds.top)
        val actionFocus = automation.executeAndWaitForEvent(
            { assertTrue(payment.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)) },
            { it.eventType == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED }, 5_000,
        )
        assertEquals(payment.contentDescription?.toString(), actionFocus.source?.contentDescription?.toString())
    }
    @Test fun pa5Demo4Rehearsal() {
        org.junit.Assume.assumeTrue(androidx.test.platform.app.InstrumentationRegistry.getArguments()
            .getString("runPa5Demo4") == "true")
        val checkTalkBack = InstrumentationRegistry.getArguments().getString("runPa5TalkBack") == "true"
        if (checkTalkBack) InstrumentationRegistry.getInstrumentation()
            .getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        val auth = account("An · Rehearsal host")
        val server = ServerGroups(auth)
        val finance = FinanceViewModel()
        val today = LocalDate.now().toString()
        val groupId = runBlocking {
            server.refresh()
            assertNull(server.create("Da Nang Weekend · Rehearsal", "Isolated PA5 rehearsal"))
            val id = server.state.value.ledger.groups.single().id
            assertNull(server.addMember(id, "Linh", null))
            assertNull(server.addMember(id, "Minh", null))
            val group = server.state.value.ledger.groups.single()
            val people = group.members.map { it.id }
            val category = server.state.value.categories.keys.let { keys -> keys.firstOrNull { it == "Food" } ?: keys.first() }
            assertNull(server.expense(id, UUID.randomUUID().toString(), "Seafood dinner", "300001", "me",
                today, category, people, SplitMode.Equal, emptyMap()))
            assertNull(server.expense(id, UUID.randomUUID().toString(), "Breakfast and coffee", "90000",
                group.members.first { it.name == "Linh" }.id, today, category, people, SplitMode.Equal, emptyMap()))
            assertEquals(listOf(40_000L, 130_000L), server.state.value.debts.getValue(id).map { it.amount }.sorted())
            id
        }
        try {
            compose.activityRule.scenario.onActivity { activity -> activity.setContent {
                keyboard.Observe()
                CompositionLocalProvider(LocalServerGroups provides server) {
                    FinSyncTheme { FinSyncApp(DashboardUiState.Content(DemoDashboard.data), finance = finance) }
                }
            } }
            val clock = android.os.SystemClock.elapsedRealtime()
            click("Groups")
            click("Da Nang Weekend · Rehearsal")
            click("Seafood dinner")
            compose.onAllNodes(hasText("300.001", substring = true)).onFirst().assertExists()
            click("Back")
            click("Add group expense")
            input("Expense title", "Taxi to the hotel")
            input("Amount (VND)", "60001")
            click("Review split")
            if (checkTalkBack) {
                compose.onNode(hasScrollToIndexAction()).performScrollToNode(
                    hasContentDescription(", payer. Always included. Share:", substring = true))
                requireNotNull(accessibilityNode {
                    it.contentDescription?.contains(", payer. Always included. Share:") == true
                })
            }
            if (!checkTalkBack) captureScreen("pa5-demo4-taxi-split", compose, nativeWindow = true)
            click("Save shared expense")
            compose.waitUntil(15_000) { !server.state.value.busy && server.state.value.ledger.expenses.size == 3 }
            val taxi = server.state.value.ledger.expenses.single { it.title == "Taxi to the hotel" }
            assertEquals(listOf(20_000L, 20_000L, 20_001L), taxi.shares.values.sorted())
            click("Balances")
            val before = server.state.value.debts.getValue(groupId)
            assertEquals(listOf(60_000L, 150_000L), before.map { it.amount }.sorted())
            if (!checkTalkBack) captureScreen("pa5-demo4-simplified-debts", compose, nativeWindow = true)
            // At large font scales the lazy list may compose a debt card before its action is visible.
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Record payment"))
            val actions = compose.onAllNodesWithText("Record payment")
            if (checkTalkBack) verifyTalkBackDebtOrder()
            val visibleAction = actions.fetchSemanticsNodes().indices.first { actions[it].isDisplayed() }
            actions[visibleAction].performClick()
            compose.onNodeWithText("Record settlement").assertIsDisplayed()
            click("Partial payment")
            input("Amount (VND)", "10000")
            if (checkTalkBack) {
                compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Remaining after this payment:", substring = true))
                val remaining = requireNotNull(accessibilityNode { it.text?.startsWith("Remaining after this payment:") == true })
                assertEquals(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE, remaining.liveRegion)
            }
            click("Review settlement")
            if (checkTalkBack) {
                compose.onNodeWithText("Confirm partial payment?").assertIsDisplayed()
                requireNotNull(accessibilityNode { it.text?.contains("will remain outstanding") == true })
                requireNotNull(accessibilityNode { it.text?.contains("Confirm partial payment?") == true })
            }
            click("Confirm partial payment")
            compose.waitUntil(15_000) { !server.state.value.busy && server.state.value.ledger.settlements.size == 1 }
            val payment = server.state.value.ledger.settlements.single()
            assertEquals(10_000L, payment.amount)
            val fresh = ServerGroups(auth)
            runBlocking { fresh.refresh() }
            assertEquals(payment, fresh.state.value.ledger.settlements.single())
            assertEquals(200_000L, fresh.state.value.debts.getValue(groupId).sumOf { it.amount })
            android.util.Log.i("PA5Demo4", "Android actions ms=${android.os.SystemClock.elapsedRealtime() - clock}; taxi=60001; partial=10000; outstanding=200000")
            if (!checkTalkBack) captureScreen("pa5-demo4-payment", compose, nativeWindow = true)
        } finally {
            runBlocking { auth.signOut() }
            auth.clearSession()
        }
    }

    @Test fun nativeCreateExpensePartialPaymentAndFreshServerReload() {
        val auth = account("PA4 UI Owner")
        val server = ServerGroups(auth)
        val finance = FinanceViewModel()
        val personalBefore = finance.uiState.value.let { listOf(it.wallets, it.entries, it.categories, it.transfers, it.recentWalletId, it.recentExpenseCategory) }
        compose.activityRule.scenario.onActivity { it.setContent {
            keyboard.Observe()
            CompositionLocalProvider(LocalServerGroups provides server) { FinSyncTheme {
                FinSyncApp(DashboardUiState.Content(DemoDashboard.data), finance = finance)
            } }
        } }
        click("Groups")
        compose.waitUntil(15_000) { !server.state.value.loading }
        assertNull(server.state.value.error)
        assertTrue(server.state.value.ledger.groups.isEmpty())
        click("Create group")
        input("Group name", "PA4 live ${UUID.randomUUID().toString().take(5)}")
        click("Save group")
        compose.waitUntil(15_000) { server.state.value.ledger.groups.size == 1 && !server.state.value.busy }
        val group = server.state.value.ledger.groups.single()
        click(group.name); click("Members")
        input("Member name", "Guest Linh")
        click("Add member")
        compose.waitUntil(15_000) { server.state.value.ledger.groups.single().members.size == 2 && !server.state.value.busy }
        click("Expenses"); click("Add group expense")
        input("Expense title", "Real API dinner")
        input("Amount (VND)", "100001")
        click("Review split"); click("Save shared expense")
        compose.waitUntil(15_000) { server.state.value.ledger.expenses.size == 1 && !server.state.value.busy }
        val expense = server.state.value.ledger.expenses.single()
        assertEquals(100001L, expense.shares.values.sum())
        click("Balances")
        val debt = server.state.value.debts.getValue(group.id).single()
        assertEquals(50000L, debt.amount)
        captureScreen("pa4-server-balances", compose, nativeWindow = true)
        click("Record payment"); click("Partial payment")
        input("Amount (VND)", "10000")
        click("Review settlement"); click("Confirm partial payment")
        compose.waitUntil(15_000) { server.state.value.ledger.settlements.size == 1 && !server.state.value.busy }
        assertEquals(40000L, server.state.value.debts.getValue(group.id).single().amount)
        val fresh = ServerGroups(auth)
        runBlocking { fresh.refresh() }
        assertNull(fresh.state.value.error)
        assertEquals(server.state.value.ledger, fresh.state.value.ledger)
        assertEquals(server.state.value.balances, fresh.state.value.balances)
        assertEquals(personalBefore, finance.uiState.value.let { listOf(it.wallets, it.entries, it.categories, it.transfers, it.recentWalletId, it.recentExpenseCategory) })
        captureScreen("pa4-server-payment", compose, nativeWindow = true)
        runBlocking { auth.signOut() }; auth.clearSession()
    }
    @Test fun realInvitationFourSplitMethodsIdempotencyAndAccessIsolation() = runBlocking {
        val owner = account("PA4 API Owner"); val other = account("PA4 API Member")
        val server = ServerGroups(owner); server.refresh()
        assertNull(server.create("Server contract ${UUID.randomUUID().toString().take(5)}", "QA-only group"))
        val group = server.state.value.ledger.groups.single()
        val token = server.invitation(group.id)
        val outsider = ServerGroups(other); outsider.refresh()
        assertTrue(outsider.state.value.ledger.groups.isEmpty())
        assertNull(outsider.accept(token))
        server.refresh()
        val joined = server.state.value.ledger.groups.single()
        assertEquals(2, joined.members.size)
        val people = joined.members.map { it.id }
        val category = server.state.value.categories.keys.first()
        for (mode in SplitMode.entries) {
            val request = UUID.randomUUID().toString()
            val values = when(mode) {
                SplitMode.Equal -> emptyMap()
                SplitMode.Exact -> people.zip(listOf("50000", "50001")).toMap()
                SplitMode.Percentage -> people.associateWith { "50" }
                SplitMode.Shares -> people.associateWith { "1" }
            }
            assertNull(server.expense(group.id, request, "QA ${mode.name}", "100001", "me", LocalDate.now().toString(), category, people, mode, values))
            val entry = server.state.value.ledger.expenses.first { it.title == "QA ${mode.name}" }
            assertEquals(serverSplit(100001, "me", people, mode, values), entry.shares)
            assertNull(server.expense(group.id, request, "QA ${mode.name}", "100001", "me", LocalDate.now().toString(), category, people, mode, values))
            assertEquals(1, server.state.value.ledger.expenses.count { it.title == "QA ${mode.name}" })
        }
        assertNull(server.expense(group.id, UUID.randomUUID().toString(), "QA larger server record", "1000000000000",
            "me", LocalDate.now().toString(), category, people, SplitMode.Equal, emptyMap()))
        assertNull(server.state.value.error)
        assertEquals(1000000000000L, server.state.value.ledger.expenses.first { it.title == "QA larger server record" }.amount)
        val stranger = account("PA4 Stranger")
        val denied = stranger.groupRequest("GET", "groups/${group.id}")
        assertTrue(denied.status in listOf(403, 404))
        owner.signOut(); other.signOut(); stranger.signOut()
        owner.clearSession(); other.clearSession(); stranger.clearSession()
    }
}
