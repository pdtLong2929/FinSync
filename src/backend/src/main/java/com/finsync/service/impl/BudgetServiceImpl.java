package com.finsync.service.impl;

import com.finsync.dto.BudgetAndSavingsDtos.BudgetResponse;
import com.finsync.dto.BudgetAndSavingsDtos.CreateBudgetRequest;
import com.finsync.dto.BudgetAndSavingsDtos.UpdateBudgetRequest;
import com.finsync.dto.PersonalFinanceDtos.TransactionPageResponse;
import com.finsync.entity.Budget;
import com.finsync.entity.Category;
import com.finsync.entity.PersonalTransaction;
import com.finsync.entity.User;
import com.finsync.entity.enums.BudgetPeriodType;
import com.finsync.entity.enums.CategoryType;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.exception.ApiException;
import com.finsync.repository.BudgetRepository;
import com.finsync.repository.CategoryRepository;
import com.finsync.repository.PersonalTransactionRepository;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.BudgetService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BudgetServiceImpl implements BudgetService {

    private final GroupAccessSupport access;
    private final PersonalBalanceSupport balanceSupport;
    private final BudgetRepository budgets;
    private final CategoryRepository categories;
    private final PersonalTransactionRepository transactions;
    private final PersonalTransactionServiceImpl txMapper;
    private final NotificationEmitter notificationEmitter;

    @Override
    @Transactional(readOnly = true)
    public List<BudgetResponse> listBudgets(
            SessionPrincipal principal,
            CurrencyCode currencyCode,
            BudgetPeriodType periodType,
            LocalDate activeOn,
            boolean includeArchived
    ) {
        User user = access.requireActiveUser(principal);
        return budgets.findFiltered(user.getId(), currencyCode, periodType, activeOn, includeArchived).stream()
                .map(b -> toResponse(b, user.getId()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BudgetResponse getBudget(SessionPrincipal principal, UUID budgetId) {
        User user = access.requireActiveUser(principal);
        Budget budget = budgets.findByIdAndUserId(budgetId, user.getId())
                .orElseThrow(() -> new ApiException(404, "BUDGET_NOT_FOUND", "Budget not found"));
        return toResponse(budget, user.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionPageResponse listBudgetTransactions(SessionPrincipal principal, UUID budgetId, int page, int size) {
        User user = access.requireActiveUser(principal);
        Budget budget = budgets.findByIdAndUserId(budgetId, user.getId())
                .orElseThrow(() -> new ApiException(404, "BUDGET_NOT_FOUND", "Budget not found"));
        int boundedPage = Math.max(page, 0);
        int boundedSize = Math.min(Math.max(size, 1), 100);
        Page<PersonalTransaction> result = transactions.findPersonalExpensesForBudget(
                user.getId(),
                budget.getCategory().getId(),
                budget.getCurrencyCode(),
                budget.getPeriodStart(),
                budget.getPeriodEnd(),
                PageRequest.of(boundedPage, boundedSize)
        );
        return txMapper.mapTransactionPage(result);
    }

    @Override
    @Transactional
    public BudgetResponse createBudget(SessionPrincipal principal, CreateBudgetRequest request) {
        User user = balanceSupport.lockActiveUser(principal);
        Category category = categories.findById(request.categoryId())
                .orElseThrow(() -> new ApiException(404, "CATEGORY_NOT_FOUND", "Category not found"));
        if (category.getArchivedAt() != null || category.getType() != CategoryType.EXPENSE) {
            throw ApiException.invalid("categoryId", "Budget category must be an active EXPENSE category");
        }

        BudgetAndSavingsMath.PeriodRange range = BudgetAndSavingsMath.normalizePeriod(
                request.periodType(), request.referenceDate());
        BigDecimal limitAmount = MoneyValidation.requirePositiveAmount(
                request.limitAmount(), request.currencyCode(), "limitAmount");

        String title = request.title() == null || request.title().isBlank()
                ? category.getName() + " (" + request.periodType().name() + ")"
                : normalizeRequiredTitle(request.title());

        if (budgets.existsByUser_IdAndCategory_IdAndCurrencyCodeAndPeriodTypeAndPeriodStart(
                user.getId(), category.getId(), request.currencyCode(), request.periodType(), range.start())) {
            throw new ApiException(409, "BUDGET_ALREADY_EXISTS",
                    "A budget for this category, currency, and period already exists");
        }

        Budget budget = new Budget();
        budget.setUser(user);
        budget.setCategory(category);
        budget.setTitle(title);
        budget.setCurrencyCode(request.currencyCode());
        budget.setPeriodType(request.periodType());
        budget.setPeriodStart(range.start());
        budget.setPeriodEnd(range.end());
        budget.setLimitAmount(limitAmount);
        budget = budgets.saveAndFlush(budget);
        notificationEmitter.evaluateBudgetAlerts(budget);
        return toResponse(budget, user.getId());
    }

    @Override
    @Transactional
    public BudgetResponse updateBudget(SessionPrincipal principal, UUID budgetId, UpdateBudgetRequest request) {
        User user = balanceSupport.lockActiveUser(principal);
        Budget budget = budgets.findByIdAndUserIdForUpdate(budgetId, user.getId())
                .orElseThrow(() -> new ApiException(404, "BUDGET_NOT_FOUND", "Budget not found"));
        if (!budget.getVersion().equals(request.version())) {
            throw new ApiException(409, "BUDGET_VERSION_CONFLICT", "Budget changed; reload before saving");
        }
        if (budget.isArchived()) {
            throw new ApiException(409, "BUDGET_ARCHIVED", "Archived budget cannot be updated");
        }
        if (request.title() != null) {
            budget.setTitle(normalizeRequiredTitle(request.title()));
        }
        if (request.limitAmount() != null) {
            budget.setLimitAmount(MoneyValidation.requirePositiveAmount(
                    request.limitAmount(), budget.getCurrencyCode(), "limitAmount"));
        }
        budgets.flush();
        if (request.limitAmount() != null) {
            notificationEmitter.evaluateBudgetAlerts(budget);
        }
        return toResponse(budget, user.getId());
    }

    @Override
    @Transactional
    public BudgetResponse archiveBudget(SessionPrincipal principal, UUID budgetId) {
        User user = balanceSupport.lockActiveUser(principal);
        Budget budget = budgets.findByIdAndUserIdForUpdate(budgetId, user.getId())
                .orElseThrow(() -> new ApiException(404, "BUDGET_NOT_FOUND", "Budget not found"));
        if (budget.isArchived()) {
            throw new ApiException(409, "BUDGET_ALREADY_ARCHIVED", "Budget is already archived");
        }
        budget.setArchivedAt(Instant.now());
        budgets.flush();
        return toResponse(budget, user.getId());
    }

    @Override
    @Transactional
    public BudgetResponse unarchiveBudget(SessionPrincipal principal, UUID budgetId) {
        User user = balanceSupport.lockActiveUser(principal);
        Budget budget = budgets.findByIdAndUserIdForUpdate(budgetId, user.getId())
                .orElseThrow(() -> new ApiException(404, "BUDGET_NOT_FOUND", "Budget not found"));
        if (!budget.isArchived()) {
            throw new ApiException(409, "BUDGET_NOT_ARCHIVED", "Budget is not archived");
        }
        budget.setArchivedAt(null);
        budgets.flush();
        return toResponse(budget, user.getId());
    }

    private BudgetResponse toResponse(Budget budget, UUID userId) {
        BigDecimal spent = transactions.sumPersonalExpenseForBudget(
                userId,
                budget.getCategory().getId(),
                budget.getCurrencyCode(),
                budget.getPeriodStart(),
                budget.getPeriodEnd()
        );
        BigDecimal remaining = budget.getLimitAmount().subtract(spent);
        BigDecimal usagePercent = BudgetAndSavingsMath.computePercentage(spent, budget.getLimitAmount());
        String alertLevel = BudgetAndSavingsMath.determineBudgetAlertLevel(usagePercent);
        return new BudgetResponse(
                budget.getId(),
                budget.getCategory().getId(),
                budget.getCategory().getName(),
                budget.getTitle(),
                budget.getCurrencyCode(),
                budget.getPeriodType(),
                budget.getPeriodStart(),
                budget.getPeriodEnd(),
                MoneyValidation.format(budget.getLimitAmount()),
                MoneyValidation.format(spent),
                MoneyValidation.format(remaining),
                MoneyValidation.format(usagePercent),
                alertLevel,
                budget.isArchived(),
                budget.getArchivedAt(),
                budget.getVersion(),
                budget.getCreatedAt()
        );
    }

    private static String normalizeRequiredTitle(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.invalid("title", "title must not be blank");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 150) {
            throw ApiException.invalid("title", "Maximum length is 150");
        }
        return trimmed;
    }
}
