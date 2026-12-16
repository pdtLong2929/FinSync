package com.finsync.analysis.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.finsync.analysis.client.AiServiceClient;
import com.finsync.analysis.dto.AnalysisDtos.ApplicationRequest;
import com.finsync.analysis.dto.AnalysisDtos.SelectedSuggestion;
import com.finsync.analysis.entity.FinancialAnalysisEntity;
import com.finsync.analysis.repository.FinancialAnalysisRepository;
import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.dto.WalletDtos.MoneyValue;
import com.finsync.finance.repository.WalletRepository;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.server.ResponseStatusException;

class AnalysisServiceTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void schedulesThePreviousMonthUsingEachAccountsTimeZone() {
        Instant sameInstant = Instant.parse("2026-12-01T01:00:00Z");

        assertEquals(LocalDate.of(2026, 11, 1),
            AnalysisScheduler.plannedMonthFor(sameInstant, ZoneId.of("Asia/Ho_Chi_Minh")));
        assertEquals(null,
            AnalysisScheduler.plannedMonthFor(sameInstant, ZoneId.of("America/Los_Angeles")));
        assertEquals(LocalDate.of(2026, 11, 1),
            AnalysisScheduler.plannedMonthFor(
                Instant.parse("2026-12-02T08:00:00Z"), ZoneId.of("America/Los_Angeles")));
    }

    @Test
    void doesNotPersistAnAnalysisWhenThePlannedMonthHasNoEligibleData() {
        FinancialAnalysisRepository analyses = mock(FinancialAnalysisRepository.class);
        WalletRepository wallets = mock(WalletRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AiServiceClient ai = mock(AiServiceClient.class);
        when(wallets.lockActiveUser(1L)).thenReturn(Optional.of(1L));
        when(wallets.findActiveTimeZone(1L)).thenReturn(Optional.of("UTC"));
        when(analyses.findByUserIdAndPlannedMonthAndCurrency(eq(1L), any(), eq("VND")))
            .thenReturn(Optional.empty());
        stubEmptyAggregates(jdbc);

        AnalysisService service = new AnalysisService(
            analyses, wallets, jdbc, ai, new AnalysisFallbackService(objectMapper), objectMapper);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.generate(1L, CurrencyCode.VND));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, error.getStatusCode());
        verify(ai, never()).generate(any());
        verify(analyses, never()).saveAndFlush(any());
    }

    @Test
    void sendsOnlyAggregatesToThePrivateProviderAndPersistsValidatedOutput() throws Exception {
        FinancialAnalysisRepository analyses = mock(FinancialAnalysisRepository.class);
        WalletRepository wallets = mock(WalletRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AiServiceClient ai = mock(AiServiceClient.class);
        when(wallets.lockActiveUser(1L)).thenReturn(Optional.of(1L));
        when(wallets.findActiveTimeZone(1L)).thenReturn(Optional.of("UTC"));
        when(analyses.findByUserIdAndPlannedMonthAndCurrency(eq(1L), any(), eq("VND")))
            .thenReturn(Optional.empty());
        stubEligibleData(jdbc, false);
        ObjectNode candidate = objectMapper.createObjectNode()
            .put("summary", "Monthly spending remained available for review.");
        candidate.putArray("anomalies");
        candidate.putArray("budgetSuggestions");
        candidate.putArray("goalAssessments");
        when(ai.generate(any())).thenAnswer(invocation -> {
            Map<String, Object> input = invocation.getArgument(0);
            String payload = objectMapper.valueToTree(input).toString();
            assertEquals(false, payload.contains("transaction note"));
            assertEquals(false, payload.contains("wallet owner"));
            assertEquals(false, payload.contains("person@example.test"));
            return candidate;
        });
        when(analyses.saveAndFlush(any(FinancialAnalysisEntity.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        AnalysisService service = new AnalysisService(
            analyses, wallets, jdbc, ai, new AnalysisFallbackService(objectMapper), objectMapper);

        var result = service.generate(1L, CurrencyCode.VND);

        assertEquals("AI", result.source());
        assertEquals(1, result.generationNumber());
        verify(analyses).saveAndFlush(any(FinancialAnalysisEntity.class));
    }

    @Test
    void regeneratesTheExistingUserMonthCurrencyRowInsteadOfCreatingAnother() throws Exception {
        FinancialAnalysisRepository analyses = mock(FinancialAnalysisRepository.class);
        WalletRepository wallets = mock(WalletRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AiServiceClient ai = mock(AiServiceClient.class);
        when(wallets.lockActiveUser(1L)).thenReturn(Optional.of(1L));
        when(wallets.findActiveTimeZone(1L)).thenReturn(Optional.of("UTC"));
        stubEligibleData(jdbc, false);
        LocalDate month = LocalDate.now(ZoneId.of("UTC")).minusMonths(1).withDayOfMonth(1);
        FinancialAnalysisEntity existing = new FinancialAnalysisEntity(
            1L, month, "VND", "BASIC", true, 1, objectMapper.createObjectNode(),
            objectMapper.createObjectNode().put("summary", "Previous analysis."),
            "previous-version", Instant.now());
        when(analyses.findByUserIdAndPlannedMonthAndCurrency(1L, month, "VND"))
            .thenReturn(Optional.of(existing));
        ObjectNode candidate = objectMapper.createObjectNode().put("summary", "Updated analysis.");
        candidate.putArray("anomalies");
        candidate.putArray("budgetSuggestions");
        candidate.putArray("goalAssessments");
        when(ai.generate(any())).thenReturn(candidate);
        when(analyses.saveAndFlush(any(FinancialAnalysisEntity.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        AnalysisService service = new AnalysisService(
            analyses, wallets, jdbc, ai, new AnalysisFallbackService(objectMapper), objectMapper);

        var response = service.generate(1L, CurrencyCode.VND);

        assertEquals(2, response.generationNumber());
        assertEquals("Updated analysis.", response.result().path("summary").asText());
        verify(analyses).saveAndFlush(existing);
    }

    @Test
    void enforcesTheDailyRequestLimitBeforeCallingTheProvider() {
        FinancialAnalysisRepository analyses = mock(FinancialAnalysisRepository.class);
        WalletRepository wallets = mock(WalletRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AiServiceClient ai = mock(AiServiceClient.class);
        when(wallets.lockActiveUser(1L)).thenReturn(Optional.of(1L));
        when(wallets.findActiveTimeZone(1L)).thenReturn(Optional.of("UTC"));
        stubEligibleData(jdbc, false, true);

        AnalysisService service = new AnalysisService(
            analyses, wallets, jdbc, ai, new AnalysisFallbackService(objectMapper), objectMapper);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.generate(1L, CurrencyCode.VND));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, error.getStatusCode());
        verify(ai, never()).generate(any());
        verify(analyses, never()).saveAndFlush(any());
    }

    @Test
    void retainsExistingValidatedAnalysisWhenProviderFails() throws Exception {
        FinancialAnalysisRepository analyses = mock(FinancialAnalysisRepository.class);
        WalletRepository wallets = mock(WalletRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AiServiceClient ai = mock(AiServiceClient.class);
        when(wallets.lockActiveUser(1L)).thenReturn(Optional.of(1L));
        when(wallets.findActiveTimeZone(1L)).thenReturn(Optional.of("UTC"));
        stubEligibleData(jdbc, false);
        LocalDate month = LocalDate.now(java.time.ZoneId.of("UTC")).minusMonths(1).withDayOfMonth(1);
        ObjectNode priorResult = objectMapper.createObjectNode().put("summary", "Previous valid result.");
        FinancialAnalysisEntity existing = new FinancialAnalysisEntity(
            1L, month, "VND", "AI", true, 1, objectMapper.createObjectNode(),
            priorResult, "previous-version", Instant.now());
        when(analyses.findByUserIdAndPlannedMonthAndCurrency(1L, month, "VND"))
            .thenReturn(Optional.of(existing));
        when(ai.generate(any())).thenThrow(new IllegalStateException("provider offline"));

        AnalysisService service = new AnalysisService(
            analyses, wallets, jdbc, ai, new AnalysisFallbackService(objectMapper), objectMapper);

        var response = service.generate(1L, CurrencyCode.VND);

        assertEquals("Previous valid result.", response.result().path("summary").asText());
        assertEquals(1, response.generationNumber());
        verify(analyses, never()).saveAndFlush(any(FinancialAnalysisEntity.class));
    }

    @Test
    void requiresSeparateOverIncomeConfirmationBeforeApplyingSelectedBudgets() throws Exception {
        var analyses = mock(FinancialAnalysisRepository.class);
        var wallets = mock(WalletRepository.class);
        var jdbc = mock(JdbcTemplate.class);
        var dataService = mock(AnalysisService.class);
        when(wallets.lockActiveUser(1L)).thenReturn(Optional.of(1L));
        FinancialAnalysisEntity analysis = suggestionAnalysis();
        when(analyses.findByIdAndUserId(9L, 1L)).thenReturn(Optional.of(analysis));
        when(dataService.prepareForApplication(1L, analysis.getPlannedMonth(), CurrencyCode.VND))
            .thenReturn(new AnalysisService.PreparedData(
                Map.of(), objectMapper.createObjectNode(), Map.of(), "data-version",
                3, "100", Map.of(), Map.of(), true));
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), any(Object[].class)))
            .thenReturn(false);
        when(jdbc.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
            .thenReturn(55L);

        SuggestionApplicationService service = new SuggestionApplicationService(
            analyses, wallets, jdbc, dataService, objectMapper);
        ApplicationRequest notConfirmedOverIncome = new ApplicationRequest(
            1, List.of(new SelectedSuggestion(7L, new MoneyValue("120", CurrencyCode.VND))),
            true, false);
        ApplicationRequest confirmed = new ApplicationRequest(
            1, List.of(new SelectedSuggestion(7L, new MoneyValue("120", CurrencyCode.VND))),
            true, true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
            () -> service.apply(1L, 9L, "31102e6d-85fa-4a2d-a459-8a15b3c05df1",
                notConfirmedOverIncome));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());

        var result = service.apply(1L, 9L, "31102e6d-85fa-4a2d-a459-8a15b3c05df1", confirmed);

        assertEquals(true, result.applied());
        assertEquals("55", result.applicationId());
        verify(jdbc).update(anyString(), eq(1L), eq(7L), eq("VND"), any(), any(), any());
        verify(jdbc).queryForObject(
            contains("INSERT INTO financial_analysis_applications"),
            eq(Long.class), any(Object[].class));
    }

    @Test
    void fallsBackToRuleBasedFlagsWhenACategoryIsOverBudget() {
        ObjectNode input = objectMapper.createObjectNode().put("currency", "VND");
        ObjectNode category = input.putArray("categories").addObject()
            .put("reference", "C1")
            .put("personalSpending", "150")
            .put("groupSpending", "0")
            .put("personalBudgetLimit", "100")
            .put("baselineAverage", "0");

        var candidate = new AnalysisFallbackService(objectMapper).create(input);

        assertEquals("OVER_BUDGET", candidate.path("anomalies").get(0).path("reasonCode").asText());
        assertEquals("C1", candidate.path("budgetSuggestions").get(0)
            .path("categoryReference").asText());
    }

    @Test
    void roundsThreeMonthVndBaselinesToZeroScaleWithoutArithmeticException() {
        FinancialAnalysisRepository analyses = mock(FinancialAnalysisRepository.class);
        WalletRepository wallets = mock(WalletRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        AiServiceClient ai = mock(AiServiceClient.class);
        when(wallets.findActiveTimeZone(1L)).thenReturn(Optional.of("UTC"));
        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            RowCallbackHandler callback = invocation.getArgument(1);
            if (sql.contains("GROUP BY t.category_id, c.name, c.type, t.type")) {
                ResultSet row = mock(ResultSet.class);
                when(row.getLong("category_id")).thenReturn(5L);
                when(row.getString("category_name")).thenReturn("Food");
                when(row.getString("category_type")).thenReturn("EXPENSE");
                when(row.getString("type")).thenReturn("EXPENSE");
                when(row.getBigDecimal("amount")).thenReturn(new BigDecimal("5000000"));
                callback.processRow(row);
            } else if (sql.contains("UNION ALL")) {
                ResultSet row = mock(ResultSet.class);
                when(row.getLong("category_id")).thenReturn(5L);
                when(row.getBigDecimal("amount")).thenReturn(new BigDecimal("10000000"));
                callback.processRow(row);
            }
            return null;
        }).when(jdbc).query(
            anyString(), org.mockito.ArgumentMatchers.<RowCallbackHandler>any(), any(Object[].class));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(3);
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
            .thenReturn(new BigDecimal("40000000"));
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        AnalysisService service = new AnalysisService(
            analyses, wallets, jdbc, ai, new AnalysisFallbackService(objectMapper), objectMapper);

        var prepared = service.prepareForApplication(1L, LocalDate.of(2026, 11, 1), CurrencyCode.VND);

        assertEquals(3, prepared.baselineMonths());
        assertEquals("13333333", prepared.baselineIncome());
        assertEquals("3333333", prepared.aiInputNode().path("categories").get(0)
            .path("baselineAverage").asText());
    }

    private FinancialAnalysisEntity suggestionAnalysis() throws Exception {
        LocalDate month = LocalDate.of(2026, 11, 1);
        ObjectNode result = objectMapper.createObjectNode();
        result.putArray("budgetSuggestions").addObject()
            .put("categoryId", 7L)
            .putObject("suggestedLimit").put("amount", "120").put("currency", "VND");
        ObjectNode snapshot = objectMapper.createObjectNode();
        return new FinancialAnalysisEntity(
            1L, month, "VND", "AI", false, 1, snapshot, result, "data-version", Instant.now());
    }

    private static void stubEmptyAggregates(JdbcTemplate jdbc) {
        doAnswer(invocation -> null).when(jdbc).query(
            anyString(), org.mockito.ArgumentMatchers.<RowCallbackHandler>any(), any(Object[].class));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenReturn(0);
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
            .thenReturn(BigDecimal.ZERO);
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
    }

    private static void stubEligibleData(JdbcTemplate jdbc, boolean overBudget) {
        stubEligibleData(jdbc, overBudget, false);
    }

    private static void stubEligibleData(JdbcTemplate jdbc, boolean overBudget,
                                         boolean dailyLimitReached) {
        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            RowCallbackHandler callback = invocation.getArgument(1);
            if (sql.contains("GROUP BY t.category_id, c.name, c.type, t.type")) {
                ResultSet row = mock(ResultSet.class);
                when(row.getLong("category_id")).thenReturn(7L);
                when(row.getString("category_name")).thenReturn("Food");
                when(row.getString("category_type")).thenReturn("EXPENSE");
                when(row.getString("type")).thenReturn("EXPENSE");
                when(row.getBigDecimal("amount"))
                    .thenReturn(overBudget ? new BigDecimal("150") : new BigDecimal("50"));
                callback.processRow(row);
            }
            return null;
        }).when(jdbc).query(
            anyString(), org.mockito.ArgumentMatchers.<RowCallbackHandler>any(), any(Object[].class));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class))).thenAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.contains("financial_analysis_daily_requests") && dailyLimitReached) {
                throw new EmptyResultDataAccessException(1);
            }
            return sql.contains("financial_analysis_daily_requests") ? 1 : 0;
        });
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
            .thenReturn(BigDecimal.ZERO);
        when(jdbc.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
    }
}
