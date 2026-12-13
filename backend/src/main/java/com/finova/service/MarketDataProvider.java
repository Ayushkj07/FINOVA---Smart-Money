package com.finova.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface MarketDataProvider {

    record HistoricalPoint(String period, BigDecimal price) {}

    record MarketInstrument(
            String symbol,
            String name,
            String assetType,
            String sector,
            BigDecimal currentPrice,
            BigDecimal previousClose,
            BigDecimal changePct,
            BigDecimal annualizedVolatilityPct,
            BigDecimal maxDrawdownPct,
            String concentrationNote,
            String dataSource,
            boolean sampleData,
            List<HistoricalPoint> history
    ) {}

    List<MarketInstrument> listInstruments(String query, String assetType);

    Optional<MarketInstrument> getInstrument(String symbol);
}
