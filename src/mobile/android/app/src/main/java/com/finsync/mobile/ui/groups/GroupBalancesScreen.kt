package com.finsync.mobile.ui.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.GroupBalances
import com.finsync.mobile.domain.model.Settlement
import com.finsync.mobile.domain.model.FundEntry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupBalancesScreen(
    balances: GroupBalances?,
    settlements: List<Settlement>,
    fundEntries: List<FundEntry>,
    error: String?,
    onOpenSettlement: (payerId: String, receiverId: String, amount: String) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Balances & Settlements") },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("balances-back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
        )
    }) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text("Payments happen outside FinSync. Record only payments already completed.",
                    modifier = Modifier.testTag("outside-payment-disclaimer"))
            }
            error?.let { item { Text(it, modifier = Modifier.testTag("balances-error")) } }
            balances?.let { value ->
                item { Text("Member balances", fontWeight = FontWeight.SemiBold) }
                items(value.members) { member ->
                    Card(modifier = Modifier.fillMaxWidth().testTag("member-balance-${member.memberId}")) {
                        Column(Modifier.padding(12.dp)) {
                            Text(member.displayName)
                            Text("${member.netBalance.currency} ${member.netBalance.amount}")
                        }
                    }
                }
                item { Text("Suggested settlements", fontWeight = FontWeight.SemiBold) }
                items(value.suggestions) { suggestion ->
                    Card(modifier = Modifier.fillMaxWidth().testTag("debt-suggestion-${suggestion.payerMemberId}-${suggestion.receiverMemberId}")) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Payer ${suggestion.payerMemberId} → receiver ${suggestion.receiverMemberId}")
                            Text("${suggestion.amount.currency} ${suggestion.amount.amount}")
                            Button(onClick = {
                                onOpenSettlement(suggestion.payerMemberId,
                                    suggestion.receiverMemberId, suggestion.amount.amount)
                            }, modifier = Modifier.testTag("record-suggested-settlement")) {
                                Text("Record external payment")
                            }
                        }
                    }
                }
            }
            item { Text("Settlement history", fontWeight = FontWeight.SemiBold) }
            items(settlements) { settlement ->
                Card(modifier = Modifier.fillMaxWidth().testTag("settlement-${settlement.id}")) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${settlement.payerDisplayName} paid ${settlement.receiverDisplayName}")
                        Text("${settlement.amount.currency} ${settlement.amount.amount}")
                        Text(settlement.status)
                    }
                }
            }
            item { Text("Shared-fund history", fontWeight = FontWeight.SemiBold) }
            items(fundEntries) { entry ->
                Card(modifier = Modifier.fillMaxWidth().testTag("fund-entry-${entry.id}")) {
                    Column(Modifier.padding(12.dp)) {
                        Text(entry.type)
                        Text("${entry.amount.currency} ${entry.amount.amount}")
                        Text(entry.memberDisplayName ?: "Group expense")
                    }
                }
            }
        }
    }
}
