package com.finsync.groups.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "group_members")
public class GroupMemberEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private GroupEntity group;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(nullable = false, length = 16)
    private String role;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "member_order", nullable = false)
    private int memberOrder;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    @Column(name = "left_at")
    private Instant leftAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected GroupMemberEntity() {
    }

    public GroupMemberEntity(
        GroupEntity group,
        Long userId,
        String displayName,
        String role,
        int memberOrder,
        Instant now
    ) {
        this.group = group;
        this.userId = userId;
        this.displayName = displayName;
        this.role = role;
        this.status = "ACTIVE";
        this.memberOrder = memberOrder;
        this.joinedAt = now;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public GroupEntity getGroup() {
        return group;
    }

    public Long getUserId() {
        return userId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getRole() {
        return role;
    }

    public String getStatus() {
        return status;
    }

    public int getMemberOrder() {
        return memberOrder;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    public Instant getLeftAt() {
        return leftAt;
    }

    public long getVersion() {
        return version;
    }

    public boolean isOwner() {
        return "OWNER".equals(role) && "ACTIVE".equals(status);
    }

    public boolean isActive() {
        return "ACTIVE".equals(status);
    }

    public void rename(String displayName, Instant now) {
        this.displayName = displayName;
        this.updatedAt = now;
    }

    public void changeRole(String role, Instant now) {
        this.role = role;
        this.updatedAt = now;
    }

    public void linkUser(Long userId, Instant now) {
        this.userId = userId;
        this.status = "ACTIVE";
        this.leftAt = null;
        this.updatedAt = now;
    }

    public void markLeft(Instant now) {
        this.status = "LEFT";
        this.leftAt = now;
        this.updatedAt = now;
    }

    public void rejoin(Instant now) {
        this.status = "ACTIVE";
        this.leftAt = null;
        this.joinedAt = now;
        this.updatedAt = now;
    }
}
