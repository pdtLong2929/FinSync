package com.finsync.entity;

import com.finsync.entity.enums.AiAnalysisSource;
import com.finsync.entity.enums.CurrencyCode;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Cached monthly AI financial advisor analysis and application history. */
@Entity
@Table(name = "ai_analyses",
        uniqueConstraints = @UniqueConstraint(name = "uk_ai_analyses_user_month", columnNames = {"user_id", "analysis_month"}),
        indexes = @Index(name = "idx_ai_analyses_user_month_desc", columnList = "user_id, analysis_month"))
@Getter
@Setter
@NoArgsConstructor
public class AiAnalysis extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Column(name = "analysis_month", nullable = false, updatable = false)
    private LocalDate analysisMonth;

    @Enumerated(EnumType.STRING)
    @Column(name = "currency_code", nullable = false, length = 3, updatable = false)
    private CurrencyCode currencyCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AiAnalysisSource source;

    @Column(name = "generation_number", nullable = false)
    private Integer generationNumber = 1;

    @Column(name = "schema_version", nullable = false)
    private Integer schemaVersion = 1;

    @Column(name = "limited_history", nullable = false)
    private Boolean limitedHistory = Boolean.FALSE;

    @Column(name = "baseline_month_count", nullable = false)
    private Short baselineMonthCount;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "input_snapshot", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> inputSnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "result", columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> result;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "application_history", columnDefinition = "jsonb", nullable = false)
    private List<Map<String, Object>> applicationHistory = new ArrayList<>();
}
