package com.finsync.groups.controller;

import com.finsync.groups.dto.GroupExpenseDtos.GroupExpenseInputRequest;
import com.finsync.groups.dto.GroupExpenseDtos.GroupExpensePageResponse;
import com.finsync.groups.dto.GroupExpenseDtos.GroupExpensePreviewResponse;
import com.finsync.groups.dto.GroupExpenseDtos.GroupExpenseResponse;
import com.finsync.groups.service.GroupExpenseService;
import com.finsync.security.CurrentUser;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/groups/{groupId}/expenses")
public class GroupExpenseController {

    private final GroupExpenseService groupExpenseService;

    public GroupExpenseController(GroupExpenseService groupExpenseService) {
        this.groupExpenseService = groupExpenseService;
    }

    @PostMapping("/preview")
    @Operation(operationId = "previewGroupExpense")
    public ResponseEntity<GroupExpensePreviewResponse> preview(
        @PathVariable Long groupId,
        @Valid @RequestBody GroupExpenseInputRequest request
    ) {
        return ResponseEntity.ok(
            groupExpenseService.previewExpense(CurrentUser.currentUserId(), groupId, request)
        );
    }

    @GetMapping
    @Operation(operationId = "listGroupExpenses")
    public ResponseEntity<GroupExpensePageResponse> list(
        @PathVariable Long groupId,
        @RequestParam(required = false) String cursor,
        @RequestParam(defaultValue = "25") int pageSize
    ) {
        return ResponseEntity.ok(
            groupExpenseService.listExpenses(CurrentUser.currentUserId(), groupId, cursor, pageSize)
        );
    }

    @PostMapping
    @Operation(operationId = "createGroupExpense")
    @ApiResponse(
        responseCode = "201",
        description = "Group expense recorded.",
        content = @Content(schema = @Schema(implementation = GroupExpenseResponse.class))
    )
    public ResponseEntity<GroupExpenseResponse> create(
        @PathVariable Long groupId,
        @RequestHeader("Idempotency-Key") String idempotencyKey,
        @Valid @RequestBody GroupExpenseInputRequest request
    ) {
        GroupExpenseResponse response = groupExpenseService.createExpense(
            CurrentUser.currentUserId(),
            groupId,
            request,
            idempotencyKey
        );
        return ResponseEntity
            .created(URI.create("/api/v1/groups/" + groupId + "/expenses/" + response.id()))
            .body(response);
    }
}
