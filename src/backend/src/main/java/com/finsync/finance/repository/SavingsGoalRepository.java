package com.finsync.finance.repository;

import com.finsync.finance.entity.SavingsGoalEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoalEntity, Long> {
    List<SavingsGoalEntity> findByUserIdOrderByIdDesc(Long userId);
    Optional<SavingsGoalEntity> findByIdAndUserId(Long id, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT g FROM SavingsGoalEntity g WHERE g.id = :id AND g.userId = :userId")
    Optional<SavingsGoalEntity> findByIdAndUserIdForUpdate(
        @Param("id") Long id, @Param("userId") Long userId);
}
