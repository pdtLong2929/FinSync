package com.finsync.mobile.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.finsync.mobile.domain.model.SavingsGoal

@OptIn(ExperimentalMaterial3Api::class)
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

    Scaffold(topBar = { TopAppBar(title = { Text("Savings Goals") }) }) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth().testTag("goal-create-card")) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(name, { name = it }, label = { Text("Goal name") },
                            modifier = Modifier.fillMaxWidth().testTag("goal-name-input"))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("VND", "USD").forEach {
                                OutlinedButton(
                                    onClick = { currency = it },
                                    modifier = Modifier.testTag("goal-currency-$it"),
                                ) { Text(it) }
                            }
                        }
                        OutlinedTextField(target, { target = it }, label = { Text("Target amount") },
                            modifier = Modifier.fillMaxWidth().testTag("goal-target-input"))
                        OutlinedTextField(startDate, { startDate = it },
                            label = { Text("Start date (YYYY-MM-DD)") },
                            modifier = Modifier.fillMaxWidth().testTag("goal-start-input"))
                        Button(
                            enabled = !isSaving,
                            onClick = { onCreate(name, currency, target, startDate) },
                            modifier = Modifier.fillMaxWidth().testTag("goal-create-button"),
                        ) { Text("Create goal") }
                    }
                }
            }
            error?.let { item { Text(it, modifier = Modifier.testTag("goal-error")) } }
            items(goals, key = { it.id }) { goal ->
                Card(modifier = Modifier.fillMaxWidth().testTag("goal-card-${goal.id}")) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(goal.name, fontWeight = FontWeight.SemiBold)
                        Text("${goal.savedAmount.currency} ${goal.savedAmount.amount} / ${goal.targetAmount.amount}")
                        val target = goal.targetAmount.amount.toBigDecimalOrNull()
                        val saved = goal.savedAmount.amount.toBigDecimalOrNull()
                        val progress = if (target != null && target.signum() > 0 && saved != null)
                            (saved.divide(target, 4, java.math.RoundingMode.DOWN)
                                .toFloat().coerceIn(0f, 1f)) else 0f
                        LinearProgressIndicator(progress = progress,
                            modifier = Modifier.fillMaxWidth().testTag("goal-progress-${goal.id}"))
                        if (!goal.archived) {
                            Button(onClick = { onOpenAllocation(goal) },
                                modifier = Modifier.testTag("goal-open-allocation-${goal.id}")) {
                                Text("Allocate / release")
                            }
                        }
                    }
                }
            }
            item { OutlinedButton(onClick = onBack, modifier = Modifier.testTag("goals-back")) { Text("Back") } }
        }
    }
}
