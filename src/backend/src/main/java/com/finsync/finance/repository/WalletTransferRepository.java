package com.finsync.finance.repository;

import com.finsync.finance.entity.WalletTransferEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WalletTransferRepository extends JpaRepository<WalletTransferEntity, Long> {

    Optional<WalletTransferEntity> findByRequestId(String requestId);

    @Query("""
        SELECT transfer
        FROM WalletTransferEntity transfer
        JOIN transfer.fromWallet sourceWallet
        JOIN transfer.toWallet destinationWallet
        WHERE sourceWallet.userId = :userId
          AND (:walletId = 0 OR sourceWallet.id = :walletId OR destinationWallet.id = :walletId)
          AND (:cursorId = 0 OR transfer.transferDate < :cursorDate
               OR (transfer.transferDate = :cursorDate AND transfer.id < :cursorId))
        ORDER BY transfer.transferDate DESC, transfer.id DESC
        """)
    List<WalletTransferEntity> findPage(
        @Param("userId") Long userId,
        @Param("walletId") Long walletId,
        @Param("cursorDate") LocalDate cursorDate,
        @Param("cursorId") Long cursorId,
        Pageable pageable
    );
}
