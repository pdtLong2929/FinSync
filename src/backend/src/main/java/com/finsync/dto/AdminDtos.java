package com.finsync.dto;

import com.finsync.entity.enums.AdminAuditAction;
import com.finsync.entity.enums.CategoryType;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.UserRole;
import com.finsync.entity.enums.UserStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AdminDtos {
    private AdminDtos() {}

    public record AdminUserResponse(
            UUID id,
            String email,
            String displayName,
            UserRole role,
            UserStatus status,
            Instant lockedAt,
            String lockReason,
            CurrencyCode defaultCurrency,
            Instant createdAt
    ) {}

    public record AdminUserPageResponse(
            List<AdminUserResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record LockUserRequest(
            @NotBlank @Size(max = 500) String reason
    ) {}

    public record UnlockUserRequest(
            @Size(max = 500) String reason
    ) {}

    public record AdminCategoryResponse(
            UUID id,
            String name,
            CategoryType type,
            String iconKey,
            String colorKey,
            boolean archived,
            Instant archivedAt,
            long version,
            Instant createdAt
    ) {}

    public record CreateAdminCategoryRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull CategoryType type,
            @Size(max = 50) String iconKey,
            @Size(max = 30) String colorKey
    ) {}

    public record UpdateAdminCategoryRequest(
            @NotNull Long version,
            @Size(max = 100) String name,
            @Size(max = 50) String iconKey,
            @Size(max = 30) String colorKey
    ) {}

    public record AdminAuditLogResponse(
            UUID id,
            UUID adminUserId,
            String adminEmail,
            AdminAuditAction action,
            UUID targetUserId,
            String targetUserEmail,
            UUID categoryId,
            String categoryName,
            String reason,
            Map<String, Object> beforeData,
            Map<String, Object> afterData,
            Instant createdAt
    ) {}

    public record AdminAuditLogPageResponse(
            List<AdminAuditLogResponse> content,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public record AdminTelemetryResponse(
            long totalUsers,
            long activeUsers,
            long lockedUsers,
            long adminUsers,
            long activeSessions,
            long totalCategories,
            long activeCategories,
            long archivedCategories,
            long totalPersonalWallets,
            long activePersonalTransactions,
            long totalGroups,
            long activeGroups,
            long totalGroupExpenses,
            long totalSettlements,
            long totalBudgets,
            long totalSavingsGoals
    ) {}
}
