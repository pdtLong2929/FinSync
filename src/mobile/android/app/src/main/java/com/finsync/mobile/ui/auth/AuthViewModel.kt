package com.finsync.mobile.ui.auth

import android.app.Application
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.finsync.mobile.data.auth.SecureTokenStore
import com.finsync.mobile.data.remote.ApiClient
import com.finsync.mobile.data.remote.LoginRequestDto
import com.finsync.mobile.data.remote.RegisterRequestDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException

data class AuthUiState(
    val isAuthenticated: Boolean = false,
    val currentUserId: String? = null,
    val isSubmitting: Boolean = false,
    val error: String? = null,
)

class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val tokenStore = SecureTokenStore(application)
    private val api = ApiClient.api
    private val savedToken = tokenStore.readAccessToken()
    private val mutableUiState = MutableStateFlow(
        AuthUiState(
            isAuthenticated = savedToken != null,
            currentUserId = savedToken?.let(::subjectFromToken),
        ),
    )
    val uiState = mutableUiState.asStateFlow()

    fun authenticate(email: String, password: String, isRegistering: Boolean) {
        if (email.isBlank() || password.isBlank()) {
            mutableUiState.update { it.copy(error = "Enter your email and password.") }
            return
        }
        if (isRegistering && password.length < 12) {
            mutableUiState.update { it.copy(error = "Use a password with at least 12 characters.") }
            return
        }

        viewModelScope.launch {
            mutableUiState.update { it.copy(isSubmitting = true, error = null) }
            try {
                val response = if (isRegistering) {
                    api.register(RegisterRequestDto(email.trim(), password))
                } else {
                    api.login(LoginRequestDto(email.trim(), password))
                }
                tokenStore.saveAccessToken(response.accessToken)
                mutableUiState.update {
                    it.copy(
                        isAuthenticated = true,
                        currentUserId = subjectFromToken(response.accessToken),
                        isSubmitting = false,
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update {
                    it.copy(isSubmitting = false, error = exception.toUserMessage())
                }
            }
        }
    }

    fun signOut() {
        tokenStore.clearAccessToken()
        mutableUiState.update { AuthUiState() }
    }

    private fun Exception.toUserMessage(): String = when (this) {
        is HttpException -> {
            val details = response()?.errorBody()?.string()?.let { body ->
                runCatching {
                    val json = JSONObject(body)
                    json.optString("detail").ifBlank { json.optString("message") }
                }.getOrNull()
            }
            when {
                !details.isNullOrBlank() -> details
                code() == 401 -> "Email or password is incorrect."
                code() == 403 -> "Your account has been locked due to a policy violation."
                code() == 409 -> "An account with this email already exists."
                else -> "The server returned an error (${code()})."
            }
        }
        is IOException -> "Unable to connect to FinSync. Check the server connection and try again."
        else -> message?.takeIf(String::isNotBlank) ?: "Something went wrong. Please try again."
    }

    private fun subjectFromToken(token: String): String? {
        val encodedPayload = token.split('.').getOrNull(1) ?: return null
        val payload = try {
            Base64.decode(
                encodedPayload,
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
            )
        } catch (_: IllegalArgumentException) {
            return null
        }
        val subject = try {
            JSONObject(String(payload, Charsets.UTF_8)).optString("sub")
        } catch (_: JSONException) {
            return null
        }
        return subject.takeIf { it.toLongOrNull() != null }
    }
}
