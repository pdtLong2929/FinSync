package com.finsync.mobile.ui.groups

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.finsync.mobile.domain.model.FundEntry
import com.finsync.mobile.domain.model.GroupBalances
import com.finsync.mobile.domain.model.Settlement
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LiquidTokens

@Composable
fun GroupBalancesScreen(
    balances: GroupBalances?,
    settlements: List<Settlement>,
    fundEntries: List<FundEntry>,
    error: String?,
    onOpenSettlement: (payerId: String, receiverId: String, amount: String) -> Unit,
    reminderMessage: String? = null,
    onSendReminder: (payerId: String, receiverId: String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
) {
    LiquidPage(
        title = "Balances & Settlements",
        onBack = onBack,
        backTestTag = "balances-back",
    ) {
        item {
            FinanceCard(emphasized = true) {
                Text(
                    "Payments happen outside FinSync. Record only payments already completed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LiquidTokens.mutedLight,
                    modifier = Modifier.testTag("outside-payment-disclaimer"),
                )
            }
        }
        reminderMessage?.let { msg ->
            item {
                FinanceCard(emphasized = true) {
                    Text(
                        msg,
                        color = LiquidTokens.incomeLight,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("balances-reminder-message"),
                    )
                }
            }
        }
        error?.let { err ->
            item {
                FinanceCard {
                    Text(err, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("balances-error"))
                }
            }
        }
        balances?.let { value ->
            item { Text("Member balances", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink) }
            value.members.forEach { member ->
                item(key = "member-bal-${member.memberId}") {
                    LiquidCard(modifier = Modifier.fillMaxWidth().testTag("member-balance-${member.memberId}")) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(member.displayName, fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                            Text("${member.netBalance.currency} ${member.netBalance.amount}", fontWeight = FontWeight.Bold, color = LiquidTokens.violet)
                        }
                    }
                }
            }
            item { Text("Suggested settlements", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink) }
            value.suggestions.forEach { suggestion ->
                item(key = "suggestion-${suggestion.payerMemberId}-${suggestion.receiverMemberId}") {
                    LiquidCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("debt-suggestion-${suggestion.payerMemberId}-${suggestion.receiverMemberId}"),
                    ) {
                        Text(
                            "Payer ${suggestion.payerMemberId} → receiver ${suggestion.receiverMemberId}",
                            fontWeight = FontWeight.SemiBold,
                            color = LiquidTokens.ink,
                        )
                        Text("${suggestion.amount.currency} ${suggestion.amount.amount}", color = LiquidTokens.violet, fontWeight = FontWeight.Bold)
                        ChromeButton(
                            onClick = {
                                onOpenSettlement(
                                    suggestion.payerMemberId,
                                    suggestion.receiverMemberId,
                                    suggestion.amount.amount,
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("record-suggested-settlement"),
                        ) {
                            Text("Record external payment")
                        }
                        OutlinedButton(
                            onClick = {
                                onSendReminder(
                                    suggestion.payerMemberId,
                                    suggestion.receiverMemberId,
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("send-debt-reminder-${suggestion.payerMemberId}-${suggestion.receiverMemberId}"),
                        ) {
                            Text("Send reminder")
                        }
                    }
                }
            }
        }
        item { Text("Settlement history", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink) }
        settlements.forEach { settlement ->
            item(key = "settlement-${settlement.id}") {
                LiquidCard(modifier = Modifier.fillMaxWidth().testTag("settlement-${settlement.id}")) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${settlement.payerDisplayName} paid ${settlement.receiverDisplayName}", fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                        StatusPill(settlement.status, positive = settlement.status == "CONFIRMED")
                    }
                    Text("${settlement.amount.currency} ${settlement.amount.amount}", color = LiquidTokens.mutedLight)
                }
            }
        }
        item { Text("Shared-fund history", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink) }
        fundEntries.forEach { entry ->
            item(key = "fund-${entry.id}") {
                LiquidCard(modifier = Modifier.fillMaxWidth().testTag("fund-entry-${entry.id}")) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(entry.type, fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                        Text("${entry.amount.currency} ${entry.amount.amount}", fontWeight = FontWeight.Bold, color = LiquidTokens.violet)
                    }
                    Text(entry.memberDisplayName ?: "Group expense", style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
                }
            }
        }
    }
}
