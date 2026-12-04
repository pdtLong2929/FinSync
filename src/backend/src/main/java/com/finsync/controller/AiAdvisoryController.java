package com.finsync.controller;

import com.finsync.dto.AiAdvisoryDtos.AiAnalysisResponse;
import com.finsync.dto.AiAdvisoryDtos.ApplyAiBudgetsRequest;
import com.finsync.dto.AiAdvisoryDtos.GenerateAiAnalysisRequest;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.AiAdvisoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ai/analyses")
@RequiredArgsConstructor
public class AiAdvisoryController {

    private final AiAdvisoryService advisoryService;

    @GetMapping
    public List<AiAnalysisResponse> list(@AuthenticationPrincipal SessionPrincipal principal) {
        return advisoryService.listAnalyses(principal);
    }

    @GetMapping("/{month}")
    public AiAnalysisResponse getByMonth(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable String month
    ) {
        return advisoryService.getAnalysis(principal, month);
    }

    @PostMapping
    public AiAnalysisResponse generateOrGet(
            @AuthenticationPrincipal SessionPrincipal principal,
            @Valid @RequestBody GenerateAiAnalysisRequest request
    ) {
        return advisoryService.generateOrGetAnalysis(principal, request);
    }

    @PostMapping("/{analysisId}/apply")
    public AiAnalysisResponse applyBudgets(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID analysisId,
            @Valid @RequestBody ApplyAiBudgetsRequest request
    ) {
        return advisoryService.applyBudgetSuggestions(principal, analysisId, request);
    }
}
