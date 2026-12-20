package com.finova.service;

import java.math.BigDecimal;
import java.time.Instant;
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

    record TradingInstrument(
            String symbol,
            String tradingViewSymbol,
            String exchange,
            String providerSymbol,
            String name,
            String assetType,
            String marketCategory,
            String sector,
            String currency,
            BigDecimal livePrice,
            BigDecimal previousClose,
            BigDecimal changePct,
            String quoteStatus,
            boolean marketOpen,
            boolean delayed,
            String marketStatusNote,
            String dataSource,
            Instant quoteTimestamp,
            boolean executionAllowed
    ) {}

    List<MarketInstrument> listInstruments(String query, String assetType);

    Optional<MarketInstrument> getInstrument(String symbol);

    List<TradingInstrument> listTradingInstruments(String query, String marketCategory);

    Optional<TradingInstrument> getTradingInstrument(String symbol);

    boolean isLiveMarketDataConfigured();

    String getConfiguredProviderName();
}
