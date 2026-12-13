package com.finova.controller;

import com.finova.dto.intelligence.IntelligenceDtos.*;
import com.finova.dto.protection.ProtectionDtos.MarketInstrumentDto;
import com.finova.security.UserPrincipal;
import com.finova.service.VirtualTradingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/trading")
@Tag(name = "Virtual Trading Simulator", description = "Simulated ₹1,00,000 paper trading portfolio, holdings, watchlist & leaderboard")
public class VirtualTradingController {

    private final VirtualTradingService tradingService;

    public VirtualTradingController(VirtualTradingService tradingService) {
        this.tradingService = tradingService;
    }

    @GetMapping("/instruments")
    @Operation(summary = "Search stocks and ETFs available in virtual trading simulator")
    public ResponseEntity<List<MarketInstrumentDto>> searchInstruments(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String assetType) {
        return ResponseEntity.ok(tradingService.searchTradableInstruments(query, assetType));
    }

    @GetMapping("/portfolio")
    @Operation(summary = "Get virtual portfolio summary, holdings, transactions, watchlist, and P&L chart series")
    public ResponseEntity<PortfolioResponse> getPortfolio(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(tradingService.getPortfolio(userPrincipal.getId()));
    }

    @PostMapping("/orders")
    @Operation(summary = "Execute simulated BUY or SELL order")
    public ResponseEntity<PortfolioResponse> placeOrder(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody OrderRequest request) {
        return ResponseEntity.ok(tradingService.placeOrder(userPrincipal.getId(), request));
    }

    @PostMapping("/reset")
    @Operation(summary = "Reset virtual portfolio back to ₹1,00,000 starting capital")
    public ResponseEntity<PortfolioResponse> resetPortfolio(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(tradingService.resetPortfolio(userPrincipal.getId()));
    }

    @PostMapping("/watchlist")
    @Operation(summary = "Add security symbol to watchlist")
    public ResponseEntity<List<WatchlistDto>> addWatchlist(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(tradingService.addToWatchlist(userPrincipal.getId(), body.get("symbol")));
    }

    @DeleteMapping("/watchlist/{symbol}")
    @Operation(summary = "Remove security symbol from watchlist")
    public ResponseEntity<List<WatchlistDto>> removeWatchlist(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable String symbol) {
        return ResponseEntity.ok(tradingService.removeFromWatchlist(userPrincipal.getId(), symbol));
    }

    @GetMapping("/leaderboard")
    @Operation(summary = "Get simulated trading leaderboard ranked by virtual return percentage")
    public ResponseEntity<List<LeaderboardEntryDto>> getLeaderboard(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(tradingService.getLeaderboard(userPrincipal.getId()));
    }
}
