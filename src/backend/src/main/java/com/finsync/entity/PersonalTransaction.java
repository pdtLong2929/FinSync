package com.finsync.entity;

import com.finsync.entity.enums.TransactionScope;
import com.finsync.entity.enums.TransactionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Personal income/expense ledger entry or optional GROUP_MOVEMENT link to a group financial event. */
@Entity
@Table(name = "personal_transactions",
        uniqueConstraints = @UniqueConstraint(name = "uk_personal_transactions_request_id", columnNames = "request_id"),
        indexes = {
                @Index(name = "idx_personal_transactions_wallet_date", columnList = "wallet_id, transaction_date"),
                @Index(name = "idx_personal_transactions_group_expense", columnList = "group_expense_id"),
                @Index(name = "idx_personal_transactions_settlement", columnList = "settlement_id"),
                @Index(name = "idx_personal_transactions_group_fund_entry", columnList = "group_fund_entry_id")
        })
@Getter
@Setter
@NoArgsConstructor
public class PersonalTransaction extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "wallet_id", nullable = false)
    private PersonalWallet wallet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionScope scope = TransactionScope.PERSONAL;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "transaction_date", nullable = false)
    private LocalDate transactionDate;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 2000)
    private String note;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_expense_id")
    private GroupExpense groupExpense;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "settlement_id")
    private Settlement settlement;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_fund_entry_id")
    private GroupFundEntry groupFundEntry;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "undo_expires_at")
    private Instant undoExpiresAt;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    public boolean isDeleted() {
        return deletedAt != null;
    }
}
