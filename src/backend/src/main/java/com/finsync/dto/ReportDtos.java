package com.finsync.dto;

import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.GroupMemberStatus;
import com.finsync.entity.enums.TransactionType;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ReportDtos {
    private ReportDtos() {}

    public record CategoryBreakdownItem(
            UUID categoryId,
            String categoryName,
            String colorKey,
            String iconKey,
            String amount,
            String sharePercent,
            long transactionCount
    ) {}

    public record DailyCashflowPoint(
            LocalDate date,
            String income,
            String expense,
            String net
    ) {}

    public record CurrencyCashflowReport(
            CurrencyCode currencyCode,
            String totalIncome,
            String totalExpense,
            String netCashflow,
            long transactionCount,
            List<CategoryBreakdownItem> expenseByCategory,
            List<CategoryBreakdownItem> incomeByCategory,
            List<DailyCashflowPoint> dailySeries
    ) {}

    public record PersonalCashflowReportResponse(
            LocalDate fromDate,
            LocalDate toDate,
            List<CurrencyCashflowReport> currencies
    ) {}

    public record CategoryMomComparison(
            UUID categoryId,
            String categoryName,
            TransactionType type,
            String currentAmount,
            String previousAmount,
            String delta,
            String growthPercent
    ) {}

    public record PersonalMomComparisonResponse(
            String month,
            String previousMonth,
            CurrencyCode currencyCode,
            String currentIncome,
            String previousIncome,
            String incomeDelta,
            String incomeGrowthPercent,
            String currentExpense,
            String previousExpense,
            String expenseDelta,
            String expenseGrowthPercent,
            String currentNet,
            String previousNet,
            String netDelta,
            List<CategoryMomComparison> categoryComparisons
    ) {}

    public record GroupMemberReportItem(
            UUID memberId,
            String displayName,
            GroupMemberStatus status,
            boolean guest,
            String paidOutOfPocket,
            String totalShare,
            String fundContributed,
            String fundRefunded,
            String settlementsPaid,
            String settlementsReceived,
            String currentNetBalance
    ) {}

    public record GroupExpenseSummaryReportResponse(
            UUID groupId,
            String groupName,
            CurrencyCode currencyCode,
            LocalDate fromDate,
            LocalDate toDate,
            String totalExpenses,
            String membersFundedTotal,
            String groupFundTotal,
            long expenseCount,
            String totalFundContributions,
            String totalFundRefunds,
            String currentFundBalance,
            String totalSettlementsRecorded,
            long settlementCount,
            List<CategoryBreakdownItem> byCategory,
            List<GroupMemberReportItem> byMember
    ) {}

    public record ExportedReportFile(
            String filename,
            String contentType,
            byte[] content
    ) {}
}
