package com.finsync.ui.ai

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.finsync.ai.AiAdvisorState
import com.finsync.ai.AiAnalysis
import com.finsync.ai.AiAnomaly
import com.finsync.ai.AiApplicationRecord
import com.finsync.ai.AiBudgetSuggestion
import com.finsync.ai.AiGoalAssessment
import com.finsync.ui.theme.FinSyncTheme
import java.math.BigDecimal
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AiAdvisorScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun historyShowsReadableMonthAndAnalysisFreshness() {
        val analysis = AiAnalysis(
            id = "analysis-1",
            analysisMonth = "2026-12",
            currencyCode = "VND",
            source = "AI",
            generationNumber = 1,
            limitedHistory = false,
            baselineMonthCount = 3,
            incomeBaseline = BigDecimal("10000000"),
            generatedAt = "2026-12-01T00:00:00Z",
            summary = "Your spending is on track.",
            anomalies = listOf(
                AiAnomaly(
                    categoryId = "food",
                    categoryName = "Food",
                    explanation = "Spending increased.",
                    personalSpending = BigDecimal("1000000"),
                    groupSpending = BigDecimal.ZERO,
                    baselineAverage = BigDecimal("800000"),
                    reasonCode = "ABOVE_BASELINE",
                ),
            ),
            budgetSuggestions = listOf(
                AiBudgetSuggestion("food", "Food", BigDecimal("1200000"), "Based on recent spending."),
            ),
            savingsReserve = null,
            goalAssessments = listOf(
                AiGoalAssessment("goal-1", "Trip", "ON_TRACK", "Your goal is on track."),
            ),
            applicationHistory = emptyList(),
            version = 1L,
        )

        compose.setContent {
            FinSyncTheme {
                AiAdvisorScreen(
                    connected = true,
                    state = AiAdvisorState(analyses = listOf(analysis), selectedMonth = "2026-12"),
                    onBack = {},
                    onSelectMonth = {},
                    onGenerate = { _, _ -> },
                    onApplyBudgets = { _, _, _ -> },
                    onRetry = {},
                )
            }
        }

        compose.onNodeWithTag("ai-tab-history").performClick()
        compose.onNodeWithText("December 2026").performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Generated 1 Dec 2026").assertIsDisplayed()
    }

    @Test
    fun zeroIncomeBaselineRequiresOverIncomeConfirmationAndFormatsHistory() {
        var confirmedFlag = false
        val analysis = AiAnalysis(
            id = "analysis-2",
            analysisMonth = "2026-12",
            currencyCode = "VND",
            source = "AI",
            generationNumber = 1,
            limitedHistory = true,
            baselineMonthCount = 1,
            incomeBaseline = BigDecimal.ZERO,
            generatedAt = "2026-12-01T00:00:00Z",
            summary = "Expenses recorded without prior income.",
            anomalies = emptyList(),
            budgetSuggestions = listOf(
                AiBudgetSuggestion("food", "Food", BigDecimal("1500000"), "Keep dining moderate."),
            ),
            savingsReserve = null,
            goalAssessments = emptyList(),
            applicationHistory = listOf(AiApplicationRecord("2026-12-01T00:00:00Z", 1)),
            version = 1L,
        )

        compose.setContent {
            FinSyncTheme {
                AiAdvisorScreen(
                    connected = true,
                    state = AiAdvisorState(analyses = listOf(analysis), selectedMonth = "2026-12"),
                    onBack = {},
                    onSelectMonth = {},
                    onGenerate = { _, _ -> },
                    onApplyBudgets = { _, _, overIncomeConfirmed -> confirmedFlag = overIncomeConfirmed },
                    onRetry = {},
                )
            }
        }

        compose.onNodeWithTag("ai-tab-budgets").performClick()
        compose.onNodeWithText("Applied 1 budget(s) · 1 Dec 2026").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ai-apply-budgets").performScrollTo().performClick()
        compose.onNodeWithText("Confirm & Apply").assertIsDisplayed().performClick()
        assertTrue(confirmedFlag)
    }
}
