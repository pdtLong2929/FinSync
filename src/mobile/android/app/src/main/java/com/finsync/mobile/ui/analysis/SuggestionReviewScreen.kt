package com.finsync.mobile.ui.analysis

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.finsync.mobile.data.remote.AnalysisDto
import com.finsync.mobile.data.remote.AnalysisSuggestionDto
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuggestionReviewScreen(
    analysis: AnalysisDto?,
    isSaving: Boolean,
    error: String?,
    onApply: (List<AnalysisSuggestionDto>, Boolean) -> Unit,
    onBack: () -> Unit,
) {
    var selectedIds by remember(analysis?.id) { mutableStateOf(emptySet<Long>()) }
    var confirmed by remember(analysis?.id) { mutableStateOf(false) }
    val suggestions = analysis?.result?.budgetSuggestions.orEmpty()
    val selected = suggestions.filter { it.categoryId in selectedIds }
    val selectedTotal = selected.sumOf { it.suggestedLimit.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO }
    val reserve = analysis?.result?.savingsReserve?.amount?.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val baselineIncome = analysis?.result?.baselineIncome?.amount?.toBigDecimalOrNull() ?: BigDecimal.ZERO
    val exceedsIncome = selectedTotal.add(reserve) > baselineIncome

    Scaffold(topBar = { TopAppBar(title = { Text("Review suggestions") }) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (analysis == null) {
                item { Text("No analysis is available.", modifier = Modifier.testTag("review-empty")) }
            }
            items(suggestions, key = { it.categoryId }) { suggestion ->
                Card(Modifier.fillMaxWidth().testTag("review-suggestion-${suggestion.categoryId}")) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = suggestion.categoryId in selectedIds,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) selectedIds + suggestion.categoryId
                                else selectedIds - suggestion.categoryId
                                confirmed = false
                            },
                            modifier = Modifier.testTag("review-select-${suggestion.categoryId}"),
                        )
                        Column {
                            Text(suggestion.categoryName)
                            Text("${suggestion.currency} ${suggestion.suggestedLimit.amount}")
                            Text(suggestion.explanation)
                        }
                    }
                }
            }
            if (exceedsIncome) {
                item {
                    Row(
                        Modifier.fillMaxWidth().testTag("review-over-income-confirmation"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = confirmed,
                            onCheckedChange = { confirmed = it },
                            modifier = Modifier.testTag("review-confirm-over-income"),
                        )
                        Text("I confirm selected budgets and reserve exceed baseline income.")
                    }
                }
            }
            error?.let { item { Text(it, modifier = Modifier.testTag("review-error")) } }
            item {
                Text(
                    "Selected total: ${analysis?.currency ?: ""} $selectedTotal + reserve $reserve; " +
                        "baseline income $baselineIncome",
                    modifier = Modifier.testTag("review-totals"),
                )
            }
            item {
                Button(
                    enabled = !isSaving && selected.isNotEmpty() && (!exceedsIncome || confirmed),
                    onClick = { onApply(selected, exceedsIncome && confirmed) },
                    modifier = Modifier.fillMaxWidth().testTag("review-apply"),
                ) { Text(if (isSaving) "Applying…" else "Confirm and apply") }
            }
            item {
                OutlinedButton(onClick = onBack, modifier = Modifier.testTag("review-back")) {
                    Text("Back")
                }
            }
        }
    }
}
