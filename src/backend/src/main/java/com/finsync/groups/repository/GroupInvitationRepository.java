package com.finsync.groups.repository;

import com.finsync.groups.entity.GroupInvitationEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupInvitationRepository extends JpaRepository<GroupInvitationEntity, Long> {

    @Query("""
        SELECT inv
        FROM GroupInvitationEntity inv
        LEFT JOIN FETCH inv.targetMember
        WHERE inv.group.id = :groupId
        ORDER BY inv.createdAt DESC, inv.id DESC
        """)
    List<GroupInvitationEntity> findByGroupIdOrderByCreatedAtDesc(@Param("groupId") Long groupId);

    Optional<GroupInvitationEntity> findByIdAndGroup_Id(Long invitationId, Long groupId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT inv
        FROM GroupInvitationEntity inv
        JOIN FETCH inv.group g
        LEFT JOIN FETCH inv.targetMember tm
        WHERE inv.tokenHash = :tokenHash
        """)
    Optional<GroupInvitationEntity> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);
}
