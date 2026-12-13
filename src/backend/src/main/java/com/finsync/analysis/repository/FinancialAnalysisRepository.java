package com.finsync.analysis.repository;

import com.finsync.analysis.entity.FinancialAnalysisEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FinancialAnalysisRepository extends JpaRepository<FinancialAnalysisEntity, Long> {
    Optional<FinancialAnalysisEntity> findByIdAndUserId(Long id, Long userId);
    Optional<FinancialAnalysisEntity> findByUserIdAndPlannedMonthAndCurrency(
        Long userId, LocalDate plannedMonth, String currency);
    Optional<FinancialAnalysisEntity> findFirstByUserIdAndPlannedMonthOrderByUpdatedAtDescIdDesc(
        Long userId, LocalDate plannedMonth);

    @Query("""
        SELECT a FROM FinancialAnalysisEntity a
        WHERE a.userId = :userId
          AND (:cursorId = 0 OR a.plannedMonth < :cursorMonth
               OR (a.plannedMonth = :cursorMonth AND a.id < :cursorId))
        ORDER BY a.plannedMonth DESC, a.id DESC
        """)
    List<FinancialAnalysisEntity> findHistoryPage(
        @Param("userId") Long userId, @Param("cursorMonth") LocalDate cursorMonth,
        @Param("cursorId") Long cursorId, Pageable pageable);
}
