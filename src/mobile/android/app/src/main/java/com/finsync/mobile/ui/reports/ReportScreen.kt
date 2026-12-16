package com.finsync.mobile.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.Category
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.DockTokens
import com.finsync.mobile.ui.theme.LiquidTokens
import com.finsync.mobile.ui.theme.Space
import java.math.BigDecimal
import java.time.LocalDate

enum class ReportTab(val label: String) {
    CATEGORY("Category"),
    COMPARE("Compare"),
    TREND("Trend"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    state: ReportScreenState,
    expenseCategories: List<Category> = emptyList(),
    initialCurrency: String = "VND",
    initialFrom: LocalDate = LocalDate.now().withDayOfMonth(1),
    initialTo: LocalDate = LocalDate.now(),
    initialTab: ReportTab = ReportTab.CATEGORY,
    onLoadCategoryReport: (currency: String, from: LocalDate, to: LocalDate) -> Unit,
    onLoadCompareReport: (currency: String, from: LocalDate, to: LocalDate) -> Unit,
    onLoadTrendReport: (currency: String, from: LocalDate, to: LocalDate) -> Unit,
    onCategoryClick: (categoryId: Long, currency: String, from: LocalDate, to: LocalDate) -> Unit,
    onClearDrillDown: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(initialTab.ordinal) }
    var selectedCurrency by rememberSaveable { mutableStateOf(initialCurrency) }
    var fromText by rememberSaveable { mutableStateOf(initialFrom.toString()) }
    var toText by rememberSaveable { mutableStateOf(initialTo.toString()) }
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var parseError by remember { mutableStateOf<String?>(null) }

    fun triggerLoad(tabIndex: Int, currency: String, from: LocalDate, to: LocalDate) {
        when (ReportTab.entries[tabIndex]) {
            ReportTab.CATEGORY -> onLoadCategoryReport(currency, from, to)
            ReportTab.COMPARE -> onLoadCompareReport(currency, from, to)
            ReportTab.TREND -> onLoadTrendReport(currency, from, to)
        }
    }

    fun applyCurrentFilters() {
        val from = runCatching { LocalDate.parse(fromText.trim()) }.getOrNull()
        val to = runCatching { LocalDate.parse(toText.trim()) }.getOrNull()
        if (from == null || to == null) {
            parseError = "Enter valid YYYY-MM-DD dates."
            return
        }
        parseError = null
        triggerLoad(selectedTabIndex, selectedCurrency, from, to)
    }

    val selectedTab = ReportTab.entries[selectedTabIndex]
    val displayReportState = when {
        state.reportState is ReportUiState.Idle -> state.lastValidState
        state.dateRangeError != null && state.lastValidState !is ReportUiState.Idle -> state.lastValidState
        else -> state.reportState
    }

    Scaffold(
        modifier = Modifier.liquidAtmosphere(),
        containerColor = Color.Transparent,
        topBar = {
            LiquidTopHeader(
                title = "Reports",
                onBack = onBack,
                backTestTag = "report-back",
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(horizontal = Space.medium, vertical = Space.small),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Segmented glass pill selector matching UC-CLI-09_BF_01_CompareReport.png
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReportTab.entries.forEachIndexed { index, tab ->
                    val active = selectedTabIndex == index
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .then(if (active) Modifier.clip(RoundedCornerShape(50)).liquidSelected(action = true) else Modifier.liquidGlass(RoundedCornerShape(50), 2.dp))
                            .clickable {
                                selectedTabIndex = index
                                val from = runCatching { LocalDate.parse(fromText.trim()) }.getOrNull()
                                val to = runCatching { LocalDate.parse(toText.trim()) }.getOrNull()
                                if (from != null && to != null) {
                                    triggerLoad(index, selectedCurrency, from, to)
                                }
                            }
                            .testTag("report-tab-${tab.name.lowercase()}"),
                        shape = RoundedCornerShape(50),
                        color = Color.Transparent,
                    ) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Text(
                                tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) DockTokens.onAction else LiquidTokens.ink,
                            )
                        }
                    }
                }
            }

            // Currency + Category filter row
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("VND", "USD").forEach { currency ->
                    FilterChip(
                        selected = selectedCurrency == currency,
                        onClick = {
                            selectedCurrency = currency
                            applyCurrentFilters()
                        },
                        label = { Text(currency) },
                        modifier = Modifier.testTag("report-currency-$currency"),
                    )
                }
                if (expenseCategories.isNotEmpty() && selectedTab == ReportTab.CATEGORY) {
                    ExposedDropdownMenuBox(
                        expanded = categoryExpanded,
                        onExpandedChange = { categoryExpanded = it },
                        modifier = Modifier.weight(1f).testTag("report-category-filter"),
                    ) {
                        val selectedLabel = selectedCategoryId?.let { id ->
                            expenseCategories.firstOrNull { it.id == id.toString() }?.name
                        } ?: "All categories"
                        ChromeTextField(
                            value = selectedLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                            singleLine = true,
                        )
                        ExposedDropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("All categories") },
                                onClick = {
                                    selectedCategoryId = null
                                    categoryExpanded = false
                                },
                            )
                            expenseCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name) },
                                    onClick = {
                                        selectedCategoryId = cat.id.toLongOrNull()
                                        categoryExpanded = false
                                    },
                                    modifier = Modifier.testTag("report-category-option-${cat.id}"),
                                )
                            }
                        }
                    }
                }
            }

            // Date range filters inside LiquidCard
            LiquidCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ChromeTextField(
                        value = fromText,
                        onValueChange = { fromText = it },
                        label = { Text("From") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("report-date-from"),
                    )
                    ChromeTextField(
                        value = toText,
                        onValueChange = { toText = it },
                        label = { Text("To") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("report-date-to"),
                    )
                    ChromeButton(
                        onClick = { applyCurrentFilters() },
                        modifier = Modifier.testTag("report-apply-filter"),
                    ) {
                        Text("Apply")
                    }
                }
                val rangeError = parseError ?: state.dateRangeError
                if (rangeError != null) {
                    Text(
                        text = rangeError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("report-date-error"),
                    )
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                when (displayReportState) {
                    is ReportUiState.Idle -> {
                        Text(
                            "Select a period and tap Apply to view reports.",
                            color = LiquidTokens.mutedLight,
                            modifier = Modifier.align(Alignment.Center).testTag("report-idle"),
                        )
                    }
                    is ReportUiState.Loading -> {
                        CircularProgressIndicator(
                            color = LiquidTokens.violet,
                            modifier = Modifier.align(Alignment.Center).testTag("report-loading"),
                        )
                    }
                    is ReportUiState.Error -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center).testTag("report-error"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FinanceCard {
                                Text(displayReportState.message, color = MaterialTheme.colorScheme.error)
                                ChromeButton(onClick = { applyCurrentFilters() }) { Text("Retry") }
                            }
                        }
                    }
                    is ReportUiState.CategoryReport -> {
                        val filteredItems = selectedCategoryId?.let { filterId ->
                            displayReportState.items.filter { it.categoryId == filterId }
                        } ?: displayReportState.items
                        CategoryReportContent(
                            items = filteredItems,
                            drillDown = state.drillDown,
                            onCategoryClick = { categoryId ->
                                val from = runCatching { LocalDate.parse(fromText.trim()) }.getOrNull() ?: initialFrom
                                val to = runCatching { LocalDate.parse(toText.trim()) }.getOrNull() ?: initialTo
                                onCategoryClick(categoryId, selectedCurrency, from, to)
                            },
                            onClearDrillDown = onClearDrillDown,
                        )
                    }
                    is ReportUiState.CompareReport -> {
                        CompareReportContent(
                            currency = selectedCurrency,
                            current = displayReportState.current,
                            previous = displayReportState.previous,
                            growthPercent = displayReportState.growthPercent,
                        )
                    }
                    is ReportUiState.TrendReport -> {
                        TrendReportContent(
                            currency = selectedCurrency,
                            items = displayReportState.items,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryReportContent(
    items: List<CategoryReportItem>,
    drillDown: DrillDownState,
    onCategoryClick: (Long) -> Unit,
    onClearDrillDown: () -> Unit,
) {
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No spending data for this period.",
                color = LiquidTokens.mutedLight,
                modifier = Modifier.testTag("report-category-empty"),
            )
        }
        return
    }

    val maxTotal = items.maxOfOrNull { it.total.toDouble() }?.takeIf { it > 0.0 } ?: 1.0

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = Space.large),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items, key = { it.categoryId }) { item ->
                val fraction = (item.total.toDouble() / maxTotal).coerceIn(0.05, 1.0).toFloat()
                LiquidCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCategoryClick(item.categoryId) }
                        .testTag("report-category-item-${item.categoryId}"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryBadgeIcon(item.categoryName)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(item.categoryName, fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                                Text("${item.currency} ${item.total.toPlainString()}", fontWeight = FontWeight.Bold, color = LiquidTokens.ink)
                            }
                            MetalProgress(progress = { fraction })
                        }
                    }
                }
            }
        }

        if (drillDown.categoryId != null) {
            ReportDrillDownCard(
                drillDown = drillDown,
                onDismiss = onClearDrillDown,
            )
        }
    }
}

@Composable
private fun ReportDrillDownCard(
    drillDown: DrillDownState,
    onDismiss: () -> Unit,
) {
    FinanceCard(
        emphasized = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report-drilldown-panel"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Matching transactions", fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onDismiss) { Text("Close") }
        }
        when {
            drillDown.isLoading -> {
                CircularProgressIndicator(modifier = Modifier.testTag("report-drilldown-loading"))
            }
            drillDown.error != null -> {
                Text(drillDown.error, color = MaterialTheme.colorScheme.error)
            }
            drillDown.transactions.isEmpty() -> {
                Text(
                    "No matching transactions.",
                    modifier = Modifier.testTag("report-drilldown-empty"),
                )
            }
            else -> {
                LazyColumn(modifier = Modifier.height(180.dp)) {
                    items(drillDown.transactions, key = { it.id }) { tx: Transaction ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .testTag("report-drilldown-tx-${tx.id}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(tx.title, fontWeight = FontWeight.Medium)
                                Text(
                                    tx.transactionDate.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LiquidTokens.mutedLight,
                                )
                            }
                            Text("${tx.amount.currency} ${tx.amount.amount}", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareReportContent(
    currency: String,
    current: BigDecimal,
    previous: BigDecimal,
    growthPercent: Double?,
) {
    val growthLabel = if (growthPercent == null) {
        "N/A"
    } else {
        val sign = if (growthPercent > 0) "+" else ""
        "$sign${"%.1f".format(growthPercent)}%"
    }
    val maxVal = maxOf(current.toDouble(), previous.toDouble()).takeIf { it > 0.0 } ?: 1.0
    val prevFraction = (previous.toDouble() / maxVal).coerceIn(0.06, 1.0).toFloat()
    val currFraction = (current.toDouble() / maxVal).coerceIn(0.06, 1.0).toFloat()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LiquidCard(foil = true) {
            Text("Period comparison", style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
            Row(
                Modifier.fillMaxWidth().height(120.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Box(
                        Modifier
                            .width(48.dp)
                            .fillMaxHeight(prevFraction * 0.78f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(LiquidTokens.silver),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("Previous", style = MaterialTheme.typography.labelSmall, color = LiquidTokens.mutedLight)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Box(
                        Modifier
                            .width(48.dp)
                            .fillMaxHeight(currFraction * 0.78f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.verticalGradient(listOf(LiquidTokens.cyan, LiquidTokens.violet))),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("Current", style = MaterialTheme.typography.labelSmall, color = LiquidTokens.violet)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LiquidCard(modifier = Modifier.weight(1f).testTag("report-compare-current")) {
                Text("Current period", style = MaterialTheme.typography.labelMedium, color = LiquidTokens.mutedLight)
                Text(
                    "$currency ${current.toPlainString()}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LiquidTokens.ink,
                )
            }
            LiquidCard(modifier = Modifier.weight(1f).testTag("report-compare-previous")) {
                Text("Previous period", style = MaterialTheme.typography.labelMedium, color = LiquidTokens.mutedLight)
                Text(
                    "$currency ${previous.toPlainString()}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LiquidTokens.ink,
                )
            }
        }
        FinanceCard(emphasized = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Growth rate", fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                Text(
                    growthLabel,
                    fontWeight = FontWeight.Bold,
                    color = LiquidTokens.violet,
                    modifier = Modifier
                        .testTag("report-compare-growth")
                        .semantics { contentDescription = "Growth rate $growthLabel" },
                )
            }
        }
    }
}

@Composable
private fun TrendReportContent(
    currency: String,
    items: List<TrendItem>,
) {
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No trend data for this period.",
                color = LiquidTokens.mutedLight,
                modifier = Modifier.testTag("report-trend-empty"),
            )
        }
        return
    }

    val maxVal = items.maxOfOrNull { maxOf(it.income.toDouble(), it.expense.toDouble()) }
        ?.takeIf { it > 0.0 } ?: 1.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = Space.large),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items, key = { it.month.toString() }) { item ->
            val incomeFraction = (item.income.toDouble() / maxVal).coerceIn(0.0, 1.0).toFloat()
            val expenseFraction = (item.expense.toDouble() / maxVal).coerceIn(0.0, 1.0).toFloat()
            LiquidCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report-trend-item-${item.month}"),
            ) {
                Text(item.month.toString(), fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Income", modifier = Modifier.width(68.dp), style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
                    Box(Modifier.weight(1f)) {
                        MetalProgress(progress = { incomeFraction }, accent = LiquidTokens.incomeLight)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("$currency ${item.income.toPlainString()}", style = MaterialTheme.typography.bodySmall, color = LiquidTokens.incomeLight)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Expense", modifier = Modifier.width(68.dp), style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
                    Box(Modifier.weight(1f)) {
                        MetalProgress(progress = { expenseFraction }, accent = LiquidTokens.chartRose)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("$currency ${item.expense.toPlainString()}", style = MaterialTheme.typography.bodySmall, color = LiquidTokens.expenseLight)
                }
            }
        }
    }
}
