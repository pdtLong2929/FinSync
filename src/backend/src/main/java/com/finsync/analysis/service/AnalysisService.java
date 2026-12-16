package com.finsync.analysis.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finsync.analysis.client.AiServiceClient;
import com.finsync.analysis.dto.AnalysisDtos.AnalysisPage;
import com.finsync.analysis.dto.AnalysisDtos.AnalysisResponse;
import com.finsync.analysis.entity.FinancialAnalysisEntity;
import com.finsync.analysis.repository.FinancialAnalysisRepository;
import com.finsync.finance.domain.Money;
import com.finsync.finance.dto.TransactionDtos.PageInfo;
import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.repository.WalletRepository;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AnalysisService {
    private static final LocalDate MAX_DATE = LocalDate.of(5874897, 12, 31);

    private final FinancialAnalysisRepository analysisRepository;
    private final WalletRepository walletRepository;
    private final JdbcTemplate jdbcTemplate;
    private final AiServiceClient aiServiceClient;
    private final AnalysisFallbackService fallbackService;
    private final ObjectMapper objectMapper;

    public AnalysisService(FinancialAnalysisRepository analysisRepository,
                           WalletRepository walletRepository,
                           JdbcTemplate jdbcTemplate,
                           AiServiceClient aiServiceClient,
                           AnalysisFallbackService fallbackService,
                           ObjectMapper objectMapper) {
        this.analysisRepository = analysisRepository;
        this.walletRepository = walletRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.aiServiceClient = aiServiceClient;
        this.fallbackService = fallbackService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public AnalysisResponse generate(Long userId, CurrencyCode currency) {
        ZoneId zone = lockAndGetZone(userId);
        LocalDate plannedMonth = LocalDate.now(zone).minusMonths(1).withDayOfMonth(1);
        return generateForMonth(userId, currency, plannedMonth, true);
    }

    @Transactional
    public AnalysisResponse generateScheduled(Long userId, CurrencyCode currency, LocalDate plannedMonth) {
        lockAndGetZone(userId);
        var existing = analysisRepository.findByUserIdAndPlannedMonthAndCurrency(
            userId, plannedMonth, currency.name());
        if (existing.isPresent()) return toResponse(existing.get());
        PreparedData prepared = prepare(userId, currency, plannedMonth);
        if (!prepared.eligible()) {
            return null;
        }
        return persist(userId, currency, plannedMonth, prepared);
    }

    private AnalysisResponse generateForMonth(Long userId, CurrencyCode currency,
                                              LocalDate plannedMonth, boolean countRequest) {
        PreparedData prepared = prepare(userId, currency, plannedMonth);
        if (!prepared.eligible()) {
            FinancialAnalysisEntity existing = analysisRepository
                .findByUserIdAndPlannedMonthAndCurrency(userId, plannedMonth, currency.name())
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "There is not enough eligible data for this month and currency."
                ));
            if (countRequest) {
                incrementDailyRequestCount(userId, LocalDate.now(accountZone(userId)));
            }
            return toResponse(existing);
        }
        if (countRequest) {
            incrementDailyRequestCount(userId, LocalDate.now(accountZone(userId)));
        }
        return persist(userId, currency, plannedMonth, prepared);
    }

    private AnalysisResponse persist(Long userId, CurrencyCode currency, LocalDate plannedMonth,
                                     PreparedData prepared) {
        FinancialAnalysisEntity existing = analysisRepository
            .findByUserIdAndPlannedMonthAndCurrency(userId, plannedMonth, currency.name())
            .orElse(null);
        JsonNode candidate;
        String source;
        try {
            JsonNode providerOutput = aiServiceClient.generate(prepared.aiInput());
            candidate = validateAndMapCandidate(providerOutput, prepared, currency, plannedMonth);
            source = "AI";
        } catch (RuntimeException ex) {
            if (existing != null) return toResponse(existing);
            candidate = fallbackService.create(prepared.aiInputNode());
            candidate = validateAndMapCandidate(candidate, prepared, currency, plannedMonth);
            source = "BASIC";
        }

        int generation = existing == null ? 1 : existing.getGenerationNumber() + 1;
        var snapshot = objectMapper.valueToTree(prepared.snapshot());
        var storedResult = candidate.deepCopy();
        ((com.fasterxml.jackson.databind.node.ObjectNode) storedResult)
            .set("baselineIncome", objectMapper.valueToTree(moneyValue(currency,
                new BigDecimal(prepared.baselineIncome()))));
        ((com.fasterxml.jackson.databind.node.ObjectNode) storedResult)
            .put("dataPeriodStart", plannedMonth.toString());
        ((com.fasterxml.jackson.databind.node.ObjectNode) storedResult)
            .put("dataPeriodEnd", plannedMonth.withDayOfMonth(plannedMonth.lengthOfMonth()).toString());
        ((com.fasterxml.jackson.databind.node.ObjectNode) storedResult).put("currency", currency.name());

        var saved = existing == null
            ? analysisRepository.saveAndFlush(new FinancialAnalysisEntity(
                userId, plannedMonth, currency.name(), source,                 prepared.baselineMonths() < 3,
                generation, snapshot, storedResult, prepared.dataVersion(), Instant.now()))
                : updateExisting(existing, source, prepared, snapshot, storedResult, generation);
        return toResponse(saved);
    }

    private FinancialAnalysisEntity updateExisting(FinancialAnalysisEntity existing, String source,
                                                   PreparedData prepared, JsonNode snapshot,
                                                   JsonNode storedResult, int generation) {
        existing.regenerate(source, prepared.baselineMonths() < 3, generation,
            snapshot, storedResult, prepared.dataVersion(), Instant.now());
        return analysisRepository.saveAndFlush(existing);
    }

    @Transactional(readOnly = true)
    public AnalysisResponse current(Long userId, CurrencyCode currency, LocalDate month) {
        ZoneId zone = accountZone(userId);
        LocalDate plannedMonth = month == null
            ? LocalDate.now(zone).minusMonths(1).withDayOfMonth(1)
            : month.withDayOfMonth(1);
        if (currency == null) {
            return analysisRepository.findFirstByUserIdAndPlannedMonthOrderByUpdatedAtDescIdDesc(
                    userId, plannedMonth)
                .map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Analysis not found."));
        }
        return analysisRepository.findByUserIdAndPlannedMonthAndCurrency(
                userId, plannedMonth, currency.name())
            .map(this::toResponse)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Analysis not found."));
    }

    @Transactional(readOnly = true)
    public AnalysisPage history(Long userId, String cursor, int pageSize) {
        ensureActiveUser(userId);
        if (pageSize < 1 || pageSize > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "pageSize must be between 1 and 100.");
        }
        Cursor parsed = parseCursor(cursor);
        List<FinancialAnalysisEntity> fetched = analysisRepository.findHistoryPage(
            userId, parsed == null ? MAX_DATE : parsed.month(),
            parsed == null ? 0L : parsed.id(), PageRequest.of(0, pageSize + 1));
        boolean hasMore = fetched.size() > pageSize;
        List<FinancialAnalysisEntity> page = hasMore
            ? new ArrayList<>(fetched.subList(0, pageSize)) : fetched;
        String next = hasMore ? encodeCursor(
            page.get(page.size() - 1).getPlannedMonth(), page.get(page.size() - 1).getId()) : null;
        return new AnalysisPage(page.stream().map(this::toResponse).toList(), new PageInfo(next, hasMore));
    }

    @Transactional(readOnly = true)
    public PreparedData prepareForApplication(Long userId, LocalDate plannedMonth, CurrencyCode currency) {
        return prepare(userId, currency, plannedMonth);
    }

    private PreparedData prepare(Long userId, CurrencyCode currency, LocalDate plannedMonth) {
        ensureActiveUser(userId);
        LocalDate monthStart = plannedMonth.withDayOfMonth(1);
        LocalDate monthEnd = monthStart.withDayOfMonth(monthStart.lengthOfMonth());
        LocalDate baselineStart = monthStart.minusMonths(3);
        TreeMap<Long, CategoryAggregate> aggregates = new TreeMap<>();

        jdbcTemplate.query("""
            SELECT t.category_id, c.name AS category_name, c.type AS category_type,
                   t.type, SUM(t.amount) AS amount
            FROM personal_transactions t
            JOIN personal_wallets w ON w.id = t.wallet_id
            JOIN categories c ON c.id = t.category_id
            WHERE w.user_id = ? AND w.currency_code = ? AND t.scope = 'PERSONAL'
              AND t.deleted_at IS NULL AND t.transaction_date BETWEEN ? AND ?
            GROUP BY t.category_id, c.name, c.type, t.type
            """, rs -> {
            long id = rs.getLong("category_id");
            CategoryAggregate aggregate = aggregates.get(id);
            if (aggregate == null) {
                aggregate = new CategoryAggregate(id, rs.getString("category_name"),
                    rs.getString("category_type"));
                aggregates.put(id, aggregate);
            }
            BigDecimal amount = rs.getBigDecimal("amount");
            if ("INCOME".equals(rs.getString("type"))) aggregate.personalIncome = amount;
            else aggregate.personalSpending = amount;
        }, userId, currency.name(), monthStart, monthEnd);

        jdbcTemplate.query("""
            SELECT e.category_id, c.name AS category_name, c.type AS category_type,
                   SUM(s.amount) AS amount
            FROM group_expenses e
            JOIN categories c ON c.id = e.category_id
            JOIN group_expense_splits s ON s.expense_id = e.id
            JOIN group_members m ON m.id = s.member_id
            JOIN groups g ON g.id = e.group_id
            WHERE m.user_id = ? AND g.currency_code = ? AND e.expense_date BETWEEN ? AND ?
            GROUP BY e.category_id, c.name, c.type
            """, rs -> {
            long id = rs.getLong("category_id");
            CategoryAggregate aggregate = aggregates.get(id);
            if (aggregate == null) {
                aggregate = new CategoryAggregate(id, rs.getString("category_name"),
                    rs.getString("category_type"));
                aggregates.put(id, aggregate);
            }
            aggregate.groupSpending = rs.getBigDecimal("amount");
        }, userId, currency.name(), monthStart, monthEnd);

        Map<Long, BigDecimal> baselineSpending = new LinkedHashMap<>();
        jdbcTemplate.query("""
            SELECT category_id, SUM(amount) AS amount FROM (
                SELECT t.category_id, SUM(t.amount) AS amount
                FROM personal_transactions t
                JOIN personal_wallets w ON w.id = t.wallet_id
                WHERE w.user_id = ? AND w.currency_code = ? AND t.scope = 'PERSONAL'
                  AND t.type = 'EXPENSE' AND t.deleted_at IS NULL
                  AND t.transaction_date BETWEEN ? AND ?
                GROUP BY t.category_id
                UNION ALL
                SELECT e.category_id, SUM(s.amount) AS amount
                FROM group_expenses e
                JOIN group_expense_splits s ON s.expense_id = e.id
                JOIN group_members m ON m.id = s.member_id
                JOIN groups g ON g.id = e.group_id
                WHERE m.user_id = ? AND g.currency_code = ? AND e.expense_date BETWEEN ? AND ?
                GROUP BY e.category_id
            ) baseline
            GROUP BY category_id
            """, rs -> {
                baselineSpending.put(rs.getLong("category_id"), rs.getBigDecimal("amount"));
            },
            userId, currency.name(), baselineStart, monthStart.minusDays(1),
            userId, currency.name(), baselineStart, monthStart.minusDays(1));

        jdbcTemplate.query("""
            SELECT b.category_id, c.name AS category_name, c.type AS category_type, b.limit_amount
            FROM budgets b JOIN categories c ON c.id = b.category_id
            WHERE b.user_id = ? AND b.currency_code = ? AND b.period_type = 'MONTHLY'
              AND b.period_start = ? AND b.archived_at IS NULL
            """, rs -> {
            long id = rs.getLong("category_id");
            CategoryAggregate aggregate = aggregates.get(id);
            if (aggregate == null) {
                aggregate = new CategoryAggregate(id, rs.getString("category_name"),
                    rs.getString("category_type"));
                aggregates.put(id, aggregate);
            }
            aggregate.budget = rs.getBigDecimal("limit_amount");
        }, userId, currency.name(), monthStart);

        Integer baselineMonths = jdbcTemplate.queryForObject("""
            SELECT COUNT(DISTINCT month_start) FROM (
                SELECT date_trunc('month', t.transaction_date)::date AS month_start
                FROM personal_transactions t JOIN personal_wallets w ON w.id = t.wallet_id
                WHERE w.user_id = ? AND w.currency_code = ? AND t.scope = 'PERSONAL'
                  AND t.deleted_at IS NULL AND t.transaction_date BETWEEN ? AND ?
                UNION
                SELECT date_trunc('month', e.expense_date)::date
                FROM group_expenses e JOIN group_expense_splits s ON s.expense_id = e.id
                JOIN group_members m ON m.id = s.member_id JOIN groups g ON g.id = e.group_id
                WHERE m.user_id = ? AND g.currency_code = ? AND e.expense_date BETWEEN ? AND ?
            ) months
            """, Integer.class, userId, currency.name(), baselineStart, monthStart.minusDays(1),
            userId, currency.name(), baselineStart, monthStart.minusDays(1));
        if (baselineMonths == null) baselineMonths = 0;

        BigDecimal baselineIncome = jdbcTemplate.queryForObject("""
            SELECT COALESCE(SUM(t.amount), 0)
            FROM personal_transactions t JOIN personal_wallets w ON w.id = t.wallet_id
            WHERE w.user_id = ? AND w.currency_code = ? AND t.scope = 'PERSONAL'
              AND t.type = 'INCOME' AND t.deleted_at IS NULL
              AND t.transaction_date BETWEEN ? AND ?
            """, BigDecimal.class, userId, currency.name(), baselineStart, monthStart.minusDays(1));
        if (baselineIncome == null) baselineIncome = BigDecimal.ZERO;
        int scale = currency == CurrencyCode.VND ? 0 : 2;
        if (baselineMonths > 0) {
            baselineIncome = baselineIncome.divide(BigDecimal.valueOf(baselineMonths), scale,
                java.math.RoundingMode.HALF_UP);
        }

        long baselineDivisor = Math.max(1, baselineMonths);
        baselineSpending.forEach((id, amount) -> {
            CategoryAggregate aggregate = aggregates.get(id);
            if (aggregate == null) {
                aggregate = new CategoryAggregate(id, categoryName(id), categoryType(id));
                aggregates.put(id, aggregate);
            }
            aggregate.baselineAverage = amount.divide(BigDecimal.valueOf(baselineDivisor), scale,
                java.math.RoundingMode.HALF_UP);
        });

        List<Map<String, Object>> goals = new ArrayList<>();
        Map<String, Map<String, Object>> goalReferences = new LinkedHashMap<>();
        int goalIndex = 0;
        for (Map<String, Object> row : jdbcTemplate.queryForList("""
            SELECT g.id, g.target_amount, g.target_date,
                   COALESCE(SUM(CASE WHEN c.type = 'ALLOCATE' THEN c.amount
                                     WHEN c.type = 'RELEASE' THEN -c.amount ELSE 0 END), 0) AS saved_amount
            FROM savings_goals g LEFT JOIN savings_contributions c ON c.goal_id = g.id
            WHERE g.user_id = ? AND g.currency_code = ? AND g.archived_at IS NULL
            GROUP BY g.id
            ORDER BY g.id
            """, userId, currency.name())) {
            String reference = "G" + (++goalIndex);
            goalReferences.put(reference, Map.of("id", ((Number) row.get("id")).longValue()));
            Map<String, Object> goal = new LinkedHashMap<>();
            goal.put("reference", reference);
            goal.put("targetAmount", money(currency, (BigDecimal) row.get("target_amount")));
            goal.put("savedAmount", money(currency, (BigDecimal) row.get("saved_amount")));
            goal.put("targetDate", row.get("target_date") == null ? null : row.get("target_date").toString());
            goals.add(goal);
        }

        Map<String, Map<String, Object>> categoryReferences = new LinkedHashMap<>();
        List<Map<String, Object>> categories = new ArrayList<>();
        int categoryIndex = 0;
        for (CategoryAggregate aggregate : aggregates.values()) {
            String reference = "C" + (++categoryIndex);
            categoryReferences.put(reference, Map.of(
                "id", aggregate.id, "name", aggregate.name, "type", aggregate.type));
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("reference", reference);
            item.put("personalIncome", money(currency, aggregate.personalIncome));
            item.put("personalSpending", money(currency, aggregate.personalSpending));
            item.put("groupSpending", money(currency, aggregate.groupSpending));
            if (aggregate.budget != null && "EXPENSE".equals(aggregate.type)) {
                item.put("personalBudgetLimit", money(currency, aggregate.budget));
            }
            if (aggregate.baselineAverage != null) {
                item.put("baselineAverage", money(currency, aggregate.baselineAverage));
            }
            categories.add(item);
        }

        BigDecimal currentIncome = aggregates.values().stream()
            .map(a -> a.personalIncome).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal currentSpending = aggregates.values().stream()
            .map(a -> a.personalSpending.add(a.groupSpending)).reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean eligible = currentIncome.signum() > 0 || currentSpending.signum() > 0;

        Map<String, Object> baseline = Map.of(
            "monthCount", Math.min(3, baselineMonths),
            "income", money(currency, baselineIncome)
        );
        Map<String, Object> period = Map.of("start", monthStart.toString(), "end", monthEnd.toString());
        Map<String, Object> aiInput = new LinkedHashMap<>();
        aiInput.put("schemaVersion", 1);
        aiInput.put("period", period);
        aiInput.put("currency", currency.name());
        aiInput.put("baseline", baseline);
        aiInput.put("categories", categories);
        aiInput.put("goals", goals);
        String dataVersion = sha256(objectMapper.valueToTree(aiInput).toString());
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("aiInput", aiInput);
        snapshot.put("categoryReferences", categoryReferences);
        snapshot.put("goalReferences", goalReferences);
        snapshot.put("baselineIncome", money(currency, baselineIncome));
        snapshot.put("dataVersion", dataVersion);
        return new PreparedData(aiInput, objectMapper.valueToTree(aiInput), snapshot,
            dataVersion, Math.min(3, baselineMonths), money(currency, baselineIncome),
            Map.copyOf(categoryReferences), Map.copyOf(goalReferences), eligible);
    }

    private JsonNode validateAndMapCandidate(JsonNode candidate, PreparedData prepared,
                                             CurrencyCode currency, LocalDate plannedMonth) {
        if (candidate == null || !candidate.path("summary").isTextual()
            || !candidate.path("anomalies").isArray()
            || !candidate.path("budgetSuggestions").isArray()
            || !candidate.path("goalAssessments").isArray()) {
            throw new IllegalArgumentException("Analysis candidate is incomplete.");
        }
        Map<String, Map<String, Object>> categoryReferences = prepared.categoryReferences();
        List<Map<String, Object>> anomalies = new ArrayList<>();
        Set<String> anomalyKeys = new java.util.HashSet<>();
        for (JsonNode anomaly : candidate.path("anomalies")) {
            String ref = anomaly.path("categoryReference").asText(null);
            Map<String, Object> category = ref == null ? null : categoryReferences.get(ref);
            if (category == null) throw new IllegalArgumentException("Unknown analysis category reference.");
            String reason = anomaly.path("reasonCode").asText();
            if (!"OVER_BUDGET".equals(reason) && !"ABOVE_BASELINE".equals(reason)) {
                throw new IllegalArgumentException("Invalid anomaly reason.");
            }
            if (!anomalyKeys.add(ref + ":" + reason)
                || !meetsAnomalyThreshold(prepared.aiInputNode(), ref, reason)) {
                throw new IllegalArgumentException("Analysis anomaly does not meet its required threshold.");
            }
            Map<String, Object> item = outputCategory(category, currency);
            item.put("reasonCode", reason);
            item.put("explanation", boundedText(anomaly.path("explanation").asText()));
            anomalies.add(item);
        }
        List<Map<String, Object>> suggestions = new ArrayList<>();
        Set<String> suggestionReferences = new java.util.HashSet<>();
        for (JsonNode suggestion : candidate.path("budgetSuggestions")) {
            String ref = suggestion.path("categoryReference").asText(null);
            Map<String, Object> category = ref == null ? null : categoryReferences.get(ref);
            if (category == null) throw new IllegalArgumentException("Unknown analysis suggestion reference.");
            if (!suggestionReferences.add(ref)) {
                throw new IllegalArgumentException("Duplicate analysis budget suggestion.");
            }
            if (!"EXPENSE".equals(category.get("type"))) {
                throw new IllegalArgumentException("Budget suggestions must reference expense categories.");
            }
            BigDecimal limit = normalizeAmount(currency, suggestion.path("suggestedLimit").asText());
            if (limit.signum() <= 0) throw new IllegalArgumentException("Suggested limit must be positive.");
            Map<String, Object> item = outputCategory(category, currency);
            item.put("suggestedLimit", moneyValue(currency, limit));
            item.put("explanation", boundedText(suggestion.path("explanation").asText()));
            item.put("periodStart", plannedMonth.toString());
            suggestions.add(item);
        }

        addRequiredAnomalies(prepared.aiInputNode(), categoryReferences, anomalies, currency);
        List<Map<String, Object>> goalAssessments = new ArrayList<>();
        for (JsonNode assessment : candidate.path("goalAssessments")) {
            String ref = assessment.path("goalReference").asText(null);
            Map<String, Object> goal = ref == null ? null : prepared.goalReferences().get(ref);
            if (goal == null) throw new IllegalArgumentException("Unknown analysis goal reference.");
            String status = assessment.path("status").asText();
            if (!List.of("ON_TRACK", "SLIGHTLY_BEHIND", "BEHIND", "NO_DEADLINE").contains(status)) {
                throw new IllegalArgumentException("Invalid goal assessment status.");
            }
            Map<String, Object> item = new LinkedHashMap<>(goal);
            item.put("status", status);
            item.put("explanation", boundedText(assessment.path("explanation").asText()));
            goalAssessments.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("summary", boundedText(candidate.path("summary").asText()));
        result.put("anomalies", anomalies);
        result.put("budgetSuggestions", suggestions);
        JsonNode savingsReserve = candidate.get("savingsReserve");
        BigDecimal reserve = savingsReserve == null || savingsReserve.isNull()
            ? null : normalizeAmount(currency, savingsReserve.asText());
        if (reserve != null && reserve.signum() < 0) {
            throw new IllegalArgumentException("Savings reserve cannot be negative.");
        }
        result.put("savingsReserve", reserve == null ? null : moneyValue(currency, reserve));
        result.put("goalAssessments", goalAssessments);
        result.put("excludedData", List.of("direct identity", "user-entered names", "notes", "receipt images"));
        return objectMapper.valueToTree(result);
    }

    private void addRequiredAnomalies(JsonNode input,
                                      Map<String, Map<String, Object>> categoryReferences,
                                      List<Map<String, Object>> anomalies,
                                      CurrencyCode currency) {
        for (JsonNode category : input.path("categories")) {
            String ref = category.path("reference").asText();
            BigDecimal spending = decimal(category.path("personalSpending").asText())
                .add(decimal(category.path("groupSpending").asText()));
            BigDecimal budget = category.has("personalBudgetLimit")
                ? decimal(category.path("personalBudgetLimit").asText()) : BigDecimal.ZERO;
            BigDecimal baseline = category.has("baselineAverage")
                ? decimal(category.path("baselineAverage").asText()) : BigDecimal.ZERO;
            Map<String, Object> categoryRef = categoryReferences.get(ref);
            if (categoryRef == null) continue;
            if (budget.signum() > 0 && spending.compareTo(budget) > 0) {
                addRequiredAnomaly(categoryRef, "OVER_BUDGET", anomalies, currency);
            }
            if (baseline.signum() > 0
                && spending.compareTo(baseline.multiply(new BigDecimal("1.30"))) > 0) {
                addRequiredAnomaly(categoryRef, "ABOVE_BASELINE", anomalies, currency);
            }
        }
    }

    private static void addRequiredAnomaly(Map<String, Object> category, String reason,
                                           List<Map<String, Object>> anomalies, CurrencyCode currency) {
        if (anomalies.stream().anyMatch(a -> category.get("id").equals(a.get("categoryId"))
            && reason.equals(a.get("reasonCode")))) return;
        Map<String, Object> required = outputCategory(category, currency);
        required.put("reasonCode", reason);
        required.put("explanation", "Spending met the configured threshold for this anomaly.");
        anomalies.add(required);
    }

    private static boolean meetsAnomalyThreshold(JsonNode input, String reference, String reason) {
        for (JsonNode category : input.path("categories")) {
            if (!reference.equals(category.path("reference").asText())) continue;
            BigDecimal spending = decimal(category.path("personalSpending").asText())
                .add(decimal(category.path("groupSpending").asText()));
            if ("OVER_BUDGET".equals(reason)) {
                BigDecimal budget = category.has("personalBudgetLimit")
                    ? decimal(category.path("personalBudgetLimit").asText()) : BigDecimal.ZERO;
                return budget.signum() > 0 && spending.compareTo(budget) > 0;
            }
            BigDecimal baseline = category.has("baselineAverage")
                ? decimal(category.path("baselineAverage").asText()) : BigDecimal.ZERO;
            return baseline.signum() > 0
                && spending.compareTo(baseline.multiply(new BigDecimal("1.30"))) > 0;
        }
        return false;
    }

    private static Map<String, Object> outputCategory(Map<String, Object> category, CurrencyCode currency) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("categoryId", category.get("id"));
        result.put("categoryName", category.get("name"));
        result.put("categoryType", category.get("type"));
        result.put("currency", currency.name());
        return result;
    }

    private static Map<String, String> moneyValue(CurrencyCode currency, BigDecimal amount) {
        return Map.of("amount", money(currency, amount), "currency", currency.name());
    }

    private AnalysisResponse toResponse(FinancialAnalysisEntity entity) {
        return new AnalysisResponse(String.valueOf(entity.getId()), entity.getPlannedMonth(),
            CurrencyCode.valueOf(entity.getCurrency()), entity.getSource(), entity.isLimitedHistory(),
            entity.getGenerationNumber(), entity.getResult(), entity.getCreatedAt());
    }

    private ZoneId lockAndGetZone(Long userId) {
        walletRepository.lockActiveUser(userId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required."));
        return accountZone(userId);
    }

    private ZoneId accountZone(Long userId) {
        String timeZone = walletRepository.findActiveTimeZone(userId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required."));
        try {
            return ZoneId.of(timeZone);
        } catch (DateTimeException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                "The account time zone is invalid.", ex);
        }
    }

    private void ensureActiveUser(Long userId) {
        if (walletRepository.findActiveTimeZone(userId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required.");
        }
    }

    private void incrementDailyRequestCount(Long userId, LocalDate localDate) {
        try {
            jdbcTemplate.queryForObject("""
                INSERT INTO financial_analysis_daily_requests (user_id, local_date, request_count)
                VALUES (?, ?, 1)
                ON CONFLICT (user_id, local_date) DO UPDATE
                SET request_count = financial_analysis_daily_requests.request_count + 1,
                    updated_at = NOW()
                WHERE financial_analysis_daily_requests.request_count < 5
                RETURNING request_count
                """, Integer.class, userId, localDate);
        } catch (EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                "The daily analysis request limit has been reached.");
        }
    }

    private static String money(CurrencyCode currency, BigDecimal amount) {
        return Money.of(currency.name(), amount == null ? BigDecimal.ZERO : amount).amount().toPlainString();
    }

    private static BigDecimal normalizeAmount(CurrencyCode currency, String value) {
        try {
            return Money.of(currency.name(), new BigDecimal(value)).amount();
        } catch (NumberFormatException | ArithmeticException ex) {
            throw new IllegalArgumentException("Analysis amount is invalid for its currency.", ex);
        }
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }

    private static String boundedText(String text) {
        if (text == null || text.isBlank() || text.length() > 1000) {
            throw new IllegalArgumentException("Analysis text is missing or too long.");
        }
        return text;
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable.", ex);
        }
    }

    private String categoryName(long categoryId) {
        return jdbcTemplate.queryForObject("SELECT name FROM categories WHERE id = ?", String.class, categoryId);
    }

    private String categoryType(long categoryId) {
        return jdbcTemplate.queryForObject("SELECT type FROM categories WHERE id = ?", String.class, categoryId);
    }

    private Cursor parseCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) return null;
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            String[] parts = decoded.split(":", -1);
            if (parts.length != 2) throw new IllegalArgumentException();
            LocalDate month = LocalDate.parse(parts[0]);
            long id = Long.parseLong(parts[1]);
            if (month.getDayOfMonth() != 1 || id < 1) throw new IllegalArgumentException();
            return new Cursor(month, id);
        } catch (IllegalArgumentException | DateTimeException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid analysis cursor.");
        }
    }

    private static String encodeCursor(LocalDate month, Long id) {
        String value = month + ":" + id;
        return Base64.getUrlEncoder().withoutPadding()
            .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private record Cursor(LocalDate month, Long id) {}

    public record PreparedData(Map<String, Object> aiInput, JsonNode aiInputNode,
                               Map<String, Object> snapshot, String dataVersion,
                               int baselineMonths, String baselineIncome,
                               Map<String, Map<String, Object>> categoryReferences,
                               Map<String, Map<String, Object>> goalReferences,
                               boolean eligible) {}

    private static final class CategoryAggregate {
        private final long id;
        private final String name;
        private final String type;
        private BigDecimal personalIncome = BigDecimal.ZERO;
        private BigDecimal personalSpending = BigDecimal.ZERO;
        private BigDecimal groupSpending = BigDecimal.ZERO;
        private BigDecimal budget;
        private BigDecimal baselineAverage;

        private CategoryAggregate(long id, String name, String type) {
            this.id = id;
            this.name = name;
            this.type = type;
        }
    }
}
