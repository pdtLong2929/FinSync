package com.finsync.dto;

import com.finsync.entity.enums.CurrencyCode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ExchangeRateDtos {
    private ExchangeRateDtos() {}

    public record UpdateExchangeRateRequest(
            @NotNull CurrencyCode baseCurrency,
            @NotNull CurrencyCode targetCurrency,
            @NotNull @Positive BigDecimal rate,
            @Size(max = 100) String source,
            @Size(max = 500) String note
    ) {}

    public record ExchangeRateResponse(
            UUID id,
            CurrencyCode baseCurrency,
            CurrencyCode targetCurrency,
            String rate,
            String source,
            Instant effectiveAt,
            UUID updatedByAdminId,
            String updatedByAdminEmail,
            String note,
            Instant createdAt
    ) {}

    public record ExchangeRateOverviewResponse(
            List<ExchangeRateResponse> currentRates,
            List<ExchangeRateResponse> history
    ) {}

    public record CurrencyConvertResponse(
            CurrencyCode fromCurrency,
            CurrencyCode toCurrency,
            String originalAmount,
            String convertedAmount,
            String appliedRate,
            Instant rateEffectiveAt,
            String rateSource
    ) {}
}
