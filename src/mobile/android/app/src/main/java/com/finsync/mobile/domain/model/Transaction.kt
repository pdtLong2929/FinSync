package com.finsync.mobile.domain.model

import java.time.Instant
import java.time.LocalDate

enum class TransactionType {
    INCOME,
    EXPENSE,
}

enum class TransactionScope {
    PERSONAL,
    GROUP_MOVEMENT,
}

enum class GroupMovementSourceType {
    GROUP_EXPENSE,
    SETTLEMENT,
    GROUP_FUND_ENTRY,
}

data class GroupMovementSource(
    val key: String,
    val groupName: String,
    val title: String,
    val note: String?,
    val type: TransactionType,
    val amount: Money,
    val transactionDate: LocalDate,
    val sourceType: GroupMovementSourceType,
    val sourceId: String,
)

data class Category(
    val id: String,
    val name: String,
    val type: String,
    val archived: Boolean,
)

data class TransactionAttachment(
    val id: String,
    val originalName: String,
    val contentType: String,
    val sizeBytes: Long,
    val downloadPath: String,
    val downloadToken: String,
    val tokenExpiresAt: Instant,
)

data class Transaction(
    val id: String,
    val walletId: String,
    val categoryId: String?,
    val categoryName: String?,
    val type: TransactionType,
    val scope: TransactionScope,
    val amount: Money,
    val transactionDate: LocalDate,
    val title: String,
    val note: String?,
    val attachments: List<TransactionAttachment>,
    val version: Long,
    val groupExpenseId: String? = null,
    val settlementId: String? = null,
    val groupFundEntryId: String? = null,
)

data class TransactionDraft(
    val walletId: String,
    val categoryId: String?,
    val type: TransactionType,
    val amount: String,
    val currency: String,
    val transactionDate: String,
    val title: String,
    val note: String?,
    val scope: TransactionScope = TransactionScope.PERSONAL,
    val groupExpenseId: String? = null,
    val settlementId: String? = null,
    val groupFundEntryId: String? = null,
)

data class TransactionFilters(
    val query: String = "",
    val type: TransactionType? = null,
    val walletId: String? = null,
    val categoryId: String? = null,
    val dateFrom: LocalDate? = null,
    val dateTo: LocalDate? = null,
    val amountFrom: String = "",
    val amountTo: String = "",
)

data class TransactionPage(
    val items: List<Transaction>,
    val nextCursor: String?,
    val hasMore: Boolean,
)

data class ReceiptUpload(
    val name: String,
    val contentType: String,
    val bytes: ByteArray,
)
