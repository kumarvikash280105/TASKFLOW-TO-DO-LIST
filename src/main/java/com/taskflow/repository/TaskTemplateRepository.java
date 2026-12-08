package com.taskflow.repository;

import com.taskflow.entity.TaskTemplate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskTemplateRepository extends JpaRepository<TaskTemplate, Long> {

    List<TaskTemplate> findByUserIdOrderByNameAsc(Long userId);

    Optional<TaskTemplate> findByIdAndUserId(Long id, Long userId);

    @Modifying
    @Query("UPDATE TaskTemplate tt SET tt.category = null WHERE tt.user.id = :userId AND tt.category.id = :categoryId")
    int clearCategory(@Param("userId") Long userId, @Param("categoryId") Long categoryId);
}
