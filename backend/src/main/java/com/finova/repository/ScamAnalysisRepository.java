package com.finova.repository;

import com.finova.entity.ScamAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ScamAnalysisRepository extends JpaRepository<ScamAnalysis, Long> {
    List<ScamAnalysis> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<ScamAnalysis> findByIdAndUserId(Long id, Long userId);
}
