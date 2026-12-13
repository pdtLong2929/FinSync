package com.finsync.groups.repository;

import com.finsync.groups.entity.GroupExpenseSplitEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupExpenseSplitRepository extends JpaRepository<GroupExpenseSplitEntity, Long> {

    @Query("""
        SELECT s
        FROM GroupExpenseSplitEntity s
        JOIN FETCH s.member m
        WHERE s.expense.id = :expenseId
        ORDER BY s.splitOrder ASC, s.id ASC
        """)
    List<GroupExpenseSplitEntity> findByExpenseIdOrdered(@Param("expenseId") Long expenseId);

    @Query("""
        SELECT s
        FROM GroupExpenseSplitEntity s
        JOIN FETCH s.member m
        WHERE s.expense.id IN :expenseIds
        ORDER BY s.expense.id ASC, s.splitOrder ASC, s.id ASC
        """)
    List<GroupExpenseSplitEntity> findByExpenseIdsOrdered(@Param("expenseIds") List<Long> expenseIds);

    @Query("""
        SELECT s
        FROM GroupExpenseSplitEntity s
        JOIN FETCH s.expense e
        JOIN FETCH s.member m
        WHERE e.group.id = :groupId
        """)
    List<GroupExpenseSplitEntity> findByGroupId(@Param("groupId") Long groupId);
}
