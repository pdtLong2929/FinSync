package com.finsync.groups.repository;

import com.finsync.groups.entity.GroupWalletEntity;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupWalletRepository extends JpaRepository<GroupWalletEntity, Long> {

    Optional<GroupWalletEntity> findByGroup_Id(Long groupId);

    @Query(value = """
        SELECT COALESCE(SUM(CASE
            WHEN e.type = 'CONTRIBUTION' THEN e.amount
            WHEN e.type IN ('REFUND', 'EXPENSE') THEN -e.amount
            ELSE 0
        END), 0)
        FROM group_fund_entries e
        WHERE e.group_wallet_id = :walletId
        """, nativeQuery = true)
    BigDecimal computeBalance(@Param("walletId") Long walletId);
}
