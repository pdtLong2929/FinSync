package com.finsync.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Receipt image attachment metadata referencing object storage without storing binary blobs in SQL. */
@Entity
@Table(name = "transaction_attachments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_transaction_attachments_storage_key", columnNames = "storage_key"),
                @UniqueConstraint(name = "uk_transaction_attachments_tx_order", columnNames = {"transaction_id", "sort_order"})
        })
@Getter
@Setter
@NoArgsConstructor
public class TransactionAttachment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false)
    private PersonalTransaction transaction;

    @Column(name = "storage_key", nullable = false, length = 512)
    private String storageKey;

    @Column(name = "original_name", nullable = false, length = 255)
    private String originalName;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private Long sizeBytes;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;
}
