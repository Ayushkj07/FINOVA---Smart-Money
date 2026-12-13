package com.finova.repository;

import com.finova.entity.Quiz;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface QuizRepository extends JpaRepository<Quiz, Long> {
    List<Quiz> findByIsPublishedTrueOrderByIdAsc();
    List<Quiz> findByIsAssessmentTrueAndIsPublishedTrueOrderByIdAsc();
    List<Quiz> findByModuleIdAndIsPublishedTrue(Long moduleId);
}
