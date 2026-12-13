package com.finsync.mobile.ui.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettlementScreen(
    currency: String,
    payerMemberId: String?,
    receiverMemberId: String?,
    initialAmount: String,
    isSaving: Boolean,
    error: String?,
    onConfirm: (Long, Long, String, String, String?) -> Unit,
    onCancel: () -> Unit,
) {
    var amount by rememberSaveable(initialAmount) { mutableStateOf(initialAmount) }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var note by rememberSaveable { mutableStateOf("") }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Confirm External Settlement") },
            navigationIcon = {
                IconButton(onClick = onCancel, modifier = Modifier.testTag("settlement-back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
        )
    }) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("FinSync does not move money. Confirm only after the payment was completed outside FinSync.",
                modifier = Modifier.testTag("settlement-disclaimer"))
            OutlinedTextField(amount, { amount = it }, label = { Text("Amount ($currency)") },
                modifier = Modifier.fillMaxWidth().testTag("settlement-amount-input"))
            OutlinedTextField(date, { date = it }, label = { Text("Payment date (YYYY-MM-DD)") },
                modifier = Modifier.fillMaxWidth().testTag("settlement-date-input"))
            OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") },
                modifier = Modifier.fillMaxWidth().testTag("settlement-note-input"))
            error?.let { Text(it, modifier = Modifier.testTag("settlement-error")) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = !isSaving && payerMemberId != null && receiverMemberId != null,
                    onClick = {
                        onConfirm(payerMemberId!!.toLong(), receiverMemberId!!.toLong(),
                            amount, date, note.trim().ifEmpty { null })
                    },
                    modifier = Modifier.weight(1f).testTag("settlement-confirm-button"),
                ) { Text("Confirm Payment") }
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).testTag("settlement-cancel-button")) {
                    Text("Cancel")
                }
            }
        }
    }
}
