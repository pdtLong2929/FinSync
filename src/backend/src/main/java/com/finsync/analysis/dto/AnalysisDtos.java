package com.finsync.analysis.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.finsync.finance.dto.TransactionDtos.PageInfo;
import com.finsync.finance.dto.WalletDtos.CurrencyCode;
import com.finsync.finance.dto.WalletDtos.MoneyValue;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class AnalysisDtos {
    private AnalysisDtos() {}

    public record GenerateRequest(@NotNull CurrencyCode currency) {}
    public record AnalysisResponse(String id, LocalDate plannedMonth, CurrencyCode currency,
                                   String source, boolean limitedHistory, int generationNumber,
                                   JsonNode result, Instant createdAt) {}
    public record AnalysisPage(List<AnalysisResponse> items, PageInfo page) {}

    public record SelectedSuggestion(
        @NotNull Long categoryId,
        @NotNull @Valid MoneyValue limit
    ) {}

    public record ApplicationRequest(
        @NotNull Integer generationNumber,
        @NotEmpty List<@Valid SelectedSuggestion> selectedSuggestions,
        boolean confirmed,
        boolean confirmedOverIncome
    ) {}

    public record ApplicationResult(boolean applied, String applicationId) {}
}
