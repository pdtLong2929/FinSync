package com.finsync.mobile.ui.budgets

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.Category
import com.finsync.mobile.domain.model.Transaction
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetScreen(
    state: BudgetUiState,
    expenseCategories: List<Category>,
    onLoadBudgets: () -> Unit,
    onCreateBudget: (categoryId: Long, currency: String, periodType: String, periodStart: LocalDate, limitAmount: BigDecimal) -> Unit,
    onUpdateLimit: (id: Long, newLimit: BigDecimal) -> Unit,
    onDeleteBudget: (id: Long) -> Unit,
    onDrillDown: (budgetId: Long) -> Unit,
    onClearDrillDown: () -> Unit,
    defaultCurrency: String = "VND",
    onCurrencyChange: ((String) -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetStatusItem?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Budgets") },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("budget-back")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (onCurrencyChange != null) {
                        listOf("VND", "USD").forEach { cur ->
                            FilterChip(
                                selected = defaultCurrency == cur,
                                onClick = { onCurrencyChange(cur) },
                                label = { Text(cur) },
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .testTag("budget-currency-$cur"),
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingBudget = null
                    showSheet = true
                },
                modifier = Modifier.testTag("budget-fab"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create budget")
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag("budget-loading"),
                    )
                }
                state.error != null -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(state.error, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onLoadBudgets) { Text("Retry") }
                    }
                }
                state.budgets.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                            .testTag("budget-empty-state"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            "No budgets set",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.semantics {
                                contentDescription = "No budgets set"
                            },
                        )
                        Button(
                            onClick = { showSheet = true },
                            modifier = Modifier.testTag("budget-add-first"),
                        ) {
                            Text("Add a budget")
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(state.budgets, key = { it.id }) { budget ->
                            BudgetCard(
                                budget = budget,
                                onClick = {
                                    editingBudget = budget
                                    showSheet = true
                                },
                                onDrillDown = { onDrillDown(budget.id) },
                            )
                        }
                    }
                }
            }

            // Drill-down panel
            if (state.drillDownTransactions != null || state.isDrillDownLoading || state.drillDownError != null) {
                DrillDownPanel(
                    transactions = state.drillDownTransactions.orEmpty(),
                    isLoading = state.isDrillDownLoading,
                    error = state.drillDownError,
                    onDismiss = onClearDrillDown,
                )
            }
        }
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showSheet = false
                scope.launch { sheetState.hide() }
            },
            sheetState = sheetState,
        ) {
            BudgetEditorSheet(
                editing = editingBudget,
                expenseCategories = expenseCategories,
                defaultCurrency = defaultCurrency,
                onSave = { categoryId, currency, periodType, periodStart, limitAmount ->
                    onCreateBudget(categoryId, currency, periodType, periodStart, limitAmount)
                    scope.launch { sheetState.hide() }.invokeOnCompletion { showSheet = false }
                },
                onUpdateLimit = { limit ->
                    editingBudget?.let { onUpdateLimit(it.id, limit) }
                    scope.launch { sheetState.hide() }.invokeOnCompletion { showSheet = false }
                },
                onDelete = {
                    editingBudget?.let { onDeleteBudget(it.id) }
                    scope.launch { sheetState.hide() }.invokeOnCompletion { showSheet = false }
                },
                onDismiss = {
                    scope.launch { sheetState.hide() }.invokeOnCompletion { showSheet = false }
                },
            )
        }
    }
}

@Composable
private fun BudgetCard(
    budget: BudgetStatusItem,
    onClick: () -> Unit,
    onDrillDown: () -> Unit,
) {
    val isOverBudget = budget.percentage >= 100.0
    val isNear80 = budget.percentage >= 80.0 && !isOverBudget
    val barColor = if (isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val barFraction = (budget.percentage / 100.0).coerceAtMost(1.0).toFloat()
    val percentText = if (budget.percentage % 1.0 == 0.0) {
        "${budget.percentage.toInt()}%"
    } else {
        "${"%.1f".format(budget.percentage)}%"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("budget-card-${budget.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(budget.categoryName, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isOverBudget) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { contentDescription = "Over budget" },
                        ) { Text("100%+") }
                    } else if (isNear80) {
                        Badge(
                            containerColor = Color(0xFFFF9800),
                            modifier = Modifier.semantics { contentDescription = "Near budget limit" },
                        ) { Text("80%+") }
                    }
                    Text(
                        budget.periodType,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Text("Period: ${budget.periodStart} – ${budget.periodEnd}", style = MaterialTheme.typography.bodySmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Limit: ${budget.currency} ${budget.limitAmount.toPlainString()}")
                    Text("Spent: ${budget.currency} ${budget.spentAmount.toPlainString()}")
                    val remaining = budget.limitAmount - budget.spentAmount
                    Text(
                        "Remaining: ${budget.currency} ${remaining.toPlainString()}",
                        color = if (remaining < BigDecimal.ZERO) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { contentDescription = "Remaining: ${remaining.toPlainString()} ${budget.currency}" },
                    )
                }
                Text(
                    percentText,
                    color = if (isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { contentDescription = "Budget percentage: $percentText" },
                )
            }
            // Progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                    .testTag("budget-bar-${budget.id}"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(barFraction)
                        .height(8.dp)
                        .background(barColor, shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                        .semantics { contentDescription = "Budget usage bar" },
                )
            }
            TextButton(
                onClick = onDrillDown,
                modifier = Modifier.testTag("budget-drilldown-${budget.id}"),
            ) {
                Text("View transactions")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetEditorSheet(
    editing: BudgetStatusItem?,
    expenseCategories: List<Category>,
    defaultCurrency: String,
    onSave: (Long, String, String, LocalDate, BigDecimal) -> Unit,
    onUpdateLimit: (BigDecimal) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedCategory by remember { mutableStateOf(editing?.let { b -> expenseCategories.firstOrNull { it.id == b.categoryId.toString() } }) }
    var periodType by remember { mutableStateOf(editing?.periodType ?: "MONTHLY") }
    var periodStartText by remember { mutableStateOf(editing?.periodStart?.toString() ?: LocalDate.now().toString()) }
    var limitText by remember { mutableStateOf(editing?.limitAmount?.toPlainString() ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var periodMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            if (editing == null) "New Budget" else "Edit Budget",
            style = MaterialTheme.typography.titleMedium,
        )

        if (editing == null) {
            // Category dropdown
            ExposedDropdownMenuBox(
                expanded = categoryMenuExpanded,
                onExpandedChange = { categoryMenuExpanded = it },
                modifier = Modifier.testTag("budget-category-menu"),
            ) {
                OutlinedTextField(
                    value = selectedCategory?.name ?: "Select category",
                    onValueChange = {},
                    label = { Text("Category") },
                    readOnly = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryMenuExpanded) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth()
                        .testTag("budget-category-field"),
                )
                ExposedDropdownMenu(
                    expanded = categoryMenuExpanded,
                    onDismissRequest = { categoryMenuExpanded = false },
                ) {
                    expenseCategories.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(category.name) },
                            onClick = {
                                selectedCategory = category
                                categoryMenuExpanded = false
                            },
                            modifier = Modifier.testTag("budget-category-option-${category.id}"),
                        )
                    }
                }
            }

            // Period type
            ExposedDropdownMenuBox(
                expanded = periodMenuExpanded,
                onExpandedChange = { periodMenuExpanded = it },
                modifier = Modifier.testTag("budget-period-type-menu"),
            ) {
                OutlinedTextField(
                    value = periodType,
                    onValueChange = {},
                    label = { Text("Period type") },
                    readOnly = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(periodMenuExpanded) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth()
                        .testTag("budget-period-type-field"),
                )
                ExposedDropdownMenu(
                    expanded = periodMenuExpanded,
                    onDismissRequest = { periodMenuExpanded = false },
                ) {
                    listOf("WEEKLY", "MONTHLY").forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                periodType = option
                                periodMenuExpanded = false
                            },
                            modifier = Modifier.testTag("budget-period-option-$option"),
                        )
                    }
                }
            }

            // Period start
            OutlinedTextField(
                value = periodStartText,
                onValueChange = { periodStartText = it },
                label = { Text("Period start (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget-period-start"),
            )
        }

        // Limit
        OutlinedTextField(
            value = limitText,
            onValueChange = { limitText = it },
            label = { Text("Limit amount") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("budget-limit-amount"),
        )

        validationError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("budget-validation-error"))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val limit = limitText.toBigDecimalOrNull()
                    if (limit == null || limit <= BigDecimal.ZERO) {
                        validationError = "Enter a valid limit greater than 0."
                        return@Button
                    }
                    if (editing != null) {
                        validationError = null
                        onUpdateLimit(limit)
                    } else {
                        val category = selectedCategory
                        if (category == null) { validationError = "Select a category."; return@Button }
                        val start = runCatching { LocalDate.parse(periodStartText.trim()) }.getOrNull()
                        if (start == null) { validationError = "Enter a valid period start date."; return@Button }
                        validationError = null
                        onSave(category.id.toLong(), defaultCurrency, periodType, start, limit)
                    }
                },
                modifier = Modifier.testTag("budget-save-button"),
            ) { Text("Save") }
            TextButton(onClick = onDismiss) { Text("Cancel") }
            if (editing != null) {
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("budget-delete-button"),
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun DrillDownPanel(
    transactions: List<Transaction>,
    isLoading: Boolean,
    error: String?,
    onDismiss: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp)
            .testTag("budget-drilldown-panel"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Transactions", fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onDismiss) { Text("Close") }
            }
            when {
                isLoading -> CircularProgressIndicator(modifier = Modifier.testTag("drilldown-loading"))
                error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                transactions.isEmpty() -> Text(
                    "No transactions in this period.",
                    modifier = Modifier.testTag("drilldown-empty"),
                )
                else -> LazyColumn(modifier = Modifier.height(240.dp)) {
                    items(transactions, key = { it.id }) { tx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .testTag("drilldown-tx-${tx.id}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(tx.title, fontWeight = FontWeight.Medium)
                                Text(tx.transactionDate.toString(), style = MaterialTheme.typography.bodySmall)
                            }
                            Text("${tx.amount.currency} ${tx.amount.amount}")
                        }
                    }
                }
            }
        }
    }
}
