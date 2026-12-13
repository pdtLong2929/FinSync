package com.finsync.groups.repository;

import com.finsync.groups.entity.GroupExpenseEntity;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupExpenseRepository extends JpaRepository<GroupExpenseEntity, Long> {

    Optional<GroupExpenseEntity> findByRequestId(String requestId);

    @Query("""
        SELECT e
        FROM GroupExpenseEntity e
        JOIN FETCH e.category c
        JOIN FETCH e.createdByMember cm
        LEFT JOIN FETCH e.paidByMember pm
        WHERE e.group.id = :groupId
          AND (:cursorId = 0
               OR e.expenseDate < :cursorDate
               OR (e.expenseDate = :cursorDate AND e.id < :cursorId))
        ORDER BY e.expenseDate DESC, e.id DESC
        """)
    List<GroupExpenseEntity> findPageByGroupId(
        @Param("groupId") Long groupId,
        @Param("cursorDate") LocalDate cursorDate,
        @Param("cursorId") Long cursorId,
        Pageable pageable
    );

    List<GroupExpenseEntity> findByGroup_Id(Long groupId);
}
