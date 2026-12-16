package com.finsync.mobile.ui.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.Category
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.DockTokens
import com.finsync.mobile.ui.theme.LiquidTokens
import com.finsync.mobile.ui.theme.Space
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
        modifier = Modifier.liquidAtmosphere(),
        containerColor = Color.Transparent,
        topBar = {
            LiquidTopHeader(
                title = "Budgets",
                onBack = onBack,
                backTestTag = "budget-back",
                trailing = {
                    if (onCurrencyChange != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("VND", "USD").forEach { cur ->
                                val selected = defaultCurrency == cur
                                FilterChip(
                                    selected = selected,
                                    onClick = { onCurrencyChange(cur) },
                                    label = { Text(cur) },
                                    modifier = Modifier.testTag("budget-currency-$cur"),
                                )
                            }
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
                containerColor = LiquidTokens.violet,
                contentColor = DockTokens.onAction,
                shape = RoundedCornerShape(18.dp),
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
                        color = LiquidTokens.violet,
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
                        FinanceCard {
                            Text(state.error, color = MaterialTheme.colorScheme.error)
                            ChromeButton(onClick = onLoadBudgets) { Text("Retry") }
                        }
                    }
                }
                state.budgets.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                            .testTag("budget-empty-state"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        LiquidCard {
                            Text(
                                "No budgets set",
                                style = MaterialTheme.typography.titleMedium,
                                color = LiquidTokens.ink,
                                modifier = Modifier.semantics {
                                    contentDescription = "No budgets set"
                                },
                            )
                            Text(
                                "Set monthly or weekly category limits to get 80% and 100% alerts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = LiquidTokens.mutedLight,
                            )
                            ChromeButton(
                                onClick = { showSheet = true },
                                modifier = Modifier.fillMaxWidth().testTag("budget-add-first"),
                            ) {
                                Text("Add a budget")
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = Space.medium),
                        contentPadding = PaddingValues(top = Space.small, bottom = Space.fabClearance),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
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
            containerColor = LiquidTokens.pearl,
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
    val barBrush = if (isOverBudget) {
        Brush.horizontalGradient(listOf(LiquidTokens.chartRose, LiquidTokens.expenseLight))
    } else {
        Brush.horizontalGradient(listOf(LiquidTokens.lavender, LiquidTokens.violet))
    }
    val barFraction = (budget.percentage / 100.0).coerceAtMost(1.0).toFloat()
    val percentText = if (budget.percentage % 1.0 == 0.0) {
        "${budget.percentage.toInt()}%"
    } else {
        "${"%.1f".format(budget.percentage)}%"
    }

    LiquidCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("budget-card-${budget.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CategoryBadgeIcon(budget.categoryName)
                Column {
                    Text(budget.categoryName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
                    Text("Period: ${budget.periodStart} – ${budget.periodEnd}", style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isOverBudget) {
                    StatusPill(
                        "100%+",
                        error = true,
                        modifier = Modifier.semantics { contentDescription = "Over budget" },
                    )
                } else if (isNear80) {
                    StatusPill(
                        "80%+",
                        warning = true,
                        modifier = Modifier.semantics { contentDescription = "Near budget limit" },
                    )
                }
                StatusPill(budget.periodType)
            }
        }

        HorizontalDivider(color = LiquidTokens.lineLight)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Limit: ${budget.currency} ${budget.limitAmount.toPlainString()}", style = MaterialTheme.typography.bodyMedium, color = LiquidTokens.ink)
                Text("Spent: ${budget.currency} ${budget.spentAmount.toPlainString()}", style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
                val remaining = budget.limitAmount - budget.spentAmount
                Text(
                    "Remaining: ${budget.currency} ${remaining.toPlainString()}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (remaining < BigDecimal.ZERO) MaterialTheme.colorScheme.error else LiquidTokens.incomeLight,
                    modifier = Modifier.semantics { contentDescription = "Remaining: ${remaining.toPlainString()} ${budget.currency}" },
                )
            }
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .liquidGlass(CircleShape, 2.dp, if (isOverBudget) LiquidTokens.pinkTile else LiquidTokens.lilacTile),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    percentText,
                    color = if (isOverBudget) MaterialTheme.colorScheme.error else LiquidTokens.ink,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.semantics { contentDescription = "Budget percentage: $percentText" },
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(LiquidTokens.lilacTile)
                .testTag("budget-bar-${budget.id}"),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(barFraction)
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(barBrush)
                    .semantics { contentDescription = "Budget usage bar" },
            )
        }

        TextButton(
            onClick = onDrillDown,
            modifier = Modifier.testTag("budget-drilldown-${budget.id}"),
        ) {
            Text("View transactions", color = LiquidTokens.violet)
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
            style = MaterialTheme.typography.titleLarge,
            color = LiquidTokens.ink,
        )

        if (editing == null) {
            ExposedDropdownMenuBox(
                expanded = categoryMenuExpanded,
                onExpandedChange = { categoryMenuExpanded = it },
                modifier = Modifier.testTag("budget-category-menu"),
            ) {
                ChromeTextField(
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

            ExposedDropdownMenuBox(
                expanded = periodMenuExpanded,
                onExpandedChange = { periodMenuExpanded = it },
                modifier = Modifier.testTag("budget-period-type-menu"),
            ) {
                ChromeTextField(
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

            ChromeTextField(
                value = periodStartText,
                onValueChange = { periodStartText = it },
                label = { Text("Period start (YYYY-MM-DD)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget-period-start"),
            )
        }

        ChromeTextField(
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
            ChromeButton(
                onClick = {
                    val limit = limitText.toBigDecimalOrNull()
                    if (limit == null || limit <= BigDecimal.ZERO) {
                        validationError = "Enter a valid limit greater than 0."
                        return@ChromeButton
                    }
                    if (editing != null) {
                        validationError = null
                        onUpdateLimit(limit)
                    } else {
                        val category = selectedCategory
                        if (category == null) { validationError = "Select a category."; return@ChromeButton }
                        val start = runCatching { LocalDate.parse(periodStartText.trim()) }.getOrNull()
                        if (start == null) { validationError = "Enter a valid period start date."; return@ChromeButton }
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
    FinanceCard(
        emphasized = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp)
            .testTag("budget-drilldown-panel"),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Transactions", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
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
                            .padding(vertical = 6.dp)
                            .testTag("drilldown-tx-${tx.id}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(tx.title, fontWeight = FontWeight.Medium)
                            Text(tx.transactionDate.toString(), style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
                        }
                        Text("${tx.amount.currency} ${tx.amount.amount}", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
