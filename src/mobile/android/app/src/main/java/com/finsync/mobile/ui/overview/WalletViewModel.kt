package com.finsync.mobile.ui.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finsync.mobile.data.repository.WalletRepository
import com.finsync.mobile.domain.model.Overview
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.domain.model.WalletDraft
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

data class WalletOverviewUiState(
    val isLoading: Boolean = true,
    val overview: Overview? = null,
    val wallets: List<Wallet> = emptyList(),
    val includeArchived: Boolean = false,
    val amountPrivacy: AmountPrivacyState = AmountPrivacyState(),
    val editorWallet: Wallet? = null,
    val isEditorOpen: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
)

class WalletViewModel(
    private val repository: WalletRepository = WalletRepository(),
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(WalletOverviewUiState())
    val uiState = mutableUiState.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            mutableUiState.update { it.copy(isLoading = true, error = null) }
            try {
                val overview = repository.loadOverview()
                val wallets = repository.loadWallets(mutableUiState.value.includeArchived)
                mutableUiState.update {
                    it.copy(isLoading = false, overview = overview, wallets = wallets)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update {
                    it.copy(isLoading = false, error = exception.toUserMessage())
                }
            }
        }
    }

    fun clearForSignOut() {
        mutableUiState.value = WalletOverviewUiState()
    }

    fun openEditor(wallet: Wallet? = null) {
        mutableUiState.update { it.copy(isEditorOpen = true, editorWallet = wallet, error = null) }
    }

    fun closeEditor() {
        mutableUiState.update { it.copy(isEditorOpen = false, editorWallet = null) }
    }

    fun saveWallet(draft: WalletDraft) {
        viewModelScope.launch {
            mutableUiState.update { it.copy(isSaving = true, error = null) }
            try {
                val current = mutableUiState.value.editorWallet
                if (current == null) {
                    repository.createWallet(draft)
                } else {
                    repository.updateWallet(current, draft)
                }
                mutableUiState.update {
                    it.copy(isSaving = false, isEditorOpen = false, editorWallet = null)
                }
                refresh()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update {
                    it.copy(isSaving = false, error = exception.toUserMessage())
                }
            }
        }
    }

    fun archiveWallet(wallet: Wallet) {
        mutate { repository.archiveWallet(wallet) }
    }

    fun restoreWallet(wallet: Wallet) {
        mutate { repository.restoreWallet(wallet) }
    }

    fun toggleArchived() {
        mutableUiState.update { it.copy(includeArchived = !it.includeArchived) }
        refresh()
    }

    fun toggleAmountPrivacy() {
        mutableUiState.update {
            it.copy(amountPrivacy = it.amountPrivacy.copy(isHidden = !it.amountPrivacy.isHidden))
        }
    }

    private fun mutate(action: suspend () -> Wallet) {
        viewModelScope.launch {
            mutableUiState.update { it.copy(error = null) }
            try {
                action()
                refresh()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update { it.copy(error = exception.toUserMessage()) }
            }
        }
    }

    private fun Exception.toUserMessage(): String = when (this) {
        is HttpException -> "The server returned an error (${code()})."
        is IOException -> "Unable to connect to FinSync. Check the server connection and try again."
        else -> message?.takeIf(String::isNotBlank) ?: "Something went wrong. Please try again."
    }
}
