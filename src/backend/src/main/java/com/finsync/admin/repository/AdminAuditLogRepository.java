package com.finsync.admin.repository;

import com.finsync.admin.entity.AdminAuditLogEntity;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminAuditLogRepository extends JpaRepository<AdminAuditLogEntity, Long> {
    Page<AdminAuditLogEntity> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    List<AdminAuditLogEntity> findTop10ByTargetUserIdOrderByCreatedAtDescIdDesc(Long targetUserId);
}
