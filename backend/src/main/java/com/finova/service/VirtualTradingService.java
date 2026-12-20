package com.finova.service;

import com.finova.dto.intelligence.IntelligenceDtos.*;

import java.util.List;

public interface VirtualTradingService {
    List<TradingInstrumentDto> searchTradableInstruments(String query, String marketCategory);
    TradingInstrumentDto getQuote(String symbol);
    AccountSummaryDto getAccountSummary(Long userId);
    PortfolioResponse getPortfolio(Long userId);
    List<VirtualOrderDto> listOrders(Long userId);
    List<TransactionDto> getTradeHistory(Long userId);
    PortfolioResponse placeOrder(Long userId, OrderRequest request);
    PortfolioResponse cancelOrder(Long userId, Long orderId);
    PortfolioResponse resetPortfolio(Long userId);
    List<WatchlistDto> addToWatchlist(Long userId, String symbol);
    List<WatchlistDto> removeFromWatchlist(Long userId, String symbol);
    List<LeaderboardEntryDto> getLeaderboard(Long userId);
}
