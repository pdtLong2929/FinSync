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
import java.time.LocalDate;

@Entity
@Table(name = "wallet_transfers")
public class WalletTransferEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_wallet_id", nullable = false)
    private PersonalWalletEntity fromWallet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_wallet_id", nullable = false)
    private PersonalWalletEntity toWallet;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "transfer_date", nullable = false)
    private LocalDate transferDate;

    @Column(name = "request_id", nullable = false, length = 128)
    private String requestId;

    @Column(name = "request_hash", nullable = false, length = 255)
    private String requestHash;

    @Version
    @Column(nullable = false)
    private long version;

    protected WalletTransferEntity() {
    }

    public WalletTransferEntity(
        PersonalWalletEntity fromWallet,
        PersonalWalletEntity toWallet,
        BigDecimal amount,
        LocalDate transferDate,
        String requestId,
        String requestHash
    ) {
        this.fromWallet = fromWallet;
        this.toWallet = toWallet;
        this.amount = amount;
        this.transferDate = transferDate;
        this.requestId = requestId;
        this.requestHash = requestHash;
    }

    public Long getId() {
        return id;
    }

    public PersonalWalletEntity getFromWallet() {
        return fromWallet;
    }

    public PersonalWalletEntity getToWallet() {
        return toWallet;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDate getTransferDate() {
        return transferDate;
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
}
