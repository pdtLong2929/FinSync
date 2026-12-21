package com.finsync.ui.ai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.finsync.ai.*
import com.finsync.data.DemoFixtures
import com.finsync.ui.components.*
import com.finsync.ui.dashboard.formatVnd
import com.finsync.ui.reports.friendlyMonth
import com.finsync.ui.theme.FinSyncTheme
import com.finsync.ui.theme.LiquidTokens
import com.finsync.ui.theme.Space
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class AdvisorTab(val label: String) {
    Overview("Overview"),
    Anomalies("Anomalies"),
    Budgets("Budgets"),
    Goals("Goals"),
    History("History"),
}

@Composable
internal fun AiAdvisorRoute(onBack: () -> Unit, onFeedback: (String) -> Unit = {}) {
    val serverAi = LocalServerAiAdvisor.current
    val scope = rememberCoroutineScope()
    val state = serverAi?.state?.collectAsState()?.value ?: AiAdvisorState()

    LaunchedEffect(serverAi) {
        if (serverAi != null) serverAi.loadHistory()
    }
    LaunchedEffect(state.notice) {
        state.notice?.let {
            onFeedback(it)
            serverAi?.clearFeedback()
        }
    }

    AiAdvisorScreen(
        connected = serverAi != null,
        state = state,
        onBack = onBack,
        onSelectMonth = { month -> serverAi?.selectMonth(month) },
        onGenerate = { month, regenerate ->
            scope.launch { serverAi?.generateOrGet(month, "VND", regenerate) }
        },
        onApplyBudgets = { analysis, selectedIds, overIncomeConfirmed ->
            scope.launch { serverAi?.applyBudgets(analysis, selectedIds, overIncomeConfirmed) }
        },
        onRetry = { scope.launch { serverAi?.loadHistory() } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiAdvisorScreen(
    connected: Boolean,
    state: AiAdvisorState,
    onBack: () -> Unit,
    onSelectMonth: (String) -> Unit,
    onGenerate: (String, Boolean) -> Unit,
    onApplyBudgets: (AiAnalysis, Set<String>, Boolean) -> Unit,
    onRetry: () -> Unit,
) {
    val defaultMonth = remember { YearMonth.from(DemoFixtures.today).toString() }
    val activeMonthText = state.selectedMonth.ifBlank { defaultMonth }
    val activeMonth = remember(activeMonthText) {
        runCatching { YearMonth.parse(activeMonthText) }.getOrElse { YearMonth.from(DemoFixtures.today) }
    }
    val months = remember(state.analyses) {
        (
            (0L..11L).map { YearMonth.from(DemoFixtures.today).minusMonths(it) } +
                state.analyses.mapNotNull { runCatching { YearMonth.parse(it.analysisMonth) }.getOrNull() }
            ).distinct().sortedDescending()
    }
    var monthMenu by remember { mutableStateOf(false) }
    var activeTabName by rememberSaveable { mutableStateOf(AdvisorTab.Overview.name) }
    val activeTab = AdvisorTab.valueOf(activeTabName)

    val analysis = state.analyses.find { it.analysisMonth == activeMonthText }
    var selectedCategoryIds by remember(analysis?.id, analysis?.generationNumber) {
        mutableStateOf(analysis?.budgetSuggestions?.map { it.categoryId }?.toSet().orEmpty())
    }
    var showOverIncomeConfirm by remember { mutableStateOf(false) }

    FeaturePage(
        title = "AI Financial Advisor",
        onBack = onBack,
        compact = true,
    ) {
        if (!connected) {
            item {
                FinanceCard(emphasized = true) {
                    MetalEyebrow("FINSYNC / AI ADVISOR")
                    Text("Sign in to use AI Financial Advisor", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "AI spending analysis, anomaly alerts, and personalized budget suggestions require an active FinSync account session.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            return@FeaturePage
        }

        // Month picker + Analyze / Regenerate action
        item {
            LiquidCard {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        TextButton(
                            onClick = { monthMenu = true },
                            modifier = Modifier.heightIn(min = LiquidTokens.minTarget).testTag("ai-month-picker"),
                        ) {
                            Text("${friendlyMonth(activeMonth)} ▾", style = MaterialTheme.typography.titleSmall)
                        }
                        DropdownMenu(expanded = monthMenu, onDismissRequest = { monthMenu = false }) {
                            months.forEach { month ->
                                DropdownMenuItem(
                                    text = { Text(friendlyMonth(month)) },
                                    onClick = {
                                        onSelectMonth(month.toString())
                                        monthMenu = false
                                    },
                                )
                            }
                        }
                    }
                    if (analysis != null) {
                        Text(
                            "Gen #${analysis.generationNumber}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                MetalButton(
                    onClick = { onGenerate(activeMonthText, analysis != null) },
                    enabled = !state.generating && !state.loading,
                    modifier = Modifier.fillMaxWidth().testTag("ai-analyze-button"),
                ) {
                    Text(if (analysis == null) "Analyze with AI" else "Regenerate with AI")
                }
                Text(
                    "Planning guidance only · FinSync never moves money automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (state.generating || state.loading) {
                    Column(
                        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(Space.small),
                    ) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(
                            if (state.generating) "AI is analyzing your spending..." else "Loading saved analyses...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (state.error != null) {
                    Column(
                        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(Space.small),
                    ) {
                        ErrorText(state.error)
                        TextButton(onClick = onRetry) { Text("Retry") }
                    }
                }
            }
        }

        // Section chips (FlowRow avoids text truncation at large font scales)
        item {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Space.small),
                verticalArrangement = Arrangement.spacedBy(Space.small),
            ) {
                AdvisorTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTabName = tab.name },
                        label = {
                            val badge = when (tab) {
                                AdvisorTab.Anomalies -> analysis?.anomalies?.size
                                AdvisorTab.Budgets -> analysis?.budgetSuggestions?.size
                                AdvisorTab.Goals -> analysis?.goalAssessments?.size
                                AdvisorTab.History -> state.analyses.size
                                AdvisorTab.Overview -> null
                            }
                            Text(if (badge != null && badge > 0) "${tab.label} ($badge)" else tab.label)
                        },
                        modifier = Modifier.heightIn(min = LiquidTokens.minTarget)
                            .testTag("ai-tab-${tab.name.lowercase()}"),
                    )
                }
            }
        }

        if (activeTab == AdvisorTab.History) {
            if (state.analyses.isEmpty()) {
                item {
                    FinanceCard {
                        Text("No saved analyses yet.", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Tap \"Analyze with AI\" above to generate your first monthly spending plan.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            } else {
                items(state.analyses, key = { it.id }) { item ->
                    FinanceCard(
                        modifier = Modifier.clickable(role = Role.Button) {
                            onSelectMonth(item.analysisMonth)
                            activeTabName = AdvisorTab.Overview.name
                        },
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(formatAnalysisMonth(item.analysisMonth), style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(Space.small)) {
                                SourcePill(item.source)
                                if (item.limitedHistory) StatusPill("Limited history", warning = true)
                            }
                        }
                        Text(item.summary, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                        Text(
                            "Generation #${item.generationNumber} · Tap to open",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            return@FeaturePage
        }

        if (analysis == null) {
            item {
                FinanceCard {
                    Text(
                        "No analysis for ${friendlyMonth(activeMonth)} yet",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        "Tap \"Analyze with AI\" to scan last month's personal and group expenses, flag anomalies, and build a budget plan.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            return@FeaturePage
        }

        // Source & Limited History banners (BR-AI-09, AF-02, AF-04)
        item {
            FinanceCard(emphasized = analysis.source == "AI") {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Space.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SourcePill(analysis.source)
                    if (analysis.limitedHistory) {
                        StatusPill("Limited history", warning = true)
                    }
                }
                if (analysis.source == "BASIC") {
                    Text(
                        "AI is temporarily unavailable. Showing a basic analysis. Try again later for personalized advice.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (analysis.limitedHistory) {
                    Text(
                        "Fewer than 3 prior baseline months were available (${analysis.baselineMonthCount}/3 used).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        when (activeTab) {
            AdvisorTab.Overview -> {
                item {
                    FinanceCard(emphasized = true) {
                        MetalEyebrow("SPENDING SUMMARY")
                        Text(analysis.summary, style = MaterialTheme.typography.bodyLarge)
                        formatGeneratedDate(analysis.generatedAt)?.let { generatedDate ->
                            Text(
                                "Generated $generatedDate",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (analysis.savingsReserve != null) {
                            HorizontalDivider()
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Recommended savings reserve", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    formatMoney(analysis.savingsReserve, analysis.currencyCode),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                        }
                        if (analysis.incomeBaseline > BigDecimal.ZERO) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Monthly income baseline", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    formatMoney(analysis.incomeBaseline, analysis.currencyCode),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
                item {
                    LiquidCard {
                        Text("Quick overview", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        Text(
                            "${analysis.anomalies.size} spending anomalies · ${analysis.budgetSuggestions.size} budget suggestions · ${analysis.goalAssessments.size} goal checks",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.small)) {
                            MetalOutlineButton(
                                onClick = { activeTabName = AdvisorTab.Anomalies.name },
                                modifier = Modifier.weight(1f),
                            ) { Text("Anomalies") }
                            MetalOutlineButton(
                                onClick = { activeTabName = AdvisorTab.Budgets.name },
                                modifier = Modifier.weight(1f),
                            ) { Text("Budgets") }
                        }
                    }
                }
            }

            AdvisorTab.Anomalies -> {
                if (analysis.anomalies.isEmpty()) {
                    item {
                        FinanceCard {
                            Text("No spending anomalies detected", style = MaterialTheme.typography.titleSmall)
                            Text("Your category spending stayed within budgets and baseline thresholds.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    items(analysis.anomalies, key = { "${it.categoryId}_${it.reasonCode}" }) { anomaly ->
                        FinanceCard {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(anomaly.categoryName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                AnomalyReasonPill(anomaly.reasonCode)
                            }
                            Text(anomaly.explanation, style = MaterialTheme.typography.bodyMedium)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "Personal: ${formatMoney(anomaly.personalSpending, analysis.currencyCode)}",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                                Text(
                                    "Baseline: ${formatMoney(anomaly.baselineAverage, analysis.currencyCode)}",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            if (anomaly.groupSpending > BigDecimal.ZERO) {
                                Text(
                                    "Group share: ${formatMoney(anomaly.groupSpending, analysis.currencyCode)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            AdvisorTab.Budgets -> {
                if (analysis.budgetSuggestions.isEmpty()) {
                    item {
                        FinanceCard {
                            Text("No budget suggestions available", style = MaterialTheme.typography.titleSmall)
                            Text("Add expense categories or transactions to receive tailored monthly limits.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    items(analysis.budgetSuggestions, key = { it.categoryId }) { suggestion ->
                        val checked = suggestion.categoryId in selectedCategoryIds
                        FinanceCard(
                            modifier = Modifier.clickable {
                                selectedCategoryIds = if (checked) {
                                    selectedCategoryIds - suggestion.categoryId
                                } else {
                                    selectedCategoryIds + suggestion.categoryId
                                }
                            },
                        ) {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = LiquidTokens.minTarget),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Space.small),
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedCategoryIds = if (isChecked) {
                                            selectedCategoryIds + suggestion.categoryId
                                        } else {
                                            selectedCategoryIds - suggestion.categoryId
                                        }
                                    },
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(suggestion.categoryName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        formatMoney(suggestion.suggestedLimit, analysis.currencyCode),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                            }
                            Text(suggestion.explanation, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    item {
                        val selectedTotal = analysis.budgetSuggestions
                            .filter { it.categoryId in selectedCategoryIds }
                            .fold(BigDecimal.ZERO) { acc, item -> acc + item.suggestedLimit }
                        val totalPlanned = selectedTotal + (analysis.savingsReserve ?: BigDecimal.ZERO)
                        val exceedsIncome = selectedTotal > analysis.incomeBaseline ||
                            (analysis.incomeBaseline > BigDecimal.ZERO && totalPlanned > analysis.incomeBaseline)

                        LiquidCard {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Selected total (${selectedCategoryIds.size})", style = MaterialTheme.typography.labelLarge)
                                Text(formatMoney(selectedTotal, analysis.currencyCode), style = MaterialTheme.typography.titleSmall)
                            }
                            Text(
                                "Budgets only change after you confirm.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            MetalButton(
                                onClick = {
                                    if (exceedsIncome) showOverIncomeConfirm = true
                                    else onApplyBudgets(analysis, selectedCategoryIds, false)
                                },
                                enabled = selectedCategoryIds.isNotEmpty() && !state.applying,
                                modifier = Modifier.fillMaxWidth().testTag("ai-apply-budgets"),
                            ) {
                                Text(if (state.applying) "Applying..." else "Apply selected budgets")
                            }
                        }
                    }

                    if (analysis.applicationHistory.isNotEmpty()) {
                        item {
                            FinanceCard {
                                MetalEyebrow("APPLIED HISTORY")
                                analysis.applicationHistory.forEach { entry ->
                                    val displayDate = formatGeneratedDate(entry.appliedAt) ?: entry.appliedAt
                                    Text(
                                        "Applied ${entry.itemCount} budget(s) · $displayDate",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AdvisorTab.Goals -> {
                if (analysis.goalAssessments.isEmpty()) {
                    item {
                        FinanceCard {
                            Text("No savings goals to evaluate", style = MaterialTheme.typography.titleSmall)
                            Text("Create a savings goal to track pace and receive AI recommendations.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else {
                    items(analysis.goalAssessments, key = { it.goalId }) { goal ->
                        FinanceCard {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(goal.goalName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                GoalStatusPill(goal.status)
                            }
                            Text(goal.explanation, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            AdvisorTab.History -> Unit
        }
    }

    if (showOverIncomeConfirm && analysis != null) {
        MetalDialog(
            onDismissRequest = { showOverIncomeConfirm = false },
            title = { Text("Budgets exceed income baseline") },
            text = {
                Text(
                    if (analysis.incomeBaseline <= BigDecimal.ZERO) {
                        "No monthly income baseline was recorded yet. Confirm applying the selected budgets?"
                    } else {
                        "The selected budgets${if (analysis.savingsReserve != null) " plus savings reserve" else ""} exceed your monthly income baseline (${formatMoney(analysis.incomeBaseline, analysis.currencyCode)}). Apply anyway?"
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showOverIncomeConfirm = false
                        onApplyBudgets(analysis, selectedCategoryIds, true)
                    },
                ) { Text("Confirm & Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showOverIncomeConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SourcePill(source: String) {
    if (source == "AI") StatusPill("AI", positive = true)
    else StatusPill("Basic analysis", warning = true)
}

@Composable
private fun StatusPill(
    label: String,
    positive: Boolean = false,
    warning: Boolean = false,
    error: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when {
        error -> colors.errorContainer to colors.onErrorContainer
        warning -> colors.tertiaryContainer to colors.onTertiaryContainer
        positive -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.surfaceContainerHigh to colors.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(50), color = container, contentColor = content) {
        Text(
            label,
            Modifier.padding(horizontal = Space.small, vertical = Space.small / 2),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun AnomalyReasonPill(reasonCode: String) {
    when (reasonCode) {
        "OVER_BUDGET" -> StatusPill("Over budget", error = true)
        "BASELINE_SPIKE", "ABOVE_BASELINE" -> StatusPill("Above baseline", warning = true)
        "HIGH_GROUP_SHARE" -> StatusPill("High group share", warning = true)
        else -> StatusPill(reasonCode)
    }
}

@Composable
private fun GoalStatusPill(status: String) {
    when (status) {
        "ON_TRACK" -> StatusPill("On track", positive = true)
        "SLIGHTLY_BEHIND" -> StatusPill("Slightly behind", warning = true)
        "BEHIND" -> StatusPill("Behind", error = true)
        "NO_DEADLINE" -> StatusPill("No deadline")
        else -> StatusPill(status)
    }
}

private fun formatMoney(amount: BigDecimal, currencyCode: String): String =
    if (currencyCode == "VND") formatVnd(amount.toLong())
    else {
        val formatter = NumberFormat.getCurrencyInstance(Locale.US)
        formatter.format(amount)
    }

private fun formatAnalysisMonth(value: String): String =
    runCatching { friendlyMonth(YearMonth.parse(value)) }.getOrDefault(value)

private fun formatGeneratedDate(value: String): String? =
    runCatching {
        Instant.parse(value)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
    }.getOrNull()

@Preview(showBackground = true)
@Composable
private fun AiAdvisorPreview() {
    val sample = AiAnalysis(
        id = "1",
        analysisMonth = "2026-12",
        currencyCode = "VND",
        source = "AI",
        generationNumber = 1,
        limitedHistory = true,
        baselineMonthCount = 2,
        incomeBaseline = BigDecimal("10000000"),
        generatedAt = "2026-12-01T00:00:00Z",
        summary = "Dining spending exceeded your budget by 14%. Trimming dining out keeps your Tokyo trip goal on pace.",
        anomalies = listOf(
            AiAnomaly(
                categoryId = "c1",
                categoryName = "Food & Dining",
                explanation = "Exceeded your monthly budget limit.",
                personalSpending = BigDecimal("4000000"),
                groupSpending = BigDecimal("500000"),
                baselineAverage = BigDecimal("3000000"),
                reasonCode = "OVER_BUDGET",
            ),
        ),
        budgetSuggestions = listOf(
            AiBudgetSuggestion("c1", "Food & Dining", BigDecimal("3200000"), "Align with your 3-month baseline."),
        ),
        savingsReserve = BigDecimal("2000000"),
        goalAssessments = listOf(
            AiGoalAssessment("g1", "Tokyo Trip", "SLIGHTLY_BEHIND", "Increase monthly deposit by 500,000 VND."),
        ),
        applicationHistory = emptyList(),
        version = 1L,
    )
    FinSyncTheme {
        AiAdvisorScreen(
            connected = true,
            state = AiAdvisorState(analyses = listOf(sample), selectedMonth = "2026-12"),
            onBack = {},
            onSelectMonth = {},
            onGenerate = { _, _ -> },
            onApplyBudgets = { _, _, _ -> },
            onRetry = {},
        )
    }
}
