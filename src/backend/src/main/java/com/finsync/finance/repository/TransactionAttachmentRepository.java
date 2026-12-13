package com.finsync.finance.repository;

import com.finsync.finance.entity.TransactionAttachmentEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionAttachmentRepository extends JpaRepository<TransactionAttachmentEntity, Long> {

    List<TransactionAttachmentEntity> findAllByTransaction_IdOrderBySortOrderAsc(Long transactionId);

    Optional<TransactionAttachmentEntity> findByIdAndTransaction_Id(Long id, Long transactionId);

    @Query("SELECT MAX(attachment.sortOrder) FROM TransactionAttachmentEntity attachment "
        + "WHERE attachment.transaction.id = :transactionId")
    Integer findMaximumSortOrder(@Param("transactionId") Long transactionId);
}
