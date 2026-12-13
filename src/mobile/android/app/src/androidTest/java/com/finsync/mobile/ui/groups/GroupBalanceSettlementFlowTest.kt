package com.finsync.mobile.ui.groups

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finsync.mobile.domain.model.DebtSuggestion
import com.finsync.mobile.domain.model.FundEntry
import com.finsync.mobile.domain.model.GroupBalances
import com.finsync.mobile.domain.model.MemberBalance
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.Settlement
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assert.assertEquals
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class GroupBalanceSettlementFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun showsDebtDirectionAndFundHistory() {
        val balances = GroupBalances(
            "VND",
            listOf(
                MemberBalance("1", "Alice", Money("60", "VND")),
                MemberBalance("2", "Bob", Money("-60", "VND")),
            ),
            listOf(DebtSuggestion("2", "1", Money("60", "VND"))),
        )
        val fundEntries = listOf(
            FundEntry("10", "CONTRIBUTION", "2", "Bob", Money("500", "VND"),
                "2026-06-10", null),
        )

        composeRule.setContent {
            MaterialTheme {
                GroupBalancesScreen(
                    balances = balances,
                    settlements = listOf(
                        Settlement("11", "2", "Bob", "1", "Alice",
                            Money("20", "VND"), "2026-06-11", null, "CONFIRMED")
                    ),
                    fundEntries = fundEntries,
                    error = null,
                    onOpenSettlement = { _, _, _ -> },
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("outside-payment-disclaimer").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("member-balance-1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("member-balance-2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Bob paid Alice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("CONTRIBUTION").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun partialSettlementReviewAndCancel() {
        var cancelled = false
        val confirmed = AtomicReference<List<Long>?>()

        composeRule.setContent {
            MaterialTheme {
                SettlementScreen(
                    currency = "VND",
                    payerMemberId = "2",
                    receiverMemberId = "1",
                    initialAmount = "20",
                    isSaving = false,
                    error = null,
                    onConfirm = { payer, receiver, amount, date, note ->
                        confirmed.set(listOf(payer, receiver))
                    },
                    onCancel = { cancelled = true },
                )
            }
        }

        composeRule.onNodeWithTag("settlement-disclaimer").assertIsDisplayed()
        composeRule.onNodeWithTag("settlement-confirm-button").performScrollTo().performClick()
        composeRule.onNodeWithTag("settlement-cancel-button").performScrollTo().performClick()

        assertEquals(listOf(2L, 1L), confirmed.get())
        assert(cancelled)
    }
}
