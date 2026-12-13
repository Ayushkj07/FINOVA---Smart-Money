package com.finova.repository;

import com.finova.entity.ScamEvidence;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ScamEvidenceRepository extends JpaRepository<ScamEvidence, Long> {
    List<ScamEvidence> findByScamAnalysisId(Long scamAnalysisId);
}
