package com.finsync.groups.repository;

import com.finsync.groups.entity.GroupEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupRepository extends JpaRepository<GroupEntity, Long> {

    @Query("""
        SELECT DISTINCT g
        FROM GroupEntity g
        JOIN GroupMemberEntity m ON m.group = g
        WHERE m.userId = :userId
          AND m.status = 'ACTIVE'
        ORDER BY g.createdAt DESC, g.id DESC
        """)
    List<GroupEntity> findAllForActiveMember(@Param("userId") Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT g FROM GroupEntity g WHERE g.id = :groupId")
    Optional<GroupEntity> findByIdForUpdate(@Param("groupId") Long groupId);

    @Query(value = "SELECT email FROM users WHERE id = :userId AND status = 'ACTIVE'", nativeQuery = true)
    Optional<String> findActiveUserEmail(@Param("userId") Long userId);
}
