package com.finsync.repository;

import com.finsync.entity.TransactionAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransactionAttachmentRepository extends JpaRepository<TransactionAttachment, UUID> {

    List<TransactionAttachment> findByTransaction_IdOrderBySortOrderAsc(UUID transactionId);

    List<TransactionAttachment> findByTransaction_IdInOrderBySortOrderAsc(Collection<UUID> transactionIds);

    Optional<TransactionAttachment> findByIdAndTransaction_Id(UUID id, UUID transactionId);

    @Query("select coalesce(max(a.sortOrder), -1) from TransactionAttachment a where a.transaction.id = :txId")
    int findMaxSortOrderByTransactionId(@Param("txId") UUID txId);
}
