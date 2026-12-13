package com.finsync.groups.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.finsync.groups.service.ExpenseSplitCalculator.SplitAllocation;
import com.finsync.groups.service.ExpenseSplitCalculator.SplitInput;
import com.finsync.groups.service.ExpenseSplitCalculator.SplitMode;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExpenseSplitCalculatorUnitTest {

    private final ExpenseSplitCalculator calculator = new ExpenseSplitCalculator();

    @Test
    void distributesEqualRemainderDeterministicallyBySplitOrder() {
        List<SplitAllocation> result = calculator.calculate(
            new BigDecimal("10.00"),
            "USD",
            SplitMode.EQUAL,
            List.of(
                new SplitInput(1L, null, 0),
                new SplitInput(2L, null, 1),
                new SplitInput(3L, null, 2)
            )
        );

        assertEquals(new BigDecimal("3.34"), result.get(0).amount());
        assertEquals(new BigDecimal("3.33"), result.get(1).amount());
        assertEquals(new BigDecimal("3.33"), result.get(2).amount());
    }

    @Test
    void validatesExactPercentageAndSharesModesWithConservation() {
        List<SplitAllocation> exact = calculator.calculate(
            new BigDecimal("100"),
            "VND",
            SplitMode.EXACT,
            List.of(new SplitInput(1L, "40", 0), new SplitInput(2L, "60", 1))
        );
        assertEquals(new BigDecimal("40"), exact.get(0).amount());
        assertEquals(new BigDecimal("60"), exact.get(1).amount());

        List<SplitAllocation> pct = calculator.calculate(
            new BigDecimal("101"),
            "VND",
            SplitMode.PERCENTAGE,
            List.of(new SplitInput(1L, "50.00", 0), new SplitInput(2L, "50.00", 1))
        );
        assertEquals(new BigDecimal("101"), pct.get(0).amount().add(pct.get(1).amount()));

        List<SplitAllocation> shares = calculator.calculate(
            new BigDecimal("100"),
            "VND",
            SplitMode.SHARES,
            List.of(new SplitInput(1L, "1", 0), new SplitInput(2L, "3", 1))
        );
        assertEquals(new BigDecimal("25"), shares.get(0).amount());
        assertEquals(new BigDecimal("75"), shares.get(1).amount());

        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
            new BigDecimal("100"),
            "VND",
            SplitMode.PERCENTAGE,
            List.of(new SplitInput(1L, "50.123", 0), new SplitInput(2L, "49.877", 1))
        ));

        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(
            new BigDecimal("100"),
            "VND",
            SplitMode.SHARES,
            List.of(new SplitInput(1L, "0", 0))
        ));
    }
}
