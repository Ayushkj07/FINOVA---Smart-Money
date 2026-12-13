package com.finova.repository;

import com.finova.entity.FinancialReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FinancialReportRepository extends JpaRepository<FinancialReport, Long> {
    List<FinancialReport> findByUserIdOrderByGeneratedAtDesc(Long userId);
    Optional<FinancialReport> findByIdAndUserId(Long id, Long userId);
}
