package com.finova.repository;

import com.finova.entity.FinancialHealthScoreRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FinancialHealthScoreRecordRepository extends JpaRepository<FinancialHealthScoreRecord, Long> {
    List<FinancialHealthScoreRecord> findTop12ByUserIdOrderByCalculatedAtDesc(Long userId);
}
