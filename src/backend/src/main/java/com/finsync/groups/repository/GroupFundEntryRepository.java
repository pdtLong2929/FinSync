package com.finsync.groups.repository;

import com.finsync.groups.entity.GroupFundEntryEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GroupFundEntryRepository extends JpaRepository<GroupFundEntryEntity, Long> {

    Optional<GroupFundEntryEntity> findByRequestId(String requestId);

    List<GroupFundEntryEntity> findByGroupWallet_IdOrderByEntryDateDescIdDesc(Long groupWalletId);
}
