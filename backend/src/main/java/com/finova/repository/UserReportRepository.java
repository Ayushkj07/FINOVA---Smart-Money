package com.finova.repository;

import com.finova.entity.UserReport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface UserReportRepository extends JpaRepository<UserReport, Long> {
    List<UserReport> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<UserReport> findByIdAndUserId(Long id, Long userId);
    List<UserReport> findAllByOrderByCreatedAtDesc();
    long countByStatus(String status);
}
