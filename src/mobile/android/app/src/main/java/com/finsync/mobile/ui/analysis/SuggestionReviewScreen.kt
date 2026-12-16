package com.finsync.mobile.ui.analysis

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.data.remote.AnalysisDto
import com.finsync.mobile.data.remote.AnalysisSuggestionDto
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LiquidTokens
import java.math.BigDecimal

@Composable
fun SuggestionReviewScreen(
    analysis: AnalysisDto?,
    isSaving: Boolean,
    error: String?,
    onApply: (List<AnalysisSuggestionDto>, Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val suggestions = analysis?.result?.budgetSuggestions.orEmpty()
    var selectedIds by remember(analysis?.id) {
        mutableStateOf(suggestions.map { it.categoryId }.toSet())
    }
    var confirmed by remember(analysis?.id) { mutableStateOf(false) }
    val selected = suggestions.filter { it.categoryId in selectedIds }
    val selectedTotal = selected.sumOf { it.suggestedLimit.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO }
    val reserve = analysis?.result?.savingsReserve?.amount?.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val baselineIncome = analysis?.result?.baselineIncome?.amount?.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val exceedsIncome = selectedTotal.add(reserve) > baselineIncome

    LiquidPage(
        title = "Recommended Budget",
        onBack = onBack,
        backTestTag = "review-back",
        trailing = {
            if (analysis != null) {
                StatusPill(analysis.source, accent = analysis.source == "AI", warning = analysis.source != "AI")
            }
        },
    ) {
        if (analysis == null) {
            item {
                LiquidCard {
                    Text(
                        "No analysis is available.",
                        color = LiquidTokens.mutedLight,
                        modifier = Modifier.testTag("review-empty"),
                    )
                }
            }
        }
        suggestions.forEach { suggestion ->
            item(key = suggestion.categoryId) {
                val isChecked = suggestion.categoryId in selectedIds
                LiquidCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedIds = if (isChecked) selectedIds - suggestion.categoryId
                            else selectedIds + suggestion.categoryId
                            confirmed = false
                        }
                        .testTag("review-suggestion-${suggestion.categoryId}"),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) selectedIds + suggestion.categoryId
                                else selectedIds - suggestion.categoryId
                                confirmed = false
                            },
                            modifier = Modifier.testTag("review-select-${suggestion.categoryId}"),
                        )
                        Column(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(suggestion.categoryName, fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                                Text(
                                    "${suggestion.currency} ${suggestion.suggestedLimit.amount}",
                                    fontWeight = FontWeight.Bold,
                                    color = LiquidTokens.violet,
                                )
                            }
                            Text(suggestion.explanation, style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
                        }
                    }
                }
            }
        }
        if (exceedsIncome) {
            item {
                FinanceCard(emphasized = true) {
                    Row(
                        Modifier.fillMaxWidth().testTag("review-over-income-confirmation"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = confirmed,
                            onCheckedChange = { confirmed = it },
                            modifier = Modifier.testTag("review-confirm-over-income"),
                        )
                        Text(
                            "I confirm selected budgets and reserve exceed baseline income.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiquidTokens.ink,
                        )
                    }
                }
            }
        }
        error?.let { err ->
            item {
                FinanceCard {
                    Text(err, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("review-error"))
                }
            }
        }
        item {
            LiquidCard(foil = true) {
                Text(
                    "Selected total: ${analysis?.currency ?: ""} $selectedTotal + reserve $reserve; " +
                        "baseline income $baselineIncome",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiquidTokens.ink,
                    modifier = Modifier.testTag("review-totals"),
                )
                ChromeButton(
                    enabled = !isSaving && selected.isNotEmpty() && (!exceedsIncome || confirmed),
                    onClick = { onApply(selected, exceedsIncome && confirmed) },
                    modifier = Modifier.fillMaxWidth().testTag("review-apply"),
                ) { Text(if (isSaving) "Applying…" else "Confirm and apply") }
                MetalOutlineButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Back")
                }
            }
        }
    }
}
