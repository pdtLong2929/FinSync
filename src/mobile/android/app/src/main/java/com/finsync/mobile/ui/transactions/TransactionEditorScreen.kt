package com.finsync.mobile.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.*
import com.finsync.mobile.ui.components.ChromeButton
import com.finsync.mobile.ui.components.ChromeTextField
import com.finsync.mobile.ui.components.MetalDialog
import com.finsync.mobile.ui.components.MetalOutlineButton
import com.finsync.mobile.ui.theme.LiquidTokens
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
    prefill: BankAlertPrefill? = null,
    onSave: (TransactionDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember(transaction?.id, prefill) {
        mutableStateOf(transaction?.title ?: prefill?.title.orEmpty())
    }
    var amount by remember(transaction?.id, prefill) {
        mutableStateOf(transaction?.amount?.amount ?: prefill?.amount.orEmpty())
    }
    var transactionDate by remember(transaction?.id, prefill) {
        mutableStateOf(transaction?.transactionDate?.toString() ?: LocalDate.now().toString())
    }
    var note by remember(transaction?.id, prefill) {
        mutableStateOf(transaction?.note ?: prefill?.note.orEmpty())
    }
    var type by remember(transaction?.id, prefill) {
        mutableStateOf(transaction?.type ?: prefill?.type ?: TransactionType.EXPENSE)
    }
    var scope by remember(transaction?.id, prefill) {
        mutableStateOf(transaction?.scope ?: TransactionScope.PERSONAL)
    }
    var selectedSourceKey by remember(transaction?.id, prefill) {
        mutableStateOf(
            when {
                transaction?.groupExpenseId != null -> "expense:${transaction.groupExpenseId}"
                transaction?.settlementId != null -> "settlement:${transaction.settlementId}"
                transaction?.groupFundEntryId != null -> "fund:${transaction.groupFundEntryId}"
                else -> null
            },
        )
    }
    var selectedWalletId by remember(transaction?.id, prefill) {
        mutableStateOf(transaction?.walletId ?: wallets.firstOrNull { !it.archived }?.id.orEmpty())
    }
    var selectedCategoryId by remember(transaction?.id, prefill) {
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
    var validationError by remember(transaction?.id, prefill) { mutableStateOf<String?>(null) }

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

    MetalDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (transaction == null) "New transaction" else "Edit transaction",
                style = MaterialTheme.typography.titleLarge,
                color = LiquidTokens.ink,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                ChromeTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth().testTag("transaction-title"),
                    singleLine = true,
                    enabled = !isSaving,
                )
                ChromeTextField(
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
                ChromeTextField(
                    value = transactionDate,
                    onValueChange = { transactionDate = it; validationError = null },
                    label = { Text("Date (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth().testTag("transaction-date"),
                    singleLine = true,
                    enabled = !isSaving && !isGroupMovement,
                )
                if (!isGroupMovement) {
                    Box {
                        MetalOutlineButton(
                            onClick = { typeMenuExpanded = true },
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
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
                }
                if (transaction == null) {
                    Box {
                        MetalOutlineButton(
                            onClick = { scopeMenuExpanded = true },
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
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
                }
                if (isGroupMovement) {
                    Box {
                        MetalOutlineButton(
                            onClick = { sourceMenuExpanded = true },
                            enabled = !isSaving && !isLoadingGroupMovementSources,
                            modifier = Modifier.fillMaxWidth(),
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
                    }
                    if (isLoadingGroupMovementSources) {
                        Text("Loading authorized group sources...", style = MaterialTheme.typography.bodySmall)
                    } else if (groupMovementSourceError != null) {
                        Text(groupMovementSourceError, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = onLoadGroupMovementSources, enabled = !isSaving) {
                            Text("Retry loading group sources")
                        }
                    } else if (groupMovementSourcesLoaded && groupMovementSources.isEmpty()) {
                        Text("No eligible group sources are available.", style = MaterialTheme.typography.bodySmall)
                    }
                    selectedSource?.let {
                        Text("Type: ${it.type.name.lowercase().replaceFirstChar(Char::uppercase)}")
                    }
                }
                Box {
                    MetalOutlineButton(
                        onClick = { walletMenuExpanded = true },
                        enabled = !isSaving && (!isGroupMovement || selectedSource != null),
                        modifier = Modifier.fillMaxWidth(),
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
                }
                if (!isGroupMovement) {
                    Box {
                        MetalOutlineButton(
                            onClick = { categoryMenuExpanded = true },
                            enabled = !isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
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
                }
                ChromeTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    modifier = Modifier.fillMaxWidth().testTag("transaction-note"),
                    enabled = !isSaving,
                )
            }
        },
        confirmButton = {
            ChromeButton(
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
                        || isGroupMovement && selectedWallet.currency != selectedSource?.amount?.currency
                    ) {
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
