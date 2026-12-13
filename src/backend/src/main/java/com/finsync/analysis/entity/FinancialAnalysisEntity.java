package com.finsync.analysis.entity;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "financial_analyses")
public class FinancialAnalysisEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "user_id", nullable = false)
    private Long userId;
    @Column(name = "planned_month", nullable = false)
    private LocalDate plannedMonth;
    @Column(name = "currency_code", nullable = false, length = 3)
    private String currency;
    @Column(nullable = false, length = 16)
    private String source;
    @Column(name = "limited_history", nullable = false)
    private boolean limitedHistory;
    @Column(name = "generation_number", nullable = false)
    private int generationNumber;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "input_snapshot", nullable = false, columnDefinition = "jsonb")
    private JsonNode inputSnapshot;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "result_json", nullable = false, columnDefinition = "jsonb")
    private JsonNode result;
    @Column(name = "data_version", nullable = false, length = 64)
    private String dataVersion;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Version
    @Column(nullable = false)
    private long version;

    protected FinancialAnalysisEntity() {}

    public FinancialAnalysisEntity(Long userId, LocalDate plannedMonth, String currency, String source,
                                   boolean limitedHistory, int generationNumber, JsonNode inputSnapshot,
                                   JsonNode result, String dataVersion, Instant now) {
        this.userId = userId;
        this.plannedMonth = plannedMonth;
        this.currency = currency;
        this.source = source;
        this.limitedHistory = limitedHistory;
        this.generationNumber = generationNumber;
        this.inputSnapshot = inputSnapshot;
        this.result = result;
        this.dataVersion = dataVersion;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void regenerate(String source, boolean limitedHistory, int generationNumber,
                           JsonNode inputSnapshot, JsonNode result, String dataVersion, Instant now) {
        this.source = source;
        this.limitedHistory = limitedHistory;
        this.generationNumber = generationNumber;
        this.inputSnapshot = inputSnapshot;
        this.result = result;
        this.dataVersion = dataVersion;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public LocalDate getPlannedMonth() { return plannedMonth; }
    public String getCurrency() { return currency; }
    public String getSource() { return source; }
    public boolean isLimitedHistory() { return limitedHistory; }
    public int getGenerationNumber() { return generationNumber; }
    public JsonNode getInputSnapshot() { return inputSnapshot; }
    public JsonNode getResult() { return result; }
    public String getDataVersion() { return dataVersion; }
    public Instant getCreatedAt() { return createdAt; }
}
