package com.finsync.controller;

import com.finsync.dto.NotificationDtos.MarkAllReadResponse;
import com.finsync.dto.NotificationDtos.NotificationPageResponse;
import com.finsync.dto.NotificationDtos.NotificationResponse;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notifications;

    @GetMapping
    public NotificationPageResponse list(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return notifications.listNotifications(principal, unreadOnly, page, size);
    }

    @PostMapping("/{notificationId}/read")
    public NotificationResponse markRead(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID notificationId
    ) {
        return notifications.markRead(principal, notificationId);
    }

    @PostMapping("/read-all")
    public MarkAllReadResponse markAllRead(
            @AuthenticationPrincipal SessionPrincipal principal
    ) {
        return notifications.markAllRead(principal);
    }
}
