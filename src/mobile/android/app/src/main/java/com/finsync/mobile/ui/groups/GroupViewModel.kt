package com.finsync.mobile.ui.groups

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finsync.mobile.data.repository.GroupRepository
import com.finsync.mobile.domain.model.ExpenseGroup
import com.finsync.mobile.domain.model.GroupExpense
import com.finsync.mobile.domain.model.GroupExpenseDraft
import com.finsync.mobile.domain.model.GroupExpensePreview
import com.finsync.mobile.domain.model.GroupInvitation
import com.finsync.mobile.domain.model.GroupBalances
import com.finsync.mobile.domain.model.Settlement
import com.finsync.mobile.domain.model.FundEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.util.UUID

data class GroupUiState(
    val groups: List<ExpenseGroup> = emptyList(),
    val selectedGroup: ExpenseGroup? = null,
    val invitations: List<GroupInvitation> = emptyList(),
    val expenses: List<GroupExpense> = emptyList(),
    val expensePreview: GroupExpensePreview? = null,
    val expenseSaved: Boolean = false,
    val expenseError: String? = null,
    val latestInvitationToken: String? = null,
    val joinMessage: String? = null,
    val joinError: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val balances: GroupBalances? = null,
    val settlements: List<Settlement> = emptyList(),
    val fundEntries: List<FundEntry> = emptyList(),
    val settlementError: String? = null,
    val settlementDraft: SettlementDraft? = null,
    val reminderMessage: String? = null,
)

data class SettlementDraft(
    val payerMemberId: String,
    val receiverMemberId: String,
    val amount: String,
)

class GroupViewModel(
    private val repository: GroupRepository = GroupRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(GroupUiState())
    val uiState = _uiState.asStateFlow()
    private var pendingExpenseKey: String? = null
    private var pendingExpenseDraft: GroupExpenseDraft? = null
    private var pendingSettlementKey: String? = null
    private var pendingSettlementDraft: SettlementDraft? = null

    fun loadGroups() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val items = repository.listGroups()
                _uiState.update { it.copy(isLoading = false, groups = items) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.toUserMessage()) }
            }
        }
    }

    fun createGroup(name: String, currency: String, description: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            try {
                val created = repository.createGroup(name, currency, description)
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        groups = listOf(created) + it.groups,
                        selectedGroup = created,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, error = e.toUserMessage()) }
            }
        }
    }

    fun loadGroupDetails(groupId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val group = repository.getGroup(groupId)
                val invitations = if (group.currentUserRole == "OWNER") {
                    runCatching { repository.listInvitations(groupId) }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                val expenses = runCatching { repository.listGroupExpenses(groupId) }.getOrDefault(emptyList())
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        selectedGroup = group,
                        invitations = invitations,
                        expenses = expenses,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, error = e.toUserMessage()) }
            }
        }
    }

    fun addGuestMember(groupId: String, displayName: String) {
        mutateGroup(groupId) { repository.addGuestMember(groupId, displayName) }
    }

    fun transferOwnership(groupId: String, memberId: String) {
        mutateGroup(groupId) { repository.updateMember(groupId, memberId, displayName = null, role = "OWNER") }
    }

    fun removeMember(groupId: String, memberId: String) {
        mutateGroup(groupId) { repository.removeMember(groupId, memberId) }
    }

    fun archiveGroup(groupId: String) {
        mutateGroup(groupId) { repository.archiveGroup(groupId) }
    }

    fun restoreGroup(groupId: String) {
        mutateGroup(groupId) { repository.restoreGroup(groupId) }
    }

    fun createInvitation(groupId: String, targetMemberId: Long? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null, latestInvitationToken = null) }
            try {
                val inv = repository.createInvitation(groupId, targetMemberId, maxUses = 1)
                val invitations = repository.listInvitations(groupId)
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        invitations = invitations,
                        latestInvitationToken = inv.token,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, error = e.toUserMessage()) }
            }
        }
    }

    fun revokeInvitation(groupId: String, invitationId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            try {
                repository.revokeInvitation(groupId, invitationId)
                val invitations = repository.listInvitations(groupId)
                _uiState.update { it.copy(isSaving = false, invitations = invitations) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, error = e.toUserMessage()) }
            }
        }
    }

    fun acceptInvitation(token: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, joinError = null, joinMessage = null) }
            try {
                val member = repository.acceptInvitation(token)
                val updatedGroups = repository.listGroups()
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        groups = updatedGroups,
                        joinMessage = "Joined group as ${member.displayName}.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, joinError = e.toUserMessage()) }
            }
        }
    }

    fun clearJoinStatus() {
        _uiState.update { it.copy(joinMessage = null, joinError = null) }
    }

    fun previewGroupExpense(groupId: String, draft: GroupExpenseDraft) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, expenseError = null, expenseSaved = false) }
            try {
                val preview = repository.previewGroupExpense(groupId, draft)
                _uiState.update { it.copy(isSaving = false, expensePreview = preview) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, expenseError = e.toUserMessage()) }
            }
        }
    }

    fun confirmGroupExpense(groupId: String, draft: GroupExpenseDraft) {
        val key = if (pendingExpenseDraft == draft && pendingExpenseKey != null) {
            pendingExpenseKey!!
        } else {
            UUID.randomUUID().toString().also {
                pendingExpenseKey = it
                pendingExpenseDraft = draft
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, expenseError = null) }
            try {
                val created = repository.createGroupExpense(groupId, key, draft)
                val refreshedGroup = repository.getGroup(groupId)
                pendingExpenseKey = null
                pendingExpenseDraft = null
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        selectedGroup = refreshedGroup,
                        expenses = listOf(created) + it.expenses,
                        expensePreview = null,
                        expenseSaved = true,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, expenseError = e.toUserMessage()) }
            }
        }
    }

    fun clearExpenseEditorState() {
        pendingExpenseKey = null
        pendingExpenseDraft = null
        _uiState.update {
            it.copy(expensePreview = null, expenseError = null, expenseSaved = false)
        }
    }

    fun loadBalances(groupId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, settlementError = null) }
            try {
                val balances = repository.getGroupBalances(groupId)
                val settlements = repository.listSettlements(groupId)
                val fundEntries = repository.listFundEntries(groupId)
                _uiState.update {
                    it.copy(isLoading = false, balances = balances,
                        settlements = settlements, fundEntries = fundEntries)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, settlementError = e.toUserMessage()) }
            }
        }
    }

    fun openSettlement(payerMemberId: String, receiverMemberId: String, amount: String) {
        pendingSettlementKey = null
        pendingSettlementDraft = SettlementDraft(payerMemberId, receiverMemberId, amount)
        _uiState.update { it.copy(settlementDraft = pendingSettlementDraft, settlementError = null) }
    }

    fun confirmSettlement(groupId: String, payerMemberId: Long, receiverMemberId: Long,
                          amount: String, date: String, note: String?) {
        val draft = SettlementDraft(payerMemberId.toString(), receiverMemberId.toString(), amount)
        val key = if (pendingSettlementDraft == draft && pendingSettlementKey != null)
            pendingSettlementKey!! else UUID.randomUUID().toString().also {
                pendingSettlementKey = it
                pendingSettlementDraft = draft
            }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, settlementError = null) }
            try {
                val currency = repository.getGroupBalances(groupId).currency
                repository.createSettlement(groupId, key, payerMemberId, receiverMemberId,
                    amount, currency, date, note)
                pendingSettlementKey = null
                pendingSettlementDraft = null
                loadBalances(groupId)
                _uiState.update { it.copy(isSaving = false, settlementDraft = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, settlementError = e.toUserMessage()) }
            }
        }
    }

    fun cancelSettlement() {
        pendingSettlementKey = null
        pendingSettlementDraft = null
        _uiState.update { it.copy(settlementDraft = null, settlementError = null) }
    }

    fun sendDebtReminder(groupId: String, payerMemberId: String, receiverMemberId: String) {
        val payerId = payerMemberId.toLongOrNull() ?: return
        val receiverId = receiverMemberId.toLongOrNull() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(reminderMessage = null, settlementError = null) }
            try {
                val res = repository.sendDebtReminder(groupId, payerId, receiverId)
                _uiState.update { it.copy(reminderMessage = res.message) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(settlementError = e.toUserMessage()) }
            }
        }
    }

    fun clearReminderMessage() {
        _uiState.update { it.copy(reminderMessage = null) }
    }

    fun clearForSignOut() {
        _uiState.value = GroupUiState()
    }

    private fun mutateGroup(groupId: String, block: suspend () -> Any) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            try {
                block()
                val refreshed = repository.getGroup(groupId)
                val groups = repository.listGroups()
                _uiState.update {
                    it.copy(isSaving = false, selectedGroup = refreshed, groups = groups)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, error = e.toUserMessage()) }
            }
        }
    }

    private fun Exception.toUserMessage(): String = when (this) {
        is HttpException -> when (code()) {
            403 -> "You do not have permission for this action."
            404 -> "Group or invitation not found."
            409 -> "This action conflicts with the current group or invitation state."
            else -> "The server returned an error (${code()})."
        }
        is IOException -> "Unable to connect to FinSync. Check the server connection and try again."
        else -> message?.takeIf(String::isNotBlank) ?: "Something went wrong. Please try again."
    }
}
