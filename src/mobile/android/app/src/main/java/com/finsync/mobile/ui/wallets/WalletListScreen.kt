package com.finsync.mobile.ui.wallets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.ui.overview.WalletOverviewUiState

@Composable
fun WalletListScreen(
    state: WalletOverviewUiState,
    onAddWallet: () -> Unit,
    onEditWallet: (Wallet) -> Unit,
    onArchiveWallet: (Wallet) -> Unit,
    onRestoreWallet: (Wallet) -> Unit,
    onToggleArchived: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Wallets", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = onBack) { Text("Back") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onAddWallet) { Text("Add wallet") }
            OutlinedButton(onClick = onToggleArchived) {
                Text(if (state.includeArchived) "Hide archived" else "Show archived")
            }
        }
        state.error?.let { Text(it) }
        if (state.isLoading) {
            CircularProgressIndicator()
        } else if (state.wallets.isEmpty() && state.error == null) {
            Text("No wallets yet")
        } else {
            state.wallets.forEach { wallet ->
                WalletCard(
                    wallet = wallet,
                    hidden = state.amountPrivacy.isHidden,
                    onEdit = { onEditWallet(wallet) },
                    onArchive = { onArchiveWallet(wallet) },
                    onRestore = { onRestoreWallet(wallet) },
                )
            }
        }
    }
}

@Composable
fun WalletCard(
    wallet: Wallet,
    hidden: Boolean,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(wallet.name, fontWeight = FontWeight.SemiBold)
                Text(wallet.currency)
            }
            Text("Current balance")
            Text(if (hidden) "••••" else wallet.balance.amount, fontSize = 20.sp)
            Text("Opening balance")
            Text(if (hidden) "••••" else wallet.openingBalance.amount)
            Text(wallet.type.name.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase))
            if (wallet.archived) {
                OutlinedButton(
                    onClick = onRestore,
                    modifier = Modifier.testTag("wallet-restore-${wallet.id}"),
                ) { Text("Restore") }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onEdit) { Text("Edit") }
                    OutlinedButton(
                        onClick = onArchive,
                        modifier = Modifier.testTag("wallet-archive-${wallet.id}"),
                    ) { Text("Archive") }
                }
            }
        }
    }
}
