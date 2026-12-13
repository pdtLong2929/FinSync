package com.finsync.mobile.accessibility

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finsync.mobile.data.remote.NotificationItemDto
import com.finsync.mobile.domain.model.Category
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.Overview
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.domain.model.WalletType
import com.finsync.mobile.ui.budgets.BudgetScreen
import com.finsync.mobile.ui.budgets.BudgetUiState
import com.finsync.mobile.ui.goals.SavingsGoalsScreen
import com.finsync.mobile.ui.groups.GroupListScreen
import com.finsync.mobile.ui.groups.GroupUiState
import com.finsync.mobile.ui.notifications.NotificationInboxScreen
import com.finsync.mobile.ui.notifications.NotificationUiState
import com.finsync.mobile.ui.overview.OverviewScreen
import com.finsync.mobile.ui.overview.WalletOverviewUiState
import com.finsync.mobile.ui.transactions.TransactionEditorScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrimaryFlowsAccessibilityTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()
    private var hasSetContent = false
    private var currentContent by mutableStateOf<(@Composable () -> Unit)?>(null)

    @Test
    fun notificationFlowExposesAccessibleActionsAndSurvivesLargeTextScale() {
        setLargeTextContent {
            NotificationInboxScreen(
                state = NotificationUiState(
                    items = listOf(
                        NotificationItemDto(
                            id = "21",
                            type = "BUDGET_100",
                            title = "Budget limit reached",
                            body = "Food spending reached the current limit.",
                            budgetId = "8",
                            createdAt = "2026-06-15T10:00:00Z",
                        ),
                    ),
                ),
                onLoad = {},
                onLoadMore = {},
                onMarkRead = {},
                onOpen = {},
                onBack = {},
            )
        }

        composeRule.onNodeWithContentDescription("Unread notification").assertIsDisplayed()
        composeRule.onNodeWithTag("notification-open-21").assertIsDisplayed().assertHasClickAction()
        composeRule.onNodeWithTag("notification-mark-read-21").assertIsDisplayed().assertHasClickAction()
        composeRule.onNodeWithTag("notifications-back").assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun overviewAndTransactionActionsRemainAccessibleAtLargeTextScale() {
        val wallet = Wallet(
            id = "1",
            name = "Daily cash",
            type = WalletType.CASH,
            currency = "VND",
            openingBalance = Money("100000", "VND"),
            balance = Money("100000", "VND"),
            archived = false,
            version = 0,
        )
        val category = Category(id = "2", name = "Food", type = "EXPENSE", archived = false)

        setLargeTextContent {
            OverviewScreen(
                state = WalletOverviewUiState(
                    isLoading = false,
                    overview = Overview(emptyMap(), emptyList(), emptyList()),
                ),
                onRefresh = {},
                onAddWallet = {},
                onEditWallet = {},
                onArchiveWallet = {},
                onRestoreWallet = {},
                onToggleArchived = {},
                onToggleAmountPrivacy = {},
            )
        }
        composeRule.onNodeWithText("Add your first wallet").assertHasClickAction()

        setLargeTextContent {
            TransactionEditorScreen(
                wallets = listOf(wallet),
                categories = listOf(category),
                transaction = null,
                isSaving = false,
                onSave = {},
                onDismiss = {},
            )
        }
        composeRule.onNodeWithTag("transaction-title").assertIsDisplayed()
        composeRule.onNodeWithTag("transaction-amount").assertIsDisplayed()
        composeRule.onNodeWithText("Save transaction").assertHasClickAction()
    }

    @Test
    fun budgetGroupAndGoalActionsRemainAccessibleAtLargeTextScale() {
        val category = Category(id = "5", name = "Food", type = "EXPENSE", archived = false)
        setLargeTextContent {
            BudgetScreen(
                state = BudgetUiState(),
                expenseCategories = listOf(category),
                onLoadBudgets = {},
                onCreateBudget = { _, _, _, _, _ -> },
                onUpdateLimit = { _, _ -> },
                onDeleteBudget = {},
                onDrillDown = {},
                onClearDrillDown = {},
            )
        }
        composeRule.onNodeWithTag("budget-add-first").assertHasClickAction()

        setLargeTextContent {
            GroupListScreen(
                state = GroupUiState(),
                onLoadGroups = {},
                onCreateGroup = { _, _, _ -> },
                onSelectGroup = {},
                onOpenJoinInvitation = {},
            )
        }
        composeRule.onNodeWithTag("groups-create-first").assertHasClickAction()

        setLargeTextContent {
            SavingsGoalsScreen(
                goals = emptyList(),
                isSaving = false,
                error = null,
                onCreate = { _, _, _, _ -> },
                onOpenAllocation = {},
                onBack = {},
            )
        }
        composeRule.onNodeWithTag("goal-name-input").assertIsDisplayed()
        composeRule.onNodeWithTag("goal-create-button").assertHasClickAction()
    }

    private fun setLargeTextContent(content: @Composable () -> Unit) {
        if (!hasSetContent) {
            currentContent = content
            composeRule.setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                    MaterialTheme {
                        currentContent?.invoke()
                    }
                }
            }
            hasSetContent = true
        } else {
            composeRule.runOnUiThread { currentContent = content }
            composeRule.waitForIdle()
        }
    }
}
