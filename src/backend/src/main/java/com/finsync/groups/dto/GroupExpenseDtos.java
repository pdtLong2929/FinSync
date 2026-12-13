package com.finsync.groups.dto;

import com.finsync.finance.dto.TransactionDtos.PageInfo;
import com.finsync.finance.dto.WalletDtos.MoneyValue;
import com.finsync.groups.service.ExpenseSplitCalculator.SplitMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public final class GroupExpenseDtos {
    private GroupExpenseDtos() {
    }

    public enum FundingSource {
        MEMBERS,
        GROUP_FUND
    }

    public record SplitInputRequest(
        @NotNull Long memberId,
        String inputValue,
        @Min(0) int splitOrder
    ) {
    }

    public record GroupExpenseInputRequest(
        @NotNull Long categoryId,
        @NotBlank @Size(max = 200) String title,
        @Size(max = 2000) String note,
        @NotNull @Valid MoneyValue amount,
        @NotNull LocalDate expenseDate,
        @NotNull FundingSource fundingSource,
        Long paidByMemberId,
        @NotNull SplitMode splitMode,
        @NotEmpty @Valid List<SplitInputRequest> splits
    ) {
    }

    public record SplitAllocationResponse(
        String memberId,
        String displayName,
        MoneyValue amount,
        String inputValue,
        int splitOrder
    ) {
    }

    public record GroupExpensePreviewResponse(
        MoneyValue total,
        FundingSource fundingSource,
        String paidByMemberId,
        SplitMode splitMode,
        List<SplitAllocationResponse> allocations
    ) {
    }

    public record GroupExpenseResponse(
        String id,
        String groupId,
        String categoryId,
        String categoryName,
        String title,
        String note,
        MoneyValue amount,
        LocalDate expenseDate,
        FundingSource fundingSource,
        String paidByMemberId,
        String paidByDisplayName,
        SplitMode splitMode,
        List<SplitAllocationResponse> splits
    ) {
    }

    public record GroupExpensePageResponse(
        List<GroupExpenseResponse> items,
        PageInfo page
    ) {
    }
}
