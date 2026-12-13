package com.finsync.mobile.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.Category
import com.finsync.mobile.domain.model.Transaction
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
        topBar = {
            TopAppBar(
                title = { Text("Reports") },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("report-back")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TabRow(selectedTabIndex = selectedTabIndex) {
                ReportTab.entries.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = {
                            selectedTabIndex = index
                            val from = runCatching { LocalDate.parse(fromText.trim()) }.getOrNull()
                            val to = runCatching { LocalDate.parse(toText.trim()) }.getOrNull()
                            if (from != null && to != null) {
                                triggerLoad(index, selectedCurrency, from, to)
                            }
                        },
                        text = { Text(tab.label) },
                        modifier = Modifier.testTag("report-tab-${tab.name.lowercase()}"),
                    )
                }
            }

            // Currency selector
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
                        OutlinedTextField(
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

            // Date range filters
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = fromText,
                    onValueChange = { fromText = it },
                    label = { Text("From") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("report-date-from"),
                )
                OutlinedTextField(
                    value = toText,
                    onValueChange = { toText = it },
                    label = { Text("To") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("report-date-to"),
                )
                Button(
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

            Box(modifier = Modifier.fillMaxSize()) {
                when (displayReportState) {
                    is ReportUiState.Idle -> {
                        Text(
                            "Select a period and tap Apply to view reports.",
                            modifier = Modifier.align(Alignment.Center).testTag("report-idle"),
                        )
                    }
                    is ReportUiState.Loading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center).testTag("report-loading"),
                        )
                    }
                    is ReportUiState.Error -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center).testTag("report-error"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(displayReportState.message, color = MaterialTheme.colorScheme.error)
                            Button(onClick = { applyCurrentFilters() }) { Text("Retry") }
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
                modifier = Modifier.testTag("report-category-empty"),
            )
        }
        return
    }

    val maxTotal = items.maxOfOrNull { it.total.toDouble() }?.takeIf { it > 0.0 } ?: 1.0

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items, key = { it.categoryId }) { item ->
                val fraction = (item.total.toDouble() / maxTotal).coerceIn(0.05, 1.0).toFloat()
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCategoryClick(item.categoryId) }
                        .testTag("report-category-item-${item.categoryId}"),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(item.categoryName, fontWeight = FontWeight.SemiBold)
                            Text("${item.currency} ${item.total.toPlainString()}")
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(4.dp),
                                ),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(8.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(4.dp),
                                    ),
                            )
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
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report-drilldown-panel"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                    )
                                }
                                Text("${tx.amount.currency} ${tx.amount.amount}")
                            }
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(modifier = Modifier.weight(1f).testTag("report-compare-current")) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Current period", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "$currency ${current.toPlainString()}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Card(modifier = Modifier.weight(1f).testTag("report-compare-previous")) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Previous period", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "$currency ${previous.toPlainString()}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Growth rate", fontWeight = FontWeight.SemiBold)
                Text(
                    growthLabel,
                    fontWeight = FontWeight.Bold,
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
                modifier = Modifier.testTag("report-trend-empty"),
            )
        }
        return
    }

    val maxVal = items.maxOfOrNull { maxOf(it.income.toDouble(), it.expense.toDouble()) }
        ?.takeIf { it > 0.0 } ?: 1.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items, key = { it.month.toString() }) { item ->
            val incomeFraction = (item.income.toDouble() / maxVal).coerceIn(0.0, 1.0).toFloat()
            val expenseFraction = (item.expense.toDouble() / maxVal).coerceIn(0.0, 1.0).toFloat()
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report-trend-item-${item.month}"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(item.month.toString(), fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Income", modifier = Modifier.width(68.dp), style = MaterialTheme.typography.bodySmall)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(incomeFraction)
                                    .height(8.dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp)),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("$currency ${item.income.toPlainString()}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Expense", modifier = Modifier.width(68.dp), style = MaterialTheme.typography.bodySmall)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(expenseFraction)
                                    .height(8.dp)
                                    .background(MaterialTheme.colorScheme.error, RoundedCornerShape(4.dp)),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("$currency ${item.expense.toPlainString()}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
