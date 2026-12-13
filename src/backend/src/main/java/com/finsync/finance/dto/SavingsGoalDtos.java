package com.finsync.finance.dto;

import com.finsync.finance.dto.WalletDtos.MoneyValue;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public final class SavingsGoalDtos {
    private SavingsGoalDtos() {}

    public record GoalCreateRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull WalletDtos.CurrencyCode currency,
        @NotNull @Valid MoneyValue targetAmount,
        @NotNull LocalDate startDate,
        LocalDate targetDate
    ) {}

    public record GoalUpdateRequest(
        @NotNull Long version,
        @Size(max = 100) String name,
        @Valid MoneyValue targetAmount,
        LocalDate targetDate
    ) {}

    public record ContributionRequest(
        @NotNull Long walletId,
        @NotNull @Valid MoneyValue amount,
        @NotNull LocalDate entryDate
    ) {}

    public record ContributionResponse(
        String id, String goalId, String walletId, String type,
        MoneyValue amount, LocalDate entryDate
    ) {}

    public record GoalResponse(
        String id, String name, WalletDtos.CurrencyCode currency,
        MoneyValue targetAmount, LocalDate startDate, LocalDate targetDate,
        MoneyValue savedAmount, boolean archived, long version
    ) {}

    public record GoalListResponse(List<GoalResponse> items) {}
}
