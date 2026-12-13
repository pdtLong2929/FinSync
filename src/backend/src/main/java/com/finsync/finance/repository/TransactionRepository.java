package com.finsync.finance.repository;

import com.finsync.finance.entity.PersonalTransactionEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<PersonalTransactionEntity, Long> {

    Optional<PersonalTransactionEntity> findByIdAndWallet_UserId(Long id, Long userId);

    Optional<PersonalTransactionEntity> findByRequestId(String requestId);
    boolean existsBySourceUserIdAndGroupExpense_Id(Long sourceUserId, Long groupExpenseId);
    boolean existsBySourceUserIdAndSettlement_Id(Long sourceUserId, Long settlementId);
    boolean existsBySourceUserIdAndGroupFundEntry_Id(Long sourceUserId, Long groupFundEntryId);

    @Query(value = """
        SELECT t.*
        FROM personal_transactions t
        JOIN personal_wallets w ON w.id = t.wallet_id
        WHERE t.id = :transactionId AND w.user_id = :userId
        FOR UPDATE OF t
        """, nativeQuery = true)
    Optional<PersonalTransactionEntity> findOwnedForUpdate(
        @Param("transactionId") Long transactionId,
        @Param("userId") Long userId
    );

    @Query(value = """
        SELECT id FROM users
        WHERE id = :userId AND status = 'ACTIVE'
        FOR UPDATE
        """, nativeQuery = true)
    Optional<Long> lockActiveUser(@Param("userId") Long userId);

    @Query("""
        SELECT tx
        FROM PersonalTransactionEntity tx
        JOIN tx.wallet wallet
        LEFT JOIN tx.category category
        WHERE wallet.userId = :userId
          AND tx.deletedAt IS NULL
          AND (:query = ''
               OR LOWER(tx.title) LIKE LOWER(CONCAT('%', :query, '%'))
               OR LOWER(COALESCE(tx.note, '')) LIKE LOWER(CONCAT('%', :query, '%')))
          AND (:type = '' OR tx.type = :type)
          AND (:walletId = 0 OR wallet.id = :walletId)
          AND (:categoryId = 0 OR category.id = :categoryId)
          AND tx.transactionDate >= :dateFrom
          AND tx.transactionDate <= :dateTo
          AND tx.amount >= :amountFrom
          AND tx.amount <= :amountTo
          AND (:cursorId = 0
               OR tx.transactionDate < :cursorDate
               OR (tx.transactionDate = :cursorDate AND tx.id < :cursorId))
        ORDER BY tx.transactionDate DESC, tx.id DESC
        """)
    List<PersonalTransactionEntity> findPage(
        @Param("userId") Long userId,
        @Param("query") String query,
        @Param("type") String type,
        @Param("walletId") Long walletId,
        @Param("categoryId") Long categoryId,
        @Param("dateFrom") LocalDate dateFrom,
        @Param("dateTo") LocalDate dateTo,
        @Param("amountFrom") BigDecimal amountFrom,
        @Param("amountTo") BigDecimal amountTo,
        @Param("cursorDate") LocalDate cursorDate,
        @Param("cursorId") Long cursorId,
        Pageable pageable
    );
}
