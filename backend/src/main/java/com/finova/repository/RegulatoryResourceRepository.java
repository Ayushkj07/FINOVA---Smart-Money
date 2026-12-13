package com.finova.repository;

import com.finova.entity.RegulatoryResource;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RegulatoryResourceRepository extends JpaRepository<RegulatoryResource, Long> {
    List<RegulatoryResource> findByIsActiveTrueOrderByDisplayOrderAsc();
    List<RegulatoryResource> findByCategoryAndIsActiveTrueOrderByDisplayOrderAsc(String category);
}
