package com.finsync.finance.repository;

import com.finsync.finance.entity.BudgetEntity;
import com.finsync.finance.entity.PersonalTransactionEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BudgetRepository extends JpaRepository<BudgetEntity, Long> {

    @Query("""
        SELECT b
        FROM BudgetEntity b
        JOIN FETCH b.category c
        WHERE b.userId = :userId
          AND b.archivedAt IS NULL
          AND (:currency = '' OR b.currencyCode = :currency)
        ORDER BY b.periodStart DESC, b.id DESC
        """)
    List<BudgetEntity> findActiveByUserIdAndOptionalCurrency(
        @Param("userId") Long userId,
        @Param("currency") String currency
    );

    @Query("""
        SELECT b
        FROM BudgetEntity b
        JOIN FETCH b.category c
        WHERE b.id = :budgetId
          AND b.userId = :userId
          AND b.archivedAt IS NULL
        """)
    Optional<BudgetEntity> findActiveByIdAndUserId(
        @Param("budgetId") Long budgetId,
        @Param("userId") Long userId
    );

    Optional<BudgetEntity> findByUserIdAndCategory_IdAndCurrencyCodeAndPeriodTypeAndPeriodStartAndArchivedAtIsNull(
        Long userId,
        Long categoryId,
        String currencyCode,
        String periodType,
        LocalDate periodStart
    );

    @Query("""
        SELECT b
        FROM BudgetEntity b
        JOIN FETCH b.category c
        WHERE b.userId = :userId
          AND c.id = :categoryId
          AND b.currencyCode = :currency
          AND b.archivedAt IS NULL
          AND b.periodStart <= :txDate
          AND b.periodEnd >= :txDate
        """)
    List<BudgetEntity> findMatchingActiveBudgets(
        @Param("userId") Long userId,
        @Param("categoryId") Long categoryId,
        @Param("currency") String currency,
        @Param("txDate") LocalDate txDate
    );

    @Query(value = """
        SELECT COALESCE(SUM(t.amount), 0)
        FROM personal_transactions t
        JOIN personal_wallets w ON w.id = t.wallet_id
        WHERE w.user_id = :userId
          AND t.category_id = :categoryId
          AND w.currency_code = :currency
          AND t.type = 'EXPENSE'
          AND t.scope = 'PERSONAL'
          AND t.deleted_at IS NULL
          AND t.transaction_date BETWEEN :periodStart AND :periodEnd
        """, nativeQuery = true)
    BigDecimal sumPersonalExpenseForBudget(
        @Param("userId") Long userId,
        @Param("categoryId") Long categoryId,
        @Param("currency") String currency,
        @Param("periodStart") LocalDate periodStart,
        @Param("periodEnd") LocalDate periodEnd
    );

    @Query("""
        SELECT tx
        FROM PersonalTransactionEntity tx
        JOIN FETCH tx.wallet w
        JOIN FETCH tx.category c
        WHERE w.userId = :userId
          AND c.id = :categoryId
          AND w.currencyCode = :currency
          AND tx.type = 'EXPENSE'
          AND tx.scope = 'PERSONAL'
          AND tx.deletedAt IS NULL
          AND tx.transactionDate >= :periodStart
          AND tx.transactionDate <= :periodEnd
        ORDER BY tx.transactionDate DESC, tx.id DESC
        """)
    List<PersonalTransactionEntity> findBudgetTransactions(
        @Param("userId") Long userId,
        @Param("categoryId") Long categoryId,
        @Param("currency") String currency,
        @Param("periodStart") LocalDate periodStart,
        @Param("periodEnd") LocalDate periodEnd
    );
}
