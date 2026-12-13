package com.finsync.analysis.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finsync.analysis.dto.AnalysisDtos.ApplicationRequest;
import com.finsync.analysis.dto.AnalysisDtos.ApplicationResult;
import com.finsync.analysis.dto.AnalysisDtos.SelectedSuggestion;
import com.finsync.analysis.entity.FinancialAnalysisEntity;
import com.finsync.analysis.repository.FinancialAnalysisRepository;
import com.finsync.finance.domain.Money;
import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.repository.WalletRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SuggestionApplicationService {
    private final FinancialAnalysisRepository analysisRepository;
    private final WalletRepository walletRepository;
    private final JdbcTemplate jdbcTemplate;
    private final AnalysisService analysisService;
    private final ObjectMapper objectMapper;

    public SuggestionApplicationService(FinancialAnalysisRepository analysisRepository,
                                        WalletRepository walletRepository,
                                        JdbcTemplate jdbcTemplate,
                                        AnalysisService analysisService,
                                        ObjectMapper objectMapper) {
        this.analysisRepository = analysisRepository;
        this.walletRepository = walletRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.analysisService = analysisService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ApplicationResult apply(Long userId, Long analysisId, String requestId,
                                   ApplicationRequest request) {
        walletRepository.lockActiveUser(userId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required."));
        if (requestId == null || requestId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key is required.");
        }
        try {
            UUID.fromString(requestId);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Idempotency-Key must be a UUID.", ex);
        }
        JsonNode selectedJson = selectedJson(request.selectedSuggestions());
        var retry = existingRequest(userId, requestId);
        if (retry != null) {
            if (retry.analysisId() == analysisId
                && retry.generationNumber() == request.generationNumber()
                && request.confirmed()
                && retry.confirmedOverIncome() == request.confirmedOverIncome()
                && retry.selectedSuggestions().equals(selectedJson)) {
                return new ApplicationResult(true, String.valueOf(retry.applicationId()));
            }
            throw conflict("The idempotency key was already used for a different application.");
        }
        if (!request.confirmed()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Explicit confirmation is required before applying suggestions.");
        }

        FinancialAnalysisEntity analysis = analysisRepository.findByIdAndUserId(analysisId, userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Analysis not found."));
        if (analysis.getGenerationNumber() != request.generationNumber()) {
            throw conflict("The analysis generation has changed.");
        }
        AnalysisService.PreparedData current = analysisService.prepareForApplication(
            userId, analysis.getPlannedMonth(), CurrencyCode.valueOf(analysis.getCurrency()));
        if (!analysis.getDataVersion().equals(current.dataVersion())) {
            throw conflict("Financial data changed after this analysis was generated.");
        }

        Map<Long, JsonNode> availableSuggestions = new HashMap<>();
        for (JsonNode suggestion : analysis.getResult().path("budgetSuggestions")) {
            availableSuggestions.put(suggestion.path("categoryId").asLong(), suggestion);
        }
        Set<Long> selectedCategories = new HashSet<>();
        List<ChosenSuggestion> chosen = new ArrayList<>();
        BigDecimal selectedTotal = BigDecimal.ZERO;
        for (SelectedSuggestion selected : request.selectedSuggestions()) {
            if (!selectedCategories.add(selected.categoryId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A category may only be selected once.");
            }
            JsonNode suggestion = availableSuggestions.get(selected.categoryId());
            if (suggestion == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A selected category is not present in this analysis.");
            }
            CurrencyCode currency = CurrencyCode.valueOf(analysis.getCurrency());
            if (selected.limit().currency() != currency) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Selected limit currency does not match the analysis currency.");
            }
            BigDecimal selectedLimit = normalized(currency, selected.limit().amount());
            BigDecimal offeredLimit = normalized(currency,
                suggestion.path("suggestedLimit").path("amount").asText());
            if (selectedLimit.signum() <= 0 || selectedLimit.compareTo(offeredLimit) != 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Selected limits must match the validated suggestions.");
            }
            selectedTotal = selectedTotal.add(selectedLimit);
            chosen.add(new ChosenSuggestion(selected.categoryId(), selectedLimit));
        }
        BigDecimal reserve = analysis.getResult().path("savingsReserve").isObject()
            ? normalized(CurrencyCode.valueOf(analysis.getCurrency()),
                analysis.getResult().path("savingsReserve").path("amount").asText())
            : BigDecimal.ZERO;
        BigDecimal baselineIncome = normalized(CurrencyCode.valueOf(analysis.getCurrency()),
            current.baselineIncome());
        boolean exceedsIncome = selectedTotal.add(reserve).compareTo(baselineIncome) > 0;
        if (exceedsIncome && !request.confirmedOverIncome()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Confirm explicitly because the selected budgets and reserve exceed baseline income.");
        }

        LocalDate month = analysis.getPlannedMonth();
        LocalDate monthEnd = month.withDayOfMonth(month.lengthOfMonth());
        for (ChosenSuggestion selection : chosen) {
            jdbcTemplate.update("""
                INSERT INTO budgets
                    (user_id, category_id, currency_code, period_type, period_start, period_end,
                     limit_amount, created_at, updated_at)
                VALUES (?, ?, ?, 'MONTHLY', ?, ?, ?, NOW(), NOW())
                ON CONFLICT (user_id, category_id, currency_code, period_type, period_start)
                    WHERE archived_at IS NULL
                DO UPDATE SET limit_amount = EXCLUDED.limit_amount,
                              period_end = EXCLUDED.period_end,
                              updated_at = NOW()
                """, userId, selection.categoryId(), analysis.getCurrency(), month,
                monthEnd, selection.limit());
        }

        Long applicationId;
        try {
            applicationId = jdbcTemplate.queryForObject("""
                INSERT INTO financial_analysis_applications
                    (analysis_id, generation_number, request_id, selected_suggestions,
                     confirmed_over_income)
                VALUES (?, ?, ?, ?::jsonb, ?)
                RETURNING id
                """, Long.class, analysisId, request.generationNumber(), requestId,
                selectedJson.toString(), request.confirmedOverIncome());
        } catch (EmptyResultDataAccessException ex) {
            throw new IllegalStateException("The application record was not created.", ex);
        }
        return new ApplicationResult(true, String.valueOf(applicationId));
    }

    private ExistingApplication existingRequest(Long userId, String requestId) {
        List<ExistingApplication> existing = jdbcTemplate.query("""
            SELECT a.id, a.analysis_id, a.generation_number, a.selected_suggestions::text,
                   a.confirmed_over_income
            FROM financial_analysis_applications a
            JOIN financial_analyses f ON f.id = a.analysis_id
            WHERE a.request_id = ? AND f.user_id = ?
            """, (rs, rowNum) -> {
                JsonNode selected;
                try {
                    selected = objectMapper.readTree(rs.getString("selected_suggestions"));
                } catch (java.io.IOException ex) {
                    throw new IllegalStateException("Stored application payload is invalid.", ex);
                }
                return new ExistingApplication(
                    rs.getLong("id"), rs.getLong("analysis_id"), rs.getInt("generation_number"),
                    selected, rs.getBoolean("confirmed_over_income"));
            }, requestId, userId);
        if (existing.isEmpty()) {
            boolean usedByAnotherUser = Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM financial_analysis_applications WHERE request_id = ?)
                """, Boolean.class, requestId));
            if (usedByAnotherUser) throw conflict("The idempotency key is unavailable.");
            return null;
        }
        return existing.getFirst();
    }

    private JsonNode selectedJson(List<SelectedSuggestion> selected) {
        List<Map<String, Object>> values = new ArrayList<>();
        for (SelectedSuggestion suggestion : selected) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("categoryId", suggestion.categoryId());
            value.put("limit", suggestion.limit().amount());
            values.add(value);
        }
        return objectMapper.valueToTree(values);
    }

    private static BigDecimal normalized(CurrencyCode currency, String amount) {
        try {
            return Money.of(currency.name(), new BigDecimal(amount)).amount();
        } catch (NumberFormatException | ArithmeticException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid amount precision.");
        }
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private record ChosenSuggestion(Long categoryId, BigDecimal limit) {}
    private record ExistingApplication(Long applicationId, Long analysisId, int generationNumber,
                                       JsonNode selectedSuggestions, boolean confirmedOverIncome) {}
}
