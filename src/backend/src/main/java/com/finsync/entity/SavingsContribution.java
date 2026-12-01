package com.finsync.entity;

import com.finsync.entity.enums.SavingsContributionType;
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
import java.time.LocalDate;
import java.util.UUID;

/** Append-only ledger of funds allocated to or released from a savings goal within a wallet. */
@Entity
@Table(name = "savings_contributions",
        uniqueConstraints = @UniqueConstraint(name = "uk_savings_contributions_request_id", columnNames = "request_id"),
        indexes = {
                @Index(name = "idx_savings_contributions_goal_date", columnList = "goal_id, entry_date"),
                @Index(name = "idx_savings_contributions_wallet_date", columnList = "wallet_id, entry_date")
        })
@Getter
@Setter
@NoArgsConstructor
public class SavingsContribution extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "goal_id", nullable = false, updatable = false)
    private SavingsGoal goal;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "wallet_id", nullable = false, updatable = false)
    private PersonalWallet wallet;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16, updatable = false)
    private SavingsContributionType type;

    @Column(nullable = false, precision = 19, scale = 2, updatable = false)
    private BigDecimal amount;

    @Column(name = "entry_date", nullable = false, updatable = false)
    private LocalDate entryDate;

    @Column(length = 2000, updatable = false)
    private String note;

    @Column(name = "request_id", nullable = false, updatable = false)
    private UUID requestId;

    @Column(name = "request_hash", nullable = false, length = 64, updatable = false)
    private String requestHash;
}
