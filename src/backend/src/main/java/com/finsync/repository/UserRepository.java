package com.finsync.repository;

import com.finsync.entity.User;
import com.finsync.entity.enums.UserRole;
import com.finsync.entity.enums.UserStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    // Callers must trim/lowercase email before lookup, as registration does.
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    @Query("select u.id from User u where u.email = :email")
    Optional<UUID> findIdByEmail(@Param("email") String email);

    /** Requires a transaction. Lock user before session for account-wide changes. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            select u from User u
            where (:status is null or u.status = :status)
              and (:role is null or u.role = :role)
              and (:searchPattern is null or lower(u.email) like :searchPattern or lower(u.displayName) like :searchPattern)
            order by u.createdAt desc, u.id desc
            """)
    Page<User> searchAdminUsers(@Param("status") UserStatus status,
                                @Param("role") UserRole role,
                                @Param("searchPattern") String searchPattern,
                                Pageable pageable);

    long countByStatus(UserStatus status);

    long countByRole(UserRole role);
}
