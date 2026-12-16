package com.finsync.mobile.ui.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.finsync.mobile.R
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.LayoutTokens
import com.finsync.mobile.ui.theme.LiquidTokens
import com.finsync.mobile.ui.theme.Space

@Composable
fun AuthScreen(
    state: AuthUiState,
    onSubmit: (email: String, password: String, isRegistering: Boolean) -> Unit,
) {
    var isRegistering by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .liquidAtmosphere()
            .systemBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = LayoutTokens.maxContentWidth)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.large, vertical = Space.large),
            verticalArrangement = Arrangement.spacedBy(Space.medium),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.small),
                ) {
                    Box(Modifier.size(36.dp).liquidLens(), contentAlignment = Alignment.Center) {
                        Icon(
                            painterResource(R.drawable.ic_brand_monogram),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = LiquidTokens.white,
                        )
                    }
                    Text("FinSync", style = MaterialTheme.typography.titleMedium, color = LiquidTokens.ink)
                }
                StatusPill("SECURE ACCESS")
            }

            Spacer(Modifier.height(Space.small))
            MetalEyebrow(if (isRegistering) "GET STARTED" else "WELCOME")
            Text(
                text = if (isRegistering) "Create your FinSync account" else "Your finances,\nin sync.",
                style = MaterialTheme.typography.headlineLarge,
                color = LiquidTokens.ink,
            )
            Text(
                if (isRegistering) "Create your FinSync account — Your financial data is private to your account."
                else "Sign in to FinSync. Your financial data is private to your account.",
                style = MaterialTheme.typography.bodyMedium,
                color = LiquidTokens.mutedLight,
            )

            LiquidCard(foil = true) {
                ChromeTextField(
                    value = email,
                    onValueChange = { email = it },
                    modifier = Modifier.fillMaxWidth().testTag("auth-email"),
                    label = { Text("Email") },
                    leadingIcon = {
                        Icon(
                            painterResource(R.drawable.ic_mail),
                            contentDescription = null,
                            tint = LiquidTokens.violet,
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                ChromeTextField(
                    value = password,
                    onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth().testTag("auth-password"),
                    label = { Text("Password") },
                    leadingIcon = {
                        Icon(
                            painterResource(R.drawable.ic_lock),
                            contentDescription = null,
                            tint = LiquidTokens.violet,
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                painterResource(R.drawable.ic_visibility),
                                contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                tint = LiquidTokens.mutedLight,
                            )
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
                if (isRegistering) {
                    Text(
                        "Use at least 12 characters.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LiquidTokens.mutedLight,
                    )
                }
                state.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(4.dp))
                ChromeButton(
                    onClick = { onSubmit(email, password, isRegistering) },
                    enabled = !state.isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text(if (isRegistering) "Create account" else "Sign in")
                    }
                }
            }

            MetalOutlineButton(
                onClick = { isRegistering = !isRegistering },
                enabled = !state.isSubmitting,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (isRegistering) "I already have an account" else "Create a new account")
            }
        }
    }
}
