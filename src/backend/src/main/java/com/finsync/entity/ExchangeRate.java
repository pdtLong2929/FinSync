package com.finsync.entity;

import com.finsync.entity.enums.CurrencyCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Append-only reference exchange rate record maintained by administrators for display/reference
 * conversion only; personal and group ledgers remain strictly segregated by currency.
 */
@Entity
@Table(name = "exchange_rates",
        indexes = {
                @Index(name = "idx_exchange_rates_pair_effective",
                        columnList = "base_currency, target_currency, effective_at, created_at"),
                @Index(name = "idx_exchange_rates_admin", columnList = "updated_by_admin_id")
        })
@Getter
@Setter
@NoArgsConstructor
public class ExchangeRate extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "base_currency", nullable = false, length = 3)
    private CurrencyCode baseCurrency;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_currency", nullable = false, length = 3)
    private CurrencyCode targetCurrency;

    @Column(name = "rate", precision = 19, scale = 6, nullable = false)
    private BigDecimal rate;

    @Column(name = "source", nullable = false, length = 100)
    private String source = "ADMIN_MANUAL";

    @Column(name = "effective_at", nullable = false)
    private Instant effectiveAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "updated_by_admin_id",
            foreignKey = @ForeignKey(name = "fk_exchange_rates_admin"))
    private User updatedByAdmin;

    @Column(name = "note", length = 500)
    private String note;
}
