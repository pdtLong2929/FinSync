package com.finsync.repository;

import com.finsync.entity.WalletTransfer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletTransferRepository extends JpaRepository<WalletTransfer, UUID> {

    Optional<WalletTransfer> findByRequestId(UUID requestId);

    boolean existsByFromWallet_IdOrToWallet_Id(UUID fromWalletId, UUID toWalletId);

    @Query("select coalesce(sum(t.amount), 0) from WalletTransfer t where t.toWallet.id = :walletId")
    BigDecimal sumIncomingByWalletId(@Param("walletId") UUID walletId);

    @Query("select coalesce(sum(t.amount), 0) from WalletTransfer t where t.fromWallet.id = :walletId")
    BigDecimal sumOutgoingByWalletId(@Param("walletId") UUID walletId);

    @Query("""
            select t from WalletTransfer t
            join fetch t.fromWallet fw
            join fetch t.toWallet tw
            where fw.user.id = :userId
              and (:walletId is null or fw.id = :walletId or tw.id = :walletId)
            order by t.transferDate desc, t.createdAt desc
            """)
    List<WalletTransfer> findByUserIdOrdered(@Param("userId") UUID userId, @Param("walletId") UUID walletId);
}
