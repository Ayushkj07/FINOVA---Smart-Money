package com.finova.repository;

import com.finova.entity.LearningProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface LearningProgressRepository extends JpaRepository<LearningProgress, Long> {
    List<LearningProgress> findByUserIdOrderByUpdatedAtDesc(Long userId);
    Optional<LearningProgress> findByUserIdAndModuleId(Long userId, Long moduleId);
    long countByUserIdAndStatus(Long userId, String status);
}
