package com.finsync.mobile.ui.goals

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.SavingsGoal
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LiquidTokens
import java.math.RoundingMode

@Composable
fun SavingsGoalsScreen(
    goals: List<SavingsGoal>,
    isSaving: Boolean,
    error: String?,
    onCreate: (name: String, currency: String, target: String, startDate: String) -> Unit,
    onOpenAllocation: (SavingsGoal) -> Unit,
    onBack: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var currency by rememberSaveable { mutableStateOf("VND") }
    var target by rememberSaveable { mutableStateOf("") }
    var startDate by rememberSaveable { mutableStateOf("2026-12-03") }

    LiquidPage(
        title = "Savings Goals",
        onBack = onBack,
        backTestTag = "goals-back",
    ) {
        item {
            LiquidCard(modifier = Modifier.fillMaxWidth().testTag("goal-create-card"), foil = true) {
                Text("Create savings goal", style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
                ChromeTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Goal name") },
                    modifier = Modifier.fillMaxWidth().testTag("goal-name-input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("VND", "USD").forEach { code ->
                        FilterChip(
                            selected = currency == code,
                            onClick = { currency = code },
                            label = { Text(code) },
                            modifier = Modifier.testTag("goal-currency-$code"),
                        )
                    }
                }
                ChromeTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text("Target amount") },
                    modifier = Modifier.fillMaxWidth().testTag("goal-target-input"),
                )
                ChromeTextField(
                    value = startDate,
                    onValueChange = { startDate = it },
                    label = { Text("Start date (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth().testTag("goal-start-input"),
                )
                ChromeButton(
                    enabled = !isSaving,
                    onClick = { onCreate(name, currency, target, startDate) },
                    modifier = Modifier.fillMaxWidth().testTag("goal-create-button"),
                ) { Text("Create goal") }
            }
        }
        error?.let { err ->
            item {
                FinanceCard {
                    Text(err, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("goal-error"))
                }
            }
        }
        goals.forEach { goal ->
            item(key = goal.id) {
                val targetDecimal = goal.targetAmount.amount.toBigDecimalOrNull()
                val savedDecimal = goal.savedAmount.amount.toBigDecimalOrNull()
                val progress = if (targetDecimal != null && targetDecimal.signum() > 0 && savedDecimal != null) {
                    savedDecimal.divide(targetDecimal, 4, RoundingMode.DOWN).toFloat().coerceIn(0f, 1f)
                } else 0f
                val pct = (progress * 100).toInt()
                LiquidCard(modifier = Modifier.fillMaxWidth().testTag("goal-card-${goal.id}")) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(goal.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
                        StatusPill("$pct%", positive = pct >= 80, warning = pct in 30..79)
                    }
                    Text(
                        "${goal.savedAmount.currency} ${goal.savedAmount.amount} / ${goal.targetAmount.amount}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidTokens.mutedLight,
                    )
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50))
                            .testTag("goal-progress-${goal.id}"),
                        color = LiquidTokens.violet,
                        trackColor = LiquidTokens.lilacTile,
                    )
                    if (!goal.archived) {
                        MetalOutlineButton(
                            onClick = { onOpenAllocation(goal) },
                            modifier = Modifier.fillMaxWidth().testTag("goal-open-allocation-${goal.id}"),
                        ) {
                            Text("Allocate / release")
                        }
                    }
                }
            }
        }
        item {
            MetalOutlineButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        }
    }
}
