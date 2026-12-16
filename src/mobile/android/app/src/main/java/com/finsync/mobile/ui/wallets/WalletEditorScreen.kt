package com.finsync.mobile.ui.wallets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.domain.model.WalletDraft
import com.finsync.mobile.domain.model.WalletType
import com.finsync.mobile.ui.components.ChromeButton
import com.finsync.mobile.ui.components.ChromeTextField
import com.finsync.mobile.ui.components.MetalDialog
import com.finsync.mobile.ui.components.MetalOutlineButton
import com.finsync.mobile.ui.theme.LiquidTokens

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

    MetalDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (wallet == null) "New wallet" else "Edit wallet",
                style = MaterialTheme.typography.titleLarge,
                color = LiquidTokens.ink,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                ChromeTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Wallet name") },
                    modifier = Modifier.fillMaxWidth().testTag("wallet-name"),
                    singleLine = true,
                    enabled = !isSaving,
                )
                if (wallet == null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            MetalOutlineButton(
                                onClick = { typeMenuExpanded = true },
                                enabled = !isSaving,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Type: ${type.name.replace('_', ' ')}", maxLines = 1)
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
                        }
                        Box {
                            MetalOutlineButton(
                                onClick = { currencyMenuExpanded = true },
                                enabled = !isSaving,
                            ) {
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
                    }
                }
                ChromeTextField(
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
            ChromeButton(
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
