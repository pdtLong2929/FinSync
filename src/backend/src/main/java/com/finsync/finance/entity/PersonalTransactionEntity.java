package com.finsync.finance.entity;

import com.finsync.groups.entity.GroupExpenseEntity;
import com.finsync.groups.entity.GroupFundEntryEntity;
import com.finsync.groups.entity.SettlementEntity;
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
@Table(name = "personal_transactions")
public class PersonalTransactionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "wallet_id", nullable = false)
    private PersonalWalletEntity wallet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private CategoryEntity category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_expense_id")
    private GroupExpenseEntity groupExpense;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "settlement_id")
    private SettlementEntity settlement;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_fund_entry_id")
    private GroupFundEntryEntity groupFundEntry;

    @Column(name = "source_user_id")
    private Long sourceUserId;

    @Column(nullable = false, length = 32)
    private String type;

    @Column(nullable = false, length = 32)
    private String scope;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "transaction_date", nullable = false)
    private LocalDate transactionDate;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String note;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "undo_expires_at")
    private Instant undoExpiresAt;

    @Column(name = "request_id", nullable = false, length = 128)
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

    protected PersonalTransactionEntity() {
    }

    public PersonalTransactionEntity(
        PersonalWalletEntity wallet,
        CategoryEntity category,
        Long sourceUserId,
        GroupExpenseEntity groupExpense,
        SettlementEntity settlement,
        GroupFundEntryEntity groupFundEntry,
        String type,
        String scope,
        BigDecimal amount,
        LocalDate transactionDate,
        String title,
        String note,
        String requestId,
        String requestHash,
        Instant now
    ) {
        this.wallet = wallet;
        this.category = category;
        this.sourceUserId = sourceUserId;
        this.groupExpense = groupExpense;
        this.settlement = settlement;
        this.groupFundEntry = groupFundEntry;
        this.type = type;
        this.scope = scope;
        this.amount = amount;
        this.transactionDate = transactionDate;
        this.title = title;
        this.note = note;
        this.requestId = requestId;
        this.requestHash = requestHash;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public PersonalWalletEntity getWallet() {
        return wallet;
    }

    public CategoryEntity getCategory() {
        return category;
    }

    public GroupExpenseEntity getGroupExpense() {
        return groupExpense;
    }

    public SettlementEntity getSettlement() {
        return settlement;
    }

    public GroupFundEntryEntity getGroupFundEntry() {
        return groupFundEntry;
    }

    public Long getSourceUserId() {
        return sourceUserId;
    }

    public String getType() {
        return type;
    }

    public String getScope() {
        return scope;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getTransactionDate() {
        return transactionDate;
    }

    public String getTitle() {
        return title;
    }

    public String getNote() {
        return note;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public Instant getUndoExpiresAt() {
        return undoExpiresAt;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public long getVersion() {
        return version;
    }

    public void update(
        PersonalWalletEntity wallet,
        CategoryEntity category,
        String type,
        BigDecimal amount,
        LocalDate transactionDate,
        String title,
        String note,
        Instant now
    ) {
        this.wallet = wallet;
        this.category = category;
        this.type = type;
        this.amount = amount;
        this.transactionDate = transactionDate;
        this.title = title;
        this.note = note;
        this.updatedAt = now;
    }

    public void softDelete(Instant deletedAt, Instant undoExpiresAt) {
        this.deletedAt = deletedAt;
        this.undoExpiresAt = undoExpiresAt;
        this.updatedAt = deletedAt;
    }

    public void restore(Instant now) {
        this.deletedAt = null;
        this.undoExpiresAt = null;
        this.updatedAt = now;
    }
}
