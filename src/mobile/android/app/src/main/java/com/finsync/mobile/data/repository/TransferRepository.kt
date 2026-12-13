package com.finsync.mobile.data.repository

import com.finsync.mobile.data.remote.ApiClient
import com.finsync.mobile.data.remote.FinSyncApi
import com.finsync.mobile.data.remote.MoneyDto
import com.finsync.mobile.data.remote.TransferConfirmationDto
import com.finsync.mobile.data.remote.TransferDto
import com.finsync.mobile.data.remote.TransferInputDto
import com.finsync.mobile.data.remote.TransferPreviewDto
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.domain.model.Transfer
import com.finsync.mobile.domain.model.TransferDraft
import com.finsync.mobile.domain.model.TransferPage
import com.finsync.mobile.domain.model.TransferPreview
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.time.LocalDate

class TransferRepository(
    private val api: FinSyncApi = ApiClient.api,
) {
    suspend fun preview(draft: TransferDraft): TransferPreview =
        api.previewTransfer(draft.toInputDto()).toDomain()

    suspend fun confirm(
        draft: TransferDraft,
        preview: TransferPreview,
        idempotencyKey: String,
    ): Transfer {
        val request = draft.toConfirmationDto(preview)
        return try {
            api.createTransfer(idempotencyKey, request).toDomain()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: IOException) {
            api.createTransfer(idempotencyKey, request).toDomain()
        }
    }

    suspend fun loadTransfers(
        walletId: String? = null,
        cursor: String? = null,
        pageSize: Int = 25,
    ): TransferPage {
        val page = api.transfers(walletId, cursor, pageSize)
        return TransferPage(
            items = page.items.map(TransferDto::toDomain),
            nextCursor = page.page.nextCursor,
            hasMore = page.page.hasMore,
        )
    }

    private fun TransferDraft.toInputDto() = TransferInputDto(
        fromWalletId = fromWalletId,
        toWalletId = toWalletId,
        amount = MoneyDto(amount, currency),
        transferDate = transferDate,
    )

    private fun TransferDraft.toConfirmationDto(preview: TransferPreview) = TransferConfirmationDto(
        fromWalletId = fromWalletId,
        toWalletId = toWalletId,
        amount = MoneyDto(amount, currency),
        transferDate = transferDate,
        expectedSourceBalance = preview.sourceBalanceBefore.toDto(),
        expectedDestinationBalance = preview.destinationBalanceBefore.toDto(),
    )

}

private fun Money.toDto() = MoneyDto(amount, currency)

private fun TransferPreviewDto.toDomain() = TransferPreview(
    sourceBalanceBefore = sourceBalanceBefore.toDomain(),
    sourceBalanceAfter = sourceBalanceAfter.toDomain(),
    destinationBalanceBefore = destinationBalanceBefore.toDomain(),
    destinationBalanceAfter = destinationBalanceAfter.toDomain(),
    canConfirm = canConfirm,
    message = message,
)

private fun TransferDto.toDomain() = Transfer(
    id = id,
    fromWalletId = fromWalletId,
    toWalletId = toWalletId,
    amount = amount.toDomain(),
    transferDate = LocalDate.parse(transferDate),
)

private fun MoneyDto.toDomain() = Money(amount, currency)
