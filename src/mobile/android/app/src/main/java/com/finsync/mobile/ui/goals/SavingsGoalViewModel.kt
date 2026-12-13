package com.finsync.mobile.ui.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finsync.mobile.data.repository.SavingsGoalRepository
import com.finsync.mobile.domain.model.SavingsGoal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class SavingsGoalUiState(
    val goals: List<SavingsGoal> = emptyList(),
    val selectedGoal: SavingsGoal? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
)

class SavingsGoalViewModel(
    private val repository: SavingsGoalRepository = SavingsGoalRepository(),
) : ViewModel() {
    private val _state = MutableStateFlow(SavingsGoalUiState())
    val state = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val goals = repository.list()
                _state.update { it.copy(isLoading = false, goals = goals) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _state.update { it.copy(isLoading = false, error = e.message) } }
        }
    }

    fun create(name: String, currency: String, target: String, startDate: String) {
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            try {
                val goal = repository.create(name, currency, target, startDate)
                _state.update { it.copy(isSaving = false, goals = listOf(goal) + it.goals) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _state.update { it.copy(isSaving = false, error = e.message) } }
        }
    }

    fun openAllocation(goal: SavingsGoal) {
        _state.update { it.copy(selectedGoal = goal, error = null) }
    }

    fun allocate(walletId: Long, amount: String, date: String) =
        mutate("allocate", walletId, amount, date)

    fun release(walletId: Long, amount: String, date: String) =
        mutate("release", walletId, amount, date)

    private fun mutate(type: String, walletId: Long, amount: String, date: String) {
        val goal = _state.value.selectedGoal ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            try {
                val key = UUID.randomUUID().toString()
                if (type == "allocate")
                    repository.allocate(goal.id, key, walletId, amount, goal.currency, date)
                else
                    repository.release(goal.id, key, walletId, amount, goal.currency, date)
                val goals = repository.list()
                _state.update { it.copy(isSaving = false, goals = goals,
                    selectedGoal = goals.firstOrNull { it.id == goal.id }) }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { _state.update { it.copy(isSaving = false, error = e.message) } }
        }
    }

    fun closeAllocation() {
        _state.update { it.copy(selectedGoal = null, error = null) }
    }

    fun clearForSignOut() {
        _state.value = SavingsGoalUiState()
    }
}
