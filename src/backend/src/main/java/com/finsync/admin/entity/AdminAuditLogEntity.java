package com.finsync.admin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "admin_audit_logs")
public class AdminAuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "admin_user_id")
    private Long adminUserId;

    @Column(name = "attempted_email", length = 255)
    private String attemptedEmail;

    @Column(nullable = false, length = 64)
    private String action;

    @Column(name = "target_user_id")
    private Long targetUserId;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(length = 500)
    private String reason;

    @Column(columnDefinition = "TEXT")
    private String details;

    @Column(name = "remote_ip", length = 64)
    private String remoteIp;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected AdminAuditLogEntity() {
    }

    public AdminAuditLogEntity(
        Long adminUserId,
        String attemptedEmail,
        String action,
        Long targetUserId,
        Long categoryId,
        String reason,
        String details,
        String remoteIp,
        String userAgent,
        Instant createdAt
    ) {
        this.adminUserId = adminUserId;
        this.attemptedEmail = attemptedEmail;
        this.action = action;
        this.targetUserId = targetUserId;
        this.categoryId = categoryId;
        this.reason = reason;
        this.details = details;
        this.remoteIp = remoteIp;
        this.userAgent = userAgent;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getAdminUserId() {
        return adminUserId;
    }

    public String getAttemptedEmail() {
        return attemptedEmail;
    }

    public String getAction() {
        return action;
    }

    public Long getTargetUserId() {
        return targetUserId;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public String getReason() {
        return reason;
    }

    public String getDetails() {
        return details;
    }

    public String getRemoteIp() {
        return remoteIp;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
