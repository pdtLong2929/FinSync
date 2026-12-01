package com.finsync;

import com.finsync.entity.enums.BudgetPeriodType;
import com.finsync.exception.ApiException;
import com.finsync.service.impl.BudgetAndSavingsMath;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class BudgetAndSavingsMathTests {

    @Test
    void normalizesWeeklyAndMonthlyPeriodsAccurately() {
        var wednesday = BudgetAndSavingsMath.normalizePeriod(BudgetPeriodType.WEEKLY, LocalDate.of(2026, 12, 2));
        assertEquals(LocalDate.of(2026, 11, 30), wednesday.start());
        assertEquals(LocalDate.of(2026, 12, 6), wednesday.end());

        var monday = BudgetAndSavingsMath.normalizePeriod(BudgetPeriodType.WEEKLY, LocalDate.of(2026, 11, 30));
        assertEquals(LocalDate.of(2026, 11, 30), monday.start());
        assertEquals(LocalDate.of(2026, 12, 6), monday.end());

        var sunday = BudgetAndSavingsMath.normalizePeriod(BudgetPeriodType.WEEKLY, LocalDate.of(2026, 12, 6));
        assertEquals(LocalDate.of(2026, 11, 30), sunday.start());
        assertEquals(LocalDate.of(2026, 12, 6), sunday.end());

        var nonLeapFeb = BudgetAndSavingsMath.normalizePeriod(BudgetPeriodType.MONTHLY, LocalDate.of(2026, 2, 14));
        assertEquals(LocalDate.of(2026, 2, 1), nonLeapFeb.start());
        assertEquals(LocalDate.of(2026, 2, 28), nonLeapFeb.end());

        var leapFeb = BudgetAndSavingsMath.normalizePeriod(BudgetPeriodType.MONTHLY, LocalDate.of(2024, 2, 29));
        assertEquals(LocalDate.of(2024, 2, 1), leapFeb.start());
        assertEquals(LocalDate.of(2024, 2, 29), leapFeb.end());
    }

    @Test
    void computesUncappedPercentagesAndBudgetAlertLevels() {
        assertEquals(new BigDecimal("0.00"),
                BudgetAndSavingsMath.computePercentage(BigDecimal.ZERO, new BigDecimal("1000.00")));
        assertEquals(new BigDecimal("80.00"),
                BudgetAndSavingsMath.computePercentage(new BigDecimal("800.00"), new BigDecimal("1000.00")));
        assertEquals(new BigDecimal("133.33"),
                BudgetAndSavingsMath.computePercentage(new BigDecimal("400.00"), new BigDecimal("300.00")));

        assertEquals("OK", BudgetAndSavingsMath.determineBudgetAlertLevel(new BigDecimal("79.99")));
        assertEquals("WARNING", BudgetAndSavingsMath.determineBudgetAlertLevel(new BigDecimal("80.00")));
        assertEquals("WARNING", BudgetAndSavingsMath.determineBudgetAlertLevel(new BigDecimal("99.99")));
        assertEquals("EXCEEDED", BudgetAndSavingsMath.determineBudgetAlertLevel(new BigDecimal("100.00")));
        assertEquals("EXCEEDED", BudgetAndSavingsMath.determineBudgetAlertLevel(new BigDecimal("150.00")));
    }

    @Test
    void enforcesSavingsReservePreservationRules() {
        // Negative balance allowed when wallet has zero reserved savings
        assertDoesNotThrow(() -> BudgetAndSavingsMath.assertReservePreserved(
                new BigDecimal("-50000.00"), BigDecimal.ZERO));

        // Exact boundary allowed when newBalance == totalReserved
        assertDoesNotThrow(() -> BudgetAndSavingsMath.assertReservePreserved(
                new BigDecimal("200000.00"), new BigDecimal("200000.00")));

        // Violating reserve when totalReserved > 0 throws 422 SAVINGS_RESERVE_EXCEEDED
        ApiException ex = assertThrows(ApiException.class, () -> BudgetAndSavingsMath.assertReservePreserved(
                new BigDecimal("199999.00"), new BigDecimal("200000.00")));
        assertEquals(422, ex.getStatus());
        assertEquals("SAVINGS_RESERVE_EXCEEDED", ex.getCode());
    }
}
