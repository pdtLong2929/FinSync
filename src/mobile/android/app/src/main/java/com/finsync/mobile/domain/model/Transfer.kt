package com.finsync.mobile.domain.model

import java.time.LocalDate

data class TransferDraft(
    val fromWalletId: String,
    val toWalletId: String,
    val amount: String,
    val transferDate: String,
    val currency: String = "VND",
)

data class TransferPreview(
    val sourceBalanceBefore: Money,
    val sourceBalanceAfter: Money,
    val destinationBalanceBefore: Money,
    val destinationBalanceAfter: Money,
    val canConfirm: Boolean,
    val message: String?,
)

data class Transfer(
    val id: String,
    val fromWalletId: String,
    val toWalletId: String,
    val amount: Money,
    val transferDate: LocalDate,
)

data class TransferPage(
    val items: List<Transfer>,
    val nextCursor: String?,
    val hasMore: Boolean,
)
