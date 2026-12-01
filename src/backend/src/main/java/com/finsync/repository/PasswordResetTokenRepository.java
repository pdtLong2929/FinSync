package com.finsync.repository;

import com.finsync.entity.PasswordResetToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, UUID> {

    interface TokenIdentity {
        UUID getId();
        UUID getUserId();
    }

    @Query("select t.id as id, t.user.id as userId from PasswordResetToken t where t.tokenHash = :hash")
    Optional<TokenIdentity> findIdentityByTokenHash(@Param("hash") String hash);

    /** Requires a transaction; acquire the user lock first when both are needed. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from PasswordResetToken t where t.id = :id")
    Optional<PasswordResetToken> findByIdForUpdate(@Param("id") UUID id);

    List<PasswordResetToken> findAllByUser_IdAndConsumedAtIsNullAndRevokedAtIsNull(UUID userId);
}
