package com.finsync.service;

import com.finsync.dto.ExchangeRateDtos.CurrencyConvertResponse;
import com.finsync.dto.ExchangeRateDtos.ExchangeRateOverviewResponse;
import com.finsync.dto.ExchangeRateDtos.ExchangeRateResponse;
import com.finsync.dto.ExchangeRateDtos.UpdateExchangeRateRequest;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.security.SessionPrincipal;

import java.math.BigDecimal;
import java.util.List;

public interface ExchangeRateService {

    List<ExchangeRateResponse> listCurrentRates(SessionPrincipal principal);

    CurrencyConvertResponse convertReference(
            SessionPrincipal principal,
            CurrencyCode fromCurrency,
            CurrencyCode toCurrency,
            BigDecimal amount
    );

    ExchangeRateOverviewResponse getAdminOverview(
            SessionPrincipal principal,
            CurrencyCode baseCurrency,
            CurrencyCode targetCurrency
    );

    ExchangeRateResponse updateRate(SessionPrincipal principal, UpdateExchangeRateRequest request);
}
