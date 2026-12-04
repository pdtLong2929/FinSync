package com.finsync.service;

import com.finsync.dto.AiAdvisoryDtos.AiAnalysisResponse;
import com.finsync.dto.AiAdvisoryDtos.ApplyAiBudgetsRequest;
import com.finsync.dto.AiAdvisoryDtos.GenerateAiAnalysisRequest;
import com.finsync.security.SessionPrincipal;

import java.util.List;
import java.util.UUID;

public interface AiAdvisoryService {

    List<AiAnalysisResponse> listAnalyses(SessionPrincipal principal);

    AiAnalysisResponse getAnalysis(SessionPrincipal principal, String month);

    AiAnalysisResponse generateOrGetAnalysis(SessionPrincipal principal, GenerateAiAnalysisRequest request);

    AiAnalysisResponse applyBudgetSuggestions(SessionPrincipal principal, UUID analysisId, ApplyAiBudgetsRequest request);
}
