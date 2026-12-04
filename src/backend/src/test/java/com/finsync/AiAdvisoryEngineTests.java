package com.finsync;

import com.finsync.entity.enums.CategoryType;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.service.impl.AiAdvisoryEngine;
import com.finsync.service.impl.AiAdvisoryEngine.AnonymizedPayload;
import com.finsync.service.impl.AiAdvisoryEngine.CategoryMetricInput;
import com.finsync.service.impl.AiAdvisoryEngine.GoalMetricInput;
import com.finsync.service.impl.AiAdvisoryEngine.PreparedAdvisoryInput;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AiAdvisoryEngineTests {

    @Test
    void anonymizesPiiAndValidatesExternalResultWithIncomeCap() {
        UUID foodId = UUID.randomUUID();
        UUID salaryId = UUID.randomUUID();
        UUID goalId = UUID.randomUUID();

        var input = new PreparedAdvisoryInput(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30),
                CurrencyCode.VND,
                List.of("2026-09", "2026-10"),
                new BigDecimal("10000000.00"),
                List.of(
                        new CategoryMetricInput(foodId, "Food & Dining", CategoryType.EXPENSE,
                                BigDecimal.ZERO, new BigDecimal("4000000.00"), new BigDecimal("500000.00"),
                                new BigDecimal("3500000.00"), new BigDecimal("3000000.00")),
                        new CategoryMetricInput(salaryId, "Salary", CategoryType.INCOME,
                                new BigDecimal("10000000.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                                null, BigDecimal.ZERO)
                ),
                List.of(new GoalMetricInput(
                        goalId, "My Secret Tokyo Trip", new BigDecimal("20000000.00"),
                        new BigDecimal("5000000.00"), LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1)))
        );

        AnonymizedPayload anonymized = AiAdvisoryEngine.anonymizeForExternalAi(input);
        String serialized = anonymized.body().toString();
        assertFalse(serialized.contains(foodId.toString()));
        assertFalse(serialized.contains(goalId.toString()));
        assertFalse(serialized.contains("My Secret Tokyo Trip"));
        assertFalse(serialized.contains("Food & Dining"));
        assertTrue(serialized.contains("CAT_1"));
        assertTrue(serialized.contains("GOAL_1"));

        // Valid external AI response restores internal UUIDs
        Map<String, Object> validAi = Map.of(
                "summary", "Spending rose slightly; keep food near baseline.",
                "anomalies", List.of(Map.of(
                        "category_alias", "CAT_1",
                        "explanation", "Exceeded budget.",
                        "personal_spending", "4000000",
                        "group_spending", "500000",
                        "baseline_average", "3000000",
                        "reason_code", "OVER_BUDGET"
                )),
                "budget_suggestions", List.of(Map.of(
                        "category_alias", "CAT_1",
                        "suggested_limit", "3200000",
                        "explanation", "Trim dining out."
                )),
                "savings_reserve", "2000000",
                "goal_assessments", List.of(Map.of(
                        "goal_alias", "GOAL_1",
                        "status", "BEHIND",
                        "explanation", "Increase monthly savings."
                ))
        );

        var restored = AiAdvisoryEngine.validateAndRestoreExternalResult(
                validAi, anonymized, CurrencyCode.VND, input.incomeBaseline());
        assertTrue(restored.isPresent());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> restoredSuggestions = (List<Map<String, Object>>) restored.get().get("budget_suggestions");
        assertEquals(foodId.toString(), restoredSuggestions.get(0).get("category_id"));

        // Unknown alias rejected -> triggers BASIC fallback
        Map<String, Object> badAlias = Map.of(
                "summary", "Invalid",
                "anomalies", List.of(),
                "budget_suggestions", List.of(Map.of(
                        "category_alias", "CAT_999",
                        "suggested_limit", "1000000",
                        "explanation", "Bad"
                )),
                "goal_assessments", List.of()
        );
        assertTrue(AiAdvisoryEngine.validateAndRestoreExternalResult(
                badAlias, anonymized, CurrencyCode.VND, input.incomeBaseline()).isEmpty());

        // Over income baseline rejected -> triggers BASIC fallback
        Map<String, Object> overIncome = Map.of(
                "summary", "Too high",
                "anomalies", List.of(),
                "budget_suggestions", List.of(Map.of(
                        "category_alias", "CAT_1",
                        "suggested_limit", "9000000",
                        "explanation", "Food"
                )),
                "savings_reserve", "2000000",
                "goal_assessments", List.of()
        );
        assertTrue(AiAdvisoryEngine.validateAndRestoreExternalResult(
                overIncome, anonymized, CurrencyCode.VND, input.incomeBaseline()).isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void buildsDeterministicBasicFallbackRespectingIncomeBaselineAndGoalStatuses() {
        UUID foodId = UUID.randomUUID();
        UUID goalNoDeadline = UUID.randomUUID();
        UUID goalDone = UUID.randomUUID();

        var input = new PreparedAdvisoryInput(
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30),
                CurrencyCode.VND,
                List.of("2026-10"),
                new BigDecimal("2000000.00"),
                List.of(new CategoryMetricInput(
                        foodId, "Food", CategoryType.EXPENSE,
                        BigDecimal.ZERO, new BigDecimal("3500000.00"), BigDecimal.ZERO,
                        new BigDecimal("3000000.00"), new BigDecimal("2500000.00"))),
                List.of(
                        new GoalMetricInput(goalNoDeadline, "Emergency", new BigDecimal("1000000.00"),
                                new BigDecimal("400000.00"), LocalDate.of(2026, 10, 1), null),
                        new GoalMetricInput(goalDone, "Headphones", new BigDecimal("1000000.00"),
                                new BigDecimal("1200000.00"), LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 31))
                )
        );

        assertTrue(input.limitedHistory());
        assertEquals((short) 1, input.baselineMonthCount());

        Map<String, Object> basic = AiAdvisoryEngine.buildBasicResult(input);
        assertNull(basic.get("savings_reserve"));
        List<Map<String, Object>> anomalies = (List<Map<String, Object>>) basic.get("anomalies");
        assertEquals(1, anomalies.size());
        assertEquals("OVER_BUDGET", anomalies.get(0).get("reason_code"));

        List<Map<String, Object>> suggestions = (List<Map<String, Object>>) basic.get("budget_suggestions");
        BigDecimal suggested = new BigDecimal(suggestions.get(0).get("suggested_limit").toString());
        assertTrue(suggested.compareTo(input.incomeBaseline()) <= 0);

        List<Map<String, Object>> assessments = (List<Map<String, Object>>) basic.get("goal_assessments");
        assertEquals("NO_DEADLINE", assessments.get(0).get("status"));
        assertEquals("ON_TRACK", assessments.get(1).get("status"));
    }
}
