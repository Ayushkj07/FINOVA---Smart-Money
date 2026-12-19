package com.finova.repository;

import com.finova.entity.FileSecurityScan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FileSecurityScanRepository extends JpaRepository<FileSecurityScan, Long> {
    List<FileSecurityScan> findTop20ByUserIdOrderByScanTimestampDesc(Long userId);
    Optional<FileSecurityScan> findByScanIdAndUserId(String scanId, Long userId);
    Optional<FileSecurityScan> findByScanId(String scanId);
}
