package com.finsync.mobile.data.repository

import com.finsync.mobile.data.remote.AnalysisApplicationDto
import com.finsync.mobile.data.remote.AnalysisApplicationResultDto
import com.finsync.mobile.data.remote.AnalysisDto
import com.finsync.mobile.data.remote.AnalysisGenerateDto
import com.finsync.mobile.data.remote.AnalysisPageDto
import com.finsync.mobile.data.remote.ApiClient
import com.finsync.mobile.data.remote.FinSyncApi

class AnalysisRepository(private val api: FinSyncApi = ApiClient.api) {
    suspend fun current(month: String? = null): AnalysisDto = api.getCurrentAnalysis(month)

    suspend fun history(): AnalysisPageDto = api.getAnalysisHistory()

    suspend fun generate(currency: String): AnalysisDto =
        api.generateAnalysis(AnalysisGenerateDto(currency))

    suspend fun apply(analysis: AnalysisDto, requestId: String,
                      request: AnalysisApplicationDto): AnalysisApplicationResultDto =
        api.applyAnalysisSuggestions(
            analysis.id,
            requestId,
            request,
        )
}
