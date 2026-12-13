package com.finsync.mobile.data.repository

import com.finsync.mobile.data.remote.ApiClient
import com.finsync.mobile.data.remote.BudgetCreateDto
import com.finsync.mobile.data.remote.BudgetDto
import com.finsync.mobile.data.remote.BudgetUpdateDto
import com.finsync.mobile.data.remote.FinSyncApi
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.domain.model.TransactionType
import com.finsync.mobile.domain.model.TransactionScope
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.ui.budgets.BudgetStatusItem
import java.math.BigDecimal
import java.time.LocalDate

class BudgetRepository(
    private val api: FinSyncApi = ApiClient.api,
) {
    suspend fun getBudgetsWithStatus(currency: String): List<BudgetStatusItem> =
        api.getBudgets(currency).items.map { it.toDomain() }

    suspend fun createBudget(
        categoryId: Long,
        currency: String,
        periodType: String,
        periodStart: LocalDate,
        limitAmount: BigDecimal,
    ): BudgetStatusItem = api.createBudget(
        BudgetCreateDto(
            categoryId = categoryId,
            currency = currency,
            periodType = periodType,
            periodStart = periodStart.toString(),
            limitAmount = limitAmount.toPlainString(),
        ),
    ).toDomain()

    suspend fun updateBudget(id: Long, limitAmount: BigDecimal): BudgetStatusItem =
        api.updateBudget(id, BudgetUpdateDto(limitAmount = limitAmount.toPlainString())).toDomain()

    suspend fun deleteBudget(id: Long) = api.deleteBudget(id)

    suspend fun getBudgetTransactions(budgetId: Long): List<Transaction> =
        api.getBudgetTransactions(budgetId).items.map { dto ->
            Transaction(
                id = dto.id,
                walletId = dto.walletId,
                categoryId = dto.categoryId,
                categoryName = dto.categoryName,
                type = TransactionType.valueOf(dto.type),
                scope = TransactionScope.valueOf(dto.scope),
                amount = Money(dto.amount.amount, dto.amount.currency),
                transactionDate = LocalDate.parse(dto.transactionDate),
                title = dto.title,
                note = dto.note,
                attachments = emptyList(),
                version = dto.version,
            )
        }
}

private fun BudgetDto.toDomain() = BudgetStatusItem(
    id = id,
    categoryId = categoryId,
    categoryName = categoryName,
    currency = currency,
    periodType = periodType,
    periodStart = LocalDate.parse(periodStart),
    periodEnd = LocalDate.parse(periodEnd),
    limitAmount = BigDecimal(limitAmount),
    spentAmount = BigDecimal(spentAmount),
    percentage = percentage,
)
