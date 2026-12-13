package com.finsync.mobile.ui.budgets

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
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finsync.mobile.domain.model.Category
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.domain.model.TransactionScope
import com.finsync.mobile.domain.model.TransactionType
import com.finsync.mobile.ui.reports.CategoryReportItem
import com.finsync.mobile.ui.reports.DrillDownState
import com.finsync.mobile.ui.reports.ReportScreen
import com.finsync.mobile.ui.reports.ReportScreenState
import com.finsync.mobile.ui.reports.ReportTab
import com.finsync.mobile.ui.reports.ReportUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class BudgetReportFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val foodCategory = Category(id = "5", name = "Food", type = "EXPENSE", archived = false)

    @Test
    fun budgetStatusShowsOver100PercentWithoutCappingAndEmptyStateWhenNoneSet() {
        var state by mutableStateOf(BudgetUiState(budgets = emptyList()))
        composeRule.setContent {
            MaterialTheme {
                BudgetScreen(
                    state = state,
                    expenseCategories = listOf(foodCategory),
                    onLoadBudgets = {},
                    onCreateBudget = { _, _, _, _, _ -> },
                    onUpdateLimit = { _, _ -> },
                    onDeleteBudget = {},
                    onDrillDown = {},
                    onClearDrillDown = {},
                    defaultCurrency = "VND",
                )
            }
        }

        composeRule.onNodeWithTag("budget-empty-state").assertIsDisplayed()
        composeRule.onNodeWithText("No budgets set").assertIsDisplayed()

        state = BudgetUiState(
            budgets = listOf(
                BudgetStatusItem(
                    id = 1L,
                    categoryId = 5L,
                    categoryName = "Food",
                    currency = "VND",
                    periodType = "MONTHLY",
                    periodStart = LocalDate.of(2026, 6, 1),
                    periodEnd = LocalDate.of(2026, 6, 30),
                    limitAmount = BigDecimal("1000"),
                    spentAmount = BigDecimal("1200"),
                    percentage = 120.0,
                ),
            ),
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("budget-card-1").assertIsDisplayed()
        composeRule.onNodeWithText("120%").assertIsDisplayed()
        composeRule.onNodeWithText("100%+").assertIsDisplayed()
        composeRule.onNodeWithText("Remaining: VND -200").assertIsDisplayed()
    }

    @Test
    fun budgetEditorValidatesPositiveLimitAndSubmitsValidBudget() {
        val created = AtomicReference<BigDecimal?>()
        composeRule.setContent {
            MaterialTheme {
                BudgetScreen(
                    state = BudgetUiState(budgets = emptyList()),
                    expenseCategories = listOf(foodCategory),
                    onLoadBudgets = {},
                    onCreateBudget = { _, _, _, _, limit -> created.set(limit) },
                    onUpdateLimit = { _, _ -> },
                    onDeleteBudget = {},
                    onDrillDown = {},
                    onClearDrillDown = {},
                    defaultCurrency = "VND",
                )
            }
        }

        composeRule.onNodeWithTag("budget-fab").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("budget-limit-amount").performTextInput("0")
        composeRule.onNodeWithTag("budget-save-button").performClick()
        composeRule.onNodeWithTag("budget-validation-error").assertIsDisplayed()
        assertEquals(null, created.get())

        composeRule.onNodeWithTag("budget-category-field").performClick()
        composeRule.onNodeWithTag("budget-category-option-5").performClick()
        composeRule.onNodeWithTag("budget-limit-amount").performTextClearance()
        composeRule.onNodeWithTag("budget-limit-amount").performTextInput("5000")
        composeRule.onNodeWithTag("budget-save-button").performClick()
        composeRule.waitForIdle()

        assertEquals(BigDecimal("5000"), created.get())
    }

    @Test
    fun reportDrillDownAndInvalidRangeRetentionPreserveLastValidResult() {
        val validCategoryResult = ReportUiState.CategoryReport(
            listOf(
                CategoryReportItem(
                    categoryId = 5L,
                    categoryName = "Food",
                    total = BigDecimal("500"),
                    currency = "VND",
                ),
            ),
        )
        var screenState by mutableStateOf(
            ReportScreenState(
                reportState = validCategoryResult,
                lastValidState = validCategoryResult,
            ),
        )
        val drillDownTx = Transaction(
            id = "99",
            walletId = "1",
            categoryId = "5",
            categoryName = "Food",
            type = TransactionType.EXPENSE,
            scope = TransactionScope.PERSONAL,
            amount = Money("500", "VND"),
            transactionDate = LocalDate.of(2026, 6, 10),
            title = "Team lunch",
            note = null,
            attachments = emptyList(),
            version = 0L,
        )

        composeRule.setContent {
            MaterialTheme {
                ReportScreen(
                    state = screenState,
                    expenseCategories = listOf(foodCategory),
                    initialCurrency = "VND",
                    initialFrom = LocalDate.of(2026, 6, 1),
                    initialTo = LocalDate.of(2026, 6, 30),
                    onLoadCategoryReport = { _, from, to ->
                        if (from.isAfter(to)) {
                            screenState = screenState.copy(
                                dateRangeError = "Start date must be before end date",
                            )
                        }
                    },
                    onLoadCompareReport = { _, _, _ -> },
                    onLoadTrendReport = { _, _, _ -> },
                    onCategoryClick = { catId, _, _, _ ->
                        screenState = screenState.copy(
                            drillDown = DrillDownState(
                                categoryId = catId,
                                transactions = listOf(drillDownTx),
                            ),
                        )
                    },
                    onClearDrillDown = {
                        screenState = screenState.copy(drillDown = DrillDownState())
                    },
                )
            }
        }

        // Tap category item -> drill-down transactions appear
        composeRule.onNodeWithTag("report-category-item-5").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("report-drilldown-panel").assertIsDisplayed()
        composeRule.onNodeWithTag("report-drilldown-tx-99").assertIsDisplayed()

        // Enter invalid date range (from > to) -> inline error shown & last valid category item still visible
        composeRule.onNodeWithTag("report-date-from").performTextClearance()
        composeRule.onNodeWithTag("report-date-from").performTextInput("2026-07-05")
        composeRule.onNodeWithTag("report-date-to").performTextClearance()
        composeRule.onNodeWithTag("report-date-to").performTextInput("2026-07-01")
        composeRule.onNodeWithTag("report-apply-filter").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("report-date-error").assertIsDisplayed()
        composeRule.onNodeWithText("Start date must be before end date").assertIsDisplayed()
        composeRule.onNodeWithTag("report-category-item-5").assertIsDisplayed()
    }

    @Test
    fun compareTabDisplaysNaWhenPreviousBaselineIsZeroAndCategoryShowsEmptyState() {
        var screenState by mutableStateOf(
            ReportScreenState(
                reportState = ReportUiState.CompareReport(
                    current = BigDecimal("400"),
                    previous = BigDecimal.ZERO,
                    growthPercent = null,
                ),
            ),
        )
        composeRule.setContent {
            MaterialTheme {
                ReportScreen(
                    state = screenState,
                    initialCurrency = "VND",
                    initialFrom = LocalDate.of(2026, 6, 1),
                    initialTo = LocalDate.of(2026, 6, 30),
                    initialTab = ReportTab.COMPARE,
                    onLoadCategoryReport = { _, _, _ -> },
                    onLoadCompareReport = { _, _, _ -> },
                    onLoadTrendReport = { _, _, _ -> },
                    onCategoryClick = { _, _, _, _ -> },
                    onClearDrillDown = {},
                )
            }
        }

        composeRule.onNodeWithTag("report-compare-growth").assertIsDisplayed()
        composeRule.onNodeWithText("N/A").assertIsDisplayed()

        screenState = ReportScreenState(
            reportState = ReportUiState.CategoryReport(emptyList()),
            lastValidState = ReportUiState.CategoryReport(emptyList()),
        )
        composeRule.onNodeWithTag("report-tab-category").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("report-category-empty").assertIsDisplayed()
    }
}
