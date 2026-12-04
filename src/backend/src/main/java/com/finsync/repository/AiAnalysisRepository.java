package com.finsync.repository;

import com.finsync.entity.AiAnalysis;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AiAnalysisRepository extends JpaRepository<AiAnalysis, UUID> {

    List<AiAnalysis> findByUser_IdOrderByAnalysisMonthDesc(UUID userId);

    Optional<AiAnalysis> findByUser_IdAndAnalysisMonth(UUID userId, LocalDate analysisMonth);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AiAnalysis a where a.id = :id and a.user.id = :userId")
    Optional<AiAnalysis> findByIdAndUserIdForUpdate(@Param("id") UUID id, @Param("userId") UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from AiAnalysis a where a.user.id = :userId and a.analysisMonth = :analysisMonth")
    Optional<AiAnalysis> findByUserIdAndAnalysisMonthForUpdate(@Param("userId") UUID userId,
                                                               @Param("analysisMonth") LocalDate analysisMonth);
}
