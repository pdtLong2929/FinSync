package com.finsync.analysis.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class AnalysisFallbackService {
    private final ObjectMapper objectMapper;

    public AnalysisFallbackService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public JsonNode create(JsonNode input) {
        List<Map<String, Object>> anomalies = new ArrayList<>();
        List<Map<String, Object>> suggestions = new ArrayList<>();
        for (JsonNode category : input.path("categories")) {
            BigDecimal spending = decimal(category.path("personalSpending").asText("0"))
                .add(decimal(category.path("groupSpending").asText("0")));
            BigDecimal budget = decimal(category.path("personalBudgetLimit").asText("0"));
            BigDecimal baseline = decimal(category.path("baselineAverage").asText("0"));
            if (budget.signum() > 0 && spending.compareTo(budget) > 0) {
                anomalies.add(anomaly(category, "OVER_BUDGET",
                    "Combined personal and group-share spending exceeded the available personal budget."));
            }
            if (baseline.signum() > 0
                && spending.compareTo(baseline.multiply(new BigDecimal("1.30"))) > 0) {
                anomalies.add(anomaly(category, "ABOVE_BASELINE",
                    "Combined spending is more than 30% above the available baseline average."));
            }
            if (budget.signum() > 0 && spending.compareTo(budget) > 0) {
                suggestions.add(Map.of(
                    "categoryReference", category.path("reference").asText(),
                    "suggestedLimit", spending.setScale(
                        "VND".equals(input.path("currency").asText()) ? 0 : 2,
                        RoundingMode.CEILING).toPlainString(),
                    "explanation", "Review this limit against your recent spending before applying it."
                ));
            }
        }

        List<Map<String, Object>> goals = new ArrayList<>();
        for (JsonNode goal : input.path("goals")) {
            BigDecimal target = decimal(goal.path("targetAmount").asText("0"));
            BigDecimal saved = decimal(goal.path("savedAmount").asText("0"));
            String status = goal.path("targetDate").isMissingNode()
                || goal.path("targetDate").isNull() ? "NO_DEADLINE"
                : saved.compareTo(target) >= 0 ? "ON_TRACK" : "BEHIND";
            goals.add(Map.of(
                "goalReference", goal.path("reference").asText(),
                "status", status,
                "explanation", "Progress is based on current allocations and does not move money."
            ));
        }

        Map<String, Object> candidate = new LinkedHashMap<>();
        candidate.put("summary", "Basic analysis from eligible financial aggregates. This is informational only.");
        candidate.put("anomalies", anomalies);
        candidate.put("budgetSuggestions", suggestions);
        candidate.put("savingsReserve", null);
        candidate.put("goalAssessments", goals);
        return objectMapper.valueToTree(candidate);
    }

    private static Map<String, Object> anomaly(JsonNode category, String reason, String explanation) {
        return Map.of(
            "categoryReference", category.path("reference").asText(),
            "reasonCode", reason,
            "explanation", explanation
        );
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
