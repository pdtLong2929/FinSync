package com.finsync.mobile.ui.wallets

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.TransferDraft
import com.finsync.mobile.domain.model.TransferPreview
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.domain.model.WalletType
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransferFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val source = wallet("1", "Daily cash", "100.00")
    private val destination = wallet("2", "Savings", "25.00")

    @Test
    fun previewMustBeReviewedBeforeConfirmation() {
        val state = mutableStateOf(TransferUiState(wallets = listOf(source, destination)))
        var reviewedDraft: TransferDraft? = null
        var confirmed = false
        composeRule.setContent {
            MaterialTheme {
                TransferScreen(
                    state = state.value,
                    onPreview = { draft ->
                        reviewedDraft = draft
                        state.value = state.value.copy(
                            draft = draft,
                            preview = preview(),
                        )
                    },
                    onConfirm = { confirmed = true },
                    onCancelReview = { state.value = state.value.copy(preview = null) },
                    onDismissMessage = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("transfer-amount").performTextInput("30")
        composeRule.onNodeWithText("Review transfer").performClick()
        composeRule.onNodeWithText("Review transfer").assertIsDisplayed()
        composeRule.onNodeWithText("Source after: 70 VND").assertIsDisplayed()
        assertEquals("30", reviewedDraft?.amount)

        composeRule.onNodeWithText("Confirm transfer").performClick()
        assertEquals(true, confirmed)
    }

    @Test
    fun cancellingReviewDoesNotConfirmTransfer() {
        val state = mutableStateOf(
            TransferUiState(
                wallets = listOf(source, destination),
                draft = TransferDraft("1", "2", "30", "2026-11-25"),
                preview = preview(),
            ),
        )
        var confirmed = false
        composeRule.setContent {
            MaterialTheme {
                TransferScreen(
                    state = state.value,
                    onPreview = {},
                    onConfirm = { confirmed = true },
                    onCancelReview = { state.value = state.value.copy(preview = null) },
                    onDismissMessage = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Cancel review").performClick()
        composeRule.onNodeWithText("Confirm transfer").assertIsNotDisplayed()
        assertEquals(false, confirmed)
    }

    @Test
    fun staleReviewRequiresAnotherPreview() {
        val state = mutableStateOf(
            TransferUiState(
                wallets = listOf(source, destination),
                draft = TransferDraft("1", "2", "30", "2026-11-25"),
                preview = preview(),
            ),
        )
        var confirmed = false
        composeRule.setContent {
            MaterialTheme {
                TransferScreen(
                    state = state.value,
                    onPreview = {},
                    onConfirm = {
                        state.value = state.value.copy(
                            preview = null,
                            error = "Wallet balances changed. Review the transfer again.",
                        )
                    },
                    onCancelReview = {},
                    onDismissMessage = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Confirm transfer").performClick()
        composeRule.onNodeWithText("Wallet balances changed. Review the transfer again.").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm transfer").assertIsNotDisplayed()
        assertEquals(false, confirmed)
    }

    @Test
    fun serverErrorRetainsDraftAndDisablesConfirmationWhenPreviewIsInvalid() {
        val state = TransferUiState(
            wallets = listOf(source, destination),
            draft = TransferDraft("1", "2", "30", "2026-11-25"),
            preview = preview(canConfirm = false, message = "Source wallet has insufficient funds."),
            error = "The server returned an error (503).",
        )
        composeRule.setContent {
            MaterialTheme {
                TransferScreen(
                    state = state,
                    onPreview = {},
                    onConfirm = {},
                    onCancelReview = {},
                    onDismissMessage = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("The server returned an error (503).").assertIsDisplayed()
        composeRule.onNodeWithText("Source wallet has insufficient funds.").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm transfer").assertIsNotEnabled()
        composeRule.onNodeWithText("30").assertIsDisplayed()
    }

    private fun preview(
        canConfirm: Boolean = true,
        message: String? = null,
    ) = TransferPreview(
        sourceBalanceBefore = Money("100", "VND"),
        sourceBalanceAfter = Money("70", "VND"),
        destinationBalanceBefore = Money("25", "VND"),
        destinationBalanceAfter = Money("55", "VND"),
        canConfirm = canConfirm,
        message = message,
    )

    private fun wallet(id: String, name: String, balance: String) = Wallet(
        id = id,
        name = name,
        type = WalletType.CASH,
        currency = "VND",
        openingBalance = Money(balance, "VND"),
        balance = Money(balance, "VND"),
        archived = false,
        version = 0,
    )
}
