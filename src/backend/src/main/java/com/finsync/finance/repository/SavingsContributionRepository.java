package com.finsync.finance.repository;

import com.finsync.finance.entity.SavingsContributionEntity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SavingsContributionRepository extends JpaRepository<SavingsContributionEntity, Long> {
    Optional<SavingsContributionEntity> findByRequestId(String requestId);
    List<SavingsContributionEntity> findByGoal_IdOrderByEntryDateDescIdDesc(Long goalId);

    @Query(value = """
        SELECT COALESCE(SUM(CASE WHEN type = 'ALLOCATE' THEN amount
                                 WHEN type = 'RELEASE' THEN -amount ELSE 0 END), 0)
        FROM savings_contributions WHERE goal_id = :goalId
        """, nativeQuery = true)
    BigDecimal computeGoalProgress(@Param("goalId") Long goalId);

    @Query(value = """
        SELECT COALESCE(SUM(CASE WHEN type = 'ALLOCATE' THEN amount
                                 WHEN type = 'RELEASE' THEN -amount ELSE 0 END), 0)
        FROM savings_contributions WHERE wallet_id = :walletId
        """, nativeQuery = true)
    BigDecimal computeReservedByWallet(@Param("walletId") Long walletId);
}
