package com.finsync.mobile.ui.transactions

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.Category
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.domain.model.TransactionFilters
import com.finsync.mobile.domain.model.TransactionScope
import com.finsync.mobile.domain.model.TransactionType
import com.finsync.mobile.domain.model.Wallet
import java.math.BigDecimal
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

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Transaction history", fontWeight = FontWeight.Bold)
            Button(onClick = onCreate) { Text("Add transaction") }
        }
        state.error?.let { Text(it) }
        OutlinedTextField(
            value = filters.query,
            onValueChange = { filters = filters.copy(query = it) },
            label = { Text("Search transactions") },
            modifier = Modifier.fillMaxWidth().testTag("transaction-filter-query"),
            singleLine = true,
        )
        OutlinedButton(onClick = { filtersExpanded = !filtersExpanded }) {
            Text(if (filtersExpanded) "Hide filters" else "Filters")
        }
        if (filtersExpanded) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { typeMenuExpanded = true }) {
                    Text("Type: ${filters.type?.name ?: "All"}")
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
                TextButton(onClick = { walletMenuExpanded = true }) {
                    Text("Wallet: ${state.wallets.firstOrNull { it.id == filters.walletId }?.name ?: "All"}")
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
                TextButton(onClick = { categoryMenuExpanded = true }) {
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
                OutlinedTextField(
                    value = dateFromText,
                    onValueChange = { dateFromText = it },
                    label = { Text("Date from (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = dateToText,
                    onValueChange = { dateToText = it },
                    label = { Text("Date to (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = filters.amountFrom,
                        onValueChange = { filters = filters.copy(amountFrom = it) },
                        label = { Text("Amount from") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = filters.amountTo,
                        onValueChange = { filters = filters.copy(amountTo = it) },
                        label = { Text("Amount to") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                }
                validationError?.let { Text(it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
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
                                || amountFrom != null && amountTo != null && amountFrom > amountTo) {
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
                    ) {
                        Text("Apply filters")
                    }
                    TextButton(onClick = {
                        filters = TransactionFilters()
                        dateFromText = ""
                        dateToText = ""
                        validationError = null
                        onClearFilters()
                    }) {
                        Text("Clear filters")
                    }
                }
            }
        }

        if (state.isLoading) {
            CircularProgressIndicator()
        } else if (state.items.isEmpty()) {
            Text("No transactions match these filters.")
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.items, key = Transaction::id) { transaction ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(transaction) },
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(transaction.title, fontWeight = FontWeight.SemiBold)
                            Text("${transaction.type.name} · ${transaction.transactionDate}")
                            Text("${transaction.amount.currency} ${transaction.amount.amount}")
                            Text(
                                if (transaction.scope == TransactionScope.GROUP_MOVEMENT) {
                                    "Group movement"
                                } else {
                                    transaction.categoryName.orEmpty()
                                },
                            )
                        }
                    }
                }
                if (state.hasMore) {
                    item {
                        Button(onClick = onLoadMore, enabled = !state.isLoadingMore) {
                            Text(if (state.isLoadingMore) "Loading..." else "Load more")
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
