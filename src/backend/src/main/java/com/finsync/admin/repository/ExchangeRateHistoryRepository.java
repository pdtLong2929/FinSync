package com.finsync.admin.repository;

import com.finsync.admin.entity.ExchangeRateHistoryEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExchangeRateHistoryRepository extends JpaRepository<ExchangeRateHistoryEntity, Long> {
    Optional<ExchangeRateHistoryEntity> findTopByBaseCurrencyAndQuoteCurrencyOrderByCreatedAtDescIdDesc(
        String baseCurrency,
        String quoteCurrency
    );

    List<ExchangeRateHistoryEntity> findTop10ByOrderByCreatedAtDescIdDesc();
}
