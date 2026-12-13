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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.data.remote.AnalysisDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysisScreen(
    state: AnalysisUiState,
    onLoad: () -> Unit,
    onGenerate: (String) -> Unit,
    onReviewSuggestions: () -> Unit,
    onBack: () -> Unit,
) {
    var currency by rememberSaveable { mutableStateOf("VND") }
    LaunchedEffect(Unit) { onLoad() }

    Scaffold(topBar = { TopAppBar(title = { Text("Financial analysis") }) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("VND", "USD").forEach { code ->
                        OutlinedButton(
                            onClick = { currency = code },
                            modifier = Modifier.testTag("analysis-currency-$code"),
                        ) { Text(code) }
                    }
                    Button(
                        onClick = { onGenerate(currency) },
                        enabled = !state.isSaving,
                        modifier = Modifier.testTag("analysis-generate"),
                    ) { Text(if (state.isSaving) "Generating..." else "Generate") }
                }
            }
            if (state.isLoading || state.isSaving) {
                item { CircularProgressIndicator(modifier = Modifier.testTag("analysis-loading")) }
            }
            state.error?.let { error ->
                item { Text(error, modifier = Modifier.testTag("analysis-error")) }
            }
            state.applicationMessage?.let { message ->
                item { Text(message, modifier = Modifier.testTag("analysis-applied")) }
            }
            val current = state.current
            if (current == null) {
                item {
                    Text(
                        if (state.history.isEmpty()) "No saved analysis yet. Generate one when eligible data is available."
                        else "No analysis is available for the latest period.",
                        modifier = Modifier.testTag("analysis-empty"),
                    )
                }
            } else {
                item {
                    AnalysisSummaryCard(
                        analysis = current,
                        modifier = Modifier.testTag("analysis-current"),
                    )
                }
                items(current.result.anomalies) { anomaly ->
                    Card(Modifier.fillMaxWidth().testTag(
                        "analysis-anomaly-${anomaly.categoryId}-${anomaly.reasonCode}")) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${anomaly.categoryName}: ${anomaly.reasonCode}", fontWeight = FontWeight.SemiBold)
                            Text(anomaly.explanation)
                            Text(anomaly.currency)
                            Text("Source: ${current.source}")
                            Text(
                                "Period: ${current.result.dataPeriodStart ?: current.plannedMonth} to " +
                                    (current.result.dataPeriodEnd ?: current.plannedMonth),
                            )
                        }
                    }
                }
                items(current.result.budgetSuggestions) { suggestion ->
                    Card(Modifier.fillMaxWidth().testTag("analysis-suggestion-${suggestion.categoryId}")) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(suggestion.categoryName, fontWeight = FontWeight.SemiBold)
                            Text("Suggested budget: ${suggestion.suggestedLimit.currency} ${suggestion.suggestedLimit.amount}")
                            Text(suggestion.explanation)
                            Text("Source: ${current.source}")
                            Text(
                                "Period: ${current.result.dataPeriodStart ?: suggestion.periodStart} to " +
                                    (current.result.dataPeriodEnd ?: suggestion.periodStart),
                            )
                        }
                    }
                }
                if (current.result.budgetSuggestions.isNotEmpty()) {
                    item {
                        Button(
                            onClick = onReviewSuggestions,
                            modifier = Modifier.fillMaxWidth().testTag("analysis-review"),
                        ) { Text("Review suggestions") }
                    }
                }
                items(current.result.goalAssessments) { assessment ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Goal progress: ${assessment.status}", fontWeight = FontWeight.SemiBold)
                            Text(assessment.explanation)
                            Text(current.currency)
                            Text("Source: ${current.source}")
                            Text(
                                "Period: ${current.result.dataPeriodStart ?: current.plannedMonth} to " +
                                    (current.result.dataPeriodEnd ?: current.plannedMonth),
                            )
                        }
                    }
                }
                item {
                    Text("Excluded from analysis: ${current.result.excludedData.joinToString()}")
                }
            }
            if (state.history.isNotEmpty()) {
                item { Text("Analysis history", fontWeight = FontWeight.Bold) }
                items(state.history, key = { it.id }) { historyItem ->
                    HistoryCard(historyItem)
                }
            }
            item {
                OutlinedButton(onClick = onBack, modifier = Modifier.testTag("analysis-back")) {
                    Text("Back")
                }
            }
        }
    }
}

@Composable
private fun AnalysisSummaryCard(analysis: AnalysisDto, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(analysis.result.summary, fontWeight = FontWeight.SemiBold)
            Text("Source: ${analysis.source}", modifier = Modifier.testTag("analysis-source"))
            Text(
                "Period: ${analysis.result.dataPeriodStart ?: analysis.plannedMonth} to " +
                    (analysis.result.dataPeriodEnd ?: analysis.plannedMonth),
                modifier = Modifier.testTag("analysis-period"),
            )
            if (analysis.limitedHistory) {
                Text("Limited history", modifier = Modifier.testTag("analysis-limited-history"))
            }
            Text(
                "Baseline income: ${analysis.result.baselineIncome?.currency ?: analysis.currency} " +
                    (analysis.result.baselineIncome?.amount ?: "0"),
            )
        }
    }
}

@Composable
private fun HistoryCard(analysis: AnalysisDto) {
    Card(Modifier.fillMaxWidth().testTag("analysis-history-${analysis.id}")) {
        Column(Modifier.padding(12.dp)) {
            Text("${analysis.plannedMonth} · ${analysis.currency}")
            Text("Source: ${analysis.source}")
            if (analysis.limitedHistory) Text("Limited history")
        }
    }
}
