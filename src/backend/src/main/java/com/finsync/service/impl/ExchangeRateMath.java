package com.finsync.service.impl;

import com.finsync.entity.enums.CurrencyCode;
import com.finsync.exception.ApiException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Deterministic validation and reference conversion helpers for currency exchange rates. */
public final class ExchangeRateMath {
    private static final BigDecimal MAX_RATE = new BigDecimal("9999999999999.999999");
    private static final int RATE_SCALE = 6;

    private ExchangeRateMath() {}

    public static BigDecimal validateRate(BigDecimal rawRate) {
        if (rawRate == null) {
            throw ApiException.invalid("rate", "Exchange rate is required");
        }
        BigDecimal normalized = rawRate.stripTrailingZeros();
        if (normalized.signum() <= 0) {
            throw ApiException.invalid("rate", "Exchange rate must be greater than zero");
        }
        if (Math.max(0, normalized.scale()) > RATE_SCALE) {
            throw ApiException.invalid("rate", "Exchange rate supports at most 6 decimal places");
        }
        if (normalized.compareTo(MAX_RATE) > 0) {
            throw ApiException.invalid("rate", "Exchange rate exceeds supported numeric precision");
        }
        return rawRate.setScale(RATE_SCALE, RoundingMode.UNNECESSARY);
    }

    public static String formatRate(BigDecimal rate) {
        return (rate == null ? BigDecimal.ZERO : rate)
                .setScale(RATE_SCALE, RoundingMode.HALF_UP)
                .toPlainString();
    }

    public static BigDecimal convertDirect(BigDecimal amount, CurrencyCode targetCurrency, BigDecimal directRate) {
        int targetScale = MoneyValidation.allowedScale(targetCurrency);
        return amount.multiply(directRate)
                .setScale(targetScale, RoundingMode.HALF_UP)
                .setScale(2, RoundingMode.UNNECESSARY);
    }

    public static BigDecimal convertInverse(BigDecimal amount, CurrencyCode targetCurrency, BigDecimal inverseRate) {
        int targetScale = MoneyValidation.allowedScale(targetCurrency);
        return amount.divide(inverseRate, targetScale, RoundingMode.HALF_UP)
                .setScale(2, RoundingMode.UNNECESSARY);
    }

    public static BigDecimal invertRate(BigDecimal directRate) {
        return BigDecimal.ONE.divide(directRate, RATE_SCALE, RoundingMode.HALF_UP);
    }
}
