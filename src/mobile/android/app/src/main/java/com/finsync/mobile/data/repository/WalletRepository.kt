package com.finsync.mobile.data.repository

import com.finsync.mobile.data.remote.ApiClient
import com.finsync.mobile.data.remote.FinSyncApi
import com.finsync.mobile.data.remote.MoneyDto
import com.finsync.mobile.data.remote.OverviewDto
import com.finsync.mobile.data.remote.WalletCreateDto
import com.finsync.mobile.data.remote.WalletDto
import com.finsync.mobile.data.remote.WalletUpdateDto
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.Overview
import com.finsync.mobile.domain.model.Wallet
import com.finsync.mobile.domain.model.WalletDraft
import com.finsync.mobile.domain.model.WalletType

class WalletRepository(
    private val api: FinSyncApi = ApiClient.api,
) {
    suspend fun loadOverview(): Overview = api.overview().toDomain()

    suspend fun loadWallets(includeArchived: Boolean): List<Wallet> =
        api.wallets(includeArchived).items.map(WalletDto::toDomain)

    suspend fun createWallet(draft: WalletDraft): Wallet =
        api.createWallet(draft.toCreateDto()).toDomain()

    suspend fun updateWallet(wallet: Wallet, draft: WalletDraft): Wallet =
        api.updateWallet(
            walletId = wallet.id,
            request = WalletUpdateDto(
                name = draft.name,
                openingBalance = if (draft.openingBalance == wallet.openingBalance.amount) {
                    null
                } else {
                    MoneyDto(draft.openingBalance, draft.currency)
                },
                version = wallet.version,
            ),
        ).toDomain()

    suspend fun archiveWallet(wallet: Wallet): Wallet =
        api.archiveWallet(wallet.id).toDomain()

    suspend fun restoreWallet(wallet: Wallet): Wallet =
        api.restoreWallet(wallet.id).toDomain()

    private fun WalletDraft.toCreateDto() = WalletCreateDto(
        name = name,
        type = type.name,
        currency = currency,
        openingBalance = MoneyDto(openingBalance, currency),
    )
}

private fun OverviewDto.toDomain() = Overview(
    balancesByCurrency = balancesByCurrency.mapValues { (_, money) -> money.toDomain() },
    income = income.map(MoneyDto::toDomain),
    spending = spending.map(MoneyDto::toDomain),
)

private fun WalletDto.toDomain() = Wallet(
    id = id,
    name = name,
    type = WalletType.valueOf(type),
    currency = currency,
    openingBalance = openingBalance.toDomain(),
    balance = balance.toDomain(),
    archived = archived,
    version = version,
)

private fun MoneyDto.toDomain() = Money(
    amount = amount,
    currency = currency,
)
