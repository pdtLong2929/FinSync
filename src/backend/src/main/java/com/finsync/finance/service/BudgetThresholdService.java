package com.finsync.finance.service;

import com.finsync.finance.entity.BudgetEntity;
import com.finsync.finance.repository.BudgetRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BudgetThresholdService {

    private final BudgetRepository budgetRepository;
    private final NotificationService notificationService;

    public BudgetThresholdService(
        BudgetRepository budgetRepository,
        NotificationService notificationService
    ) {
        this.budgetRepository = budgetRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public void evaluateForExpense(
        Long userId,
        Long categoryId,
        String currency,
        LocalDate transactionDate
    ) {
        if (userId == null || categoryId == null || currency == null || transactionDate == null) {
            return;
        }
        List<BudgetEntity> budgets = budgetRepository.findMatchingActiveBudgets(
            userId,
            categoryId,
            currency,
            transactionDate
        );
        for (BudgetEntity budget : budgets) {
            evaluateBudget(budget);
        }
    }

    @Transactional
    public void evaluateBudget(BudgetEntity budget) {
        BigDecimal spent = budgetRepository.sumPersonalExpenseForBudget(
            budget.getUserId(),
            budget.getCategory().getId(),
            budget.getCurrencyCode(),
            budget.getPeriodStart(),
            budget.getPeriodEnd()
        );
        if (spent == null) {
            spent = BigDecimal.ZERO;
        }
        double percentage = computePercentage(spent, budget.getLimitAmount());
        if (percentage >= 80.0) {
            notificationService.notifyBudgetThreshold(
                budget.getUserId(),
                budget.getId(),
                budget.getCategory().getName(),
                budget.getCurrencyCode(),
                80,
                budget.getPeriodStart(),
                spent,
                budget.getLimitAmount()
            );
        }
        if (percentage >= 100.0) {
            notificationService.notifyBudgetThreshold(
                budget.getUserId(),
                budget.getId(),
                budget.getCategory().getName(),
                budget.getCurrencyCode(),
                100,
                budget.getPeriodStart(),
                spent,
                budget.getLimitAmount()
            );
        }
    }

    public static double computePercentage(BigDecimal spent, BigDecimal limit) {
        if (limit == null || limit.signum() <= 0 || spent == null) {
            return 0.0;
        }
        return spent.multiply(BigDecimal.valueOf(100))
            .divide(limit, 2, RoundingMode.HALF_UP)
            .doubleValue();
    }
}
