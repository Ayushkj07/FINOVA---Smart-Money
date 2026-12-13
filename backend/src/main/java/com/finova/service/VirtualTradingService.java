package com.finova.service;

import com.finova.dto.intelligence.IntelligenceDtos.*;
import com.finova.dto.protection.ProtectionDtos.MarketInstrumentDto;

import java.util.List;

public interface VirtualTradingService {
    List<MarketInstrumentDto> searchTradableInstruments(String query, String assetType);
    PortfolioResponse getPortfolio(Long userId);
    PortfolioResponse placeOrder(Long userId, OrderRequest request);
    PortfolioResponse resetPortfolio(Long userId);
    List<WatchlistDto> addToWatchlist(Long userId, String symbol);
    List<WatchlistDto> removeFromWatchlist(Long userId, String symbol);
    List<LeaderboardEntryDto> getLeaderboard(Long userId);
}
