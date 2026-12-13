package com.finsync.mobile.ui.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finsync.mobile.data.repository.BudgetRepository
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

data class BudgetStatusItem(
    val id: Long,
    val categoryId: Long,
    val categoryName: String,
    val currency: String,
    val periodType: String,       // WEEKLY or MONTHLY
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val limitAmount: BigDecimal,
    val spentAmount: BigDecimal,
    val percentage: Double,       // can exceed 100.0
)

data class BudgetUiState(
    val budgets: List<BudgetStatusItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    /** Transactions shown in the drill-down panel for a selected budget. */
    val drillDownTransactions: List<Transaction>? = null,
    val isDrillDownLoading: Boolean = false,
    val drillDownError: String? = null,
)

class BudgetViewModel(
    private val repository: BudgetRepository = BudgetRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(BudgetUiState())
    val uiState = _uiState.asStateFlow()

    fun loadBudgets(currency: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val items = repository.getBudgetsWithStatus(currency)
                _uiState.update { it.copy(isLoading = false, budgets = items) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.toUserMessage()) }
            }
        }
    }

    fun createBudget(
        categoryId: Long,
        currency: String,
        periodType: String,
        periodStart: LocalDate,
        limitAmount: BigDecimal,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                repository.createBudget(categoryId, currency, periodType, periodStart, limitAmount)
                loadBudgets(currency)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.toUserMessage()) }
            }
        }
    }

    fun updateBudgetLimit(id: Long, newLimit: BigDecimal, currency: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                repository.updateBudget(id, newLimit)
                loadBudgets(currency)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.toUserMessage()) }
            }
        }
    }

    fun deleteBudget(id: Long, currency: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                repository.deleteBudget(id)
                loadBudgets(currency)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.toUserMessage()) }
            }
        }
    }

    fun loadDrillDown(budgetId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDrillDownLoading = true, drillDownError = null) }
            try {
                val transactions = repository.getBudgetTransactions(budgetId)
                _uiState.update { it.copy(isDrillDownLoading = false, drillDownTransactions = transactions) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isDrillDownLoading = false, drillDownError = e.toUserMessage()) }
            }
        }
    }

    fun clearDrillDown() {
        _uiState.update { it.copy(drillDownTransactions = null, drillDownError = null) }
    }

    fun clearForSignOut() {
        _uiState.value = BudgetUiState()
    }

    private fun Exception.toUserMessage(): String = when (this) {
        is HttpException -> "The server returned an error (${code()})."
        is IOException -> "Unable to connect to FinSync. Check the server connection and try again."
        else -> message?.takeIf(String::isNotBlank) ?: "Something went wrong. Please try again."
    }
}
