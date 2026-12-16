package com.finsync.mobile.ui.groups

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LiquidTokens

@Composable
fun InvitationScreen(
    isBusy: Boolean,
    joinMessage: String?,
    joinError: String?,
    onAcceptInvitation: (token: String) -> Unit,
    onBack: () -> Unit,
) {
    var token by rememberSaveable { mutableStateOf("") }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    LiquidPage(
        title = "Join Group",
        onBack = onBack,
        backTestTag = "invitation-back",
    ) {
        item {
            LiquidCard(foil = true) {
                Text(
                    "Enter the invitation token shared by the group Owner.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiquidTokens.mutedLight,
                )
                ChromeTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("Invitation token") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invitation-token-input"),
                )

                val displayError = validationError ?: joinError
                displayError?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("invitation-error"),
                    )
                }

                joinMessage?.let {
                    Text(
                        text = it,
                        color = LiquidTokens.incomeLight,
                        modifier = Modifier.testTag("invitation-success"),
                    )
                }

                ChromeButton(
                    onClick = {
                        val trimmed = token.trim()
                        if (trimmed.isEmpty()) {
                            validationError = "Invitation token is required."
                            return@ChromeButton
                        }
                        validationError = null
                        onAcceptInvitation(trimmed)
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invitation-accept-button"),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text("Join group")
                    }
                }
            }
        }
    }
}
