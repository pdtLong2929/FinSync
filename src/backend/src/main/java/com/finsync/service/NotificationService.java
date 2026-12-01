package com.finsync.service;

import com.finsync.dto.NotificationDtos.DebtReminderResultResponse;
import com.finsync.dto.NotificationDtos.MarkAllReadResponse;
import com.finsync.dto.NotificationDtos.NotificationPageResponse;
import com.finsync.dto.NotificationDtos.NotificationResponse;
import com.finsync.dto.NotificationDtos.SendDebtReminderRequest;
import com.finsync.security.SessionPrincipal;

import java.util.UUID;

public interface NotificationService {

    NotificationPageResponse listNotifications(SessionPrincipal principal, boolean unreadOnly, int page, int size);

    NotificationResponse markRead(SessionPrincipal principal, UUID notificationId);

    MarkAllReadResponse markAllRead(SessionPrincipal principal);

    DebtReminderResultResponse sendDebtReminder(SessionPrincipal principal,
                                                UUID groupId,
                                                UUID expenseId,
                                                SendDebtReminderRequest request);
}
