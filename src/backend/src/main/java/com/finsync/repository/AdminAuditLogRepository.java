package com.finsync.repository;

import com.finsync.entity.AdminAuditLog;
import com.finsync.entity.enums.AdminAuditAction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLog, UUID> {

    @Query(value = """
            select a from AdminAuditLog a
            join fetch a.adminUser adm
            left join fetch a.targetUser tu
            left join fetch a.category c
            where (:action is null or a.action = :action)
              and (:adminUserId is null or adm.id = :adminUserId)
              and (:targetUserId is null or tu.id = :targetUserId)
              and (:categoryId is null or c.id = :categoryId)
            order by a.createdAt desc, a.id desc
            """,
            countQuery = """
            select count(a) from AdminAuditLog a
            where (:action is null or a.action = :action)
              and (:adminUserId is null or a.adminUser.id = :adminUserId)
              and (:targetUserId is null or a.targetUser.id = :targetUserId)
              and (:categoryId is null or a.category.id = :categoryId)
            """)
    Page<AdminAuditLog> search(@Param("action") AdminAuditAction action,
                               @Param("adminUserId") UUID adminUserId,
                               @Param("targetUserId") UUID targetUserId,
                               @Param("categoryId") UUID categoryId,
                               Pageable pageable);
}
