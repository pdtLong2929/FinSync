package com.finsync.finance.controller;

import com.finsync.finance.dto.SavingsGoalDtos.ContributionRequest;
import com.finsync.finance.dto.SavingsGoalDtos.ContributionResponse;
import com.finsync.finance.dto.SavingsGoalDtos.GoalCreateRequest;
import com.finsync.finance.dto.SavingsGoalDtos.GoalListResponse;
import com.finsync.finance.dto.SavingsGoalDtos.GoalResponse;
import com.finsync.finance.dto.SavingsGoalDtos.GoalUpdateRequest;
import com.finsync.finance.service.SavingsGoalService;
import com.finsync.security.CurrentUser;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/goals")
public class SavingsGoalController {
    private final SavingsGoalService service;
    public SavingsGoalController(SavingsGoalService service) { this.service = service; }

    @GetMapping
    @Operation(operationId = "listGoals")
    public ResponseEntity<GoalListResponse> list() {
        return ResponseEntity.ok(service.list(CurrentUser.currentUserId()));
    }

    @PostMapping
    @Operation(operationId = "createGoal")
    @ApiResponse(
        responseCode = "201",
        description = "Savings goal created.",
        content = @Content(schema = @Schema(implementation = GoalResponse.class))
    )
    public ResponseEntity<GoalResponse> create(@Valid @RequestBody GoalCreateRequest request) {
        GoalResponse response = service.create(CurrentUser.currentUserId(), request);
        return ResponseEntity.created(URI.create("/api/v1/goals/" + response.id())).body(response);
    }

    @GetMapping("/{goalId}")
    @Operation(operationId = "getGoal")
    public ResponseEntity<GoalResponse> get(@PathVariable Long goalId) {
        return ResponseEntity.ok(service.get(CurrentUser.currentUserId(), goalId));
    }

    @PatchMapping("/{goalId}")
    @Operation(operationId = "updateGoal")
    public ResponseEntity<GoalResponse> update(@PathVariable Long goalId,
                                                @Valid @RequestBody GoalUpdateRequest request) {
        return ResponseEntity.ok(service.update(CurrentUser.currentUserId(), goalId, request));
    }

    @PostMapping("/{goalId}/archive")
    @Operation(operationId = "archiveGoal")
    public ResponseEntity<GoalResponse> archive(@PathVariable Long goalId) {
        return ResponseEntity.ok(service.archive(CurrentUser.currentUserId(), goalId));
    }

    @PostMapping("/{goalId}/allocate")
    @Operation(operationId = "allocateGoalFunds")
    @ApiResponse(
        responseCode = "201",
        description = "Funds allocated to the goal.",
        content = @Content(schema = @Schema(implementation = ContributionResponse.class))
    )
    public ResponseEntity<ContributionResponse> allocate(
        @PathVariable Long goalId, @RequestHeader("Idempotency-Key") String key,
        @Valid @RequestBody ContributionRequest request) {
        ContributionResponse response = service.allocate(CurrentUser.currentUserId(), goalId, request, key);
        return ResponseEntity.created(URI.create("/api/v1/goals/" + goalId + "/allocate/" + response.id()))
            .body(response);
    }

    @PostMapping("/{goalId}/release")
    @Operation(operationId = "releaseGoalFunds")
    @ApiResponse(
        responseCode = "201",
        description = "Funds released from the goal.",
        content = @Content(schema = @Schema(implementation = ContributionResponse.class))
    )
    public ResponseEntity<ContributionResponse> release(
        @PathVariable Long goalId, @RequestHeader("Idempotency-Key") String key,
        @Valid @RequestBody ContributionRequest request) {
        ContributionResponse response = service.release(CurrentUser.currentUserId(), goalId, request, key);
        return ResponseEntity.created(URI.create("/api/v1/goals/" + goalId + "/release/" + response.id()))
            .body(response);
    }
}
