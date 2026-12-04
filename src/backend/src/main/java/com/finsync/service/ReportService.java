package com.finsync.service;

import com.finsync.dto.ReportDtos.ExportedReportFile;
import com.finsync.dto.ReportDtos.GroupExpenseSummaryReportResponse;
import com.finsync.dto.ReportDtos.PersonalCashflowReportResponse;
import com.finsync.dto.ReportDtos.PersonalMomComparisonResponse;
import com.finsync.dto.ReportExportFormat;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.security.SessionPrincipal;

import java.time.LocalDate;
import java.util.UUID;

public interface ReportService {

    PersonalCashflowReportResponse getPersonalCashflow(SessionPrincipal principal,
                                                       LocalDate fromDate,
                                                       LocalDate toDate,
                                                       CurrencyCode currencyCode);

    PersonalMomComparisonResponse getPersonalMomComparison(SessionPrincipal principal,
                                                           String month,
                                                           CurrencyCode currencyCode);

    GroupExpenseSummaryReportResponse getGroupExpenseSummary(SessionPrincipal principal,
                                                             UUID groupId,
                                                             LocalDate fromDate,
                                                             LocalDate toDate);

    ExportedReportFile exportPersonalCashflow(SessionPrincipal principal,
                                              LocalDate fromDate,
                                              LocalDate toDate,
                                              CurrencyCode currencyCode,
                                              ReportExportFormat format);

    ExportedReportFile exportGroupExpenseSummary(SessionPrincipal principal,
                                                 UUID groupId,
                                                 LocalDate fromDate,
                                                 LocalDate toDate,
                                                 ReportExportFormat format);
}
