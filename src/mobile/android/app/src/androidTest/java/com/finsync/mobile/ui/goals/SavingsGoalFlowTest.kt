package com.finsync.mobile.ui.goals

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.SavingsGoal
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.domain.model.WalletType
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
@Suppress("ktlint")
class SavingsGoalFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val goal = SavingsGoal(
        "1", "Emergency", "VND",
        Money("1000", "VND"), "2026-12-01", null,
        Money("250", "VND"), false, 1L)

    @Test
    fun createsGoalAndDisplaysProgress() {
        val created = AtomicReference<Triple<String, String, String>?>(null)
        composeRule.setContent {
            MaterialTheme {
                SavingsGoalsScreen(
                    goals = listOf(goal),
                    isSaving = false,
                    error = null,
                    onCreate = { name, currency, target, _ ->
                        created.set(Triple(name, currency, target))
                    },
                    onOpenAllocation = {},
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithTag("goal-name-input").performTextInput("Emergency")
        composeRule.onNodeWithTag("goal-target-input").performTextInput("1000")
        composeRule.onNodeWithTag("goal-create-button").performClick()
        composeRule.onNodeWithTag("goal-progress-1").assertIsDisplayed()
        assert(created.get()?.first == "Emergency")
    }

    @Test
    fun incompatibleCurrencyShowsNoCompatibleWallet() {
        val usdWallet = Wallet(
            "2", "USD Wallet", WalletType.CASH, "USD",
            Money("0", "USD"), Money("500", "USD"), false, 1L)
        composeRule.setContent {
            MaterialTheme {
                GoalAllocationScreen(
                    goal = goal,
                    wallets = listOf(usdWallet),
                    isSaving = false,
                    error = null,
                    onAllocate = { _, _, _ -> },
                    onRelease = { _, _, _ -> },
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithTag("allocation-currency-error").assertIsDisplayed()
    }

    @Test
    fun allocateAndReleaseButtonsRequireSelectedWallet() {
        val vndWallet = Wallet(
            "3", "VND Wallet", WalletType.BANK, "VND",
            Money("0", "VND"), Money("750", "VND"), false, 1L)
        composeRule.setContent {
            MaterialTheme {
                GoalAllocationScreen(
                    goal = goal,
                    wallets = listOf(vndWallet),
                    isSaving = false,
                    error = "Wallet has insufficient available balance after existing allocations.",
                    onAllocate = { _, _, _ -> },
                    onRelease = { _, _, _ -> },
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithTag("allocation-wallet-3").performClick()
        composeRule.onNodeWithTag("allocation-confirm-button").assertIsDisplayed()
        composeRule.onNodeWithTag("release-confirm-button").assertIsDisplayed()
        composeRule.onNodeWithTag("allocation-error").assertIsDisplayed()
    }
}
