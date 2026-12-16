package com.finsync.mobile.ui.groups

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.*
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LayoutTokens
import com.finsync.mobile.ui.theme.LiquidTokens
import com.finsync.mobile.ui.theme.Space
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GroupExpenseEditorScreen(
    group: ExpenseGroup,
    expenseCategories: List<Category>,
    preview: GroupExpensePreview?,
    isSaving: Boolean,
    error: String?,
    onPreview: (GroupExpenseDraft) -> Unit,
    onConfirm: (GroupExpenseDraft) -> Unit,
    onClearPreview: () -> Unit,
    onBack: () -> Unit,
) {
    val activeMembers = remember(group.members) {
        group.members.filter { it.status == "ACTIVE" }.sortedBy { it.memberOrder }
    }
    var selectedCategory by remember { mutableStateOf(expenseCategories.firstOrNull()) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var expenseDate by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var note by rememberSaveable { mutableStateOf("") }
    var fundingSource by rememberSaveable { mutableStateOf("MEMBERS") }
    var paidByMemberId by remember { mutableStateOf(activeMembers.firstOrNull()?.id?.toLongOrNull()) }
    var payerExpanded by remember { mutableStateOf(false) }
    var splitMode by rememberSaveable { mutableStateOf("EQUAL") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val selectedMembers = remember(activeMembers) {
        mutableStateMapOf<String, Boolean>().apply {
            activeMembers.forEach { put(it.id, true) }
        }
    }
    val splitInputs = remember(activeMembers) {
        mutableStateMapOf<String, String>()
    }

    LaunchedEffect(fundingSource) {
        if (fundingSource == "GROUP_FUND") {
            paidByMemberId = null
        } else if (paidByMemberId == null) {
            paidByMemberId = activeMembers.firstOrNull()?.id?.toLongOrNull()
        }
    }

    fun buildDraftOrError(): GroupExpenseDraft? {
        val cat = selectedCategory
        if (cat == null) {
            validationError = "Select an expense category."
            return null
        }
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) {
            validationError = "Expense title is required."
            return null
        }
        val parsedAmount = amount.trim().toBigDecimalOrNull()
        if (parsedAmount == null || parsedAmount.signum() <= 0) {
            validationError = "Enter a positive expense amount."
            return null
        }
        val parsedDate = runCatching { LocalDate.parse(expenseDate.trim()) }.getOrNull()
        if (parsedDate == null) {
            validationError = "Enter a valid YYYY-MM-DD date."
            return null
        }
        val chosenMembers = activeMembers.filter { selectedMembers[it.id] == true }
        if (chosenMembers.isEmpty()) {
            validationError = "Select at least one cost-bearing member."
            return null
        }
        if (fundingSource == "MEMBERS" && paidByMemberId == null) {
            validationError = "Select a paying member."
            return null
        }
        val splits = chosenMembers.mapIndexed { idx, member ->
            SplitInput(
                memberId = member.id.toLong(),
                inputValue = if (splitMode == "EQUAL") null else splitInputs[member.id]?.trim().orEmpty(),
                splitOrder = idx,
            )
        }
        validationError = null
        return GroupExpenseDraft(
            categoryId = cat.id.toLong(),
            title = trimmedTitle,
            note = note.trim().ifEmpty { null },
            amount = amount.trim(),
            currency = group.currency,
            expenseDate = parsedDate.toString(),
            fundingSource = fundingSource,
            paidByMemberId = if (fundingSource == "MEMBERS") paidByMemberId else null,
            splitMode = splitMode,
            splits = splits,
        )
    }

    val isOwner = group.currentUserRole == "OWNER"

    Scaffold(
        modifier = Modifier.liquidAtmosphere(),
        containerColor = Color.Transparent,
        topBar = {
            LiquidTopHeader(
                title = "Add Group Expense (${group.currency})",
                onBack = onBack,
                backTestTag = "expense-editor-back",
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = LayoutTokens.maxContentWidth)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Space.medium, vertical = Space.small),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidCard {
                    ExposedDropdownMenuBox(
                        expanded = categoryExpanded,
                        onExpandedChange = { categoryExpanded = it },
                        modifier = Modifier.testTag("expense-category-menu"),
                    ) {
                        ChromeTextField(
                            value = selectedCategory?.name ?: "Select category",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(categoryExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth().testTag("expense-category-field"),
                        )
                        ExposedDropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false },
                        ) {
                            expenseCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name) },
                                    onClick = {
                                        selectedCategory = cat
                                        categoryExpanded = false
                                    },
                                    modifier = Modifier.testTag("expense-category-option-${cat.id}"),
                                )
                            }
                        }
                    }

                    ChromeTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("expense-title-input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ChromeTextField(
                            value = amount,
                            onValueChange = { amount = it },
                            label = { Text("Amount (${group.currency})") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("expense-amount-input"),
                        )

                        ChromeTextField(
                            value = expenseDate,
                            onValueChange = { expenseDate = it },
                            label = { Text("Date") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("expense-date-input"),
                        )
                    }

                    ChromeTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("expense-note-input"),
                    )
                }

                LiquidCard {
                    Text("Funding source", fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = fundingSource == "MEMBERS",
                            onClick = { fundingSource = "MEMBERS" },
                            label = { Text("Member paid") },
                            modifier = Modifier.testTag("funding-source-members"),
                        )
                        if (isOwner) {
                            FilterChip(
                                selected = fundingSource == "GROUP_FUND",
                                onClick = { fundingSource = "GROUP_FUND" },
                                label = { Text("Shared fund (${group.sharedWallet.balance})") },
                                modifier = Modifier.testTag("funding-source-fund"),
                            )
                        }
                    }

                    if (fundingSource == "MEMBERS") {
                        val payerLabel = activeMembers.firstOrNull { it.id.toLongOrNull() == paidByMemberId }?.displayName
                            ?: "Select payer"
                        ExposedDropdownMenuBox(
                            expanded = payerExpanded,
                            onExpandedChange = { payerExpanded = it },
                        ) {
                            ChromeTextField(
                                value = payerLabel,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Paid by") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(payerExpanded) },
                                modifier = Modifier.menuAnchor().fillMaxWidth().testTag("expense-payer-field"),
                            )
                            ExposedDropdownMenu(
                                expanded = payerExpanded,
                                onDismissRequest = { payerExpanded = false },
                            ) {
                                activeMembers.forEach { member ->
                                    DropdownMenuItem(
                                        text = { Text(member.displayName) },
                                        onClick = {
                                            paidByMemberId = member.id.toLongOrNull()
                                            payerExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Text("Split mode", fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("EQUAL", "EXACT", "PERCENTAGE", "SHARES").forEach { mode ->
                            FilterChip(
                                selected = splitMode == mode,
                                onClick = {
                                    splitMode = mode
                                    onClearPreview()
                                },
                                label = { Text(mode) },
                                modifier = Modifier.testTag("split-mode-$mode"),
                            )
                        }
                    }

                    Text("Participants", fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                    activeMembers.forEach { member ->
                        val checked = selectedMembers[member.id] == true
                        Row(
                            modifier = Modifier.fillMaxWidth().testTag("split-row-${member.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    selectedMembers[member.id] = it
                                    onClearPreview()
                                },
                            )
                            Text(member.displayName, modifier = Modifier.weight(1f), color = LiquidTokens.ink)
                            if (checked && splitMode != "EQUAL") {
                                val hint = when (splitMode) {
                                    "EXACT" -> group.currency
                                    "PERCENTAGE" -> "%"
                                    else -> "Shares"
                                }
                                ChromeTextField(
                                    value = splitInputs[member.id].orEmpty(),
                                    onValueChange = {
                                        splitInputs[member.id] = it
                                        onClearPreview()
                                    },
                                    label = { Text(hint) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f).testTag("split-input-${member.id}"),
                                )
                            }
                        }
                    }
                }

                (validationError ?: error)?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .testTag("expense-error"),
                    )
                }

                ChromeButton(
                    onClick = { buildDraftOrError()?.let { onPreview(it) } },
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth().testTag("expense-preview-button"),
                ) {
                    Text("Preview split")
                }

                if (preview != null) {
                    FinanceCard(emphasized = true, modifier = Modifier.fillMaxWidth().testTag("expense-preview-card")) {
                        Text(
                            "Review Split Total: ${preview.total.currency} ${preview.total.amount}",
                            fontWeight = FontWeight.Bold,
                            color = LiquidTokens.ink,
                        )
                        preview.allocations.forEach { alloc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("preview-allocation-${alloc.memberId}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(alloc.displayName, color = LiquidTokens.ink)
                                Text(
                                    "${alloc.amount.currency} ${alloc.amount.amount}",
                                    fontWeight = FontWeight.SemiBold,
                                    color = LiquidTokens.violet,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChromeButton(
                                onClick = { buildDraftOrError()?.let { onConfirm(it) } },
                                enabled = !isSaving,
                                modifier = Modifier.weight(1f).testTag("expense-confirm-button"),
                            ) {
                                Text("Confirm & Save")
                            }
                            MetalOutlineButton(onClick = onClearPreview) {
                                Text("Edit")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(Space.large))
            }
        }
    }
}
