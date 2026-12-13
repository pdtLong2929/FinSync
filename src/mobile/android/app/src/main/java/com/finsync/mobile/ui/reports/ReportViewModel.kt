package com.finsync.mobile.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finsync.mobile.data.repository.ReportRepository
import com.finsync.mobile.domain.model.Transaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

data class CategoryReportItem(
    val categoryId: Long,
    val categoryName: String,
    val total: BigDecimal,
    val currency: String,
)

data class TrendItem(
    val month: YearMonth,
    val income: BigDecimal,
    val expense: BigDecimal,
)

sealed class ReportUiState {
    object Idle : ReportUiState()
    object Loading : ReportUiState()
    data class CategoryReport(val items: List<CategoryReportItem>) : ReportUiState()
    data class CompareReport(
        val current: BigDecimal,
        val previous: BigDecimal,
        val growthPercent: Double?,   // null means previous was 0 → display "N/A"
    ) : ReportUiState()
    data class TrendReport(val items: List<TrendItem>) : ReportUiState()
    data class Error(val message: String) : ReportUiState()
}

data class DrillDownState(
    val categoryId: Long? = null,
    val transactions: List<Transaction> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)

data class ReportScreenState(
    val reportState: ReportUiState = ReportUiState.Idle,
    /** Last successfully loaded result – retained on invalid-range attempts. */
    val lastValidState: ReportUiState = ReportUiState.Idle,
    val dateRangeError: String? = null,
    val drillDown: DrillDownState = DrillDownState(),
)

class ReportViewModel(
    private val repository: ReportRepository = ReportRepository(),
) : ViewModel() {

    private val _state = MutableStateFlow(ReportScreenState())
    val state = _state.asStateFlow()

    fun loadCategoryReport(currency: String, from: LocalDate, to: LocalDate) {
        if (from.isAfter(to)) {
            _state.update { it.copy(dateRangeError = "Start date must be before end date") }
            return
        }
        _state.update { it.copy(dateRangeError = null, reportState = ReportUiState.Loading) }
        viewModelScope.launch {
            try {
                val items = repository.getCategoryReport(currency, from, to)
                val result = ReportUiState.CategoryReport(items)
                _state.update { it.copy(reportState = result, lastValidState = result) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = ReportUiState.Error(e.toUserMessage())
                _state.update { it.copy(reportState = err) }
            }
        }
    }

    fun loadCompareReport(currency: String, from: LocalDate, to: LocalDate) {
        if (from.isAfter(to)) {
            _state.update { it.copy(dateRangeError = "Start date must be before end date") }
            return
        }
        _state.update { it.copy(dateRangeError = null, reportState = ReportUiState.Loading) }
        viewModelScope.launch {
            try {
                val (current, previous, growth) = repository.getCompareReport(currency, from, to)
                val result = ReportUiState.CompareReport(current, previous, growth)
                _state.update { it.copy(reportState = result, lastValidState = result) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = ReportUiState.Error(e.toUserMessage())
                _state.update { it.copy(reportState = err) }
            }
        }
    }

    fun loadTrendReport(currency: String, from: LocalDate, to: LocalDate) {
        if (from.isAfter(to)) {
            _state.update { it.copy(dateRangeError = "Start date must be before end date") }
            return
        }
        _state.update { it.copy(dateRangeError = null, reportState = ReportUiState.Loading) }
        viewModelScope.launch {
            try {
                val items = repository.getTrendReport(currency, from, to)
                val result = ReportUiState.TrendReport(items)
                _state.update { it.copy(reportState = result, lastValidState = result) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val err = ReportUiState.Error(e.toUserMessage())
                _state.update { it.copy(reportState = err) }
            }
        }
    }

    fun loadDrillDown(categoryId: Long, currency: String, from: LocalDate, to: LocalDate) {
        _state.update { it.copy(drillDown = DrillDownState(categoryId = categoryId, isLoading = true)) }
        viewModelScope.launch {
            try {
                val transactions = repository.getDrillDown(currency, from, to, categoryId)
                _state.update { it.copy(drillDown = DrillDownState(categoryId = categoryId, transactions = transactions)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(drillDown = DrillDownState(categoryId = categoryId, error = e.toUserMessage())) }
            }
        }
    }

    fun clearDrillDown() {
        _state.update { it.copy(drillDown = DrillDownState()) }
    }

    fun clearDateRangeError() {
        _state.update { it.copy(dateRangeError = null) }
    }

    fun clearForSignOut() {
        _state.value = ReportScreenState()
    }

    private fun Exception.toUserMessage(): String = when (this) {
        is HttpException -> "The server returned an error (${code()})."
        is IOException -> "Unable to connect to FinSync. Check the server connection and try again."
        else -> message?.takeIf(String::isNotBlank) ?: "Something went wrong. Please try again."
    }
}
