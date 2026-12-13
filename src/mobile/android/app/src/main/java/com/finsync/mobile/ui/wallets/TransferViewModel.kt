package com.finsync.mobile.ui.wallets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finsync.mobile.data.repository.TransferRepository
import com.finsync.mobile.domain.model.Transfer
import com.finsync.mobile.domain.model.TransferDraft
import com.finsync.mobile.domain.model.TransferPreview
import com.finsync.mobile.domain.model.Wallet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.time.LocalDate
import java.util.UUID

data class TransferUiState(
    val wallets: List<Wallet> = emptyList(),
    val draft: TransferDraft = TransferDraft("", "", "", LocalDate.now().toString()),
    val preview: TransferPreview? = null,
    val transfers: List<Transfer> = emptyList(),
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val error: String? = null,
    val historyError: String? = null,
    val message: String? = null,
    val walletRefreshKey: Long = 0,
)

class TransferViewModel(
    private val repository: TransferRepository = TransferRepository(),
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(TransferUiState())
    val uiState = mutableUiState.asStateFlow()
    private var confirmationKey: String? = null

    fun updateWallets(wallets: List<Wallet>) {
        mutableUiState.update { state ->
            val source = wallets.firstOrNull { it.id == state.draft.fromWalletId && !it.archived }
                ?: wallets.firstOrNull { !it.archived }
            val destination = wallets.firstOrNull {
                !it.archived && it.id != source?.id && it.currency == source?.currency
            } ?: wallets.firstOrNull {
                !it.archived && it.id != source?.id
            }
            val draft = state.draft.copy(
                fromWalletId = source?.id.orEmpty(),
                toWalletId = destination?.id.orEmpty(),
                currency = source?.currency ?: state.draft.currency,
            )
            val reviewedSource = source?.balance
            val reviewedDestination = destination?.balance
            val reviewIsStale = state.preview != null && (
                state.preview.sourceBalanceBefore != reviewedSource ||
                    state.preview.destinationBalanceBefore != reviewedDestination
                )
            if (reviewIsStale) {
                confirmationKey = null
            }
            state.copy(
                wallets = wallets,
                draft = draft,
                preview = if (reviewIsStale) null else state.preview,
                error = if (reviewIsStale) "Wallet balances changed. Review the transfer again." else state.error,
            )
        }
    }

    fun refresh() {
        viewModelScope.launch {
            mutableUiState.update { it.copy(isLoading = true, historyError = null) }
            loadHistory()
        }
    }

    fun updateDraft(draft: TransferDraft) {
        confirmationKey = null
        mutableUiState.update {
            it.copy(draft = draft, preview = null, error = null, message = null)
        }
    }

    fun preview(draft: TransferDraft) {
        val validationError = validate(draft, mutableUiState.value.wallets)
        if (validationError != null) {
            confirmationKey = null
            mutableUiState.update {
                it.copy(draft = draft, preview = null, isBusy = false, error = validationError)
            }
            return
        }
        confirmationKey = null
        mutableUiState.update {
            it.copy(draft = draft, preview = null, isBusy = true, error = null, message = null)
        }
        viewModelScope.launch {
            try {
                val preview = repository.preview(draft)
                confirmationKey = UUID.randomUUID().toString().takeIf { preview.canConfirm }
                mutableUiState.update { it.copy(isBusy = false, preview = preview) }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update { it.copy(isBusy = false, error = exception.toUserMessage()) }
            }
        }
    }

    fun confirm() {
        val state = mutableUiState.value
        val draft = state.draft
        val preview = state.preview ?: return
        val idempotencyKey = confirmationKey ?: return
        if (!preview.canConfirm || state.isBusy) return

        viewModelScope.launch {
            mutableUiState.update { it.copy(isBusy = true, error = null, message = null) }
            try {
                repository.confirm(draft, preview, idempotencyKey)
                confirmationKey = null
                mutableUiState.update {
                    it.copy(
                        isBusy = false,
                        preview = null,
                        draft = it.draft.copy(amount = ""),
                        message = "Transfer completed.",
                        walletRefreshKey = it.walletRefreshKey + 1,
                    )
                }
                loadHistory()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val staleReview = exception is HttpException && exception.code() == 409
                if (staleReview) confirmationKey = null
                mutableUiState.update {
                    it.copy(
                        isBusy = false,
                        preview = if (staleReview) null else it.preview,
                        error = if (staleReview) {
                            "Wallet balances changed. Review the transfer again."
                        } else {
                            exception.toUserMessage()
                        },
                    )
                }
            }
        }
    }

    fun cancelReview() {
        confirmationKey = null
        mutableUiState.update { it.copy(preview = null, error = null) }
    }

    fun dismissMessage() {
        mutableUiState.update { it.copy(message = null) }
    }

    fun clearForSignOut() {
        confirmationKey = null
        mutableUiState.value = TransferUiState()
    }

    private suspend fun loadHistory() {
        try {
            val page = repository.loadTransfers()
            mutableUiState.update {
                it.copy(
                    isLoading = false,
                    transfers = page.items,
                    historyError = null,
                )
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            mutableUiState.update { it.copy(isLoading = false, historyError = exception.toUserMessage()) }
        }
    }

    private fun validate(draft: TransferDraft, wallets: List<Wallet>): String? {
        val source = wallets.firstOrNull { it.id == draft.fromWalletId && !it.archived }
            ?: return "Choose an active source wallet."
        val destination = wallets.firstOrNull { it.id == draft.toWalletId && !it.archived }
            ?: return "Choose an active destination wallet."
        if (source.id == destination.id) return "Choose two different wallets."
        if (source.currency != destination.currency) return "Choose wallets with the same currency."
        val amount = draft.amount.toBigDecimalOrNull()
            ?: return "Enter a valid transfer amount."
        if (amount.signum() <= 0) return "Transfer amount must be greater than zero."
        try {
            LocalDate.parse(draft.transferDate)
        } catch (_: Exception) {
            return "Enter the transfer date as YYYY-MM-DD."
        }
        return null
    }

    private fun Exception.toUserMessage(): String = when (this) {
        is HttpException -> "The server returned an error (${code()})."
        is IOException -> "Unable to connect to FinSync. Check the server connection and try again."
        else -> message?.takeIf(String::isNotBlank) ?: "Something went wrong. Please try again."
    }
}
