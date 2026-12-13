package com.finsync.finance.repository;

import com.finsync.finance.entity.PersonalTransactionEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportRepository extends JpaRepository<PersonalTransactionEntity, Long> {

    @Query(value = """
        SELECT c.id AS "categoryId",
               c.name AS "categoryName",
               COALESCE(SUM(t.amount), 0) AS "total"
        FROM personal_transactions t
        JOIN personal_wallets w ON w.id = t.wallet_id
        JOIN categories c ON c.id = t.category_id
        WHERE w.user_id = :userId
          AND w.currency_code = :currency
          AND t.type = 'EXPENSE'
          AND t.scope = 'PERSONAL'
          AND t.deleted_at IS NULL
          AND t.transaction_date BETWEEN :dateFrom AND :dateTo
          AND (:categoryId = 0 OR c.id = :categoryId)
        GROUP BY c.id, c.name
        ORDER BY SUM(t.amount) DESC, c.id ASC
        """, nativeQuery = true)
    List<CategoryTotalRow> findCategoryTotals(
        @Param("userId") Long userId,
        @Param("currency") String currency,
        @Param("dateFrom") LocalDate dateFrom,
        @Param("dateTo") LocalDate dateTo,
        @Param("categoryId") Long categoryId
    );

    @Query(value = """
        SELECT COALESCE(SUM(t.amount), 0)
        FROM personal_transactions t
        JOIN personal_wallets w ON w.id = t.wallet_id
        WHERE w.user_id = :userId
          AND w.currency_code = :currency
          AND t.type = 'EXPENSE'
          AND t.scope = 'PERSONAL'
          AND t.deleted_at IS NULL
          AND t.transaction_date BETWEEN :dateFrom AND :dateTo
        """, nativeQuery = true)
    BigDecimal sumPersonalExpenses(
        @Param("userId") Long userId,
        @Param("currency") String currency,
        @Param("dateFrom") LocalDate dateFrom,
        @Param("dateTo") LocalDate dateTo
    );

    @Query(value = """
        SELECT TO_CHAR(t.transaction_date, 'YYYY-MM') AS "month",
               COALESCE(SUM(CASE WHEN t.type = 'INCOME' THEN t.amount ELSE 0 END), 0) AS "income",
               COALESCE(SUM(CASE WHEN t.type = 'EXPENSE' THEN t.amount ELSE 0 END), 0) AS "expense"
        FROM personal_transactions t
        JOIN personal_wallets w ON w.id = t.wallet_id
        WHERE w.user_id = :userId
          AND w.currency_code = :currency
          AND t.scope = 'PERSONAL'
          AND t.deleted_at IS NULL
          AND t.transaction_date BETWEEN :dateFrom AND :dateTo
        GROUP BY TO_CHAR(t.transaction_date, 'YYYY-MM')
        ORDER BY TO_CHAR(t.transaction_date, 'YYYY-MM') ASC
        """, nativeQuery = true)
    List<MonthlyTrendRow> findMonthlyTrend(
        @Param("userId") Long userId,
        @Param("currency") String currency,
        @Param("dateFrom") LocalDate dateFrom,
        @Param("dateTo") LocalDate dateTo
    );

    @Query("""
        SELECT tx
        FROM PersonalTransactionEntity tx
        JOIN FETCH tx.wallet w
        JOIN FETCH tx.category c
        WHERE w.userId = :userId
          AND w.currencyCode = :currency
          AND tx.type = 'EXPENSE'
          AND tx.scope = 'PERSONAL'
          AND tx.deletedAt IS NULL
          AND tx.transactionDate >= :dateFrom
          AND tx.transactionDate <= :dateTo
          AND (:categoryId = 0 OR c.id = :categoryId)
        ORDER BY tx.transactionDate DESC, tx.id DESC
        """)
    List<PersonalTransactionEntity> findDrillDownTransactions(
        @Param("userId") Long userId,
        @Param("currency") String currency,
        @Param("dateFrom") LocalDate dateFrom,
        @Param("dateTo") LocalDate dateTo,
        @Param("categoryId") Long categoryId
    );

    interface CategoryTotalRow {
        Long getCategoryId();
        String getCategoryName();
        BigDecimal getTotal();
    }

    interface MonthlyTrendRow {
        String getMonth();
        BigDecimal getIncome();
        BigDecimal getExpense();
    }
}
