package com.finsync.mobile.data.remote

data class BudgetDto(
    val id: Long,
    val categoryId: Long,
    val categoryName: String,
    val currency: String,
    val periodType: String,
    val periodStart: String,
    val periodEnd: String,
    val limitAmount: String,
    val spentAmount: String,
    val percentage: Double,
)

data class BudgetListDto(
    val items: List<BudgetDto> = emptyList(),
)

data class BudgetCreateDto(
    val categoryId: Long,
    val currency: String,
    val periodType: String,
    val periodStart: String,
    val limitAmount: String,
)

data class BudgetUpdateDto(
    val limitAmount: String,
)

data class CategoryReportItemDto(
    val categoryId: Long,
    val categoryName: String,
    val total: String,
    val currency: String,
)

data class CategoryReportDto(
    val items: List<CategoryReportItemDto> = emptyList(),
)

data class CompareReportDto(
    val current: String,
    val previous: String,
    val currency: String,
    val growthPercent: Double?,
)

data class TrendItemDto(
    val month: String,
    val income: String,
    val expense: String,
    val currency: String,
)

data class TrendReportDto(
    val items: List<TrendItemDto> = emptyList(),
)
