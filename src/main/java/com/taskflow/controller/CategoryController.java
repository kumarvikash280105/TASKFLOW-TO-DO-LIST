package com.taskflow.controller;

import com.taskflow.dto.category.CategoryRequest;
import com.taskflow.dto.category.CategoryResponse;
import com.taskflow.dto.common.MessageResponse;
import com.taskflow.security.SecurityUtils;
import com.taskflow.service.CategoryService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public ResponseEntity<List<CategoryResponse>> getAll() {
        return ResponseEntity.ok(categoryService.getAll(SecurityUtils.getCurrentUserId()));
    }

    @PostMapping
    public ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(categoryService.create(SecurityUtils.getCurrentUserId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CategoryResponse> update(@PathVariable Long id, @Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.ok(categoryService.update(SecurityUtils.getCurrentUserId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<MessageResponse> delete(
        @PathVariable Long id,
        @RequestParam(defaultValue = "PREVENT") String mode,
        @RequestParam(required = false) Long targetCategoryId
    ) {
        categoryService.delete(SecurityUtils.getCurrentUserId(), id, mode, targetCategoryId);
        return ResponseEntity.ok(new MessageResponse("Category deleted successfully."));
    }
}
