package com.finsync.finance.repository;

import com.finsync.finance.entity.PersonalWalletEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface WalletRepository extends JpaRepository<PersonalWalletEntity, Long> {

    @Query(value = """
        SELECT w.id AS "id",
               w.name AS "name",
               w.type AS "type",
               w.currency_code AS "currencyCode",
               w.opening_balance AS "openingBalance",
               w.opening_balance
                   + COALESCE((
                       SELECT SUM(CASE
                           WHEN t.type = 'INCOME' THEN t.amount
                           WHEN t.type = 'EXPENSE' THEN -t.amount
                           ELSE 0
                       END)
                       FROM personal_transactions t
                       WHERE t.wallet_id = w.id AND t.deleted_at IS NULL
                   ), 0)
                   + COALESCE((
                       SELECT SUM(CASE
                           WHEN transfer.to_wallet_id = w.id THEN transfer.amount
                           ELSE -transfer.amount
                       END)
                       FROM wallet_transfers transfer
                       WHERE transfer.to_wallet_id = w.id OR transfer.from_wallet_id = w.id
                   ), 0) AS "balance",
               w.archived_at AS "archivedAt",
               w.version AS "version"
        FROM personal_wallets w
        WHERE w.user_id = :userId
          AND (:includeArchived = TRUE OR w.archived_at IS NULL)
        ORDER BY w.created_at DESC, w.id DESC
        """, nativeQuery = true)
    List<WalletBalanceRow> findBalances(
        @Param("userId") Long userId,
        @Param("includeArchived") boolean includeArchived
    );

    @Query(value = """
        SELECT w.id AS "id",
               w.name AS "name",
               w.type AS "type",
               w.currency_code AS "currencyCode",
               w.opening_balance AS "openingBalance",
               w.opening_balance
                   + COALESCE((
                       SELECT SUM(CASE
                           WHEN t.type = 'INCOME' THEN t.amount
                           WHEN t.type = 'EXPENSE' THEN -t.amount
                           ELSE 0
                       END)
                       FROM personal_transactions t
                       WHERE t.wallet_id = w.id AND t.deleted_at IS NULL
                   ), 0)
                   + COALESCE((
                       SELECT SUM(CASE
                           WHEN transfer.to_wallet_id = w.id THEN transfer.amount
                           ELSE -transfer.amount
                       END)
                       FROM wallet_transfers transfer
                       WHERE transfer.to_wallet_id = w.id OR transfer.from_wallet_id = w.id
                   ), 0) AS "balance",
               w.archived_at AS "archivedAt",
               w.version AS "version"
        FROM personal_wallets w
        WHERE w.user_id = :userId AND w.id = :walletId
        """, nativeQuery = true)
    Optional<WalletBalanceRow> findBalance(
        @Param("userId") Long userId,
        @Param("walletId") Long walletId
    );

    Optional<PersonalWalletEntity> findByIdAndUserId(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT wallet
        FROM PersonalWalletEntity wallet
        WHERE wallet.id = :walletId AND wallet.userId = :userId
        """)
    Optional<PersonalWalletEntity> findByIdAndUserIdForUpdate(
        @Param("walletId") Long walletId,
        @Param("userId") Long userId
    );

    @Query(value = """
        SELECT id FROM users
        WHERE id = :userId AND status = 'ACTIVE'
        FOR UPDATE
        """, nativeQuery = true)
    Optional<Long> lockActiveUser(@Param("userId") Long userId);

    @Query(value = "SELECT EXISTS (SELECT 1 FROM users WHERE id = :userId AND status = 'ACTIVE')",
        nativeQuery = true)
    boolean isActiveUser(@Param("userId") Long userId);

    @Query(value = """
        SELECT COALESCE(SUM(CASE WHEN c.type = 'ALLOCATE' THEN c.amount
                                 WHEN c.type = 'RELEASE' THEN -c.amount ELSE 0 END), 0)
        FROM savings_contributions c
        WHERE c.wallet_id = :walletId
        """, nativeQuery = true)
    BigDecimal computeReservedBalance(@Param("walletId") Long walletId);

    @Query(value = """
        SELECT EXISTS (
            SELECT 1 FROM personal_transactions WHERE wallet_id = :walletId
        ) OR EXISTS (
            SELECT 1 FROM wallet_transfers
            WHERE from_wallet_id = :walletId OR to_wallet_id = :walletId
        )
        """, nativeQuery = true)
    boolean hasLedgerActivity(@Param("walletId") Long walletId);

    @Query(value = """
        SELECT w.currency_code AS "currencyCode",
               t.type AS "type",
               SUM(t.amount) AS "amount"
        FROM personal_transactions t
        JOIN personal_wallets w ON w.id = t.wallet_id
        WHERE w.user_id = :userId
          AND t.scope = 'PERSONAL'
          AND t.deleted_at IS NULL
          AND t.transaction_date BETWEEN :periodStart AND :periodEnd
        GROUP BY w.currency_code, t.type
        """, nativeQuery = true)
    List<PeriodTotalRow> findPeriodTotals(
        @Param("userId") Long userId,
        @Param("periodStart") LocalDate periodStart,
        @Param("periodEnd") LocalDate periodEnd
    );

    @Query(value = "SELECT time_zone FROM users WHERE id = :userId AND status = 'ACTIVE'",
        nativeQuery = true)
    Optional<String> findActiveTimeZone(@Param("userId") Long userId);

    interface WalletBalanceRow {
        Long getId();
        String getName();
        String getType();
        String getCurrencyCode();
        BigDecimal getOpeningBalance();
        BigDecimal getBalance();
        Instant getArchivedAt();
        long getVersion();
    }

    interface PeriodTotalRow {
        String getCurrencyCode();
        String getType();
        BigDecimal getAmount();
    }
}
