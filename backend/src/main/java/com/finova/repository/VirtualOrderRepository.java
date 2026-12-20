package com.finova.repository;

import com.finova.entity.VirtualOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VirtualOrderRepository extends JpaRepository<VirtualOrder, Long> {
    List<VirtualOrder> findByPortfolioIdOrderByCreatedAtDesc(Long portfolioId);
    List<VirtualOrder> findByPortfolioIdAndStatusOrderByCreatedAtAsc(Long portfolioId, String status);
    void deleteByPortfolioId(Long portfolioId);
}
