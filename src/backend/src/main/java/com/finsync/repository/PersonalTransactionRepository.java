package com.finsync.repository;

import com.finsync.entity.PersonalTransaction;
import com.finsync.entity.enums.CurrencyCode;
import com.finsync.entity.enums.TransactionScope;
import com.finsync.entity.enums.TransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PersonalTransactionRepository extends JpaRepository<PersonalTransaction, UUID> {

    Optional<PersonalTransaction> findByRequestId(UUID requestId);

    @Query("""
            select t from PersonalTransaction t
            join fetch t.wallet w
            left join fetch t.category
            where t.id = :id and w.user.id = :userId
            """)
    Optional<PersonalTransaction> findByIdAndUserId(@Param("id") UUID id, @Param("userId") UUID userId);

    boolean existsByWallet_Id(UUID walletId);

    @Query("""
            select coalesce(sum(
                case
                    when t.type = com.finsync.entity.enums.TransactionType.INCOME then t.amount
                    else -t.amount
                end
            ), 0)
            from PersonalTransaction t
            where t.wallet.id = :walletId and t.deletedAt is null
            """)
    BigDecimal sumActiveSignedAmountByWalletId(@Param("walletId") UUID walletId);

    @Query("""
            select count(t) > 0 from PersonalTransaction t
            where t.wallet.user.id = :userId
              and t.deletedAt is null
              and t.groupExpense.id = :groupExpenseId
              and (:excludeTxId is null or t.id <> :excludeTxId)
            """)
    boolean existsActiveGroupExpenseLink(@Param("userId") UUID userId,
                                         @Param("groupExpenseId") UUID groupExpenseId,
                                         @Param("excludeTxId") UUID excludeTxId);

    @Query("""
            select count(t) > 0 from PersonalTransaction t
            where t.wallet.user.id = :userId
              and t.deletedAt is null
              and t.settlement.id = :settlementId
              and (:excludeTxId is null or t.id <> :excludeTxId)
            """)
    boolean existsActiveSettlementLink(@Param("userId") UUID userId,
                                       @Param("settlementId") UUID settlementId,
                                       @Param("excludeTxId") UUID excludeTxId);

    @Query("""
            select count(t) > 0 from PersonalTransaction t
            where t.wallet.user.id = :userId
              and t.deletedAt is null
              and t.groupFundEntry.id = :groupFundEntryId
              and (:excludeTxId is null or t.id <> :excludeTxId)
            """)
    boolean existsActiveGroupFundEntryLink(@Param("userId") UUID userId,
                                           @Param("groupFundEntryId") UUID groupFundEntryId,
                                           @Param("excludeTxId") UUID excludeTxId);

    @Query(value = """
            select t from PersonalTransaction t
            join fetch t.wallet w
            left join fetch t.category c
            where w.user.id = :userId
              and t.deletedAt is null
              and (:walletId is null or w.id = :walletId)
              and (:categoryId is null or c.id = :categoryId)
              and (:type is null or t.type = :type)
              and (:scope is null or t.scope = :scope)
              and (cast(:fromDate as date) is null or t.transactionDate >= :fromDate)
              and (cast(:toDate as date) is null or t.transactionDate <= :toDate)
              and (:searchPattern is null or lower(t.title) like :searchPattern or lower(coalesce(t.note, '')) like :searchPattern)
            order by t.transactionDate desc, t.createdAt desc
            """,
            countQuery = """
            select count(t) from PersonalTransaction t
            where t.wallet.user.id = :userId
              and t.deletedAt is null
              and (:walletId is null or t.wallet.id = :walletId)
              and (:categoryId is null or t.category.id = :categoryId)
              and (:type is null or t.type = :type)
              and (:scope is null or t.scope = :scope)
              and (cast(:fromDate as date) is null or t.transactionDate >= :fromDate)
              and (cast(:toDate as date) is null or t.transactionDate <= :toDate)
              and (:searchPattern is null or lower(t.title) like :searchPattern or lower(coalesce(t.note, '')) like :searchPattern)
            """)
    Page<PersonalTransaction> searchActive(@Param("userId") UUID userId,
                                           @Param("walletId") UUID walletId,
                                           @Param("categoryId") UUID categoryId,
                                           @Param("type") TransactionType type,
                                           @Param("scope") TransactionScope scope,
                                           @Param("fromDate") LocalDate fromDate,
                                           @Param("toDate") LocalDate toDate,
                                           @Param("searchPattern") String searchPattern,
                                           Pageable pageable);

    @Query("""
            select coalesce(sum(t.amount), 0) from PersonalTransaction t
            where t.wallet.user.id = :userId
              and t.wallet.currencyCode = :currencyCode
              and t.category.id = :categoryId
              and t.type = com.finsync.entity.enums.TransactionType.EXPENSE
              and t.scope = com.finsync.entity.enums.TransactionScope.PERSONAL
              and t.deletedAt is null
              and t.transactionDate >= :periodStart
              and t.transactionDate <= :periodEnd
            """)
    BigDecimal sumPersonalExpenseForBudget(@Param("userId") UUID userId,
                                           @Param("categoryId") UUID categoryId,
                                           @Param("currencyCode") CurrencyCode currencyCode,
                                           @Param("periodStart") LocalDate periodStart,
                                           @Param("periodEnd") LocalDate periodEnd);

    @Query(value = """
            select t from PersonalTransaction t
            join fetch t.wallet w
            join fetch t.category c
            where w.user.id = :userId
              and w.currencyCode = :currencyCode
              and c.id = :categoryId
              and t.type = com.finsync.entity.enums.TransactionType.EXPENSE
              and t.scope = com.finsync.entity.enums.TransactionScope.PERSONAL
              and t.deletedAt is null
              and t.transactionDate >= :periodStart
              and t.transactionDate <= :periodEnd
            order by t.transactionDate desc, t.createdAt desc
            """,
            countQuery = """
            select count(t) from PersonalTransaction t
            where t.wallet.user.id = :userId
              and t.wallet.currencyCode = :currencyCode
              and t.category.id = :categoryId
              and t.type = com.finsync.entity.enums.TransactionType.EXPENSE
              and t.scope = com.finsync.entity.enums.TransactionScope.PERSONAL
              and t.deletedAt is null
              and t.transactionDate >= :periodStart
              and t.transactionDate <= :periodEnd
            """)
    Page<PersonalTransaction> findPersonalExpensesForBudget(@Param("userId") UUID userId,
                                                            @Param("categoryId") UUID categoryId,
                                                            @Param("currencyCode") CurrencyCode currencyCode,
                                                            @Param("periodStart") LocalDate periodStart,
                                                            @Param("periodEnd") LocalDate periodEnd,
                                                            Pageable pageable);

    @Query("""
            select t from PersonalTransaction t
            join fetch t.wallet w
            join fetch t.category c
            where w.user.id = :userId
              and t.scope = com.finsync.entity.enums.TransactionScope.PERSONAL
              and t.deletedAt is null
              and t.transactionDate >= :fromDate
              and t.transactionDate <= :toDate
              and (:currencyCode is null or w.currencyCode = :currencyCode)
            order by t.transactionDate asc, t.createdAt asc
            """)
    List<PersonalTransaction> findPersonalForReport(@Param("userId") UUID userId,
                                                    @Param("fromDate") LocalDate fromDate,
                                                    @Param("toDate") LocalDate toDate,
                                                    @Param("currencyCode") CurrencyCode currencyCode);

    long countByDeletedAtIsNull();
}
