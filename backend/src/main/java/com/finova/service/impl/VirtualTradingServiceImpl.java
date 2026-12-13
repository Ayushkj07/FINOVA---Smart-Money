package com.finova.service.impl;

import com.finova.dto.intelligence.IntelligenceDtos.*;
import com.finova.dto.protection.ProtectionDtos.MarketInstrumentDto;
import com.finova.entity.*;
import com.finova.exception.BadRequestException;
import com.finova.exception.ResourceNotFoundException;
import com.finova.repository.*;
import com.finova.service.MarketDataProvider;
import com.finova.service.VirtualTradingService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class VirtualTradingServiceImpl implements VirtualTradingService {

    private static final BigDecimal STARTING_CAPITAL = new BigDecimal("100000.00");
    private static final String SIMULATION_DISCLAIMER =
            "Virtual Trading Simulator uses ₹1,00,000 simulated capital and clearly labelled educational/sample prices unless a live market API key is configured. Zero real money or exchange orders are executed.";

    private final VirtualPortfolioRepository portfolioRepository;
    private final VirtualHoldingRepository holdingRepository;
    private final VirtualTransactionRepository transactionRepository;
    private final WatchlistItemRepository watchlistRepository;
    private final UserRepository userRepository;
    private final MarketDataProvider marketDataProvider;

    public VirtualTradingServiceImpl(
            VirtualPortfolioRepository portfolioRepository,
            VirtualHoldingRepository holdingRepository,
            VirtualTransactionRepository transactionRepository,
            WatchlistItemRepository watchlistRepository,
            UserRepository userRepository,
            MarketDataProvider marketDataProvider) {
        this.portfolioRepository = portfolioRepository;
        this.holdingRepository = holdingRepository;
        this.transactionRepository = transactionRepository;
        this.watchlistRepository = watchlistRepository;
        this.userRepository = userRepository;
        this.marketDataProvider = marketDataProvider;
    }

    @Override
    public List<MarketInstrumentDto> searchTradableInstruments(String query, String assetType) {
        return marketDataProvider.listInstruments(query, assetType).stream()
                .map(i -> new MarketInstrumentDto(
                        i.symbol(), i.name(), i.assetType(), i.sector(),
                        i.currentPrice(), i.previousClose(), i.changePct(),
                        i.annualizedVolatilityPct(), i.maxDrawdownPct(),
                        i.concentrationNote(), i.dataSource(), i.sampleData()
                ))
                .toList();
    }

    @Override
    @Transactional
    public PortfolioResponse getPortfolio(Long userId) {
        VirtualPortfolio portfolio = getOrCreatePortfolio(userId);
        return buildPortfolioResponse(userId, portfolio);
    }

    @Override
    @Transactional
    public PortfolioResponse placeOrder(Long userId, OrderRequest request) {
        if (request == null || request.symbol() == null || request.symbol().isBlank()) {
            throw new BadRequestException("Select a security symbol to trade.");
        }
        if (request.quantity() <= 0 || request.quantity() > 100000) {
            throw new BadRequestException("Quantity must be between 1 and 100,000 units.");
        }
        String orderType = request.orderType() != null ? request.orderType().trim().toUpperCase(Locale.ROOT) : "";
        if (!"BUY".equals(orderType) && !"SELL".equals(orderType)) {
            throw new BadRequestException("Order type must be BUY or SELL.");
        }

        VirtualPortfolio portfolio = getOrCreatePortfolio(userId);
        MarketDataProvider.MarketInstrument inst = marketDataProvider.getInstrument(request.symbol())
                .orElseThrow(() -> new ResourceNotFoundException("Security not found: " + request.symbol()));

        BigDecimal price = inst.currentPrice();
        BigDecimal totalValue = price.multiply(BigDecimal.valueOf(request.quantity())).setScale(2, RoundingMode.HALF_UP);
        BigDecimal txRealizedPnl = BigDecimal.ZERO;

        if ("BUY".equals(orderType)) {
            if (portfolio.getCashBalance().compareTo(totalValue) < 0) {
                throw new BadRequestException(String.format(
                        "Insufficient virtual cash (Available: ₹%.2f, Required: ₹%.2f).",
                        portfolio.getCashBalance(), totalValue));
            }
            VirtualHolding holding = holdingRepository.findByPortfolioIdAndSymbol(portfolio.getId(), inst.symbol())
                    .orElse(null);
            if (holding == null) {
                holding = new VirtualHolding();
                holding.setPortfolio(portfolio);
                holding.setSymbol(inst.symbol());
                holding.setAssetName(inst.name());
                holding.setQuantity(request.quantity());
                holding.setAverageBuyPrice(price);
            } else {
                int oldQty = holding.getQuantity();
                BigDecimal oldCost = holding.getAverageBuyPrice().multiply(BigDecimal.valueOf(oldQty));
                int newQty = oldQty + request.quantity();
                BigDecimal newAvg = oldCost.add(totalValue).divide(BigDecimal.valueOf(newQty), 2, RoundingMode.HALF_UP);
                holding.setQuantity(newQty);
                holding.setAverageBuyPrice(newAvg);
            }
            holdingRepository.save(holding);
            portfolio.setCashBalance(portfolio.getCashBalance().subtract(totalValue));
            portfolio.setTotalInvested(portfolio.getTotalInvested().add(totalValue));
        } else {
            VirtualHolding holding = holdingRepository.findByPortfolioIdAndSymbol(portfolio.getId(), inst.symbol())
                    .orElseThrow(() -> new BadRequestException("You do not hold any units of " + inst.symbol() + " to sell."));
            if (holding.getQuantity() < request.quantity()) {
                throw new BadRequestException("Insufficient holdings (" + holding.getQuantity() + " units available).");
            }
            BigDecimal costBasis = holding.getAverageBuyPrice().multiply(BigDecimal.valueOf(request.quantity()));
            txRealizedPnl = totalValue.subtract(costBasis).setScale(2, RoundingMode.HALF_UP);

            int remaining = holding.getQuantity() - request.quantity();
            if (remaining == 0) {
                holdingRepository.delete(holding);
            } else {
                holding.setQuantity(remaining);
                holdingRepository.save(holding);
            }
            portfolio.setCashBalance(portfolio.getCashBalance().add(totalValue));
            portfolio.setRealizedPnl(portfolio.getRealizedPnl().add(txRealizedPnl));
            portfolio.setTotalInvested(portfolio.getTotalInvested().subtract(costBasis).max(BigDecimal.ZERO));
        }

        portfolioRepository.save(portfolio);

        VirtualTransaction tx = new VirtualTransaction();
        tx.setPortfolio(portfolio);
        tx.setSymbol(inst.symbol());
        tx.setAssetName(inst.name());
        tx.setOrderType(orderType);
        tx.setQuantity(request.quantity());
        tx.setPrice(price);
        tx.setTotalValue(totalValue);
        tx.setRealizedPnl(txRealizedPnl);
        tx.setDataSource(inst.dataSource());
        transactionRepository.save(tx);

        return buildPortfolioResponse(userId, portfolio);
    }

    @Override
    @Transactional
    public PortfolioResponse resetPortfolio(Long userId) {
        VirtualPortfolio portfolio = getOrCreatePortfolio(userId);
        holdingRepository.deleteByPortfolioId(portfolio.getId());
        portfolio.setCashBalance(STARTING_CAPITAL);
        portfolio.setInitialCapital(STARTING_CAPITAL);
        portfolio.setTotalInvested(BigDecimal.ZERO);
        portfolio.setRealizedPnl(BigDecimal.ZERO);
        portfolio.setResetCount((portfolio.getResetCount() != null ? portfolio.getResetCount() : 0) + 1);
        portfolioRepository.save(portfolio);
        return buildPortfolioResponse(userId, portfolio);
    }

    @Override
    @Transactional
    public List<WatchlistDto> addToWatchlist(Long userId, String symbol) {
        User user = getUser(userId);
        MarketDataProvider.MarketInstrument inst = marketDataProvider.getInstrument(symbol)
                .orElseThrow(() -> new ResourceNotFoundException("Security symbol not found: " + symbol));
        if (watchlistRepository.findByUserIdAndSymbol(userId, inst.symbol()).isEmpty()) {
            WatchlistItem item = new WatchlistItem();
            item.setUser(user);
            item.setSymbol(inst.symbol());
            item.setAssetName(inst.name());
            item.setAssetType(inst.assetType());
            watchlistRepository.save(item);
        }
        return loadWatchlist(userId);
    }

    @Override
    @Transactional
    public List<WatchlistDto> removeFromWatchlist(Long userId, String symbol) {
        if (symbol != null && !symbol.isBlank()) {
            watchlistRepository.deleteByUserIdAndSymbol(userId, symbol.trim().toUpperCase(Locale.ROOT));
        }
        return loadWatchlist(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaderboardEntryDto> getLeaderboard(Long userId) {
        List<VirtualPortfolio> portfolios = portfolioRepository.findAllByOrderByUpdatedAtDesc();
        List<LeaderboardEntryDto> raw = new ArrayList<>();
        for (VirtualPortfolio p : portfolios) {
            BigDecimal holdingsVal = computeHoldingsMarketValue(p.getId());
            BigDecimal totalVal = p.getCashBalance().add(holdingsVal);
            BigDecimal retPct = p.getInitialCapital().compareTo(BigDecimal.ZERO) > 0
                    ? totalVal.subtract(p.getInitialCapital()).divide(p.getInitialCapital(), 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            int txCount = transactionRepository.findByPortfolioIdOrderByCreatedAtDesc(p.getId()).size();
            String firstName = p.getUser().getFullName() != null && !p.getUser().getFullName().isBlank()
                    ? p.getUser().getFullName().split("\\s+")[0]
                    : "Trader";
            boolean isMe = p.getUser().getId().equals(userId);
            raw.add(new LeaderboardEntryDto(0, isMe ? firstName + " (You)" : firstName + " #" + p.getUser().getId(),
                    totalVal.setScale(2, RoundingMode.HALF_UP), retPct, txCount, isMe));
        }
        raw.sort((a, b) -> b.totalReturnPct().compareTo(a.totalReturnPct()));
        List<LeaderboardEntryDto> ranked = new ArrayList<>();
        for (int i = 0; i < Math.min(raw.size(), 20); i++) {
            LeaderboardEntryDto e = raw.get(i);
            ranked.add(new LeaderboardEntryDto(i + 1, e.displayName(), e.totalPortfolioValue(),
                    e.totalReturnPct(), e.tradeCount(), e.currentUser()));
        }
        return ranked;
    }

    private VirtualPortfolio getOrCreatePortfolio(Long userId) {
        return portfolioRepository.findByUserId(userId).orElseGet(() -> {
            VirtualPortfolio vp = new VirtualPortfolio();
            vp.setUser(getUser(userId));
            vp.setCashBalance(STARTING_CAPITAL);
            vp.setInitialCapital(STARTING_CAPITAL);
            return portfolioRepository.save(vp);
        });
    }

    private BigDecimal computeHoldingsMarketValue(Long portfolioId) {
        BigDecimal total = BigDecimal.ZERO;
        for (VirtualHolding h : holdingRepository.findByPortfolioIdOrderBySymbolAsc(portfolioId)) {
            BigDecimal price = marketDataProvider.getInstrument(h.getSymbol())
                    .map(MarketDataProvider.MarketInstrument::currentPrice)
                    .orElse(h.getAverageBuyPrice());
            total = total.add(price.multiply(BigDecimal.valueOf(h.getQuantity())));
        }
        return total;
    }

    private PortfolioResponse buildPortfolioResponse(Long userId, VirtualPortfolio p) {
        List<VirtualHolding> rawHoldings = holdingRepository.findByPortfolioIdOrderBySymbolAsc(p.getId());
        List<HoldingDto> holdingDtos = new ArrayList<>();
        BigDecimal holdingsValue = BigDecimal.ZERO;
        BigDecimal unrealizedPnl = BigDecimal.ZERO;

        for (VirtualHolding h : rawHoldings) {
            Optional<MarketDataProvider.MarketInstrument> instOpt = marketDataProvider.getInstrument(h.getSymbol());
            BigDecimal currentPrice = instOpt.map(MarketDataProvider.MarketInstrument::currentPrice).orElse(h.getAverageBuyPrice());
            String assetType = instOpt.map(MarketDataProvider.MarketInstrument::assetType).orElse("STOCK");
            String source = instOpt.map(MarketDataProvider.MarketInstrument::dataSource).orElse("Sample Dataset");
            boolean isSample = instOpt.map(MarketDataProvider.MarketInstrument::sampleData).orElse(true);

            BigDecimal invested = h.getAverageBuyPrice().multiply(BigDecimal.valueOf(h.getQuantity())).setScale(2, RoundingMode.HALF_UP);
            BigDecimal mktVal = currentPrice.multiply(BigDecimal.valueOf(h.getQuantity())).setScale(2, RoundingMode.HALF_UP);
            BigDecimal pnl = mktVal.subtract(invested).setScale(2, RoundingMode.HALF_UP);
            BigDecimal pnlPct = invested.compareTo(BigDecimal.ZERO) > 0
                    ? pnl.divide(invested, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            holdingsValue = holdingsValue.add(mktVal);
            unrealizedPnl = unrealizedPnl.add(pnl);
            holdingDtos.add(new HoldingDto(
                    h.getSymbol(), h.getAssetName(), assetType, h.getQuantity(),
                    h.getAverageBuyPrice(), currentPrice, mktVal, invested, pnl, pnlPct, source, isSample
            ));
        }

        List<TransactionDto> txDtos = transactionRepository.findByPortfolioIdOrderByCreatedAtDesc(p.getId()).stream()
                .map(t -> new TransactionDto(t.getId(), t.getSymbol(), t.getAssetName(), t.getOrderType(),
                        t.getQuantity(), t.getPrice(), t.getTotalValue(), t.getRealizedPnl(), t.getDataSource(), t.getCreatedAt()))
                .toList();

        BigDecimal totalValue = p.getCashBalance().add(holdingsValue).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalPnl = totalValue.subtract(p.getInitialCapital()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalReturnPct = p.getInitialCapital().compareTo(BigDecimal.ZERO) > 0
                ? totalPnl.divide(p.getInitialCapital(), 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<PerformancePointDto> series = buildPerformanceSeries(p.getInitialCapital(), totalValue, txDtos);

        return new PortfolioResponse(
                p.getCashBalance().setScale(2, RoundingMode.HALF_UP),
                p.getInitialCapital().setScale(2, RoundingMode.HALF_UP),
                holdingsValue.setScale(2, RoundingMode.HALF_UP),
                totalValue,
                unrealizedPnl.setScale(2, RoundingMode.HALF_UP),
                p.getRealizedPnl().setScale(2, RoundingMode.HALF_UP),
                totalPnl,
                totalReturnPct,
                p.getResetCount() != null ? p.getResetCount() : 0,
                holdingDtos,
                txDtos,
                loadWatchlist(userId),
                series,
                SIMULATION_DISCLAIMER
        );
    }

    private List<PerformancePointDto> buildPerformanceSeries(BigDecimal initialCapital, BigDecimal currentValue, List<TransactionDto> txs) {
        List<PerformancePointDto> points = new ArrayList<>();
        points.add(new PerformancePointDto("Start", initialCapital, initialCapital));
        List<TransactionDto> chronological = new ArrayList<>(txs);
        Collections.reverse(chronological);
        BigDecimal runningVal = initialCapital;
        int idx = 1;
        for (TransactionDto tx : chronological) {
            if ("SELL".equals(tx.orderType()) && tx.realizedPnl() != null) {
                runningVal = runningVal.add(tx.realizedPnl());
            }
            points.add(new PerformancePointDto("Trade " + idx++, runningVal.setScale(2, RoundingMode.HALF_UP), initialCapital));
        }
        points.add(new PerformancePointDto("Current", currentValue, initialCapital));
        return points;
    }

    private List<WatchlistDto> loadWatchlist(Long userId) {
        return watchlistRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(w -> {
                    Optional<MarketDataProvider.MarketInstrument> instOpt = marketDataProvider.getInstrument(w.getSymbol());
                    BigDecimal price = instOpt.map(MarketDataProvider.MarketInstrument::currentPrice).orElse(BigDecimal.ZERO);
                    BigDecimal chg = instOpt.map(MarketDataProvider.MarketInstrument::changePct).orElse(BigDecimal.ZERO);
                    boolean sample = instOpt.map(MarketDataProvider.MarketInstrument::sampleData).orElse(true);
                    return new WatchlistDto(w.getId(), w.getSymbol(), w.getAssetName(), w.getAssetType(), price, chg, sample);
                })
                .toList();
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
