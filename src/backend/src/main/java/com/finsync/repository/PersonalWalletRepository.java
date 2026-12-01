package com.finsync.repository;

import com.finsync.entity.PersonalWallet;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PersonalWalletRepository extends JpaRepository<PersonalWallet, UUID> {

    List<PersonalWallet> findByUser_IdOrderByCreatedAtAsc(UUID userId);

    List<PersonalWallet> findByUser_IdAndArchivedAtIsNullOrderByCreatedAtAsc(UUID userId);

    Optional<PersonalWallet> findByIdAndUser_Id(UUID id, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from PersonalWallet w where w.id = :id and w.user.id = :userId")
    Optional<PersonalWallet> findByIdAndUserIdForUpdate(@Param("id") UUID id, @Param("userId") UUID userId);
}
