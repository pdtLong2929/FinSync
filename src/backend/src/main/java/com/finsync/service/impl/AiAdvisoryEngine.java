package com.finsync.service.impl;

import com.finsync.entity.enums.CategoryType;
import com.finsync.entity.enums.CurrencyCode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Pure deterministic engine for AI financial advisory snapshot construction, PII-free external payload
 * anonymization, strict schema/alias/income-cap validation, and BASIC fallback generation.
 */
public final class AiAdvisoryEngine {

    private static final BigDecimal SPIKE_MULTIPLIER = new BigDecimal("1.25");
    private static final BigDecimal MODERATE_CAP_RATIO = new BigDecimal("0.90");
    private static final BigDecimal TEN = new BigDecimal("10");
    private static final Set<String> VALID_GOAL_STATUSES = Set.of(
            "ON_TRACK", "SLIGHTLY_BEHIND", "BEHIND", "NO_DEADLINE");

    private AiAdvisoryEngine() {}

    public record CategoryMetricInput(
            UUID categoryId,
            String categoryName,
            CategoryType type,
            BigDecimal personalIncome,
            BigDecimal personalSpending,
            BigDecimal groupSpending,
            BigDecimal personalBudgetLimit,
            BigDecimal baselineAverage
    ) {}

    public record GoalMetricInput(
            UUID goalId,
            String goalName,
            BigDecimal targetAmount,
            BigDecimal savedAmount,
            LocalDate startDate,
            LocalDate targetDate
    ) {}

    public record PreparedAdvisoryInput(
            LocalDate analysisMonth,
            LocalDate periodStart,
            LocalDate periodEnd,
            CurrencyCode currencyCode,
            List<String> baselineMonths,
            BigDecimal incomeBaseline,
            List<CategoryMetricInput> categories,
            List<GoalMetricInput> goals
    ) {
        public short baselineMonthCount() {
            return (short) baselineMonths.size();
        }

        public boolean limitedHistory() {
            return baselineMonths.size() < 3;
        }
    }

    public record AnonymizedPayload(
            Map<String, Object> body,
            Map<String, UUID> categoryAliasToId,
            Set<UUID> expenseCategoryIds,
            Map<String, UUID> goalAliasToId
    ) {}

    public static Map<String, Object> buildInputSnapshot(PreparedAdvisoryInput input) {
        Map<String, Object> period = new LinkedHashMap<>();
        period.put("start", input.periodStart().toString());
        period.put("end", input.periodEnd().toString());
        period.put("analysis_month", input.analysisMonth().toString().substring(0, 7));
        period.put("currency_code", input.currencyCode().name());

        Map<String, Object> baseline = new LinkedHashMap<>();
        baseline.put("months", input.baselineMonths());
        baseline.put("income_baseline", MoneyValidation.format(input.incomeBaseline()));
        baseline.put("baseline_month_count", input.baselineMonthCount());

        List<Map<String, Object>> categories = new ArrayList<>(input.categories().size());
        for (CategoryMetricInput c : input.categories()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("category_id", c.categoryId().toString());
            row.put("category_name", c.categoryName());
            row.put("type", c.type().name());
            row.put("personal_income", MoneyValidation.format(c.personalIncome()));
            row.put("personal_spending", MoneyValidation.format(c.personalSpending()));
            row.put("group_spending", MoneyValidation.format(c.groupSpending()));
            row.put("personal_budget_limit",
                    c.personalBudgetLimit() != null ? MoneyValidation.format(c.personalBudgetLimit()) : null);
            row.put("baseline_average", MoneyValidation.format(c.baselineAverage()));
            categories.add(row);
        }

        List<Map<String, Object>> goals = new ArrayList<>(input.goals().size());
        for (GoalMetricInput g : input.goals()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("goal_id", g.goalId().toString());
            row.put("goal_name", g.goalName());
            row.put("target_amount", MoneyValidation.format(g.targetAmount()));
            row.put("saved_amount", MoneyValidation.format(g.savedAmount()));
            row.put("target_date", g.targetDate() != null ? g.targetDate().toString() : null);
            goals.add(row);
        }

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("period", period);
        snapshot.put("baseline", baseline);
        snapshot.put("categories", categories);
        snapshot.put("goals", goals);
        return snapshot;
    }

    /**
     * Strips all user-entered names, UUIDs, notes, and personal identifiers before sending to external AI.
     */
    public static AnonymizedPayload anonymizeForExternalAi(PreparedAdvisoryInput input) {
        Map<String, UUID> catAliasToId = new LinkedHashMap<>();
        Set<UUID> expenseCatIds = new LinkedHashSet<>();
        List<Map<String, Object>> anonymizedCategories = new ArrayList<>(input.categories().size());

        int catIdx = 1;
        for (CategoryMetricInput c : input.categories()) {
            String alias = "CAT_" + catIdx++;
            catAliasToId.put(alias, c.categoryId());
            if (c.type() == CategoryType.EXPENSE) {
                expenseCatIds.add(c.categoryId());
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("category_alias", alias);
            row.put("type", c.type().name());
            row.put("personal_income", MoneyValidation.format(c.personalIncome()));
            row.put("personal_spending", MoneyValidation.format(c.personalSpending()));
            row.put("group_spending", MoneyValidation.format(c.groupSpending()));
            row.put("personal_budget_limit",
                    c.personalBudgetLimit() != null ? MoneyValidation.format(c.personalBudgetLimit()) : null);
            row.put("baseline_average", MoneyValidation.format(c.baselineAverage()));
            anonymizedCategories.add(row);
        }

        Map<String, UUID> goalAliasToId = new LinkedHashMap<>();
        List<Map<String, Object>> anonymizedGoals = new ArrayList<>(input.goals().size());
        int goalIdx = 1;
        for (GoalMetricInput g : input.goals()) {
            String alias = "GOAL_" + goalIdx++;
            goalAliasToId.put(alias, g.goalId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("goal_alias", alias);
            row.put("target_amount", MoneyValidation.format(g.targetAmount()));
            row.put("saved_amount", MoneyValidation.format(g.savedAmount()));
            row.put("has_deadline", g.targetDate() != null);
            row.put("days_until_target", g.targetDate() != null
                    ? ChronoUnit.DAYS.between(input.analysisMonth(), g.targetDate())
                    : null);
            anonymizedGoals.add(row);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("schema_version", 1);
        body.put("analysis_month", input.analysisMonth().toString().substring(0, 7));
        body.put("period_start", input.periodStart().toString());
        body.put("period_end", input.periodEnd().toString());
        body.put("currency_code", input.currencyCode().name());
        body.put("baseline_month_count", input.baselineMonthCount());
        body.put("limited_history", input.limitedHistory());
        body.put("income_baseline", MoneyValidation.format(input.incomeBaseline()));
        body.put("categories", anonymizedCategories);
        body.put("goals", anonymizedGoals);

        return new AnonymizedPayload(body, catAliasToId, expenseCatIds, goalAliasToId);
    }

    /**
     * Validates external AI response aliases, numeric precision, goal statuses, and income-baseline budget cap.
     * Returns Optional.empty() if anything fails validation so caller falls back to BASIC cleanly.
     */
    @SuppressWarnings("unchecked")
    public static Optional<Map<String, Object>> validateAndRestoreExternalResult(
            Map<String, Object> rawResult,
            AnonymizedPayload payload,
            CurrencyCode currency,
            BigDecimal incomeBaseline
    ) {
        if (rawResult == null) {
            return Optional.empty();
        }
        String summary = asNonBlankString(rawResult.get("summary"));
        if (summary == null) {
            return Optional.empty();
        }

        Object rawAnomalies = rawResult.get("anomalies");
        Object rawSuggestions = rawResult.get("budget_suggestions");
        Object rawAssessments = rawResult.get("goal_assessments");
        if (!(rawAnomalies instanceof List<?> anomalyList)
                || !(rawSuggestions instanceof List<?> suggestionList)
                || !(rawAssessments instanceof List<?> assessmentList)) {
            return Optional.empty();
        }

        Map<UUID, CategoryMetricInput> metricLookup = new HashMap<>();
        // Restores anomalies strictly against known aliases
        List<Map<String, Object>> anomalies = new ArrayList<>();
        for (Object itemObj : anomalyList) {
            if (!(itemObj instanceof Map<?, ?> item)) {
                return Optional.empty();
            }
            String alias = asNonBlankString(item.get("category_alias"));
            UUID categoryId = alias != null ? payload.categoryAliasToId().get(alias) : null;
            String explanation = asNonBlankString(item.get("explanation"));
            String reasonCode = asNonBlankString(item.get("reason_code"));
            BigDecimal pSpend = parseNonNegativeDecimal(item.get("personal_spending"), currency);
            BigDecimal gSpend = parseNonNegativeDecimal(item.get("group_spending"), currency);
            BigDecimal bAvg = parseNonNegativeDecimal(item.get("baseline_average"), currency);
            if (categoryId == null || explanation == null || reasonCode == null
                    || pSpend == null || gSpend == null || bAvg == null) {
                return Optional.empty();
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("category_id", categoryId.toString());
            row.put("explanation", explanation);
            row.put("personal_spending", MoneyValidation.format(pSpend));
            row.put("group_spending", MoneyValidation.format(gSpend));
            row.put("baseline_average", MoneyValidation.format(bAvg));
            row.put("reason_code", reasonCode);
            anomalies.add(row);
        }

        BigDecimal totalSuggested = BigDecimal.ZERO;
        Set<UUID> seenSuggested = new LinkedHashSet<>();
        List<Map<String, Object>> suggestions = new ArrayList<>();
        for (Object itemObj : suggestionList) {
            if (!(itemObj instanceof Map<?, ?> item)) {
                return Optional.empty();
            }
            String alias = asNonBlankString(item.get("category_alias"));
            UUID categoryId = alias != null ? payload.categoryAliasToId().get(alias) : null;
            String explanation = asNonBlankString(item.get("explanation"));
            BigDecimal limit = parseNonNegativeDecimal(item.get("suggested_limit"), currency);
            if (categoryId == null || !payload.expenseCategoryIds().contains(categoryId)
                    || !seenSuggested.add(categoryId) || explanation == null || limit == null) {
                return Optional.empty();
            }
            totalSuggested = totalSuggested.add(limit);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("category_id", categoryId.toString());
            row.put("suggested_limit", MoneyValidation.format(limit));
            row.put("explanation", explanation);
            suggestions.add(row);
        }

        BigDecimal savingsReserve = null;
        if (rawResult.get("savings_reserve") != null) {
            savingsReserve = parseNonNegativeDecimal(rawResult.get("savings_reserve"), currency);
            if (savingsReserve == null) {
                return Optional.empty();
            }
            totalSuggested = totalSuggested.add(savingsReserve);
        }

        if (incomeBaseline != null && incomeBaseline.signum() > 0 && totalSuggested.compareTo(incomeBaseline) > 0) {
            return Optional.empty();
        }

        List<Map<String, Object>> assessments = new ArrayList<>();
        for (Object itemObj : assessmentList) {
            if (!(itemObj instanceof Map<?, ?> item)) {
                return Optional.empty();
            }
            String alias = asNonBlankString(item.get("goal_alias"));
            UUID goalId = alias != null ? payload.goalAliasToId().get(alias) : null;
            String status = asNonBlankString(item.get("status"));
            String explanation = asNonBlankString(item.get("explanation"));
            if (goalId == null || status == null || !VALID_GOAL_STATUSES.contains(status) || explanation == null) {
                return Optional.empty();
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("goal_id", goalId.toString());
            row.put("status", status);
            row.put("explanation", explanation);
            assessments.add(row);
        }

        Map<String, Object> restored = new LinkedHashMap<>();
        restored.put("summary", summary);
        restored.put("anomalies", anomalies);
        restored.put("budget_suggestions", suggestions);
        restored.put("savings_reserve", savingsReserve != null ? MoneyValidation.format(savingsReserve) : null);
        restored.put("goal_assessments", assessments);
        metricLookup.clear();
        return Optional.of(restored);
    }

    public static Map<String, Object> buildBasicResult(PreparedAdvisoryInput input) {
        List<Map<String, Object>> anomalies = new ArrayList<>();
        List<CategoryMetricInput> suggestionCandidates = new ArrayList<>();
        BigDecimal totalPersonalSpend = BigDecimal.ZERO;
        BigDecimal totalGroupSpend = BigDecimal.ZERO;

        for (CategoryMetricInput c : input.categories()) {
            totalPersonalSpend = totalPersonalSpend.add(c.personalSpending());
            totalGroupSpend = totalGroupSpend.add(c.groupSpending());
            if (c.type() != CategoryType.EXPENSE) {
                continue;
            }
            if (c.personalSpending().signum() > 0 || c.personalBudgetLimit() != null) {
                suggestionCandidates.add(c);
            }
            if (c.personalBudgetLimit() != null && c.personalSpending().compareTo(c.personalBudgetLimit()) > 0) {
                anomalies.add(anomalyRow(c, "OVER_BUDGET",
                        "Personal spending exceeded your budget limit of "
                                + MoneyValidation.format(c.personalBudgetLimit()) + " " + input.currencyCode() + "."));
            } else if (c.baselineAverage().signum() > 0
                    && c.personalSpending().compareTo(c.baselineAverage().multiply(SPIKE_MULTIPLIER)) >= 0) {
                anomalies.add(anomalyRow(c, "BASELINE_SPIKE",
                        "Personal spending increased sharply above the prior-month average of "
                                + MoneyValidation.format(c.baselineAverage()) + " " + input.currencyCode() + "."));
            } else if (c.groupSpending().signum() > 0 && c.groupSpending().compareTo(c.personalSpending()) > 0) {
                anomalies.add(anomalyRow(c, "HIGH_GROUP_SHARE",
                        "Group expense share (" + MoneyValidation.format(c.groupSpending())
                                + ") exceeded personal spending in this category."));
            }
        }

        List<BigDecimal> rawLimits = new ArrayList<>(suggestionCandidates.size());
        BigDecimal sumRaw = BigDecimal.ZERO;
        for (CategoryMetricInput c : suggestionCandidates) {
            BigDecimal base = c.baselineAverage().signum() > 0
                    ? c.baselineAverage().min(c.personalSpending())
                    : c.personalSpending();
            if (base.signum() <= 0 && c.personalBudgetLimit() != null) {
                base = c.personalBudgetLimit();
            }
            BigDecimal rounded = roundToCurrencyStep(base, input.currencyCode());
            rawLimits.add(rounded);
            sumRaw = sumRaw.add(rounded);
        }

        BigDecimal incomeCap = input.incomeBaseline() != null && input.incomeBaseline().signum() > 0
                ? input.incomeBaseline()
                : BigDecimal.ZERO;

        List<Map<String, Object>> suggestions = new ArrayList<>(suggestionCandidates.size());
        for (int i = 0; i < suggestionCandidates.size(); i++) {
            CategoryMetricInput c = suggestionCandidates.get(i);
            BigDecimal limit = rawLimits.get(i);
            if (incomeCap.signum() > 0 && sumRaw.compareTo(incomeCap) > 0 && sumRaw.signum() > 0) {
                BigDecimal targetPool = incomeCap.multiply(MODERATE_CAP_RATIO);
                limit = roundToCurrencyStep(
                        limit.multiply(targetPool).divide(sumRaw, 4, RoundingMode.HALF_UP),
                        input.currencyCode());
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("category_id", c.categoryId().toString());
            row.put("suggested_limit", MoneyValidation.format(limit));
            row.put("explanation", c.baselineAverage().signum() > 0
                    ? "Based on your recent average (" + MoneyValidation.format(c.baselineAverage()) + ") and last-month spend."
                    : "Based on your last-month personal spending.");
            suggestions.add(row);
        }

        List<Map<String, Object>> assessments = new ArrayList<>(input.goals().size());
        for (GoalMetricInput g : input.goals()) {
            assessments.add(assessGoal(g, input.analysisMonth(), input.currencyCode()));
        }

        String summary = "Analyzed " + input.periodStart().toString().substring(0, 7)
                + " personal spending (" + MoneyValidation.format(totalPersonalSpend) + " " + input.currencyCode()
                + ") and group share (" + MoneyValidation.format(totalGroupSpend) + " " + input.currencyCode()
                + ") for " + input.analysisMonth().toString().substring(0, 7) + " planning."
                + (input.limitedHistory() ? " Baseline history is below 3 months." : "");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", summary);
        result.put("anomalies", anomalies);
        result.put("budget_suggestions", suggestions);
        result.put("savings_reserve", null);
        result.put("goal_assessments", assessments);
        return result;
    }

    private static Map<String, Object> anomalyRow(CategoryMetricInput c, String reasonCode, String explanation) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("category_id", c.categoryId().toString());
        row.put("explanation", explanation);
        row.put("personal_spending", MoneyValidation.format(c.personalSpending()));
        row.put("group_spending", MoneyValidation.format(c.groupSpending()));
        row.put("baseline_average", MoneyValidation.format(c.baselineAverage()));
        row.put("reason_code", reasonCode);
        return row;
    }

    private static Map<String, Object> assessGoal(GoalMetricInput g, LocalDate analysisMonth, CurrencyCode currency) {
        String status;
        String explanation;
        if (g.targetDate() == null) {
            status = "NO_DEADLINE";
            explanation = "Saved " + MoneyValidation.format(g.savedAmount()) + " of "
                    + MoneyValidation.format(g.targetAmount()) + " " + currency + " with no deadline set.";
        } else if (g.savedAmount().compareTo(g.targetAmount()) >= 0) {
            status = "ON_TRACK";
            explanation = "Savings target already reached (" + MoneyValidation.format(g.savedAmount()) + " " + currency + ").";
        } else {
            long totalDays = Math.max(1L, ChronoUnit.DAYS.between(g.startDate(), g.targetDate()));
            long elapsedDays = Math.max(0L, ChronoUnit.DAYS.between(g.startDate(), analysisMonth));
            BigDecimal expectedRatio = BigDecimal.valueOf(Math.min(1.0, (double) elapsedDays / (double) totalDays));
            BigDecimal actualRatio = g.savedAmount().divide(g.targetAmount(), 4, RoundingMode.HALF_UP);
            BigDecimal gap = expectedRatio.subtract(actualRatio);
            if (gap.compareTo(new BigDecimal("0.05")) <= 0) {
                status = "ON_TRACK";
                explanation = "Progress aligns with your target schedule.";
            } else if (gap.compareTo(new BigDecimal("0.20")) <= 0) {
                status = "SLIGHTLY_BEHIND";
                explanation = "Slightly behind schedule; consider allocating extra savings this month.";
            } else {
                status = "BEHIND";
                explanation = "Significantly behind schedule relative to your target date (" + g.targetDate() + ").";
            }
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("goal_id", g.goalId().toString());
        row.put("status", status);
        row.put("explanation", explanation);
        return row;
    }

    private static BigDecimal roundToCurrencyStep(BigDecimal value, CurrencyCode currency) {
        if (value == null || value.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
        }
        if (currency == CurrencyCode.VND) {
            BigDecimal whole = value.setScale(0, RoundingMode.HALF_UP);
            return whole.setScale(2, RoundingMode.UNNECESSARY);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal parseNonNegativeDecimal(Object raw, CurrencyCode currency) {
        if (raw == null) {
            return null;
        }
        try {
            BigDecimal parsed = new BigDecimal(raw.toString().trim());
            BigDecimal stripped = parsed.stripTrailingZeros();
            int scale = Math.max(0, stripped.scale());
            int allowed = MoneyValidation.allowedScale(currency);
            if (parsed.signum() < 0 || scale > allowed || parsed.compareTo(TEN.pow(15)) >= 0) {
                return null;
            }
            return parsed.setScale(2, RoundingMode.UNNECESSARY);
        } catch (Exception ex) {
            return null;
        }
    }

    private static String asNonBlankString(Object raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.toString().trim();
        return text.isEmpty() ? null : text;
    }
}
