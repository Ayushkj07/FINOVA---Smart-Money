package com.finova.repository;

import com.finova.entity.VirtualHolding;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface VirtualHoldingRepository extends JpaRepository<VirtualHolding, Long> {
    List<VirtualHolding> findByPortfolioIdOrderBySymbolAsc(Long portfolioId);
    Optional<VirtualHolding> findByPortfolioIdAndSymbol(Long portfolioId, String symbol);
    void deleteByPortfolioId(Long portfolioId);
}
