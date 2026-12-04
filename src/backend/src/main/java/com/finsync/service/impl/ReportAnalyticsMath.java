package com.finsync.service.impl;

import com.finsync.exception.ApiException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

/** Deterministic date-range validation, percentage share, and MoM growth rate calculations. */
public final class ReportAnalyticsMath {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private ReportAnalyticsMath() {}

    public static void validateDateRange(LocalDate fromDate, LocalDate toDate, boolean bothRequired) {
        if (bothRequired) {
            if (fromDate == null) {
                throw ApiException.invalid("fromDate", "fromDate is required");
            }
            if (toDate == null) {
                throw ApiException.invalid("toDate", "toDate is required");
            }
        }
        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            throw ApiException.invalid("toDate", "toDate must be on or after fromDate");
        }
    }

    public static YearMonth parseYearMonth(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.invalid("month", "month is required in YYYY-MM format");
        }
        try {
            return YearMonth.parse(raw.trim());
        } catch (DateTimeParseException ex) {
            throw ApiException.invalid("month", "month must follow YYYY-MM format");
        }
    }

    public static String computeSharePercent(BigDecimal part, BigDecimal total) {
        if (total == null || total.signum() <= 0 || part == null || part.signum() <= 0) {
            return "0.00";
        }
        return part.multiply(HUNDRED).divide(total, 2, RoundingMode.HALF_UP).toPlainString();
    }

    /**
     * Computes percentage growth between previous and current periods.
     * Per database_design.md §4.2, returns null when previous == 0 so callers do not fabricate division by zero.
     */
    public static String computeGrowthPercent(BigDecimal current, BigDecimal previous) {
        if (previous == null || previous.signum() == 0) {
            return null;
        }
        BigDecimal safeCurrent = current == null ? BigDecimal.ZERO : current;
        BigDecimal delta = safeCurrent.subtract(previous);
        return delta.multiply(HUNDRED)
                .divide(previous, 2, RoundingMode.HALF_UP)
                .toPlainString();
    }
}
