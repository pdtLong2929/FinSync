package com.finsync.groups.controller;

import com.finsync.groups.service.GroupReminderService;
import com.finsync.groups.service.GroupReminderService.DebtReminderRequest;
import com.finsync.groups.service.GroupReminderService.DebtReminderResult;
import com.finsync.groups.service.GroupReminderService.GroupNotificationDestination;
import com.finsync.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GroupReminderController {

    private final GroupReminderService reminderService;

    public GroupReminderController(GroupReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @PostMapping("/v1/groups/{groupId}/balances/remind")
    @Operation(operationId = "sendGroupDebtReminder", summary = "Send a payment reminder notification to a group debtor")
    public ResponseEntity<DebtReminderResult> remind(
        @PathVariable Long groupId,
        @RequestBody DebtReminderRequest request
    ) {
        return ResponseEntity.ok(
            reminderService.sendReminder(CurrentUser.currentUserId(), groupId, request)
        );
    }

    @GetMapping("/v1/group-reminders/notifications/{notificationId}")
    @Operation(operationId = "resolveGroupNotificationDestination", summary = "Resolve a debt reminder notification to its group")
    public ResponseEntity<GroupNotificationDestination> destination(@PathVariable Long notificationId) {
        return ResponseEntity.ok(
            reminderService.resolveGroupDestination(CurrentUser.currentUserId(), notificationId)
        );
    }
}
