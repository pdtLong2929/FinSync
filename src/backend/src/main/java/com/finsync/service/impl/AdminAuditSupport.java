package com.finsync.service.impl;

import com.finsync.entity.Category;
import com.finsync.entity.User;
import com.finsync.exception.ApiException;

import java.util.LinkedHashMap;
import java.util.Map;

/** Builds sanitized admin audit snapshots (never including password hashes or tokens) and validates reasons. */
public final class AdminAuditSupport {

    private static final int MAX_REASON_LENGTH = 500;

    private AdminAuditSupport() {}

    public static Map<String, Object> userSnapshot(User user) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", user.getId() != null ? user.getId().toString() : null);
        snapshot.put("email", user.getEmail());
        snapshot.put("displayName", user.getDisplayName());
        snapshot.put("role", user.getRole() != null ? user.getRole().name() : null);
        snapshot.put("status", user.getStatus() != null ? user.getStatus().name() : null);
        snapshot.put("lockedAt", user.getLockedAt() != null ? user.getLockedAt().toString() : null);
        snapshot.put("lockReason", user.getLockReason());
        return snapshot;
    }

    public static Map<String, Object> categorySnapshot(Category category) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", category.getId() != null ? category.getId().toString() : null);
        snapshot.put("name", category.getName());
        snapshot.put("type", category.getType() != null ? category.getType().name() : null);
        snapshot.put("iconKey", category.getIconKey());
        snapshot.put("colorKey", category.getColorKey());
        snapshot.put("archivedAt", category.getArchivedAt() != null ? category.getArchivedAt().toString() : null);
        return snapshot;
    }

    public static String normalizeRequiredLockReason(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.invalid("reason", "Lock reason is required");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_REASON_LENGTH) {
            throw ApiException.invalid("reason", "Maximum length is " + MAX_REASON_LENGTH);
        }
        return trimmed;
    }

    public static String normalizeOptionalReason(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_REASON_LENGTH) {
            throw ApiException.invalid("reason", "Maximum length is " + MAX_REASON_LENGTH);
        }
        return trimmed;
    }
}
