package com.finsync.mobile.ui.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finsync.mobile.R
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LayoutTokens
import com.finsync.mobile.ui.theme.LiquidTokens
import com.finsync.mobile.ui.theme.Space
import com.finsync.mobile.ui.wallets.WalletCard

@OptIn(ExperimentalLayoutApi::class)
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
    onViewProfile: () -> Unit = {},
    onOpenBankAlertParser: () -> Unit = {},
) {
    val hidden = state.amountPrivacy.isHidden
    Box(
        modifier = Modifier
            .fillMaxSize()
            .liquidAtmosphere(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = LayoutTokens.maxContentWidth)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = Space.medium, end = Space.medium, top = Space.medium, bottom = Space.fabClearance),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Brand Bar matching UC-CLI-01_BF_01_Overview.png
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.small),
                ) {
                    Box(Modifier.size(34.dp).liquidLens(), contentAlignment = Alignment.Center) {
                        Icon(
                            painterResource(R.drawable.ic_brand_monogram),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = LiquidTokens.white,
                        )
                    }
                    Column {
                        Text("FinSync", style = MaterialTheme.typography.titleLarge, color = LiquidTokens.ink)
                        Text("Your money at a glance", style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onViewProfile,
                        modifier = Modifier.size(40.dp).liquidGlass(CircleShape, 2.dp),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_person),
                            contentDescription = "Profile",
                            modifier = Modifier.size(18.dp),
                            tint = LiquidTokens.violet,
                        )
                    }
                    IconButton(
                        onClick = onViewNotifications,
                        modifier = Modifier.size(40.dp).liquidGlass(CircleShape, 2.dp),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_mail),
                            contentDescription = "Notifications",
                            modifier = Modifier.size(18.dp),
                            tint = LiquidTokens.violet,
                        )
                    }
                    TextButton(onClick = onSignOut) {
                        Text("Sign out", color = LiquidTokens.violet, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Pearl Foil Hero Card: Net Worth / Balances + Eye Privacy Toggle
            LiquidCard(foil = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Personal net worth", style = MaterialTheme.typography.bodyMedium, color = LiquidTokens.mutedLight)
                        Text("Total balance", style = MaterialTheme.typography.labelSmall, color = LiquidTokens.violet)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleAmountPrivacy,
                            modifier = Modifier
                                .size(44.dp)
                                .liquidGlass(CircleShape, 3.dp)
                                .semantics {
                                    contentDescription = if (hidden) "Show balances" else "Hide balances"
                                },
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_visibility),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = LiquidTokens.violet,
                            )
                        }
                    }
                }

                val balances = state.overview?.balancesByCurrency.orEmpty()
                if (balances.isEmpty() && !state.isLoading && state.overview != null) {
                    Text("No balances to show yet.", style = MaterialTheme.typography.bodyMedium, color = LiquidTokens.mutedLight)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        balances.toSortedMap().forEach { (currency, money) ->
                            CurrencyBalanceRow(currency = currency, money = money, hidden = hidden)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ChromeButton(onClick = onAddWallet, modifier = Modifier.weight(1f)) {
                        Text("Add wallet")
                    }
                    MetalOutlineButton(onClick = onRefresh, modifier = Modifier.weight(1f)) {
                        Text("Refresh")
                    }
                }
            }

            state.error?.let {
                FinanceCard {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (state.isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                    color = LiquidTokens.violet,
                    trackColor = LiquidTokens.lilacTile,
                )
            }

            // This month: Cash flow chart + Side-by-side Income / Spending tiles
            state.overview?.let { overview ->
                Text("This month", style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
                CashFlowChart(overview.income, overview.spending, hidden)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MoneySummaryCard(
                        title = "Income",
                        values = overview.income,
                        hidden = hidden,
                        positive = true,
                        modifier = Modifier.weight(1f),
                    )
                    MoneySummaryCard(
                        title = "Spending",
                        values = overview.spending,
                        hidden = hidden,
                        positive = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Quick navigation tiles matching prototype action cards
            LiquidCard {
                Text("Explore your finances", style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickActionTile("Transactions", R.drawable.ic_transfer, onViewTransactions)
                    QuickActionTile("Transfers", R.drawable.ic_wallet, onViewTransfers)
                    QuickActionTile("Budgets", R.drawable.ic_overview, onViewBudgets)
                    QuickActionTile("Reports", R.drawable.ic_reports, onViewReports)
                    QuickActionTile("Groups", R.drawable.ic_groups, onViewGroups)
                    QuickActionTile("Savings goals", R.drawable.ic_category_gift, onViewGoals)
                    QuickActionTile("Analysis", R.drawable.ic_category_education, onViewAnalysis)
                    QuickActionTile("Bank alert", R.drawable.ic_lock, onOpenBankAlertParser)
                    QuickActionTile("Profile", R.drawable.ic_person, onViewProfile)
                    QuickActionTile("Notifications", R.drawable.ic_mail, onViewNotifications)
                }
            }

            // Wallets section
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Wallets", style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
                TextButton(onClick = onToggleArchived) {
                    Text(
                        if (state.includeArchived) "Hide archived" else "Show archived",
                        color = LiquidTokens.violet,
                    )
                }
            }
            if (state.wallets.isEmpty() && !state.isLoading && state.error == null) {
                LiquidCard {
                    Text("No wallets yet", style = MaterialTheme.typography.titleSmall, color = LiquidTokens.ink)
                    Text(
                        "Create your first wallet to start tracking personal balances.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LiquidTokens.mutedLight,
                    )
                    ChromeButton(onClick = onAddWallet, modifier = Modifier.fillMaxWidth()) {
                        Text("Add your first wallet")
                    }
                }
            } else {
                state.wallets.forEach { wallet ->
                    WalletCard(
                        wallet = wallet,
                        hidden = hidden,
                        onEdit = { onEditWallet(wallet) },
                        onArchive = { onArchiveWallet(wallet) },
                        onRestore = { onRestoreWallet(wallet) },
                    )
                }
                if (state.wallets.isNotEmpty()) {
                    MetalOutlineButton(onClick = onViewAllWallets, modifier = Modifier.fillMaxWidth()) {
                        Text("View all wallets")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    iconRes: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .liquidGlass(RoundedCornerShape(16.dp), 1.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = LiquidTokens.violet,
        )
        Text(label, style = MaterialTheme.typography.labelLarge, color = LiquidTokens.ink)
    }
}

@Composable
private fun CurrencyBalanceRow(currency: String, money: Money, hidden: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            if (hidden) "••••" else money.amount,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = LiquidTokens.ink,
        )
        StatusPill(currency)
    }
}

@Composable
private fun MoneySummaryCard(
    title: String,
    values: List<Money>,
    hidden: Boolean,
    positive: Boolean,
    modifier: Modifier = Modifier,
) {
    LiquidCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (positive) LiquidTokens.cyanTile else LiquidTokens.pinkTile),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (positive) "↓" else "↑",
                    color = if (positive) LiquidTokens.incomeLight else LiquidTokens.expenseLight,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Text(title, style = MaterialTheme.typography.labelLarge, color = LiquidTokens.mutedLight)
        }
        if (values.isEmpty()) {
            Text(
                if (hidden) "••••" else "0",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = LiquidTokens.ink,
            )
        } else {
            values.sortedBy { it.currency }.forEach { money ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(money.currency, style = MaterialTheme.typography.labelSmall, color = LiquidTokens.mutedLight)
                    Text(
                        if (hidden) "••••" else money.amount,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (positive) LiquidTokens.incomeLight else LiquidTokens.expenseLight,
                    )
                }
            }
        }
    }
}

@Composable
private fun CashFlowChart(income: List<Money>, spending: List<Money>, hidden: Boolean) {
    val currencies = (income.map { it.currency } + spending.map { it.currency }).distinct().sorted()
    LiquidCard {
        Text("Income and spending", style = MaterialTheme.typography.titleSmall, color = LiquidTokens.ink)
        if (currencies.isEmpty()) {
            Text("No activity this month.", style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
        } else {
            currencies.forEach { currency ->
                val incomeValue = income.firstOrNull { it.currency == currency }
                val spendingValue = spending.firstOrNull { it.currency == currency }
                val incomeAmount = incomeValue?.amount?.toDoubleOrNull() ?: 0.0
                val spendingAmount = spendingValue?.amount?.toDoubleOrNull() ?: 0.0
                val maximum = maxOf(incomeAmount, spendingAmount).takeIf { it > 0.0 } ?: 1.0
                Text(currency, style = MaterialTheme.typography.labelMedium, color = LiquidTokens.violet)
                if (hidden) {
                    Text("••••", color = LiquidTokens.ink)
                } else {
                    ChartBar(
                        label = "Income",
                        amountText = incomeValue?.amount ?: "0",
                        amount = incomeAmount,
                        maximum = maximum,
                        brush = Brush.horizontalGradient(listOf(LiquidTokens.chartAqua, LiquidTokens.incomeLight)),
                    )
                    ChartBar(
                        label = "Spending",
                        amountText = spendingValue?.amount ?: "0",
                        amount = spendingAmount,
                        maximum = maximum,
                        brush = Brush.horizontalGradient(listOf(LiquidTokens.violet, LiquidTokens.chartRose)),
                    )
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
    brush: Brush,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$label: $amountText", style = MaterialTheme.typography.bodySmall, color = LiquidTokens.ink)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(LiquidTokens.lilacTile),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((amount / maximum).toFloat().coerceIn(0f, 1f))
                    .height(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(brush),
            )
        }
    }
}
