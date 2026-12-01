package com.finsync.service;

import com.finsync.dto.BudgetAndSavingsDtos.CreateSavingsContributionRequest;
import com.finsync.dto.BudgetAndSavingsDtos.CreateSavingsGoalRequest;
import com.finsync.dto.BudgetAndSavingsDtos.SavingsContributionResponse;
import com.finsync.dto.BudgetAndSavingsDtos.SavingsGoalDetailResponse;
import com.finsync.dto.BudgetAndSavingsDtos.SavingsGoalResponse;
import com.finsync.dto.BudgetAndSavingsDtos.UpdateSavingsGoalRequest;
import com.finsync.security.SessionPrincipal;

import java.util.List;
import java.util.UUID;

public interface SavingsGoalService {

    List<SavingsGoalResponse> listGoals(SessionPrincipal principal, boolean includeArchived);

    SavingsGoalDetailResponse getGoalDetail(SessionPrincipal principal, UUID goalId);

    List<SavingsContributionResponse> listContributions(SessionPrincipal principal, UUID goalId);

    SavingsGoalResponse createGoal(SessionPrincipal principal, CreateSavingsGoalRequest request);

    SavingsGoalResponse updateGoal(SessionPrincipal principal, UUID goalId, UpdateSavingsGoalRequest request);

    SavingsGoalResponse archiveGoal(SessionPrincipal principal, UUID goalId);

    SavingsGoalResponse unarchiveGoal(SessionPrincipal principal, UUID goalId);

    SavingsContributionResponse recordContribution(SessionPrincipal principal,
                                                   UUID goalId,
                                                   CreateSavingsContributionRequest request);
}
