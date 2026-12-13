package com.finsync.mobile.ui.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finsync.mobile.data.remote.AnalysisApplicationDto
import com.finsync.mobile.data.remote.AnalysisApplicationSelectionDto
import com.finsync.mobile.data.remote.AnalysisDto
import com.finsync.mobile.data.remote.AnalysisSuggestionDto
import com.finsync.mobile.data.remote.MoneyDto
import com.finsync.mobile.data.repository.AnalysisRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.util.UUID

data class AnalysisUiState(
    val current: AnalysisDto? = null,
    val history: List<AnalysisDto> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val applicationMessage: String? = null,
)

class AnalysisViewModel(
    private val repository: AnalysisRepository = AnalysisRepository(),
) : ViewModel() {
    private val _state = MutableStateFlow(AnalysisUiState())
    val state = _state.asStateFlow()
    private var pendingApplicationFingerprint: String? = null
    private var pendingApplicationKey: String? = null

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, applicationMessage = null) }
            try {
                val history = repository.history().items
                val current = try {
                    repository.current()
                } catch (error: HttpException) {
                    if (error.code() == 404) null else throw error
                }
                _state.update { it.copy(current = current, history = history, isLoading = false) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update { it.copy(isLoading = false, error = error.toUserMessage()) }
            }
        }
    }

    fun generate(currency: String) {
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null, applicationMessage = null) }
            try {
                val generated = repository.generate(currency)
                _state.update {
                    it.copy(current = generated, isSaving = false, error = null)
                }
                val history = repository.history().items
                _state.update { it.copy(history = history) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update { it.copy(isSaving = false, error = error.toUserMessage()) }
            }
        }
    }

    fun apply(suggestions: List<AnalysisSuggestionDto>, confirmedOverIncome: Boolean) {
        val analysis = _state.value.current ?: return
        if (suggestions.isEmpty()) {
            _state.update { it.copy(error = "Select at least one budget suggestion.") }
            return
        }
        val fingerprint = buildString {
            append(analysis.id).append(':').append(analysis.generationNumber).append(':')
            suggestions.sortedBy { it.categoryId }.forEach {
                append(it.categoryId).append('=').append(it.suggestedLimit.amount).append(';')
            }
            append(confirmedOverIncome)
        }
        val requestId = if (pendingApplicationFingerprint == fingerprint) {
            pendingApplicationKey ?: UUID.randomUUID().toString()
        } else {
            UUID.randomUUID().toString().also {
                pendingApplicationFingerprint = fingerprint
                pendingApplicationKey = it
            }
        }
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null, applicationMessage = null) }
            try {
                val request = AnalysisApplicationDto(
                    generationNumber = analysis.generationNumber,
                    selectedSuggestions = suggestions.map {
                        AnalysisApplicationSelectionDto(
                            it.categoryId,
                            MoneyDto(it.suggestedLimit.amount, it.currency),
                        )
                    },
                    confirmed = true,
                    confirmedOverIncome = confirmedOverIncome,
                )
                repository.apply(analysis, requestId, request)
                pendingApplicationFingerprint = null
                pendingApplicationKey = null
                _state.update {
                    it.copy(isSaving = false, applicationMessage = "Selected budgets were applied.")
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update { it.copy(isSaving = false, error = error.toUserMessage()) }
            }
        }
    }

    fun clearForSignOut() {
        _state.value = AnalysisUiState()
        pendingApplicationFingerprint = null
        pendingApplicationKey = null
    }

    private fun Exception.toUserMessage(): String = when (this) {
        is HttpException -> when (code()) {
            422 -> "There is not enough eligible data to generate an analysis."
            409 -> "The analysis or financial data changed. Refresh and review the suggestions again."
            else -> "The server returned an error (${code()})."
        }
        is IOException -> "Unable to connect to FinSync. Check the server connection and try again."
        else -> message?.takeIf(String::isNotBlank) ?: "Something went wrong. Please try again."
    }
}
