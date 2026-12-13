package com.finsync.finance.controller;

import com.finsync.finance.dto.TransactionDtos.CategoryListResponse;
import com.finsync.finance.service.CategoryService;
import com.finsync.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    @Operation(operationId = "listCategories")
    public ResponseEntity<CategoryListResponse> list(
        @RequestParam(required = false) String type
    ) {
        return ResponseEntity.ok(categoryService.list(CurrentUser.currentUserId(), type));
    }
}
