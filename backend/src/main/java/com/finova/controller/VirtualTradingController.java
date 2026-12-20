package com.finova.controller;

import com.finova.dto.intelligence.IntelligenceDtos.*;
import com.finova.security.UserPrincipal;
import com.finova.service.VirtualTradingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/trading", "/api/virtual-trading"})
@Tag(name = "Virtual Trading Simulator", description = "TradingView-integrated paper trading engine with ₹1,00,000 balance, market/limit orders, watchlist & leaderboard")
@SecurityRequirement(name = "BearerAuth")
public class VirtualTradingController {

    private final VirtualTradingService tradingService;

    public VirtualTradingController(VirtualTradingService tradingService) {
        this.tradingService = tradingService;
    }

    @GetMapping("/instruments")
    @Operation(summary = "Search TradingView-supported NSE, BSE, US, Index, Forex & Commodity instruments")
    public ResponseEntity<List<TradingInstrumentDto>> searchInstruments(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String assetType) {
        return ResponseEntity.ok(tradingService.searchTradableInstruments(query, assetType));
    }

    @GetMapping("/quotes/{symbol}")
    @Operation(summary = "Fetch honest market quote and provider status for a symbol")
    public ResponseEntity<TradingInstrumentDto> getQuote(@PathVariable String symbol) {
        return ResponseEntity.ok(tradingService.getQuote(symbol));
    }

    @GetMapping("/account")
    @Operation(summary = "Get virtual trading account balance, P&L & market-data provider status")
    public ResponseEntity<AccountSummaryDto> getAccount(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(tradingService.getAccountSummary(userPrincipal.getId()));
    }

    @GetMapping("/portfolio")
    @Operation(summary = "Get virtual portfolio summary, holdings, orders, transactions, watchlist & P&L chart series")
    public ResponseEntity<PortfolioResponse> getPortfolio(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(tradingService.getPortfolio(userPrincipal.getId()));
    }

    @GetMapping("/orders")
    @Operation(summary = "List open and executed virtual paper-trading orders")
    public ResponseEntity<List<VirtualOrderDto>> listOrders(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(tradingService.listOrders(userPrincipal.getId()));
    }

    @PostMapping("/orders")
    @Operation(summary = "Place simulated MARKET, LIMIT, or STOP_LOSS virtual order")
    public ResponseEntity<PortfolioResponse> placeOrder(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody OrderRequest request) {
        return ResponseEntity.ok(tradingService.placeOrder(userPrincipal.getId(), request));
    }

    @DeleteMapping("/orders/{orderId}")
    @Operation(summary = "Cancel an OPEN virtual limit/stop-loss order")
    public ResponseEntity<PortfolioResponse> cancelOrder(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long orderId) {
        return ResponseEntity.ok(tradingService.cancelOrder(userPrincipal.getId(), orderId));
    }

    @GetMapping("/history")
    @Operation(summary = "Get persisted virtual trade execution history")
    public ResponseEntity<List<TransactionDto>> getHistory(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(tradingService.getTradeHistory(userPrincipal.getId()));
    }

    @PostMapping("/reset")
    @Operation(summary = "Reset virtual portfolio back to ₹1,00,000 starting capital")
    public ResponseEntity<PortfolioResponse> resetPortfolio(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(tradingService.resetPortfolio(userPrincipal.getId()));
    }

    @PostMapping("/watchlist")
    @Operation(summary = "Add security symbol to persistent MySQL watchlist")
    public ResponseEntity<List<WatchlistDto>> addWatchlist(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(tradingService.addToWatchlist(userPrincipal.getId(), body.get("symbol")));
    }

    @DeleteMapping("/watchlist/{symbol}")
    @Operation(summary = "Remove security symbol from persistent MySQL watchlist")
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
