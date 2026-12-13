package com.finsync.analysis.controller;

import com.finsync.analysis.dto.AnalysisDtos.AnalysisPage;
import com.finsync.analysis.dto.AnalysisDtos.AnalysisResponse;
import com.finsync.analysis.dto.AnalysisDtos.ApplicationRequest;
import com.finsync.analysis.dto.AnalysisDtos.ApplicationResult;
import com.finsync.analysis.dto.AnalysisDtos.GenerateRequest;
import com.finsync.analysis.service.AnalysisService;
import com.finsync.analysis.service.SuggestionApplicationService;
import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.security.CurrentUser;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.time.LocalDate;

@RestController
@RequestMapping("/v1/analysis")
public class AnalysisController {
    private final AnalysisService analysisService;
    private final SuggestionApplicationService applicationService;

    public AnalysisController(AnalysisService analysisService,
                              SuggestionApplicationService applicationService) {
        this.analysisService = analysisService;
        this.applicationService = applicationService;
    }

    @GetMapping("/current")
    @Operation(operationId = "getCurrentAnalysis")
    public ResponseEntity<AnalysisResponse> current(
        @RequestParam(required = false) LocalDate month,
        @RequestParam(required = false) CurrencyCode currency
    ) {
        return ResponseEntity.ok(analysisService.current(CurrentUser.currentUserId(), currency, month));
    }

    @GetMapping
    @Operation(operationId = "listAnalysisHistory")
    public ResponseEntity<AnalysisPage> history(
        @RequestParam(required = false) String cursor,
        @RequestParam(defaultValue = "25") int pageSize
    ) {
        return ResponseEntity.ok(analysisService.history(CurrentUser.currentUserId(), cursor, pageSize));
    }

    @PostMapping("/generate")
    @Operation(operationId = "generateAnalysis")
    public ResponseEntity<AnalysisResponse> generate(@Valid @RequestBody GenerateRequest request) {
        return ResponseEntity.ok(analysisService.generate(CurrentUser.currentUserId(), request.currency()));
    }

    @PostMapping("/{analysisId}/applications")
    @Operation(operationId = "applyAnalysisSuggestions")
    public ResponseEntity<ApplicationResult> apply(
        @PathVariable Long analysisId,
        @RequestHeader("Idempotency-Key") String requestId,
        @Valid @RequestBody ApplicationRequest request
    ) {
        return ResponseEntity.ok(applicationService.apply(
            CurrentUser.currentUserId(), analysisId, requestId, request));
    }
}
