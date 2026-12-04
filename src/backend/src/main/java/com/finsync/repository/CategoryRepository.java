package com.finsync.repository;

import com.finsync.entity.Category;
import com.finsync.entity.enums.CategoryType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {
    List<Category> findByArchivedAtIsNullOrderByTypeAscNameAsc();
    List<Category> findByTypeAndArchivedAtIsNullOrderByNameAsc(CategoryType type);

    List<Category> findAllByOrderByTypeAscNameAsc();
    List<Category> findByTypeOrderByNameAsc(CategoryType type);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Category c where c.id = :id")
    Optional<Category> findByIdForUpdate(@Param("id") UUID id);

    boolean existsByTypeAndNameIgnoreCase(CategoryType type, String name);
    boolean existsByTypeAndNameIgnoreCaseAndIdNot(CategoryType type, String name, UUID id);

    long countByArchivedAtIsNull();
    long countByArchivedAtIsNotNull();
}
