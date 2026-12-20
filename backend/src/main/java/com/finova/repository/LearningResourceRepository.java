package com.finova.repository;

import com.finova.entity.LearningResource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LearningResourceRepository extends JpaRepository<LearningResource, Long> {
    List<LearningResource> findByIsActiveTrueOrderByDisplayOrderAscIdAsc();
    List<LearningResource> findAllByOrderByDisplayOrderAscIdAsc();
    Optional<LearningResource> findByUrl(String url);
    boolean existsByUrl(String url);
}
