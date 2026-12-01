package com.finsync.dto;

import com.finsync.entity.enums.NotificationType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class NotificationDtos {
    private NotificationDtos() {}

    public record NotificationResponse(
            UUID id,
            NotificationType type,
            String title,
            String body,
            UUID budgetId,
            UUID groupExpenseId,
            UUID settlementId,
            UUID aiAnalysisId,
            String dedupKey,
            boolean read,
            Instant readAt,
            Instant createdAt
    ) {}

    public record NotificationPageResponse(
            List<NotificationResponse> content,
            long unreadCount,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record MarkAllReadResponse(int updatedCount) {}

    public record SendDebtReminderRequest(UUID targetMemberId) {}

    public record DebtReminderResultResponse(
            int sentCount,
            int skippedAlreadySentCount,
            List<NotificationResponse> notifications
    ) {}
}
