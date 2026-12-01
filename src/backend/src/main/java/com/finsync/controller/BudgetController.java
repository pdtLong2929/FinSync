package com.finsync.controller;

import com.finsync.dto.BudgetAndSavingsDtos.BudgetResponse;
import com.finsync.dto.BudgetAndSavingsDtos.CreateBudgetRequest;
import com.finsync.dto.BudgetAndSavingsDtos.UpdateBudgetRequest;
import com.finsync.dto.PersonalFinanceDtos.TransactionPageResponse;
import com.finsync.entity.enums.BudgetPeriodType;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.BudgetService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/budgets")
@RequiredArgsConstructor
public class BudgetController {

    private final BudgetService budgets;

    @GetMapping
    public List<BudgetResponse> list(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam(required = false) CurrencyCode currencyCode,
            @RequestParam(required = false) BudgetPeriodType periodType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate activeOn,
            @RequestParam(defaultValue = "false") boolean includeArchived
    ) {
        return budgets.listBudgets(principal, currencyCode, periodType, activeOn, includeArchived);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BudgetResponse create(
            @AuthenticationPrincipal SessionPrincipal principal,
            @Valid @RequestBody CreateBudgetRequest request
    ) {
        return budgets.createBudget(principal, request);
    }

    @GetMapping("/{budgetId}")
    public BudgetResponse get(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID budgetId
    ) {
        return budgets.getBudget(principal, budgetId);
    }

    @GetMapping("/{budgetId}/transactions")
    public TransactionPageResponse transactions(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID budgetId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return budgets.listBudgetTransactions(principal, budgetId, page, size);
    }

    @PatchMapping("/{budgetId}")
    public BudgetResponse update(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID budgetId,
            @Valid @RequestBody UpdateBudgetRequest request
    ) {
        return budgets.updateBudget(principal, budgetId, request);
    }

    @PostMapping("/{budgetId}/archive")
    public BudgetResponse archive(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID budgetId
    ) {
        return budgets.archiveBudget(principal, budgetId);
    }

    @PostMapping("/{budgetId}/unarchive")
    public BudgetResponse unarchive(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID budgetId
    ) {
        return budgets.unarchiveBudget(principal, budgetId);
    }
}
