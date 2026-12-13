package com.finova.repository;

import com.finova.entity.InvestmentRiskReport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface InvestmentRiskReportRepository extends JpaRepository<InvestmentRiskReport, Long> {
    List<InvestmentRiskReport> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<InvestmentRiskReport> findByIdAndUserId(Long id, Long userId);
}
