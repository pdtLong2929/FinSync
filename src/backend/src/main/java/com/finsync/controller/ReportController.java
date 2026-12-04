package com.finsync.controller;

import com.finsync.dto.ReportDtos.ExportedReportFile;
import com.finsync.dto.ReportDtos.GroupExpenseSummaryReportResponse;
import com.finsync.dto.ReportDtos.PersonalCashflowReportResponse;
import com.finsync.dto.ReportDtos.PersonalMomComparisonResponse;
import com.finsync.dto.ReportExportFormat;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reports;

    @GetMapping("/personal/cashflow")
    public PersonalCashflowReportResponse personalCashflow(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) CurrencyCode currencyCode
    ) {
        return reports.getPersonalCashflow(principal, fromDate, toDate, currencyCode);
    }

    @GetMapping("/personal/mom")
    public PersonalMomComparisonResponse personalMom(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam String month,
            @RequestParam(required = false) CurrencyCode currencyCode
    ) {
        return reports.getPersonalMomComparison(principal, month, currencyCode);
    }

    @GetMapping("/groups/{groupId}/summary")
    public GroupExpenseSummaryReportResponse groupSummary(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID groupId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return reports.getGroupExpenseSummary(principal, groupId, fromDate, toDate);
    }

    @GetMapping("/personal/export")
    public ResponseEntity<byte[]> exportPersonal(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) CurrencyCode currencyCode,
            @RequestParam(defaultValue = "PDF") ReportExportFormat format
    ) {
        return toBinaryResponse(reports.exportPersonalCashflow(principal, fromDate, toDate, currencyCode, format));
    }

    @GetMapping("/groups/{groupId}/export")
    public ResponseEntity<byte[]> exportGroup(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID groupId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "PDF") ReportExportFormat format
    ) {
        return toBinaryResponse(reports.exportGroupExpenseSummary(principal, groupId, fromDate, toDate, format));
    }

    private static ResponseEntity<byte[]> toBinaryResponse(ExportedReportFile file) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(file.contentType()));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(file.filename(), StandardCharsets.UTF_8)
                .build());
        headers.setCacheControl("no-store");
        return ResponseEntity.ok().headers(headers).body(file.content());
    }
}
