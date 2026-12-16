package com.finsync.groups.service;

import com.finsync.auth.entity.UserEntity;
import com.finsync.auth.repository.UserRepository;
import com.finsync.finance.domain.Money;
import com.finsync.finance.entity.NotificationEntity;
import com.finsync.finance.repository.NotificationRepository;
import com.finsync.groups.dto.GroupBalanceDtos.DebtSuggestion;
import com.finsync.groups.dto.GroupBalanceDtos.GroupBalancesResponse;
import com.finsync.groups.entity.GroupEntity;
import com.finsync.groups.entity.GroupMemberEntity;
import com.finsync.groups.repository.GroupMemberRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GroupReminderService {

    private final GroupService groupService;
    private final GroupBalanceService balanceService;
    private final GroupMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;

    public GroupReminderService(
        GroupService groupService,
        GroupBalanceService balanceService,
        GroupMemberRepository memberRepository,
        UserRepository userRepository,
        NotificationRepository notificationRepository
    ) {
        this.groupService = groupService;
        this.balanceService = balanceService;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
    }

    public record DebtReminderRequest(Long payerMemberId, Long receiverMemberId) {
    }

    public record DebtReminderResult(
        boolean created,
        String groupId,
        String payerMemberId,
        String receiverMemberId,
        String amount,
        String currency,
        String message
    ) {
    }

    public record GroupNotificationDestination(
        String kind,
        String groupId,
        String groupName
    ) {
    }

    @Transactional
    public DebtReminderResult sendReminder(Long userId, Long groupId, DebtReminderRequest request) {
        if (request == null || request.payerMemberId() == null || request.receiverMemberId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payer and receiver members are required.");
        }
        groupService.ensureActiveUser(userId);
        groupService.requireActiveMember(groupId, userId);
        GroupEntity group = groupService.requireGroup(groupId);
        if (group.getArchivedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived groups cannot send reminders.");
        }

        GroupMemberEntity payer = memberRepository.findByIdAndGroup_Id(request.payerMemberId(), groupId)
            .filter(GroupMemberEntity::isActive)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payer member not found."));
        GroupMemberEntity receiver = memberRepository.findByIdAndGroup_Id(request.receiverMemberId(), groupId)
            .filter(GroupMemberEntity::isActive)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Receiver member not found."));

        if (payer.getUserId() == null) {
            throw new ResponseStatusException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Guest members do not have an app inbox for payment reminders."
            );
        }

        GroupBalancesResponse balances = balanceService.getBalances(userId, groupId);
        DebtSuggestion match = balances.suggestions().stream()
            .filter(s -> s.payerMemberId().equals(payer.getId().toString())
                && s.receiverMemberId().equals(receiver.getId().toString()))
            .findFirst()
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.CONFLICT,
                "This suggested debt is already settled or unavailable."
            ));

        boolean created = insertDebtReminderForMember(group, payer, receiver, match);
        return new DebtReminderResult(
            created,
            groupId.toString(),
            payer.getId().toString(),
            receiver.getId().toString(),
            match.amount().amount(),
            match.amount().currency().name(),
            created
                ? "Payment reminder sent to " + payer.getDisplayName() + "."
                : "A payment reminder was already sent today."
        );
    }

    public boolean insertDebtReminderForMember(
        GroupEntity group,
        GroupMemberEntity payer,
        GroupMemberEntity receiver,
        DebtSuggestion suggestion
    ) {
        if (payer.getUserId() == null) {
            return false;
        }
        UserEntity recipient = userRepository.findById(payer.getUserId()).orElse(null);
        if (recipient == null || !"ACTIVE".equals(recipient.getStatus())) {
            return false;
        }
        ZoneId recipientZone = safeZone(recipient.getTimeZone());
        LocalDate recipientDay = LocalDate.now(recipientZone);
        String dedupKey = "DEBT_REMINDER:" + group.getId()
            + ":" + payer.getId()
            + ":" + receiver.getId()
            + ":" + recipientDay;

        String amountFormatted = Money.of(
            suggestion.amount().currency().name(),
            suggestion.amount().toBigDecimal()
        ).amount().toPlainString() + " " + suggestion.amount().currency().name();
        String title = "Payment reminder: " + group.getName();
        String body = "Suggested settlement in " + group.getName() + ": please settle "
            + amountFormatted + " with " + receiver.getDisplayName() + " outside FinSync.";

        return notificationRepository.insertGroupNotificationIfAbsent(
            recipient.getId(),
            "DEBT_REMINDER",
            title,
            body,
            group.getId(),
            dedupKey
        ) == 1;
    }

    @Transactional(readOnly = true)
    public GroupNotificationDestination resolveGroupDestination(Long userId, Long notificationId) {
        NotificationEntity notification = notificationRepository.findByIdAndUserId(notificationId, userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found."));
        if (notification.getGroupId() == null) {
            return new GroupNotificationDestination("NONE", null, null);
        }
        groupService.requireActiveMember(notification.getGroupId(), userId);
        GroupEntity group = groupService.requireGroup(notification.getGroupId());
        return new GroupNotificationDestination("GROUP_BALANCES", group.getId().toString(), group.getName());
    }

    private static ZoneId safeZone(String timeZone) {
        try {
            return timeZone == null || timeZone.isBlank() ? ZoneId.of("UTC") : ZoneId.of(timeZone);
        } catch (Exception ignored) {
            return ZoneId.of("UTC");
        }
    }
}
