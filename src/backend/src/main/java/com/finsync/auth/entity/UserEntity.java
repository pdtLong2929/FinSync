package com.finsync.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "users")
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    @Column(name = "display_name", length = 50)
    private String displayName;

    @Column(name = "phone_number", length = 32)
    private String phoneNumber;

    @Column(name = "avatar_storage_key", length = 512)
    private String avatarStorageKey;

    @Column(name = "default_currency", nullable = false, length = 3)
    private String defaultCurrency;

    @Column(name = "time_zone", nullable = false, length = 64)
    private String timeZone;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(nullable = false, length = 32)
    private String role = "USER";

    @Column(name = "locked_at")
    private Instant lockedAt;

    @Column(name = "lock_reason", length = 500)
    private String lockReason;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "token_version", nullable = false)
    private long tokenVersion = 0L;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Version
    @Column(nullable = false)
    private long version = 0L;

    protected UserEntity() {
    }

    public UserEntity(
        String email,
        String passwordHash,
        String defaultCurrency,
        String timeZone,
        String status
    ) {
        Instant now = Instant.now();
        this.email = email;
        this.passwordHash = passwordHash;
        this.defaultCurrency = defaultCurrency;
        this.timeZone = timeZone;
        this.status = status;
        this.role = "USER";
        this.tokenVersion = 0L;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getAvatarStorageKey() {
        return avatarStorageKey;
    }

    public String getDefaultCurrency() {
        return defaultCurrency;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public String getStatus() {
        return status;
    }

    public String getRole() {
        return role == null || role.isBlank() ? "USER" : role;
    }

    public Instant getLockedAt() {
        return lockedAt;
    }

    public String getLockReason() {
        return lockReason;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public long getTokenVersion() {
        return tokenVersion;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void updateProfile(String displayName, String phoneNumber, String defaultCurrency, Instant now) {
        this.displayName = displayName;
        this.phoneNumber = phoneNumber;
        this.defaultCurrency = defaultCurrency;
        this.updatedAt = now;
    }

    public void updateAvatarStorageKey(String avatarStorageKey, Instant now) {
        this.avatarStorageKey = avatarStorageKey;
        this.updatedAt = now;
    }

    public void changePassword(String encodedHash, Instant now) {
        this.passwordHash = encodedHash;
        this.updatedAt = now;
    }

    public void recordLogin(Instant now) {
        this.lastLoginAt = now;
        this.updatedAt = now;
    }

    public void lock(String reason, Instant now) {
        this.status = "LOCKED";
        this.lockedAt = now;
        this.lockReason = reason;
        this.tokenVersion += 1L;
        this.updatedAt = now;
    }

    public void unlock(Instant now) {
        this.status = "ACTIVE";
        this.lockedAt = null;
        this.lockReason = null;
        this.updatedAt = now;
    }

    public void promoteToAdmin(String displayName, Instant now) {
        this.role = "ADMIN";
        if (displayName != null && !displayName.isBlank()) {
            this.displayName = displayName;
        }
        this.updatedAt = now;
    }
}
