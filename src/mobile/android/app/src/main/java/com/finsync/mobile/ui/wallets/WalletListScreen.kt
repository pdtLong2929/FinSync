package com.finsync.mobile.ui.wallets

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.R
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.domain.model.WalletType
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.overview.WalletOverviewUiState
import com.finsync.mobile.ui.theme.LiquidTokens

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
    LiquidPage(
        title = "Wallets",
        onBack = onBack,
        trailing = {
            IconButton(
                onClick = onAddWallet,
                modifier = Modifier.size(44.dp).liquidGlass(RoundedCornerShape(14.dp), 2.dp),
            ) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = "Add wallet", tint = LiquidTokens.violet)
            }
        },
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChromeButton(onClick = onAddWallet, modifier = Modifier.weight(1f)) {
                    Text("Add wallet")
                }
                MetalOutlineButton(onClick = onToggleArchived, modifier = Modifier.weight(1f)) {
                    Text(if (state.includeArchived) "Hide archived" else "Show archived")
                }
            }
        }
        state.error?.let { err ->
            item {
                FinanceCard {
                    Text(err, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (state.isLoading) {
            item {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                    color = LiquidTokens.violet,
                )
            }
        } else if (state.wallets.isEmpty() && state.error == null) {
            item {
                LiquidCard {
                    Text("No wallets yet", style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
                    Text(
                        "Create a wallet to organize cash, bank accounts, or credit cards.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LiquidTokens.mutedLight,
                    )
                }
            }
        } else {
            state.wallets.forEach { wallet ->
                item(key = wallet.id) {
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
}

@Composable
fun WalletCard(
    wallet: Wallet,
    hidden: Boolean,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onRestore: () -> Unit,
) {
    val badgeTint = when (wallet.type) {
        WalletType.CASH -> LiquidTokens.cyanTile
        WalletType.BANK -> LiquidTokens.lilacTile
        WalletType.CREDIT_CARD -> LiquidTokens.pinkTile
        WalletType.E_WALLET -> LiquidTokens.cyanTile
    }
    LiquidCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .liquidGlass(RoundedCornerShape(14.dp), 1.dp, badgeTint),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_wallet),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = LiquidTokens.violet,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(wallet.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
                Text(
                    wallet.type.name.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase),
                    style = MaterialTheme.typography.bodySmall,
                    color = LiquidTokens.mutedLight,
                )
            }
            StatusPill(wallet.currency)
        }
        HorizontalDivider(color = LiquidTokens.lineLight)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Current balance", style = MaterialTheme.typography.labelSmall, color = LiquidTokens.mutedLight)
                Text(
                    if (hidden) "••••" else wallet.balance.amount,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = LiquidTokens.ink,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Opening balance", style = MaterialTheme.typography.labelSmall, color = LiquidTokens.mutedLight)
                Text(
                    if (hidden) "••••" else wallet.openingBalance.amount,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiquidTokens.mutedLight,
                )
            }
        }
        if (wallet.archived) {
            MetalOutlineButton(
                onClick = onRestore,
                modifier = Modifier.fillMaxWidth().testTag("wallet-restore-${wallet.id}"),
            ) { Text("Restore") }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetalOutlineButton(onClick = onEdit, modifier = Modifier.weight(1f)) { Text("Edit") }
                MetalOutlineButton(
                    onClick = onArchive,
                    modifier = Modifier.weight(1f).testTag("wallet-archive-${wallet.id}"),
                ) { Text("Archive") }
            }
        }
    }
}
