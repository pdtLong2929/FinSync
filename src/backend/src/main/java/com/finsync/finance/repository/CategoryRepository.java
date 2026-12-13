package com.finsync.finance.repository;

import com.finsync.finance.entity.CategoryEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<CategoryEntity, Long> {
    List<CategoryEntity> findAllByArchivedAtIsNullOrderByTypeAscNameAsc();

    List<CategoryEntity> findAllByTypeAndArchivedAtIsNullOrderByNameAsc(String type);

    Optional<CategoryEntity> findByIdAndType(Long id, String type);
}
