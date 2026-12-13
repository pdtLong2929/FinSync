package com.finsync.finance.controller;

import com.finsync.finance.dto.WalletDtos.OverviewResponse;
import com.finsync.finance.service.WalletService;
import com.finsync.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/overview")
public class OverviewController {

    private final WalletService walletService;

    public OverviewController(WalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping
    @Operation(operationId = "getOverview")
    public ResponseEntity<OverviewResponse> overview(
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodStart,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate periodEnd
    ) {
        return ResponseEntity.ok(walletService.overview(CurrentUser.currentUserId(), periodStart, periodEnd));
    }
}
