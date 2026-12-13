package com.finsync.mobile.ui.transactions

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.domain.model.TransactionScope
import com.finsync.mobile.domain.model.TransactionAttachment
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

    Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TextButton(onClick = onBack) { Text("Back to history") }
        error?.let { Text(it) }
        if (transaction == null) {
            Text("Transaction is unavailable.")
        } else {
            Text(transaction.title)
            Text("${transaction.type.name} · ${transaction.transactionDate}")
            Text("${transaction.amount.currency} ${transaction.amount.amount}")
            if (transaction.scope == TransactionScope.GROUP_MOVEMENT) {
                val sourceType = when {
                    transaction.groupExpenseId != null -> "Group expense"
                    transaction.settlementId != null -> "Settlement"
                    transaction.groupFundEntryId != null -> "Group fund entry"
                    else -> "Group source"
                }
                Text("Group movement · $sourceType")
            } else {
                transaction.categoryName?.let { Text("Category: $it") }
            }
            Text("Note: ${transaction.note.orEmpty()}")
            attachmentError?.let { Text(it) }
            if (!isDeleted) {
                if (transaction.scope != TransactionScope.GROUP_MOVEMENT) {
                    Button(onClick = onEdit, enabled = !isBusy) { Text("Edit transaction") }
                    OutlinedButton(onClick = { showDeleteConfirmation = true }, enabled = !isBusy) {
                        Text("Delete transaction")
                    }
                }
                Button(onClick = onAttach, enabled = !isBusy) { Text("Attach receipt") }
            }
            transaction.attachments.forEach { attachment ->
                TextButton(
                    onClick = { onOpenAttachment(attachment) },
                    enabled = !isBusy,
                ) {
                    Text("Open receipt: ${attachment.originalName}")
                }
            }
            if (undoExpiresAt != null) {
                TextButton(onClick = onUndo, enabled = canUndo && !isBusy) {
                    Text("Undo deletion")
                }
            }
            preview?.let { bitmap ->
                Image(
                    bitmap = bitmap,
                    contentDescription = "Receipt preview",
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        }
    }

    if (showDeleteConfirmation && transaction != null && !isDeleted
        && transaction.scope != TransactionScope.GROUP_MOVEMENT) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete transaction?") },
            text = { Text("You can undo this deletion for 7 seconds.") },
            confirmButton = {
                Button(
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
