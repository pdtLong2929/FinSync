package com.finsync.mobile.ui.profile

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finsync.mobile.data.remote.ApiClient
import com.finsync.mobile.data.remote.ChangePasswordRequestDto
import com.finsync.mobile.data.remote.FinSyncApi
import com.finsync.mobile.data.remote.UpdateProfileRequestDto
import com.finsync.mobile.data.remote.UserProfileDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException

data class ProfileUiState(
    val profile: UserProfileDto? = null,
    val avatarBytes: ByteArray? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isChangingPassword: Boolean = false,
    val successMessage: String? = null,
    val error: String? = null,
    val passwordError: String? = null,
    val passwordChanged: Boolean = false,
)

class ProfileViewModel(
    private val api: FinSyncApi = ApiClient.api,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState = _uiState.asStateFlow()

    fun loadProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val profile = api.getMyProfile()
                val avatar = if (profile.hasAvatar) {
                    runCatching { api.downloadMyAvatar().bytes() }.getOrNull()
                } else {
                    null
                }
                _uiState.update {
                    it.copy(profile = profile, avatarBytes = avatar, isLoading = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.toMessage()) }
            }
        }
    }

    fun updateProfile(displayName: String, phoneNumber: String?, defaultCurrency: String) {
        val trimmed = displayName.trim()
        if (trimmed.isEmpty() || trimmed.length > 50) {
            _uiState.update { it.copy(error = "Display name must be between 1 and 50 characters.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null, successMessage = null) }
            try {
                val updated = api.updateMyProfile(
                    UpdateProfileRequestDto(
                        displayName = trimmed,
                        phoneNumber = phoneNumber?.trim()?.takeIf { it.isNotEmpty() },
                        defaultCurrency = defaultCurrency,
                    ),
                )
                _uiState.update {
                    it.copy(
                        profile = updated,
                        isSaving = false,
                        successMessage = "Profile updated successfully.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, error = e.toMessage()) }
            }
        }
    }

    fun uploadAvatar(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null, successMessage = null) }
            try {
                val (bytes, name, mime) = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    val mimeType = resolver.getType(uri) ?: "image/jpeg"
                    val fileName = resolver.query(uri, null, null, null, null)?.use { cursor ->
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
                    } ?: "avatar.jpg"
                    val raw = resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IOException("Unable to read selected image.")
                    Triple(raw, fileName, mimeType)
                }
                if (bytes.size > 5L * 1024 * 1024) {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            error = "File size exceeds 5MB limit. Please choose a smaller JPEG or PNG image.",
                        )
                    }
                    return@launch
                }
                val mediaType = MediaType.parse(mime)
                val body = RequestBody.create(mediaType, bytes)
                val part = MultipartBody.Part.createFormData("file", name, body)
                val updated = api.uploadMyAvatar(part)
                _uiState.update {
                    it.copy(
                        profile = updated,
                        avatarBytes = bytes,
                        isSaving = false,
                        successMessage = "Avatar updated successfully.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, error = e.toMessage()) }
            }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        if (currentPassword.isBlank()) {
            _uiState.update { it.copy(passwordError = "Enter your current password.") }
            return
        }
        if (newPassword.length < 8
            || !newPassword.any(Char::isDigit)
            || !newPassword.any(Char::isUpperCase)
        ) {
            _uiState.update {
                it.copy(passwordError = "Use >= 8 chars with at least 1 digit and 1 uppercase letter.")
            }
            return
        }
        if (newPassword != confirmPassword) {
            _uiState.update { it.copy(passwordError = "New passwords do not match.") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isChangingPassword = true,
                    passwordError = null,
                    passwordChanged = false,
                    successMessage = null,
                )
            }
            try {
                api.changeMyPassword(ChangePasswordRequestDto(currentPassword, newPassword))
                _uiState.update {
                    it.copy(
                        isChangingPassword = false,
                        passwordChanged = true,
                        successMessage = "Password updated successfully.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isChangingPassword = false, passwordError = e.toMessage()) }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(error = null, passwordError = null, successMessage = null, passwordChanged = false) }
    }

    fun clearForSignOut() {
        _uiState.value = ProfileUiState()
    }

    private fun Exception.toMessage(): String = when (this) {
        is HttpException -> {
            val detail = response()?.errorBody()?.string()?.let { body ->
                runCatching {
                    val json = JSONObject(body)
                    json.optString("message").ifBlank { json.optString("detail") }
                }.getOrNull()
            }
            detail?.takeIf(String::isNotBlank) ?: "The server returned an error (${code()})."
        }
        is IOException -> "Unable to connect to FinSync."
        else -> message?.takeIf(String::isNotBlank) ?: "Something went wrong."
    }
}
