package com.finsync.finance.repository;

import com.finsync.finance.entity.NotificationEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<NotificationEntity, Long> {

    boolean existsByUserIdAndDedupKey(Long userId, String dedupKey);

    Optional<NotificationEntity> findByIdAndUserId(Long id, Long userId);

    List<NotificationEntity> findByUserIdOrderByCreatedAtDescIdDesc(
        Long userId,
        Pageable pageable
    );

    @Query("""
        SELECT n
        FROM NotificationEntity n
        WHERE n.userId = :userId
          AND (
            n.createdAt < :cursorCreatedAt
            OR (n.createdAt = :cursorCreatedAt AND n.id < :cursorId)
          )
        ORDER BY n.createdAt DESC, n.id DESC
        """)
    List<NotificationEntity> findPageAfter(
        @Param("userId") Long userId,
        @Param("cursorCreatedAt") java.time.Instant cursorCreatedAt,
        @Param("cursorId") Long cursorId,
        Pageable pageable
    );

    @Modifying
    @Query(value = """
        INSERT INTO notifications (user_id, type, title, body, budget_id, dedup_key)
        VALUES (:userId, :type, :title, :body, :budgetId, :dedupKey)
        ON CONFLICT (user_id, dedup_key) DO NOTHING
        """, nativeQuery = true)
    int insertIfAbsent(
        @Param("userId") Long userId,
        @Param("type") String type,
        @Param("title") String title,
        @Param("body") String body,
        @Param("budgetId") Long budgetId,
        @Param("dedupKey") String dedupKey
    );

    @Modifying
    @Query(value = """
        INSERT INTO notifications (user_id, type, title, body, group_id, dedup_key)
        VALUES (:userId, :type, :title, :body, :groupId, :dedupKey)
        ON CONFLICT (user_id, dedup_key) DO NOTHING
        """, nativeQuery = true)
    int insertGroupNotificationIfAbsent(
        @Param("userId") Long userId,
        @Param("type") String type,
        @Param("title") String title,
        @Param("body") String body,
        @Param("groupId") Long groupId,
        @Param("dedupKey") String dedupKey
    );

    @Modifying
    @Query(value = """
        UPDATE notifications
        SET read_at = COALESCE(read_at, CURRENT_TIMESTAMP),
            updated_at = CURRENT_TIMESTAMP,
            version = version + 1
        WHERE id = :id AND user_id = :userId
        """, nativeQuery = true)
    int markReadForUser(@Param("id") Long id, @Param("userId") Long userId);
}
