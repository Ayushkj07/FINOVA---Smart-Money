package com.finova;

import com.finova.dto.intelligence.IntelligenceDtos.*;
import com.finova.entity.Role;
import com.finova.entity.User;
import com.finova.entity.enums.RoleType;
import com.finova.exception.BadRequestException;
import com.finova.repository.*;
import com.finova.service.VirtualTradingService;
import com.finova.service.impl.MarketDataProviderImpl;
import com.finova.service.impl.VirtualTradingServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.ExpectedCount.manyTimes;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest
@ActiveProfiles("h2")
@Transactional
public class TradingViewVirtualTradingSuiteTest {

    @Autowired private VirtualPortfolioRepository portfolioRepository;
    @Autowired private VirtualHoldingRepository holdingRepository;
    @Autowired private VirtualTransactionRepository transactionRepository;
    @Autowired private VirtualOrderRepository orderRepository;
    @Autowired private WatchlistItemRepository watchlistRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;

    private User trader1;
    private User trader2;
    private VirtualTradingService liveTradingService;
    private VirtualTradingService unconfiguredTradingService;

    @BeforeEach
    void setup() {
        Role studentRole = roleRepository.findByName(RoleType.ROLE_STUDENT)
                .orElseGet(() -> roleRepository.save(Role.builder().name(RoleType.ROLE_STUDENT).description("Student").build()));
        String suffix = String.valueOf(System.nanoTime());

        trader1 = userRepository.save(User.builder()
                .email("vt1-" + suffix + "@edu.in").fullName("Rohan Mehta").password("pw")
                .isActive(true).isVerified(true).accountStatus("ACTIVE")
                .roles(new HashSet<>(Set.of(studentRole))).build());
        trader2 = userRepository.save(User.builder()
                .email("vt2-" + suffix + "@edu.in").fullName("Ananya Iyer").password("pw")
                .isActive(true).isVerified(true).accountStatus("ACTIVE")
                .roles(new HashSet<>(Set.of(studentRole))).build());

        RestTemplate mockRt = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(mockRt).ignoreExpectOrder(true).build();
        server.expect(manyTimes(), requestTo(org.hamcrest.Matchers.containsString("RELIANCE.BSE")))
                .andRespond(withSuccess("""
                        {
                          "Global Quote": {
                            "01. symbol": "RELIANCE.BSE",
                            "05. price": "1300.00",
                            "07. latest trading day": "2026-12-18",
                            "08. previous close": "1280.00"
                          }
                        }
                        """, MediaType.APPLICATION_JSON));
        server.expect(manyTimes(), requestTo(org.hamcrest.Matchers.containsString("INFY.BSE")))
                .andRespond(withSuccess("""
                        {
                          "Global Quote": {
                            "01. symbol": "INFY.BSE",
                            "05. price": "1800.00",
                            "07. latest trading day": "2026-12-18",
                            "08. previous close": "1760.00"
                          }
                        }
                        """, MediaType.APPLICATION_JSON));
        server.expect(manyTimes(), requestTo(org.hamcrest.Matchers.containsString("symbol=AAPL")))
                .andRespond(withSuccess("""
                        {
                          "Global Quote": {
                            "01. symbol": "AAPL",
                            "05. price": "225.00",
                            "07. latest trading day": "2026-12-18",
                            "08. previous close": "222.00"
                          }
                        }
                        """, MediaType.APPLICATION_JSON));

        MarketDataProviderImpl liveProvider = new MarketDataProviderImpl(mockRt, "test-alpha-vantage-key", "");
        liveTradingService = new VirtualTradingServiceImpl(
                portfolioRepository, holdingRepository, transactionRepository, orderRepository,
                watchlistRepository, userRepository, liveProvider);

        MarketDataProviderImpl emptyProvider = new MarketDataProviderImpl(new RestTemplate(), "", "");
        unconfiguredTradingService = new VirtualTradingServiceImpl(
                portfolioRepository, holdingRepository, transactionRepository, orderRepository,
                watchlistRepository, userRepository, emptyProvider);
    }

    @Test
    @DisplayName("TradingView symbol catalog maps NSE, BSE, US, Indices, Forex & Commodities cleanly")
    void verifyTradingViewCatalogAndQuoteGuard() {
        List<TradingInstrumentDto> all = unconfiguredTradingService.searchTradableInstruments("", "ALL");
        assertTrue(all.stream().anyMatch(i -> "NSE:RELIANCE".equals(i.tradingViewSymbol())));
        assertTrue(all.stream().anyMatch(i -> "BSE:SENSEX".equals(i.tradingViewSymbol()) && !i.executionAllowed()));
        assertTrue(all.stream().anyMatch(i -> "NASDAQ:AAPL".equals(i.tradingViewSymbol())));
        assertTrue(all.stream().anyMatch(i -> "FX:EURUSD".equals(i.tradingViewSymbol())));
        assertTrue(all.stream().anyMatch(i -> "TVC:GOLD".equals(i.tradingViewSymbol())));

        // Honest quote guard: no live provider configured -> null price + execution blocked
        TradingInstrumentDto quote = unconfiguredTradingService.getQuote("RELIANCE");
        assertNull(quote.livePrice());
        assertFalse(quote.executionAllowed());
        assertEquals("PROVIDER_UNCONFIGURED", quote.quoteStatus());
        assertThrows(BadRequestException.class, () ->
                unconfiguredTradingService.placeOrder(trader1.getId(), new OrderRequest("RELIANCE", "BUY", 2)));
    }

    @Test
    @DisplayName("Live Market/Limit orders, portfolio math, watchlist persistence, cancellation & isolation work end-to-end")
    void verifyCompleteOrderLifecycleAndIsolation() {
        PortfolioResponse init = liveTradingService.getPortfolio(trader1.getId());
        assertTrue(init.liveMarketDataConfigured());
        assertEquals(0, init.cashBalance().compareTo(new BigDecimal("100000.00")));

        // 1. MARKET BUY 10 BSE:RELIANCE @ 1300 = 13,000
        PortfolioResponse afterBuy = liveTradingService.placeOrder(trader1.getId(),
                new OrderRequest("BSE:RELIANCE", "BUY", 10, "MARKET", null, null, null));
        assertEquals(0, afterBuy.cashBalance().compareTo(new BigDecimal("87000.00")));
        assertEquals(1, afterBuy.holdings().size());
        assertEquals(0, afterBuy.holdings().get(0).investedValue().compareTo(new BigDecimal("13000.00")));

        // NSE stock must NOT silently route to Alpha Vantage .BSE
        TradingInstrumentDto nseViaAv = liveTradingService.getQuote("NSE:RELIANCE");
        assertEquals("PROVIDER_EXCHANGE_UNSUPPORTED", nseViaAv.quoteStatus());
        assertFalse(nseViaAv.executionAllowed());

        // 2. Over-budget BUY rejected
        assertThrows(BadRequestException.class, () -> liveTradingService.placeOrder(trader1.getId(),
                new OrderRequest("BSE:INFY", "BUY", 100, "MARKET", null, null, null)));

        // 3. LIMIT BUY below market (limit 1250 vs market 1300) queues OPEN limit order
        PortfolioResponse afterLimitQueue = liveTradingService.placeOrder(trader1.getId(),
                new OrderRequest("BSE:RELIANCE", "BUY", 5, "LIMIT", new BigDecimal("1250.00"), null, null));
        assertEquals(1, afterLimitQueue.openOrders().size());
        Long openId = afterLimitQueue.openOrders().get(0).id();

        // Cross-user cancellation blocked
        assertThrows(BadRequestException.class, () -> liveTradingService.cancelOrder(trader2.getId(), openId));

        // Owner cancels open order cleanly
        PortfolioResponse afterCancel = liveTradingService.cancelOrder(trader1.getId(), openId);
        assertTrue(afterCancel.openOrders().isEmpty());

        // 4. LIMIT BUY >= market (limit 1805 vs market 1800) fills immediately at verified quote
        PortfolioResponse afterLimitFill = liveTradingService.placeOrder(trader1.getId(),
                new OrderRequest("BSE:INFY", "BUY", 5, "LIMIT", new BigDecimal("1805.00"), null, null));
        assertEquals(2, afterLimitFill.holdings().size());

        // 5. Prevent short-selling more shares than owned
        assertThrows(BadRequestException.class, () -> liveTradingService.placeOrder(trader1.getId(),
                new OrderRequest("BSE:RELIANCE", "SELL", 50, "MARKET", null, null, null)));

        // 6. Partial SELL RELIANCE_BSE & Watchlist persistence
        PortfolioResponse afterSell = liveTradingService.placeOrder(trader1.getId(),
                new OrderRequest("BSE:RELIANCE", "SELL", 4, "MARKET", null, null, null));
        assertEquals(6, afterSell.holdings().stream().filter(h -> "RELIANCE_BSE".equals(h.symbol())).findFirst().orElseThrow().quantity());

        liveTradingService.addToWatchlist(trader1.getId(), "AAPL");
        assertEquals(1, liveTradingService.getPortfolio(trader1.getId()).watchlist().size());
        assertTrue(liveTradingService.getPortfolio(trader2.getId()).watchlist().isEmpty());
    }

    @Test
    @DisplayName("Twelve Data symbol mapping, plan restriction diagnostics & open-session staleness guard work cleanly")
    void verifyTwelveDataMappingErrorsAndStaleness() {
        RestTemplate tdRt = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(tdRt).ignoreExpectOrder(true).build();
        long freshEpoch = Instant.now().minusSeconds(60).getEpochSecond();
        long staleEpoch = Instant.now().minusSeconds(10800).getEpochSecond(); // 3 hours old

        server.expect(manyTimes(), requestTo(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("symbol=RELIANCE"),
                        org.hamcrest.Matchers.containsString("exchange=NSE"))))
                .andRespond(withSuccess("""
                        {
                          "symbol": "RELIANCE",
                          "exchange": "NSE",
                          "currency": "INR",
                          "datetime": "2026-12-20 15:15:00",
                          "timestamp": %d,
                          "close": "1255.50",
                          "previous_close": "1240.00",
                          "percent_change": "1.25",
                          "is_market_open": true
                        }
                        """.formatted(freshEpoch), MediaType.APPLICATION_JSON));
        server.expect(manyTimes(), requestTo(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("symbol=TCS"),
                        org.hamcrest.Matchers.containsString("exchange=NSE"))))
                .andRespond(withSuccess("""
                        {
                          "code": 403,
                          "message": "TCS:NSE is available exclusively with Grow or Pro plans.",
                          "status": "error"
                        }
                        """, MediaType.APPLICATION_JSON));
        server.expect(manyTimes(), requestTo(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("symbol=INFY"),
                        org.hamcrest.Matchers.containsString("exchange=NSE"))))
                .andRespond(withSuccess("""
                        {
                          "symbol": "INFY",
                          "exchange": "NSE",
                          "currency": "INR",
                          "timestamp": %d,
                          "close": "1820.00",
                          "previous_close": "1800.00",
                          "is_market_open": true
                        }
                        """.formatted(staleEpoch), MediaType.APPLICATION_JSON));
        server.expect(manyTimes(), requestTo(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("symbol=AXISBANK"),
                        org.hamcrest.Matchers.containsString("exchange=NSE"))))
                .andRespond(withSuccess("""
                        {
                          "symbol": "AXISBANK",
                          "exchange": "NSE",
                          "currency": "INR",
                          "timestamp": %d,
                          "close": "1140.00",
                          "previous_close": "1132.00",
                          "is_market_open": true
                        }
                        """.formatted(freshEpoch), MediaType.APPLICATION_JSON));
        server.expect(manyTimes(), requestTo(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("symbol=BADSYM"),
                        org.hamcrest.Matchers.containsString("exchange=NSE"))))
                .andRespond(withSuccess("""
                        {
                          "code": 404,
                          "message": "symbol or figi parameter is missing or invalid",
                          "status": "error"
                        }
                        """, MediaType.APPLICATION_JSON));
        server.expect(manyTimes(), requestTo(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("symbol=MISMATCH"),
                        org.hamcrest.Matchers.containsString("exchange=NSE"))))
                .andRespond(withSuccess("""
                        {
                          "symbol": "MISMATCH",
                          "exchange": "NASDAQ",
                          "currency": "USD",
                          "timestamp": %d,
                          "close": "100.00",
                          "previous_close": "99.00",
                          "is_market_open": true
                        }
                        """.formatted(freshEpoch), MediaType.APPLICATION_JSON));

        MarketDataProviderImpl tdProvider = new MarketDataProviderImpl(tdRt, "", "td-test-key", 60L);
        VirtualTradingService tdService = new VirtualTradingServiceImpl(
                portfolioRepository, holdingRepository, transactionRepository, orderRepository,
                watchlistRepository, userRepository, tdProvider);

        // 1. Chart symbol NSE:RELIANCE maps with explicit exchange=NSE and executes paper trade cleanly
        TradingInstrumentDto relianceQuote = tdService.getQuote("NSE:RELIANCE");
        assertEquals("NSE:RELIANCE", relianceQuote.tradingViewSymbol());
        assertEquals("RELIANCE:NSE", relianceQuote.providerSymbol());
        assertEquals(0, relianceQuote.livePrice().compareTo(new BigDecimal("1255.50")));
        assertTrue(relianceQuote.executionAllowed());

        PortfolioResponse bought = tdService.placeOrder(trader1.getId(),
                new OrderRequest("NSE:RELIANCE", "BUY", 2, "MARKET", null, null, null));
        assertTrue(bought.cashBalance().compareTo(new BigDecimal("100000.00")) < 0);

        // 2. Plan-restricted NSE stock surfaces PLAN_RESTRICTED separately from INVALID_SYMBOL
        TradingInstrumentDto tcsQuote = tdService.getQuote("NSE:TCS");
        assertEquals("PLAN_RESTRICTED", tcsQuote.quoteStatus());
        assertFalse(tcsQuote.executionAllowed());
        assertTrue(tcsQuote.marketStatusNote().contains("Grow/Pro"));
        assertThrows(BadRequestException.class, () ->
                tdService.placeOrder(trader1.getId(), new OrderRequest("NSE:TCS", "BUY", 1)));

        // 3. Invalid symbol surfaces INVALID_SYMBOL separately from PLAN_RESTRICTED
        TradingInstrumentDto invalidQuote = tdService.getQuote("NSE:BADSYM");
        assertEquals("INVALID_SYMBOL", invalidQuote.quoteStatus());
        assertFalse(invalidQuote.executionAllowed());

        // 4. Returned instrument exchange/currency mismatch is rejected with EXCHANGE_MISMATCH
        TradingInstrumentDto mismatchQuote = tdService.getQuote("NSE:MISMATCH");
        assertEquals("EXCHANGE_MISMATCH", mismatchQuote.quoteStatus());
        assertFalse(mismatchQuote.executionAllowed());

        // 5. Stale open-session quote (> 60m old) surfaces STALE_QUOTE and blocks execution
        TradingInstrumentDto infyQuote = tdService.getQuote("NSE:INFY");
        assertEquals("STALE_QUOTE", infyQuote.quoteStatus());
        assertFalse(infyQuote.executionAllowed());
        assertThrows(BadRequestException.class, () ->
                tdService.placeOrder(trader1.getId(), new OrderRequest("NSE:INFY", "BUY", 1)));

        // 6. Dynamic mapping handles valid non-prelisted NSE symbols cleanly
        TradingInstrumentDto axisQuote = tdService.getQuote("NSE:AXISBANK");
        assertEquals("NSE:AXISBANK", axisQuote.tradingViewSymbol());
        assertEquals("AXISBANK:NSE", axisQuote.providerSymbol());
    }
}
