package com.finsync.mobile.ui.wallets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.domain.model.WalletDraft
import com.finsync.mobile.domain.model.WalletType

@Composable
fun WalletEditorScreen(
    wallet: Wallet?,
    isSaving: Boolean,
    error: String? = null,
    onSave: (WalletDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(wallet?.id) { mutableStateOf(wallet?.name.orEmpty()) }
    var type by remember(wallet?.id) { mutableStateOf(wallet?.type ?: WalletType.CASH) }
    var currency by remember(wallet?.id) { mutableStateOf(wallet?.currency ?: "VND") }
    var openingBalance by remember(wallet?.id) {
        mutableStateOf(wallet?.openingBalance?.amount.orEmpty())
    }
    var typeMenuExpanded by remember { mutableStateOf(false) }
    var currencyMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (wallet == null) "New wallet" else "Edit wallet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Wallet name") },
                    modifier = Modifier.fillMaxWidth().testTag("wallet-name"),
                    singleLine = true,
                    enabled = !isSaving,
                )
                if (wallet == null) {
                    TextButton(onClick = { typeMenuExpanded = true }, enabled = !isSaving) {
                        Text("Type: ${type.name.replace('_', ' ')}")
                    }
                    DropdownMenu(
                        expanded = typeMenuExpanded,
                        onDismissRequest = { typeMenuExpanded = false },
                    ) {
                        WalletType.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.name.replace('_', ' ')) },
                                onClick = {
                                    type = option
                                    typeMenuExpanded = false
                                },
                            )
                        }
                    }
                    TextButton(onClick = { currencyMenuExpanded = true }, enabled = !isSaving) {
                        Text("Currency: $currency")
                    }
                    DropdownMenu(
                        expanded = currencyMenuExpanded,
                        onDismissRequest = { currencyMenuExpanded = false },
                    ) {
                        listOf("VND", "USD").forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    currency = option
                                    currencyMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = openingBalance,
                    onValueChange = { openingBalance = it },
                    label = { Text("Opening balance (${wallet?.currency ?: currency})") },
                    modifier = Modifier.fillMaxWidth().testTag("wallet-opening-balance"),
                    singleLine = true,
                    enabled = !isSaving,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (currency == "VND") KeyboardType.Number else KeyboardType.Decimal,
                    ),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving && name.isNotBlank() && openingBalance.isNotBlank(),
                onClick = {
                    onSave(
                        WalletDraft(
                            name = name.trim(),
                            type = type,
                            currency = currency,
                            openingBalance = openingBalance.trim(),
                        ),
                    )
                },
            ) {
                Text(if (isSaving) "Saving..." else "Save wallet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) { Text("Cancel") }
        },
    )
}
