package com.finsync.mobile.ui.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.R
import com.finsync.mobile.data.remote.AnalysisDto
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LiquidTokens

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

    LiquidPage(
        title = "AI Advisor",
        onBack = onBack,
        backTestTag = "analysis-back",
        trailing = {
            if (state.history.isNotEmpty()) {
                StatusPill("${state.history.size} saved")
            }
        },
    ) {
        item {
            LiquidCard {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("VND", "USD").forEach { code ->
                            FilterChip(
                                selected = currency == code,
                                onClick = { currency = code },
                                label = { Text(code) },
                                modifier = Modifier.testTag("analysis-currency-$code"),
                            )
                        }
                    }
                    ChromeButton(
                        onClick = { onGenerate(currency) },
                        enabled = !state.isSaving,
                        modifier = Modifier.testTag("analysis-generate"),
                    ) {
                        Text(if (state.isSaving) "Generating..." else "Generate")
                    }
                }
            }
        }

        if (state.isLoading || state.isSaving) {
            item {
                LiquidCard {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.size(52.dp).liquidLens(), contentAlignment = Alignment.Center) {
                            Icon(
                                painterResource(R.drawable.ic_reports),
                                contentDescription = null,
                                tint = LiquidTokens.white,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Text(
                            "AI is analyzing your spending...",
                            style = MaterialTheme.typography.titleSmall,
                            color = LiquidTokens.ink,
                        )
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(50))
                                .testTag("analysis-loading"),
                            color = LiquidTokens.violet,
                            trackColor = LiquidTokens.lilacTile,
                        )
                    }
                }
            }
        }

        state.error?.let { error ->
            item {
                FinanceCard {
                    Text(
                        error,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("analysis-error"),
                    )
                }
            }
        }

        state.applicationMessage?.let { message ->
            item {
                FinanceCard(emphasized = true) {
                    Text(
                        message,
                        color = LiquidTokens.incomeLight,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("analysis-applied"),
                    )
                }
            }
        }

        val current = state.current
        if (current == null) {
            item {
                LiquidCard(foil = true) {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.size(56.dp).liquidLens(), contentAlignment = Alignment.Center) {
                            Icon(
                                painterResource(R.drawable.ic_reports),
                                contentDescription = null,
                                tint = LiquidTokens.white,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            if (state.history.isEmpty()) "No saved analysis yet. Generate one when eligible data is available."
                            else "No analysis is available for the latest period.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiquidTokens.mutedLight,
                            modifier = Modifier.testTag("analysis-empty"),
                        )
                    }
                }
            }
        } else {
            item {
                AnalysisSummaryCard(
                    analysis = current,
                    modifier = Modifier.testTag("analysis-current"),
                )
            }

            if (current.result.anomalies.isNotEmpty()) {
                item {
                    Text(
                        "Anomalies",
                        style = MaterialTheme.typography.titleMedium,
                        color = LiquidTokens.ink,
                    )
                }
                current.result.anomalies.forEach { anomaly ->
                    item(key = "anomaly-${anomaly.categoryId}-${anomaly.reasonCode}") {
                        LiquidCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("analysis-anomaly-${anomaly.categoryId}-${anomaly.reasonCode}"),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CategoryBadgeIcon(anomaly.categoryName, tint = LiquidTokens.pinkTile)
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${anomaly.categoryName}: ${anomaly.reasonCode}",
                                        fontWeight = FontWeight.SemiBold,
                                        color = LiquidTokens.ink,
                                    )
                                    Text(
                                        anomaly.explanation,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LiquidTokens.mutedLight,
                                    )
                                }
                                StatusPill(
                                    if (anomaly.reasonCode == "OVER_BUDGET") "Over budget" else "Spike",
                                    error = anomaly.reasonCode == "OVER_BUDGET",
                                    warning = anomaly.reasonCode != "OVER_BUDGET",
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(anomaly.currency, style = MaterialTheme.typography.labelSmall, color = LiquidTokens.violet)
                                Text("Source: ${current.source}", style = MaterialTheme.typography.labelSmall, color = LiquidTokens.mutedLight)
                            }
                            Text(
                                "Period: ${current.result.dataPeriodStart ?: current.plannedMonth} to " +
                                    (current.result.dataPeriodEnd ?: current.plannedMonth),
                                style = MaterialTheme.typography.bodySmall,
                                color = LiquidTokens.mutedLight,
                            )
                        }
                    }
                }
            }

            if (current.result.budgetSuggestions.isNotEmpty()) {
                item {
                    Text(
                        "Recommended Budget",
                        style = MaterialTheme.typography.titleMedium,
                        color = LiquidTokens.ink,
                    )
                }
                current.result.budgetSuggestions.forEach { suggestion ->
                    item(key = "suggestion-${suggestion.categoryId}") {
                        LiquidCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("analysis-suggestion-${suggestion.categoryId}"),
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    suggestion.categoryName,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LiquidTokens.ink,
                                )
                                Text(
                                    "Suggested budget: ${suggestion.suggestedLimit.currency} ${suggestion.suggestedLimit.amount}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LiquidTokens.violet,
                                )
                            }
                            Text(
                                suggestion.explanation,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LiquidTokens.mutedLight,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Source: ${current.source}", style = MaterialTheme.typography.labelSmall, color = LiquidTokens.mutedLight)
                                Text(
                                    "Period: ${current.result.dataPeriodStart ?: suggestion.periodStart} to " +
                                        (current.result.dataPeriodEnd ?: suggestion.periodStart),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LiquidTokens.mutedLight,
                                )
                            }
                        }
                    }
                }
                item {
                    ChromeButton(
                        onClick = onReviewSuggestions,
                        modifier = Modifier.fillMaxWidth().testTag("analysis-review"),
                    ) {
                        Text("Review suggestions")
                    }
                }
            }

            if (current.result.goalAssessments.isNotEmpty()) {
                item {
                    Text(
                        "Savings Progress",
                        style = MaterialTheme.typography.titleMedium,
                        color = LiquidTokens.ink,
                    )
                }
                current.result.goalAssessments.forEachIndexed { index, assessment ->
                    item(key = "goal-assessment-${assessment.id}-$index") {
                        LiquidCard {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Goal progress: ${assessment.status}",
                                    fontWeight = FontWeight.SemiBold,
                                    color = LiquidTokens.ink,
                                )
                                StatusPill(
                                    assessment.status,
                                    positive = assessment.status == "ON_TRACK",
                                    warning = assessment.status == "SLIGHTLY_BEHIND",
                                    error = assessment.status == "BEHIND",
                                )
                            }
                            Text(assessment.explanation, style = MaterialTheme.typography.bodyMedium, color = LiquidTokens.mutedLight)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(current.currency, style = MaterialTheme.typography.labelSmall, color = LiquidTokens.violet)
                                Text("Source: ${current.source}", style = MaterialTheme.typography.labelSmall, color = LiquidTokens.mutedLight)
                            }
                            Text(
                                "Period: ${current.result.dataPeriodStart ?: current.plannedMonth} to " +
                                    (current.result.dataPeriodEnd ?: current.plannedMonth),
                                style = MaterialTheme.typography.bodySmall,
                                color = LiquidTokens.mutedLight,
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    "Excluded from analysis: ${current.result.excludedData.joinToString()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = LiquidTokens.mutedLight,
                )
            }
        }

        if (state.history.isNotEmpty()) {
            item {
                Text("Analysis history", style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
            }
            state.history.forEach { historyItem ->
                item(key = "history-${historyItem.id}") {
                    HistoryCard(historyItem)
                }
            }
        }

        item {
            MetalOutlineButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("Back")
            }
        }
    }
}

@Composable
private fun AnalysisSummaryCard(analysis: AnalysisDto, modifier: Modifier = Modifier) {
    LiquidCard(modifier = modifier.fillMaxWidth(), foil = true) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Spending Summary", style = MaterialTheme.typography.titleLarge, color = LiquidTokens.ink)
            StatusPill(
                "Source: ${analysis.source}",
                accent = analysis.source == "AI",
                warning = analysis.source != "AI",
                modifier = Modifier.testTag("analysis-source"),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusPill(
                "Period: ${analysis.result.dataPeriodStart ?: analysis.plannedMonth} to " +
                    (analysis.result.dataPeriodEnd ?: analysis.plannedMonth),
                modifier = Modifier.testTag("analysis-period"),
            )
            if (analysis.limitedHistory) {
                StatusPill(
                    "Limited history",
                    warning = true,
                    modifier = Modifier.testTag("analysis-limited-history"),
                )
            }
        }
        Text(analysis.result.summary, style = MaterialTheme.typography.bodyLarge, color = LiquidTokens.ink)
        // Multi-color breakdown bar matching UC-AI-01/S03.png
        Row(
            Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
        ) {
            Box(Modifier.weight(0.35f).fillMaxHeight().background(LiquidTokens.violet))
            Box(Modifier.weight(0.15f).fillMaxHeight().background(LiquidTokens.chartAqua))
            Box(Modifier.weight(0.22f).fillMaxHeight().background(LiquidTokens.chartRose))
            Box(Modifier.weight(0.18f).fillMaxHeight().background(LiquidTokens.chartBlue))
            Box(Modifier.weight(0.10f).fillMaxHeight().background(LiquidTokens.chartAmber))
        }
        Text(
            "Baseline income: ${analysis.result.baselineIncome?.currency ?: analysis.currency} " +
                (analysis.result.baselineIncome?.amount ?: "0"),
            style = MaterialTheme.typography.labelLarge,
            color = LiquidTokens.incomeLight,
        )
    }
}

@Composable
private fun HistoryCard(analysis: AnalysisDto) {
    LiquidCard(Modifier.fillMaxWidth().testTag("analysis-history-${analysis.id}")) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("${analysis.plannedMonth} · ${analysis.currency}", fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                if (analysis.limitedHistory) {
                    Text("Limited history", style = MaterialTheme.typography.labelSmall, color = LiquidTokens.mutedLight)
                }
            }
            StatusPill(
                "Source: ${analysis.source}",
                accent = analysis.source == "AI",
                warning = analysis.source != "AI",
            )
        }
    }
}
