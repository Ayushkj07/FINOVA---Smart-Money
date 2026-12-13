package com.finova.repository;

import com.finova.entity.MisinformationCheck;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface MisinformationCheckRepository extends JpaRepository<MisinformationCheck, Long> {
    List<MisinformationCheck> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<MisinformationCheck> findByIdAndUserId(Long id, Long userId);
    List<MisinformationCheck> findByUserFlaggedIncorrectTrueOrderByUpdatedAtDesc();
}
