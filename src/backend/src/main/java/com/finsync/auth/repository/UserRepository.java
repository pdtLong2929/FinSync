package com.finsync.auth.repository;

import com.finsync.auth.entity.UserEntity;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<UserEntity, Long> {
    Optional<UserEntity> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByStatus(String status);

    @Query("""
        SELECT u
        FROM UserEntity u
        WHERE (:status IS NULL OR u.status = :status)
          AND (
            :pattern IS NULL
            OR LOWER(u.email) LIKE :pattern
            OR LOWER(COALESCE(u.displayName, '')) LIKE :pattern
          )
        """)
    Page<UserEntity> searchAdminUsers(
        @Param("status") String status,
        @Param("pattern") String pattern,
        Pageable pageable
    );
}
