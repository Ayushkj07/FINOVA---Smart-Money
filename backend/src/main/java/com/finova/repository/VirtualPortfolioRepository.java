package com.finova.repository;

import com.finova.entity.VirtualPortfolio;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface VirtualPortfolioRepository extends JpaRepository<VirtualPortfolio, Long> {
    Optional<VirtualPortfolio> findByUserId(Long userId);
    List<VirtualPortfolio> findAllByOrderByUpdatedAtDesc();
}
