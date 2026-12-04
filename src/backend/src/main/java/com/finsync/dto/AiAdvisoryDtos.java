package com.finsync.dto;

import com.finsync.entity.enums.AiAnalysisSource;
import com.finsync.entity.enums.CurrencyCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AiAdvisoryDtos {
    private AiAdvisoryDtos() {}

    public record GenerateAiAnalysisRequest(
            @NotBlank String month,
            CurrencyCode currencyCode,
            boolean regenerate
    ) {}

    public record BudgetApplyItem(
            @NotNull UUID categoryId,
            @NotNull @Positive BigDecimal limitAmount,
            Long expectedBudgetVersion
    ) {}

    public record ApplyAiBudgetsRequest(
            @NotNull UUID requestId,
            @NotNull Long analysisVersion,
            @NotNull Integer generationNumber,
            boolean overIncomeConfirmed,
            @NotEmpty List<@Valid BudgetApplyItem> items
    ) {}

    public record AiAnalysisResponse(
            UUID id,
            String analysisMonth,
            CurrencyCode currencyCode,
            AiAnalysisSource source,
            int generationNumber,
            int schemaVersion,
            boolean limitedHistory,
            int baselineMonthCount,
            Instant generatedAt,
            Map<String, Object> inputSnapshot,
            Map<String, Object> result,
            List<Map<String, Object>> applicationHistory,
            long version,
            Instant createdAt
    ) {}
}
