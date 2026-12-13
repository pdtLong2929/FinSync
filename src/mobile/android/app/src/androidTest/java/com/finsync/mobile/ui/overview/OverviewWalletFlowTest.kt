package com.finsync.mobile.ui.overview

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.Overview
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.domain.model.WalletDraft
import com.finsync.mobile.domain.model.WalletType
import com.finsync.mobile.ui.overview.AmountPrivacyState
import com.finsync.mobile.ui.wallets.WalletEditorScreen
import com.finsync.mobile.ui.wallets.WalletCard
import com.finsync.mobile.ui.auth.AuthScreen
import com.finsync.mobile.ui.auth.AuthUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class OverviewWalletFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun emptyOverviewExplainsThatNoWalletsExist() {
        setOverview(
            WalletOverviewUiState(
                isLoading = false,
                overview = Overview(emptyMap(), emptyList(), emptyList()),
            ),
        )

        composeRule.onNodeWithText("No wallets yet").assertIsDisplayed()
        composeRule.onNodeWithText("Add your first wallet").assertIsDisplayed()
    }

    @Test
    fun overviewKeepsCurrenciesSeparateAndCanHideAndRevealAmounts() {
        val state = mutableStateOf(
            WalletOverviewUiState(
                isLoading = false,
                overview = Overview(
                    balancesByCurrency = mapOf(
                        "VND" to Money("150000", "VND"),
                        "USD" to Money("12.34", "USD"),
                    ),
                    income = emptyList(),
                    spending = emptyList(),
                ),
                amountPrivacy = AmountPrivacyState(isHidden = true),
            )
        )
        composeRule.setContent {
            MaterialTheme {
                OverviewScreen(
                    state = state.value,
                    onRefresh = {},
                    onAddWallet = {},
                    onEditWallet = {},
                    onArchiveWallet = {},
                    onRestoreWallet = {},
                    onToggleArchived = {},
                    onToggleAmountPrivacy = {
                        state.value = state.value.copy(
                            amountPrivacy = state.value.amountPrivacy.copy(isHidden = false),
                        )
                    },
                )
            }
        }

        composeRule.onNodeWithText("VND").assertIsDisplayed()
        composeRule.onNodeWithText("USD").assertIsDisplayed()
        composeRule.onAllNodesWithText("••••").assertCountEquals(4)

        composeRule.onNodeWithContentDescription("Show balances").performClick()
        composeRule.onAllNodesWithText("150000").assertCountEquals(1)
        composeRule.onAllNodesWithText("12.34").assertCountEquals(1)
    }

    @Test
    fun walletEditorSubmitsNewWalletDraft() {
        var savedDraft: WalletDraft? = null
        composeRule.setContent {
            MaterialTheme {
                WalletEditorScreen(
                    wallet = null,
                    isSaving = false,
                    onSave = { savedDraft = it },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithTag("wallet-name").performTextInput("Travel cash")
        composeRule.onNodeWithTag("wallet-opening-balance").performTextInput("125000")
        composeRule.onNodeWithText("Save wallet").performClick()
        composeRule.waitForIdle()

        assertEquals(
            WalletDraft(
                name = "Travel cash",
                type = WalletType.CASH,
                currency = "VND",
                openingBalance = "125000",
            ),
            savedDraft,
        )
    }

    @Test
    fun walletEditorLoadsExistingValuesForEditing() {
        val wallet = Wallet(
            id = "1",
            name = "Travel cash",
            type = WalletType.CASH,
            currency = "VND",
            openingBalance = Money("125000", "VND"),
            balance = Money("125000", "VND"),
            archived = false,
            version = 0,
        )
        var savedDraft: WalletDraft? = null
        composeRule.setContent {
            MaterialTheme {
                WalletEditorScreen(
                    wallet = wallet,
                    isSaving = false,
                    onSave = { savedDraft = it },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Edit wallet").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet-name").assertIsDisplayed()
        composeRule.onNodeWithTag("wallet-opening-balance").assertIsDisplayed()
        composeRule.onNodeWithText("Save wallet").performClick()

        assertEquals(
            WalletDraft("Travel cash", WalletType.CASH, "VND", "125000"),
            savedDraft,
        )
    }

    @Test
    fun walletActionsExposeEditArchiveAndRestoreCallbacks() {
        val wallet = Wallet(
            id = "1",
            name = "Cash",
            type = WalletType.CASH,
            currency = "VND",
            openingBalance = Money("100000", "VND"),
            balance = Money("90000", "VND"),
            archived = false,
            version = 0,
        )
        val archivedId = AtomicReference<String?>()
        val restoredId = AtomicReference<String?>()
        val displayedWallet = mutableStateOf(wallet)
        composeRule.setContent {
            MaterialTheme {
                WalletCard(
                    wallet = displayedWallet.value,
                    hidden = false,
                    onEdit = {},
                    onArchive = {
                        archivedId.set(wallet.id)
                        displayedWallet.value = displayedWallet.value.copy(archived = true)
                    },
                    onRestore = {
                        restoredId.set(displayedWallet.value.id)
                        displayedWallet.value = displayedWallet.value.copy(archived = false)
                    },
                )
            }
        }

        composeRule.onNodeWithTag("wallet-archive-1").performClick()
        composeRule.waitForIdle()
        assertEquals("1", archivedId.get())

        composeRule.onNodeWithTag("wallet-restore-1").performClick()
        composeRule.waitForIdle()
        assertEquals("1", restoredId.get())
    }

    @Test
    fun registrationFormSubmitsCredentialsAndPasswordMode() {
        val submitted = AtomicReference<Triple<String, String, Boolean>?>()
        composeRule.setContent {
            MaterialTheme {
                AuthScreen(
                    state = AuthUiState(),
                    onSubmit = { email, password, isRegistering ->
                        submitted.set(Triple(email, password, isRegistering))
                    },
                )
            }
        }

        composeRule.onNodeWithText("Create a new account").performClick()
        composeRule.onNodeWithTag("auth-email").performTextInput("user@example.invalid")
        composeRule.onNodeWithTag("auth-password").performTextInput("a-long-secure-password")
        composeRule.onNodeWithText("Create account").performClick()

        assertEquals(
            Triple("user@example.invalid", "a-long-secure-password", true),
            submitted.get(),
        )
    }

    private fun setOverview(
        state: WalletOverviewUiState,
        onEditWallet: (Wallet) -> Unit = {},
        onArchiveWallet: (Wallet) -> Unit = {},
        onRestoreWallet: (Wallet) -> Unit = {},
    ) {
        composeRule.setContent {
            MaterialTheme {
                OverviewScreen(
                    state = state,
                    onRefresh = {},
                    onAddWallet = {},
                    onEditWallet = onEditWallet,
                    onArchiveWallet = onArchiveWallet,
                    onRestoreWallet = onRestoreWallet,
                    onToggleArchived = {},
                    onToggleAmountPrivacy = {},
                )
            }
        }
    }
}
