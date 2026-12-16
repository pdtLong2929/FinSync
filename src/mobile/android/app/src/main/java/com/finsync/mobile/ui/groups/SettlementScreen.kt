package com.finsync.mobile.ui.groups

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LiquidTokens
import java.time.LocalDate

@Composable
fun SettlementScreen(
    currency: String,
    payerMemberId: String?,
    receiverMemberId: String?,
    initialAmount: String,
    isSaving: Boolean,
    error: String?,
    onConfirm: (Long, Long, String, String, String?) -> Unit,
    onCancel: () -> Unit,
) {
    var amount by rememberSaveable(initialAmount) { mutableStateOf(initialAmount) }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var note by rememberSaveable { mutableStateOf("") }

    LiquidPage(
        title = "Confirm External Settlement",
        onBack = onCancel,
        backTestTag = "settlement-back",
    ) {
        item {
            FinanceCard(emphasized = true) {
                Text(
                    "FinSync does not move money. Confirm only after the payment was completed outside FinSync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LiquidTokens.mutedLight,
                    modifier = Modifier.testTag("settlement-disclaimer"),
                )
            }
        }
        item {
            LiquidCard {
                ChromeTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount ($currency)") },
                    modifier = Modifier.fillMaxWidth().testTag("settlement-amount-input"),
                )
                ChromeTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Payment date (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth().testTag("settlement-date-input"),
                )
                ChromeTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    modifier = Modifier.fillMaxWidth().testTag("settlement-note-input"),
                )
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("settlement-error"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChromeButton(
                        enabled = !isSaving && payerMemberId != null && receiverMemberId != null,
                        onClick = {
                            onConfirm(
                                payerMemberId!!.toLong(),
                                receiverMemberId!!.toLong(),
                                amount,
                                date,
                                note.trim().ifEmpty { null },
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("settlement-confirm-button"),
                    ) { Text("Confirm Payment") }
                    MetalOutlineButton(
                        onClick = onCancel,
                        modifier = Modifier.weight(1f).testTag("settlement-cancel-button"),
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}
