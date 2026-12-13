package com.finova.repository;

import com.finova.entity.LearningModule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface LearningModuleRepository extends JpaRepository<LearningModule, Long> {
    List<LearningModule> findByIsPublishedTrueOrderByDisplayOrderAsc();
    List<LearningModule> findAllByOrderByDisplayOrderAsc();
    Optional<LearningModule> findBySlug(String slug);
}
