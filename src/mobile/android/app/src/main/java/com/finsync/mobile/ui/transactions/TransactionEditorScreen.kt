package com.finsync.mobile.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.Category
import com.finsync.mobile.domain.model.GroupMovementSource
import com.finsync.mobile.domain.model.GroupMovementSourceType
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.domain.model.TransactionDraft
import com.finsync.mobile.domain.model.TransactionScope
import com.finsync.mobile.domain.model.TransactionType
import com.finsync.mobile.domain.model.Wallet
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

@Composable
fun TransactionEditorScreen(
    wallets: List<Wallet>,
    categories: List<Category>,
    transaction: Transaction?,
    isSaving: Boolean,
    error: String? = null,
    groupMovementSources: List<GroupMovementSource> = emptyList(),
    isLoadingGroupMovementSources: Boolean = false,
    groupMovementSourcesLoaded: Boolean = false,
    groupMovementSourceError: String? = null,
    onLoadGroupMovementSources: () -> Unit = {},
    onSave: (TransactionDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember(transaction?.id) { mutableStateOf(transaction?.title.orEmpty()) }
    var amount by remember(transaction?.id) { mutableStateOf(transaction?.amount?.amount.orEmpty()) }
    var transactionDate by remember(transaction?.id) {
        mutableStateOf(transaction?.transactionDate?.toString() ?: LocalDate.now().toString())
    }
    var note by remember(transaction?.id) { mutableStateOf(transaction?.note.orEmpty()) }
    var type by remember(transaction?.id) { mutableStateOf(transaction?.type ?: TransactionType.EXPENSE) }
    var scope by remember(transaction?.id) {
        mutableStateOf(transaction?.scope ?: TransactionScope.PERSONAL)
    }
    var selectedSourceKey by remember(transaction?.id) {
        mutableStateOf(
            when {
                transaction?.groupExpenseId != null -> "expense:${transaction.groupExpenseId}"
                transaction?.settlementId != null -> "settlement:${transaction.settlementId}"
                transaction?.groupFundEntryId != null -> "fund:${transaction.groupFundEntryId}"
                else -> null
            },
        )
    }
    var selectedWalletId by remember(transaction?.id) {
        mutableStateOf(transaction?.walletId ?: wallets.firstOrNull { !it.archived }?.id.orEmpty())
    }
    var selectedCategoryId by remember(transaction?.id) {
        mutableStateOf(
            transaction?.categoryId
                ?: categories.firstOrNull { it.type == type.name && !it.archived }?.id.orEmpty(),
        )
    }
    var typeMenuExpanded by remember { mutableStateOf(false) }
    var scopeMenuExpanded by remember { mutableStateOf(false) }
    var sourceMenuExpanded by remember { mutableStateOf(false) }
    var walletMenuExpanded by remember { mutableStateOf(false) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var validationError by remember(transaction?.id) { mutableStateOf<String?>(null) }

    val selectedSource = groupMovementSources.firstOrNull { it.key == selectedSourceKey }
    val isGroupMovement = scope == TransactionScope.GROUP_MOVEMENT
    val availableWallets = wallets.filterNot(Wallet::archived).filter { wallet ->
        !isGroupMovement || selectedSource == null || wallet.currency == selectedSource.amount.currency
    }
    val selectedWallet = availableWallets.firstOrNull { it.id == selectedWalletId }
    val currentArchivedCategory = transaction?.let { current ->
        val categoryId = current.categoryId
        if (categoryId == null) {
            null
        } else {
            categories.firstOrNull { it.id == categoryId }
                ?: Category(
                    id = categoryId,
                    name = current.categoryName.orEmpty(),
                    type = current.type.name,
                    archived = true,
                )
        }
    }?.takeIf(Category::archived)
    val availableCategories = (categories.filter { it.type == type.name && !it.archived }
        + listOfNotNull(currentArchivedCategory?.takeIf { it.type == type.name }))
    val selectedCategory = availableCategories.firstOrNull { it.id == selectedCategoryId }
    val message = validationError ?: error

    LaunchedEffect(wallets) {
        if (selectedWalletId.isBlank()) {
            selectedWalletId = wallets.firstOrNull { !it.archived }?.id.orEmpty()
        }
    }
    LaunchedEffect(scope, selectedSource?.key, wallets) {
        if (availableWallets.none { it.id == selectedWalletId }) {
            selectedWalletId = availableWallets.firstOrNull()?.id.orEmpty()
        }
    }
    LaunchedEffect(categories, type) {
        if (selectedCategoryId.isBlank() || availableCategories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = availableCategories.firstOrNull()?.id.orEmpty()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (transaction == null) "New transaction" else "Edit transaction") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth().testTag("transaction-title"),
                    singleLine = true,
                    enabled = !isSaving,
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; validationError = null },
                    label = { Text("Amount (${selectedWallet?.currency ?: "VND"})") },
                    modifier = Modifier.fillMaxWidth().testTag("transaction-amount"),
                    singleLine = true,
                    enabled = !isSaving && !isGroupMovement,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (selectedWallet?.currency == "USD") {
                            KeyboardType.Decimal
                        } else {
                            KeyboardType.Number
                        },
                    ),
                )
                OutlinedTextField(
                    value = transactionDate,
                    onValueChange = { transactionDate = it; validationError = null },
                    label = { Text("Date (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth().testTag("transaction-date"),
                    singleLine = true,
                    enabled = !isSaving && !isGroupMovement,
                )
                if (!isGroupMovement) {
                    TextButton(onClick = { typeMenuExpanded = true }, enabled = !isSaving) {
                        Text("Type: ${type.name.lowercase().replaceFirstChar(Char::uppercase)}")
                    }
                    DropdownMenu(
                        expanded = typeMenuExpanded,
                        onDismissRequest = { typeMenuExpanded = false },
                    ) {
                        TransactionType.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.name.lowercase().replaceFirstChar(Char::uppercase)) },
                                onClick = {
                                    type = option
                                    selectedCategoryId = categories.firstOrNull {
                                        it.type == option.name && !it.archived
                                    }?.id.orEmpty()
                                    typeMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                if (transaction == null) {
                    TextButton(onClick = { scopeMenuExpanded = true }, enabled = !isSaving) {
                        Text("Scope: ${if (isGroupMovement) "Group movement" else "Personal"}")
                    }
                    DropdownMenu(
                        expanded = scopeMenuExpanded,
                        onDismissRequest = { scopeMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Personal") },
                            onClick = {
                                scope = TransactionScope.PERSONAL
                                selectedSourceKey = null
                                scopeMenuExpanded = false
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Group movement") },
                            onClick = {
                                scope = TransactionScope.GROUP_MOVEMENT
                                scopeMenuExpanded = false
                                onLoadGroupMovementSources()
                            },
                        )
                    }
                }
                if (isGroupMovement) {
                    TextButton(
                        onClick = { sourceMenuExpanded = true },
                        enabled = !isSaving && !isLoadingGroupMovementSources,
                    ) {
                        Text("Group source: ${selectedSource?.let { "${it.groupName} · ${it.title}" } ?: "Select source"}")
                    }
                    DropdownMenu(
                        expanded = sourceMenuExpanded,
                        onDismissRequest = { sourceMenuExpanded = false },
                    ) {
                        groupMovementSources.forEach { source ->
                            DropdownMenuItem(
                                text = {
                                    val sourceType = when (source.sourceType) {
                                        GroupMovementSourceType.GROUP_EXPENSE -> "Expense"
                                        GroupMovementSourceType.SETTLEMENT -> "Settlement"
                                        GroupMovementSourceType.GROUP_FUND_ENTRY -> "Fund entry"
                                    }
                                    Text(
                                        "${source.groupName} · ${source.title} · $sourceType · " +
                                            "${source.amount.currency} ${source.amount.amount}",
                                    )
                                },
                                onClick = {
                                    selectedSourceKey = source.key
                                    type = source.type
                                    amount = source.amount.amount
                                    transactionDate = source.transactionDate.toString()
                                    title = source.title
                                    note = source.note.orEmpty()
                                    val matchingWallet = wallets.firstOrNull {
                                        !it.archived && it.currency == source.amount.currency
                                    }
                                    selectedWalletId = matchingWallet?.id.orEmpty()
                                    sourceMenuExpanded = false
                                },
                            )
                        }
                    }
                    if (isLoadingGroupMovementSources) {
                        Text("Loading authorized group sources...")
                    } else if (groupMovementSourceError != null) {
                        Text(groupMovementSourceError, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = onLoadGroupMovementSources, enabled = !isSaving) {
                            Text("Retry loading group sources")
                        }
                    } else if (groupMovementSourcesLoaded && groupMovementSources.isEmpty()) {
                        Text("No eligible group sources are available.")
                    }
                    selectedSource?.let {
                        Text("Type: ${it.type.name.lowercase().replaceFirstChar(Char::uppercase)}")
                    }
                }
                TextButton(
                    onClick = { walletMenuExpanded = true },
                    enabled = !isSaving && (!isGroupMovement || selectedSource != null),
                ) {
                    Text("Wallet: ${selectedWallet?.name ?: "Select wallet"}")
                }
                DropdownMenu(
                    expanded = walletMenuExpanded,
                    onDismissRequest = { walletMenuExpanded = false },
                ) {
                    availableWallets.forEach { wallet ->
                        DropdownMenuItem(
                            text = { Text("${wallet.name} (${wallet.currency})") },
                            onClick = {
                                selectedWalletId = wallet.id
                                walletMenuExpanded = false
                            },
                        )
                    }
                }
                if (!isGroupMovement) {
                    TextButton(onClick = { categoryMenuExpanded = true }, enabled = !isSaving) {
                        Text("Category: ${selectedCategory?.name ?: "Select category"}")
                    }
                    DropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false },
                    ) {
                        availableCategories.forEach { category ->
                            DropdownMenuItem(
                                text = {
                                    Text(if (category.archived) "${category.name} (archived)" else category.name)
                                },
                                onClick = {
                                    selectedCategoryId = category.id
                                    categoryMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    modifier = Modifier.fillMaxWidth().testTag("transaction-note"),
                    enabled = !isSaving,
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving && selectedWallet != null
                    && (if (isGroupMovement) selectedSource != null else selectedCategory != null),
                onClick = {
                    val parsedDate = runCatching { LocalDate.parse(transactionDate.trim()) }.getOrNull()
                    val parsedAmount = runCatching { BigDecimal(amount.trim()) }.getOrNull()
                    val currency = selectedSource?.amount?.currency ?: selectedWallet?.currency.orEmpty()
                    val normalizedAmount = parsedAmount?.let { value ->
                        runCatching {
                            val currencyValue = if (currency == "VND") {
                                value.setScale(0, RoundingMode.UNNECESSARY)
                            } else {
                                value.setScale(2, RoundingMode.UNNECESSARY)
                            }
                            currencyValue.setScale(2, RoundingMode.UNNECESSARY)
                        }.getOrNull()
                    }
                    val validPrecision = normalizedAmount != null && normalizedAmount.precision() <= 19
                    if (title.isBlank() || parsedDate == null || parsedAmount == null
                        || parsedAmount.signum() <= 0 || !validPrecision
                        || selectedWallet == null
                        || isGroupMovement && selectedSource == null
                        || !isGroupMovement && selectedCategory == null
                        || isGroupMovement && selectedWallet.currency != selectedSource?.amount?.currency) {
                        validationError = if (isGroupMovement) {
                            "Choose an eligible source and a matching active wallet; enter a title and valid amount."
                        } else {
                            "Enter a title, valid date, matching category, and positive amount with the correct currency precision."
                        }
                    } else {
                        onSave(
                            TransactionDraft(
                                walletId = selectedWallet.id,
                                categoryId = if (isGroupMovement) null else selectedCategory?.id,
                                type = selectedSource?.type ?: type,
                                amount = parsedAmount.stripTrailingZeros().toPlainString(),
                                currency = currency,
                                transactionDate = (selectedSource?.transactionDate ?: parsedDate).toString(),
                                title = title.trim(),
                                note = note.trim().ifBlank { null },
                                scope = scope,
                                groupExpenseId = selectedSource
                                    ?.takeIf { it.sourceType == GroupMovementSourceType.GROUP_EXPENSE }?.sourceId,
                                settlementId = selectedSource
                                    ?.takeIf { it.sourceType == GroupMovementSourceType.SETTLEMENT }?.sourceId,
                                groupFundEntryId = selectedSource
                                    ?.takeIf { it.sourceType == GroupMovementSourceType.GROUP_FUND_ENTRY }?.sourceId,
                            ),
                        )
                    }
                },
            ) {
                Text(if (isSaving) "Saving..." else "Save transaction")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
        },
    )
}
