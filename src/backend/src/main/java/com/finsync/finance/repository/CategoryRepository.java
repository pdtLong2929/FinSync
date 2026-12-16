package com.finsync.finance.repository;

import com.finsync.finance.entity.CategoryEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<CategoryEntity, Long> {
    List<CategoryEntity> findAllByArchivedAtIsNullOrderByTypeAscNameAsc();

    List<CategoryEntity> findAllByTypeAndArchivedAtIsNullOrderByNameAsc(String type);

    Optional<CategoryEntity> findByIdAndType(Long id, String type);

    List<CategoryEntity> findAllByOrderByTypeAscNameAsc();

    List<CategoryEntity> findAllByTypeOrderByNameAsc(String type);

    @Query(value = """
        SELECT COUNT(*) > 0 FROM categories
        WHERE type = :type AND LOWER(name) = LOWER(:name)
        """, nativeQuery = true)
    boolean existsByTypeAndNameIgnoreCase(@Param("type") String type, @Param("name") String name);

    @Query(value = """
        SELECT (
            (SELECT COUNT(*) FROM personal_transactions WHERE category_id = :categoryId)
            + (SELECT COUNT(*) FROM budgets WHERE category_id = :categoryId)
            + (SELECT COUNT(*) FROM group_expenses WHERE category_id = :categoryId)
        )
        """, nativeQuery = true)
    long countUsageReferences(@Param("categoryId") Long categoryId);
}
