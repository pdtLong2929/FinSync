package com.finsync.mobile.ui.transactions

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.domain.model.TransactionAttachment
import com.finsync.mobile.domain.model.TransactionScope
import com.finsync.mobile.domain.model.TransactionType
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LiquidTokens
import kotlinx.coroutines.delay
import java.time.Instant

@Composable
fun TransactionDetailScreen(
    transaction: Transaction?,
    isBusy: Boolean,
    error: String?,
    attachmentError: String?,
    undoExpiresAt: Instant?,
    isDeleted: Boolean = false,
    receiptPreview: ByteArray? = null,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onUndo: () -> Unit,
    onAttach: () -> Unit,
    onOpenAttachment: (TransactionAttachment) -> Unit,
    onBack: () -> Unit,
) {
    var showDeleteConfirmation by remember(transaction?.id) { mutableStateOf(false) }
    var canUndo by remember(undoExpiresAt) {
        mutableStateOf(undoExpiresAt?.isAfter(Instant.now()) == true)
    }
    LaunchedEffect(undoExpiresAt) {
        val remaining = undoExpiresAt?.toEpochMilli()?.minus(Instant.now().toEpochMilli()) ?: 0L
        if (remaining > 0) {
            delay(remaining)
        }
        canUndo = undoExpiresAt?.isAfter(Instant.now()) == true
    }
    val preview = remember(receiptPreview) {
        receiptPreview?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }

    LiquidPage(
        title = "Transaction details",
        onBack = onBack,
        trailing = {
            TextButton(onClick = onBack) {
                Text("Back to history", color = LiquidTokens.violet)
            }
        },
    ) {
        error?.let { err ->
            item {
                FinanceCard {
                    Text(err, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (transaction == null) {
            item {
                LiquidCard {
                    Text("Transaction is unavailable.", color = LiquidTokens.mutedLight)
                }
            }
        } else {
            item {
                val isIncome = transaction.type == TransactionType.INCOME
                LiquidCard(foil = true) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatusPill(transaction.type.name, positive = isIncome, error = !isIncome)
                        Text(transaction.transactionDate.toString(), style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
                    }
                    Text(transaction.title, style = MaterialTheme.typography.headlineSmall, color = LiquidTokens.ink)
                    Text(
                        "${transaction.amount.currency} ${transaction.amount.amount}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isIncome) LiquidTokens.incomeLight else LiquidTokens.expenseLight,
                    )
                    Text("${transaction.type.name} · ${transaction.transactionDate}", style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
                    HorizontalDivider(color = LiquidTokens.lineLight)
                    if (transaction.scope == TransactionScope.GROUP_MOVEMENT) {
                        val sourceType = when {
                            transaction.groupExpenseId != null -> "Group expense"
                            transaction.settlementId != null -> "Settlement"
                            transaction.groupFundEntryId != null -> "Group fund entry"
                            else -> "Group source"
                        }
                        Text("Group movement · $sourceType", style = MaterialTheme.typography.labelLarge, color = LiquidTokens.violet)
                    } else {
                        transaction.categoryName?.let {
                            Text("Category: $it", style = MaterialTheme.typography.bodyMedium, color = LiquidTokens.ink)
                        }
                    }
                    Text("Note: ${transaction.note.orEmpty()}", style = MaterialTheme.typography.bodyMedium, color = LiquidTokens.mutedLight)
                }
            }

            attachmentError?.let { err ->
                item {
                    FinanceCard {
                        Text(err, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (!isDeleted) {
                item {
                    LiquidCard {
                        if (transaction.scope != TransactionScope.GROUP_MOVEMENT) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChromeButton(
                                    onClick = onEdit,
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f),
                                ) { Text("Edit transaction") }
                                MetalOutlineButton(
                                    onClick = { showDeleteConfirmation = true },
                                    enabled = !isBusy,
                                    modifier = Modifier.weight(1f),
                                ) { Text("Delete transaction") }
                            }
                        }
                        ChromeButton(
                            onClick = onAttach,
                            enabled = !isBusy,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Attach receipt") }
                    }
                }
            }

            if (transaction.attachments.isNotEmpty() || undoExpiresAt != null || preview != null) {
                item {
                    LiquidCard {
                        transaction.attachments.forEach { attachment ->
                            MetalOutlineButton(
                                onClick = { onOpenAttachment(attachment) },
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Open receipt: ${attachment.originalName}")
                            }
                        }
                        if (undoExpiresAt != null) {
                            MetalOutlineButton(
                                onClick = onUndo,
                                enabled = canUndo && !isBusy,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Undo deletion")
                            }
                        }
                        preview?.let { bitmap ->
                            Image(
                                bitmap = bitmap,
                                contentDescription = "Receipt preview",
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).padding(top = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirmation && transaction != null && !isDeleted
        && transaction.scope != TransactionScope.GROUP_MOVEMENT
    ) {
        MetalDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete transaction?") },
            text = { Text("You can undo this deletion for 7 seconds.") },
            confirmButton = {
                ChromeButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDelete()
                    },
                    enabled = !isBusy,
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}
