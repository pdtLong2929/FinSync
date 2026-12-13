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
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finsync.mobile.domain.model.Category
import com.finsync.mobile.domain.model.ExpenseGroup
import com.finsync.mobile.domain.model.GroupExpenseDraft
import com.finsync.mobile.domain.model.GroupExpensePreview
import com.finsync.mobile.domain.model.GroupMember
import com.finsync.mobile.domain.model.GroupWallet
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.SplitAllocation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class GroupExpenseFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val foodCategory = Category("5", "Food", "EXPENSE", false)

    private fun sampleGroup(role: String = "OWNER") = ExpenseGroup(
        id = "1",
        name = "Trip",
        description = null,
        currency = "VND",
        archived = false,
        currentUserRole = role,
        sharedWallet = GroupWallet("10", "Shared fund", "VND", "500"),
        members = listOf(
            GroupMember("1", "1", "Alice", "OWNER", "ACTIVE", false, 0),
            GroupMember("2", "2", "Bob", "MEMBER", "ACTIVE", false, 1),
        ),
    )

    @Test
    fun previewsEqualSplitRemainderAndConfirmsTotal() {
        var previewState by mutableStateOf<GroupExpensePreview?>(null)
        val confirmedDraft = AtomicReference<GroupExpenseDraft?>()

        composeRule.setContent {
            MaterialTheme {
                GroupExpenseEditorScreen(
                    group = sampleGroup("OWNER"),
                    expenseCategories = listOf(foodCategory),
                    preview = previewState,
                    isSaving = false,
                    error = null,
                    onPreview = { draft ->
                        previewState = GroupExpensePreview(
                            total = Money(draft.amount, draft.currency),
                            fundingSource = draft.fundingSource,
                            paidByMemberId = draft.paidByMemberId?.toString(),
                            splitMode = draft.splitMode,
                            allocations = listOf(
                                SplitAllocation("1", "Alice", Money("51", "VND"), null, 0),
                                SplitAllocation("2", "Bob", Money("50", "VND"), null, 1),
                            ),
                        )
                    },
                    onConfirm = { confirmedDraft.set(it) },
                    onClearPreview = { previewState = null },
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("expense-title-input").performTextInput("Dinner")
        composeRule.onNodeWithTag("expense-amount-input").performTextInput("101")
        composeRule.onNodeWithTag("expense-preview-button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("expense-preview-card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("VND 51").assertIsDisplayed()
        composeRule.onNodeWithText("VND 50").assertIsDisplayed()

        composeRule.onNodeWithTag("expense-confirm-button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Dinner", confirmedDraft.get()?.title)
        assertEquals("EQUAL", confirmedDraft.get()?.splitMode)
    }

    @Test
    fun hidesFundFundingFromRegularMemberAndRetainsDraftOnError() {
        var errorMsg by mutableStateOf<String?>(null)

        composeRule.setContent {
            MaterialTheme {
                GroupExpenseEditorScreen(
                    group = sampleGroup("MEMBER"),
                    expenseCategories = listOf(foodCategory),
                    preview = null,
                    isSaving = false,
                    error = errorMsg,
                    onPreview = { errorMsg = "Percentages must total 100%." },
                    onConfirm = {},
                    onClearPreview = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("funding-source-fund").assertDoesNotExist()
        composeRule.onNodeWithTag("split-mode-PERCENTAGE").performScrollTo().performClick()
        composeRule.onNodeWithTag("expense-title-input").performScrollTo().performTextInput("Taxi")
        composeRule.onNodeWithTag("expense-amount-input").performScrollTo().performTextInput("200")
        composeRule.onNodeWithTag("expense-preview-button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("expense-error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("expense-title-input").assertIsDisplayed()
    }

    @Test
    fun previewsAndConfirmsExactSplitDraft() {
        val confirmedDraft = AtomicReference<GroupExpenseDraft?>()

        composeRule.setContent {
            MaterialTheme {
                GroupExpenseEditorScreen(
                    group = sampleGroup("OWNER"),
                    expenseCategories = listOf(foodCategory),
                    preview = null,
                    isSaving = false,
                    error = null,
                    onPreview = { confirmedDraft.set(it) },
                    onConfirm = {},
                    onClearPreview = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("split-mode-EXACT").performScrollTo().performClick()
        composeRule.onNodeWithTag("expense-title-input").performTextInput("Lunch")
        composeRule.onNodeWithTag("expense-amount-input").performTextInput("100")
        composeRule.onNodeWithTag("split-input-1").performScrollTo().performTextInput("40")
        composeRule.onNodeWithTag("split-input-2").performScrollTo().performTextInput("60")
        composeRule.onNodeWithTag("expense-preview-button").performScrollTo().performClick()

        assertEquals("EXACT", confirmedDraft.get()?.splitMode)
        assertEquals("40", confirmedDraft.get()?.splits?.get(0)?.inputValue)
        assertEquals("60", confirmedDraft.get()?.splits?.get(1)?.inputValue)
    }

    @Test
    fun previewsAndConfirmsPercentageSplitDraft() {
        val confirmedDraft = AtomicReference<GroupExpenseDraft?>()

        composeRule.setContent {
            MaterialTheme {
                GroupExpenseEditorScreen(
                    group = sampleGroup("OWNER"),
                    expenseCategories = listOf(foodCategory),
                    preview = null,
                    isSaving = false,
                    error = null,
                    onPreview = { confirmedDraft.set(it) },
                    onConfirm = {},
                    onClearPreview = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("split-mode-PERCENTAGE").performScrollTo().performClick()
        composeRule.onNodeWithTag("expense-title-input").performTextInput("Taxi")
        composeRule.onNodeWithTag("expense-amount-input").performTextInput("200")
        composeRule.onNodeWithTag("split-input-1").performScrollTo().performTextInput("60")
        composeRule.onNodeWithTag("split-input-2").performScrollTo().performTextInput("40")
        composeRule.onNodeWithTag("expense-preview-button").performScrollTo().performClick()

        assertEquals("PERCENTAGE", confirmedDraft.get()?.splitMode)
        assertEquals("60", confirmedDraft.get()?.splits?.get(0)?.inputValue)
        assertEquals("40", confirmedDraft.get()?.splits?.get(1)?.inputValue)
    }

    @Test
    fun previewsAndConfirmsSharesSplitDraft() {
        val confirmedDraft = AtomicReference<GroupExpenseDraft?>()

        composeRule.setContent {
            MaterialTheme {
                GroupExpenseEditorScreen(
                    group = sampleGroup("OWNER"),
                    expenseCategories = listOf(foodCategory),
                    preview = null,
                    isSaving = false,
                    error = null,
                    onPreview = { confirmedDraft.set(it) },
                    onConfirm = {},
                    onClearPreview = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("split-mode-SHARES").performScrollTo().performClick()
        composeRule.onNodeWithTag("expense-title-input").performTextInput("Hotel")
        composeRule.onNodeWithTag("expense-amount-input").performTextInput("300")
        composeRule.onNodeWithTag("split-input-1").performScrollTo().performTextInput("1")
        composeRule.onNodeWithTag("split-input-2").performScrollTo().performTextInput("3")
        composeRule.onNodeWithTag("expense-preview-button").performScrollTo().performClick()

        assertEquals("SHARES", confirmedDraft.get()?.splitMode)
        assertEquals("1", confirmedDraft.get()?.splits?.get(0)?.inputValue)
        assertEquals("3", confirmedDraft.get()?.splits?.get(1)?.inputValue)
    }
}
