package com.finsync.mobile.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.SavingsGoal
import com.finsync.mobile.domain.model.Wallet

@OptIn(ExperimentalMaterial3Api::class)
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

    Scaffold(topBar = { TopAppBar(title = { Text("Allocate or Release") }) }) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(goal?.let { "${it.name} (${it.currency})" } ?: "Goal unavailable",
                modifier = Modifier.testTag("allocation-goal-title"))
            compatible.forEach { wallet ->
                Button(
                    onClick = { selectedWalletId = wallet.id.toLongOrNull() },
                    modifier = Modifier.fillMaxWidth().testTag("allocation-wallet-${wallet.id}")
                ) { Text("${wallet.name} — available ${wallet.balance.amount}") }
            }
            if (compatible.isEmpty()) {
                Text("No compatible active wallet.", modifier = Modifier.testTag("allocation-currency-error"))
            }
            OutlinedTextField(amount, { amount = it }, label = { Text("Amount") },
                modifier = Modifier.fillMaxWidth().testTag("allocation-amount-input"))
            OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") },
                modifier = Modifier.fillMaxWidth().testTag("allocation-date-input"))
            error?.let { Text(it, modifier = Modifier.testTag("allocation-error")) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !isSaving && selectedWalletId != null,
                    onClick = { selectedWalletId?.let { onAllocate(it, amount, date) } },
                    modifier = Modifier.weight(1f).testTag("allocation-confirm-button"),
                ) { Text("Allocate") }
                Button(
                    enabled = !isSaving && selectedWalletId != null,
                    onClick = { selectedWalletId?.let { onRelease(it, amount, date) } },
                    modifier = Modifier.weight(1f).testTag("release-confirm-button"),
                ) { Text("Release") }
            }
            androidx.compose.material3.OutlinedButton(
                onClick = onBack, modifier = Modifier.testTag("allocation-back")
            ) { Text("Cancel") }
        }
    }
}
