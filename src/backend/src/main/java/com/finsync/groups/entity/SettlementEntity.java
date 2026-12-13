package com.finsync.groups.entity;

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
@Table(name = "settlements")
public class SettlementEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private GroupEntity group;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payer_member_id", nullable = false)
    private GroupMemberEntity payer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receiver_member_id", nullable = false)
    private GroupMemberEntity receiver;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recorded_by_member_id", nullable = false)
    private GroupMemberEntity recordedBy;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "settlement_date", nullable = false)
    private LocalDate settlementDate;

    @Column(length = 2000)
    private String note;

    @Column(nullable = false, length = 16)
    private String status = "CONFIRMED";

    @Column(name = "request_id", nullable = false, unique = true, length = 128)
    private String requestId;

    @Column(name = "request_hash", nullable = false, length = 255)
    private String requestHash;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected SettlementEntity() {}

    public SettlementEntity(GroupEntity group, GroupMemberEntity payer, GroupMemberEntity receiver,
                            GroupMemberEntity recordedBy, BigDecimal amount, LocalDate settlementDate,
                            String note, String requestId, String requestHash, Instant now) {
        this.group = group;
        this.payer = payer;
        this.receiver = receiver;
        this.recordedBy = recordedBy;
        this.amount = amount;
        this.settlementDate = settlementDate;
        this.note = note;
        this.requestId = requestId;
        this.requestHash = requestHash;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public GroupEntity getGroup() { return group; }
    public GroupMemberEntity getPayer() { return payer; }
    public GroupMemberEntity getReceiver() { return receiver; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getSettlementDate() { return settlementDate; }
    public String getNote() { return note; }
    public String getStatus() { return status; }
    public String getRequestId() { return requestId; }
    public String getRequestHash() { return requestHash; }
}
