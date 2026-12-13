package com.finsync.groups.repository;

import com.finsync.groups.entity.GroupMemberEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupMemberRepository extends JpaRepository<GroupMemberEntity, Long> {

    List<GroupMemberEntity> findByGroup_IdOrderByMemberOrderAscIdAsc(Long groupId);

    Optional<GroupMemberEntity> findByGroup_IdAndUserId(Long groupId, Long userId);

    Optional<GroupMemberEntity> findByIdAndGroup_Id(Long memberId, Long groupId);

    @Query("SELECT COALESCE(MAX(m.memberOrder), -1) FROM GroupMemberEntity m WHERE m.group.id = :groupId")
    int findMaxMemberOrder(@Param("groupId") Long groupId);
}
