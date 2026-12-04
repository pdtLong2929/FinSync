package com.finsync.service.impl;

import com.finsync.entity.AiAnalysis;
import com.finsync.entity.Budget;
import com.finsync.entity.GroupMember;
import com.finsync.entity.Notification;
import com.finsync.entity.Settlement;
import com.finsync.entity.User;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.NotificationType;
import com.finsync.repository.BudgetRepository;
import com.finsync.repository.NotificationRepository;
import com.finsync.repository.PersonalTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Emits deduplicated in-app notifications within the caller's database transaction. */
@Component
@RequiredArgsConstructor
public class NotificationEmitter {

    private static final BigDecimal EIGHTY_PERCENT = new BigDecimal("80.00");
    private static final BigDecimal HUNDRED_PERCENT = new BigDecimal("100.00");

    private final NotificationRepository notifications;
    private final BudgetRepository budgets;
    private final PersonalTransactionRepository transactions;

    public void evaluateBudgetsForExpense(UUID userId, UUID categoryId, CurrencyCode currencyCode, LocalDate txDate) {
        if (userId == null || categoryId == null || currencyCode == null || txDate == null) {
            return;
        }
        List<Budget> active = budgets.findActiveMatchingBudgets(userId, categoryId, currencyCode, txDate);
        for (Budget budget : active) {
            evaluateBudgetAlerts(budget);
        }
    }

    public void evaluateBudgetAlerts(Budget budget) {
        if (budget == null || budget.isArchived()) {
            return;
        }
        UUID userId = budget.getUser().getId();
        BigDecimal spent = transactions.sumPersonalExpenseForBudget(
                userId,
                budget.getCategory().getId(),
                budget.getCurrencyCode(),
                budget.getPeriodStart(),
                budget.getPeriodEnd()
        );
        BigDecimal usagePercent = BudgetAndSavingsMath.computePercentage(spent, budget.getLimitAmount());
        if (usagePercent.compareTo(EIGHTY_PERCENT) >= 0) {
            emitBudgetAlert(budget, NotificationType.BUDGET_80, NotificationKeys.budget80(budget.getId()),
                    spent, usagePercent);
        }
        if (usagePercent.compareTo(HUNDRED_PERCENT) >= 0) {
            emitBudgetAlert(budget, NotificationType.BUDGET_100, NotificationKeys.budget100(budget.getId()),
                    spent, usagePercent);
        }
    }

    private void emitBudgetAlert(
            Budget budget,
            NotificationType type,
            String dedupKey,
            BigDecimal spent,
            BigDecimal usagePercent
    ) {
        UUID userId = budget.getUser().getId();
        if (notifications.existsByUser_IdAndDedupKey(userId, dedupKey)) {
            return;
        }
        String formattedSpent = MoneyValidation.format(spent);
        String formattedLimit = MoneyValidation.format(budget.getLimitAmount());
        String formattedPercent = MoneyValidation.format(usagePercent);

        Notification n = new Notification();
        n.setUser(budget.getUser());
        n.setType(type);
        n.setBudget(budget);
        n.setDedupKey(dedupKey);
        if (type == NotificationType.BUDGET_100) {
            n.setTitle("Budget exceeded: " + budget.getTitle());
            n.setBody("Personal spending reached " + formattedSpent + " " + budget.getCurrencyCode()
                    + " (" + formattedPercent + "% of your " + formattedLimit + " " + budget.getCurrencyCode()
                    + " limit).");
        } else {
            n.setTitle("Budget at 80%: " + budget.getTitle());
            n.setBody("Personal spending reached " + formattedSpent + " " + budget.getCurrencyCode()
                    + " (" + formattedPercent + "% of your " + formattedLimit + " " + budget.getCurrencyCode()
                    + " limit).");
        }
        notifications.saveAndFlush(n);
    }

    public void emitSettlementRecorded(Settlement settlement, GroupMember recordedBy) {
        if (settlement == null) {
            return;
        }
        String dedupKey = NotificationKeys.settlementRecorded(settlement.getId());
        CurrencyCode currency = settlement.getGroup().getCurrencyCode();
        String formattedAmount = MoneyValidation.format(settlement.getAmount());
        String groupName = settlement.getGroup().getName();
        String title = "Settlement recorded in " + groupName;
        String body = settlement.getPayerMember().getDisplayName() + " paid "
                + settlement.getReceiverMember().getDisplayName() + " "
                + formattedAmount + " " + currency + ".";

        notifyMemberIfCounterparty(settlement.getPayerMember(), recordedBy, settlement, dedupKey, title, body);
        notifyMemberIfCounterparty(settlement.getReceiverMember(), recordedBy, settlement, dedupKey, title, body);
    }

    private void notifyMemberIfCounterparty(
            GroupMember member,
            GroupMember recordedBy,
            Settlement settlement,
            String dedupKey,
            String title,
            String body
    ) {
        if (member == null || member.getUser() == null || !member.isActive()) {
            return;
        }
        if (recordedBy != null && member.getId().equals(recordedBy.getId())) {
            return;
        }
        User recipient = member.getUser();
        if (notifications.existsByUser_IdAndDedupKey(recipient.getId(), dedupKey)) {
            return;
        }
        Notification n = new Notification();
        n.setUser(recipient);
        n.setType(NotificationType.SETTLEMENT_RECORDED);
        n.setSettlement(settlement);
        n.setDedupKey(dedupKey);
        n.setTitle(title);
        n.setBody(body);
        notifications.saveAndFlush(n);
    }

    public void emitAiReady(AiAnalysis analysis) {
        if (analysis == null) {
            return;
        }
        UUID userId = analysis.getUser().getId();
        String dedupKey = NotificationKeys.aiReady(analysis.getId(), analysis.getGenerationNumber());
        if (notifications.existsByUser_IdAndDedupKey(userId, dedupKey)) {
            return;
        }
        Notification n = new Notification();
        n.setUser(analysis.getUser());
        n.setType(NotificationType.AI_READY);
        n.setAiAnalysisId(analysis.getId());
        n.setDedupKey(dedupKey);
        n.setTitle("AI financial plan ready for " + analysis.getAnalysisMonth().toString().substring(0, 7));
        n.setBody("Your " + analysis.getSource().name() + " advisory report (#"
                + analysis.getGenerationNumber() + ", " + analysis.getCurrencyCode()
                + ") is ready to review.");
        notifications.saveAndFlush(n);
    }
}
