package com.finsync.mobile.ui.analysis

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.finsync.mobile.data.remote.AnalysisAnomalyDto
import com.finsync.mobile.data.remote.AnalysisDto
import com.finsync.mobile.data.remote.AnalysisResultDto
import com.finsync.mobile.data.remote.AnalysisSuggestionDto
import com.finsync.mobile.data.remote.MoneyDto
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AnalysisFlowTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun showsSourcePeriodAndLimitedHistoryLabels() {
        composeRule.setContent {
            MaterialTheme {
                AnalysisScreen(
                    state = AnalysisUiState(current = analysis(source = "BASIC", limitedHistory = true)),
                    onLoad = {},
                    onGenerate = {},
                    onReviewSuggestions = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("analysis-source").assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-period").assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-limited-history").assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-anomaly-7-OVER_BUDGET").assertIsDisplayed()
    }

    @Test
    fun exposesErrorAndBasicAnalysisWithoutHidingTheExistingResult() {
        composeRule.setContent {
            MaterialTheme {
                AnalysisScreen(
                    state = AnalysisUiState(
                        current = analysis(source = "BASIC"),
                        error = "Analysis provider is unavailable.",
                    ),
                    onLoad = {},
                    onGenerate = {},
                    onReviewSuggestions = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("analysis-current").assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-source").assertIsDisplayed()
        composeRule.onNodeWithTag("analysis-error").assertIsDisplayed()
    }

    @Test
    fun requiresSeparateOverIncomeConfirmationBeforeApplyingSuggestions() {
        val applied = mutableListOf<Boolean>()
        composeRule.setContent {
            MaterialTheme {
                SuggestionReviewScreen(
                    analysis = analysis(source = "AI"),
                    isSaving = false,
                    error = null,
                    onApply = { _, confirmedOverIncome -> applied += confirmedOverIncome },
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("review-over-income-confirmation").assertIsDisplayed()
        composeRule.onNodeWithTag("review-apply").assertIsNotEnabled()
        composeRule.onNodeWithTag("review-confirm-over-income").performClick()
        composeRule.onNodeWithTag("review-apply").assertIsEnabled().performClick()
        assertTrue(applied.single())
    }

    private fun analysis(source: String, limitedHistory: Boolean = false) = AnalysisDto(
        id = "11",
        plannedMonth = "2026-11-01",
        currency = "VND",
        source = source,
        limitedHistory = limitedHistory,
        generationNumber = 1,
        createdAt = "2026-12-01T00:00:00Z",
        result = AnalysisResultDto(
            summary = "Spending exceeded one category budget.",
            anomalies = listOf(AnalysisAnomalyDto(
                categoryId = 7,
                categoryName = "Food",
                currency = "VND",
                reasonCode = "OVER_BUDGET",
                explanation = "Spending was above the limit.",
            )),
            budgetSuggestions = listOf(AnalysisSuggestionDto(
                categoryId = 7,
                categoryName = "Food",
                currency = "VND",
                suggestedLimit = MoneyDto("120", "VND"),
                explanation = "Review this limit.",
                periodStart = "2026-11-01",
            )),
            baselineIncome = MoneyDto("100", "VND"),
            dataPeriodStart = "2026-11-01",
            dataPeriodEnd = "2026-11-30",
            currency = "VND",
        ),
    )
}
