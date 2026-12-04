package com.finsync.service.impl;

import com.finsync.dto.AdminDtos.AdminAuditLogPageResponse;
import com.finsync.dto.AdminDtos.AdminAuditLogResponse;
import com.finsync.dto.AdminDtos.AdminCategoryResponse;
import com.finsync.dto.AdminDtos.AdminTelemetryResponse;
import com.finsync.dto.AdminDtos.AdminUserPageResponse;
import com.finsync.dto.AdminDtos.AdminUserResponse;
import com.finsync.dto.AdminDtos.CreateAdminCategoryRequest;
import com.finsync.dto.AdminDtos.LockUserRequest;
import com.finsync.dto.AdminDtos.UnlockUserRequest;
import com.finsync.dto.AdminDtos.UpdateAdminCategoryRequest;
import com.finsync.entity.AdminAuditLog;
import com.finsync.entity.AuthSession;
import com.finsync.entity.Category;
import com.finsync.entity.User;
import com.finsync.entity.enums.AdminAuditAction;
import com.finsync.entity.enums.CategoryType;
import com.finsync.entity.enums.UserRole;
import com.finsync.entity.enums.UserStatus;
import com.finsync.exception.ApiException;
import com.finsync.repository.AdminAuditLogRepository;
import com.finsync.repository.AuthSessionRepository;
import com.finsync.repository.BudgetRepository;
import com.finsync.repository.CategoryRepository;
import com.finsync.repository.ExpenseGroupRepository;
import com.finsync.repository.GroupExpenseRepository;
import com.finsync.repository.PersonalTransactionRepository;
import com.finsync.repository.PersonalWalletRepository;
import com.finsync.repository.SavingsGoalRepository;
import com.finsync.repository.SettlementRepository;
import com.finsync.repository.UserRepository;
import com.finsync.security.SessionPrincipal;
import com.finsync.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private final GroupAccessSupport access;
    private final PersonalBalanceSupport balanceSupport;
    private final UserRepository users;
    private final AuthSessionRepository sessions;
    private final CategoryRepository categories;
    private final AdminAuditLogRepository auditLogs;
    private final PersonalWalletRepository wallets;
    private final PersonalTransactionRepository personalTransactions;
    private final ExpenseGroupRepository groups;
    private final GroupExpenseRepository groupExpenses;
    private final SettlementRepository settlements;
    private final BudgetRepository budgets;
    private final SavingsGoalRepository savingsGoals;

    @Override
    @Transactional(readOnly = true)
    public AdminUserPageResponse listUsers(
            SessionPrincipal principal,
            UserStatus status,
            UserRole role,
            String query,
            int page,
            int size
    ) {
        requireActiveAdmin(principal);
        String pattern = (query == null || query.isBlank())
                ? null
                : "%" + query.trim().toLowerCase(Locale.ROOT) + "%";
        int boundedPage = Math.max(page, 0);
        int boundedSize = Math.min(Math.max(size, 1), 100);
        Page<User> result = users.searchAdminUsers(status, role, pattern, PageRequest.of(boundedPage, boundedSize));
        List<AdminUserResponse> content = result.getContent().stream()
                .map(AdminServiceImpl::toUserResponse)
                .toList();
        return new AdminUserPageResponse(
                content, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Override
    @Transactional
    public AdminUserResponse lockUser(SessionPrincipal principal, UUID targetUserId, LockUserRequest request) {
        if (principal == null || principal.userId() == null) {
            throw ApiException.unauthorized();
        }
        if (principal.userId().equals(targetUserId)) {
            throw new ApiException(409, "CANNOT_LOCK_SELF", "Administrators cannot lock their own account");
        }
        String reason = AdminAuditSupport.normalizeRequiredLockReason(request != null ? request.reason() : null);

        UserPair pair = lockAdminAndTargetInOrder(principal.userId(), targetUserId);
        User admin = pair.admin();
        User target = pair.target();

        if (target.getStatus() == UserStatus.LOCKED) {
            throw new ApiException(409, "USER_ALREADY_LOCKED", "User account is already locked");
        }

        Map<String, Object> beforeData = AdminAuditSupport.userSnapshot(target);
        Instant now = Instant.now();
        target.setStatus(UserStatus.LOCKED);
        target.setLockedAt(now);
        target.setLockReason(reason);

        // Revoke every unrevoked session inside the same transaction so existing tokens fail immediately.
        List<AuthSession> activeSessions = sessions.findAllByUser_IdAndRevokedAtIsNullOrderById(target.getId());
        for (AuthSession session : activeSessions) {
            session.setRevokedAt(now);
        }

        users.flush();
        sessions.flush();
        recordUserAudit(admin, target, AdminAuditAction.USER_LOCK, reason, beforeData,
                AdminAuditSupport.userSnapshot(target));
        return toUserResponse(target);
    }

    @Override
    @Transactional
    public AdminUserResponse unlockUser(SessionPrincipal principal, UUID targetUserId, UnlockUserRequest request) {
        if (principal == null || principal.userId() == null) {
            throw ApiException.unauthorized();
        }
        String reason = AdminAuditSupport.normalizeOptionalReason(request != null ? request.reason() : null);

        UserPair pair = lockAdminAndTargetInOrder(principal.userId(), targetUserId);
        User admin = pair.admin();
        User target = pair.target();

        if (target.getStatus() != UserStatus.LOCKED) {
            throw new ApiException(409, "USER_NOT_LOCKED", "User account is not locked");
        }

        Map<String, Object> beforeData = AdminAuditSupport.userSnapshot(target);
        target.setStatus(UserStatus.ACTIVE);
        target.setLockedAt(null);
        target.setLockReason(null);
        // Per database_design.md §5.2: unlocking never resurrects previously revoked sessions.
        users.flush();
        recordUserAudit(admin, target, AdminAuditAction.USER_UNLOCK, reason, beforeData,
                AdminAuditSupport.userSnapshot(target));
        return toUserResponse(target);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminCategoryResponse> listCategories(
            SessionPrincipal principal,
            CategoryType type,
            boolean includeArchived
    ) {
        requireActiveAdmin(principal);
        List<Category> rows;
        if (includeArchived) {
            rows = type == null
                    ? categories.findAllByOrderByTypeAscNameAsc()
                    : categories.findByTypeOrderByNameAsc(type);
        } else {
            rows = type == null
                    ? categories.findByArchivedAtIsNullOrderByTypeAscNameAsc()
                    : categories.findByTypeAndArchivedAtIsNullOrderByNameAsc(type);
        }
        return rows.stream().map(AdminServiceImpl::toCategoryResponse).toList();
    }

    @Override
    @Transactional
    public AdminCategoryResponse createCategory(SessionPrincipal principal, CreateAdminCategoryRequest request) {
        User admin = lockActiveAdmin(principal);
        String name = normalizeRequiredText(request.name(), "name", 100);
        String iconKey = request.iconKey() == null || request.iconKey().isBlank()
                ? "category"
                : normalizeRequiredText(request.iconKey(), "iconKey", 50);
        String colorKey = request.colorKey() == null || request.colorKey().isBlank()
                ? "violet"
                : normalizeRequiredText(request.colorKey(), "colorKey", 30);

        if (categories.existsByTypeAndNameIgnoreCase(request.type(), name)) {
            throw new ApiException(409, "CATEGORY_ALREADY_EXISTS",
                    "A category with this type and name already exists");
        }

        Category category = new Category();
        category.setName(name);
        category.setType(request.type());
        category.setIconKey(iconKey);
        category.setColorKey(colorKey);
        category = categories.saveAndFlush(category);

        recordCategoryAudit(admin, category, AdminAuditAction.CATEGORY_CREATE, null,
                AdminAuditSupport.categorySnapshot(category));
        return toCategoryResponse(category);
    }

    @Override
    @Transactional
    public AdminCategoryResponse updateCategory(
            SessionPrincipal principal,
            UUID categoryId,
            UpdateAdminCategoryRequest request
    ) {
        User admin = lockActiveAdmin(principal);
        Category category = categories.findByIdForUpdate(categoryId)
                .orElseThrow(() -> new ApiException(404, "CATEGORY_NOT_FOUND", "Category not found"));
        if (!category.getVersion().equals(request.version())) {
            throw new ApiException(409, "CATEGORY_VERSION_CONFLICT", "Category changed; reload before saving");
        }

        Map<String, Object> beforeData = AdminAuditSupport.categorySnapshot(category);
        if (request.name() != null) {
            String nextName = normalizeRequiredText(request.name(), "name", 100);
            if (categories.existsByTypeAndNameIgnoreCaseAndIdNot(category.getType(), nextName, category.getId())) {
                throw new ApiException(409, "CATEGORY_ALREADY_EXISTS",
                        "A category with this type and name already exists");
            }
            category.setName(nextName);
        }
        if (request.iconKey() != null) {
            category.setIconKey(normalizeRequiredText(request.iconKey(), "iconKey", 50));
        }
        if (request.colorKey() != null) {
            category.setColorKey(normalizeRequiredText(request.colorKey(), "colorKey", 30));
        }

        categories.flush();
        recordCategoryAudit(admin, category, AdminAuditAction.CATEGORY_UPDATE, beforeData,
                AdminAuditSupport.categorySnapshot(category));
        return toCategoryResponse(category);
    }

    @Override
    @Transactional
    public AdminCategoryResponse archiveCategory(SessionPrincipal principal, UUID categoryId) {
        User admin = lockActiveAdmin(principal);
        Category category = categories.findByIdForUpdate(categoryId)
                .orElseThrow(() -> new ApiException(404, "CATEGORY_NOT_FOUND", "Category not found"));
        if (category.getArchivedAt() != null) {
            throw new ApiException(409, "CATEGORY_ALREADY_ARCHIVED", "Category is already archived");
        }
        Map<String, Object> beforeData = AdminAuditSupport.categorySnapshot(category);
        category.setArchivedAt(Instant.now());
        categories.flush();
        recordCategoryAudit(admin, category, AdminAuditAction.CATEGORY_ARCHIVE, beforeData,
                AdminAuditSupport.categorySnapshot(category));
        return toCategoryResponse(category);
    }

    @Override
    @Transactional
    public AdminCategoryResponse restoreCategory(SessionPrincipal principal, UUID categoryId) {
        User admin = lockActiveAdmin(principal);
        Category category = categories.findByIdForUpdate(categoryId)
                .orElseThrow(() -> new ApiException(404, "CATEGORY_NOT_FOUND", "Category not found"));
        if (category.getArchivedAt() == null) {
            throw new ApiException(409, "CATEGORY_NOT_ARCHIVED", "Category is not archived");
        }
        Map<String, Object> beforeData = AdminAuditSupport.categorySnapshot(category);
        category.setArchivedAt(null);
        categories.flush();
        recordCategoryAudit(admin, category, AdminAuditAction.CATEGORY_RESTORE, beforeData,
                AdminAuditSupport.categorySnapshot(category));
        return toCategoryResponse(category);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminTelemetryResponse getTelemetry(SessionPrincipal principal) {
        requireActiveAdmin(principal);
        return new AdminTelemetryResponse(
                users.count(),
                users.countByStatus(UserStatus.ACTIVE),
                users.countByStatus(UserStatus.LOCKED),
                users.countByRole(UserRole.ADMIN),
                sessions.countByRevokedAtIsNullAndExpiresAtAfter(Instant.now()),
                categories.count(),
                categories.countByArchivedAtIsNull(),
                categories.countByArchivedAtIsNotNull(),
                wallets.count(),
                personalTransactions.countByDeletedAtIsNull(),
                groups.count(),
                groups.countByArchivedAtIsNull(),
                groupExpenses.count(),
                settlements.count(),
                budgets.count(),
                savingsGoals.count()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public AdminAuditLogPageResponse listAuditLogs(
            SessionPrincipal principal,
            AdminAuditAction action,
            UUID adminUserId,
            UUID targetUserId,
            UUID categoryId,
            int page,
            int size
    ) {
        requireActiveAdmin(principal);
        int boundedPage = Math.max(page, 0);
        int boundedSize = Math.min(Math.max(size, 1), 100);
        Page<AdminAuditLog> result = auditLogs.search(
                action, adminUserId, targetUserId, categoryId, PageRequest.of(boundedPage, boundedSize));
        List<AdminAuditLogResponse> content = result.getContent().stream()
                .map(AdminServiceImpl::toAuditLogResponse)
                .toList();
        return new AdminAuditLogPageResponse(
                content, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    private record UserPair(User admin, User target) {}

    private UserPair lockAdminAndTargetInOrder(UUID adminId, UUID targetId) {
        User admin;
        User target;
        if (adminId.equals(targetId)) {
            admin = users.findByIdForUpdate(adminId).orElseThrow(ApiException::unauthorized);
            target = admin;
        } else if (adminId.compareTo(targetId) < 0) {
            admin = users.findByIdForUpdate(adminId).orElseThrow(ApiException::unauthorized);
            target = users.findByIdForUpdate(targetId)
                    .orElseThrow(() -> new ApiException(404, "USER_NOT_FOUND", "Target user not found"));
        } else {
            target = users.findByIdForUpdate(targetId)
                    .orElseThrow(() -> new ApiException(404, "USER_NOT_FOUND", "Target user not found"));
            admin = users.findByIdForUpdate(adminId).orElseThrow(ApiException::unauthorized);
        }
        if (admin.getStatus() != UserStatus.ACTIVE) {
            throw new ApiException(403, "ACCOUNT_LOCKED", "Account is locked");
        }
        if (admin.getRole() != UserRole.ADMIN) {
            throw new ApiException(403, "ADMIN_REQUIRED", "Administrator role is required");
        }
        return new UserPair(admin, target);
    }

    private User requireActiveAdmin(SessionPrincipal principal) {
        User user = access.requireActiveUser(principal);
        if (user.getRole() != UserRole.ADMIN) {
            throw new ApiException(403, "ADMIN_REQUIRED", "Administrator role is required");
        }
        return user;
    }

    private User lockActiveAdmin(SessionPrincipal principal) {
        User admin = balanceSupport.lockActiveUser(principal);
        if (admin.getRole() != UserRole.ADMIN) {
            throw new ApiException(403, "ADMIN_REQUIRED", "Administrator role is required");
        }
        return admin;
    }

    private void recordUserAudit(
            User admin,
            User target,
            AdminAuditAction action,
            String reason,
            Map<String, Object> beforeData,
            Map<String, Object> afterData
    ) {
        AdminAuditLog log = new AdminAuditLog();
        log.setAdminUser(admin);
        log.setTargetUser(target);
        log.setAction(action);
        log.setReason(reason);
        log.setBeforeData(beforeData);
        log.setAfterData(afterData);
        auditLogs.saveAndFlush(log);
    }

    private void recordCategoryAudit(
            User admin,
            Category category,
            AdminAuditAction action,
            Map<String, Object> beforeData,
            Map<String, Object> afterData
    ) {
        AdminAuditLog log = new AdminAuditLog();
        log.setAdminUser(admin);
        log.setCategory(category);
        log.setAction(action);
        log.setBeforeData(beforeData);
        log.setAfterData(afterData);
        auditLogs.saveAndFlush(log);
    }

    private static AdminUserResponse toUserResponse(User u) {
        return new AdminUserResponse(
                u.getId(),
                u.getEmail(),
                u.getDisplayName(),
                u.getRole(),
                u.getStatus(),
                u.getLockedAt(),
                u.getLockReason(),
                u.getDefaultCurrency(),
                u.getCreatedAt()
        );
    }

    private static AdminCategoryResponse toCategoryResponse(Category c) {
        return new AdminCategoryResponse(
                c.getId(),
                c.getName(),
                c.getType(),
                c.getIconKey(),
                c.getColorKey(),
                c.getArchivedAt() != null,
                c.getArchivedAt(),
                c.getVersion(),
                c.getCreatedAt()
        );
    }

    private static AdminAuditLogResponse toAuditLogResponse(AdminAuditLog log) {
        return new AdminAuditLogResponse(
                log.getId(),
                log.getAdminUser().getId(),
                log.getAdminUser().getEmail(),
                log.getAction(),
                log.getTargetUser() != null ? log.getTargetUser().getId() : null,
                log.getTargetUser() != null ? log.getTargetUser().getEmail() : null,
                log.getCategory() != null ? log.getCategory().getId() : null,
                log.getCategory() != null ? log.getCategory().getName() : null,
                log.getReason(),
                log.getBeforeData(),
                log.getAfterData(),
                log.getCreatedAt()
        );
    }

    private static String normalizeRequiredText(String raw, String field, int maxLen) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.invalid(field, field + " must not be blank");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLen) {
            throw ApiException.invalid(field, "Maximum length is " + maxLen);
        }
        return trimmed;
    }
}
