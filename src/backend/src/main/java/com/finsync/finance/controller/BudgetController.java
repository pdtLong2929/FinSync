package com.finsync.finance.controller;

import com.finsync.finance.dto.BudgetDtos.BudgetCreateRequest;
import com.finsync.finance.dto.BudgetDtos.BudgetListResponse;
import com.finsync.finance.dto.BudgetDtos.BudgetStatusResponse;
import com.finsync.finance.dto.BudgetDtos.BudgetUpdateRequest;
import com.finsync.finance.dto.TransactionDtos.TransactionPageResponse;
import com.finsync.finance.service.BudgetService;
import com.finsync.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/budgets")
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping
    @Operation(operationId = "listBudgets")
    public ResponseEntity<BudgetListResponse> list(
        @RequestParam(required = false) String currency
    ) {
        return ResponseEntity.ok(
            budgetService.getBudgetsWithStatus(CurrentUser.currentUserId(), currency)
        );
    }

    @PostMapping
    @Operation(operationId = "createBudget")
    @ApiResponse(
        responseCode = "201",
        description = "Budget created.",
        content = @Content(schema = @Schema(implementation = BudgetStatusResponse.class))
    )
    public ResponseEntity<BudgetStatusResponse> create(
        @Valid @RequestBody BudgetCreateRequest request
    ) {
        BudgetStatusResponse response =
            budgetService.createBudget(CurrentUser.currentUserId(), request);
        return ResponseEntity.created(URI.create("/api/v1/budgets/" + response.id())).body(response);
    }

    @PatchMapping("/{budgetId}")
    @Operation(operationId = "patchBudgetLimit")
    public ResponseEntity<BudgetStatusResponse> patchLimit(
        @PathVariable Long budgetId,
        @Valid @RequestBody BudgetUpdateRequest request
    ) {
        return ResponseEntity.ok(
            budgetService.updateBudgetLimit(CurrentUser.currentUserId(), budgetId, request)
        );
    }

    @PutMapping("/{budgetId}")
    @Operation(operationId = "updateBudget")
    public ResponseEntity<BudgetStatusResponse> updateLimit(
        @PathVariable Long budgetId,
        @Valid @RequestBody BudgetUpdateRequest request
    ) {
        return ResponseEntity.ok(
            budgetService.updateBudgetLimit(CurrentUser.currentUserId(), budgetId, request)
        );
    }

    @DeleteMapping("/{budgetId}")
    @Operation(operationId = "deleteBudget")
    @ApiResponse(responseCode = "204", description = "Budget deleted.")
    public ResponseEntity<Void> delete(@PathVariable Long budgetId) {
        budgetService.deleteBudget(CurrentUser.currentUserId(), budgetId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{budgetId}/transactions")
    @Operation(operationId = "listBudgetTransactions")
    public ResponseEntity<TransactionPageResponse> transactions(@PathVariable Long budgetId) {
        return ResponseEntity.ok(
            budgetService.getBudgetTransactions(CurrentUser.currentUserId(), budgetId)
        );
    }
}
