package com.finsync.mobile.ui.profile

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.finsync.mobile.R
import com.finsync.mobile.ui.components.*
import com.finsync.mobile.ui.theme.DockTokens
import com.finsync.mobile.ui.theme.LiquidTokens
import com.finsync.mobile.ui.theme.Space

@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onLoad: () -> Unit,
    onSaveProfile: (displayName: String, phoneNumber: String?, defaultCurrency: String) -> Unit,
    onChangePassword: (current: String, next: String, confirm: String) -> Unit,
    onUploadAvatar: (android.net.Uri) -> Unit = {},
    onClearFeedback: () -> Unit = {},
    onSignOut: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            onUploadAvatar(uri)
        }
    }

    var showEditDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val profile = state.profile
    var selectedCurrency by remember(profile?.defaultCurrency) {
        mutableStateOf(profile?.defaultCurrency ?: "VND")
    }

    LaunchedEffect(state.passwordChanged) {
        if (state.passwordChanged) {
            showPasswordDialog = false
        }
    }

    val avatarBitmap = remember(state.avatarBytes) {
        state.avatarBytes?.let { bytes ->
            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
        }
    }

    LiquidPage(
        title = "Profile & Settings",
        onBack = onBack,
        backTestTag = "profile-back",
        trailing = {
            if (profile != null) {
                IconButton(
                    onClick = { showEditDialog = true },
                    modifier = Modifier.size(44.dp).liquidGlass(CircleShape, 2.dp).testTag("profile-edit-icon"),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit profile", tint = LiquidTokens.violet)
                }
            }
        },
    ) {
        if (state.isLoading && profile == null) {
            item {
                LiquidCard {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = LiquidTokens.violet)
                    Text("Loading your profile...", color = LiquidTokens.mutedLight)
                }
            }
        }

        state.error?.let { err ->
            item {
                FinanceCard {
                    Text(err, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("profile-error"))
                }
            }
        }
        state.successMessage?.let { msg ->
            item {
                FinanceCard(emphasized = true) {
                    Text(msg, color = LiquidTokens.incomeLight, fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("profile-success"))
                }
            }
        }

        if (profile != null) {
            // Identity Hero Card matching UC-ACC-02/S01.png
            item {
                LiquidCard(foil = true) {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(DockTokens.violet, DockTokens.lilac),
                                    ),
                                )
                                .clickable { avatarPicker.launch("image/*") }
                                .testTag("profile-avatar"),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (avatarBitmap != null) {
                                Image(
                                    bitmap = avatarBitmap,
                                    contentDescription = "Profile avatar",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                val initials = (profile.displayName?.takeIf { it.isNotBlank() } ?: profile.email)
                                    .trim()
                                    .take(2)
                                    .uppercase()
                                Text(
                                    initials,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = LiquidTokens.white,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Text(
                            profile.displayName?.takeIf { it.isNotBlank() } ?: "FinSync User",
                            style = MaterialTheme.typography.titleLarge,
                            color = LiquidTokens.ink,
                            modifier = Modifier.testTag("profile-display-name"),
                        )
                        Text(
                            profile.email,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiquidTokens.mutedLight,
                            modifier = Modifier.testTag("profile-email"),
                        )
                        StatusPill("Verified User", accent = false)
                        TextButton(onClick = { avatarPicker.launch("image/*") }) {
                            Text("Change avatar photo", color = LiquidTokens.violet)
                        }
                    }
                }
            }

            // Personal Information
            item { MetalEyebrow("PERSONAL INFORMATION") }
            item {
                LiquidCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Display Name", style = MaterialTheme.typography.labelSmall, color = LiquidTokens.mutedLight)
                        Text(
                            profile.displayName?.takeIf { it.isNotBlank() } ?: "Not set",
                            style = MaterialTheme.typography.titleSmall,
                            color = LiquidTokens.ink,
                        )
                        HorizontalDivider(color = LiquidTokens.lineLight)
                        Text("Phone Number", style = MaterialTheme.typography.labelSmall, color = LiquidTokens.mutedLight)
                        Text(
                            profile.phoneNumber?.takeIf { it.isNotBlank() } ?: "Not set",
                            style = MaterialTheme.typography.titleSmall,
                            color = LiquidTokens.ink,
                        )
                        ChromeButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.fillMaxWidth().testTag("profile-edit-button"),
                        ) {
                            Text("Edit Profile")
                        }
                    }
                }
            }

            // Financial & App Preferences
            item { MetalEyebrow("FINANCIAL & APP PREFERENCES") }
            item {
                LiquidCard {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Default Reporting Currency", fontWeight = FontWeight.SemiBold, color = LiquidTokens.ink)
                            Text("Used for net-worth & summaries", style = MaterialTheme.typography.bodySmall, color = LiquidTokens.mutedLight)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("VND", "USD").forEach { cur ->
                                FilterChip(
                                    selected = selectedCurrency == cur,
                                    onClick = {
                                        selectedCurrency = cur
                                        onSaveProfile(
                                            profile.displayName?.takeIf { it.isNotBlank() } ?: profile.email.substringBefore('@'),
                                            profile.phoneNumber,
                                            cur,
                                        )
                                    },
                                    label = { Text(cur) },
                                    modifier = Modifier.testTag("profile-currency-$cur"),
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = LiquidTokens.lineLight)
                    MetalOutlineButton(
                        onClick = {
                            onClearFeedback()
                            showPasswordDialog = true
                        },
                        modifier = Modifier.fillMaxWidth().testTag("profile-change-password-button"),
                    ) {
                        Text("Change Password")
                    }
                }
            }

            item {
                MetalOutlineButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().testTag("profile-sign-out"),
                ) {
                    Text("Sign Out", color = LiquidTokens.expenseLight)
                }
            }
        } else if (!state.isLoading) {
            item {
                ChromeButton(onClick = onLoad, modifier = Modifier.fillMaxWidth()) {
                    Text("Retry Loading Profile")
                }
            }
        }
    }

    if (showEditDialog && profile != null) {
        var nameInput by remember(profile.id, showEditDialog) {
            mutableStateOf(profile.displayName.orEmpty())
        }
        var phoneInput by remember(profile.id, showEditDialog) {
            mutableStateOf(profile.phoneNumber.orEmpty())
        }
        val dirty = nameInput != profile.displayName.orEmpty() || phoneInput != profile.phoneNumber.orEmpty()
        MetalDialog(
            onDismissRequest = {
                if (dirty) showDiscardDialog = true else showEditDialog = false
            },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Keep your personal information up to date.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LiquidTokens.mutedLight,
                    )
                    ChromeTextField(
                        value = nameInput,
                        onValueChange = { if (it.length <= 50) nameInput = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit-profile-name"),
                    )
                    ChromeTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text("Phone number") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth().testTag("edit-profile-phone"),
                    )
                }
            },
            confirmButton = {
                ChromeButton(
                    enabled = !state.isSaving,
                    onClick = {
                        onSaveProfile(nameInput, phoneInput, selectedCurrency)
                        showEditDialog = false
                    },
                    modifier = Modifier.testTag("edit-profile-save"),
                ) {
                    Text(if (state.isSaving) "Saving..." else "Save Changes")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (dirty) showDiscardDialog = true else showEditDialog = false
                    },
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showDiscardDialog) {
        MetalDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard unsaved profile changes?") },
            text = { Text("Unsaved edits to your name or phone number will be lost.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        showEditDialog = false
                    },
                ) {
                    Text("Discard", color = LiquidTokens.expenseLight)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing") }
            },
        )
    }

    if (showPasswordDialog) {
        var currentPw by remember { mutableStateOf("") }
        var newPw by remember { mutableStateOf("") }
        var confirmPw by remember { mutableStateOf("") }
        val score = listOf(
            newPw.length >= 8,
            newPw.any(Char::isDigit),
            newPw.any(Char::isUpperCase),
        ).count { it }
        val strengthLabel = when (score) {
            3 -> "Strong"
            2 -> "Fair"
            else -> "Weak"
        }

        MetalDialog(
            onDismissRequest = { showPasswordDialog = false },
            title = { Text("Change Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Use a strong password you don't use elsewhere.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LiquidTokens.mutedLight,
                    )
                    ChromeTextField(
                        value = currentPw,
                        onValueChange = { currentPw = it },
                        label = { Text("Current password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("pw-current"),
                    )
                    ChromeTextField(
                        value = newPw,
                        onValueChange = { newPw = it },
                        label = { Text("New password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("pw-new"),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Password strength", style = MaterialTheme.typography.labelSmall, color = LiquidTokens.mutedLight)
                            Text(
                                strengthLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (score == 3) LiquidTokens.violet else LiquidTokens.mutedLight,
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(3) { idx ->
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (idx < score) LiquidTokens.violet else LiquidTokens.lilacTile),
                                )
                            }
                        }
                    }
                    ChromeTextField(
                        value = confirmPw,
                        onValueChange = { confirmPw = it },
                        label = { Text("Confirm password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().testTag("pw-confirm"),
                    )
                    state.passwordError?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("pw-error"))
                    }
                }
            },
            confirmButton = {
                ChromeButton(
                    enabled = !state.isChangingPassword,
                    onClick = { onChangePassword(currentPw, newPw, confirmPw) },
                    modifier = Modifier.testTag("pw-update"),
                ) {
                    Text(if (state.isChangingPassword) "Updating..." else "Update Password")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasswordDialog = false }) { Text("Cancel") }
            },
        )
    }
}
