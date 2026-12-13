package com.finsync.analysis.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class AnalysisPersistenceIntegrationTest {
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    void enforcesMonthCurrencyUniquenessAndRetainsConfirmedApplications() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUsername(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("""
            CREATE TABLE users (
                id BIGSERIAL PRIMARY KEY,
                email VARCHAR(255) NOT NULL,
                default_currency VARCHAR(3) NOT NULL,
                time_zone VARCHAR(64) NOT NULL,
                status VARCHAR(32) NOT NULL
            )
            """);
        jdbc.update("INSERT INTO users (id, email, default_currency, time_zone, status) " +
            "VALUES (1, 'user@example.test', 'VND', 'UTC', 'ACTIVE')");
        new ResourceDatabasePopulator(new ClassPathResource(
            "db/migration/V11__create_financial_analyses.sql")).execute(dataSource);

        LocalDate month = LocalDate.of(2026, 11, 1);
        insertAnalysis(jdbc, month);
        assertThrows(DataIntegrityViolationException.class, () -> insertAnalysis(jdbc, month));
        jdbc.update("""
            INSERT INTO financial_analysis_applications
                (analysis_id, generation_number, request_id, selected_suggestions, confirmed_over_income)
            VALUES (1, 1, '31102e6d-85fa-4a2d-a459-8a15b3c05df1', '[{"categoryId":7,"limit":"120"}]'::jsonb, TRUE)
            """);
        jdbc.update("UPDATE financial_analyses SET result_json = '{\"summary\":\"regenerated\"}'::jsonb " +
            "WHERE id = 1");

        assertEquals(1, jdbc.queryForObject(
            "SELECT COUNT(*) FROM financial_analysis_applications WHERE analysis_id = 1", Integer.class));
    }

    private static void insertAnalysis(JdbcTemplate jdbc, LocalDate month) {
        jdbc.update("""
            INSERT INTO financial_analyses
                (user_id, planned_month, currency_code, source, limited_history, generation_number,
                 input_snapshot, result_json, data_version)
            VALUES (1, ?, 'VND', 'AI', FALSE, 1, '{}'::jsonb, '{}'::jsonb, 'data-version')
            """, month);
    }
}
