package com.finsync.mobile.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finsync.mobile.data.remote.ApiClient
import com.finsync.mobile.data.remote.BankAlertParseRequestDto
import com.finsync.mobile.data.remote.BankAlertParseResponseDto
import com.finsync.mobile.data.remote.FinSyncApi
import com.finsync.mobile.domain.model.TransactionType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

data class BankAlertPrefill(
    val title: String,
    val amount: String,
    val note: String,
    val type: TransactionType,
)

data class BankAlertUiState(
    val isParsing: Boolean = false,
    val result: BankAlertParseResponseDto? = null,
    val error: String? = null,
)

class BankAlertViewModel(
    private val api: FinSyncApi = ApiClient.api,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BankAlertUiState())
    val uiState = _uiState.asStateFlow()

    fun parse(source: String, text: String) {
        if (text.isBlank()) {
            _uiState.update { it.copy(error = "Paste or enter a bank alert message.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isParsing = true, error = null) }
            try {
                val res = api.parseBankAlert(
                    BankAlertParseRequestDto(
                        source = source.trim().ifEmpty { "BankAlert" },
                        text = text.trim(),
                    ),
                )
                _uiState.update { it.copy(isParsing = false, result = res) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isParsing = false,
                        error = when (e) {
                            is HttpException -> "Parser service returned ${e.code()}."
                            is IOException -> "Unable to reach FinSync server."
                            else -> e.message ?: "Unable to parse message."
                        },
                    )
                }
            }
        }
    }

    fun clear() {
        _uiState.value = BankAlertUiState()
    }
}
