package com.finsync.admin.controller;

import com.finsync.admin.dto.AdminDtos.AdminAuditLogPageResponse;
import com.finsync.admin.dto.AdminDtos.AdminCategoryItem;
import com.finsync.admin.dto.AdminDtos.AdminOverviewResponse;
import com.finsync.admin.dto.AdminDtos.AdminTaxonomiesResponse;
import com.finsync.admin.dto.AdminDtos.AdminUserDetailResponse;
import com.finsync.admin.dto.AdminDtos.AdminUserPageResponse;
import com.finsync.admin.dto.AdminDtos.AdminUserSummary;
import com.finsync.admin.dto.AdminDtos.BatchRunItem;
import com.finsync.admin.dto.AdminDtos.CreateAdminCategoryRequest;
import com.finsync.admin.dto.AdminDtos.ExchangeRateItem;
import com.finsync.admin.dto.AdminDtos.UpdateExchangeRateRequest;
import com.finsync.admin.dto.AdminDtos.UpdateUserStatusRequest;
import com.finsync.admin.service.AdminService;
import com.finsync.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/overview")
    @Operation(operationId = "adminOverview")
    public ResponseEntity<AdminOverviewResponse> overview() {
        return ResponseEntity.ok(adminService.overview(CurrentUser.currentUserId()));
    }

    @GetMapping("/users")
    @Operation(operationId = "adminListUsers")
    public ResponseEntity<AdminUserPageResponse> listUsers(
        @RequestParam(required = false) String query,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
            adminService.listUsers(CurrentUser.currentUserId(), query, status, page, size)
        );
    }

    @GetMapping("/users/{userId}")
    @Operation(operationId = "adminUserDetail")
    public ResponseEntity<AdminUserDetailResponse> userDetail(@PathVariable Long userId) {
        return ResponseEntity.ok(adminService.userDetail(CurrentUser.currentUserId(), userId));
    }

    @PatchMapping("/users/{userId}/status")
    @Operation(operationId = "adminUpdateUserStatus")
    public ResponseEntity<AdminUserSummary> updateUserStatus(
        @PathVariable Long userId,
        @Valid @RequestBody UpdateUserStatusRequest request
    ) {
        return ResponseEntity.ok(
            adminService.updateUserStatus(CurrentUser.currentUserId(), userId, request)
        );
    }

    @GetMapping("/taxonomies")
    @Operation(operationId = "adminGetTaxonomies")
    public ResponseEntity<AdminTaxonomiesResponse> taxonomies() {
        return ResponseEntity.ok(adminService.taxonomies(CurrentUser.currentUserId()));
    }

    @PostMapping("/categories")
    @Operation(operationId = "adminCreateCategory")
    public ResponseEntity<AdminCategoryItem> createCategory(
        @Valid @RequestBody CreateAdminCategoryRequest request
    ) {
        AdminCategoryItem created = adminService.createCategory(CurrentUser.currentUserId(), request);
        return ResponseEntity.created(URI.create("/api/v1/admin/categories/" + created.id())).body(created);
    }

    @PostMapping("/categories/{categoryId}/archive")
    @Operation(operationId = "adminArchiveCategory")
    public ResponseEntity<AdminCategoryItem> archiveCategory(@PathVariable Long categoryId) {
        return ResponseEntity.ok(adminService.archiveCategory(CurrentUser.currentUserId(), categoryId));
    }

    @PostMapping("/categories/{categoryId}/restore")
    @Operation(operationId = "adminRestoreCategory")
    public ResponseEntity<AdminCategoryItem> restoreCategory(@PathVariable Long categoryId) {
        return ResponseEntity.ok(adminService.restoreCategory(CurrentUser.currentUserId(), categoryId));
    }

    @DeleteMapping("/categories/{categoryId}")
    @Operation(operationId = "adminDeleteCategory")
    public ResponseEntity<Void> deleteCategory(@PathVariable Long categoryId) {
        adminService.deleteCategory(CurrentUser.currentUserId(), categoryId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/exchange-rate")
    @Operation(operationId = "adminUpdateExchangeRate")
    public ResponseEntity<ExchangeRateItem> updateExchangeRate(
        @Valid @RequestBody UpdateExchangeRateRequest request
    ) {
        return ResponseEntity.ok(adminService.updateExchangeRate(CurrentUser.currentUserId(), request));
    }

    @GetMapping("/audit-logs")
    @Operation(operationId = "adminListAuditLogs")
    public ResponseEntity<AdminAuditLogPageResponse> auditLogs(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(adminService.auditLogs(CurrentUser.currentUserId(), page, size));
    }

    @GetMapping("/batches")
    @Operation(operationId = "adminListBatchRuns")
    public ResponseEntity<List<BatchRunItem>> listBatchRuns() {
        return ResponseEntity.ok(adminService.listBatchRuns(CurrentUser.currentUserId()));
    }

    @PostMapping("/batches/budget-debt-sweep")
    @Operation(operationId = "adminTriggerBudgetDebtSweep")
    public ResponseEntity<BatchRunItem> triggerBatchSweep() {
        return ResponseEntity.ok(adminService.triggerBatchSweep(CurrentUser.currentUserId()));
    }
}
