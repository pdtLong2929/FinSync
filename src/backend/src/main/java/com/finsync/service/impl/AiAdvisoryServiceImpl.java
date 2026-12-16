package com.finsync.service.impl;

import com.finsync.dto.AiAdvisoryDtos.AiAnalysisResponse;
import com.finsync.dto.AiAdvisoryDtos.ApplyAiBudgetsRequest;
import com.finsync.dto.AiAdvisoryDtos.BudgetApplyItem;
import com.finsync.dto.AiAdvisoryDtos.GenerateAiAnalysisRequest;
import com.finsync.entity.AiAnalysis;
import com.finsync.entity.Budget;
import com.finsync.entity.Category;
import com.finsync.entity.GroupExpenseSplit;
import com.finsync.entity.PersonalTransaction;
import com.finsync.entity.SavingsGoal;
import com.finsync.entity.User;
import com.finsync.entity.enums.AiAnalysisSource;
import com.finsync.entity.enums.BudgetPeriodType;
import com.finsync.entity.enums.CategoryType;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.TransactionType;
import com.finsync.exception.ApiException;
import com.finsync.repository.AiAnalysisRepository;
import com.finsync.repository.BudgetRepository;
import com.finsync.repository.CategoryRepository;
import com.finsync.repository.GroupExpenseSplitRepository;
import com.finsync.repository.PersonalTransactionRepository;
import com.finsync.repository.SavingsContributionRepository;
import com.finsync.repository.SavingsGoalRepository;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.AiAdvisoryClient;
import com.finsync.service.AiAdvisoryService;
import com.finsync.service.impl.AiAdvisoryEngine.AnonymizedPayload;
import com.finsync.service.impl.AiAdvisoryEngine.CategoryMetricInput;
import com.finsync.service.impl.AiAdvisoryEngine.GoalMetricInput;
import com.finsync.service.impl.AiAdvisoryEngine.PreparedAdvisoryInput;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AiAdvisoryServiceImpl implements AiAdvisoryService {

    private final GroupAccessSupport access;
    private final PersonalBalanceSupport balanceSupport;
    private final AiAnalysisRepository aiAnalyses;
    private final PersonalTransactionRepository personalTransactions;
    private final GroupExpenseSplitRepository groupSplits;
    private final BudgetRepository budgets;
    private final SavingsGoalRepository goals;
    private final SavingsContributionRepository contributions;
    private final CategoryRepository categories;
    private final AiAdvisoryClient aiClient;
    private final AiRateLimiter rateLimiter;
    private final NotificationEmitter notificationEmitter;
    private final TransactionTemplate tx;
    private final PlatformTransactionManager txManager;
    private final ObjectMapper json;

    private record GenerationContext(
            UUID userId,
            String timeZone,
            AiAnalysisResponse cachedResponse,
            PreparedAdvisoryInput prepared,
            int expectedGeneration,
            long expectedVersion
    ) {}

    @Override
    @Transactional(readOnly = true)
    public List<AiAnalysisResponse> listAnalyses(SessionPrincipal principal) {
        User user = access.requireActiveUser(principal);
        return aiAnalyses.findByUser_IdOrderByAnalysisMonthDesc(user.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AiAnalysisResponse getAnalysis(SessionPrincipal principal, String month) {
        User user = access.requireActiveUser(principal);
        LocalDate analysisMonth = ReportAnalyticsMath.parseYearMonth(month).atDay(1);
        AiAnalysis found = aiAnalyses.findByUser_IdAndAnalysisMonth(user.getId(), analysisMonth)
                .orElseThrow(() -> new ApiException(404, "AI_ANALYSIS_NOT_FOUND",
                        "No AI analysis found for this month"));
        return toResponse(found);
    }

    @Override
    public AiAnalysisResponse generateOrGetAnalysis(SessionPrincipal principal, GenerateAiAnalysisRequest request) {
        YearMonth planYm = ReportAnalyticsMath.parseYearMonth(request.month());
        LocalDate analysisMonth = planYm.atDay(1);

        // Phase 1 (short read-only transaction): check cache or prepare input without holding locks during AI call.
        TransactionTemplate readTx = new TransactionTemplate(txManager);
        readTx.setReadOnly(true);
        GenerationContext ctx = readTx.execute(status -> {
            User user = access.requireActiveUser(principal);
            Optional<AiAnalysis> existingOpt = aiAnalyses.findByUser_IdAndAnalysisMonth(user.getId(), analysisMonth);
            if (existingOpt.isPresent() && !request.regenerate()) {
                return new GenerationContext(user.getId(), user.getTimeZone(),
                        toResponse(existingOpt.get()), null, 0, -1L);
            }
            CurrencyCode effectiveCurrency = existingOpt.isPresent()
                    ? existingOpt.get().getCurrencyCode()
                    : (request.currencyCode() != null ? request.currencyCode() : user.getDefaultCurrency());

            PreparedAdvisoryInput prepared = prepareInput(user.getId(), planYm, effectiveCurrency);
            int expectedGen = existingOpt.map(AiAnalysis::getGenerationNumber).orElse(0);
            long expectedVer = existingOpt.map(AiAnalysis::getVersion).orElse(-1L);
            return new GenerationContext(user.getId(), user.getTimeZone(), null, prepared, expectedGen, expectedVer);
        });

        if (ctx != null && ctx.cachedResponse() != null) {
            return ctx.cachedResponse();
        }
        if (ctx == null || ctx.prepared() == null) {
            throw new IllegalStateException("Failed to prepare AI advisory context");
        }

        // Phase 2 (Redis quota + external HTTP call outside any DB transaction):
        rateLimiter.consumeOrThrow(ctx.userId(), ctx.timeZone());

        PreparedAdvisoryInput prepared = ctx.prepared();
        Map<String, Object> inputSnapshot = AiAdvisoryEngine.buildInputSnapshot(prepared);
        AnonymizedPayload anonymized = AiAdvisoryEngine.anonymizeForExternalAi(prepared);

        Optional<Map<String, Object>> externalRaw = aiClient.analyze(anonymized.body());
        Optional<Map<String, Object>> validatedAi = externalRaw.flatMap(raw ->
                AiAdvisoryEngine.validateAndRestoreExternalResult(
                        raw, anonymized, prepared.currencyCode(), prepared.incomeBaseline()));

        AiAnalysisSource finalSource = validatedAi.isPresent() ? AiAnalysisSource.AI : AiAnalysisSource.BASIC;
        Map<String, Object> finalResult = validatedAi.orElseGet(() -> AiAdvisoryEngine.buildBasicResult(prepared));

        // Phase 3 (short write transaction): lock user/analysis, verify generation/version, persist, notify.
        return tx.execute(status -> {
            User user = balanceSupport.lockActiveUser(principal);
            Optional<AiAnalysis> existingOpt = aiAnalyses.findByUserIdAndAnalysisMonthForUpdate(
                    user.getId(), analysisMonth);

            AiAnalysis target;
            if (existingOpt.isEmpty()) {
                if (ctx.expectedGeneration() != 0) {
                    throw new ApiException(409, "AI_ANALYSIS_CONFLICT",
                            "AI analysis state changed concurrently; please refresh");
                }
                target = new AiAnalysis();
                target.setUser(user);
                target.setAnalysisMonth(analysisMonth);
                target.setCurrencyCode(prepared.currencyCode());
                target.setGenerationNumber(1);
                target.setSchemaVersion(1);
                target.setApplicationHistoryJson("[]");
            } else {
                target = existingOpt.get();
                if (target.getGenerationNumber() != ctx.expectedGeneration()
                        || !target.getVersion().equals(ctx.expectedVersion())) {
                    throw new ApiException(409, "AI_ANALYSIS_CONFLICT",
                            "AI analysis was updated concurrently; please refresh");
                }
                target.setGenerationNumber(target.getGenerationNumber() + 1);
            }

            target.setSource(finalSource);
            target.setLimitedHistory(prepared.limitedHistory());
            target.setBaselineMonthCount(prepared.baselineMonthCount());
            target.setGeneratedAt(Instant.now());
            target.setInputSnapshotJson(writeJson(inputSnapshot));
            target.setResultJson(writeJson(finalResult));

            target = aiAnalyses.saveAndFlush(target);
            notificationEmitter.emitAiReady(target);
            return toResponse(target);
        });
    }

    @Override
    @Transactional
    public AiAnalysisResponse applyBudgetSuggestions(
            SessionPrincipal principal,
            UUID analysisId,
            ApplyAiBudgetsRequest request
    ) {
        User user = balanceSupport.lockActiveUser(principal);
        AiAnalysis analysis = aiAnalyses.findByIdAndUserIdForUpdate(analysisId, user.getId())
                .orElseThrow(() -> new ApiException(404, "AI_ANALYSIS_NOT_FOUND", "AI analysis not found"));

        String requestHash = computeApplyHash(analysisId, request);
        List<Map<String, Object>> history = readJsonList(analysis.getApplicationHistoryJson());
        for (Map<String, Object> entry : history) {
            Object existingReqId = entry.get("request_id");
            if (existingReqId != null && request.requestId().toString().equals(existingReqId.toString())) {
                String existingHash = String.valueOf(entry.get("request_hash"));
                IdempotencySupport.verifySameHash(existingHash, requestHash);
                return toResponse(analysis);
            }
        }

        if (!analysis.getVersion().equals(request.analysisVersion())
                || !analysis.getGenerationNumber().equals(request.generationNumber())) {
            throw new ApiException(409, "AI_ANALYSIS_CONFLICT",
                    "AI analysis changed since you opened it; please reload before applying");
        }

        CurrencyCode currency = analysis.getCurrencyCode();
        LocalDate periodStart = analysis.getAnalysisMonth();
        LocalDate periodEnd = periodStart.withDayOfMonth(periodStart.lengthOfMonth());

        Set<UUID> seenCategories = new HashSet<>();
        Map<UUID, Category> categoryMap = new LinkedHashMap<>();
        Map<UUID, BigDecimal> validatedLimits = new LinkedHashMap<>();
        BigDecimal totalRequested = BigDecimal.ZERO;

        for (BudgetApplyItem item : request.items()) {
            if (!seenCategories.add(item.categoryId())) {
                throw ApiException.invalid("items", "Duplicate categoryId in apply request");
            }
            Category category = categories.findById(item.categoryId())
                    .orElseThrow(() -> new ApiException(404, "CATEGORY_NOT_FOUND", "Category not found"));
            if (category.getArchivedAt() != null) {
                throw new ApiException(409, "CATEGORY_ARCHIVED",
                        "Category '" + category.getName() + "' is archived; please regenerate or refresh suggestions");
            }
            if (category.getType() != CategoryType.EXPENSE) {
                throw ApiException.invalid("items", "Only EXPENSE categories can be applied as budgets");
            }
            BigDecimal validatedLimit = MoneyValidation.requirePositiveAmount(
                    item.limitAmount(), currency, "limitAmount");
            categoryMap.put(category.getId(), category);
            validatedLimits.put(category.getId(), validatedLimit);
            totalRequested = totalRequested.add(validatedLimit);
        }

        BigDecimal incomeBaseline = extractIncomeBaseline(readJsonMap(analysis.getInputSnapshotJson()));
        if (totalRequested.compareTo(incomeBaseline) > 0 && !request.overIncomeConfirmed()) {
            throw new ApiException(422, "OVER_INCOME_CONFIRMATION_REQUIRED",
                    "Total budget allocations (" + MoneyValidation.format(totalRequested) + " " + currency
                            + ") exceed income baseline (" + MoneyValidation.format(incomeBaseline) + " " + currency
                            + "); set overIncomeConfirmed=true to proceed");
        }

        List<Map<String, Object>> changes = new ArrayList<>(request.items().size());
        for (BudgetApplyItem item : request.items()) {
            Category category = categoryMap.get(item.categoryId());
            BigDecimal nextLimit = validatedLimits.get(item.categoryId());

            Optional<Budget> existingBudgetOpt = budgets.findByUniquePeriodForUpdate(
                    user.getId(), category.getId(), currency, BudgetPeriodType.MONTHLY, periodStart);

            Budget budget;
            String beforeLimit = null;
            if (existingBudgetOpt.isPresent()) {
                budget = existingBudgetOpt.get();
                if (item.expectedBudgetVersion() != null
                        && !budget.getVersion().equals(item.expectedBudgetVersion())) {
                    throw new ApiException(409, "BUDGET_VERSION_CONFLICT",
                            "Budget for '" + category.getName() + "' changed; reload before applying");
                }
                beforeLimit = MoneyValidation.format(budget.getLimitAmount());
                budget.setLimitAmount(nextLimit);
                budget.setArchivedAt(null);
                budgets.flush();
            } else {
                if (item.expectedBudgetVersion() != null) {
                    throw new ApiException(409, "BUDGET_VERSION_CONFLICT",
                            "Expected existing budget version was not found; reload before applying");
                }
                budget = new Budget();
                budget.setUser(user);
                budget.setCategory(category);
                budget.setTitle(category.getName() + " (MONTHLY)");
                budget.setCurrencyCode(currency);
                budget.setPeriodType(BudgetPeriodType.MONTHLY);
                budget.setPeriodStart(periodStart);
                budget.setPeriodEnd(periodEnd);
                budget.setLimitAmount(nextLimit);
                budget = budgets.saveAndFlush(budget);
            }

            notificationEmitter.evaluateBudgetAlerts(budget);

            Map<String, Object> change = new LinkedHashMap<>();
            change.put("budget_id", budget.getId().toString());
            change.put("category_id", category.getId().toString());
            change.put("before_limit", beforeLimit);
            change.put("after_limit", MoneyValidation.format(nextLimit));
            change.put("period_start", periodStart.toString());
            changes.add(change);
        }

        Instant now = Instant.now();
        Map<String, Object> appEntry = new LinkedHashMap<>();
        appEntry.put("request_id", request.requestId().toString());
        appEntry.put("request_hash", requestHash);
        appEntry.put("applied_at", now.toString());
        appEntry.put("generation_number", analysis.getGenerationNumber());
        appEntry.put("actor_user_id", user.getId().toString());
        appEntry.put("currency_code", currency.name());
        appEntry.put("over_income_confirmed", request.overIncomeConfirmed());
        appEntry.put("changes", changes);

        List<Map<String, Object>> nextHistory = new ArrayList<>(history);
        nextHistory.add(appEntry);
        analysis.setApplicationHistoryJson(writeJson(nextHistory));
        analysis = aiAnalyses.saveAndFlush(analysis);

        return toResponse(analysis);
    }

    private PreparedAdvisoryInput prepareInput(UUID userId, YearMonth planYm, CurrencyCode currency) {
        YearMonth analyzedYm = planYm.minusMonths(1);
        LocalDate periodStart = analyzedYm.atDay(1);
        LocalDate periodEnd = analyzedYm.atEndOfMonth();

        YearMonth b1 = analyzedYm.minusMonths(3);
        YearMonth b2 = analyzedYm.minusMonths(2);
        YearMonth b3 = analyzedYm.minusMonths(1);
        LocalDate historyStart = b1.atDay(1);

        List<PersonalTransaction> allPersonal = personalTransactions.findPersonalForReport(
                userId, historyStart, periodEnd, currency);
        List<GroupExpenseSplit> allGroupSplits = groupSplits.findByUserIdAndCurrencyAndDateRange(
                userId, currency, historyStart, periodEnd);

        boolean hasAnalyzedData = allPersonal.stream().anyMatch(t -> !t.getTransactionDate().isBefore(periodStart))
                || allGroupSplits.stream().anyMatch(s -> !s.getExpense().getExpenseDate().isBefore(periodStart));
        if (!hasAnalyzedData) {
            throw new ApiException(422, "INSUFFICIENT_FINANCIAL_DATA",
                    "No personal transactions or group expense shares found for " + analyzedYm);
        }

        List<YearMonth> baselineCandidates = List.of(b1, b2, b3);
        Set<YearMonth> activeBaselineMonths = new HashSet<>();
        Map<UUID, Category> seenCategories = new LinkedHashMap<>();

        Map<UUID, BigDecimal> analyzedPersonalIncome = new HashMap<>();
        Map<UUID, BigDecimal> analyzedPersonalSpend = new HashMap<>();
        Map<UUID, BigDecimal> analyzedGroupSpend = new HashMap<>();
        Map<UUID, BigDecimal> baselinePersonalSpend = new HashMap<>();
        Map<YearMonth, BigDecimal> baselineIncomeByMonth = new HashMap<>();
        BigDecimal analyzedIncomeTotal = BigDecimal.ZERO;

        for (PersonalTransaction txRow : allPersonal) {
            Category cat = txRow.getCategory();
            seenCategories.putIfAbsent(cat.getId(), cat);
            YearMonth ym = YearMonth.from(txRow.getTransactionDate());
            if (ym.equals(analyzedYm)) {
                if (txRow.getType() == TransactionType.INCOME) {
                    analyzedIncomeTotal = analyzedIncomeTotal.add(txRow.getAmount());
                    analyzedPersonalIncome.merge(cat.getId(), txRow.getAmount(), BigDecimal::add);
                } else {
                    analyzedPersonalSpend.merge(cat.getId(), txRow.getAmount(), BigDecimal::add);
                }
            } else if (ym.isBefore(analyzedYm)) {
                activeBaselineMonths.add(ym);
                if (txRow.getType() == TransactionType.INCOME) {
                    baselineIncomeByMonth.merge(ym, txRow.getAmount(), BigDecimal::add);
                } else {
                    baselinePersonalSpend.merge(cat.getId(), txRow.getAmount(), BigDecimal::add);
                }
            }
        }

        for (GroupExpenseSplit split : allGroupSplits) {
            Category cat = split.getExpense().getCategory();
            seenCategories.putIfAbsent(cat.getId(), cat);
            YearMonth ym = YearMonth.from(split.getExpense().getExpenseDate());
            if (ym.equals(analyzedYm)) {
                analyzedGroupSpend.merge(cat.getId(), split.getAmount(), BigDecimal::add);
            } else if (ym.isBefore(analyzedYm)) {
                activeBaselineMonths.add(ym);
            }
        }

        List<String> baselineMonthStrings = baselineCandidates.stream()
                .filter(activeBaselineMonths::contains)
                .map(YearMonth::toString)
                .toList();

        int currencyScale = MoneyValidation.allowedScale(currency);
        BigDecimal incomeBaseline;
        if (!baselineMonthStrings.isEmpty()) {
            BigDecimal sumBaselineIncome = baselineIncomeByMonth.values().stream()
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            incomeBaseline = sumBaselineIncome
                    .divide(BigDecimal.valueOf(baselineMonthStrings.size()), currencyScale, RoundingMode.HALF_UP)
                    .setScale(2, RoundingMode.UNNECESSARY);
            if (incomeBaseline.signum() == 0 && analyzedIncomeTotal.signum() > 0) {
                incomeBaseline = analyzedIncomeTotal;
            }
        } else {
            incomeBaseline = analyzedIncomeTotal;
        }

        List<Budget> monthlyBudgets = budgets.findMonthlyBudgetsForMonth(userId, currency, periodStart);
        Map<UUID, BigDecimal> budgetLimitByCategory = new HashMap<>();
        for (Budget b : monthlyBudgets) {
            if (!b.isArchived()) {
                seenCategories.putIfAbsent(b.getCategory().getId(), b.getCategory());
                budgetLimitByCategory.put(b.getCategory().getId(), b.getLimitAmount());
            }
        }

        int baselineDivisor = Math.max(1, baselineMonthStrings.size());
        List<CategoryMetricInput> categoryInputs = new ArrayList<>(seenCategories.size());
        for (Category cat : seenCategories.values()) {
            BigDecimal baselineSum = baselinePersonalSpend.getOrDefault(cat.getId(), BigDecimal.ZERO);
            BigDecimal baselineAvg = baselineMonthStrings.isEmpty()
                    ? BigDecimal.ZERO
                    : baselineSum
                            .divide(BigDecimal.valueOf(baselineDivisor), currencyScale, RoundingMode.HALF_UP)
                            .setScale(2, RoundingMode.UNNECESSARY);
            categoryInputs.add(new CategoryMetricInput(
                    cat.getId(),
                    cat.getName(),
                    cat.getType(),
                    analyzedPersonalIncome.getOrDefault(cat.getId(), BigDecimal.ZERO),
                    analyzedPersonalSpend.getOrDefault(cat.getId(), BigDecimal.ZERO),
                    analyzedGroupSpend.getOrDefault(cat.getId(), BigDecimal.ZERO),
                    budgetLimitByCategory.get(cat.getId()),
                    baselineAvg
            ));
        }

        List<SavingsGoal> userGoals = goals.findByUser_IdOrderByCreatedAtDesc(userId).stream()
                .filter(g -> !g.isArchived() && g.getCurrencyCode() == currency)
                .toList();
        List<GoalMetricInput> goalInputs = new ArrayList<>(userGoals.size());
        for (SavingsGoal g : userGoals) {
            BigDecimal saved = contributions.sumNetSavedByGoalId(g.getId());
            goalInputs.add(new GoalMetricInput(
                    g.getId(), g.getName(), g.getTargetAmount(), saved, g.getStartDate(), g.getTargetDate()));
        }

        return new PreparedAdvisoryInput(
                planYm.atDay(1),
                periodStart,
                periodEnd,
                currency,
                baselineMonthStrings,
                incomeBaseline,
                categoryInputs,
                goalInputs
        );
    }

    private static BigDecimal extractIncomeBaseline(Map<String, Object> inputSnapshot) {
        if (inputSnapshot != null && inputSnapshot.get("baseline") instanceof Map<?, ?> baseline) {
            Object raw = baseline.get("income_baseline");
            if (raw != null) {
                try {
                    return new BigDecimal(raw.toString());
                } catch (NumberFormatException ignored) {
                    return BigDecimal.ZERO;
                }
            }
        }
        return BigDecimal.ZERO;
    }

    private static String computeApplyHash(UUID analysisId, ApplyAiBudgetsRequest request) {
        StringBuilder sb = new StringBuilder();
        sb.append(analysisId).append('|')
                .append(request.generationNumber()).append('|')
                .append(request.overIncomeConfirmed());
        for (BudgetApplyItem item : request.items()) {
            sb.append('|').append(item.categoryId()).append(':')
                    .append(MoneyValidation.format(item.limitAmount())).append(':')
                    .append(item.expectedBudgetVersion());
        }
        return IdempotencySupport.sha256(sb.toString());
    }

    private AiAnalysisResponse toResponse(AiAnalysis a) {
        return new AiAnalysisResponse(
                a.getId(),
                a.getAnalysisMonth().toString().substring(0, 7),
                a.getCurrencyCode(),
                a.getSource(),
                a.getGenerationNumber(),
                a.getSchemaVersion(),
                Boolean.TRUE.equals(a.getLimitedHistory()),
                a.getBaselineMonthCount() != null ? a.getBaselineMonthCount() : 0,
                a.getGeneratedAt(),
                readJsonMap(a.getInputSnapshotJson()),
                readJsonMap(a.getResultJson()),
                readJsonList(a.getApplicationHistoryJson()),
                a.getVersion(),
                a.getCreatedAt()
        );
    }

    private String writeJson(Object value) {
        return json.writeValueAsString(value);
    }

    private Map<String, Object> readJsonMap(String raw) {
        if (raw == null || raw.isBlank()) {
            return Map.of();
        }
        return json.readValue(raw, new TypeReference<Map<String, Object>>() {});
    }

    private List<Map<String, Object>> readJsonList(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return json.readValue(raw, new TypeReference<List<Map<String, Object>>>() {});
    }
}
