package com.finsync.finance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "savings_goals")
public class SavingsGoalEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_id", nullable = false)
    private Long userId;
    @Column(nullable = false, length = 100)
    private String name;
    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;
    @Column(name = "target_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal targetAmount;
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;
    @Column(name = "target_date")
    private LocalDate targetDate;
    @Column(name = "archived_at")
    private Instant archivedAt;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Version @Column(nullable = false)
    private long version;

    protected SavingsGoalEntity() {}
    public SavingsGoalEntity(Long userId, String name, String currencyCode, BigDecimal targetAmount,
                             LocalDate startDate, LocalDate targetDate, Instant now) {
        this.userId = userId; this.name = name; this.currencyCode = currencyCode;
        this.targetAmount = targetAmount; this.startDate = startDate; this.targetDate = targetDate;
        this.createdAt = now; this.updatedAt = now;
    }
    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getName() { return name; }
    public String getCurrencyCode() { return currencyCode; }
    public BigDecimal getTargetAmount() { return targetAmount; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getTargetDate() { return targetDate; }
    public Instant getArchivedAt() { return archivedAt; }
    public long getVersion() { return version; }
    public boolean isArchived() { return archivedAt != null; }
    public void update(String name, BigDecimal targetAmount, LocalDate targetDate, Instant now) {
        if (name != null) this.name = name;
        if (targetAmount != null) this.targetAmount = targetAmount;
        this.targetDate = targetDate;
        this.updatedAt = now;
    }
    public void archive(Instant now) { this.archivedAt = now; this.updatedAt = now; }
}
