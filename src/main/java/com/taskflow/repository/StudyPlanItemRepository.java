package com.taskflow.repository;

import com.taskflow.entity.StudyPlanItem;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyPlanItemRepository extends JpaRepository<StudyPlanItem, Long> {

    Optional<StudyPlanItem> findByIdAndPlanId(Long id, Long planId);
}
