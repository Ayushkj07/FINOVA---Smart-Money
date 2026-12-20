package com.finova.repository;

import com.finova.entity.VirtualTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface VirtualTransactionRepository extends JpaRepository<VirtualTransaction, Long> {
    List<VirtualTransaction> findByPortfolioIdOrderByCreatedAtDesc(Long portfolioId);
    void deleteByPortfolioId(Long portfolioId);
}
