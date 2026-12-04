package com.finsync.repository;

import com.finsync.entity.Budget;
import com.finsync.entity.enums.BudgetPeriodType;
import com.finsync.entity.enums.CurrencyCode;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BudgetRepository extends JpaRepository<Budget, UUID> {

    @Query("select b from Budget b join fetch b.category where b.id = :id and b.user.id = :userId")
    Optional<Budget> findByIdAndUserId(@Param("id") UUID id, @Param("userId") UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Budget b join fetch b.category where b.id = :id and b.user.id = :userId")
    Optional<Budget> findByIdAndUserIdForUpdate(@Param("id") UUID id, @Param("userId") UUID userId);

    @Query("""
            select b from Budget b
            join fetch b.category c
            where b.user.id = :userId
              and (:currencyCode is null or b.currencyCode = :currencyCode)
              and (:periodType is null or b.periodType = :periodType)
              and (cast(:activeOn as date) is null or (b.periodStart <= :activeOn and b.periodEnd >= :activeOn))
              and (:includeArchived = true or b.archivedAt is null)
            order by b.periodStart desc, b.createdAt desc
            """)
    List<Budget> findFiltered(@Param("userId") UUID userId,
                              @Param("currencyCode") CurrencyCode currencyCode,
                              @Param("periodType") BudgetPeriodType periodType,
                              @Param("activeOn") LocalDate activeOn,
                              @Param("includeArchived") boolean includeArchived);

    boolean existsByUser_IdAndCategory_IdAndCurrencyCodeAndPeriodTypeAndPeriodStart(
            UUID userId,
            UUID categoryId,
            CurrencyCode currencyCode,
            BudgetPeriodType periodType,
            LocalDate periodStart
    );

    @Query("""
            select b from Budget b
            join fetch b.category c
            where b.user.id = :userId
              and b.category.id = :categoryId
              and b.currencyCode = :currencyCode
              and b.archivedAt is null
              and b.periodStart <= :txDate
              and b.periodEnd >= :txDate
            """)
    List<Budget> findActiveMatchingBudgets(@Param("userId") UUID userId,
                                           @Param("categoryId") UUID categoryId,
                                           @Param("currencyCode") CurrencyCode currencyCode,
                                           @Param("txDate") LocalDate txDate);

    @Query("""
            select b from Budget b
            join fetch b.category c
            where b.user.id = :userId
              and b.currencyCode = :currencyCode
              and b.periodType = com.finsync.entity.enums.BudgetPeriodType.MONTHLY
              and b.periodStart = :periodStart
            """)
    List<Budget> findMonthlyBudgetsForMonth(@Param("userId") UUID userId,
                                            @Param("currencyCode") CurrencyCode currencyCode,
                                            @Param("periodStart") LocalDate periodStart);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select b from Budget b
            join fetch b.category c
            where b.user.id = :userId
              and b.category.id = :categoryId
              and b.currencyCode = :currencyCode
              and b.periodType = :periodType
              and b.periodStart = :periodStart
            """)
    Optional<Budget> findByUniquePeriodForUpdate(@Param("userId") UUID userId,
                                                 @Param("categoryId") UUID categoryId,
                                                 @Param("currencyCode") CurrencyCode currencyCode,
                                                 @Param("periodType") BudgetPeriodType periodType,
                                                 @Param("periodStart") LocalDate periodStart);
}
