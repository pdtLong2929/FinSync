package com.finsync.mobile.data.repository

import com.finsync.mobile.data.remote.ApiClient
import com.finsync.mobile.data.remote.CategoryDto
import com.finsync.mobile.data.remote.FinSyncApi
import com.finsync.mobile.data.remote.MoneyDto
import com.finsync.mobile.data.remote.TransactionAttachmentDto
import com.finsync.mobile.data.remote.TransactionCreateDto
import com.finsync.mobile.data.remote.TransactionDto
import com.finsync.mobile.data.remote.TransactionUpdateDto
import com.finsync.mobile.domain.model.Category
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.ReceiptUpload
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.domain.model.TransactionAttachment
import com.finsync.mobile.domain.model.TransactionDraft
import com.finsync.mobile.domain.model.TransactionFilters
import com.finsync.mobile.domain.model.TransactionPage
import com.finsync.mobile.domain.model.TransactionScope
import com.finsync.mobile.domain.model.TransactionType
import kotlinx.coroutines.CancellationException
import okhttp3.MultipartBody
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class TransactionRepository(
    private val api: FinSyncApi = ApiClient.api,
) {
    suspend fun loadCategories(type: TransactionType? = null): List<Category> =
        api.categories(type?.name).items.map(CategoryDto::toDomain)

    suspend fun loadTransactions(
        filters: TransactionFilters,
        cursor: String? = null,
        pageSize: Int = 25,
    ): TransactionPage {
        val page = api.transactions(
            query = filters.query.takeIf(String::isNotBlank),
            type = filters.type?.name,
            walletId = filters.walletId,
            categoryId = filters.categoryId,
            dateFrom = filters.dateFrom?.toString(),
            dateTo = filters.dateTo?.toString(),
            amountFrom = filters.amountFrom.takeIf(String::isNotBlank),
            amountTo = filters.amountTo.takeIf(String::isNotBlank),
            cursor = cursor,
            pageSize = pageSize,
        )
        return TransactionPage(
            items = page.items.map(TransactionDto::toDomain),
            nextCursor = page.page.nextCursor,
            hasMore = page.page.hasMore,
        )
    }

    suspend fun loadTransaction(id: String): Transaction =
        api.transaction(id).toDomain()

    suspend fun createTransaction(draft: TransactionDraft): Transaction {
        val requestId = UUID.randomUUID().toString()
        val request = draft.toCreateDto()
        return try {
            api.createTransaction(requestId, request).toDomain()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: IOException) {
            api.createTransaction(requestId, request).toDomain()
        }
    }

    suspend fun updateTransaction(transaction: Transaction, draft: TransactionDraft): Transaction =
        api.updateTransaction(
            transaction.id,
            draft.toUpdateDto(transaction.version),
        ).toDomain()

    suspend fun deleteTransaction(transactionId: String) =
        api.deleteTransaction(transactionId)

    suspend fun restoreTransaction(transactionId: String): Transaction =
        api.restoreTransaction(transactionId).toDomain()

    suspend fun uploadReceipt(transactionId: String, receipt: ReceiptUpload): TransactionAttachment {
        val mediaType = okhttp3.MediaType.parse(receipt.contentType)
        val requestBody = okhttp3.RequestBody.create(mediaType, receipt.bytes)
        val file = MultipartBody.Part.createFormData("file", receipt.name, requestBody)
        return api.uploadTransactionAttachment(transactionId, file).toDomain()
    }

    suspend fun downloadReceipt(
        transactionId: String,
        attachment: TransactionAttachment,
    ): ByteArray = api.downloadTransactionAttachment(
        transactionId,
        attachment.id,
        attachment.downloadToken,
    ).bytes()

    private fun TransactionDraft.toCreateDto() = TransactionCreateDto(
        walletId = walletId,
        categoryId = categoryId,
        type = type.name,
        scope = scope.name,
        amount = MoneyDto(amount, currency),
        transactionDate = transactionDate,
        title = title,
        note = note,
        groupExpenseId = groupExpenseId,
        settlementId = settlementId,
        groupFundEntryId = groupFundEntryId,
    )

    private fun TransactionDraft.toUpdateDto(version: Long) = TransactionUpdateDto(
        walletId = walletId,
        categoryId = categoryId,
        type = type.name,
        amount = MoneyDto(amount, currency),
        transactionDate = transactionDate,
        title = title,
        note = note ?: "",
        version = version,
    )
}

private fun CategoryDto.toDomain() = Category(
    id = id,
    name = name,
    type = type,
    archived = archived,
)

private fun TransactionDto.toDomain() = Transaction(
    id = id,
    walletId = walletId,
    categoryId = categoryId,
    categoryName = categoryName,
    type = TransactionType.valueOf(type),
    scope = TransactionScope.valueOf(scope),
    amount = Money(amount.amount, amount.currency),
    transactionDate = LocalDate.parse(transactionDate),
    title = title,
    note = note,
    attachments = attachments.map(TransactionAttachmentDto::toDomain),
    version = version,
    groupExpenseId = groupExpenseId,
    settlementId = settlementId,
    groupFundEntryId = groupFundEntryId,
)

private fun TransactionAttachmentDto.toDomain() = TransactionAttachment(
    id = id,
    originalName = originalName,
    contentType = contentType,
    sizeBytes = sizeBytes,
    downloadPath = downloadPath,
    downloadToken = downloadToken,
    tokenExpiresAt = Instant.parse(tokenExpiresAt),
)
