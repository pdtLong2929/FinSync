package com.finsync.finance.domain;

import java.math.BigDecimal;
import java.util.Locale;

public record Money(String currency, BigDecimal amount) {
    public Money {
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("Currency is required.");
        }
        if (amount == null) {
            throw new IllegalArgumentException("Amount is required.");
        }

        String normalized = currency.trim().toUpperCase(Locale.ROOT);
        if (!"VND".equals(normalized) && !"USD".equals(normalized)) {
            throw new IllegalArgumentException("Unsupported currency: " + currency);
        }

        int scale = "VND".equals(normalized) ? 0 : 2;
        BigDecimal normalizedAmount = amount.setScale(scale, java.math.RoundingMode.UNNECESSARY);
        if (normalizedAmount.compareTo(BigDecimal.ZERO) < 0) {
            // Negative balances are preserved for credit-card style accounts and funded group behavior.
        }

        currency = normalized;
        amount = normalizedAmount;
    }

    public static Money of(String currency, BigDecimal amount) {
        return new Money(currency, amount);
    }
}
