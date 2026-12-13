package com.finsync.finance.service;

import com.finsync.finance.domain.Money;
import com.finsync.finance.dto.NotificationDtos.NotificationDestinationResponse;
import com.finsync.finance.dto.NotificationDtos.NotificationItem;
import com.finsync.finance.dto.NotificationDtos.NotificationPageResponse;
import com.finsync.finance.dto.TransactionDtos.PageInfo;
import com.finsync.finance.entity.BudgetEntity;
import com.finsync.finance.entity.NotificationEntity;
import com.finsync.finance.repository.BudgetRepository;
import com.finsync.finance.repository.NotificationRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final int MAX_PAGE_SIZE = 100;

    private final NotificationRepository notificationRepository;
    private final BudgetRepository budgetRepository;

    public NotificationService(
        NotificationRepository notificationRepository,
        BudgetRepository budgetRepository
    ) {
        this.notificationRepository = notificationRepository;
        this.budgetRepository = budgetRepository;
    }

    @Transactional(readOnly = true)
    public boolean hasNotified(Long userId, Long budgetId, int thresholdPercent, LocalDate periodStart) {
        return notificationRepository.existsByUserIdAndDedupKey(
            userId,
            budgetDedupKey(budgetId, thresholdPercent, periodStart)
        );
    }

    @Transactional
    public void notifyBudgetThreshold(
        Long userId,
        Long budgetId,
        String categoryName,
        String currency,
        int thresholdPercent,
        LocalDate periodStart,
        BigDecimal spent,
        BigDecimal limit
    ) {
        String dedupKey = budgetDedupKey(budgetId, thresholdPercent, periodStart);

        String type = thresholdPercent >= 100 ? "BUDGET_100" : "BUDGET_80";
        String title = thresholdPercent >= 100
            ? "Budget limit reached: " + categoryName
            : "Budget 80% warning: " + categoryName;
        String spentFormatted = Money.of(currency, spent).amount().toPlainString();
        String limitFormatted = Money.of(currency, limit).amount().toPlainString();
        String body = "Spending in " + categoryName + " reached "
            + spentFormatted + " / " + limitFormatted + " " + currency
            + " (" + thresholdPercent + "% threshold) for period starting " + periodStart + ".";

        if (createForUser(userId, type, title, body, budgetId, dedupKey)) {
            log.warn("Budget threshold notification created: userId={}, budgetId={}, threshold={}%",
                userId, budgetId, thresholdPercent);
        }
    }

    @Transactional
    public boolean createForUser(
        Long userId,
        String type,
        String title,
        String body,
        Long budgetId,
        String dedupKey
    ) {
        if (userId == null || userId <= 0
            || type == null
            || !List.of("BUDGET_80", "BUDGET_100", "DEBT_REMINDER",
                "SETTLEMENT_RECORDED", "AI_READY", "SYSTEM").contains(type)
            || title == null || title.isBlank() || title.length() > 200
            || body == null || body.length() > 2000
            || dedupKey == null || dedupKey.isBlank() || dedupKey.length() > 200) {
            throw new IllegalArgumentException("Invalid notification details.");
        }
        return notificationRepository.insertIfAbsent(
            userId,
            type,
            title,
            body,
            budgetId,
            dedupKey
        ) == 1;
    }

    @Transactional(readOnly = true)
    public NotificationPageResponse list(Long userId, String cursor, int pageSize) {
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page size must be between 1 and 100.");
        }
        Cursor decoded = decodeCursor(cursor);
        PageRequest pageRequest = PageRequest.of(0, pageSize + 1);
        List<NotificationEntity> rows = decoded == null
            ? notificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId, pageRequest)
            : notificationRepository.findPageAfter(
                userId,
                decoded.createdAt(),
                decoded.id(),
                pageRequest
            );
        boolean hasMore = rows.size() > pageSize;
        List<NotificationEntity> pageRows = hasMore ? rows.subList(0, pageSize) : rows;
        List<NotificationItem> items = pageRows.stream().map(this::toItem).toList();
        String nextCursor = hasMore ? encodeCursor(pageRows.get(pageRows.size() - 1)) : null;
        return new NotificationPageResponse(items, new PageInfo(nextCursor, hasMore));
    }

    @Transactional
    public void markRead(Long userId, Long notificationId) {
        if (notificationRepository.markReadForUser(notificationId, userId) == 0) {
            throw notFound();
        }
    }

    @Transactional(readOnly = true)
    public NotificationDestinationResponse destination(Long userId, Long notificationId) {
        NotificationEntity notification = notificationRepository
            .findByIdAndUserId(notificationId, userId)
            .orElseThrow(NotificationService::notFound);
        if (notification.getBudgetId() == null
            || !(notification.getType().equals("BUDGET_80")
                || notification.getType().equals("BUDGET_100"))) {
            return new NotificationDestinationResponse("NONE", null, null);
        }
        BudgetEntity budget = budgetRepository
            .findActiveByIdAndUserId(notification.getBudgetId(), userId)
            .orElseThrow(NotificationService::notFound);
        return new NotificationDestinationResponse(
            "BUDGET",
            budget.getId().toString(),
            budget.getCurrencyCode()
        );
    }

    public static String budgetDedupKey(Long budgetId, int thresholdPercent, LocalDate periodStart) {
        return "BUDGET:" + budgetId + ":" + thresholdPercent + ":" + periodStart;
    }

    private NotificationItem toItem(NotificationEntity notification) {
        return new NotificationItem(
            notification.getId().toString(),
            notification.getType(),
            notification.getTitle(),
            notification.getBody(),
            notification.getBudgetId() == null ? null : notification.getBudgetId().toString(),
            notification.getReadAt(),
            notification.getCreatedAt()
        );
    }

    private String encodeCursor(NotificationEntity notification) {
        String value = notification.getCreatedAt() + "|" + notification.getId();
        return Base64.getUrlEncoder().withoutPadding()
            .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private Cursor decodeCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            String[] parts = decoded.split("\\|", -1);
            if (parts.length != 2) {
                throw new IllegalArgumentException();
            }
            Instant createdAt = Instant.parse(parts[0]);
            long id = Long.parseLong(parts[1]);
            if (id <= 0) {
                throw new IllegalArgumentException();
            }
            return new Cursor(createdAt, id);
        } catch (IllegalArgumentException | DateTimeParseException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid notification cursor.", ex);
        }
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found.");
    }

    private record Cursor(Instant createdAt, long id) {
    }
}
