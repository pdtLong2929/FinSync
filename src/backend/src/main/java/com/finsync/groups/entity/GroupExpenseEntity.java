package com.finsync.groups.entity;

import com.finsync.finance.entity.CategoryEntity;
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
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "group_expenses")
public class GroupExpenseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private GroupEntity group;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private CategoryEntity category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_member_id", nullable = false)
    private GroupMemberEntity createdByMember;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "paid_by_member_id")
    private GroupMemberEntity paidByMember;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String note;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "expense_date", nullable = false)
    private LocalDate expenseDate;

    @Column(name = "funding_source", nullable = false, length = 16)
    private String fundingSource;

    @Column(name = "split_mode", nullable = false, length = 16)
    private String splitMode;

    @Column(name = "request_id", nullable = false, unique = true, length = 128)
    private String requestId;

    @Column(name = "request_hash", nullable = false, length = 255)
    private String requestHash;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected GroupExpenseEntity() {
    }

    public GroupExpenseEntity(
        GroupEntity group,
        CategoryEntity category,
        GroupMemberEntity createdByMember,
        GroupMemberEntity paidByMember,
        String title,
        String note,
        BigDecimal amount,
        LocalDate expenseDate,
        String fundingSource,
        String splitMode,
        String requestId,
        String requestHash,
        Instant now
    ) {
        this.group = group;
        this.category = category;
        this.createdByMember = createdByMember;
        this.paidByMember = paidByMember;
        this.title = title;
        this.note = note;
        this.amount = amount;
        this.expenseDate = expenseDate;
        this.fundingSource = fundingSource;
        this.splitMode = splitMode;
        this.requestId = requestId;
        this.requestHash = requestHash;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public GroupEntity getGroup() {
        return group;
    }

    public CategoryEntity getCategory() {
        return category;
    }

    public GroupMemberEntity getCreatedByMember() {
        return createdByMember;
    }

    public GroupMemberEntity getPaidByMember() {
        return paidByMember;
    }

    public String getTitle() {
        return title;
    }

    public String getNote() {
        return note;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getExpenseDate() {
        return expenseDate;
    }

    public String getFundingSource() {
        return fundingSource;
    }

    public String getSplitMode() {
        return splitMode;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getRequestHash() {
        return requestHash;
    }
}
