package com.finsync.auth

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.finsync.groups.objects
import com.finsync.ui.components.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

internal enum class AccountTool(val title: String) {
    Inbox("Notifications"), Rates("Currency converter"), Sessions("Signed-in devices"), Password("Change password")
}

@Composable
internal fun PasswordForm(account: HttpAuthRepository, reset: Boolean) {
    var proof by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val access = rememberLocalBackendAccess {
        busy = true
        scope.launch {
            try {
                if (reset) account.resetPassword(proof, password)
                else account.accountRequest("POST", "auth/password/change",
                    JSONObject().put("currentPassword", proof).put("newPassword", password))
                proof = ""
                password = ""
                confirmation = ""
                result = if (reset) "Password reset. Sign in with your new password." else "Password changed."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: AccountApiException) {
                result = when (failure.reason) {
                    AuthFailure.Offline -> "Check your network connection."
                    AuthFailure.RateLimited -> "Too many attempts. Try again later."
                    else -> if (reset) "Check the token and new password, or request another token."
                            else "Check your current password and choose a different new password."
                }
            } finally { busy = false }
        }
    }
    FinanceCard {
        SecretInput(if (reset) "Reset token" else "Current password", proof, !busy) { proof = it; result = null }
        SecretInput("New password", password, !busy) { password = it; result = null }
        SecretInput("Confirm new password", confirmation, !busy) { confirmation = it; result = null }
        val valid = password.length >= 8 && password.toByteArray().size <= 72
        if (!valid) Text("Use at least 8 characters and at most 72 UTF-8 bytes.")
        if (confirmation.isNotEmpty() && confirmation != password) Text("Passwords do not match.")
        if (access.denied) TextButton(onClick = access.openSettings) { Text("Allow local network access") }
        result?.let { Text(it) }
        MetalButton(onClick = access.submit, enabled = !busy && proof.isNotBlank() && valid && password == confirmation) {
            Text(if (busy) "Saving…" else "Save new password")
        }
    }
}

@Composable
private fun SecretInput(label: String, value: String, enabled: Boolean, update: (String) -> Unit) {
    ChromeTextField(value, update, label = { Text(label) }, singleLine = true, enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = PasswordVisualTransformation())
}

@Composable
internal fun AccountToolPage(account: HttpAuthRepository, tool: AccountTool, back: () -> Unit, expired: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var rows by remember { mutableStateOf(emptyList<JSONObject>()) }
    var page by remember { mutableIntStateOf(0) }
    var pages by remember { mutableIntStateOf(0) }
    var unread by remember { mutableIntStateOf(0) }
    var amount by remember { mutableStateOf("") }
    var fromUsd by remember { mutableStateOf(true) }
    var conversion by remember { mutableStateOf<String?>(null) }
    val from = if (fromUsd) "USD" else "VND"
    val to = if (fromUsd) "VND" else "USD"
    fun runRequest(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try { action() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: AccountApiException) {
                if (failure.reason == AuthFailure.SessionExpired || failure.reason == AuthFailure.AccountLocked) expired()
                else error = "Request failed. Check the details and try again."
            } catch (_: Exception) { error = "Could not read the response. Try again." }
            finally { busy = false }
        }
    }
    suspend fun load(index: Int) {
        if (tool == AccountTool.Inbox) {
            val data = account.accountRequest("GET", "notifications?page=$index&size=20")
            rows = data.getJSONArray("content").objects()
            page = data.getInt("page")
            pages = data.getInt("totalPages")
            unread = data.getInt("unreadCount")
        } else {
            rows = account.accountRequest("GET", "auth/sessions").getJSONArray("items").objects()
        }
    }
    val inbox = tool == AccountTool.Inbox
    LaunchedEffect(tool) { if (inbox || tool == AccountTool.Sessions) runRequest { load(0) } }
    FeaturePage(tool.title, back) {
        item { ErrorText(error) }
        when (tool) {
            AccountTool.Password -> item { PasswordForm(account, reset = false) }
            AccountTool.Rates -> item { FinanceCard {
                Text("Reference rates only. This does not transfer money.")
                TextButton(enabled = !busy, onClick = { fromUsd = !fromUsd; conversion = null; amount = "" }) {
                    Text("$from → $to · Swap")
                }
                ChromeTextField(amount, { amount = it.take(18); conversion = null }, label = { Text("Amount in $from") },
                    singleLine = true, enabled = !busy, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                val value = amount.replace(',', '.').toBigDecimalOrNull()
                val valid = amount.matches(Regex("[0-9]+([.,][0-9]{1,2})?")) && value != null &&
                    value.signum() > 0 && (fromUsd || value.stripTrailingZeros().scale() <= 0)
                MetalButton(enabled = valid && !busy, onClick = { runRequest {
                    conversion = null
                    val data = account.accountRequest("GET", "exchange-rates/convert?from=$from&to=$to&amount=$value")
                    conversion = "${data.getString("convertedAmount")} $to · Rate ${data.getString("appliedRate")}"
                } }) { Text("Convert") }
                conversion?.let { Text(it) }
            } }
            else -> {
                item {
                    TextButton(enabled = !busy, onClick = { runRequest { load(0) } }) { Text("Refresh") }
                    if (inbox) TextButton(enabled = !busy && unread > 0, onClick = { runRequest {
                        account.accountRequest("POST", "notifications/read-all")
                        load(page)
                    } }) { Text("Mark all as read ($unread unread)") }
                    if (rows.isEmpty() && !busy && error == null) Text(if (inbox) "No notifications" else "No active sessions")
                }
                rows.forEach { row ->
                    val id = UUID.fromString(row.getString("id"))
                    item(key = id.toString()) { FinanceCard {
                        if (inbox) {
                            Text(row.getString("title"))
                            Text(row.getString("body"))
                            Text(row.getString("createdAt"))
                            if (!row.getBoolean("read")) TextButton(enabled = !busy, onClick = { runRequest {
                                account.accountRequest("POST", "notifications/$id/read")
                                load(page)
                            } }) { Text("Mark as read") }
                        } else {
                            Text(if (row.isNull("deviceLabel")) row.getString("clientType") else row.getString("deviceLabel"))
                            if (row.getBoolean("current")) Text("This device")
                            else TextButton(enabled = !busy, onClick = { runRequest {
                                account.accountRequest("DELETE", "auth/sessions/$id")
                                load(0)
                            } }) { Text("Sign out this device") }
                        }
                    } }
                }
                if (inbox && pages > 1) item {
                    TextButton(enabled = !busy && page > 0, onClick = { runRequest { load(page - 1) } }) { Text("Previous") }
                    TextButton(enabled = !busy && page + 1 < pages, onClick = { runRequest { load(page + 1) } }) { Text("Next") }
                }
            }
        }
    }
}
