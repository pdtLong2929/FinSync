package com.finsync.analysis.service;

import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AnalysisScheduler {
    private static final Logger LOGGER = LoggerFactory.getLogger(AnalysisScheduler.class);

    private final JdbcTemplate jdbcTemplate;
    private final AnalysisService analysisService;

    public AnalysisScheduler(JdbcTemplate jdbcTemplate, AnalysisService analysisService) {
        this.jdbcTemplate = jdbcTemplate;
        this.analysisService = analysisService;
    }

    @Scheduled(cron = "0 0 * * * *")
    public void generateMonthlyAnalyses() {
        Instant now = Instant.now();
        List<Map<String, Object>> accounts = jdbcTemplate.queryForList("""
            SELECT id, time_zone, default_currency
            FROM users
            WHERE status = 'ACTIVE'
            """);
        for (Map<String, Object> account : accounts) {
            long userId = ((Number) account.get("id")).longValue();
            try {
                ZoneId zone = ZoneId.of((String) account.get("time_zone"));
                LocalDate plannedMonth = plannedMonthFor(now, zone);
                if (plannedMonth == null) continue;
                CurrencyCode currency = CurrencyCode.valueOf((String) account.get("default_currency"));
                analysisService.generateScheduled(userId, currency, plannedMonth);
            } catch (RuntimeException ex) {
                LOGGER.warn("Monthly financial analysis failed for user {}", userId, ex);
            }
        }

    }

    static LocalDate plannedMonthFor(Instant now, ZoneId accountZone) {
        LocalDate accountDate = now.atZone(accountZone).toLocalDate();
        return accountDate.getDayOfMonth() > 2
            ? null : accountDate.minusMonths(1).withDayOfMonth(1);
    }
}
