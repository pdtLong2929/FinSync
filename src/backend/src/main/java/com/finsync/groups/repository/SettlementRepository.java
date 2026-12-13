package com.finsync.groups.repository;

import com.finsync.groups.entity.SettlementEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SettlementRepository extends JpaRepository<SettlementEntity, Long> {
    Optional<SettlementEntity> findByRequestId(String requestId);

    @Query("""
        SELECT s FROM SettlementEntity s
        JOIN FETCH s.payer p
        JOIN FETCH s.receiver r
        WHERE s.group.id = :groupId
          AND (:cursorId = 0
               OR s.settlementDate < :cursorDate
               OR (s.settlementDate = :cursorDate AND s.id < :cursorId))
        ORDER BY s.settlementDate DESC, s.id DESC
        """)
    List<SettlementEntity> findPageByGroupId(
        @Param("groupId") Long groupId,
        @Param("cursorDate") LocalDate cursorDate,
        @Param("cursorId") Long cursorId,
        Pageable pageable);

    List<SettlementEntity> findByGroup_Id(Long groupId);
}
