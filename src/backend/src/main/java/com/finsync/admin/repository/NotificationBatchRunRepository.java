package com.finsync.admin.repository;

import com.finsync.admin.entity.NotificationBatchRunEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationBatchRunRepository extends JpaRepository<NotificationBatchRunEntity, Long> {
    List<NotificationBatchRunEntity> findTop20ByOrderByStartedAtDescIdDesc();
}
