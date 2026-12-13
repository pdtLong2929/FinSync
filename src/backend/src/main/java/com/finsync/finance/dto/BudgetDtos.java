package com.finsync.finance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class BudgetDtos {
    private BudgetDtos() {
    }

    public record BudgetCreateRequest(
        @NotNull Long categoryId,
        @NotBlank String currency,
        @NotBlank String periodType,
        LocalDate periodStart,
        @NotNull @Schema(type = "string", format = "decimal") BigDecimal limitAmount,
        @Size(max = 150) String title
    ) {
    }

    public record BudgetUpdateRequest(
        @NotNull @Schema(type = "string", format = "decimal") BigDecimal limitAmount
    ) {
    }

    public record BudgetStatusResponse(
        Long id,
        Long categoryId,
        String categoryName,
        String currency,
        String periodType,
        LocalDate periodStart,
        LocalDate periodEnd,
        String limitAmount,
        String spentAmount,
        String remainingAmount,
        double percentage,
        long version
    ) {
    }

    public record BudgetListResponse(List<BudgetStatusResponse> items) {
    }
}
