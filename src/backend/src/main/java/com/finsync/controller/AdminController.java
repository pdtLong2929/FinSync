package com.finsync.controller;

import com.finsync.dto.AdminDtos.AdminAuditLogPageResponse;
import com.finsync.dto.AdminDtos.AdminCategoryResponse;
import com.finsync.dto.AdminDtos.AdminTelemetryResponse;
import com.finsync.dto.AdminDtos.AdminUserPageResponse;
import com.finsync.dto.AdminDtos.AdminUserResponse;
import com.finsync.dto.AdminDtos.CreateAdminCategoryRequest;
import com.finsync.dto.AdminDtos.LockUserRequest;
import com.finsync.dto.AdminDtos.UnlockUserRequest;
import com.finsync.dto.AdminDtos.UpdateAdminCategoryRequest;
import com.finsync.dto.ExchangeRateDtos.ExchangeRateOverviewResponse;
import com.finsync.dto.ExchangeRateDtos.ExchangeRateResponse;
import com.finsync.dto.ExchangeRateDtos.UpdateExchangeRateRequest;
import com.finsync.entity.enums.AdminAuditAction;
import com.finsync.entity.enums.CategoryType;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.UserRole;
import com.finsync.entity.enums.UserStatus;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.AdminService;
import com.finsync.service.ExchangeRateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService admin;
    private final ExchangeRateService exchangeRates;

    @GetMapping("/users")
    public AdminUserPageResponse listUsers(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return admin.listUsers(principal, status, role, query, page, size);
    }

    @PostMapping("/users/{userId}/lock")
    public AdminUserResponse lockUser(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID userId,
            @Valid @RequestBody LockUserRequest request
    ) {
        return admin.lockUser(principal, userId, request);
    }

    @PostMapping("/users/{userId}/unlock")
    public AdminUserResponse unlockUser(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID userId,
            @Valid @RequestBody(required = false) UnlockUserRequest request
    ) {
        return admin.unlockUser(principal, userId, request);
    }

    @GetMapping("/categories")
    public List<AdminCategoryResponse> listCategories(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam(required = false) CategoryType type,
            @RequestParam(defaultValue = "true") boolean includeArchived
    ) {
        return admin.listCategories(principal, type, includeArchived);
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminCategoryResponse createCategory(
            @AuthenticationPrincipal SessionPrincipal principal,
            @Valid @RequestBody CreateAdminCategoryRequest request
    ) {
        return admin.createCategory(principal, request);
    }

    @PatchMapping("/categories/{categoryId}")
    public AdminCategoryResponse updateCategory(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID categoryId,
            @Valid @RequestBody UpdateAdminCategoryRequest request
    ) {
        return admin.updateCategory(principal, categoryId, request);
    }

    @PostMapping("/categories/{categoryId}/archive")
    public AdminCategoryResponse archiveCategory(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID categoryId
    ) {
        return admin.archiveCategory(principal, categoryId);
    }

    @PostMapping("/categories/{categoryId}/restore")
    public AdminCategoryResponse restoreCategory(
            @AuthenticationPrincipal SessionPrincipal principal,
            @PathVariable UUID categoryId
    ) {
        return admin.restoreCategory(principal, categoryId);
    }

    @GetMapping("/telemetry")
    public AdminTelemetryResponse telemetry(@AuthenticationPrincipal SessionPrincipal principal) {
        return admin.getTelemetry(principal);
    }

    @GetMapping("/audit-logs")
    public AdminAuditLogPageResponse auditLogs(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam(required = false) AdminAuditAction action,
            @RequestParam(required = false) UUID adminUserId,
            @RequestParam(required = false) UUID targetUserId,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return admin.listAuditLogs(principal, action, adminUserId, targetUserId, categoryId, page, size);
    }

    @GetMapping("/exchange-rates")
    public ExchangeRateOverviewResponse listExchangeRates(
            @AuthenticationPrincipal SessionPrincipal principal,
            @RequestParam(required = false) CurrencyCode baseCurrency,
            @RequestParam(required = false) CurrencyCode targetCurrency
    ) {
        return exchangeRates.getAdminOverview(principal, baseCurrency, targetCurrency);
    }

    @PostMapping("/exchange-rates")
    @ResponseStatus(HttpStatus.CREATED)
    public ExchangeRateResponse createExchangeRate(
            @AuthenticationPrincipal SessionPrincipal principal,
            @Valid @RequestBody UpdateExchangeRateRequest request
    ) {
        return exchangeRates.updateRate(principal, request);
    }

    @PutMapping("/exchange-rates")
    public ExchangeRateResponse updateExchangeRate(
            @AuthenticationPrincipal SessionPrincipal principal,
            @Valid @RequestBody UpdateExchangeRateRequest request
    ) {
        return exchangeRates.updateRate(principal, request);
    }
}
