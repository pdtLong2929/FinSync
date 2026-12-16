package com.finsync.mobile.ui.goals

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.SavingsGoal
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LiquidTokens

@Composable
fun GoalAllocationScreen(
    goal: SavingsGoal?,
    wallets: List<Wallet>,
    isSaving: Boolean,
    error: String?,
    onAllocate: (walletId: Long, amount: String, date: String) -> Unit,
    onRelease: (walletId: Long, amount: String, date: String) -> Unit,
    onBack: () -> Unit,
) {
    var selectedWalletId by rememberSaveable { mutableStateOf<Long?>(null) }
    var amount by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf("2026-12-03") }
    val compatible = wallets.filter { it.currency == goal?.currency && !it.archived }

    LiquidPage(
        title = "Allocate or Release",
        onBack = onBack,
        backTestTag = "allocation-back",
    ) {
        item {
            LiquidCard(foil = true) {
                Text(
                    goal?.let { "${it.name} (${it.currency})" } ?: "Goal unavailable",
                    style = MaterialTheme.typography.titleMedium,
                    color = LiquidTokens.ink,
                    modifier = Modifier.testTag("allocation-goal-title"),
                )
                Text(
                    "Select an active wallet in the matching currency to allocate or release funds.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LiquidTokens.mutedLight,
                )
            }
        }

        if (compatible.isEmpty()) {
            item {
                FinanceCard {
                    Text(
                        "No compatible active wallet.",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("allocation-currency-error"),
                    )
                }
            }
        } else {
            item {
                LiquidCard {
                    Text("Source / target wallet", style = MaterialTheme.typography.labelLarge, color = LiquidTokens.mutedLight)
                    compatible.forEach { wallet ->
                        val isSelected = selectedWalletId == wallet.id.toLongOrNull()
                        if (isSelected) {
                            ChromeButton(
                                onClick = { selectedWalletId = wallet.id.toLongOrNull() },
                                modifier = Modifier.fillMaxWidth().testTag("allocation-wallet-${wallet.id}"),
                            ) { Text("${wallet.name} — available ${wallet.balance.amount}") }
                        } else {
                            MetalOutlineButton(
                                onClick = { selectedWalletId = wallet.id.toLongOrNull() },
                                modifier = Modifier.fillMaxWidth().testTag("allocation-wallet-${wallet.id}"),
                            ) { Text("${wallet.name} — available ${wallet.balance.amount}") }
                        }
                    }
                }
            }
        }

        item {
            LiquidCard {
                ChromeTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount") },
                    modifier = Modifier.fillMaxWidth().testTag("allocation-amount-input"),
                )
                ChromeTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth().testTag("allocation-date-input"),
                )
                error?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("allocation-error"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChromeButton(
                        enabled = !isSaving && selectedWalletId != null,
                        onClick = { selectedWalletId?.let { onAllocate(it, amount, date) } },
                        modifier = Modifier.weight(1f).testTag("allocation-confirm-button"),
                    ) { Text("Allocate") }
                    MetalOutlineButton(
                        enabled = !isSaving && selectedWalletId != null,
                        onClick = { selectedWalletId?.let { onRelease(it, amount, date) } },
                        modifier = Modifier.weight(1f).testTag("release-confirm-button"),
                    ) { Text("Release") }
                }
                MetalOutlineButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Cancel") }
            }
        }
    }
}
