package com.finsync.admin.service;

import com.finsync.admin.dto.AdminDtos.AdminAuditLogItem;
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
import com.finsync.admin.entity.AdminAuditLogEntity;
import com.finsync.admin.entity.ExchangeRateHistoryEntity;
import com.finsync.admin.repository.AdminAuditLogRepository;
import com.finsync.admin.repository.ExchangeRateHistoryRepository;
import com.finsync.admin.repository.NotificationBatchRunRepository;
import com.finsync.auth.entity.UserEntity;
import com.finsync.auth.repository.UserRepository;
import com.finsync.finance.dto.ApiDomainException;
import com.finsync.finance.entity.CategoryEntity;
import com.finsync.finance.repository.CategoryRepository;
import com.finsync.groups.repository.GroupRepository;
import com.finsync.groups.service.NotificationBatchService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final GroupRepository groupRepository;
    private final CategoryRepository categoryRepository;
    private final AdminAuditLogRepository auditLogRepository;
    private final ExchangeRateHistoryRepository exchangeRateRepository;
    private final NotificationBatchRunRepository batchRunRepository;
    private final NotificationBatchService batchService;
    private final JdbcTemplate jdbcTemplate;

    public AdminService(
        UserRepository userRepository,
        GroupRepository groupRepository,
        CategoryRepository categoryRepository,
        AdminAuditLogRepository auditLogRepository,
        ExchangeRateHistoryRepository exchangeRateRepository,
        NotificationBatchRunRepository batchRunRepository,
        NotificationBatchService batchService,
        JdbcTemplate jdbcTemplate
    ) {
        this.userRepository = userRepository;
        this.groupRepository = groupRepository;
        this.categoryRepository = categoryRepository;
        this.auditLogRepository = auditLogRepository;
        this.exchangeRateRepository = exchangeRateRepository;
        this.batchRunRepository = batchRunRepository;
        this.batchService = batchService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public AdminOverviewResponse overview(Long adminUserId) {
        requireAdmin(adminUserId);
        long totalUsers = userRepository.count();
        long activeUsers = userRepository.countByStatus("ACTIVE");
        long lockedUsers = userRepository.countByStatus("LOCKED");
        long totalGroups = groupRepository.count();
        Long txCount = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM personal_transactions WHERE deleted_at IS NULL",
            Long.class
        );
        ExchangeRateHistoryEntity latestRate = exchangeRateRepository
            .findTopByBaseCurrencyAndQuoteCurrencyOrderByCreatedAtDescIdDesc("VND", "USD")
            .orElse(null);
        List<BatchRunItem> recentRuns = batchRunRepository.findTop20ByOrderByStartedAtDescIdDesc()
            .stream()
            .map(NotificationBatchService::toItem)
            .toList();

        return new AdminOverviewResponse(
            totalUsers,
            activeUsers,
            lockedUsers,
            totalGroups,
            txCount == null ? 0L : txCount,
            "OPERATIONAL",
            "VND",
            latestRate == null ? new BigDecimal("25450") : latestRate.getRate(),
            latestRate == null ? null : latestRate.getCreatedAt(),
            recentRuns
        );
    }

    @Transactional(readOnly = true)
    public AdminUserPageResponse listUsers(
        Long adminUserId,
        String query,
        String status,
        int page,
        int size
    ) {
        requireAdmin(adminUserId);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        String normalizedStatus = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status.trim())) {
            normalizedStatus = status.trim().toUpperCase(Locale.ROOT);
            if (!"ACTIVE".equals(normalizedStatus) && !"LOCKED".equals(normalizedStatus)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be ACTIVE or LOCKED.");
            }
        }
        String pattern = (query == null || query.isBlank())
            ? null
            : "%" + query.trim().toLowerCase(Locale.ROOT) + "%";

        Page<UserEntity> result = userRepository.searchAdminUsers(
            normalizedStatus,
            pattern,
            PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt", "id"))
        );
        List<UserEntity> users = result.getContent();
        Map<Long, Long> walletCounts = countByUserIds(
            users, "SELECT user_id, COUNT(*) AS cnt FROM personal_wallets WHERE archived_at IS NULL AND user_id IN (%s) GROUP BY user_id"
        );
        Map<Long, Long> groupCounts = countByUserIds(
            users, "SELECT user_id, COUNT(DISTINCT group_id) AS cnt FROM group_members WHERE status = 'ACTIVE' AND user_id IN (%s) GROUP BY user_id"
        );
        Map<Long, Long> txCounts = countByUserIds(
            users, """
                SELECT w.user_id, COUNT(*) AS cnt
                FROM personal_transactions t
                JOIN personal_wallets w ON w.id = t.wallet_id
                WHERE t.deleted_at IS NULL AND w.user_id IN (%s)
                GROUP BY w.user_id
                """
        );

        List<AdminUserSummary> content = users.stream()
            .map(u -> toUserSummary(
                u,
                walletCounts.getOrDefault(u.getId(), 0L),
                groupCounts.getOrDefault(u.getId(), 0L),
                txCounts.getOrDefault(u.getId(), 0L)
            ))
            .toList();

        return new AdminUserPageResponse(
            content,
            result.getNumber(),
            result.getSize(),
            result.getTotalElements(),
            result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public AdminUserDetailResponse userDetail(Long adminUserId, Long targetUserId) {
        requireAdmin(adminUserId);
        UserEntity target = userRepository.findById(targetUserId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        List<UserEntity> single = List.of(target);
        long wallets = countByUserIds(
            single, "SELECT user_id, COUNT(*) AS cnt FROM personal_wallets WHERE archived_at IS NULL AND user_id IN (%s) GROUP BY user_id"
        ).getOrDefault(target.getId(), 0L);
        long groups = countByUserIds(
            single, "SELECT user_id, COUNT(DISTINCT group_id) AS cnt FROM group_members WHERE status = 'ACTIVE' AND user_id IN (%s) GROUP BY user_id"
        ).getOrDefault(target.getId(), 0L);
        long txs = countByUserIds(
            single, """
                SELECT w.user_id, COUNT(*) AS cnt
                FROM personal_transactions t
                JOIN personal_wallets w ON w.id = t.wallet_id
                WHERE t.deleted_at IS NULL AND w.user_id IN (%s)
                GROUP BY w.user_id
                """
        ).getOrDefault(target.getId(), 0L);

        List<AdminAuditLogEntity> auditLogs = auditLogRepository
            .findTop10ByTargetUserIdOrderByCreatedAtDescIdDesc(targetUserId);
        List<AdminAuditLogItem> items = mapAuditLogs(auditLogs);
        return new AdminUserDetailResponse(toUserSummary(target, wallets, groups, txs), items);
    }

    @Transactional
    public AdminUserSummary updateUserStatus(
        Long adminUserId,
        Long targetUserId,
        UpdateUserStatusRequest request
    ) {
        UserEntity admin = requireAdmin(adminUserId);
        String desiredStatus = request.status().trim().toUpperCase(Locale.ROOT);
        if (!"LOCKED".equals(desiredStatus) && !"ACTIVE".equals(desiredStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be LOCKED or ACTIVE.");
        }
        if ("LOCKED".equals(desiredStatus) && admin.getId().equals(targetUserId)) {
            throw new ApiDomainException(
                HttpStatus.BAD_REQUEST,
                "SELF_LOCK_FORBIDDEN",
                "Operation rejected: Administrators cannot lock their own account."
            );
        }
        UserEntity target = userRepository.findById(targetUserId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));

        Instant now = Instant.now();
        String trimmedReason = request.reason() == null ? "" : request.reason().trim();
        if ("LOCKED".equals(desiredStatus)) {
            if (trimmedReason.length() < 10) {
                throw new ApiDomainException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_LOCK_REASON",
                    "A detailed audit reason of at least 10 characters is mandatory."
                );
            }
            String prev = target.getStatus();
            target.lock(trimmedReason, now);
            userRepository.save(target);
            auditLogRepository.save(new AdminAuditLogEntity(
                admin.getId(),
                admin.getEmail(),
                "USER_LOCKED",
                target.getId(),
                null,
                trimmedReason,
                "{\"previousStatus\":\"" + prev + "\",\"newStatus\":\"LOCKED\"}",
                null,
                null,
                now
            ));
        } else {
            String prev = target.getStatus();
            String unlockReason = trimmedReason.isEmpty() ? "Account unlocked by administrator" : trimmedReason;
            target.unlock(now);
            userRepository.save(target);
            auditLogRepository.save(new AdminAuditLogEntity(
                admin.getId(),
                admin.getEmail(),
                "USER_UNLOCKED",
                target.getId(),
                null,
                unlockReason,
                "{\"previousStatus\":\"" + prev + "\",\"newStatus\":\"ACTIVE\"}",
                null,
                null,
                now
            ));
        }

        List<UserEntity> single = List.of(target);
        long wallets = countByUserIds(
            single, "SELECT user_id, COUNT(*) AS cnt FROM personal_wallets WHERE archived_at IS NULL AND user_id IN (%s) GROUP BY user_id"
        ).getOrDefault(target.getId(), 0L);
        long groups = countByUserIds(
            single, "SELECT user_id, COUNT(DISTINCT group_id) AS cnt FROM group_members WHERE status = 'ACTIVE' AND user_id IN (%s) GROUP BY user_id"
        ).getOrDefault(target.getId(), 0L);
        long txs = countByUserIds(
            single, """
                SELECT w.user_id, COUNT(*) AS cnt
                FROM personal_transactions t
                JOIN personal_wallets w ON w.id = t.wallet_id
                WHERE t.deleted_at IS NULL AND w.user_id IN (%s)
                GROUP BY w.user_id
                """
        ).getOrDefault(target.getId(), 0L);
        return toUserSummary(target, wallets, groups, txs);
    }

    @Transactional(readOnly = true)
    public AdminTaxonomiesResponse taxonomies(Long adminUserId) {
        requireAdmin(adminUserId);
        List<ExchangeRateHistoryEntity> rates = exchangeRateRepository.findTop10ByOrderByCreatedAtDescIdDesc();
        ExchangeRateItem current = rates.isEmpty()
            ? new ExchangeRateItem("0", "VND", "USD", new BigDecimal("25450"), Instant.now())
            : toRateItem(rates.getFirst());
        List<ExchangeRateItem> history = rates.stream().map(AdminService::toRateItem).toList();
        List<AdminCategoryItem> categories = categoryRepository.findAllByOrderByTypeAscNameAsc()
            .stream()
            .map(c -> toCategoryItem(c, categoryRepository.countUsageReferences(c.getId())))
            .toList();
        return new AdminTaxonomiesResponse("VND", current, history, categories);
    }

    @Transactional
    public AdminCategoryItem createCategory(Long adminUserId, CreateAdminCategoryRequest request) {
        UserEntity admin = requireAdmin(adminUserId);
        String name = request.name().trim();
        if (name.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category name is required.");
        }
        String type = request.type().trim().toUpperCase(Locale.ROOT);
        if (!"EXPENSE".equals(type) && !"INCOME".equals(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category type must be EXPENSE or INCOME.");
        }
        if (categoryRepository.existsByTypeAndNameIgnoreCase(type, name)) {
            throw new ApiDomainException(
                HttpStatus.CONFLICT,
                "DUPLICATE_CATEGORY",
                "A default category with this name already exists."
            );
        }
        CategoryEntity saved = categoryRepository.save(
            new CategoryEntity(name, type, request.iconKey(), request.colorKey())
        );
        Instant now = Instant.now();
        auditLogRepository.save(new AdminAuditLogEntity(
            admin.getId(),
            admin.getEmail(),
            "CATEGORY_CREATED",
            null,
            saved.getId(),
            "Created default category: " + saved.getName(),
            null,
            null,
            null,
            now
        ));
        return toCategoryItem(saved, 0L);
    }

    @Transactional
    public AdminCategoryItem archiveCategory(Long adminUserId, Long categoryId) {
        UserEntity admin = requireAdmin(adminUserId);
        CategoryEntity category = categoryRepository.findById(categoryId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found."));
        Instant now = Instant.now();
        if (category.getArchivedAt() == null) {
            category.archive(now);
            categoryRepository.save(category);
            auditLogRepository.save(new AdminAuditLogEntity(
                admin.getId(),
                admin.getEmail(),
                "CATEGORY_ARCHIVED",
                null,
                category.getId(),
                "Archived default category: " + category.getName(),
                null,
                null,
                null,
                now
            ));
        }
        return toCategoryItem(category, categoryRepository.countUsageReferences(category.getId()));
    }

    @Transactional
    public AdminCategoryItem restoreCategory(Long adminUserId, Long categoryId) {
        UserEntity admin = requireAdmin(adminUserId);
        CategoryEntity category = categoryRepository.findById(categoryId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found."));
        Instant now = Instant.now();
        if (category.getArchivedAt() != null) {
            category.restore(now);
            categoryRepository.save(category);
            auditLogRepository.save(new AdminAuditLogEntity(
                admin.getId(),
                admin.getEmail(),
                "CATEGORY_RESTORED",
                null,
                category.getId(),
                "Restored default category: " + category.getName(),
                null,
                null,
                null,
                now
            ));
        }
        return toCategoryItem(category, categoryRepository.countUsageReferences(category.getId()));
    }

    @Transactional
    public void deleteCategory(Long adminUserId, Long categoryId) {
        UserEntity admin = requireAdmin(adminUserId);
        CategoryEntity category = categoryRepository.findById(categoryId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found."));
        long usageCount = categoryRepository.countUsageReferences(categoryId);
        if (usageCount > 0) {
            throw new ApiDomainException(
                HttpStatus.BAD_REQUEST,
                "CATEGORY_IN_USE",
                "Cannot hard-delete category: Referenced by " + usageCount + " records. Would you like to Archive it instead?",
                Map.of("usageCount", usageCount)
            );
        }
        Instant now = Instant.now();
        category.archive(now);
        categoryRepository.save(category);
        auditLogRepository.save(new AdminAuditLogEntity(
            admin.getId(),
            admin.getEmail(),
            "CATEGORY_ARCHIVED",
            null,
            category.getId(),
            "Soft-archived unused category: " + category.getName(),
            null,
            null,
            null,
            now
        ));
    }

    @Transactional
    public ExchangeRateItem updateExchangeRate(Long adminUserId, UpdateExchangeRateRequest request) {
        UserEntity admin = requireAdmin(adminUserId);
        if (request.rate() == null || request.rate().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Exchange rate must be positive.");
        }
        Instant now = Instant.now();
        ExchangeRateHistoryEntity saved = exchangeRateRepository.save(
            new ExchangeRateHistoryEntity("VND", "USD", request.rate(), admin.getId(), now)
        );
        auditLogRepository.save(new AdminAuditLogEntity(
            admin.getId(),
            admin.getEmail(),
            "EXCHANGE_RATE_UPDATED",
            null,
            null,
            "Updated USD/VND reference rate to " + request.rate().toPlainString(),
            null,
            null,
            null,
            now
        ));
        return toRateItem(saved);
    }

    @Transactional(readOnly = true)
    public AdminAuditLogPageResponse auditLogs(Long adminUserId, int page, int size) {
        requireAdmin(adminUserId);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Page<AdminAuditLogEntity> result = auditLogRepository
            .findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(safePage, safeSize));
        return new AdminAuditLogPageResponse(
            mapAuditLogs(result.getContent()),
            result.getNumber(),
            result.getSize(),
            result.getTotalElements(),
            result.getTotalPages()
        );
    }

    @Transactional
    public BatchRunItem triggerBatchSweep(Long adminUserId) {
        UserEntity admin = requireAdmin(adminUserId);
        BatchRunItem run = batchService.runBudgetAndDebtSweep("ADMIN:" + admin.getId());
        auditLogRepository.save(new AdminAuditLogEntity(
            admin.getId(),
            admin.getEmail(),
            "BATCH_RUN_TRIGGERED",
            null,
            null,
            "Executed budget & debt reminder sweep (#" + run.id() + ")",
            null,
            null,
            null,
            Instant.now()
        ));
        return run;
    }

    @Transactional(readOnly = true)
    public List<BatchRunItem> listBatchRuns(Long adminUserId) {
        requireAdmin(adminUserId);
        return batchRunRepository.findTop20ByOrderByStartedAtDescIdDesc()
            .stream()
            .map(NotificationBatchService::toItem)
            .toList();
    }

    private UserEntity requireAdmin(Long adminUserId) {
        UserEntity user = userRepository.findById(adminUserId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required."));
        if (!"ADMIN".equals(user.getRole())) {
            throw new ApiDomainException(
                HttpStatus.FORBIDDEN,
                "INSUFFICIENT_PRIVILEGES",
                "Access Denied: Administrator privileges required."
            );
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new ApiDomainException(
                HttpStatus.FORBIDDEN,
                "ACCOUNT_LOCKED",
                "Your administrator account is locked."
            );
        }
        return user;
    }

    private Map<Long, Long> countByUserIds(List<UserEntity> users, String sqlTemplate) {
        if (users.isEmpty()) {
            return Collections.emptyMap();
        }
        String idsClause = users.stream()
            .map(u -> u.getId().toString())
            .collect(Collectors.joining(","));
        String sql = String.format(sqlTemplate, idsClause);
        Map<Long, Long> counts = new HashMap<>();
        jdbcTemplate.query(sql, rs -> {
            counts.put(rs.getLong(1), rs.getLong(2));
        });
        return counts;
    }

    private List<AdminAuditLogItem> mapAuditLogs(List<AdminAuditLogEntity> entities) {
        if (entities.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = entities.stream()
            .flatMap(e -> java.util.stream.Stream.of(e.getAdminUserId(), e.getTargetUserId()))
            .filter(java.util.Objects::nonNull)
            .collect(Collectors.toSet());
        Map<Long, String> emailsById = userIds.isEmpty()
            ? Map.of()
            : userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserEntity::getId, UserEntity::getEmail));
        Set<Long> categoryIds = entities.stream()
            .map(AdminAuditLogEntity::getCategoryId)
            .filter(java.util.Objects::nonNull)
            .collect(Collectors.toSet());
        Map<Long, String> categoryNamesById = categoryIds.isEmpty()
            ? Map.of()
            : categoryRepository.findAllById(categoryIds).stream()
                .collect(Collectors.toMap(CategoryEntity::getId, CategoryEntity::getName));

        return entities.stream()
            .map(e -> new AdminAuditLogItem(
                e.getId().toString(),
                e.getAdminUserId() == null ? null : e.getAdminUserId().toString(),
                e.getAdminUserId() == null ? null : emailsById.get(e.getAdminUserId()),
                e.getAttemptedEmail(),
                e.getAction(),
                e.getTargetUserId() == null ? null : e.getTargetUserId().toString(),
                e.getTargetUserId() == null ? null : emailsById.get(e.getTargetUserId()),
                e.getCategoryId() == null ? null : e.getCategoryId().toString(),
                e.getCategoryId() == null ? null : categoryNamesById.get(e.getCategoryId()),
                e.getReason(),
                e.getDetails(),
                e.getRemoteIp(),
                e.getCreatedAt()
            ))
            .toList();
    }

    private static AdminUserSummary toUserSummary(
        UserEntity user,
        long walletCount,
        long groupCount,
        long transactionCount
    ) {
        return new AdminUserSummary(
            user.getId().toString(),
            String.format(Locale.ROOT, "FS-%06d", user.getId()),
            user.getEmail(),
            user.getDisplayName(),
            user.getPhoneNumber(),
            user.getRole(),
            user.getStatus(),
            user.getDefaultCurrency(),
            walletCount,
            groupCount,
            transactionCount,
            user.getLockedAt(),
            user.getLockReason(),
            user.getLastLoginAt(),
            user.getCreatedAt()
        );
    }

    private static AdminCategoryItem toCategoryItem(CategoryEntity category, long usageCount) {
        return new AdminCategoryItem(
            category.getId().toString(),
            category.getName(),
            category.getType(),
            category.getIconKey(),
            category.getColorKey(),
            category.getArchivedAt() != null,
            category.getArchivedAt(),
            usageCount,
            category.getVersion()
        );
    }

    private static ExchangeRateItem toRateItem(ExchangeRateHistoryEntity rate) {
        return new ExchangeRateItem(
            rate.getId().toString(),
            rate.getBaseCurrency(),
            rate.getQuoteCurrency(),
            rate.getRate(),
            rate.getCreatedAt()
        );
    }
}
