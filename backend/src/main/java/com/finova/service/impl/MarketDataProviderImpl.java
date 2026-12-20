package com.finova.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.service.MarketDataProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class MarketDataProviderImpl implements MarketDataProvider {

    private static final Logger log = LoggerFactory.getLogger(MarketDataProviderImpl.class);
    private static final String SAMPLE_SOURCE = "FINOVA Curated Educational Baseline (Historical Reference Only)";

    @Value("${app.market.alpha-vantage-key:}")
    private String alphaVantageKey;

    @Value("${app.market.twelve-data-key:}")
    private String twelveDataKey;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate;
    private final Map<String, CachedLiveQuote> liveCache = new ConcurrentHashMap<>();

    private record CachedLiveQuote(
            BigDecimal price,
            BigDecimal prevClose,
            BigDecimal changePct,
            String source,
            String quoteStatus,
            String statusNote,
            Instant fetchedAt
    ) {}

    private record CatalogEntry(
            String symbol,
            String tradingViewSymbol,
            String exchange,
            String name,
            String assetType,
            String marketCategory,
            String sector,
            String currency,
            String alphaVantageSymbol,
            String twelveDataSymbol,
            boolean tradable
    ) {}

    @Autowired
    public MarketDataProviderImpl() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(6000);
        factory.setReadTimeout(8000);
        this.restTemplate = new RestTemplate(factory);
    }

    public MarketDataProviderImpl(RestTemplate restTemplate, String alphaVantageKey, String twelveDataKey) {
        this.restTemplate = restTemplate;
        this.alphaVantageKey = alphaVantageKey;
        this.twelveDataKey = twelveDataKey;
    }

    private static final List<MarketInstrument> SAMPLE_UNIVERSE = buildSampleUniverse();
    private static final List<CatalogEntry> TRADING_CATALOG = buildTradingCatalog();

    @Override
    public boolean isLiveMarketDataConfigured() {
        return hasKey(alphaVantageKey) || hasKey(twelveDataKey);
    }

    @Override
    public List<MarketInstrument> listInstruments(String query, String assetType) {
        String q = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        String typeFilter = assetType != null ? assetType.trim().toUpperCase(Locale.ROOT) : "";
        List<MarketInstrument> out = new ArrayList<>();
        for (MarketInstrument item : SAMPLE_UNIVERSE) {
            boolean matchesQuery = q.isEmpty()
                    || item.symbol().toLowerCase(Locale.ROOT).contains(q)
                    || item.name().toLowerCase(Locale.ROOT).contains(q)
                    || item.sector().toLowerCase(Locale.ROOT).contains(q);
            boolean matchesType = typeFilter.isEmpty() || "ALL".equals(typeFilter)
                    || item.assetType().equalsIgnoreCase(typeFilter);
            if (matchesQuery && matchesType) {
                out.add(enrichRiskInstrumentWithOptionalLiveQuote(item));
            }
        }
        return out;
    }

    @Override
    public Optional<MarketInstrument> getInstrument(String symbol) {
        if (symbol == null || symbol.isBlank()) return Optional.empty();
        String norm = normalizeBareSymbol(symbol);
        return SAMPLE_UNIVERSE.stream()
                .filter(i -> i.symbol().equalsIgnoreCase(norm))
                .findFirst()
                .map(this::enrichRiskInstrumentWithOptionalLiveQuote);
    }

    @Override
    public List<TradingInstrument> listTradingInstruments(String query, String marketCategory) {
        String q = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        String catFilter = marketCategory != null ? marketCategory.trim().toUpperCase(Locale.ROOT) : "";
        List<TradingInstrument> out = new ArrayList<>();
        for (CatalogEntry entry : TRADING_CATALOG) {
            boolean matchesQuery = q.isEmpty()
                    || entry.symbol().toLowerCase(Locale.ROOT).contains(q)
                    || entry.tradingViewSymbol().toLowerCase(Locale.ROOT).contains(q)
                    || entry.name().toLowerCase(Locale.ROOT).contains(q)
                    || entry.sector().toLowerCase(Locale.ROOT).contains(q);
            boolean matchesCat = catFilter.isEmpty() || "ALL".equals(catFilter)
                    || entry.marketCategory().equalsIgnoreCase(catFilter)
                    || entry.assetType().equalsIgnoreCase(catFilter);
            if (matchesQuery && matchesCat) {
                out.add(toTradingInstrument(entry, false));
            }
        }
        return out;
    }

    @Override
    public Optional<TradingInstrument> getTradingInstrument(String symbol) {
        if (symbol == null || symbol.isBlank()) return Optional.empty();
        String raw = symbol.trim().toUpperCase(Locale.ROOT);
        String bare = normalizeBareSymbol(raw);

        Optional<CatalogEntry> match = TRADING_CATALOG.stream()
                .filter(e -> e.symbol().equalsIgnoreCase(raw)
                        || e.tradingViewSymbol().equalsIgnoreCase(raw)
                        || e.symbol().equalsIgnoreCase(bare))
                .findFirst();

        return match.map(entry -> toTradingInstrument(entry, true));
    }

    private TradingInstrument toTradingInstrument(CatalogEntry entry, boolean fetchLiveIfConfigured) {
        if (!entry.tradable()) {
            return new TradingInstrument(
                    entry.symbol(), entry.tradingViewSymbol(), entry.exchange(), entry.name(),
                    entry.assetType(), entry.marketCategory(), entry.sector(), entry.currency(),
                    null, null, null,
                    "CHART_ONLY_INDEX",
                    "Benchmark index displayed via TradingView chart. Select an index ETF (e.g. NIFTYBEES) to execute virtual paper trades.",
                    "TradingView Chart Index", null, false
            );
        }

        if (!isLiveMarketDataConfigured()) {
            return new TradingInstrument(
                    entry.symbol(), entry.tradingViewSymbol(), entry.exchange(), entry.name(),
                    entry.assetType(), entry.marketCategory(), entry.sector(), entry.currency(),
                    null, null, null,
                    "PROVIDER_UNCONFIGURED",
                    "Live market-data provider not configured (MARKET_DATA_API_KEY / TWELVE_DATA_API_KEY missing). "
                            + "FINOVA does not fabricate execution prices; TradingView charts remain active for study.",
                    "No Market-Data Provider Configured", null, false
            );
        }

        if (!fetchLiveIfConfigured) {
            CachedLiveQuote cached = liveCache.get(entry.symbol());
            if (cached != null && cached.fetchedAt().isAfter(Instant.now().minusSeconds(180))) {
                return buildLiveTradingInstrument(entry, cached);
            }
            return new TradingInstrument(
                    entry.symbol(), entry.tradingViewSymbol(), entry.exchange(), entry.name(),
                    entry.assetType(), entry.marketCategory(), entry.sector(), entry.currency(),
                    null, null, null,
                    "QUOTE_ON_SELECT",
                    "Select symbol to fetch latest quote from configured market-data provider.",
                    hasKey(alphaVantageKey) ? "Alpha Vantage (On-Demand)" : "Twelve Data (On-Demand)",
                    null, false
            );
        }

        CachedLiveQuote quote = fetchLiveQuote(entry);
        if (quote == null) {
            return new TradingInstrument(
                    entry.symbol(), entry.tradingViewSymbol(), entry.exchange(), entry.name(),
                    entry.assetType(), entry.marketCategory(), entry.sector(), entry.currency(),
                    null, null, null,
                    "UNAVAILABLE",
                    "Live quote temporarily unavailable (provider rate limit, unsupported market feed, or exchange holiday/missing quote).",
                    hasKey(alphaVantageKey) ? "Alpha Vantage" : "Twelve Data",
                    null, false
            );
        }
        return buildLiveTradingInstrument(entry, quote);
    }

    private TradingInstrument buildLiveTradingInstrument(CatalogEntry entry, CachedLiveQuote quote) {
        return new TradingInstrument(
                entry.symbol(), entry.tradingViewSymbol(), entry.exchange(), entry.name(),
                entry.assetType(), entry.marketCategory(), entry.sector(), entry.currency(),
                quote.price(), quote.prevClose(), quote.changePct(),
                quote.quoteStatus(), quote.statusNote(), quote.source(),
                quote.fetchedAt(), quote.price() != null && quote.price().compareTo(BigDecimal.ZERO) > 0
        );
    }

    private CachedLiveQuote fetchLiveQuote(CatalogEntry entry) {
        CachedLiveQuote cached = liveCache.get(entry.symbol());
        if (cached != null && cached.fetchedAt().isAfter(Instant.now().minusSeconds(120))) {
            return cached;
        }

        CachedLiveQuote fetched = null;
        if (hasKey(twelveDataKey) && entry.twelveDataSymbol() != null) {
            fetched = fetchFromTwelveData(entry);
        }
        if (fetched == null && hasKey(alphaVantageKey) && entry.alphaVantageSymbol() != null) {
            fetched = fetchFromAlphaVantage(entry);
        }
        if (fetched != null) {
            liveCache.put(entry.symbol(), fetched);
        }
        return fetched;
    }

    private CachedLiveQuote fetchFromAlphaVantage(CatalogEntry entry) {
        try {
            if ("FOREX".equalsIgnoreCase(entry.assetType()) && entry.alphaVantageSymbol().contains("/")) {
                String[] pair = entry.alphaVantageSymbol().split("/");
                String url = "https://www.alphavantage.co/query?function=CURRENCY_EXCHANGE_RATE&from_currency="
                        + pair[0] + "&to_currency=" + pair[1] + "&apikey=" + alphaVantageKey.trim();
                ResponseEntity<String> res = restTemplate.getForEntity(url, String.class);
                if (res.getStatusCode().is2xxSuccessful() && res.getBody() != null) {
                    JsonNode node = objectMapper.readTree(res.getBody()).path("Realtime Currency Exchange Rate");
                    String rateStr = node.path("5. Exchange Rate").asText("");
                    String refreshed = node.path("6. Last Refreshed").asText("");
                    if (!rateStr.isBlank()) {
                        BigDecimal price = new BigDecimal(rateStr).setScale(2, RoundingMode.HALF_UP);
                        return new CachedLiveQuote(
                                price, price, BigDecimal.ZERO,
                                "Alpha Vantage Currency Exchange Rate",
                                "LIVE_DELAYED",
                                "Forex rate as of " + (!refreshed.isBlank() ? refreshed : "latest provider update") + " (delayed/indicative).",
                                Instant.now()
                        );
                    }
                }
                return null;
            }

            String url = "https://www.alphavantage.co/query?function=GLOBAL_QUOTE&symbol="
                    + entry.alphaVantageSymbol() + "&apikey=" + alphaVantageKey.trim();
            ResponseEntity<String> res = restTemplate.getForEntity(url, String.class);
            if (res.getStatusCode().is2xxSuccessful() && res.getBody() != null) {
                JsonNode root = objectMapper.readTree(res.getBody());
                if (root.has("Note") || root.has("Information") || root.has("Error Message")) {
                    log.warn("Alpha Vantage notice for {}: rate limit or unsupported symbol", entry.symbol());
                    return null;
                }
                JsonNode quote = root.path("Global Quote");
                String priceStr = quote.path("05. price").asText("");
                String prevStr = quote.path("08. previous close").asText("");
                String latestDay = quote.path("07. latest trading day").asText("");
                if (!priceStr.isBlank()) {
                    BigDecimal price = new BigDecimal(priceStr).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal prev = !prevStr.isBlank() ? new BigDecimal(prevStr).setScale(2, RoundingMode.HALF_UP) : price;
                    BigDecimal chg = prev.compareTo(BigDecimal.ZERO) > 0
                            ? price.subtract(prev).divide(prev, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO;
                    boolean closedOrHoliday = isExchangeClosed(entry.marketCategory(), latestDay);
                    String status = closedOrHoliday ? "MARKET_CLOSED" : "LIVE_DELAYED";
                    String note = closedOrHoliday
                            ? "Exchange currently closed or weekend/holiday; using latest settled close (" + latestDay + ") from Alpha Vantage."
                            : "Alpha Vantage Global Quote (" + (!latestDay.isBlank() ? latestDay : "delayed feed") + ").";
                    return new CachedLiveQuote(price, prev, chg, "Alpha Vantage Global Quote", status, note, Instant.now());
                }
            }
        } catch (Exception ex) {
            log.warn("Alpha Vantage fetch failed for {}: {}", entry.symbol(), ex.getMessage());
        }
        return null;
    }

    private CachedLiveQuote fetchFromTwelveData(CatalogEntry entry) {
        try {
            String url = "https://api.twelvedata.com/quote?symbol=" + entry.twelveDataSymbol() + "&apikey=" + twelveDataKey.trim();
            ResponseEntity<String> res = restTemplate.getForEntity(url, String.class);
            if (res.getStatusCode().is2xxSuccessful() && res.getBody() != null) {
                JsonNode root = objectMapper.readTree(res.getBody());
                if (root.has("status") && "error".equalsIgnoreCase(root.path("status").asText())) {
                    return null;
                }
                String closeStr = root.path("close").asText("");
                String prevStr = root.path("previous_close").asText("");
                boolean isMarketOpen = root.path("is_market_open").asBoolean(false);
                if (!closeStr.isBlank()) {
                    BigDecimal price = new BigDecimal(closeStr).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal prev = !prevStr.isBlank() ? new BigDecimal(prevStr).setScale(2, RoundingMode.HALF_UP) : price;
                    BigDecimal chg = prev.compareTo(BigDecimal.ZERO) > 0
                            ? price.subtract(prev).divide(prev, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO;
                    String status = isMarketOpen ? "LIVE_DELAYED" : "MARKET_CLOSED";
                    String note = isMarketOpen
                            ? "Twelve Data quote feed (market session active; simulated fill)."
                            : "Exchange closed; using latest closing quote from Twelve Data.";
                    return new CachedLiveQuote(price, prev, chg, "Twelve Data Quote Feed", status, note, Instant.now());
                }
            }
        } catch (Exception ex) {
            log.warn("Twelve Data fetch failed for {}: {}", entry.symbol(), ex.getMessage());
        }
        return null;
    }

    private static boolean isExchangeClosed(String marketCategory, String latestTradingDay) {
        if ("FOREX".equalsIgnoreCase(marketCategory)) {
            DayOfWeek dow = LocalDate.now(ZoneOffset.UTC).getDayOfWeek();
            return dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY;
        }
        if ("NSE".equalsIgnoreCase(marketCategory) || "BSE".equalsIgnoreCase(marketCategory)) {
            ZonedDateTime ist = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"));
            DayOfWeek dow = ist.getDayOfWeek();
            if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) return true;
            LocalTime t = ist.toLocalTime();
            return t.isBefore(LocalTime.of(9, 15)) || t.isAfter(LocalTime.of(15, 30));
        }
        if ("US".equalsIgnoreCase(marketCategory)) {
            ZonedDateTime ny = ZonedDateTime.now(ZoneId.of("America/New_York"));
            DayOfWeek dow = ny.getDayOfWeek();
            if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) return true;
            LocalTime t = ny.toLocalTime();
            return t.isBefore(LocalTime.of(9, 30)) || t.isAfter(LocalTime.of(16, 0));
        }
        return false;
    }

    private static String normalizeBareSymbol(String raw) {
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        int colon = upper.indexOf(':');
        return colon >= 0 ? upper.substring(colon + 1) : upper;
    }

    private static boolean hasKey(String key) {
        return key != null && !key.isBlank() && !key.startsWith("${");
    }

    private MarketInstrument enrichRiskInstrumentWithOptionalLiveQuote(MarketInstrument base) {
        if (!hasKey(alphaVantageKey) || !"STOCK".equalsIgnoreCase(base.assetType())) {
            return base;
        }
        CatalogEntry entry = TRADING_CATALOG.stream()
                .filter(e -> e.symbol().equalsIgnoreCase(base.symbol()))
                .findFirst().orElse(null);
        if (entry == null) return base;
        CachedLiveQuote cached = fetchLiveQuote(entry);
        if (cached != null) {
            return withLiveQuote(base, cached);
        }
        return base;
    }

    private MarketInstrument withLiveQuote(MarketInstrument base, CachedLiveQuote live) {
        return new MarketInstrument(
                base.symbol(), base.name(), base.assetType(), base.sector(),
                live.price(), live.prevClose(), live.changePct(),
                base.annualizedVolatilityPct(), base.maxDrawdownPct(),
                base.concentrationNote(), live.source() + " + Historical Baseline", false,
                base.history()
        );
    }

    private static List<CatalogEntry> buildTradingCatalog() {
        return List.of(
                // NSE Stocks & ETFs
                new CatalogEntry("RELIANCE", "NSE:RELIANCE", "NSE", "Reliance Industries Ltd.", "STOCK", "NSE", "Energy & Telecom", "INR", "RELIANCE.BSE", "RELIANCE:NSE", true),
                new CatalogEntry("TCS", "NSE:TCS", "NSE", "Tata Consultancy Services Ltd.", "STOCK", "NSE", "IT Services", "INR", "TCS.BSE", "TCS:NSE", true),
                new CatalogEntry("HDFCBANK", "NSE:HDFCBANK", "NSE", "HDFC Bank Ltd.", "STOCK", "NSE", "Banking & Finance", "INR", "HDFCBANK.BSE", "HDFCBANK:NSE", true),
                new CatalogEntry("INFY", "NSE:INFY", "NSE", "Infosys Ltd.", "STOCK", "NSE", "IT Services", "INR", "INFY.BSE", "INFY:NSE", true),
                new CatalogEntry("ICICIBANK", "NSE:ICICIBANK", "NSE", "ICICI Bank Ltd.", "STOCK", "NSE", "Banking & Finance", "INR", "ICICIBANK.BSE", "ICICIBANK:NSE", true),
                new CatalogEntry("ITC", "NSE:ITC", "NSE", "ITC Ltd.", "STOCK", "NSE", "FMCG & Consumer", "INR", "ITC.BSE", "ITC:NSE", true),
                new CatalogEntry("SBIN", "NSE:SBIN", "NSE", "State Bank of India", "STOCK", "NSE", "PSU Banking", "INR", "SBIN.BSE", "SBIN:NSE", true),
                new CatalogEntry("TATAMOTORS", "NSE:TATAMOTORS", "NSE", "Tata Motors Ltd.", "STOCK", "NSE", "Automobiles", "INR", "TATAMOTORS.BSE", "TATAMOTORS:NSE", true),
                new CatalogEntry("SUNPHARMA", "NSE:SUNPHARMA", "NSE", "Sun Pharmaceutical Industries", "STOCK", "NSE", "Healthcare", "INR", "SUNPHARMA.BSE", "SUNPHARMA:NSE", true),
                new CatalogEntry("LT", "NSE:LT", "NSE", "Larsen & Toubro Ltd.", "STOCK", "NSE", "Infrastructure", "INR", "LT.BSE", "LT:NSE", true),
                new CatalogEntry("NIFTYBEES", "NSE:NIFTYBEES", "NSE", "Nippon India ETF Nifty 50 BeES", "ETF", "NSE", "Broad Market Index ETF", "INR", "NIFTYBEES.BSE", "NIFTYBEES:NSE", true),
                new CatalogEntry("GOLDBEES", "NSE:GOLDBEES", "NSE", "Nippon India ETF Gold BeES", "ETF", "NSE", "Gold Commodity ETF", "INR", "GOLDBEES.BSE", "GOLDBEES:NSE", true),
                new CatalogEntry("JUNIORBEES", "NSE:JUNIORBEES", "NSE", "Nippon India ETF Nifty Next 50", "ETF", "NSE", "Large/Mid Index ETF", "INR", "JUNIORBEES.BSE", "JUNIORBEES:NSE", true),
                // BSE Listings
                new CatalogEntry("RELIANCE_BSE", "BSE:RELIANCE", "BSE", "Reliance Industries Ltd. (BSE)", "STOCK", "BSE", "Energy & Telecom", "INR", "RELIANCE.BSE", "RELIANCE:BSE", true),
                new CatalogEntry("TCS_BSE", "BSE:TCS", "BSE", "Tata Consultancy Services (BSE)", "STOCK", "BSE", "IT Services", "INR", "TCS.BSE", "TCS:BSE", true),
                // International US Stocks
                new CatalogEntry("AAPL", "NASDAQ:AAPL", "NASDAQ", "Apple Inc.", "STOCK", "US", "Consumer Tech", "USD", "AAPL", "AAPL", true),
                new CatalogEntry("MSFT", "NASDAQ:MSFT", "NASDAQ", "Microsoft Corporation", "STOCK", "US", "Enterprise Cloud", "USD", "MSFT", "MSFT", true),
                new CatalogEntry("NVDA", "NASDAQ:NVDA", "NASDAQ", "NVIDIA Corporation", "STOCK", "US", "Semiconductors", "USD", "NVDA", "NVDA", true),
                new CatalogEntry("GOOGL", "NASDAQ:GOOGL", "NASDAQ", "Alphabet Inc.", "STOCK", "US", "Internet & AI", "USD", "GOOGL", "GOOGL", true),
                // Indices (Chart-Only via TradingView)
                new CatalogEntry("NIFTY", "NSE:NIFTY", "NSE", "Nifty 50 Benchmark Index", "INDEX", "INDEX", "Indian Equity Index", "INR", null, null, false),
                new CatalogEntry("BANKNIFTY", "NSE:BANKNIFTY", "NSE", "Nifty Bank Benchmark Index", "INDEX", "INDEX", "Indian Banking Index", "INR", null, null, false),
                new CatalogEntry("SENSEX", "BSE:SENSEX", "BSE", "S&P BSE Sensex Index", "INDEX", "INDEX", "Indian Equity Index", "INR", null, null, false),
                // Forex Pairs
                new CatalogEntry("EURUSD", "FX:EURUSD", "FX", "EUR / USD Spot Pair", "FOREX", "FOREX", "Major FX Pair", "USD", "EUR/USD", "EUR/USD", true),
                new CatalogEntry("USDINR", "FX:USDINR", "FX", "USD / INR Spot Pair", "FOREX", "FOREX", "INR Reference Rate", "INR", "USD/INR", "USD/INR", true),
                new CatalogEntry("GBPUSD", "FX:GBPUSD", "FX", "GBP / USD Spot Pair", "FOREX", "FOREX", "Major FX Pair", "USD", "GBP/USD", "GBP/USD", true),
                // Commodities
                new CatalogEntry("GOLD", "TVC:GOLD", "TVC", "Gold Spot (USD/oz)", "COMMODITY", "COMMODITY", "Precious Metals", "USD", null, "XAU/USD", true),
                new CatalogEntry("SILVER", "TVC:SILVER", "TVC", "Silver Spot (USD/oz)", "COMMODITY", "COMMODITY", "Precious Metals", "USD", null, "XAG/USD", true),
                new CatalogEntry("USOIL", "TVC:USOIL", "TVC", "WTI Crude Oil Spot", "COMMODITY", "COMMODITY", "Energy Commodity", "USD", null, "WTI/USD", true)
        );
    }

    private static List<MarketInstrument> buildSampleUniverse() {
        return List.of(
                instrument("RELIANCE", "Reliance Industries Ltd.", "STOCK", "Energy & Telecom",
                        "Energy, retail, and telecom conglomerate; top Nifty 50 index weight.",
                        new double[]{1195, 1218, 1240, 1205, 1265, 1292, 1270, 1310, 1288, 1325, 1312, 1345}),
                instrument("TCS", "Tata Consultancy Services Ltd.", "STOCK", "IT Services",
                        "Global IT outsourcing leader; exposed to US/EU enterprise tech spending & INR/USD.",
                        new double[]{3820, 3890, 3760, 3810, 3940, 4015, 3980, 4120, 4065, 4180, 4140, 4210}),
                instrument("HDFCBANK", "HDFC Bank Ltd.", "STOCK", "Banking & Finance",
                        "Large private-sector bank; sensitive to RBI repo rates, credit growth, and NIM.",
                        new double[]{1520, 1555, 1510, 1580, 1625, 1605, 1660, 1695, 1675, 1730, 1715, 1748}),
                instrument("INFY", "Infosys Ltd.", "STOCK", "IT Services",
                        "Tier-1 IT services exporter; moderate single-sector export concentration.",
                        new double[]{1490, 1545, 1480, 1525, 1610, 1690, 1650, 1740, 1710, 1815, 1790, 1842}),
                instrument("ICICIBANK", "ICICI Bank Ltd.", "STOCK", "Banking & Finance",
                        "Diversified retail & corporate private lender; tied to domestic credit cycle.",
                        new double[]{1085, 1115, 1140, 1125, 1180, 1215, 1195, 1250, 1235, 1285, 1272, 1304}),
                instrument("ITC", "ITC Ltd.", "STOCK", "FMCG & Consumer",
                        "Consumer staples, hotels & agribusiness; historically lower beta defensive equity.",
                        new double[]{428, 434, 441, 436, 449, 462, 458, 474, 469, 482, 478, 488}),
                instrument("SBIN", "State Bank of India", "STOCK", "PSU Banking",
                        "India's largest public-sector bank; higher cyclical sensitivity to PSU & macro cycles.",
                        new double[]{745, 768, 732, 790, 825, 804, 845, 812, 795, 838, 824, 856}),
                instrument("TATAMOTORS", "Tata Motors Ltd.", "STOCK", "Automobiles",
                        "Domestic EV/commercial vehicles & JLR luxury autos; higher cyclical volatility.",
                        new double[]{890, 945, 910, 985, 1040, 960, 920, 875, 840, 895, 878, 912}),
                instrument("SUNPHARMA", "Sun Pharmaceutical Industries Ltd.", "STOCK", "Healthcare & Pharma",
                        "Specialty & generic pharmaceuticals; defensive healthcare exposure with regulatory risk.",
                        new double[]{1510, 1548, 1590, 1572, 1635, 1680, 1710, 1745, 1720, 1785, 1768, 1812}),
                instrument("LT", "Larsen & Toubro Ltd.", "STOCK", "Infrastructure",
                        "Engineering, EPC & infrastructure; tied to government capex and order-book cycles.",
                        new double[]{3410, 3520, 3380, 3490, 3620, 3580, 3710, 3640, 3550, 3680, 3645, 3735}),
                instrument("NIFTYBEES", "Nippon India ETF Nifty 50 BeES", "ETF", "Broad Market Index ETF",
                        "Diversified across 50 largest NSE companies; single-country large-cap index exposure.",
                        new double[]{242, 246, 244, 249, 255, 258, 256, 263, 260, 267, 265, 270}),
                instrument("GOLDBEES", "Nippon India ETF Gold BeES", "ETF", "Commodity / Gold ETF",
                        "Tracks physical domestic gold prices; low correlation to equities, commodity price volatility.",
                        new double[]{56.4, 57.8, 59.1, 58.5, 60.2, 61.8, 61.1, 63.0, 62.4, 64.5, 64.1, 65.8}),
                instrument("JUNIORBEES", "Nippon India ETF Nifty Next 50 BeES", "ETF", "Large/Mid Index ETF",
                        "Tracks Nifty Next 50 basket; higher growth dispersion and volatility than Nifty 50.",
                        new double[]{615, 632, 618, 654, 688, 672, 705, 692, 668, 708, 698, 722}),
                instrument("PARAG_FLEXI_MF", "Parag Parikh Flexi Cap Fund (Direct)", "MUTUAL_FUND", "Flexi-Cap Equity MF",
                        "Multi-cap domestic & select global equity mutual fund; diversified across sectors.",
                        new double[]{71.2, 72.8, 73.5, 74.1, 76.4, 77.9, 77.1, 79.5, 78.8, 81.2, 80.7, 82.6}),
                instrument("HDFC_MIDCAP_MF", "HDFC Mid-Cap Opportunities Fund (Direct)", "MUTUAL_FUND", "Mid-Cap Equity MF",
                        "Mid-cap focused mutual fund; significantly higher drawdown & liquidity risk than large-cap funds.",
                        new double[]{148, 154, 150, 159, 168, 164, 173, 170, 163, 174, 171, 178}),
                instrument("SBI_NIFTY_MF", "SBI Nifty Index Fund (Direct)", "MUTUAL_FUND", "Index Mutual Fund",
                        "Passive Nifty 50 index mutual fund; low expense ratio, market-beta equity risk.",
                        new double[]{194, 197, 195, 200, 205, 208, 206, 211, 209, 215, 213, 218})
        );
    }

    private static MarketInstrument instrument(String symbol, String name, String type, String sector,
                                               String concentrationNote, double[] monthlyCloses) {
        String[] labels = {"M-11", "M-10", "M-9", "M-8", "M-7", "M-6", "M-5", "M-4", "M-3", "M-2", "Prev", "Latest"};
        List<HistoricalPoint> series = new ArrayList<>();
        List<Double> monthlyReturns = new ArrayList<>();
        double peak = monthlyCloses[0];
        double maxDrawdown = 0.0;

        for (int i = 0; i < monthlyCloses.length; i++) {
            double c = monthlyCloses[i];
            series.add(new HistoricalPoint(labels[i], BigDecimal.valueOf(c).setScale(2, RoundingMode.HALF_UP)));
            if (c > peak) peak = c;
            double dd = ((peak - c) / peak) * 100.0;
            if (dd > maxDrawdown) maxDrawdown = dd;
            if (i > 0) {
                monthlyReturns.add((c - monthlyCloses[i - 1]) / monthlyCloses[i - 1]);
            }
        }

        double mean = monthlyReturns.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        double variance = monthlyReturns.stream().mapToDouble(r -> Math.pow(r - mean, 2)).average().orElse(0.0);
        double annualizedVol = Math.sqrt(variance) * Math.sqrt(12.0) * 100.0;

        BigDecimal current = BigDecimal.valueOf(monthlyCloses[monthlyCloses.length - 1]).setScale(2, RoundingMode.HALF_UP);
        BigDecimal prev = BigDecimal.valueOf(monthlyCloses[monthlyCloses.length - 2]).setScale(2, RoundingMode.HALF_UP);
        BigDecimal chgPct = current.subtract(prev).divide(prev, 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);

        return new MarketInstrument(
                symbol, name, type, sector, current, prev, chgPct,
                BigDecimal.valueOf(annualizedVol).setScale(2, RoundingMode.HALF_UP),
                BigDecimal.valueOf(maxDrawdown).setScale(2, RoundingMode.HALF_UP),
                concentrationNote, SAMPLE_SOURCE, true, series
        );
    }
}
