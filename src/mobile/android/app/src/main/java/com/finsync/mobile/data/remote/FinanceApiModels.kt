package com.finsync.mobile.data.remote

data class MoneyDto(
    val amount: String,
    val currency: String,
)

data class OverviewDto(
    val balancesByCurrency: Map<String, MoneyDto> = emptyMap(),
    val income: List<MoneyDto> = emptyList(),
    val spending: List<MoneyDto> = emptyList(),
)

data class WalletDto(
    val id: String,
    val name: String,
    val type: String,
    val currency: String,
    val openingBalance: MoneyDto,
    val balance: MoneyDto,
    val availableBalance: MoneyDto? = null,
    val archived: Boolean,
    val version: Long,
)

data class WalletListDto(
    val items: List<WalletDto> = emptyList(),
)

data class GoalCreateDto(
    val name: String,
    val currency: String,
    val targetAmount: MoneyDto,
    val startDate: String,
    val targetDate: String? = null,
)

data class GoalUpdateDto(
    val version: Long,
    val name: String? = null,
    val targetAmount: MoneyDto? = null,
    val targetDate: String? = null,
)

data class SavingsGoalDto(
    val id: String,
    val name: String,
    val currency: String,
    val targetAmount: MoneyDto,
    val startDate: String,
    val targetDate: String?,
    val savedAmount: MoneyDto,
    val archived: Boolean,
    val version: Long,
)

data class GoalListDto(val items: List<SavingsGoalDto> = emptyList())

data class ContributionDto(
    val walletId: Long,
    val amount: MoneyDto,
    val entryDate: String,
)

data class WalletCreateDto(
    val name: String,
    val type: String,
    val currency: String,
    val openingBalance: MoneyDto,
)

data class WalletUpdateDto(
    val name: String? = null,
    val openingBalance: MoneyDto? = null,
    val version: Long,
)

data class TransferInputDto(
    val fromWalletId: String,
    val toWalletId: String,
    val amount: MoneyDto,
    val transferDate: String,
)

data class TransferConfirmationDto(
    val fromWalletId: String,
    val toWalletId: String,
    val amount: MoneyDto,
    val transferDate: String,
    val expectedSourceBalance: MoneyDto,
    val expectedDestinationBalance: MoneyDto,
)

data class TransferPreviewDto(
    val sourceBalanceBefore: MoneyDto,
    val sourceBalanceAfter: MoneyDto,
    val destinationBalanceBefore: MoneyDto,
    val destinationBalanceAfter: MoneyDto,
    val canConfirm: Boolean,
    val message: String?,
)

data class TransferDto(
    val id: String,
    val fromWalletId: String,
    val toWalletId: String,
    val amount: MoneyDto,
    val transferDate: String,
)

data class TransferPageDto(
    val items: List<TransferDto> = emptyList(),
    val page: PageInfoDto,
)

data class RegisterRequestDto(
    val email: String,
    val password: String,
)

data class LoginRequestDto(
    val email: String,
    val password: String,
)

data class AuthResponseDto(
    val accessToken: String,
    val tokenType: String,
    val expiresAt: String,
)

data class CategoryDto(
    val id: String,
    val name: String,
    val type: String,
    val archived: Boolean,
)

data class CategoryListDto(
    val items: List<CategoryDto> = emptyList(),
)

data class TransactionAttachmentDto(
    val id: String,
    val originalName: String,
    val contentType: String,
    val sizeBytes: Long,
    val downloadPath: String,
    val downloadToken: String,
    val tokenExpiresAt: String,
)

data class TransactionDto(
    val id: String,
    val walletId: String,
    val categoryId: String?,
    val categoryName: String?,
    val type: String,
    val scope: String,
    val amount: MoneyDto,
    val transactionDate: String,
    val title: String,
    val note: String?,
    val attachments: List<TransactionAttachmentDto> = emptyList(),
    val version: Long,
    val groupExpenseId: String? = null,
    val settlementId: String? = null,
    val groupFundEntryId: String? = null,
)

data class TransactionPageDto(
    val items: List<TransactionDto> = emptyList(),
    val page: PageInfoDto,
)

data class PageInfoDto(
    val nextCursor: String?,
    val hasMore: Boolean,
)

data class TransactionCreateDto(
    val walletId: String,
    val categoryId: String?,
    val type: String,
    val scope: String,
    val amount: MoneyDto,
    val transactionDate: String,
    val title: String,
    val note: String?,
    val groupExpenseId: String? = null,
    val settlementId: String? = null,
    val groupFundEntryId: String? = null,
)

data class TransactionUpdateDto(
    val walletId: String?,
    val categoryId: String?,
    val type: String?,
    val amount: MoneyDto?,
    val transactionDate: String?,
    val title: String?,
    val note: String?,
    val version: Long,
)

data class UndoReceiptDto(
    val transactionId: String,
    val undoExpiresAt: String,
)
