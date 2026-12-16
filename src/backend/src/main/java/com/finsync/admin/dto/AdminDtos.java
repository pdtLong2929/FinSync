package com.finsync.admin.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class AdminDtos {
    private AdminDtos() {
    }

    public record AdminLoginResponse(
        String accessToken,
        String tokenType,
        Instant expiresAt,
        String userId,
        String email,
        String displayName,
        String role
    ) {
    }

    public record AdminUserSummary(
        String id,
        String userCode,
        String email,
        String displayName,
        String phoneNumber,
        String role,
        String status,
        String defaultCurrency,
        long walletCount,
        long groupCount,
        long transactionCount,
        Instant lockedAt,
        String lockReason,
        Instant lastLoginAt,
        Instant createdAt
    ) {
    }

    public record AdminAuditLogItem(
        String id,
        String adminUserId,
        String adminEmail,
        String attemptedEmail,
        String action,
        String targetUserId,
        String targetUserEmail,
        String categoryId,
        String categoryName,
        String reason,
        String details,
        String remoteIp,
        Instant createdAt
    ) {
    }

    public record AdminUserDetailResponse(
        AdminUserSummary user,
        List<AdminAuditLogItem> recentAuditEvents
    ) {
    }

    public record AdminUserPageResponse(
        List<AdminUserSummary> content,
        int page,
        int size,
        long totalElements,
        int totalPages
    ) {
    }

    public record UpdateUserStatusRequest(
        @NotBlank String status,
        @Size(max = 500) String reason
    ) {
    }

    public record AdminCategoryItem(
        String id,
        String name,
        String type,
        String iconKey,
        String colorKey,
        boolean archived,
        Instant archivedAt,
        long usageCount,
        long version
    ) {
    }

    public record CreateAdminCategoryRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank String type,
        @Size(max = 50) String iconKey,
        @Size(max = 30) String colorKey
    ) {
    }

    public record ExchangeRateItem(
        String id,
        String baseCurrency,
        String quoteCurrency,
        BigDecimal rate,
        Instant createdAt
    ) {
    }

    public record UpdateExchangeRateRequest(
        @NotNull @DecimalMin(value = "0.000001") BigDecimal rate
    ) {
    }

    public record AdminTaxonomiesResponse(
        String baseCurrency,
        ExchangeRateItem currentRate,
        List<ExchangeRateItem> rateHistory,
        List<AdminCategoryItem> categories
    ) {
    }

    public record BatchRunItem(
        String id,
        String runType,
        String status,
        int eligibleCount,
        int sentCount,
        int skippedCount,
        int failedCount,
        String triggeredBy,
        Instant startedAt,
        Instant finishedAt
    ) {
    }

    public record AdminOverviewResponse(
        long totalUsers,
        long activeUsers,
        long lockedUsers,
        long totalSharedGroups,
        long totalTransactions,
        String systemHealth,
        String baseCurrency,
        BigDecimal usdToVndRate,
        Instant latestRateUpdatedAt,
        List<BatchRunItem> recentBatchRuns
    ) {
    }

    public record AdminAuditLogPageResponse(
        List<AdminAuditLogItem> content,
        int page,
        int size,
        long totalElements,
        int totalPages
    ) {
    }
}
