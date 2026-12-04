package com.finsync;

import com.finsync.entity.Category;
import com.finsync.entity.User;
import com.finsync.entity.enums.CategoryType;
import com.finsync.entity.enums.UserRole;
import com.finsync.entity.enums.UserStatus;
import com.finsync.exception.ApiException;
import com.finsync.service.impl.AdminAuditSupport;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AdminAuditSupportTests {

    @Test
    void buildsSanitizedUserSnapshotWithoutPasswordHashOrPhone() {
        User user = new User();
        user.setEmail("target@example.com");
        user.setPasswordHash("$2a$12$secretbcryptvalue");
        user.setDisplayName("Target User");
        user.setPhoneNumber("+84901234567");
        user.setRole(UserRole.USER);
        user.setStatus(UserStatus.LOCKED);
        user.setLockedAt(Instant.parse("2026-12-04T06:00:00Z"));
        user.setLockReason("Suspicious activity");

        Map<String, Object> snapshot = AdminAuditSupport.userSnapshot(user);
        assertEquals("target@example.com", snapshot.get("email"));
        assertEquals("Target User", snapshot.get("displayName"));
        assertEquals("USER", snapshot.get("role"));
        assertEquals("LOCKED", snapshot.get("status"));
        assertEquals("Suspicious activity", snapshot.get("lockReason"));

        assertFalse(snapshot.containsKey("passwordHash"));
        assertFalse(snapshot.containsKey("password_hash"));
        assertFalse(snapshot.containsKey("phoneNumber"));
        assertFalse(snapshot.containsKey("refreshTokenHash"));
        assertFalse(snapshot.values().stream().anyMatch(v -> String.valueOf(v).contains("secretbcryptvalue")));
    }

    @Test
    void buildsCategorySnapshotAndValidatesReasons() {
        Category cat = new Category();
        cat.setName("Utilities");
        cat.setType(CategoryType.EXPENSE);
        cat.setIconKey("bolt");
        cat.setColorKey("amber");

        Map<String, Object> snapshot = AdminAuditSupport.categorySnapshot(cat);
        assertEquals("Utilities", snapshot.get("name"));
        assertEquals("EXPENSE", snapshot.get("type"));
        assertEquals("bolt", snapshot.get("iconKey"));
        assertEquals("amber", snapshot.get("colorKey"));
        assertNull(snapshot.get("archivedAt"));

        assertEquals("Abuse detected", AdminAuditSupport.normalizeRequiredLockReason("  Abuse detected  "));
        assertThrows(ApiException.class, () -> AdminAuditSupport.normalizeRequiredLockReason("   "));
        assertThrows(ApiException.class, () -> AdminAuditSupport.normalizeRequiredLockReason(null));
        assertThrows(ApiException.class, () -> AdminAuditSupport.normalizeRequiredLockReason("x".repeat(501)));
        assertNull(AdminAuditSupport.normalizeOptionalReason("   "));
    }
}
