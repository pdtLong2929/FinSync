package com.finsync.mobile.ui.transactions

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finsync.mobile.domain.model.Category
import com.finsync.mobile.domain.model.GroupMovementSource
import com.finsync.mobile.domain.model.GroupMovementSourceType
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.domain.model.TransactionDraft
import com.finsync.mobile.domain.model.TransactionFilters
import com.finsync.mobile.domain.model.TransactionScope
import com.finsync.mobile.domain.model.TransactionType
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.WalletType
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class TransactionFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val wallet = Wallet(
        id = "1",
        name = "Daily cash",
        type = WalletType.CASH,
        currency = "VND",
        openingBalance = Money("100000", "VND"),
        balance = Money("100000", "VND"),
        archived = false,
        version = 0,
    )
    private val category = Category(id = "2", name = "Food", type = "EXPENSE", archived = false)

    @Test
    fun editorSubmitsValidTransactionDraftAndRetainsInputsOnFailure() {
        val savedDraft = AtomicReference<TransactionDraft?>()
        val error = mutableStateOf<String?>(null)
        composeRule.setContent {
            MaterialTheme {
                TransactionEditorScreen(
                    wallets = listOf(wallet),
                    categories = listOf(category),
                    transaction = null,
                    isSaving = false,
                    error = error.value,
                    onSave = {
                        savedDraft.set(it)
                        error.value = "Unable to save transaction. Try again."
                    },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithTag("transaction-title").performTextInput("Lunch")
        composeRule.onNodeWithTag("transaction-amount").performTextInput("25000")
        composeRule.onNodeWithTag("transaction-date").performTextClearance()
        composeRule.onNodeWithTag("transaction-date").performTextInput("2026-06-01")
        composeRule.onNodeWithText("Save transaction").performClick()
        composeRule.waitForIdle()

        assertEquals("Lunch", savedDraft.get()?.title)
        assertEquals("25000", savedDraft.get()?.amount)
        assertEquals(TransactionScope.PERSONAL, savedDraft.get()?.scope)
        assertEquals(category.id, savedDraft.get()?.categoryId)
        composeRule.onNodeWithText("Unable to save transaction. Try again.").assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-title").assertIsDisplayed()
    }

    @Test
    fun editorSelectsAuthorizedGroupSourceAndSubmitsSourceDerivedMovement() {
        val savedDraft = AtomicReference<TransactionDraft?>()
        val source = GroupMovementSource(
            key = "expense:71",
            groupName = "Weekend trip",
            title = "Dinner",
            note = "Shared dinner",
            type = TransactionType.EXPENSE,
            amount = Money("25000", "VND"),
            transactionDate = LocalDate.parse("2026-06-01"),
            sourceType = GroupMovementSourceType.GROUP_EXPENSE,
            sourceId = "71",
        )
        composeRule.setContent {
            MaterialTheme {
                TransactionEditorScreen(
                    wallets = listOf(wallet),
                    categories = listOf(category),
                    transaction = null,
                    isSaving = false,
                    groupMovementSources = listOf(source),
                    groupMovementSourcesLoaded = true,
                    onSave = savedDraft::set,
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Scope: Personal").performClick()
        composeRule.onNodeWithText("Group movement").performClick()
        composeRule.onNodeWithText("Group source: Select source").performClick()
        composeRule.onNodeWithText("Weekend trip · Dinner · Expense · VND 25000").performClick()
        composeRule.onNodeWithText("Save transaction").performClick()
        composeRule.waitForIdle()

        val draft = savedDraft.get()
        assertEquals(TransactionScope.GROUP_MOVEMENT, draft?.scope)
        assertEquals(null, draft?.categoryId)
        assertEquals(TransactionType.EXPENSE, draft?.type)
        assertEquals("25000", draft?.amount)
        assertEquals("2026-06-01", draft?.transactionDate)
        assertEquals("71", draft?.groupExpenseId)
        assertEquals(null, draft?.settlementId)
        assertEquals(null, draft?.groupFundEntryId)
    }

    @Test
    fun editorDisablesGroupMovementWhenNoWalletMatchesSourceCurrency() {
        val source = GroupMovementSource(
            key = "settlement:72",
            groupName = "Weekend trip",
            title = "Settlement",
            note = null,
            type = TransactionType.INCOME,
            amount = Money("10.00", "USD"),
            transactionDate = LocalDate.parse("2026-06-02"),
            sourceType = GroupMovementSourceType.SETTLEMENT,
            sourceId = "72",
        )
        composeRule.setContent {
            MaterialTheme {
                TransactionEditorScreen(
                    wallets = listOf(wallet),
                    categories = listOf(category),
                    transaction = null,
                    isSaving = false,
                    groupMovementSources = listOf(source),
                    groupMovementSourcesLoaded = true,
                    onSave = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Scope: Personal").performClick()
        composeRule.onNodeWithText("Group movement").performClick()
        composeRule.onNodeWithText("Group source: Select source").performClick()
        composeRule.onNodeWithText("Weekend trip · Settlement · Settlement · USD 10.00").performClick()
        composeRule.onNodeWithText("Save transaction").assertIsNotEnabled()
    }

    @Test
    fun historyAppliesCombinedFiltersAndClearRestoresOriginalSearch() {
        val initialFilters = TransactionFilters(
            query = "lunch",
            type = TransactionType.EXPENSE,
            walletId = wallet.id,
            categoryId = category.id,
            dateFrom = LocalDate.parse("2026-06-01"),
            dateTo = LocalDate.parse("2026-06-30"),
            amountFrom = "1000",
            amountTo = "30000",
        )
        val applied = AtomicReference<TransactionFilters?>()
        var cleared = false
        composeRule.setContent {
            MaterialTheme {
                TransactionHistoryScreen(
                    state = TransactionHistoryUiState(filters = initialFilters),
                    onCreate = {},
                    onApplyFilters = { applied.set(it) },
                    onClearFilters = { cleared = true },
                    onSelect = {},
                    onLoadMore = {},
                )
            }
        }

        composeRule.onNodeWithTag("transaction-filter-query").assertIsDisplayed()
        composeRule.onNodeWithText("Apply filters").performClick()
        composeRule.onNodeWithText("Clear filters").performClick()

        assertEquals(initialFilters, applied.get())
        assertEquals(true, cleared)
    }

    @Test
    fun historyLabelsGroupMovementsInsteadOfShowingAnEmptyCategory() {
        val transaction = Transaction(
            id = "3",
            walletId = wallet.id,
            categoryId = null,
            categoryName = null,
            type = TransactionType.EXPENSE,
            scope = TransactionScope.GROUP_MOVEMENT,
            amount = Money("1000", "VND"),
            transactionDate = LocalDate.parse("2026-06-01"),
            title = "Shared dinner",
            note = null,
            attachments = emptyList(),
            version = 0,
            groupExpenseId = "71",
        )
        composeRule.setContent {
            MaterialTheme {
                TransactionHistoryScreen(
                    state = TransactionHistoryUiState(items = listOf(transaction)),
                    onCreate = {},
                    onApplyFilters = {},
                    onClearFilters = {},
                    onSelect = {},
                    onLoadMore = {},
                )
            }
        }

        composeRule.onNodeWithText("Shared dinner").assertIsDisplayed()
        composeRule.onNodeWithText("Group movement").assertIsDisplayed()
    }

    @Test
    fun detailRequiresDeleteConfirmationAndDisablesExpiredUndo() {
        var deleteConfirmed = false
        var attachmentRequested = false
        val transaction = Transaction(
            id = "1",
            walletId = wallet.id,
            categoryId = category.id,
            categoryName = category.name,
            type = TransactionType.EXPENSE,
            scope = TransactionScope.PERSONAL,
            amount = Money("1000", "VND"),
            transactionDate = LocalDate.parse("2026-06-01"),
            title = "Lunch",
            note = null,
            attachments = emptyList(),
            version = 0,
        )
        composeRule.setContent {
            MaterialTheme {
                TransactionDetailScreen(
                    transaction = transaction,
                    isBusy = false,
                    error = null,
                    attachmentError = "Receipt upload failed.",
                    undoExpiresAt = Instant.now().minusSeconds(1),
                    onEdit = {},
                    onDelete = { deleteConfirmed = true },
                    onUndo = {},
                    onAttach = { attachmentRequested = true },
                    onOpenAttachment = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Delete transaction").performClick()
        composeRule.onNodeWithText("Cancel").performClick()
        assertEquals(false, deleteConfirmed)
        composeRule.onNodeWithText("Undo deletion").assertIsNotEnabled()
        composeRule.onNodeWithText("Receipt upload failed.").assertIsDisplayed()
        composeRule.onNodeWithText("Attach receipt").performClick()
        assertEquals(true, attachmentRequested)
    }

    @Test
    fun groupMovementDetailDoesNotOfferEditOrDelete() {
        val transaction = Transaction(
            id = "2",
            walletId = wallet.id,
            categoryId = null,
            categoryName = null,
            type = TransactionType.EXPENSE,
            scope = TransactionScope.GROUP_MOVEMENT,
            amount = Money("1000", "VND"),
            transactionDate = LocalDate.parse("2026-06-01"),
            title = "Shared dinner",
            note = null,
            attachments = emptyList(),
            version = 0,
            groupExpenseId = "71",
        )
        composeRule.setContent {
            MaterialTheme {
                TransactionDetailScreen(
                    transaction = transaction,
                    isBusy = false,
                    error = null,
                    attachmentError = null,
                    undoExpiresAt = null,
                    onEdit = {},
                    onDelete = {},
                    onUndo = {},
                    onAttach = {},
                    onOpenAttachment = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Group movement · Group expense").assertIsDisplayed()
        composeRule.onAllNodesWithText("Edit transaction").assertCountEquals(0)
        composeRule.onAllNodesWithText("Delete transaction").assertCountEquals(0)
    }
}
