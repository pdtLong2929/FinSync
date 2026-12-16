package com.finsync.mobile.ui.transactions

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.TransactionType
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LiquidTokens

@Composable
fun BankAlertReviewScreen(
    state: BankAlertUiState,
    onParse: (source: String, text: String) -> Unit,
    onConfirmAsDraft: (BankAlertPrefill) -> Unit,
    onBack: () -> Unit,
) {
    var source by rememberSaveable { mutableStateOf("Vietcombank") }
    var text by rememberSaveable { mutableStateOf("") }

    LiquidPage(
        title = "Bank Alert Review",
        onBack = onBack,
        backTestTag = "bank-alert-back",
    ) {
        item {
            FinanceCard(emphasized = true) {
                Text(
                    "Manual Review Only",
                    fontWeight = FontWeight.SemiBold,
                    color = LiquidTokens.ink,
                )
                Text(
                    "FinSync parses notification text into an unconfirmed draft via regex. " +
                        "No banking credentials are accessed and nothing is recorded until you confirm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LiquidTokens.mutedLight,
                )
            }
        }

        item {
            LiquidCard {
                ChromeTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = { Text("Bank / Wallet Source") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bank-alert-source"),
                )
                ChromeTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Paste notification or SMS text") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("bank-alert-text"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetalOutlineButton(
                        onClick = {
                            text = "SD TK 1029384756 -150,000 VND thanh toan Shopee Ma GD FT261209AB. So du: 15,000,000 VND"
                        },
                    ) {
                        Text("Load Sample")
                    }
                    ChromeButton(
                        enabled = !state.isParsing,
                        onClick = { onParse(source, text) },
                        modifier = Modifier.weight(1f).testTag("bank-alert-parse"),
                    ) {
                        Text(if (state.isParsing) "Parsing..." else "Parse Alert")
                    }
                }
            }
        }

        state.error?.let { err ->
            item {
                FinanceCard {
                    Text(err, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("bank-alert-error"))
                }
            }
        }

        state.result?.let { parsed ->
            item {
                LiquidCard(foil = parsed.accepted) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Regex Extraction Result", fontWeight = FontWeight.Bold, color = LiquidTokens.ink)
                        StatusPill(
                            parsed.reason,
                            positive = parsed.accepted,
                            warning = !parsed.accepted,
                        )
                    }
                    if (parsed.accepted && parsed.amount != null) {
                        Text(
                            "${parsed.direction}: ${parsed.currency ?: "VND"} ${parsed.amount}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LiquidTokens.violet,
                        )
                        parsed.referenceCode?.let {
                            Text("Reference: $it", style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
                        }
                        parsed.suggestedNote?.let {
                            Text("Sanitized summary: $it", style = MaterialTheme.typography.bodySmall, color = LiquidTokens.ink)
                        }
                        ChromeButton(
                            onClick = {
                                val txType = if (parsed.direction == "INCOME") TransactionType.INCOME else TransactionType.EXPENSE
                                onConfirmAsDraft(
                                    BankAlertPrefill(
                                        title = "${parsed.source} alert",
                                        amount = parsed.amount,
                                        note = parsed.suggestedNote.orEmpty(),
                                        type = txType,
                                    ),
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("bank-alert-confirm-draft"),
                        ) {
                            Text("Review & Save Transaction")
                        }
                    } else {
                        Text(
                            "No valid transaction draft extracted (OTP/balance messages are safely ignored).",
                            style = MaterialTheme.typography.bodySmall,
                            color = LiquidTokens.mutedLight,
                        )
                    }
                }
            }
        }
    }
}
