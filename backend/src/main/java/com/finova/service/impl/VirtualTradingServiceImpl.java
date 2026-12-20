package com.finova.service.impl;

import com.finova.dto.intelligence.IntelligenceDtos.*;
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
import java.time.Instant;
import java.util.*;

@Service
public class VirtualTradingServiceImpl implements VirtualTradingService {

    private static final BigDecimal STARTING_CAPITAL = new BigDecimal("100000.00");
    private static final String SIMULATION_DISCLAIMER =
            "Simulated Paper Trading Only: Starting balance ₹1,00,000. TradingView provides interactive charting; FINOVA executes simulated paper orders using only configured market-data quotes and never executes real trades.";

    private final VirtualPortfolioRepository portfolioRepository;
    private final VirtualHoldingRepository holdingRepository;
    private final VirtualTransactionRepository transactionRepository;
    private final VirtualOrderRepository orderRepository;
    private final WatchlistItemRepository watchlistRepository;
    private final UserRepository userRepository;
    private final MarketDataProvider marketDataProvider;

    public VirtualTradingServiceImpl(
            VirtualPortfolioRepository portfolioRepository,
            VirtualHoldingRepository holdingRepository,
            VirtualTransactionRepository transactionRepository,
            VirtualOrderRepository orderRepository,
            WatchlistItemRepository watchlistRepository,
            UserRepository userRepository,
            MarketDataProvider marketDataProvider) {
        this.portfolioRepository = portfolioRepository;
        this.holdingRepository = holdingRepository;
        this.transactionRepository = transactionRepository;
        this.orderRepository = orderRepository;
        this.watchlistRepository = watchlistRepository;
        this.userRepository = userRepository;
        this.marketDataProvider = marketDataProvider;
    }

    @Override
    public List<TradingInstrumentDto> searchTradableInstruments(String query, String marketCategory) {
        return marketDataProvider.listTradingInstruments(query, marketCategory).stream()
                .map(this::toInstrumentDto)
                .toList();
    }

    @Override
    public TradingInstrumentDto getQuote(String symbol) {
        MarketDataProvider.TradingInstrument inst = marketDataProvider.getTradingInstrument(symbol)
                .orElseThrow(() -> new ResourceNotFoundException("Symbol not found in FINOVA supported market catalog: " + symbol));
        return toInstrumentDto(inst);
    }

    @Override
    @Transactional
    public AccountSummaryDto getAccountSummary(Long userId) {
        PortfolioResponse p = getPortfolio(userId);
        return new AccountSummaryDto(
                p.cashBalance(), p.initialCapital(), p.investedAmount(), p.holdingsValue(),
                p.totalPortfolioValue(), p.unrealizedPnl(), p.realizedPnl(),
                p.totalPnl(), p.totalReturnPct(), p.resetCount(),
                p.liveMarketDataConfigured(), p.configuredProviderName(), p.marketDataStatusMessage()
        );
    }

    @Override
    @Transactional
    public PortfolioResponse getPortfolio(Long userId) {
        VirtualPortfolio portfolio = getOrCreatePortfolio(userId);
        evaluateOpenOrders(portfolio);
        return buildPortfolioResponse(userId, portfolio);
    }

    @Override
    @Transactional
    public List<VirtualOrderDto> listOrders(Long userId) {
        VirtualPortfolio portfolio = getOrCreatePortfolio(userId);
        evaluateOpenOrders(portfolio);
        return orderRepository.findByPortfolioIdOrderByCreatedAtDesc(portfolio.getId()).stream()
                .map(this::toOrderDto)
                .toList();
    }

    @Override
    @Transactional
    public List<TransactionDto> getTradeHistory(Long userId) {
        VirtualPortfolio portfolio = getOrCreatePortfolio(userId);
        return transactionRepository.findByPortfolioIdOrderByCreatedAtDesc(portfolio.getId()).stream()
                .map(this::toTxDto)
                .toList();
    }

    @Override
    @Transactional
    public PortfolioResponse placeOrder(Long userId, OrderRequest request) {
        if (request == null || request.symbol() == null || request.symbol().isBlank()) {
            throw new BadRequestException("Instrument symbol is required.");
        }
        if (request.quantity() <= 0 || request.quantity() > 10000) {
            throw new BadRequestException("Order quantity must be between 1 and 10,000.");
        }
        String side = request.orderType() != null ? request.orderType().trim().toUpperCase(Locale.ROOT) : "";
        if (!"BUY".equals(side) && !"SELL".equals(side)) {
            throw new BadRequestException("Order side must be BUY or SELL.");
        }
        String orderKind = request.orderKind() != null && !request.orderKind().isBlank()
                ? request.orderKind().trim().toUpperCase(Locale.ROOT)
                : "MARKET";
        if (!Set.of("MARKET", "LIMIT", "STOP_LOSS").contains(orderKind)) {
            throw new BadRequestException("Order type must be MARKET, LIMIT, or STOP_LOSS.");
        }

        MarketDataProvider.TradingInstrument inst = marketDataProvider.getTradingInstrument(request.symbol())
                .orElseThrow(() -> new BadRequestException("Unknown or unsupported instrument symbol: " + request.symbol()));

        if (!inst.executionAllowed() || inst.livePrice() == null || inst.livePrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Virtual order execution unavailable for " + inst.symbol() + ": " + inst.marketStatusNote());
        }

        VirtualPortfolio portfolio = getOrCreatePortfolio(userId);
        BigDecimal currentPrice = inst.livePrice();

        if ("LIMIT".equals(orderKind) || "STOP_LOSS".equals(orderKind)) {
            BigDecimal triggerPrice = "LIMIT".equals(orderKind) ? request.limitPrice() : request.stopLossPrice();
            if (triggerPrice == null || triggerPrice.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BadRequestException(orderKind + " order requires a valid positive target/limit price.");
            }
            validateOrderPreconditions(portfolio, inst.symbol(), side, request.quantity(), triggerPrice);

            boolean shouldFillNow = ("LIMIT".equals(orderKind) && "BUY".equals(side) && currentPrice.compareTo(triggerPrice) <= 0)
                    || ("LIMIT".equals(orderKind) && "SELL".equals(side) && currentPrice.compareTo(triggerPrice) >= 0)
                    || ("STOP_LOSS".equals(orderKind) && "SELL".equals(side) && currentPrice.compareTo(triggerPrice) <= 0)
                    || ("STOP_LOSS".equals(orderKind) && "BUY".equals(side) && currentPrice.compareTo(triggerPrice) >= 0);

            if (!shouldFillNow) {
                VirtualOrder openOrder = new VirtualOrder();
                openOrder.setPortfolio(portfolio);
                openOrder.setSymbol(inst.symbol());
                openOrder.setExchange(inst.exchange());
                openOrder.setAssetName(inst.name());
                openOrder.setSide(side);
                openOrder.setOrderKind(orderKind);
                openOrder.setQuantity(request.quantity());
                openOrder.setLimitPrice(request.limitPrice());
                openOrder.setStopLossPrice(request.stopLossPrice());
                openOrder.setTargetPrice(request.targetPrice());
                openOrder.setStatus("OPEN");
                openOrder.setQuoteSource(inst.dataSource());
                openOrder.setQuoteTimestamp(inst.quoteTimestamp());
                openOrder.setExecutionNote("Pending " + orderKind + " " + side + " trigger at " + triggerPrice
                        + " (latest quote " + currentPrice + "; evaluated whenever fresh quotes load).");
                orderRepository.save(openOrder);
                return buildPortfolioResponse(userId, portfolio);
            }
        }

        executeFill(portfolio, inst, side, orderKind, request.quantity(), currentPrice,
                request.limitPrice(), request.stopLossPrice(), request.targetPrice(),
                "Filled at verified " + inst.quoteStatus() + " quote (" + currentPrice + ").");

        return buildPortfolioResponse(userId, portfolio);
    }

    @Override
    @Transactional
    public PortfolioResponse cancelOrder(Long userId, Long orderId) {
        VirtualPortfolio portfolio = getOrCreatePortfolio(userId);
        VirtualOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Virtual order not found."));
        if (!order.getPortfolio().getId().equals(portfolio.getId())) {
            throw new BadRequestException("You cannot cancel another user's virtual order.");
        }
        if (!"OPEN".equals(order.getStatus())) {
            throw new BadRequestException("Only OPEN orders can be cancelled.");
        }
        order.setStatus("CANCELLED");
        order.setExecutionNote("Cancelled by trader.");
        orderRepository.save(order);
        return buildPortfolioResponse(userId, portfolio);
    }

    private void evaluateOpenOrders(VirtualPortfolio portfolio) {
        List<VirtualOrder> openOrders = orderRepository.findByPortfolioIdAndStatusOrderByCreatedAtAsc(portfolio.getId(), "OPEN");
        for (VirtualOrder order : openOrders) {
            Optional<MarketDataProvider.TradingInstrument> opt = marketDataProvider.getTradingInstrument(order.getSymbol());
            if (opt.isEmpty() || !opt.get().executionAllowed() || opt.get().livePrice() == null) {
                continue;
            }
            MarketDataProvider.TradingInstrument inst = opt.get();
            BigDecimal currentPrice = inst.livePrice();
            BigDecimal trigger = "STOP_LOSS".equals(order.getOrderKind()) ? order.getStopLossPrice() : order.getLimitPrice();
            if (trigger == null) continue;

            boolean triggered = ("LIMIT".equals(order.getOrderKind()) && "BUY".equals(order.getSide()) && currentPrice.compareTo(trigger) <= 0)
                    || ("LIMIT".equals(order.getOrderKind()) && "SELL".equals(order.getSide()) && currentPrice.compareTo(trigger) >= 0)
                    || ("STOP_LOSS".equals(order.getOrderKind()) && "SELL".equals(order.getSide()) && currentPrice.compareTo(trigger) <= 0)
                    || ("STOP_LOSS".equals(order.getOrderKind()) && "BUY".equals(order.getSide()) && currentPrice.compareTo(trigger) >= 0);

            if (triggered) {
                try {
                    validateOrderPreconditions(portfolio, order.getSymbol(), order.getSide(), order.getQuantity(), currentPrice);
                    applyFillToPortfolio(portfolio, inst, order.getSide(), order.getOrderKind(), order.getQuantity(), currentPrice);
                    order.setExecutedPrice(currentPrice);
                    order.setStatus("EXECUTED");
                    order.setQuoteSource(inst.dataSource());
                    order.setQuoteTimestamp(inst.quoteTimestamp());
                    order.setExecutionNote("Triggered " + order.getOrderKind() + " order at " + currentPrice);
                    orderRepository.save(order);
                } catch (BadRequestException ex) {
                    order.setStatus("REJECTED");
                    order.setExecutionNote("Rejected at trigger evaluation: " + ex.getMessage());
                    orderRepository.save(order);
                }
            }
        }
    }

    private void executeFill(VirtualPortfolio portfolio, MarketDataProvider.TradingInstrument inst,
                             String side, String orderKind, int quantity, BigDecimal fillPrice,
                             BigDecimal limitPrice, BigDecimal stopLossPrice, BigDecimal targetPrice, String note) {
        validateOrderPreconditions(portfolio, inst.symbol(), side, quantity, fillPrice);
        applyFillToPortfolio(portfolio, inst, side, orderKind, quantity, fillPrice);

        VirtualOrder order = new VirtualOrder();
        order.setPortfolio(portfolio);
        order.setSymbol(inst.symbol());
        order.setExchange(inst.exchange());
        order.setAssetName(inst.name());
        order.setSide(side);
        order.setOrderKind(orderKind);
        order.setQuantity(quantity);
        order.setLimitPrice(limitPrice);
        order.setStopLossPrice(stopLossPrice);
        order.setTargetPrice(targetPrice);
        order.setExecutedPrice(fillPrice);
        order.setStatus("EXECUTED");
        order.setQuoteSource(inst.dataSource());
        order.setQuoteTimestamp(inst.quoteTimestamp());
        order.setExecutionNote(note);
        orderRepository.save(order);
    }

    private void validateOrderPreconditions(VirtualPortfolio portfolio, String symbol, String side, int quantity, BigDecimal price) {
        BigDecimal totalValue = price.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        if ("BUY".equals(side)) {
            if (portfolio.getCashBalance().compareTo(totalValue) < 0) {
                throw new BadRequestException("Insufficient virtual balance. Required: " + totalValue + ", Available: " + portfolio.getCashBalance());
            }
        } else {
            VirtualHolding holding = holdingRepository.findByPortfolioIdAndSymbol(portfolio.getId(), symbol)
                    .orElseThrow(() -> new BadRequestException("You do not hold any virtual units of " + symbol));
            if (holding.getQuantity() < quantity) {
                throw new BadRequestException("Cannot sell " + quantity + " units; only " + holding.getQuantity() + " held.");
            }
        }
    }

    private void applyFillToPortfolio(VirtualPortfolio portfolio, MarketDataProvider.TradingInstrument inst,
                                      String side, String orderKind, int quantity, BigDecimal price) {
        BigDecimal totalValue = price.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal realizedPnl = BigDecimal.ZERO;

        if ("BUY".equals(side)) {
            portfolio.setCashBalance(portfolio.getCashBalance().subtract(totalValue));
            portfolio.setTotalInvested(portfolio.getTotalInvested().add(totalValue));

            Optional<VirtualHolding> existingOpt = holdingRepository.findByPortfolioIdAndSymbol(portfolio.getId(), inst.symbol());
            if (existingOpt.isPresent()) {
                VirtualHolding existing = existingOpt.get();
                BigDecimal prevCost = existing.getAverageBuyPrice().multiply(BigDecimal.valueOf(existing.getQuantity()));
                int newQty = existing.getQuantity() + quantity;
                BigDecimal newAvg = prevCost.add(totalValue).divide(BigDecimal.valueOf(newQty), 2, RoundingMode.HALF_UP);
                existing.setQuantity(newQty);
                existing.setAverageBuyPrice(newAvg);
                holdingRepository.save(existing);
            } else {
                VirtualHolding h = new VirtualHolding();
                h.setPortfolio(portfolio);
                h.setSymbol(inst.symbol());
                h.setAssetName(inst.name());
                h.setQuantity(quantity);
                h.setAverageBuyPrice(price);
                holdingRepository.save(h);
            }
        } else {
            VirtualHolding holding = holdingRepository.findByPortfolioIdAndSymbol(portfolio.getId(), inst.symbol())
                    .orElseThrow(() -> new BadRequestException("You do not hold any virtual units of " + inst.symbol()));
            BigDecimal costBasisSold = holding.getAverageBuyPrice().multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
            realizedPnl = totalValue.subtract(costBasisSold).setScale(2, RoundingMode.HALF_UP);

            portfolio.setCashBalance(portfolio.getCashBalance().add(totalValue));
            portfolio.setRealizedPnl(portfolio.getRealizedPnl().add(realizedPnl));
            portfolio.setTotalInvested(portfolio.getTotalInvested().subtract(costBasisSold).max(BigDecimal.ZERO));

            int remaining = holding.getQuantity() - quantity;
            if (remaining == 0) {
                holdingRepository.delete(holding);
            } else {
                holding.setQuantity(remaining);
                holdingRepository.save(holding);
            }
        }

        portfolioRepository.save(portfolio);

        VirtualTransaction tx = new VirtualTransaction();
        tx.setPortfolio(portfolio);
        tx.setSymbol(inst.symbol());
        tx.setAssetName(inst.name());
        tx.setOrderType(side);
        tx.setOrderKind(orderKind);
        tx.setQuantity(quantity);
        tx.setPrice(price);
        tx.setTotalValue(totalValue);
        tx.setRealizedPnl(realizedPnl);
        tx.setDataSource(inst.dataSource());
        tx.setQuoteTimestamp(inst.quoteTimestamp());
        transactionRepository.save(tx);
    }

    @Override
    @Transactional
    public PortfolioResponse resetPortfolio(Long userId) {
        VirtualPortfolio portfolio = getOrCreatePortfolio(userId);
        holdingRepository.deleteByPortfolioId(portfolio.getId());
        transactionRepository.deleteByPortfolioId(portfolio.getId());
        orderRepository.deleteByPortfolioId(portfolio.getId());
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
        MarketDataProvider.TradingInstrument inst = marketDataProvider.getTradingInstrument(symbol)
                .orElseThrow(() -> new BadRequestException("Unsupported instrument symbol: " + symbol));

        if (watchlistRepository.findByUserIdAndSymbol(userId, inst.symbol()).isEmpty()) {
            WatchlistItem item = new WatchlistItem();
            item.setUser(getUser(userId));
            item.setSymbol(inst.symbol());
            item.setAssetName(inst.name());
            item.setAssetType(inst.assetType());
            item.setExchange(inst.exchange());
            item.setTradingviewSymbol(inst.tradingViewSymbol());
            watchlistRepository.save(item);
        }
        return loadWatchlist(userId);
    }

    @Override
    @Transactional
    public List<WatchlistDto> removeFromWatchlist(Long userId, String symbol) {
        watchlistRepository.findByUserIdAndSymbol(userId, symbol.trim().toUpperCase(Locale.ROOT))
                .ifPresent(watchlistRepository::delete);
        return loadWatchlist(userId);
    }

    @Override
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
            BigDecimal price = marketDataProvider.getTradingInstrument(h.getSymbol())
                    .map(MarketDataProvider.TradingInstrument::livePrice)
                    .orElse(h.getAverageBuyPrice());
            total = total.add(price.multiply(BigDecimal.valueOf(h.getQuantity())));
        }
        return total;
    }

    private PortfolioResponse buildPortfolioResponse(Long userId, VirtualPortfolio p) {
        List<VirtualHolding> rawHoldings = holdingRepository.findByPortfolioIdOrderBySymbolAsc(p.getId());
        List<HoldingDto> holdingDtos = new ArrayList<>();
        BigDecimal holdingsValue = BigDecimal.ZERO;
        BigDecimal investedTotal = BigDecimal.ZERO;
        BigDecimal unrealizedPnl = BigDecimal.ZERO;

        for (VirtualHolding h : rawHoldings) {
            Optional<MarketDataProvider.TradingInstrument> instOpt = marketDataProvider.getTradingInstrument(h.getSymbol());
            BigDecimal livePrice = instOpt.map(MarketDataProvider.TradingInstrument::livePrice).orElse(null);
            BigDecimal valuationPrice = livePrice != null ? livePrice : h.getAverageBuyPrice();
            String tvSymbol = instOpt.map(MarketDataProvider.TradingInstrument::tradingViewSymbol).orElse("NSE:" + h.getSymbol());
            String exchange = instOpt.map(MarketDataProvider.TradingInstrument::exchange).orElse("NSE");
            String assetType = instOpt.map(MarketDataProvider.TradingInstrument::assetType).orElse("STOCK");
            String source = instOpt.map(MarketDataProvider.TradingInstrument::dataSource).orElse("Average Cost Fallback");
            String qStatus = instOpt.map(MarketDataProvider.TradingInstrument::quoteStatus).orElse("UNAVAILABLE");
            Instant qTs = instOpt.map(MarketDataProvider.TradingInstrument::quoteTimestamp).orElse(null);

            BigDecimal invested = h.getAverageBuyPrice().multiply(BigDecimal.valueOf(h.getQuantity())).setScale(2, RoundingMode.HALF_UP);
            BigDecimal mktVal = valuationPrice.multiply(BigDecimal.valueOf(h.getQuantity())).setScale(2, RoundingMode.HALF_UP);
            BigDecimal pnl = livePrice != null ? mktVal.subtract(invested).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
            BigDecimal pnlPct = (livePrice != null && invested.compareTo(BigDecimal.ZERO) > 0)
                    ? pnl.divide(invested, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            holdingsValue = holdingsValue.add(mktVal);
            investedTotal = investedTotal.add(invested);
            unrealizedPnl = unrealizedPnl.add(pnl);
            holdingDtos.add(new HoldingDto(
                    h.getSymbol(), tvSymbol, exchange, h.getAssetName(), assetType, h.getQuantity(),
                    h.getAverageBuyPrice(), livePrice, mktVal, invested, pnl, pnlPct, source, qStatus, qTs, false
            ));
        }

        List<TransactionDto> txDtos = transactionRepository.findByPortfolioIdOrderByCreatedAtDesc(p.getId()).stream()
                .map(this::toTxDto)
                .toList();
        List<VirtualOrderDto> orderDtos = orderRepository.findByPortfolioIdOrderByCreatedAtDesc(p.getId()).stream()
                .map(this::toOrderDto)
                .toList();
        List<VirtualOrderDto> openOrderDtos = orderDtos.stream()
                .filter(o -> "OPEN".equals(o.status()))
                .toList();

        BigDecimal totalValue = p.getCashBalance().add(holdingsValue).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalPnl = totalValue.subtract(p.getInitialCapital()).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalReturnPct = p.getInitialCapital().compareTo(BigDecimal.ZERO) > 0
                ? totalPnl.divide(p.getInitialCapital(), 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<PerformancePointDto> series = buildPerformanceSeries(p.getInitialCapital(), totalValue, txDtos);
        boolean providerConfigured = marketDataProvider.isLiveMarketDataConfigured();
        String providerMsg = providerConfigured
                ? "Market-data provider configured. Quotes are marked with provider source and timestamp; delayed/closed exchange notices apply transparently."
                : "Live market-data provider is not configured (MARKET_DATA_API_KEY / TWELVE_DATA_API_KEY missing). Virtual order execution is disabled so FINOVA never generates fake prices; interactive TradingView charts remain available for market analysis.";

        return new PortfolioResponse(
                p.getCashBalance().setScale(2, RoundingMode.HALF_UP),
                p.getInitialCapital().setScale(2, RoundingMode.HALF_UP),
                investedTotal.setScale(2, RoundingMode.HALF_UP),
                holdingsValue.setScale(2, RoundingMode.HALF_UP),
                totalValue,
                unrealizedPnl.setScale(2, RoundingMode.HALF_UP),
                p.getRealizedPnl().setScale(2, RoundingMode.HALF_UP),
                totalPnl,
                totalReturnPct,
                p.getResetCount() != null ? p.getResetCount() : 0,
                providerConfigured,
                marketDataProvider.getConfiguredProviderName(),
                providerMsg,
                holdingDtos,
                openOrderDtos,
                orderDtos,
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
                    Optional<MarketDataProvider.TradingInstrument> inst = marketDataProvider.getTradingInstrument(w.getSymbol());
                    BigDecimal price = inst.map(MarketDataProvider.TradingInstrument::livePrice).orElse(null);
                    BigDecimal chg = inst.map(MarketDataProvider.TradingInstrument::changePct).orElse(null);
                    String status = inst.map(MarketDataProvider.TradingInstrument::quoteStatus).orElse("UNAVAILABLE");
                    boolean allowed = inst.map(MarketDataProvider.TradingInstrument::executionAllowed).orElse(false);
                    String tv = w.getTradingviewSymbol() != null ? w.getTradingviewSymbol()
                            : inst.map(MarketDataProvider.TradingInstrument::tradingViewSymbol).orElse("NSE:" + w.getSymbol());
                    String exch = w.getExchange() != null ? w.getExchange()
                            : inst.map(MarketDataProvider.TradingInstrument::exchange).orElse("NSE");
                    return new WatchlistDto(w.getId(), w.getSymbol(), tv, exch, w.getAssetName(), w.getAssetType(),
                            price, chg, status, allowed, false);
                })
                .toList();
    }

    private TradingInstrumentDto toInstrumentDto(MarketDataProvider.TradingInstrument inst) {
        return new TradingInstrumentDto(
                inst.symbol(), inst.tradingViewSymbol(), inst.exchange(), inst.providerSymbol(), inst.name(),
                inst.assetType(), inst.marketCategory(), inst.sector(), inst.currency(),
                inst.livePrice(), inst.previousClose(), inst.changePct(),
                inst.quoteStatus(), inst.marketOpen(), inst.delayed(), inst.marketStatusNote(),
                inst.dataSource(), inst.quoteTimestamp(), inst.executionAllowed()
        );
    }

    private TransactionDto toTxDto(VirtualTransaction t) {
        return new TransactionDto(
                t.getId(), t.getSymbol(), t.getAssetName(), t.getOrderType(),
                t.getOrderKind() != null ? t.getOrderKind() : "MARKET",
                t.getQuantity(), t.getPrice(), t.getTotalValue(),
                t.getRealizedPnl(), t.getDataSource(), t.getQuoteTimestamp(), t.getCreatedAt()
        );
    }

    private VirtualOrderDto toOrderDto(VirtualOrder o) {
        String tvSym = (o.getExchange() != null ? o.getExchange() : "NSE") + ":" + o.getSymbol();
        return new VirtualOrderDto(
                o.getId(), o.getSymbol(), o.getExchange(), tvSym, o.getAssetName(),
                o.getSide(), o.getOrderKind(), o.getQuantity(), o.getLimitPrice(),
                o.getStopLossPrice(), o.getTargetPrice(), o.getExecutedPrice(),
                o.getStatus(), o.getExecutionNote(), o.getQuoteSource(),
                o.getQuoteTimestamp(), o.getCreatedAt()
        );
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
