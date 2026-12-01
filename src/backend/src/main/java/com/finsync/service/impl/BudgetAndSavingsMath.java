package com.finsync.service.impl;

import com.finsync.entity.enums.BudgetPeriodType;
import com.finsync.exception.ApiException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Deterministic period normalization, percentage math, and savings reserve invariants. */
public final class BudgetAndSavingsMath {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal WARNING_THRESHOLD = new BigDecimal("80.00");

    private BudgetAndSavingsMath() {}

    public record PeriodRange(LocalDate start, LocalDate end) {}

    public static PeriodRange normalizePeriod(BudgetPeriodType periodType, LocalDate referenceDate) {
        if (periodType == null) {
            throw ApiException.invalid("periodType", "periodType is required");
        }
        if (referenceDate == null) {
            throw ApiException.invalid("referenceDate", "referenceDate is required");
        }
        if (periodType == BudgetPeriodType.WEEKLY) {
            LocalDate start = referenceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            return new PeriodRange(start, start.plusDays(6));
        }
        LocalDate start = referenceDate.withDayOfMonth(1);
        LocalDate end = referenceDate.withDayOfMonth(referenceDate.lengthOfMonth());
        return new PeriodRange(start, end);
    }

    /** Returns uncapped percentage (can exceed 100.00 when spending or savings exceeds target). */
    public static BigDecimal computePercentage(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.signum() <= 0) {
            throw new IllegalArgumentException("denominator must be positive");
        }
        BigDecimal safeNumerator = numerator == null ? BigDecimal.ZERO : numerator;
        return safeNumerator.multiply(HUNDRED).divide(denominator, 2, RoundingMode.HALF_UP);
    }

    public static String determineBudgetAlertLevel(BigDecimal usagePercent) {
        if (usagePercent.compareTo(HUNDRED) >= 0) {
            return "EXCEEDED";
        }
        if (usagePercent.compareTo(WARNING_THRESHOLD) >= 0) {
            return "WARNING";
        }
        return "OK";
    }

    /**
     * Enforces database_design.md §4.5: whenever totalReserved > 0, wallet balance must remain >= totalReserved.
     * When totalReserved == 0, negative wallet balances remain permitted for personal expenses/opening credit cards.
     */
    public static void assertReservePreserved(BigDecimal newWalletBalance, BigDecimal totalReserved) {
        if (totalReserved != null && totalReserved.signum() > 0 && newWalletBalance.compareTo(totalReserved) < 0) {
            throw new ApiException(422, "SAVINGS_RESERVE_EXCEEDED",
                    "Operation would reduce wallet balance below total savings reserved in this wallet");
        }
    }
}
