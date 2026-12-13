package com.finsync.mobile.domain.model

data class Money(
    val amount: String,
    val currency: String,
)

data class Overview(
    val balancesByCurrency: Map<String, Money>,
    val income: List<Money>,
    val spending: List<Money>,
)

enum class WalletType {
    CASH,
    BANK,
    CREDIT_CARD,
    E_WALLET,
}

data class Wallet(
    val id: String,
    val name: String,
    val type: WalletType,
    val currency: String,
    val openingBalance: Money,
    val balance: Money,
    val archived: Boolean,
    val version: Long,
)

data class WalletDraft(
    val name: String,
    val type: WalletType,
    val currency: String,
    val openingBalance: String,
)

data class SavingsGoal(
    val id: String,
    val name: String,
    val currency: String,
    val targetAmount: Money,
    val startDate: String,
    val targetDate: String?,
    val savedAmount: Money,
    val archived: Boolean,
    val version: Long,
)
