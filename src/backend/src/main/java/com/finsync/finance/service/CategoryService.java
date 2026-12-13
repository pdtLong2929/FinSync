package com.finsync.finance.service;

import com.finsync.finance.dto.TransactionDtos.CategoryListResponse;
import com.finsync.finance.dto.TransactionDtos.CategoryResponse;
import com.finsync.finance.dto.TransactionDtos.TransactionType;
import com.finsync.finance.entity.CategoryEntity;
import com.finsync.finance.repository.CategoryRepository;
import com.finsync.finance.repository.WalletRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final WalletRepository walletRepository;

    public CategoryService(CategoryRepository categoryRepository, WalletRepository walletRepository) {
        this.categoryRepository = categoryRepository;
        this.walletRepository = walletRepository;
    }

    @Transactional(readOnly = true)
    public CategoryListResponse list(Long userId, String type) {
        if (userId == null || !walletRepository.isActiveUser(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Active user account required.");
        }
        List<CategoryEntity> categories;
        if (type == null || type.isBlank()) {
            categories = categoryRepository.findAllByArchivedAtIsNullOrderByTypeAscNameAsc();
        } else {
            TransactionType categoryType;
            try {
                categoryType = TransactionType.valueOf(type.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category type must be INCOME or EXPENSE.");
            }
            categories = categoryRepository.findAllByTypeAndArchivedAtIsNullOrderByNameAsc(categoryType.name());
        }
        return new CategoryListResponse(categories.stream().map(CategoryService::toResponse).toList());
    }

    private static CategoryResponse toResponse(CategoryEntity category) {
        return new CategoryResponse(
            category.getId().toString(),
            category.getName(),
            TransactionType.valueOf(category.getType()),
            category.getArchivedAt() != null
        );
    }
}
