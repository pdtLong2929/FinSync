package com.finsync.finance.controller;

import com.finsync.finance.dto.ReportDtos.CategoryReportResponse;
import com.finsync.finance.dto.ReportDtos.CompareReportResponse;
import com.finsync.finance.dto.ReportDtos.TrendReportResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionPageResponse;
import com.finsync.finance.service.ReportService;
import com.finsync.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/categories")
    @Operation(operationId = "getCategoryReport")
    public ResponseEntity<CategoryReportResponse> categories(
        @RequestParam String currency,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) Long categoryId
    ) {
        return ResponseEntity.ok(
            reportService.getCategoryReport(CurrentUser.currentUserId(), currency, from, to, categoryId)
        );
    }

    @GetMapping("/compare")
    @Operation(operationId = "getCompareReport")
    public ResponseEntity<CompareReportResponse> compare(
        @RequestParam String currency,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(
            reportService.getCompareReport(CurrentUser.currentUserId(), currency, from, to)
        );
    }

    @GetMapping("/trend")
    @Operation(operationId = "getTrendReport")
    public ResponseEntity<TrendReportResponse> trend(
        @RequestParam String currency,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(
            reportService.getTrendReport(CurrentUser.currentUserId(), currency, from, to)
        );
    }

    @GetMapping("/drilldown")
    @Operation(operationId = "getReportDrilldown")
    public ResponseEntity<TransactionPageResponse> drillDown(
        @RequestParam String currency,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @RequestParam(required = false) Long categoryId
    ) {
        return ResponseEntity.ok(
            reportService.getDrillDown(CurrentUser.currentUserId(), currency, from, to, categoryId)
        );
    }
}
