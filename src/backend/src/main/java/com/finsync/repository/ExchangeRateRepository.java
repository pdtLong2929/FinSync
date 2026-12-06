package com.finsync.repository;

import com.finsync.entity.ExchangeRate;
import com.finsync.entity.enums.CurrencyCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, UUID> {

    List<ExchangeRate> findByBaseCurrencyAndTargetCurrencyOrderByEffectiveAtDescCreatedAtDescIdDesc(
            CurrencyCode baseCurrency,
            CurrencyCode targetCurrency
    );

    List<ExchangeRate> findAllByOrderByEffectiveAtDescCreatedAtDescIdDesc();

    Optional<ExchangeRate> findFirstByBaseCurrencyAndTargetCurrencyOrderByEffectiveAtDescCreatedAtDescIdDesc(
            CurrencyCode baseCurrency,
            CurrencyCode targetCurrency
    );
}
