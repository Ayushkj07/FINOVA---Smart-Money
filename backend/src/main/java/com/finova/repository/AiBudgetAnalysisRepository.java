package com.finova.repository;

import com.finova.entity.AiBudgetAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiBudgetAnalysisRepository extends JpaRepository<AiBudgetAnalysis, Long> {
    List<AiBudgetAnalysis> findTop10ByUserIdOrderByCreatedAtDesc(Long userId);
}
