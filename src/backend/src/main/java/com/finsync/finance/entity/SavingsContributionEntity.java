package com.finsync.finance.entity;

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
@Table(name = "savings_contributions")
public class SavingsContributionEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "goal_id", nullable = false)
    private SavingsGoalEntity goal;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "wallet_id", nullable = false)
    private PersonalWalletEntity wallet;
    @Column(nullable = false, length = 16)
    private String type;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;
    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;
    @Column(name = "request_id", nullable = false, unique = true, length = 128)
    private String requestId;
    @Column(name = "request_hash", nullable = false, length = 255)
    private String requestHash;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Version @Column(nullable = false)
    private long version;

    protected SavingsContributionEntity() {}
    public SavingsContributionEntity(SavingsGoalEntity goal, PersonalWalletEntity wallet, String type,
                                     BigDecimal amount, LocalDate entryDate, String requestId,
                                     String requestHash, Instant now) {
        this.goal = goal; this.wallet = wallet; this.type = type; this.amount = amount;
        this.entryDate = entryDate; this.requestId = requestId; this.requestHash = requestHash;
        this.createdAt = now; this.updatedAt = now;
    }
    public Long getId() { return id; }
    public SavingsGoalEntity getGoal() { return goal; }
    public PersonalWalletEntity getWallet() { return wallet; }
    public String getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getEntryDate() { return entryDate; }
    public String getRequestId() { return requestId; }
    public String getRequestHash() { return requestHash; }
}
