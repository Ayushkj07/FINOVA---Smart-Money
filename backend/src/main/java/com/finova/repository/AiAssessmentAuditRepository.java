package com.finova.repository;

import com.finova.entity.AiAssessmentAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AiAssessmentAuditRepository extends JpaRepository<AiAssessmentAudit, Long> {
    List<AiAssessmentAudit> findTop20ByUserIdOrderByCreatedAtDesc(Long userId);
    List<AiAssessmentAudit> findTop50ByOrderByCreatedAtDesc();
}
