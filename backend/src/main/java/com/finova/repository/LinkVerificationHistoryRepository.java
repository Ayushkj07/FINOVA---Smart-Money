package com.finova.repository;

import com.finova.entity.LinkVerificationHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LinkVerificationHistoryRepository extends JpaRepository<LinkVerificationHistory, Long> {
    List<LinkVerificationHistory> findTop20ByResourceIdOrderByCheckedAtDesc(Long resourceId);
}
