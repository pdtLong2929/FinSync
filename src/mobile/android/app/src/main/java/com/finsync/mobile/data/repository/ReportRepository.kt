package com.finsync.mobile.data.repository

import com.finsync.mobile.data.remote.ApiClient
import com.finsync.mobile.data.remote.FinSyncApi
import com.finsync.mobile.domain.model.Transaction
import com.finsync.mobile.domain.model.TransactionType
import com.finsync.mobile.domain.model.TransactionScope
import com.finsync.mobile.domain.model.Money
import com.finsync.mobile.ui.reports.CategoryReportItem
import com.finsync.mobile.ui.reports.TrendItem
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

class ReportRepository(
    private val api: FinSyncApi = ApiClient.api,
) {
    suspend fun getCategoryReport(
        currency: String,
        from: LocalDate,
        to: LocalDate,
    ): List<CategoryReportItem> = api.getCategoryReport(
        currency = currency,
        from = from.toString(),
        to = to.toString(),
    ).items.map {
        CategoryReportItem(
            categoryId = it.categoryId,
            categoryName = it.categoryName,
            total = BigDecimal(it.total),
            currency = it.currency,
        )
    }

    suspend fun getCompareReport(
        currency: String,
        from: LocalDate,
        to: LocalDate,
    ): Triple<BigDecimal, BigDecimal, Double?> {
        val dto = api.getCompareReport(
            currency = currency,
            from = from.toString(),
            to = to.toString(),
        )
        return Triple(BigDecimal(dto.current), BigDecimal(dto.previous), dto.growthPercent)
    }

    suspend fun getTrendReport(
        currency: String,
        from: LocalDate,
        to: LocalDate,
    ): List<TrendItem> = api.getTrendReport(
        currency = currency,
        from = from.toString(),
        to = to.toString(),
    ).items.map {
        TrendItem(
            month = YearMonth.parse(it.month),
            income = BigDecimal(it.income),
            expense = BigDecimal(it.expense),
        )
    }

    suspend fun getDrillDown(
        currency: String,
        from: LocalDate,
        to: LocalDate,
        categoryId: Long? = null,
    ): List<Transaction> = api.getDrillDown(
        currency = currency,
        from = from.toString(),
        to = to.toString(),
        categoryId = categoryId,
    ).items.map { dto ->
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
