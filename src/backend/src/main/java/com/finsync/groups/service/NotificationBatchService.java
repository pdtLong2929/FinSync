package com.finsync.groups.service;

import com.finsync.admin.dto.AdminDtos.BatchRunItem;
import com.finsync.admin.entity.NotificationBatchRunEntity;
import com.finsync.admin.repository.NotificationBatchRunRepository;
import com.finsync.finance.entity.BudgetEntity;
import com.finsync.finance.repository.BudgetRepository;
import com.finsync.finance.service.BudgetThresholdService;
import com.finsync.finance.service.NotificationService;
import com.finsync.groups.dto.GroupBalanceDtos.DebtSuggestion;
import com.finsync.groups.dto.GroupBalanceDtos.GroupBalancesResponse;
import com.finsync.groups.entity.GroupEntity;
import com.finsync.groups.entity.GroupMemberEntity;
import com.finsync.groups.repository.GroupMemberRepository;
import com.finsync.groups.repository.GroupRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationBatchService {

    private static final Logger log = LoggerFactory.getLogger(NotificationBatchService.class);
    private static final int PAGE_SIZE = 100;

    private final BudgetRepository budgetRepository;
    private final BudgetThresholdService thresholdService;
    private final NotificationService notificationService;
    private final GroupRepository groupRepository;
    private final GroupMemberRepository memberRepository;
    private final GroupBalanceService balanceService;
    private final GroupReminderService reminderService;
    private final NotificationBatchRunRepository batchRunRepository;

    public NotificationBatchService(
        BudgetRepository budgetRepository,
        BudgetThresholdService thresholdService,
        NotificationService notificationService,
        GroupRepository groupRepository,
        GroupMemberRepository memberRepository,
        GroupBalanceService balanceService,
        GroupReminderService reminderService,
        NotificationBatchRunRepository batchRunRepository
    ) {
        this.budgetRepository = budgetRepository;
        this.thresholdService = thresholdService;
        this.notificationService = notificationService;
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.balanceService = balanceService;
        this.reminderService = reminderService;
        this.batchRunRepository = batchRunRepository;
    }

    @Scheduled(cron = "0 15 * * * *")
    public void scheduledSweep() {
        runBudgetAndDebtSweep("SCHEDULER");
    }

    @Transactional
    public BatchRunItem runBudgetAndDebtSweep(String triggeredBy) {
        Instant startedAt = Instant.now();
        int eligible = 0;
        int sent = 0;
        int skipped = 0;
        int failed = 0;

        int budgetPageIdx = 0;
        Page<BudgetEntity> budgetPage;
        do {
            budgetPage = budgetRepository.findAll(PageRequest.of(budgetPageIdx, PAGE_SIZE));
            for (BudgetEntity budget : budgetPage.getContent()) {
                if (budget.getArchivedAt() != null) {
                    continue;
                }
                eligible++;
                try {
                    boolean had80 = notificationService.hasNotified(
                        budget.getUserId(), budget.getId(), 80, budget.getPeriodStart());
                    boolean had100 = notificationService.hasNotified(
                        budget.getUserId(), budget.getId(), 100, budget.getPeriodStart());
                    thresholdService.evaluateBudget(budget);
                    boolean now80 = notificationService.hasNotified(
                        budget.getUserId(), budget.getId(), 80, budget.getPeriodStart());
                    boolean now100 = notificationService.hasNotified(
                        budget.getUserId(), budget.getId(), 100, budget.getPeriodStart());
                    if ((!had80 && now80) || (!had100 && now100)) {
                        sent++;
                    } else {
                        skipped++;
                    }
                } catch (RuntimeException ex) {
                    failed++;
                    log.warn("Budget batch check failed for budget {}", budget.getId(), ex);
                }
            }
            budgetPageIdx++;
        } while (budgetPage.hasNext());

        int groupPageIdx = 0;
        Page<GroupEntity> groupPage;
        do {
            groupPage = groupRepository.findAll(PageRequest.of(groupPageIdx, PAGE_SIZE));
            for (GroupEntity group : groupPage.getContent()) {
                if (group.getArchivedAt() != null) {
                    continue;
                }
                try {
                    List<GroupMemberEntity> activeMembers = memberRepository
                        .findByGroup_IdOrderByMemberOrderAscIdAsc(group.getId())
                        .stream()
                        .filter(GroupMemberEntity::isActive)
                        .toList();
                    GroupMemberEntity anchorMember = activeMembers.stream()
                        .filter(m -> m.getUserId() != null)
                        .findFirst()
                        .orElse(null);
                    if (anchorMember == null) {
                        continue;
                    }
                    Map<String, GroupMemberEntity> byId = activeMembers.stream()
                        .collect(Collectors.toMap(m -> m.getId().toString(), Function.identity()));
                    GroupBalancesResponse balances = balanceService.getBalances(anchorMember.getUserId(), group.getId());
                    for (DebtSuggestion suggestion : balances.suggestions()) {
                        GroupMemberEntity payer = byId.get(suggestion.payerMemberId());
                        GroupMemberEntity receiver = byId.get(suggestion.receiverMemberId());
                        if (payer == null || receiver == null || payer.getUserId() == null) {
                            continue;
                        }
                        eligible++;
                        boolean created = reminderService.insertDebtReminderForMember(
                            group, payer, receiver, suggestion);
                        if (created) {
                            sent++;
                        } else {
                            skipped++;
                        }
                    }
                } catch (RuntimeException ex) {
                    failed++;
                    log.warn("Debt reminder sweep failed for group {}", group.getId(), ex);
                }
            }
            groupPageIdx++;
        } while (groupPage.hasNext());

        String status = failed == 0 ? "SUCCEEDED" : (sent > 0 || skipped > 0 ? "PARTIAL" : "FAILED");
        NotificationBatchRunEntity saved = batchRunRepository.save(new NotificationBatchRunEntity(
            "BUDGET_AND_DEBT_SWEEP",
            status,
            eligible,
            sent,
            skipped,
            failed,
            triggeredBy,
            startedAt,
            Instant.now()
        ));
        return toItem(saved);
    }

    public static BatchRunItem toItem(NotificationBatchRunEntity entity) {
        return new BatchRunItem(
            entity.getId().toString(),
            entity.getRunType(),
            entity.getStatus(),
            entity.getEligibleCount(),
            entity.getSentCount(),
            entity.getSkippedCount(),
            entity.getFailedCount(),
            entity.getTriggeredBy(),
            entity.getStartedAt(),
            entity.getFinishedAt()
        );
    }
}
