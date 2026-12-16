package com.finsync.mobile.ui.transactions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.R
import com.finsync.mobile.domain.model.Category
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.domain.model.TransactionFilters
import com.finsync.mobile.domain.model.TransactionScope
import com.finsync.mobile.domain.model.TransactionType
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LayoutTokens
import com.finsync.mobile.ui.theme.LiquidTokens
import com.finsync.mobile.ui.theme.Space
import java.time.LocalDate

data class TransactionHistoryUiState(
    val isLoading: Boolean = false,
    val items: List<Transaction> = emptyList(),
    val filters: TransactionFilters = TransactionFilters(),
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val hasMore: Boolean = false,
    val nextCursor: String? = null,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
)

@Composable
fun TransactionHistoryScreen(
    state: TransactionHistoryUiState,
    onCreate: () -> Unit,
    onApplyFilters: (TransactionFilters) -> Unit,
    onClearFilters: () -> Unit,
    onSelect: (Transaction) -> Unit,
    onLoadMore: () -> Unit,
) {
    var filters by remember { mutableStateOf(state.filters) }
    var dateFromText by remember { mutableStateOf(state.filters.dateFrom?.toString().orEmpty()) }
    var dateToText by remember { mutableStateOf(state.filters.dateTo?.toString().orEmpty()) }
    var filtersExpanded by remember { mutableStateOf(true) }
    var walletMenuExpanded by remember { mutableStateOf(false) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var typeMenuExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier.fillMaxSize().liquidAtmosphere(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = LayoutTokens.maxContentWidth)
                .fillMaxSize()
                .padding(horizontal = Space.medium, vertical = Space.small),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Transaction history", style = MaterialTheme.typography.titleLarge, color = LiquidTokens.ink)
                ChromeButton(onClick = onCreate) {
                    Text("Add transaction")
                }
            }

            state.error?.let {
                FinanceCard {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChromeTextField(
                    value = filters.query,
                    onValueChange = { filters = filters.copy(query = it) },
                    label = { Text("Search transactions") },
                    modifier = Modifier.weight(1f).testTag("transaction-filter-query"),
                    singleLine = true,
                )
                MetalOutlineButton(onClick = { filtersExpanded = !filtersExpanded }) {
                    Icon(
                        painterResource(R.drawable.ic_filter),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = LiquidTokens.violet,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (filtersExpanded) "Hide filters" else "Filters")
                }
            }

            if (filtersExpanded) {
                LiquidCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            MetalOutlineButton(onClick = { typeMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("Type: ${filters.type?.name ?: "All"}", maxLines = 1)
                            }
                            DropdownMenu(
                                expanded = typeMenuExpanded,
                                onDismissRequest = { typeMenuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All types") },
                                    onClick = {
                                        filters = filters.copy(type = null)
                                        typeMenuExpanded = false
                                    },
                                )
                                TransactionType.entries.forEach { type ->
                                    DropdownMenuItem(
                                        text = { Text(type.name) },
                                        onClick = {
                                            filters = filters.copy(type = type)
                                            typeMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            MetalOutlineButton(onClick = { walletMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "Wallet: ${state.wallets.firstOrNull { it.id == filters.walletId }?.name ?: "All"}",
                                    maxLines = 1,
                                )
                            }
                            DropdownMenu(
                                expanded = walletMenuExpanded,
                                onDismissRequest = { walletMenuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All wallets") },
                                    onClick = {
                                        filters = filters.copy(walletId = null)
                                        walletMenuExpanded = false
                                    },
                                )
                                state.wallets.forEach { wallet ->
                                    DropdownMenuItem(
                                        text = { Text(wallet.name) },
                                        onClick = {
                                            filters = filters.copy(walletId = wallet.id)
                                            walletMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Box {
                        MetalOutlineButton(onClick = { categoryMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Category: ${
                                    state.categories.firstOrNull { it.id == filters.categoryId }?.name ?: "All"
                                }",
                            )
                        }
                        DropdownMenu(
                            expanded = categoryMenuExpanded,
                            onDismissRequest = { categoryMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("All categories") },
                                onClick = {
                                    filters = filters.copy(categoryId = null)
                                    categoryMenuExpanded = false
                                },
                            )
                            state.categories.forEach { category ->
                                DropdownMenuItem(
                                    text = { Text(category.name) },
                                    onClick = {
                                        filters = filters.copy(categoryId = category.id)
                                        categoryMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChromeTextField(
                            value = dateFromText,
                            onValueChange = { dateFromText = it },
                            label = { Text("Date from (YYYY-MM-DD)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        ChromeTextField(
                            value = dateToText,
                            onValueChange = { dateToText = it },
                            label = { Text("Date to (YYYY-MM-DD)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChromeTextField(
                            value = filters.amountFrom,
                            onValueChange = { filters = filters.copy(amountFrom = it) },
                            label = { Text("Amount from") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        ChromeTextField(
                            value = filters.amountTo,
                            onValueChange = { filters = filters.copy(amountTo = it) },
                            label = { Text("Amount to") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                    }
                    validationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChromeButton(
                            onClick = {
                                val parsedFrom = parseDateOrNull(dateFromText)
                                val parsedTo = parseDateOrNull(dateToText)
                                val amountFrom = filters.amountFrom.toBigDecimalOrNull()
                                val amountTo = filters.amountTo.toBigDecimalOrNull()
                                if (!dateFromText.isBlank() && parsedFrom == null
                                    || !dateToText.isBlank() && parsedTo == null
                                    || !filters.amountFrom.isBlank() && amountFrom == null
                                    || !filters.amountTo.isBlank() && amountTo == null
                                    || amountFrom != null && amountFrom.signum() < 0
                                    || amountTo != null && amountTo.signum() < 0
                                    || amountFrom != null && amountTo != null && amountFrom > amountTo
                                ) {
                                    validationError = "Enter valid date and amount ranges."
                                } else {
                                    validationError = null
                                    val applied = filters.copy(dateFrom = parsedFrom, dateTo = parsedTo)
                                    if (parsedFrom != null && parsedTo != null && parsedFrom.isAfter(parsedTo)) {
                                        validationError = "Start date must not be after end date."
                                    } else {
                                        onApplyFilters(applied)
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Apply filters")
                        }
                        MetalOutlineButton(
                            onClick = {
                                filters = TransactionFilters()
                                dateFromText = ""
                                dateToText = ""
                                validationError = null
                                onClearFilters()
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Clear filters")
                        }
                    }
                }
            }

            if (state.isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                    color = LiquidTokens.violet,
                )
            } else if (state.items.isEmpty()) {
                LiquidCard {
                    Text(
                        "No transactions match these filters.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidTokens.mutedLight,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = Space.large),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.items, key = Transaction::id) { transaction ->
                        val isGroup = transaction.scope == TransactionScope.GROUP_MOVEMENT
                        val categoryLabel = if (isGroup) "Group movement" else transaction.categoryName.orEmpty()
                        val isIncome = transaction.type == TransactionType.INCOME
                        LiquidCard(
                            modifier = Modifier.fillMaxWidth().clickable { onSelect(transaction) },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CategoryBadgeIcon(
                                    name = categoryLabel.ifBlank { transaction.title },
                                    tint = if (isIncome) LiquidTokens.cyanTile else LiquidTokens.lilacTile,
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        transaction.title,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = LiquidTokens.ink,
                                    )
                                    Text(
                                        "${transaction.type.name} · ${transaction.transactionDate}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LiquidTokens.mutedLight,
                                    )
                                    if (categoryLabel.isNotBlank()) {
                                        Text(
                                            categoryLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LiquidTokens.violet,
                                        )
                                    }
                                }
                                Text(
                                    "${transaction.amount.currency} ${transaction.amount.amount}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isIncome) LiquidTokens.incomeLight else LiquidTokens.expenseLight,
                                )
                            }
                        }
                    }
                    if (state.hasMore) {
                        item {
                            ChromeButton(
                                onClick = onLoadMore,
                                enabled = !state.isLoadingMore,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (state.isLoadingMore) "Loading..." else "Load more")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseDateOrNull(value: String): LocalDate? {
    if (value.isBlank()) return null
    return runCatching { LocalDate.parse(value.trim()) }.getOrNull()
}
