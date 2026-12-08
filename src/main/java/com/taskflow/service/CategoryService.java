package com.taskflow.service;

import com.taskflow.dto.category.CategoryRequest;
import com.taskflow.dto.category.CategoryResponse;
import java.util.List;

public interface CategoryService {

    List<CategoryResponse> getAll(Long userId);

    CategoryResponse create(Long userId, CategoryRequest request);

    CategoryResponse update(Long userId, Long categoryId, CategoryRequest request);

    void delete(Long userId, Long categoryId, String mode, Long targetCategoryId);
}
