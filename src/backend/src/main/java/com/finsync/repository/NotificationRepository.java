package com.finsync.repository;

import com.finsync.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    boolean existsByUser_IdAndDedupKey(UUID userId, String dedupKey);

    Optional<Notification> findByIdAndUser_Id(UUID id, UUID userId);

    long countByUser_IdAndReadAtIsNull(UUID userId);

    Page<Notification> findByUser_IdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<Notification> findByUser_IdAndReadAtIsNullOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    @Modifying
    @Query("update Notification n set n.readAt = :now, n.updatedAt = :now where n.user.id = :userId and n.readAt is null")
    int markAllReadByUserId(@Param("userId") UUID userId, @Param("now") Instant now);
}
