package com.finsync.admin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "notification_batch_runs")
public class NotificationBatchRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_type", nullable = false, length = 32)
    private String runType;

    @Column(nullable = false, length = 24)
    private String status;

    @Column(name = "eligible_count", nullable = false)
    private int eligibleCount;

    @Column(name = "sent_count", nullable = false)
    private int sentCount;

    @Column(name = "skipped_count", nullable = false)
    private int skippedCount;

    @Column(name = "failed_count", nullable = false)
    private int failedCount;

    @Column(name = "triggered_by", nullable = false, length = 64)
    private String triggeredBy;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt = Instant.now();

    @Column(name = "finished_at")
    private Instant finishedAt;

    protected NotificationBatchRunEntity() {
    }

    public NotificationBatchRunEntity(
        String runType,
        String status,
        int eligibleCount,
        int sentCount,
        int skippedCount,
        int failedCount,
        String triggeredBy,
        Instant startedAt,
        Instant finishedAt
    ) {
        this.runType = runType;
        this.status = status;
        this.eligibleCount = eligibleCount;
        this.sentCount = sentCount;
        this.skippedCount = skippedCount;
        this.failedCount = failedCount;
        this.triggeredBy = triggeredBy;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
    }

    public Long getId() {
        return id;
    }

    public String getRunType() {
        return runType;
    }

    public String getStatus() {
        return status;
    }

    public int getEligibleCount() {
        return eligibleCount;
    }

    public int getSentCount() {
        return sentCount;
    }

    public int getSkippedCount() {
        return skippedCount;
    }

    public int getFailedCount() {
        return failedCount;
    }

    public String getTriggeredBy() {
        return triggeredBy;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }
}
