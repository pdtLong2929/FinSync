package com.finsync.finance.controller;

import com.finsync.finance.dto.NotificationDtos.NotificationDestinationResponse;
import com.finsync.finance.dto.NotificationDtos.NotificationPageResponse;
import com.finsync.finance.service.NotificationService;
import com.finsync.security.CurrentUser;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(operationId = "listNotifications", summary = "List the authenticated user's notifications")
    public ResponseEntity<NotificationPageResponse> list(
        @RequestParam(required = false) String cursor,
        @RequestParam(defaultValue = "25") @Min(1) @Max(100) int pageSize
    ) {
        return ResponseEntity.ok(
            notificationService.list(CurrentUser.currentUserId(), cursor, pageSize)
        );
    }

    @PostMapping("/{notificationId}/read")
    @Operation(operationId = "markNotificationRead", summary = "Mark an owned notification as read")
    @ApiResponse(responseCode = "204", description = "Notification marked read after recipient authorization.")
    public ResponseEntity<Void> markRead(@PathVariable Long notificationId) {
        notificationService.markRead(CurrentUser.currentUserId(), notificationId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{notificationId}/destination")
    @Operation(
        operationId = "resolveNotificationDestination",
        summary = "Resolve an owned notification against current resource authorization"
    )
    public ResponseEntity<NotificationDestinationResponse> destination(
        @PathVariable Long notificationId
    ) {
        return ResponseEntity.ok(
            notificationService.destination(CurrentUser.currentUserId(), notificationId)
        );
    }
}
