package com.finsync.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** Append-only internal transfer between two personal wallets owned by the same user in the same currency. */
@Entity
@Table(name = "wallet_transfers",
        uniqueConstraints = @UniqueConstraint(name = "uk_wallet_transfers_request_id", columnNames = "request_id"),
        indexes = {
                @Index(name = "idx_wallet_transfers_from_date", columnList = "from_wallet_id, transfer_date"),
                @Index(name = "idx_wallet_transfers_to_date", columnList = "to_wallet_id, transfer_date")
        })
@Getter
@Setter
@NoArgsConstructor
public class WalletTransfer extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_wallet_id", nullable = false)
    private PersonalWallet fromWallet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_wallet_id", nullable = false)
    private PersonalWallet toWallet;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "transfer_date", nullable = false)
    private LocalDate transferDate;

    @Column(length = 2000)
    private String note;

    @Column(name = "request_id", nullable = false)
    private UUID requestId;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;
}
