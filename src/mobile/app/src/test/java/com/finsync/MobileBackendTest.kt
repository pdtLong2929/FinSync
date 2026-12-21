package com.finsync

import com.finsync.auth.*
import com.finsync.domain.*
import com.finsync.groups.ServerGroups
import com.finsync.social.*
import com.finsync.ui.wallets.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

/** Opt in only against a disposable local database. Creates two users and real ledger records. */
class MobileBackendTest {
    @Test fun mobileRepositoriesUseTheSameAccountAndLedger() {
        val port = System.getenv("FINSYNC_TEST_PORT")?.toIntOrNull()
        assumeTrue(port != null && port in 1..65535)
        runBlocking {
            fun id() = UUID.randomUUID().toString()
            suspend fun login(name: String): HttpAuthRepository {
                val repo = HttpAuthRepository("http://127.0.0.1:$port", true)
                val email = "${id()}@example.test"
                val password = "Test-${id()}"
                assertTrue(repo.register(email, password, name) is AuthResult.Registered)
                repo.acceptSession((repo.signIn(email, password) as AuthResult.SignedIn).session)
                return repo
            }
            val account = login("Mobile QA")
            val friend = login("Group QA")
            val ledger = ServerPersonal(account)
            val today = LocalDate.now()
            val month = YearMonth.from(today)
            ledger.saveWallet(null, null, "Cash", WalletType.CASH, "1000000")
            val wallet = ledger.load().state.wallets.single().id
            val category = ledger.expenseCategories().first()
            val budget = ledger.saveBudget(null, null, category.id, BudgetCycle.Monthly, 100000, today).getString("id")
            val tx = ledger.saveEntry(null, null, id(), "85000", wallet, EntryType.EXPENSE, category.id, today.toString(), "Lunch")
            assertEquals("WARNING", ledger.budgets().single().getString("alertLevel"))
            ledger.delete(tx)
            ledger.undo(tx)
            assertTrue(ledger.load().state.entries.any { it.id == tx })
            assertEquals(85000L, ledger.cashflow(month.atDay(1), today)!!.getString("totalExpense").toBigDecimal().longValueExact())
            assertEquals(85000L, ledger.comparison(month).getString("currentExpense").toBigDecimal().longValueExact())
            ledger.archivePlan(true, budget, true)
            assertTrue(ledger.budgets(true).single().getBoolean("archived"))
            ledger.archivePlan(true, budget, false)
            val goal = ledger.saveGoal(null, null, "Savings", 200000, today, today.plusDays(30)).getString("id")
            ledger.contribute(goal, id(), wallet, true, 10000, today)
            assertEquals(10000L, ledger.goal(goal).getJSONObject("goal").getString("savedAmount").toBigDecimal().longValueExact())
            ledger.contribute(goal, id(), wallet, false, 10000, today)
            ledger.archivePlan(false, goal, true)
            assertTrue(ledger.goals(true).single().getBoolean("archived"))
            ledger.archivePlan(false, goal, false)
            ledger.saveWallet(null, null, "Bank", WalletType.BANK_ACCOUNT, "0")
            val bank = ledger.load().state.wallets.single { it.id != wallet }
            ledger.saveTransfer(id(), wallet, bank.id, "10000", "Transfer", today)
            assertEquals(1, ledger.transferHistory().size)
            PersonalExport.entries.forEach { assertTrue(ledger.export(month, it).isNotEmpty()) }
            val groupApi = ServerGroups(account)
            val otherGroups = ServerGroups(friend)
            val receiver = friend.loadProfile().email
            val sender = ServerPeopleRepository(account, account.loadProfile().email) { groupApi.refresh() }
            val inbox = ServerPeopleRepository(friend, receiver) { otherGroups.refresh() }
            sender.execute(PeopleCommand.AddFriend(receiver))
            inbox.execute(PeopleCommand.ReplyFriend(inbox.load().friends.single().id, true))
            assertEquals(ConnectionStatus.Accepted, sender.load().friends.single().status)
            assertNull(groupApi.create("Trip", "Test group"))
            val group = groupApi.state.value.ledger.groups.single()
            sender.execute(PeopleCommand.Invite(group.id, group.name, receiver))
            inbox.execute(PeopleCommand.ReplyInvite(inbox.load().invitations.single().id, true))
            assertEquals(group.id, otherGroups.state.value.ledger.groups.single().id)
            groupApi.refresh()
            val members = groupApi.state.value.ledger.groups.single().members.map { it.id }
            assertNull(groupApi.expense(group.id, id(), "Meal", "100000", "me", today.toString(),
                groupApi.state.value.categories.keys.first(), members, SplitMode.Equal, emptyMap()))
            groupApi.remind(group.id, groupApi.state.value.ledger.expenses.single().id)
            assertTrue(friend.accountRequest("GET", "notifications").getInt("unreadCount") > 0)
            friend.accountRequest("POST", "notifications/read-all")
            assertEquals(0, friend.accountRequest("GET", "notifications").getInt("unreadCount"))
            assertTrue(account.accountRequest("GET", "auth/sessions").getJSONArray("items").length() > 0)
            assertTrue(account.accountRequest("GET", "exchange-rates/convert?from=USD&to=VND&amount=1").getDouble("convertedAmount") > 0)
            assertEquals(listOf(50000L), groupApi.overviewBalances())
            assertNull(groupApi.settle(group.id, id(), members.single { it != "me" }, "me", "50000", today.toString()))
            assertEquals(listOf(0L), groupApi.overviewBalances())
            // A budget month analyzes the previous month, not the month of the plan.
            val planMonth = month.plusMonths(1)
            val ai = account.aiRequest("ai/analyses", JSONObject().put("month", planMonth.toString())
                .put("currencyCode", "VND").put("regenerate", false)).checked()
            assertEquals(planMonth.toString(), ai.getString("analysisMonth"))
            assertTrue(ai.getJSONObject("result").getString("summary").isNotBlank())
            val source = ai.getString("source")
            assertTrue(source in setOf("AI", "BASIC"))
            System.getenv("FINSYNC_TEST_AI_SOURCE")?.let { expected ->
                assertEquals(expected, source)
                val refreshed = account.aiRequest("ai/analyses", JSONObject().put("month", planMonth.toString())
                    .put("currencyCode", "VND").put("regenerate", true)).checked()
                assertEquals(expected, refreshed.getString("source"))
                assertEquals(ai.getInt("generationNumber") + 1, refreshed.getInt("generationNumber"))
                val suggestions = refreshed.getJSONObject("result").getJSONArray("budget_suggestions")
                if (suggestions.length() > 0) {
                    val suggestion = suggestions.getJSONObject(0)
                    val item = JSONObject().put("categoryId", suggestion.getString("category_id"))
                        .put("limitAmount", suggestion.getString("suggested_limit").toBigDecimal())
                    val apply = JSONObject().put("requestId", id()).put("analysisVersion", refreshed.getLong("version"))
                        .put("generationNumber", refreshed.getInt("generationNumber")).put("overIncomeConfirmed", true)
                        .put("items", org.json.JSONArray().put(item))
                    val applied = account.aiRequest("ai/analyses/${refreshed.getString("id")}/apply", apply).checked()
                    assertEquals(1, applied.getJSONArray("applicationHistory").length())
                }
            }
            assertNull(friend.signOut())
            assertNull(account.signOut())
        }
    }
}
