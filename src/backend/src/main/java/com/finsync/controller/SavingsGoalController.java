package com.finsync.controller;

import com.finsync.dto.BudgetAndSavingsDtos.CreateSavingsContributionRequest;
import com.finsync.dto.BudgetAndSavingsDtos.CreateSavingsGoalRequest;
import com.finsync.dto.BudgetAndSavingsDtos.SavingsContributionResponse;
import com.finsync.dto.BudgetAndSavingsDtos.SavingsGoalDetailResponse;
import com.finsync.dto.BudgetAndSavingsDtos.SavingsGoalResponse;
import com.finsync.dto.BudgetAndSavingsDtos.UpdateSavingsGoalRequest;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.SavingsGoalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/savings-goals")
@RequiredArgsConstructor
public class SavingsGoalController {

    private final SavingsGoalService goals;

    @GetMapping
    public List<SavingsGoalResponse> list(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam(defaultValue = "false") boolean includeArchived
    ) {
        return goals.listGoals(principal, includeArchived);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SavingsGoalResponse create(
            @AuthenticationPrincipal SessionPrincipal principal,
            @Valid @RequestBody CreateSavingsGoalRequest request
    ) {
        return goals.createGoal(principal, request);
    }

    @GetMapping("/{goalId}")
    public SavingsGoalDetailResponse get(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID goalId
    ) {
        return goals.getGoalDetail(principal, goalId);
    }

    @PatchMapping("/{goalId}")
    public SavingsGoalResponse update(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID goalId,
            @Valid @RequestBody UpdateSavingsGoalRequest request
    ) {
        return goals.updateGoal(principal, goalId, request);
    }

    @PostMapping("/{goalId}/archive")
    public SavingsGoalResponse archive(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID goalId
    ) {
        return goals.archiveGoal(principal, goalId);
    }

    @PostMapping("/{goalId}/unarchive")
    public SavingsGoalResponse unarchive(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID goalId
    ) {
        return goals.unarchiveGoal(principal, goalId);
    }

    @GetMapping("/{goalId}/contributions")
    public List<SavingsContributionResponse> listContributions(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID goalId
    ) {
        return goals.listContributions(principal, goalId);
    }

    @PostMapping("/{goalId}/contributions")
    @ResponseStatus(HttpStatus.CREATED)
    public SavingsContributionResponse recordContribution(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID goalId,
            @Valid @RequestBody CreateSavingsContributionRequest request
    ) {
        return goals.recordContribution(principal, goalId, request);
    }
}
