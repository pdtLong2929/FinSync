package com.finsync.service.impl;

import com.finsync.dto.ExchangeRateDtos.CurrencyConvertResponse;
import com.finsync.dto.ExchangeRateDtos.ExchangeRateOverviewResponse;
import com.finsync.dto.ExchangeRateDtos.ExchangeRateResponse;
import com.finsync.dto.ExchangeRateDtos.UpdateExchangeRateRequest;
import com.finsync.entity.ExchangeRate;
import com.finsync.entity.User;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.UserRole;
import com.finsync.exception.ApiException;
import com.finsync.repository.ExchangeRateRepository;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.ExchangeRateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ExchangeRateServiceImpl implements ExchangeRateService {

    private final GroupAccessSupport access;
    private final PersonalBalanceSupport balanceSupport;
    private final ExchangeRateRepository exchangeRates;

    @Override
    @Transactional(readOnly = true)
    public List<ExchangeRateResponse> listCurrentRates(SessionPrincipal principal) {
        access.requireActiveUser(principal);
        return latestPerPair(exchangeRates.findAllByOrderByEffectiveAtDescCreatedAtDescIdDesc());
    }

    @Override
    @Transactional(readOnly = true)
    public CurrencyConvertResponse convertReference(
            SessionPrincipal principal,
            CurrencyCode fromCurrency,
            CurrencyCode toCurrency,
            BigDecimal amount
    ) {
        access.requireActiveUser(principal);
        if (fromCurrency == null) {
            throw ApiException.invalid("from", "Source currency is required");
        }
        if (toCurrency == null) {
            throw ApiException.invalid("to", "Target currency is required");
        }
        BigDecimal validatedAmount = MoneyValidation.requirePositiveAmount(amount, fromCurrency, "amount");

        if (fromCurrency == toCurrency) {
            BigDecimal identity = ExchangeRateMath.convertDirect(validatedAmount, toCurrency, BigDecimal.ONE);
            return new CurrencyConvertResponse(
                    fromCurrency,
                    toCurrency,
                    MoneyValidation.format(validatedAmount),
                    MoneyValidation.format(identity),
                    ExchangeRateMath.formatRate(BigDecimal.ONE),
                    Instant.now(),
                    "IDENTITY"
            );
        }

        Optional<ExchangeRate> direct = exchangeRates
                .findFirstByBaseCurrencyAndTargetCurrencyOrderByEffectiveAtDescCreatedAtDescIdDesc(
                        fromCurrency, toCurrency);
        if (direct.isPresent()) {
            ExchangeRate rate = direct.get();
            BigDecimal converted = ExchangeRateMath.convertDirect(validatedAmount, toCurrency, rate.getRate());
            return new CurrencyConvertResponse(
                    fromCurrency,
                    toCurrency,
                    MoneyValidation.format(validatedAmount),
                    MoneyValidation.format(converted),
                    ExchangeRateMath.formatRate(rate.getRate()),
                    rate.getEffectiveAt(),
                    rate.getSource()
            );
        }

        ExchangeRate inverse = exchangeRates
                .findFirstByBaseCurrencyAndTargetCurrencyOrderByEffectiveAtDescCreatedAtDescIdDesc(
                        toCurrency, fromCurrency)
                .orElseThrow(() -> new ApiException(404, "EXCHANGE_RATE_NOT_FOUND",
                        "No reference exchange rate configured for " + fromCurrency + " to " + toCurrency));

        BigDecimal converted = ExchangeRateMath.convertInverse(validatedAmount, toCurrency, inverse.getRate());
        BigDecimal displayRate = ExchangeRateMath.invertRate(inverse.getRate());
        return new CurrencyConvertResponse(
                fromCurrency,
                toCurrency,
                MoneyValidation.format(validatedAmount),
                MoneyValidation.format(converted),
                ExchangeRateMath.formatRate(displayRate),
                inverse.getEffectiveAt(),
                inverse.getSource() + " (INVERSE)"
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ExchangeRateOverviewResponse getAdminOverview(
            SessionPrincipal principal,
            CurrencyCode baseCurrency,
            CurrencyCode targetCurrency
    ) {
        User user = access.requireActiveUser(principal);
        if (user.getRole() != UserRole.ADMIN) {
            throw new ApiException(403, "ADMIN_REQUIRED", "Administrator role is required");
        }

        List<ExchangeRate> allDesc = exchangeRates.findAllByOrderByEffectiveAtDescCreatedAtDescIdDesc();
        List<ExchangeRateResponse> currentRates = latestPerPair(allDesc);

        List<ExchangeRate> filtered;
        if (baseCurrency != null && targetCurrency != null) {
            filtered = exchangeRates
                    .findByBaseCurrencyAndTargetCurrencyOrderByEffectiveAtDescCreatedAtDescIdDesc(
                            baseCurrency, targetCurrency);
        } else {
            filtered = allDesc.stream()
                    .filter(r -> baseCurrency == null || r.getBaseCurrency() == baseCurrency)
                    .filter(r -> targetCurrency == null || r.getTargetCurrency() == targetCurrency)
                    .toList();
        }
        List<ExchangeRateResponse> history = filtered.stream()
                .map(ExchangeRateServiceImpl::toResponse)
                .toList();
        return new ExchangeRateOverviewResponse(currentRates, history);
    }

    @Override
    @Transactional
    public ExchangeRateResponse updateRate(SessionPrincipal principal, UpdateExchangeRateRequest request) {
        User admin = balanceSupport.lockActiveUser(principal);
        if (admin.getRole() != UserRole.ADMIN) {
            throw new ApiException(403, "ADMIN_REQUIRED", "Administrator role is required");
        }
        if (request == null) {
            throw ApiException.invalid("body", "Request body is required");
        }
        if (request.baseCurrency() == request.targetCurrency()) {
            throw ApiException.invalid("targetCurrency", "Base and target currencies must differ");
        }
        BigDecimal validatedRate = ExchangeRateMath.validateRate(request.rate());
        String source = (request.source() == null || request.source().isBlank())
                ? "ADMIN_MANUAL"
                : request.source().trim();
        String note = (request.note() == null || request.note().isBlank())
                ? null
                : request.note().trim();

        ExchangeRate entry = new ExchangeRate();
        entry.setBaseCurrency(request.baseCurrency());
        entry.setTargetCurrency(request.targetCurrency());
        entry.setRate(validatedRate);
        entry.setSource(source);
        entry.setEffectiveAt(Instant.now());
        entry.setUpdatedByAdmin(admin);
        entry.setNote(note);

        ExchangeRate saved = exchangeRates.saveAndFlush(entry);
        return toResponse(saved);
    }

    private static List<ExchangeRateResponse> latestPerPair(List<ExchangeRate> orderedDesc) {
        Map<String, ExchangeRateResponse> latest = new LinkedHashMap<>();
        for (ExchangeRate row : orderedDesc) {
            String key = row.getBaseCurrency().name() + "->" + row.getTargetCurrency().name();
            latest.putIfAbsent(key, toResponse(row));
        }
        return new ArrayList<>(latest.values());
    }

    private static ExchangeRateResponse toResponse(ExchangeRate r) {
        User admin = r.getUpdatedByAdmin();
        return new ExchangeRateResponse(
                r.getId(),
                r.getBaseCurrency(),
                r.getTargetCurrency(),
                ExchangeRateMath.formatRate(r.getRate()),
                r.getSource(),
                r.getEffectiveAt(),
                admin != null ? admin.getId() : null,
                admin != null ? admin.getEmail() : null,
                r.getNote(),
                r.getCreatedAt()
        );
    }
}
