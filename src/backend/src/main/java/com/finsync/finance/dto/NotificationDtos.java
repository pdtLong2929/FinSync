package com.finsync.finance.dto;

import com.finsync.finance.dto.TransactionDtos.PageInfo;
import java.time.Instant;
import java.util.List;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationItem(
        String id,
        String type,
        String title,
        String body,
        String budgetId,
        Instant readAt,
        Instant createdAt
    ) {
    }

    public record NotificationPageResponse(
        List<NotificationItem> items,
        PageInfo page
    ) {
    }

    public record NotificationDestinationResponse(
        String kind,
        String budgetId,
        String currency
    ) {
    }
}
