package com.finsync.repository;

import com.finsync.entity.SavingsContribution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SavingsContributionRepository extends JpaRepository<SavingsContribution, UUID> {

    Optional<SavingsContribution> findByRequestId(UUID requestId);

    boolean existsByGoal_Id(UUID goalId);

    boolean existsByWallet_Id(UUID walletId);

    @Query("""
            select coalesce(sum(
                case
                    when c.type = com.finsync.entity.enums.SavingsContributionType.ALLOCATE then c.amount
                    else -c.amount
                end
            ), 0)
            from SavingsContribution c
            where c.wallet.id = :walletId
            """)
    BigDecimal sumNetReservedByWalletId(@Param("walletId") UUID walletId);

    @Query("""
            select coalesce(sum(
                case
                    when c.type = com.finsync.entity.enums.SavingsContributionType.ALLOCATE then c.amount
                    else -c.amount
                end
            ), 0)
            from SavingsContribution c
            where c.goal.id = :goalId
            """)
    BigDecimal sumNetSavedByGoalId(@Param("goalId") UUID goalId);

    @Query("""
            select coalesce(sum(
                case
                    when c.type = com.finsync.entity.enums.SavingsContributionType.ALLOCATE then c.amount
                    else -c.amount
                end
            ), 0)
            from SavingsContribution c
            where c.goal.id = :goalId and c.wallet.id = :walletId
            """)
    BigDecimal sumNetReservedByGoalIdAndWalletId(@Param("goalId") UUID goalId, @Param("walletId") UUID walletId);

    @Query("""
            select c from SavingsContribution c
            join fetch c.wallet w
            where c.goal.id = :goalId
            order by c.entryDate desc, c.createdAt desc
            """)
    List<SavingsContribution> findByGoalIdWithWalletOrderByDateDesc(@Param("goalId") UUID goalId);
}
