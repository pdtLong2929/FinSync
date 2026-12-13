package com.finsync.mobile.data.remote

data class AnalysisGenerateDto(val currency: String)

data class AnalysisSuggestionDto(
    val categoryId: Long,
    val categoryName: String,
    val currency: String,
    val suggestedLimit: MoneyDto,
    val explanation: String,
    val periodStart: String,
)

data class AnalysisAnomalyDto(
    val categoryId: Long,
    val categoryName: String,
    val currency: String,
    val reasonCode: String,
    val explanation: String,
)

data class GoalAssessmentDto(
    val id: Long,
    val status: String,
    val explanation: String,
)

data class AnalysisResultDto(
    val summary: String = "",
    val anomalies: List<AnalysisAnomalyDto> = emptyList(),
    val budgetSuggestions: List<AnalysisSuggestionDto> = emptyList(),
    val savingsReserve: MoneyDto? = null,
    val goalAssessments: List<GoalAssessmentDto> = emptyList(),
    val excludedData: List<String> = emptyList(),
    val baselineIncome: MoneyDto? = null,
    val dataPeriodStart: String? = null,
    val dataPeriodEnd: String? = null,
    val currency: String = "",
)

data class AnalysisDto(
    val id: String,
    val plannedMonth: String,
    val currency: String,
    val source: String,
    val limitedHistory: Boolean,
    val generationNumber: Int,
    val result: AnalysisResultDto,
    val createdAt: String,
)

data class AnalysisPageDto(
    val items: List<AnalysisDto> = emptyList(),
    val page: PageInfoDto? = null,
)

data class AnalysisApplicationSelectionDto(
    val categoryId: Long,
    val limit: MoneyDto,
)

data class AnalysisApplicationDto(
    val generationNumber: Int,
    val selectedSuggestions: List<AnalysisApplicationSelectionDto>,
    val confirmed: Boolean,
    val confirmedOverIncome: Boolean,
)

data class AnalysisApplicationResultDto(
    val applied: Boolean,
    val applicationId: String,
)
