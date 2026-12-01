package com.finsync.dto;

import com.finsync.entity.enums.BudgetPeriodType;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.SavingsContributionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class BudgetAndSavingsDtos {
    private BudgetAndSavingsDtos() {}

    public record CreateBudgetRequest(
            @NotNull UUID categoryId,
            @Size(max = 150) String title,
            @NotNull CurrencyCode currencyCode,
            @NotNull BudgetPeriodType periodType,
            @NotNull LocalDate referenceDate,
            @NotNull @Positive BigDecimal limitAmount
    ) {}

    public record UpdateBudgetRequest(
            @NotNull Long version,
            @Size(max = 150) String title,
            @Positive BigDecimal limitAmount
    ) {}

    public record BudgetResponse(
            UUID id,
            UUID categoryId,
            String categoryName,
            String title,
            CurrencyCode currencyCode,
            BudgetPeriodType periodType,
            LocalDate periodStart,
            LocalDate periodEnd,
            String limitAmount,
            String spentAmount,
            String remainingAmount,
            String usagePercent,
            String alertLevel,
            boolean archived,
            Instant archivedAt,
            long version,
            Instant createdAt
    ) {}

    public record CreateSavingsGoalRequest(
            @NotBlank @Size(max = 150) String name,
            @NotNull CurrencyCode currencyCode,
            @NotNull @Positive BigDecimal targetAmount,
            @NotNull LocalDate startDate,
            LocalDate targetDate,
            @Size(max = 2000) String note
    ) {}

    public record UpdateSavingsGoalRequest(
            @NotNull Long version,
            @Size(max = 150) String name,
            CurrencyCode currencyCode,
            @Positive BigDecimal targetAmount,
            LocalDate startDate,
            LocalDate targetDate,
            Boolean clearTargetDate,
            @Size(max = 2000) String note
    ) {}

    public record CreateSavingsContributionRequest(
            @NotNull UUID requestId,
            @NotNull UUID walletId,
            @NotNull SavingsContributionType type,
            @NotNull @Positive BigDecimal amount,
            @NotNull LocalDate entryDate,
            @Size(max = 2000) String note
    ) {}

    public record WalletSavingsAllocation(
            UUID walletId,
            String walletName,
            boolean walletArchived,
            String reservedAmount
    ) {}

    public record SavingsContributionResponse(
            UUID id,
            UUID goalId,
            UUID walletId,
            String walletName,
            CurrencyCode currencyCode,
            SavingsContributionType type,
            String amount,
            LocalDate entryDate,
            String note,
            UUID requestId,
            Instant createdAt
    ) {}

    public record SavingsGoalResponse(
            UUID id,
            String name,
            CurrencyCode currencyCode,
            String targetAmount,
            String savedAmount,
            String remainingAmount,
            String progressPercent,
            boolean completed,
            LocalDate startDate,
            LocalDate targetDate,
            String note,
            boolean archived,
            Instant archivedAt,
            long version,
            Instant createdAt
    ) {}

    public record SavingsGoalDetailResponse(
            SavingsGoalResponse goal,
            List<WalletSavingsAllocation> walletAllocations,
            List<SavingsContributionResponse> contributions
    ) {}
}
