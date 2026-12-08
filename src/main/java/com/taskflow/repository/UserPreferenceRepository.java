package com.taskflow.repository;

import com.taskflow.entity.UserPreference;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserPreferenceRepository extends JpaRepository<UserPreference, Long> {

    Optional<UserPreference> findByUserId(Long userId);

    Optional<UserPreference> findByCalendarFeedToken(String calendarFeedToken);
}
