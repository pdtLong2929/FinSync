package com.finsync.mobile.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.ui.wallets.WalletCard

@Composable
fun OverviewScreen(
    state: WalletOverviewUiState,
    onRefresh: () -> Unit,
    onAddWallet: () -> Unit,
    onEditWallet: (Wallet) -> Unit,
    onArchiveWallet: (Wallet) -> Unit,
    onRestoreWallet: (Wallet) -> Unit,
    onToggleArchived: () -> Unit,
    onToggleAmountPrivacy: () -> Unit,
    onSignOut: () -> Unit = {},
    onViewAllWallets: () -> Unit = {},
    onViewTransactions: () -> Unit = {},
    onViewTransfers: () -> Unit = {},
    onViewBudgets: () -> Unit = {},
    onViewReports: () -> Unit = {},
    onViewGroups: () -> Unit = {},
    onViewGoals: () -> Unit = {},
    onViewAnalysis: () -> Unit = {},
    onViewNotifications: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("FinSync", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Your money at a glance")
            }
            OutlinedButton(onClick = onToggleAmountPrivacy) {
                Text(
                    if (state.amountPrivacy.isHidden) "Show" else "Hide",
                    modifier = Modifier.semantics {
                        contentDescription =
                            if (state.amountPrivacy.isHidden) "Show balances" else "Hide balances"
                    },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onAddWallet) { Text("Add wallet") }
            OutlinedButton(onClick = onRefresh) { Text("Refresh") }
            OutlinedButton(onClick = onViewTransactions) { Text("Transactions") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onViewTransfers) { Text("Transfers") }
            OutlinedButton(onClick = onViewBudgets) { Text("Budgets") }
            OutlinedButton(onClick = onViewReports) { Text("Reports") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onViewGroups) { Text("Groups") }
            OutlinedButton(onClick = onViewGoals) { Text("Savings goals") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onViewNotifications) { Text("Notifications") }
            OutlinedButton(onClick = onViewAnalysis) { Text("Analysis") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onSignOut) { Text("Sign out") }
        }

        state.error?.let { Text(it) }

        if (state.isLoading) {
            CircularProgressIndicator()
        }

        Text("Total balance", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        val balances = state.overview?.balancesByCurrency.orEmpty()
        if (balances.isEmpty() && !state.isLoading && state.overview != null) {
            Text("No balances to show yet.")
        } else {
            balances.toSortedMap().forEach { (currency, money) ->
                CurrencyBalanceCard(
                    currency = currency,
                    money = money,
                    hidden = state.amountPrivacy.isHidden,
                )
            }
        }

        state.overview?.let { overview ->
            Text("This month", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            CashFlowChart(overview.income, overview.spending, state.amountPrivacy.isHidden)
            MoneySummary("Income", overview.income, state.amountPrivacy.isHidden)
            MoneySummary("Spending", overview.spending, state.amountPrivacy.isHidden)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Wallets", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            OutlinedButton(onClick = onToggleArchived) {
                Text(if (state.includeArchived) "Hide archived" else "Show archived")
            }
        }
        if (state.wallets.isEmpty() && !state.isLoading && state.error == null) {
            Text("No wallets yet")
            Button(onClick = onAddWallet) { Text("Add your first wallet") }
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
            if (state.wallets.isNotEmpty()) {
                OutlinedButton(onClick = onViewAllWallets) {
                    Text("View all wallets")
                }
            }
        }
    }
}

@Composable
private fun CurrencyBalanceCard(currency: String, money: Money, hidden: Boolean) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(currency, fontWeight = FontWeight.SemiBold)
            Text(if (hidden) "••••" else money.amount, fontSize = 24.sp)
        }
    }
}

@Composable
private fun MoneySummary(title: String, values: List<Money>, hidden: Boolean) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, fontWeight = FontWeight.SemiBold)
            if (values.isEmpty()) {
                Text(if (hidden) "••••" else "0")
            } else {
                values.sortedBy { it.currency }.forEach { money ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(money.currency)
                        Spacer(Modifier.width(8.dp))
                        Text(if (hidden) "••••" else money.amount)
                    }
                }
            }
        }
    }
}

@Composable
private fun CashFlowChart(income: List<Money>, spending: List<Money>, hidden: Boolean) {
    val currencies = (income.map { it.currency } + spending.map { it.currency }).distinct().sorted()
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Income and spending", fontWeight = FontWeight.SemiBold)
            if (currencies.isEmpty()) {
                Text("No activity this month.")
            } else {
                currencies.forEach { currency ->
                    val incomeValue = income.firstOrNull { it.currency == currency }
                    val spendingValue = spending.firstOrNull { it.currency == currency }
                    val incomeAmount = incomeValue?.amount?.toDoubleOrNull() ?: 0.0
                    val spendingAmount = spendingValue?.amount?.toDoubleOrNull() ?: 0.0
                    val maximum = maxOf(incomeAmount, spendingAmount).takeIf { it > 0.0 } ?: 1.0
                    Text(currency, fontWeight = FontWeight.Medium)
                    if (hidden) {
                        Text("••••")
                    } else {
                        ChartBar(
                            "Income",
                            incomeValue?.amount ?: "0",
                            incomeAmount,
                            maximum,
                            MaterialTheme.colorScheme.primary,
                        )
                        ChartBar(
                            "Spending",
                            spendingValue?.amount ?: "0",
                            spendingAmount,
                            maximum,
                            MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartBar(
    label: String,
    amountText: String,
    amount: Double,
    maximum: Double,
    color: androidx.compose.ui.graphics.Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$label: $amountText")
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((amount / maximum).toFloat().coerceIn(0f, 1f))
                    .height(8.dp)
                    .background(color),
            )
        }
    }
}
