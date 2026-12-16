package com.finsync.mobile.ui.profile

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finsync.mobile.data.remote.BankAlertParseResponseDto
import com.finsync.mobile.data.remote.UserProfileDto
import com.finsync.mobile.domain.model.DebtSuggestion
import com.finsync.mobile.domain.model.GroupBalances
import com.finsync.mobile.domain.model.MemberBalance
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.ui.groups.GroupBalancesScreen
import com.finsync.mobile.ui.transactions.BankAlertPrefill
import com.finsync.mobile.ui.transactions.BankAlertReviewScreen
import com.finsync.mobile.ui.transactions.BankAlertUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class ProfileAndBankAlertFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun profileScreenEditsNameAndSubmitsChangePassword() {
        val savedName = AtomicReference<String>()
        val passwordChangeArgs = AtomicReference<Triple<String, String, String>>()
        val profile = UserProfileDto(
            id = "u-1",
            email = "linh@finsync.app",
            displayName = "Linh Tran",
            phoneNumber = "0901234567",
            defaultCurrency = "VND",
        )

        composeRule.setContent {
            MaterialTheme {
                ProfileScreen(
                    state = ProfileUiState(profile = profile),
                    onLoad = {},
                    onSaveProfile = { name, _, _ -> savedName.set(name) },
                    onChangePassword = { current, next, confirm ->
                        passwordChangeArgs.set(Triple(current, next, confirm))
                    },
                    onSignOut = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("profile-display-name").assertIsDisplayed()
        composeRule.onNodeWithTag("profile-edit-button").performScrollTo().performClick()
        composeRule.onNodeWithTag("edit-profile-name").performTextClearance()
        composeRule.onNodeWithTag("edit-profile-name").performTextInput("Linh Nguyen")
        composeRule.onNodeWithTag("edit-profile-save").performClick()
        composeRule.waitForIdle()
        assertEquals("Linh Nguyen", savedName.get())

        composeRule.onNodeWithTag("profile-change-password-button").performScrollTo().performClick()
        composeRule.onNodeWithTag("pw-current").performTextInput("OldPass123")
        composeRule.onNodeWithTag("pw-new").performTextInput("NewPass123")
        composeRule.onNodeWithTag("pw-confirm").performTextInput("NewPass123")
        composeRule.onNodeWithTag("pw-update").performClick()
        composeRule.waitForIdle()
        assertEquals(Triple("OldPass123", "NewPass123", "NewPass123"), passwordChangeArgs.get())
    }

    @Test
    fun bankAlertReviewConfirmsParsedResultIntoDraftPrefill() {
        val prefillRef = AtomicReference<BankAlertPrefill>()
        val parsedResult = BankAlertParseResponseDto(
            accepted = true,
            reason = "PARSED_VND_DEBIT",
            source = "Vietcombank",
            direction = "EXPENSE",
            amount = "150000",
            currency = "VND",
            referenceCode = "FT261209AB",
            suggestedNote = "Vietcombank EXPENSE 150000 VND Ref FT261209AB",
        )

        composeRule.setContent {
            MaterialTheme {
                BankAlertReviewScreen(
                    state = BankAlertUiState(result = parsedResult),
                    onParse = { _, _ -> },
                    onConfirmAsDraft = { prefillRef.set(it) },
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("EXPENSE: VND 150000").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("bank-alert-confirm-draft").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("150000", prefillRef.get()?.amount)
        assertEquals("Vietcombank alert", prefillRef.get()?.title)
    }

    @Test
    fun groupBalancesReminderTriggersCallbackAndRendersStatus() {
        val reminderPair = AtomicReference<Pair<String, String>>()
        val balances = GroupBalances(
            "VND",
            listOf(
                MemberBalance("1", "Alice", Money("60000", "VND")),
                MemberBalance("2", "Bob", Money("-60000", "VND")),
            ),
            listOf(DebtSuggestion("2", "1", Money("60000", "VND"))),
        )

        composeRule.setContent {
            MaterialTheme {
                GroupBalancesScreen(
                    balances = balances,
                    settlements = emptyList(),
                    fundEntries = emptyList(),
                    error = null,
                    onOpenSettlement = { _, _, _ -> },
                    reminderMessage = "Debt reminder notification sent.",
                    onSendReminder = { payer, receiver -> reminderPair.set(payer to receiver) },
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("balances-reminder-message").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("send-debt-reminder-2-1").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("2" to "1", reminderPair.get())
    }
}
