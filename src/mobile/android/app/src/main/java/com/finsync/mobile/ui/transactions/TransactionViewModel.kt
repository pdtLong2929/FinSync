package com.finsync.mobile.ui.transactions

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finsync.mobile.data.repository.TransactionRepository
import com.finsync.mobile.data.repository.GroupRepository
import com.finsync.mobile.domain.model.GroupMovementSource
import com.finsync.mobile.domain.model.ReceiptUpload
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.domain.model.TransactionAttachment
import com.finsync.mobile.domain.model.TransactionDraft
import com.finsync.mobile.domain.model.TransactionFilters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import java.io.ByteArrayOutputStream
import java.time.Instant

data class TransactionUiState(
    val history: TransactionHistoryUiState = TransactionHistoryUiState(isLoading = true),
    val selectedTransaction: Transaction? = null,
    val isDetailLoading: Boolean = false,
    val isDeletedForUndo: Boolean = false,
    val isEditorOpen: Boolean = false,
    val editorTransaction: Transaction? = null,
    val editorPrefill: BankAlertPrefill? = null,
    val isSaving: Boolean = false,
    val editorError: String? = null,
    val groupMovementSources: List<GroupMovementSource> = emptyList(),
    val isLoadingGroupMovementSources: Boolean = false,
    val groupMovementSourcesLoaded: Boolean = false,
    val groupMovementSourceError: String? = null,
    val isBusy: Boolean = false,
    val detailError: String? = null,
    val attachmentError: String? = null,
    val undoExpiresAt: Instant? = null,
    val receiptPreview: ByteArray? = null,
    val walletRefreshKey: Long = 0,
)

class TransactionViewModel(
    private val repository: TransactionRepository = TransactionRepository(),
    private val groupRepository: GroupRepository = GroupRepository(),
) : ViewModel() {

    private val mutableUiState = MutableStateFlow(TransactionUiState())
    val uiState = mutableUiState.asStateFlow()
    private var currentUserId: String? = null
    private var groupSourceLoadJob: Job? = null

    fun refresh() {
        viewModelScope.launch {
            mutableUiState.update {
                it.copy(history = it.history.copy(isLoading = true, error = null))
            }
            try {
                val categories = repository.loadCategories()
                val current = mutableUiState.value.history
                val page = repository.loadTransactions(current.filters)
                mutableUiState.update {
                    it.copy(
                        history = it.history.copy(
                            isLoading = false,
                            items = page.items,
                            categories = categories,
                            hasMore = page.hasMore,
                            nextCursor = page.nextCursor,
                            error = null,
                        ),
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update {
                    it.copy(history = it.history.copy(isLoading = false, error = exception.toUserMessage()))
                }
            }
        }
    }

    fun updateWallets(wallets: List<com.finsync.mobile.domain.model.Wallet>) {
        mutableUiState.update { state ->
            state.copy(history = state.history.copy(wallets = wallets))
        }
    }

    fun updateCurrentUserId(userId: String?) {
        if (currentUserId == userId) return
        groupSourceLoadJob?.cancel()
        groupSourceLoadJob = null
        currentUserId = userId
        mutableUiState.update {
            it.copy(
                groupMovementSources = emptyList(),
                isLoadingGroupMovementSources = false,
                groupMovementSourcesLoaded = false,
                groupMovementSourceError = null,
            )
        }
    }

    fun loadGroupMovementSources() {
        if (mutableUiState.value.isLoadingGroupMovementSources
            || mutableUiState.value.groupMovementSourcesLoaded) return
        val userId = currentUserId
        if (userId == null) {
            mutableUiState.update {
                it.copy(groupMovementSourceError = "Unable to identify the signed-in user for group sources.")
            }
            return
        }
        groupSourceLoadJob = viewModelScope.launch {
            mutableUiState.update {
                it.copy(isLoadingGroupMovementSources = true, groupMovementSourceError = null)
            }
            try {
                val sources = groupRepository.listGroupMovementSources(userId)
                mutableUiState.update {
                    it.copy(
                        groupMovementSources = sources,
                        isLoadingGroupMovementSources = false,
                        groupMovementSourcesLoaded = true,
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update {
                    it.copy(
                        isLoadingGroupMovementSources = false,
                        groupMovementSourceError = exception.toUserMessage(),
                    )
                }
            }
        }
    }

    fun clearForSignOut() {
        groupSourceLoadJob?.cancel()
        groupSourceLoadJob = null
        currentUserId = null
        mutableUiState.value = TransactionUiState()
    }

    fun applyFilters(filters: TransactionFilters) {
        viewModelScope.launch {
            mutableUiState.update {
                it.copy(history = it.history.copy(filters = filters, isLoading = true, error = null))
            }
            loadFirstPage(filters)
        }
    }

    fun clearFilters() {
        applyFilters(TransactionFilters())
    }

    fun loadMore() {
        val state = mutableUiState.value.history
        val cursor = state.nextCursor ?: return
        if (!state.hasMore || state.isLoadingMore) return
        viewModelScope.launch {
            mutableUiState.update {
                it.copy(history = it.history.copy(isLoadingMore = true, error = null))
            }
            try {
                val page = repository.loadTransactions(state.filters, cursor)
                mutableUiState.update {
                    val existingIds = it.history.items.mapTo(mutableSetOf()) { transaction -> transaction.id }
                    it.copy(
                        history = it.history.copy(
                            items = it.history.items + page.items.filterNot { transaction ->
                                transaction.id in existingIds
                            },
                            hasMore = page.hasMore,
                            nextCursor = page.nextCursor,
                            isLoadingMore = false,
                        ),
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update {
                    it.copy(
                        history = it.history.copy(isLoadingMore = false, error = exception.toUserMessage()),
                    )
                }
            }
        }
    }

    fun loadTransaction(transaction: Transaction) {
        mutableUiState.update {
            it.copy(
                selectedTransaction = transaction,
                isDetailLoading = true,
                detailError = null,
                attachmentError = null,
            )
        }
        loadTransaction(transaction.id)
    }

    fun loadTransaction(transactionId: String) {
        viewModelScope.launch {
            mutableUiState.update { it.copy(isDetailLoading = true, detailError = null) }
            try {
                val transaction = repository.loadTransaction(transactionId)
                mutableUiState.update {
                    it.copy(selectedTransaction = transaction, isDetailLoading = false, isDeletedForUndo = false)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update {
                    it.copy(isDetailLoading = false, detailError = exception.toUserMessage())
                }
            }
        }
    }

    fun openEditor(transaction: Transaction? = null) {
        mutableUiState.update {
            it.copy(
                isEditorOpen = true,
                editorTransaction = transaction,
                editorPrefill = null,
                editorError = null,
            )
        }
    }

    fun openEditorWithPrefill(prefill: BankAlertPrefill) {
        mutableUiState.update {
            it.copy(
                isEditorOpen = true,
                editorTransaction = null,
                editorPrefill = prefill,
                editorError = null,
            )
        }
    }

    fun closeEditor() {
        mutableUiState.update {
            it.copy(
                isEditorOpen = false,
                editorTransaction = null,
                editorPrefill = null,
                editorError = null,
            )
        }
    }

    fun saveTransaction(draft: TransactionDraft) {
        viewModelScope.launch {
            mutableUiState.update { it.copy(isSaving = true, editorError = null) }
            try {
                val editing = mutableUiState.value.editorTransaction
                val saved = if (editing == null) {
                    repository.createTransaction(draft)
                } else {
                    repository.updateTransaction(editing, draft)
                }
                mutableUiState.update {
                    it.copy(
                        isSaving = false,
                        isEditorOpen = false,
                        editorTransaction = null,
                        editorPrefill = null,
                        selectedTransaction = if (editing == null) it.selectedTransaction else saved,
                        walletRefreshKey = it.walletRefreshKey + 1,
                    )
                }
                reloadCurrentHistory()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update { it.copy(isSaving = false, editorError = exception.toUserMessage()) }
            }
        }
    }

    fun deleteSelectedTransaction() {
        val transaction = mutableUiState.value.selectedTransaction ?: return
        viewModelScope.launch {
            mutableUiState.update { it.copy(isBusy = true, detailError = null) }
            try {
                val receipt = repository.deleteTransaction(transaction.id)
                mutableUiState.update {
                    it.copy(
                        isBusy = false,
                        isDeletedForUndo = true,
                        undoExpiresAt = Instant.parse(receipt.undoExpiresAt),
                        walletRefreshKey = it.walletRefreshKey + 1,
                    )
                }
                reloadCurrentHistory()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update { it.copy(isBusy = false, detailError = exception.toUserMessage()) }
            }
        }
    }

    fun undoDelete() {
        val state = mutableUiState.value
        val transactionId = state.selectedTransaction?.id ?: return
        if (state.undoExpiresAt?.isAfter(Instant.now()) != true) {
            mutableUiState.update {
                it.copy(detailError = "The 7-second undo period has expired.")
            }
            return
        }
        viewModelScope.launch {
            mutableUiState.update { it.copy(isBusy = true, detailError = null) }
            try {
                val restored = repository.restoreTransaction(transactionId)
                mutableUiState.update {
                    it.copy(
                        selectedTransaction = restored,
                        isDeletedForUndo = false,
                        isBusy = false,
                        undoExpiresAt = null,
                        walletRefreshKey = it.walletRefreshKey + 1,
                    )
                }
                reloadCurrentHistory()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update { it.copy(isBusy = false, detailError = exception.toUserMessage()) }
            }
        }
    }

    fun uploadReceipt(receipt: ReceiptUpload) {
        val transaction = mutableUiState.value.selectedTransaction ?: return
        viewModelScope.launch {
            mutableUiState.update { it.copy(isBusy = true, attachmentError = null) }
            try {
                uploadReceiptFor(transaction.id, receipt)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update {
                    it.copy(isBusy = false, attachmentError = exception.toUserMessage())
                }
            }
        }
    }

    fun uploadReceipt(context: Context, uri: Uri) {
        val transaction = mutableUiState.value.selectedTransaction ?: return
        viewModelScope.launch {
            mutableUiState.update { it.copy(isBusy = true, attachmentError = null) }
            try {
                val receipt = withContext(Dispatchers.IO) {
                    readReceipt(context.applicationContext, uri)
                }
                uploadReceiptFor(transaction.id, receipt)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update {
                    it.copy(isBusy = false, attachmentError = exception.toUserMessage())
                }
            }
        }
    }

    fun openReceipt(attachment: TransactionAttachment) {
        val transactionId = mutableUiState.value.selectedTransaction?.id ?: return
        viewModelScope.launch {
            mutableUiState.update { it.copy(isBusy = true, attachmentError = null, receiptPreview = null) }
            try {
                val refreshed = repository.loadTransaction(transactionId)
                val freshAttachment = refreshed.attachments.firstOrNull { it.id == attachment.id }
                    ?: throw IllegalStateException("Receipt is no longer available.")
                val bytes = repository.downloadReceipt(transactionId, freshAttachment)
                mutableUiState.update {
                    it.copy(
                        isBusy = false,
                        selectedTransaction = refreshed,
                        receiptPreview = bytes,
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                mutableUiState.update {
                    it.copy(isBusy = false, attachmentError = exception.toUserMessage())
                }
            }
        }
    }

    fun reportReceiptReadError() {
        mutableUiState.update { it.copy(attachmentError = "The selected receipt image could not be read.") }
    }

    private suspend fun uploadReceiptFor(transactionId: String, receipt: ReceiptUpload) {
        val attachment = repository.uploadReceipt(transactionId, receipt)
        mutableUiState.update { state ->
            val current = state.selectedTransaction
            state.copy(
                isBusy = false,
                selectedTransaction = current?.copy(
                    attachments = current.attachments + attachment,
                ),
            )
        }
    }

    private fun readReceipt(context: Context, uri: Uri): ReceiptUpload {
        val contentType = context.contentResolver.getType(uri)
            ?: throw IllegalArgumentException("The selected file type could not be determined.")
        if (!contentType.startsWith("image/")) {
            throw IllegalArgumentException("Choose a receipt image.")
        }
        val name = context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
            } else {
                null
            }
        }?.takeIf(String::isNotBlank) ?: "receipt"
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        context.contentResolver.openInputStream(uri)?.use { input ->
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > 10 * 1024 * 1024) {
                    throw IllegalArgumentException("Receipt images must be 10 MB or smaller.")
                }
                output.write(buffer, 0, count)
            }
        } ?: throw IOException("The selected receipt image could not be opened.")
        if (output.size() == 0) {
            throw IllegalArgumentException("The selected receipt image is empty.")
        }
        return ReceiptUpload(name, contentType, output.toByteArray())
    }

    private suspend fun loadFirstPage(filters: TransactionFilters) {
        try {
            val page = repository.loadTransactions(filters)
            mutableUiState.update {
                it.copy(
                    history = it.history.copy(
                        isLoading = false,
                        items = page.items,
                        hasMore = page.hasMore,
                        nextCursor = page.nextCursor,
                        error = null,
                    ),
                )
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            mutableUiState.update {
                it.copy(history = it.history.copy(isLoading = false, error = exception.toUserMessage()))
            }
        }
    }

    private suspend fun reloadCurrentHistory() {
        loadFirstPage(mutableUiState.value.history.filters)
    }

    private fun Exception.toUserMessage(): String = when (this) {
        is HttpException -> "The server returned an error (${code()})."
        is IOException -> "Unable to connect to FinSync. Check the server connection and try again."
        else -> message?.takeIf(String::isNotBlank) ?: "Something went wrong. Please try again."
    }
}
