package com.finsync.service.impl;

import com.finsync.dto.NotificationDtos.DebtReminderResultResponse;
import com.finsync.dto.NotificationDtos.MarkAllReadResponse;
import com.finsync.dto.NotificationDtos.NotificationPageResponse;
import com.finsync.dto.NotificationDtos.NotificationResponse;
import com.finsync.dto.NotificationDtos.SendDebtReminderRequest;
import com.finsync.entity.ExpenseGroup;
import com.finsync.entity.GroupExpense;
import com.finsync.entity.GroupExpenseSplit;
import com.finsync.entity.GroupMember;
import com.finsync.entity.Notification;
import com.finsync.entity.User;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.FundingSource;
import com.finsync.entity.enums.GroupMemberRole;
import com.finsync.entity.enums.NotificationType;
import com.finsync.exception.ApiException;
import com.finsync.repository.GroupExpenseRepository;
import com.finsync.repository.GroupExpenseSplitRepository;
import com.finsync.repository.GroupMemberRepository;
import com.finsync.repository.NotificationRepository;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final GroupAccessSupport access;
    private final PersonalBalanceSupport balanceSupport;
    private final NotificationRepository notifications;
    private final GroupExpenseRepository groupExpenses;
    private final GroupExpenseSplitRepository splits;
    private final GroupMemberRepository members;

    @Override
    @Transactional(readOnly = true)
    public NotificationPageResponse listNotifications(
            SessionPrincipal principal,
            boolean unreadOnly,
            int page,
            int size
    ) {
        User user = access.requireActiveUser(principal);
        int boundedPage = Math.max(page, 0);
        int boundedSize = Math.min(Math.max(size, 1), 100);
        PageRequest pageable = PageRequest.of(boundedPage, boundedSize);

        Page<Notification> result = unreadOnly
                ? notifications.findByUser_IdAndReadAtIsNullOrderByCreatedAtDesc(user.getId(), pageable)
                : notifications.findByUser_IdOrderByCreatedAtDesc(user.getId(), pageable);
        long unreadCount = notifications.countByUser_IdAndReadAtIsNull(user.getId());

        List<NotificationResponse> content = result.getContent().stream()
                .map(NotificationServiceImpl::toResponse)
                .toList();

        return new NotificationPageResponse(
                content, unreadCount, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Override
    @Transactional
    public NotificationResponse markRead(SessionPrincipal principal, UUID notificationId) {
        User user = balanceSupport.lockActiveUser(principal);
        Notification n = notifications.findByIdAndUser_Id(notificationId, user.getId())
                .orElseThrow(() -> new ApiException(404, "NOTIFICATION_NOT_FOUND", "Notification not found"));
        if (n.getReadAt() == null) {
            n.setReadAt(Instant.now());
            notifications.flush();
        }
        return toResponse(n);
    }

    @Override
    @Transactional
    public MarkAllReadResponse markAllRead(SessionPrincipal principal) {
        User user = balanceSupport.lockActiveUser(principal);
        int updated = notifications.markAllReadByUserId(user.getId(), Instant.now());
        return new MarkAllReadResponse(updated);
    }

    @Override
    @Transactional
    public DebtReminderResultResponse sendDebtReminder(
            SessionPrincipal principal,
            UUID groupId,
            UUID expenseId,
            SendDebtReminderRequest request
    ) {
        User callerUser = access.requireActiveUser(principal);
        ExpenseGroup group = access.lockGroup(groupId);
        GroupMember caller = access.requireActiveMember(groupId, callerUser.getId());
        access.requireNotArchived(group);

        GroupExpense expense = groupExpenses.findByIdAndGroupId(expenseId, groupId)
                .orElseThrow(() -> new ApiException(404, "GROUP_EXPENSE_NOT_FOUND", "Group expense not found"));
        if (expense.getFundingSource() != FundingSource.MEMBERS || expense.getPaidByMember() == null) {
            throw new ApiException(409, "NO_DEBT_FOR_FUND_EXPENSE",
                    "Group fund expenses do not create member debts");
        }

        GroupMember creditor = expense.getPaidByMember();
        boolean authorized = caller.getRole() == GroupMemberRole.OWNER || caller.getId().equals(creditor.getId());
        if (!authorized) {
            throw new ApiException(403, "REMINDER_FORBIDDEN",
                    "Only the paying member or group owner can send debt reminders");
        }

        CurrencyCode currency = group.getCurrencyCode();
        List<GroupMember> groupMembers = members.findByGroupIdOrderByMemberOrderAsc(groupId);
        Map<UUID, Long> netMap = access.computeNetBalancesMinor(groupId, currency, groupMembers);
        long creditorNetMinor = netMap.getOrDefault(creditor.getId(), 0L);
        if (creditorNetMinor <= 0L) {
            throw new ApiException(409, "NO_OUTSTANDING_DEBT",
                    "The paying member has no remaining net balance owed");
        }

        List<GroupExpenseSplit> expenseSplits = splits.findByExpenseIdOrdered(expenseId);
        Instant now = Instant.now();
        UUID targetMemberId = request == null ? null : request.targetMemberId();

        if (targetMemberId != null) {
            GroupMember target = expenseSplits.stream()
                    .map(GroupExpenseSplit::getMember)
                    .filter(m -> m.getId().equals(targetMemberId))
                    .findFirst()
                    .orElseThrow(() -> new ApiException(404, "MEMBER_NOT_IN_EXPENSE",
                            "Target member is not part of this expense"));

            if (!target.isActive() || target.getUser() == null || target.getId().equals(creditor.getId())) {
                throw new ApiException(422, "MEMBER_HAS_NO_OUTSTANDING_DEBT",
                        "Target member is not an active registered debtor");
            }
            long debtorNetMinor = netMap.getOrDefault(target.getId(), 0L);
            long remindableMinor = NotificationKeys.computeRemindableMinor(debtorNetMinor, creditorNetMinor);
            if (remindableMinor <= 0L) {
                throw new ApiException(422, "MEMBER_HAS_NO_OUTSTANDING_DEBT",
                        "Target member currently owes no net debt to the paying member");
            }
            LocalDate recipientDate = NotificationKeys.resolveRecipientDate(target.getUser().getTimeZone(), now);
            String dedupKey = NotificationKeys.debtReminder(expense.getId(), recipientDate);
            if (notifications.existsByUser_IdAndDedupKey(target.getUser().getId(), dedupKey)) {
                throw new ApiException(409, "REMINDER_ALREADY_SENT_TODAY",
                        "A reminder for this expense was already sent today");
            }
            Notification saved = notifications.saveAndFlush(
                    buildDebtReminder(expense, group, creditor, target, remindableMinor, currency, dedupKey));
            return new DebtReminderResultResponse(1, 0, List.of(toResponse(saved)));
        }

        List<GroupMember> eligibleDebtors = new ArrayList<>();
        for (GroupExpenseSplit split : expenseSplits) {
            GroupMember debtor = split.getMember();
            if (!debtor.isActive() || debtor.getUser() == null || debtor.getId().equals(creditor.getId())) {
                continue;
            }
            long debtorNetMinor = netMap.getOrDefault(debtor.getId(), 0L);
            if (NotificationKeys.computeRemindableMinor(debtorNetMinor, creditorNetMinor) > 0L) {
                eligibleDebtors.add(debtor);
            }
        }
        if (eligibleDebtors.isEmpty()) {
            throw new ApiException(409, "NO_OUTSTANDING_DEBT",
                    "No active registered members currently owe net debt for this expense");
        }

        int skipped = 0;
        List<NotificationResponse> created = new ArrayList<>();
        for (GroupMember debtor : eligibleDebtors) {
            long debtorNetMinor = netMap.getOrDefault(debtor.getId(), 0L);
            long remindableMinor = NotificationKeys.computeRemindableMinor(debtorNetMinor, creditorNetMinor);
            LocalDate recipientDate = NotificationKeys.resolveRecipientDate(debtor.getUser().getTimeZone(), now);
            String dedupKey = NotificationKeys.debtReminder(expense.getId(), recipientDate);
            if (notifications.existsByUser_IdAndDedupKey(debtor.getUser().getId(), dedupKey)) {
                skipped++;
                continue;
            }
            Notification saved = notifications.saveAndFlush(
                    buildDebtReminder(expense, group, creditor, debtor, remindableMinor, currency, dedupKey));
            created.add(toResponse(saved));
        }
        return new DebtReminderResultResponse(created.size(), skipped, created);
    }

    private static Notification buildDebtReminder(
            GroupExpense expense,
            ExpenseGroup group,
            GroupMember creditor,
            GroupMember debtor,
            long remindableMinor,
            CurrencyCode currency,
            String dedupKey
    ) {
        BigDecimal remindable = MoneyValidation.fromMinorUnits(remindableMinor, currency);
        String formatted = MoneyValidation.format(remindable);

        Notification n = new Notification();
        n.setUser(debtor.getUser());
        n.setType(NotificationType.DEBT_REMINDER);
        n.setGroupExpense(expense);
        n.setDedupKey(dedupKey);
        n.setTitle("Payment reminder: " + group.getName());
        n.setBody("You currently owe " + creditor.getDisplayName() + " "
                + formatted + " " + currency + " (for \"" + expense.getTitle() + "\").");
        return n;
    }

    private static NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(
                n.getId(),
                n.getType(),
                n.getTitle(),
                n.getBody(),
                n.getBudget() != null ? n.getBudget().getId() : null,
                n.getGroupExpense() != null ? n.getGroupExpense().getId() : null,
                n.getSettlement() != null ? n.getSettlement().getId() : null,
                n.getAiAnalysisId(),
                n.getDedupKey(),
                n.isRead(),
                n.getReadAt(),
                n.getCreatedAt()
        );
    }
}
