package com.finsync.finance.dto;

import java.util.List;

public final class ReportDtos {
    private ReportDtos() {
    }

    public record CategoryReportItem(
        Long categoryId,
        String categoryName,
        String total,
        String currency
    ) {
    }

    public record CategoryReportResponse(List<CategoryReportItem> items) {
    }

    public record CompareReportResponse(
        String current,
        String previous,
        String currency,
        Double growthPercent
    ) {
    }

    public record TrendItem(
        String month,
        String income,
        String expense,
        String currency
    ) {
    }

    public record TrendReportResponse(List<TrendItem> items) {
    }
}
