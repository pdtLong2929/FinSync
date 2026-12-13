package com.finsync.groups.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "group_fund_entries")
public class GroupFundEntryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_wallet_id", nullable = false)
    private GroupWalletEntity groupWallet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private GroupMemberEntity member;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "expense_id", unique = true)
    private GroupExpenseEntity expense;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recorded_by_member_id", nullable = false)
    private GroupMemberEntity recordedByMember;

    @Column(nullable = false, length = 16)
    private String type;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;

    @Column(length = 2000)
    private String note;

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

    protected GroupFundEntryEntity() {
    }

    public GroupFundEntryEntity(
        GroupWalletEntity groupWallet,
        GroupMemberEntity member,
        GroupExpenseEntity expense,
        GroupMemberEntity recordedByMember,
        String type,
        BigDecimal amount,
        LocalDate entryDate,
        String note,
        String requestId,
        String requestHash,
        Instant now
    ) {
        this.groupWallet = groupWallet;
        this.member = member;
        this.expense = expense;
        this.recordedByMember = recordedByMember;
        this.type = type;
        this.amount = amount;
        this.entryDate = entryDate;
        this.note = note;
        this.requestId = requestId;
        this.requestHash = requestHash;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public GroupWalletEntity getGroupWallet() {
        return groupWallet;
    }

    public GroupMemberEntity getMember() {
        return member;
    }

    public GroupExpenseEntity getExpense() {
        return expense;
    }

    public GroupMemberEntity getRecordedByMember() {
        return recordedByMember;
    }

    public String getType() {
        return type;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getEntryDate() {
        return entryDate;
    }

    public String getNote() {
        return note;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getRequestHash() {
        return requestHash;
    }
}
