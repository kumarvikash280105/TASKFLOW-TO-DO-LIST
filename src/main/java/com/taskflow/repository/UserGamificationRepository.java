package com.taskflow.repository;

import com.taskflow.entity.UserGamification;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserGamificationRepository extends JpaRepository<UserGamification, Long> {

    Optional<UserGamification> findByUserId(Long userId);
}
