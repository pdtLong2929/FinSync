package com.finsync.groups.service;

import com.finsync.finance.domain.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class ExpenseSplitCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal MAX_SHARES = new BigDecimal("1000000");

    public enum SplitMode {
        EQUAL,
        EXACT,
        PERCENTAGE,
        SHARES
    }

    public record SplitInput(Long memberId, String inputValue, int splitOrder) {
    }

    public record SplitAllocation(Long memberId, BigDecimal amount, BigDecimal inputValue, int splitOrder) {
    }

    public List<SplitAllocation> calculate(
        BigDecimal totalAmount,
        String currency,
        SplitMode mode,
        List<SplitInput> inputs
    ) {
        if (inputs == null || inputs.isEmpty()) {
            throw new IllegalArgumentException("At least one cost-bearing member is required.");
        }
        if (mode == null) {
            throw new IllegalArgumentException("Split mode is required.");
        }

        Money normalizedTotal = Money.of(currency, totalAmount);
        if (normalizedTotal.amount().signum() <= 0) {
            throw new IllegalArgumentException("Expense amount must be greater than zero.");
        }

        int scale = "VND".equals(normalizedTotal.currency()) ? 0 : 2;
        long totalMinor = normalizedTotal.amount().movePointRight(scale).longValueExact();

        List<SplitInput> ordered = new ArrayList<>(inputs);
        ordered.sort(Comparator.comparingInt(SplitInput::splitOrder).thenComparingLong(SplitInput::memberId));

        Set<Long> seenMembers = new HashSet<>();
        for (SplitInput input : ordered) {
            if (input.memberId() == null) {
                throw new IllegalArgumentException("Each split must reference a valid member.");
            }
            if (!seenMembers.add(input.memberId())) {
                throw new IllegalArgumentException("Duplicate member in expense splits.");
            }
        }

        return switch (mode) {
            case EQUAL -> splitEqual(totalMinor, scale, ordered);
            case EXACT -> splitExact(totalMinor, scale, normalizedTotal.currency(), ordered);
            case PERCENTAGE -> splitPercentage(totalMinor, scale, ordered);
            case SHARES -> splitShares(totalMinor, scale, ordered);
        };
    }

    private List<SplitAllocation> splitEqual(long totalMinor, int scale, List<SplitInput> ordered) {
        int n = ordered.size();
        long base = totalMinor / n;
        long remainder = totalMinor % n;

        List<SplitAllocation> result = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            long minor = base + (i < remainder ? 1 : 0);
            result.add(new SplitAllocation(
                ordered.get(i).memberId(),
                fromMinor(minor, scale),
                null,
                ordered.get(i).splitOrder()
            ));
        }
        return result;
    }

    private List<SplitAllocation> splitExact(
        long totalMinor,
        int scale,
        String currency,
        List<SplitInput> ordered
    ) {
        long sumMinor = 0;
        List<SplitAllocation> result = new ArrayList<>(ordered.size());
        for (SplitInput input : ordered) {
            BigDecimal val = parseNonNegativeDecimal(input.inputValue(), "Exact split amount");
            Money money = Money.of(currency, val);
            long minor = money.amount().movePointRight(scale).longValueExact();
            sumMinor += minor;
            result.add(new SplitAllocation(
                input.memberId(),
                money.amount(),
                money.amount(),
                input.splitOrder()
            ));
        }
        if (sumMinor != totalMinor) {
            throw new IllegalArgumentException("Exact split amounts must sum to the expense total.");
        }
        return result;
    }

    private List<SplitAllocation> splitPercentage(long totalMinor, int scale, List<SplitInput> ordered) {
        int n = ordered.size();
        long[] basisPoints = new long[n];
        BigDecimal[] rawPercentages = new BigDecimal[n];
        BigDecimal sumPct = BigDecimal.ZERO;

        for (int i = 0; i < n; i++) {
            BigDecimal pct = parseNonNegativeDecimal(ordered.get(i).inputValue(), "Percentage");
            if (pct.compareTo(HUNDRED) > 0) {
                throw new IllegalArgumentException("Percentage must be between 0 and 100.");
            }
            try {
                pct = pct.setScale(2, RoundingMode.UNNECESSARY);
            } catch (ArithmeticException ex) {
                throw new IllegalArgumentException("Percentage can have at most two decimal places.");
            }
            rawPercentages[i] = pct;
            sumPct = sumPct.add(pct);
            basisPoints[i] = pct.movePointRight(2).longValueExact();
        }
        if (sumPct.compareTo(HUNDRED) != 0) {
            throw new IllegalArgumentException("Percentages must total 100%.");
        }

        long[] allocated = allocateByWeights(totalMinor, basisPoints, 10_000L);
        List<SplitAllocation> result = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            result.add(new SplitAllocation(
                ordered.get(i).memberId(),
                fromMinor(allocated[i], scale),
                rawPercentages[i],
                ordered.get(i).splitOrder()
            ));
        }
        return result;
    }

    private List<SplitAllocation> splitShares(long totalMinor, int scale, List<SplitInput> ordered) {
        int n = ordered.size();
        long[] weights = new long[n];
        BigDecimal[] rawShares = new BigDecimal[n];
        long sumShares = 0;

        for (int i = 0; i < n; i++) {
            BigDecimal share = parseNonNegativeDecimal(ordered.get(i).inputValue(), "Share");
            try {
                share = share.setScale(0, RoundingMode.UNNECESSARY);
            } catch (ArithmeticException ex) {
                throw new IllegalArgumentException("Share must be a whole integer.");
            }
            if (share.compareTo(BigDecimal.ONE) < 0 || share.compareTo(MAX_SHARES) > 0) {
                throw new IllegalArgumentException("Share must be an integer from 1 to 1,000,000.");
            }
            rawShares[i] = share;
            weights[i] = share.longValueExact();
            sumShares += weights[i];
        }

        long[] allocated = allocateByWeights(totalMinor, weights, sumShares);
        List<SplitAllocation> result = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            result.add(new SplitAllocation(
                ordered.get(i).memberId(),
                fromMinor(allocated[i], scale),
                rawShares[i],
                ordered.get(i).splitOrder()
            ));
        }
        return result;
    }

    private static long[] allocateByWeights(long totalMinor, long[] weights, long weightSum) {
        int n = weights.length;
        long[] base = new long[n];
        long[] remainders = new long[n];
        long allocatedSum = 0;

        for (int i = 0; i < n; i++) {
            long product = totalMinor * weights[i];
            base[i] = product / weightSum;
            remainders[i] = product % weightSum;
            allocatedSum += base[i];
        }

        long left = totalMinor - allocatedSum;
        List<Integer> indices = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            indices.add(i);
        }
        indices.sort((a, b) -> {
            int cmp = Long.compare(remainders[b], remainders[a]);
            return cmp != 0 ? cmp : Integer.compare(a, b);
        });
        for (int k = 0; k < left; k++) {
            base[indices.get(k)] += 1;
        }
        return base;
    }

    private static BigDecimal parseNonNegativeDecimal(String raw, String label) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(label + " is required.");
        }
        try {
            BigDecimal value = new BigDecimal(raw.trim());
            if (value.signum() < 0) {
                throw new IllegalArgumentException(label + " must be non-negative.");
            }
            return value;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(label + " is invalid.");
        }
    }

    private static BigDecimal fromMinor(long minor, int scale) {
        return BigDecimal.valueOf(minor, scale);
    }
}
