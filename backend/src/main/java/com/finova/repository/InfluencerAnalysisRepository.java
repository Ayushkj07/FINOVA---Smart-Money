package com.finova.repository;

import com.finova.entity.InfluencerAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface InfluencerAnalysisRepository extends JpaRepository<InfluencerAnalysis, Long> {
    List<InfluencerAnalysis> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<InfluencerAnalysis> findByIdAndUserId(Long id, Long userId);
}
