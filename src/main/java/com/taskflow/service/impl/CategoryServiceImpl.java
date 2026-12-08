package com.taskflow.service.impl;

import com.taskflow.config.CacheConfig;
import com.taskflow.dto.category.CategoryRequest;
import com.taskflow.dto.category.CategoryResponse;
import com.taskflow.entity.Category;
import com.taskflow.entity.Task;
import com.taskflow.entity.User;
import com.taskflow.entity.enums.ActivityAction;
import com.taskflow.entity.enums.TaskStatus;
import com.taskflow.exception.BadRequestException;
import com.taskflow.exception.ConflictException;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.mapper.TaskFlowMapper;
import com.taskflow.repository.AttachmentRepository;
import com.taskflow.repository.CategoryRepository;
import com.taskflow.repository.NoteRepository;
import com.taskflow.repository.PomodoroSessionRepository;
import com.taskflow.repository.TaskRepository;
import com.taskflow.repository.TaskTemplateRepository;
import com.taskflow.repository.UserRepository;
import com.taskflow.service.ActivityLogService;
import com.taskflow.service.CategoryService;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final NoteRepository noteRepository;
    private final PomodoroSessionRepository pomodoroRepository;
    private final AttachmentRepository attachmentRepository;
    private final TaskTemplateRepository taskTemplateRepository;
    private final ActivityLogService activityLogService;

    public CategoryServiceImpl(
        CategoryRepository categoryRepository,
        TaskRepository taskRepository,
        UserRepository userRepository,
        NoteRepository noteRepository,
        PomodoroSessionRepository pomodoroRepository,
        AttachmentRepository attachmentRepository,
        TaskTemplateRepository taskTemplateRepository,
        ActivityLogService activityLogService
    ) {
        this.categoryRepository = categoryRepository;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.noteRepository = noteRepository;
        this.pomodoroRepository = pomodoroRepository;
        this.attachmentRepository = attachmentRepository;
        this.taskTemplateRepository = taskTemplateRepository;
        this.activityLogService = activityLogService;
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = CacheConfig.CACHE_CATEGORIES, key = "#userId")
    public List<CategoryResponse> getAll(Long userId) {
        List<Category> categories = categoryRepository.findByUserIdOrderByNameAsc(userId);
        List<Task> tasks = taskRepository.findByUserIdOrderBySortOrderAscDueDateAscCreatedAtDesc(userId);
        Map<Long, List<Task>> byCategory = tasks.stream()
            .filter(t -> t.getCategory() != null)
            .collect(Collectors.groupingBy(t -> t.getCategory().getId()));

        return categories.stream().map(c -> {
            List<Task> catTasks = byCategory.getOrDefault(c.getId(), List.of());
            long done = catTasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
            return TaskFlowMapper.toCategoryResponse(c, catTasks.size(), done);
        }).toList();
    }

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheConfig.CACHE_CATEGORIES, key = "#userId"),
        @CacheEvict(cacheNames = CacheConfig.CACHE_ANALYTICS, key = "#userId")
    })
    public CategoryResponse create(Long userId, CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByUserIdAndNameIgnoreCase(userId, name)) {
            throw new ConflictException("Category '" + name + "' already exists.");
        }
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        Category category = new Category();
        category.setUser(user);
        category.setName(name);
        category.setColor(request.color().trim());
        category.setIcon(request.icon().trim());
        category.setDescription(request.description() != null ? request.description().trim() : null);

        Category saved = categoryRepository.save(category);
        activityLogService.log(user, null, ActivityAction.CREATED, "CATEGORY", "Created category '" + saved.getName() + "'");
        return TaskFlowMapper.toCategoryResponse(saved, 0, 0);
    }

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheConfig.CACHE_CATEGORIES, key = "#userId"),
        @CacheEvict(cacheNames = CacheConfig.CACHE_ANALYTICS, key = "#userId")
    })
    public CategoryResponse update(Long userId, Long categoryId, CategoryRequest request) {
        Category category = categoryRepository.findByIdAndUserId(categoryId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Category not found."));

        String name = request.name().trim();
        if (categoryRepository.existsByUserIdAndNameIgnoreCaseAndIdNot(userId, name, categoryId)) {
            throw new ConflictException("Another category named '" + name + "' already exists.");
        }

        category.setName(name);
        category.setColor(request.color().trim());
        category.setIcon(request.icon().trim());
        category.setDescription(request.description() != null ? request.description().trim() : null);

        Category saved = categoryRepository.save(category);
        long total = taskRepository.countByUserIdAndCategoryId(userId, categoryId);
        return TaskFlowMapper.toCategoryResponse(saved, total, 0);
    }

    @Override
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = CacheConfig.CACHE_CATEGORIES, key = "#userId"),
        @CacheEvict(cacheNames = CacheConfig.CACHE_ANALYTICS, key = "#userId")
    })
    public void delete(Long userId, Long categoryId, String mode, Long targetCategoryId) {
        Category category = categoryRepository.findByIdAndUserId(categoryId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Category not found."));

        long taskCount = taskRepository.countByUserIdAndCategoryId(userId, categoryId);
        String resolvedMode = mode == null ? "PREVENT" : mode.trim().toUpperCase();

        if (taskCount > 0) {
            switch (resolvedMode) {
                case "MOVE" -> {
                    if (targetCategoryId == null || targetCategoryId.equals(categoryId)) {
                        throw new BadRequestException("Please select a valid target category to move existing tasks.");
                    }
                    Category target = categoryRepository.findByIdAndUserId(targetCategoryId, userId)
                        .orElseThrow(() -> new ResourceNotFoundException("Target category not found."));
                    taskRepository.reassignCategory(userId, categoryId, target);
                }
                case "UNASSIGN" -> taskRepository.reassignCategory(userId, categoryId, null);
                case "DELETE_TASKS" -> {
                    List<Task> catTasks = taskRepository.findByUserIdOrderBySortOrderAscDueDateAscCreatedAtDesc(userId)
                        .stream()
                        .filter(t -> t.getCategory() != null && t.getCategory().getId().equals(categoryId))
                        .toList();
                    for (Task t : catTasks) {
                        noteRepository.detachTask(t.getId());
                        pomodoroRepository.detachTask(t.getId());
                        attachmentRepository.findByTaskIdAndUserIdOrderByCreatedAtDesc(t.getId(), userId)
                            .forEach(a -> com.taskflow.util.FileStorageUtil.deleteIfExists(a.getStoragePath()));
                    }
                    taskRepository.deleteAll(catTasks);
                }
                default -> throw new ConflictException(
                    "Category '" + category.getName() + "' has " + taskCount + " task(s). Choose how to handle those tasks before deleting."
                );
            }
        }

        User user = category.getUser();
        String catName = category.getName();
        taskTemplateRepository.clearCategory(userId, categoryId);
        categoryRepository.delete(category);
        activityLogService.log(user, null, ActivityAction.DELETED, "CATEGORY", "Deleted category '" + catName + "'");
    }
}
