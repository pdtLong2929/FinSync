package com.finsync.controller;

import com.finsync.dto.ExchangeRateDtos.CurrencyConvertResponse;
import com.finsync.dto.ExchangeRateDtos.ExchangeRateResponse;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.ExchangeRateService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/exchange-rates")
@RequiredArgsConstructor
public class ExchangeRateController {

    private final ExchangeRateService exchangeRates;

    @GetMapping
    public List<ExchangeRateResponse> listCurrent(@AuthenticationPrincipal SessionPrincipal principal) {
        return exchangeRates.listCurrentRates(principal);
    }

    @GetMapping("/convert")
    public CurrencyConvertResponse convert(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam CurrencyCode from,
            @RequestParam CurrencyCode to,
            @RequestParam BigDecimal amount
    ) {
        return exchangeRates.convertReference(principal, from, to, amount);
    }
}
