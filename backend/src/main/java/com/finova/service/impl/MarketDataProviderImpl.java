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
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@Service
public class MarketDataProviderImpl implements MarketDataProvider {

    private static final Logger log = LoggerFactory.getLogger(MarketDataProviderImpl.class);
    private static final String SAMPLE_SOURCE = "FINOVA Curated Educational Baseline (Historical Reference Only)";
    private static final Pattern SAFE_TICKER_PATTERN = Pattern.compile("^[A-Z0-9._-]{1,20}$");

    @Value("${app.market.alpha-vantage-key:}")
    private String alphaVantageKey;

    @Value("${app.market.twelve-data-key:}")
    private String twelveDataKey;

    @Value("${app.market.max-quote-age-minutes:120}")
    private long maxQuoteAgeMinutes = 120;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate;
    private final Map<String, CachedLiveQuote> liveCache = new ConcurrentHashMap<>();

    private record CachedLiveQuote(
            BigDecimal price,
            BigDecimal prevClose,
            BigDecimal changePct,
            String source,
            String quoteStatus,
            boolean marketOpen,
            boolean delayed,
            String statusNote,
            Instant quoteTimestamp,
            Instant fetchedAt
    ) {}

    private record ProviderFetchOutcome(
            CachedLiveQuote quote,
            String errorStatus,
            String errorMessage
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
            String twelveDataExchange,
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
        this(restTemplate, alphaVantageKey, twelveDataKey, 120L);
    }

    public MarketDataProviderImpl(RestTemplate restTemplate, String alphaVantageKey, String twelveDataKey, long maxQuoteAgeMinutes) {
        this.restTemplate = restTemplate;
        this.alphaVantageKey = alphaVantageKey;
        this.twelveDataKey = twelveDataKey;
        this.maxQuoteAgeMinutes = maxQuoteAgeMinutes;
    }

    private static final List<MarketInstrument> SAMPLE_UNIVERSE = buildSampleUniverse();
    private static final List<CatalogEntry> TRADING_CATALOG = buildTradingCatalog();

    @Override
    public boolean isLiveMarketDataConfigured() {
        return hasKey(twelveDataKey) || hasKey(alphaVantageKey);
    }

    @Override
    public String getConfiguredProviderName() {
        if (hasKey(twelveDataKey) && hasKey(alphaVantageKey)) return "Twelve Data + Alpha Vantage";
        if (hasKey(twelveDataKey)) return "Twelve Data";
        if (hasKey(alphaVantageKey)) return "Alpha Vantage";
        return "Not Configured";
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
        CatalogEntry resolved = resolveCatalogEntry(symbol);
        if (resolved == null) return Optional.empty();
        return Optional.of(toTradingInstrument(resolved, true));
    }

    private CatalogEntry resolveCatalogEntry(String rawInput) {
        String raw = rawInput.trim().toUpperCase(Locale.ROOT);
        String bare = normalizeBareSymbol(raw);
        boolean hasExplicitExchangePrefix = raw.contains(":") || raw.endsWith(".NSE") || raw.endsWith(".BSE");

        Optional<CatalogEntry> exact = TRADING_CATALOG.stream()
                .filter(e -> e.symbol().equalsIgnoreCase(raw)
                        || e.tradingViewSymbol().equalsIgnoreCase(raw)
                        || (!hasExplicitExchangePrefix && e.symbol().equalsIgnoreCase(bare)))
                .findFirst();
        if (exact.isPresent()) {
            return exact.get();
        }

        // Dynamic symbol mapping for arbitrary valid exchange-prefixed or NSE ticker symbols
        String exchange = "NSE";
        String ticker = raw;
        if (raw.contains(":")) {
            String[] parts = raw.split(":", 2);
            exchange = parts[0].trim();
            ticker = parts[1].trim();
        } else if (raw.endsWith(".NSE")) {
            exchange = "NSE";
            ticker = raw.substring(0, raw.length() - 4);
        } else if (raw.endsWith(".BSE")) {
            exchange = "BSE";
            ticker = raw.substring(0, raw.length() - 4);
        }

        if (!SAFE_TICKER_PATTERN.matcher(ticker).matches()) {
            return null;
        }

        String tvSym = exchange + ":" + ticker;
        String marketCat = switch (exchange) {
            case "BSE" -> "BSE";
            case "NASDAQ", "NYSE", "AMEX" -> "US";
            case "FX" -> "FOREX";
            default -> "NSE";
        };
        String currency = ("US".equals(marketCat) || "FOREX".equals(marketCat)) ? "USD" : "INR";
        String tdSym = "FOREX".equals(marketCat) && ticker.length() == 6
                ? ticker.substring(0, 3) + "/" + ticker.substring(3)
                : ticker;
        String tdExch = switch (marketCat) {
            case "NSE" -> "NSE";
            case "BSE" -> "BSE";
            case "US" -> exchange;
            default -> null;
        };
        // Strictly do NOT route NSE equities to Alpha Vantage .BSE (avoids mixing BSE prices onto NSE orders)
        String avSym = switch (marketCat) {
            case "BSE" -> ticker + ".BSE";
            case "US" -> ticker;
            case "FOREX" -> ticker.length() == 6 ? ticker.substring(0, 3) + "/" + ticker.substring(3) : ticker;
            default -> null;
        };
        return new CatalogEntry(
                ticker, tvSym, exchange, ticker + " (" + exchange + ")",
                "FOREX".equals(marketCat) ? "FOREX" : "STOCK",
                marketCat, "Equity / Market Security", currency, avSym, tdSym, tdExch, true
        );
    }

    private String preferredProviderSymbol(CatalogEntry entry) {
        if (hasKey(twelveDataKey) && entry.twelveDataSymbol() != null) {
            return entry.twelveDataExchange() != null
                    ? entry.twelveDataSymbol() + ":" + entry.twelveDataExchange()
                    : entry.twelveDataSymbol();
        }
        if (hasKey(alphaVantageKey) && entry.alphaVantageSymbol() != null) {
            return entry.alphaVantageSymbol();
        }
        return entry.twelveDataExchange() != null
                ? entry.twelveDataSymbol() + ":" + entry.twelveDataExchange()
                : entry.tradingViewSymbol();
    }

    private TradingInstrument toTradingInstrument(CatalogEntry entry, boolean fetchLiveIfConfigured) {
        String providerSym = preferredProviderSymbol(entry);
        boolean openSession = !isExchangeClosed(entry.marketCategory());

        if (!entry.tradable()) {
            return new TradingInstrument(
                    entry.symbol(), entry.tradingViewSymbol(), entry.exchange(), providerSym, entry.name(),
                    entry.assetType(), entry.marketCategory(), entry.sector(), entry.currency(),
                    null, null, null,
                    "CHART_ONLY_INDEX", openSession, true,
                    "Benchmark index displayed on TradingView chart. Select an index ETF (e.g. NIFTYBEES) for simulated trades.",
                    "TradingView Chart Index", null, false
            );
        }

        if (!isLiveMarketDataConfigured()) {
            return new TradingInstrument(
                    entry.symbol(), entry.tradingViewSymbol(), entry.exchange(), providerSym, entry.name(),
                    entry.assetType(), entry.marketCategory(), entry.sector(), entry.currency(),
                    null, null, null,
                    "PROVIDER_UNCONFIGURED", openSession, true,
                    "Live market-data API key missing (configure TWELVE_DATA_API_KEY or MARKET_DATA_API_KEY in backend env). Virtual execution is paused so FINOVA never fabricates quotes.",
                    "Not Configured", null, false
            );
        }

        if (!fetchLiveIfConfigured) {
            CachedLiveQuote cached = liveCache.get(entry.symbol());
            if (cached != null && cached.fetchedAt().isAfter(Instant.now().minusSeconds(180))) {
                return buildLiveTradingInstrument(entry, providerSym, cached);
            }
            return new TradingInstrument(
                    entry.symbol(), entry.tradingViewSymbol(), entry.exchange(), providerSym, entry.name(),
                    entry.assetType(), entry.marketCategory(), entry.sector(), entry.currency(),
                    null, null, null,
                    "QUOTE_ON_SELECT", openSession, true,
                    "Select symbol to request the latest quote from " + getConfiguredProviderName() + ".",
                    getConfiguredProviderName(), null, false
            );
        }

        ProviderFetchOutcome outcome = fetchLiveQuoteOutcome(entry);
        if (outcome.quote() == null) {
            String errStatus = outcome.errorStatus() != null ? outcome.errorStatus() : "UNAVAILABLE";
            String errMsg = outcome.errorMessage() != null ? outcome.errorMessage()
                    : "Quote unavailable from configured provider for " + providerSym + ".";
            return new TradingInstrument(
                    entry.symbol(), entry.tradingViewSymbol(), entry.exchange(), providerSym, entry.name(),
                    entry.assetType(), entry.marketCategory(), entry.sector(), entry.currency(),
                    null, null, null,
                    errStatus, openSession, true, errMsg,
                    getConfiguredProviderName(), null, false
            );
        }

        CachedLiveQuote q = outcome.quote();
        // Staleness check against threshold during open market sessions
        if (q.marketOpen() && q.quoteTimestamp() != null
                && q.quoteTimestamp().isBefore(Instant.now().minus(Duration.ofMinutes(maxQuoteAgeMinutes)))) {
            return new TradingInstrument(
                    entry.symbol(), entry.tradingViewSymbol(), entry.exchange(), providerSym, entry.name(),
                    entry.assetType(), entry.marketCategory(), entry.sector(), entry.currency(),
                    q.price(), q.prevClose(), q.changePct(),
                    "STALE_QUOTE", true, true,
                    "Quote age exceeds " + maxQuoteAgeMinutes + " minute staleness limit; execution blocked until fresh data arrives.",
                    q.source(), q.quoteTimestamp(), false
            );
        }

        return buildLiveTradingInstrument(entry, providerSym, q);
    }

    private TradingInstrument buildLiveTradingInstrument(CatalogEntry entry, String providerSym, CachedLiveQuote quote) {
        return new TradingInstrument(
                entry.symbol(), entry.tradingViewSymbol(), entry.exchange(), providerSym, entry.name(),
                entry.assetType(), entry.marketCategory(), entry.sector(), entry.currency(),
                quote.price(), quote.prevClose(), quote.changePct(),
                quote.quoteStatus(), quote.marketOpen(), quote.delayed(),
                quote.statusNote(), quote.source(), quote.quoteTimestamp(),
                quote.price() != null && quote.price().compareTo(BigDecimal.ZERO) > 0
        );
    }

    private ProviderFetchOutcome fetchLiveQuoteOutcome(CatalogEntry entry) {
        String cacheKey = entry.tradingViewSymbol();
        CachedLiveQuote cached = liveCache.get(cacheKey);
        if (cached != null && cached.fetchedAt().isAfter(Instant.now().minusSeconds(120))) {
            return new ProviderFetchOutcome(cached, null, null);
        }

        ProviderFetchOutcome lastOutcome = null;
        if (hasKey(twelveDataKey) && entry.twelveDataSymbol() != null) {
            lastOutcome = fetchFromTwelveData(entry);
            if (lastOutcome.quote() != null) {
                liveCache.put(cacheKey, lastOutcome.quote());
                return lastOutcome;
            }
        }
        if (hasKey(alphaVantageKey) && entry.alphaVantageSymbol() != null) {
            ProviderFetchOutcome avOutcome = fetchFromAlphaVantage(entry);
            if (avOutcome.quote() != null) {
                liveCache.put(cacheKey, avOutcome.quote());
                return avOutcome;
            }
            if (lastOutcome == null) lastOutcome = avOutcome;
        }
        if (lastOutcome != null) {
            return lastOutcome;
        }
        if ("NSE".equalsIgnoreCase(entry.exchange()) && !hasKey(twelveDataKey) && hasKey(alphaVantageKey)) {
            return new ProviderFetchOutcome(null, "PROVIDER_EXCHANGE_UNSUPPORTED",
                    "Alpha Vantage does not support direct NSE exchange feeds (NSE:" + entry.symbol()
                            + "). Configure TWELVE_DATA_API_KEY for NSE or select a BSE listing (e.g. BSE:RELIANCE).");
        }
        return new ProviderFetchOutcome(null, "INVALID_SYMBOL",
                "Symbol " + entry.tradingViewSymbol() + " is not mapped on the configured market-data provider.");
    }

    private ProviderFetchOutcome fetchFromTwelveData(CatalogEntry entry) {
        String sym = entry.twelveDataSymbol();
        String exch = entry.twelveDataExchange();
        String displaySym = exch != null ? sym + ":" + exch : sym;
        try {
            StringBuilder urlBuilder = new StringBuilder("https://api.twelvedata.com/quote?symbol=")
                    .append(sym);
            if (exch != null && !exch.isBlank()) {
                urlBuilder.append("&exchange=").append(exch);
            }
            urlBuilder.append("&apikey=").append(twelveDataKey.trim());

            ResponseEntity<String> res = restTemplate.getForEntity(urlBuilder.toString(), String.class);
            if (res.getStatusCode().is2xxSuccessful() && res.getBody() != null) {
                JsonNode root = objectMapper.readTree(res.getBody());
                if (root.has("status") && "error".equalsIgnoreCase(root.path("status").asText())) {
                    int code = root.path("code").asInt(400);
                    String msg = root.path("message").asText("Twelve Data error");
                    return classifyTwelveDataError(code, msg, displaySym, entry.exchange());
                }

                // Validate returned instrument metadata (exchange & currency integrity)
                String returnedExchange = root.path("exchange").asText("");
                String returnedCurrency = root.path("currency").asText("");
                String returnedSym = root.path("symbol").asText("");
                if (exch != null && !returnedExchange.isBlank() && !isExchangeCompatible(exch, returnedExchange)) {
                    return new ProviderFetchOutcome(null, "EXCHANGE_MISMATCH",
                            "Provider returned unexpected exchange '" + returnedExchange + "' for requested " + exch + " instrument " + sym + ".");
                }
                if (entry.currency() != null && !returnedCurrency.isBlank() && !entry.currency().equalsIgnoreCase(returnedCurrency)) {
                    return new ProviderFetchOutcome(null, "EXCHANGE_MISMATCH",
                            "Provider returned currency '" + returnedCurrency + "' instead of expected " + entry.currency() + " for " + displaySym + ".");
                }

                String closeStr = root.path("close").asText("");
                String prevStr = root.path("previous_close").asText("");
                String pctStr = root.path("percent_change").asText("");
                boolean isMarketOpen = root.path("is_market_open").asBoolean(!isExchangeClosed(entry.marketCategory()));
                long tsEpoch = root.path("timestamp").asLong(0L);
                String dtStr = root.path("datetime").asText("");
                Instant qTimestamp = tsEpoch > 0 ? Instant.ofEpochSecond(tsEpoch) : Instant.now();

                if (!closeStr.isBlank()) {
                    BigDecimal price = new BigDecimal(closeStr).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal prev = !prevStr.isBlank() ? new BigDecimal(prevStr).setScale(2, RoundingMode.HALF_UP) : price;
                    BigDecimal chg;
                    if (!pctStr.isBlank()) {
                        chg = new BigDecimal(pctStr).setScale(2, RoundingMode.HALF_UP);
                    } else {
                        chg = prev.compareTo(BigDecimal.ZERO) > 0
                                ? price.subtract(prev).divide(prev, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
                                : BigDecimal.ZERO;
                    }
                    String metaLabel = !returnedSym.isBlank() ? returnedSym + (!returnedExchange.isBlank() ? ":" + returnedExchange : "") : displaySym;
                    String status = isMarketOpen ? "LIVE_DELAYED" : "MARKET_CLOSED";
                    String note = isMarketOpen
                            ? "Twelve Data quote feed for " + metaLabel + (dtStr.isBlank() ? "" : " (" + dtStr + ")") + " — delayed/indicative session."
                            : "Market closed (" + entry.exchange() + "); using settled close " + (!dtStr.isBlank() ? "(" + dtStr + ") " : "") + "from Twelve Data.";
                    CachedLiveQuote q = new CachedLiveQuote(
                            price, prev, chg, "Twelve Data (" + metaLabel + ")",
                            status, isMarketOpen, true, note, qTimestamp, Instant.now()
                    );
                    return new ProviderFetchOutcome(q, null, null);
                }
                return new ProviderFetchOutcome(null, "UNAVAILABLE", "Twelve Data returned an empty quote for " + displaySym + ".");
            }
        } catch (HttpClientErrorException httpEx) {
            return classifyTwelveDataError(httpEx.getStatusCode().value(), httpEx.getResponseBodyAsString(), displaySym, entry.exchange());
        } catch (Exception ex) {
            log.warn("Twelve Data request failed for {}: {}", displaySym, ex.getMessage());
            return new ProviderFetchOutcome(null, "UNAVAILABLE", "Twelve Data connection failed: " + ex.getMessage());
        }
        return new ProviderFetchOutcome(null, "UNAVAILABLE", "Twelve Data returned no response.");
    }

    private static boolean isExchangeCompatible(String expectedExch, String returnedExch) {
        String exp = expectedExch.trim().toUpperCase(Locale.ROOT);
        String ret = returnedExch.trim().toUpperCase(Locale.ROOT);
        if (ret.contains(exp)) return true;
        if ("NSE".equals(exp) && ret.contains("XNSE")) return true;
        if ("BSE".equals(exp) && ret.contains("XBOM")) return true;
        if ("NASDAQ".equals(exp) && ret.contains("XNAS")) return true;
        return "NYSE".equals(exp) && ret.contains("XNYS");
    }

    private ProviderFetchOutcome classifyTwelveDataError(int code, String rawMsg, String sym, String exchange) {
        String lower = rawMsg != null ? rawMsg.toLowerCase(Locale.ROOT) : "";
        if (code == 401 || lower.contains("apikey is invalid") || lower.contains("invalid api key")) {
            return new ProviderFetchOutcome(null, "PROVIDER_AUTH_FAILED",
                    "Twelve Data rejected TWELVE_DATA_API_KEY (401 Unauthorized). Verify the key in Render.");
        }
        if (code == 403 || lower.contains("grow") || lower.contains("pro") || lower.contains("plan") || lower.contains("upgrade")) {
            return new ProviderFetchOutcome(null, "PLAN_RESTRICTED",
                    "Twelve Data subscription does not cover " + exchange + " symbol " + sym + " (Indian NSE/BSE exchanges require Twelve Data Grow/Pro plan).");
        }
        if (code == 429 || lower.contains("limit") || lower.contains("credits")) {
            return new ProviderFetchOutcome(null, "RATE_LIMITED",
                    "Twelve Data API rate limit / credit quota exceeded. Retry in a minute.");
        }
        if (code == 404 || code == 400 || lower.contains("not found") || lower.contains("invalid symbol") || lower.contains("missing or invalid")) {
            return new ProviderFetchOutcome(null, "INVALID_SYMBOL",
                    "Symbol " + sym + " was rejected as an invalid or unrecognized symbol by Twelve Data.");
        }
        return new ProviderFetchOutcome(null, "UNAVAILABLE",
                "Twelve Data quote unavailable for " + sym + ": " + (rawMsg != null ? rawMsg : "HTTP " + code));
    }

    private ProviderFetchOutcome fetchFromAlphaVantage(CatalogEntry entry) {
        String sym = entry.alphaVantageSymbol();
        try {
            if ("FOREX".equalsIgnoreCase(entry.assetType()) && sym.contains("/")) {
                String[] pair = sym.split("/");
                String url = "https://www.alphavantage.co/query?function=CURRENCY_EXCHANGE_RATE&from_currency="
                        + pair[0] + "&to_currency=" + pair[1] + "&apikey=" + alphaVantageKey.trim();
                ResponseEntity<String> res = restTemplate.getForEntity(url, String.class);
                if (res.getStatusCode().is2xxSuccessful() && res.getBody() != null) {
                    JsonNode root = objectMapper.readTree(res.getBody());
                    if (root.has("Note") || root.has("Information")) {
                        return new ProviderFetchOutcome(null, "RATE_LIMITED", "Alpha Vantage API rate limit reached.");
                    }
                    JsonNode node = root.path("Realtime Currency Exchange Rate");
                    String rateStr = node.path("5. Exchange Rate").asText("");
                    String refreshed = node.path("6. Last Refreshed").asText("");
                    if (!rateStr.isBlank()) {
                        BigDecimal price = new BigDecimal(rateStr).setScale(2, RoundingMode.HALF_UP);
                        CachedLiveQuote q = new CachedLiveQuote(
                                price, price, BigDecimal.ZERO,
                                "Alpha Vantage Currency Exchange Rate",
                                "LIVE_DELAYED", !isExchangeClosed("FOREX"), true,
                                "Indicative FX quote refreshed " + (!refreshed.isBlank() ? refreshed : "recently") + ".",
                                Instant.now(), Instant.now()
                        );
                        return new ProviderFetchOutcome(q, null, null);
                    }
                }
                return new ProviderFetchOutcome(null, "UNAVAILABLE", "Alpha Vantage FX quote missing for " + sym);
            }

            String url = "https://www.alphavantage.co/query?function=GLOBAL_QUOTE&symbol="
                    + sym + "&apikey=" + alphaVantageKey.trim();
            ResponseEntity<String> res = restTemplate.getForEntity(url, String.class);
            if (res.getStatusCode().is2xxSuccessful() && res.getBody() != null) {
                JsonNode root = objectMapper.readTree(res.getBody());
                if (root.has("Note") || root.has("Information")) {
                    return new ProviderFetchOutcome(null, "RATE_LIMITED", "Alpha Vantage API rate limit / daily quota reached.");
                }
                if (root.has("Error Message")) {
                    return new ProviderFetchOutcome(null, "SYMBOL_UNSUPPORTED",
                            "Alpha Vantage does not recognize symbol " + sym + ".");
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
                    boolean closedOrHoliday = isExchangeClosed(entry.marketCategory());
                    String status = closedOrHoliday ? "MARKET_CLOSED" : "LIVE_DELAYED";
                    String note = closedOrHoliday
                            ? "Exchange currently closed (" + entry.exchange() + "); using latest settled close (" + latestDay + ") from Alpha Vantage."
                            : "Alpha Vantage Global Quote (" + (!latestDay.isBlank() ? latestDay : "delayed feed") + ").";
                    CachedLiveQuote q = new CachedLiveQuote(
                            price, prev, chg, "Alpha Vantage Global Quote (" + sym + ")",
                            status, !closedOrHoliday, true, note, Instant.now(), Instant.now()
                    );
                    return new ProviderFetchOutcome(q, null, null);
                }
                return new ProviderFetchOutcome(null, "SYMBOL_UNSUPPORTED",
                        "Alpha Vantage returned no quote data for " + sym + ".");
            }
        } catch (Exception ex) {
            log.warn("Alpha Vantage fetch failed for {}: {}", sym, ex.getMessage());
            return new ProviderFetchOutcome(null, "UNAVAILABLE", "Alpha Vantage connection error: " + ex.getMessage());
        }
        return new ProviderFetchOutcome(null, "UNAVAILABLE", "Alpha Vantage unavailable.");
    }

    private static boolean isExchangeClosed(String marketCategory) {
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
        if (!isLiveMarketDataConfigured() || !"STOCK".equalsIgnoreCase(base.assetType())) {
            return base;
        }
        CatalogEntry entry = TRADING_CATALOG.stream()
                .filter(e -> e.symbol().equalsIgnoreCase(base.symbol()))
                .findFirst().orElse(null);
        if (entry == null) return base;
        ProviderFetchOutcome outcome = fetchLiveQuoteOutcome(entry);
        if (outcome.quote() != null) {
            return withLiveQuote(base, outcome.quote());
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
                // NSE Stocks & ETFs (direct NSE exchange identifiers; NEVER mapped to .BSE on Alpha Vantage)
                new CatalogEntry("RELIANCE", "NSE:RELIANCE", "NSE", "Reliance Industries Ltd.", "STOCK", "NSE", "Energy & Telecom", "INR", null, "RELIANCE", "NSE", true),
                new CatalogEntry("TCS", "NSE:TCS", "NSE", "Tata Consultancy Services Ltd.", "STOCK", "NSE", "IT Services", "INR", null, "TCS", "NSE", true),
                new CatalogEntry("INFY", "NSE:INFY", "NSE", "Infosys Ltd.", "STOCK", "NSE", "IT Services", "INR", null, "INFY", "NSE", true),
                new CatalogEntry("HDFCBANK", "NSE:HDFCBANK", "NSE", "HDFC Bank Ltd.", "STOCK", "NSE", "Banking & Finance", "INR", null, "HDFCBANK", "NSE", true),
                new CatalogEntry("ICICIBANK", "NSE:ICICIBANK", "NSE", "ICICI Bank Ltd.", "STOCK", "NSE", "Banking & Finance", "INR", null, "ICICIBANK", "NSE", true),
                new CatalogEntry("SBIN", "NSE:SBIN", "NSE", "State Bank of India", "STOCK", "NSE", "PSU Banking", "INR", null, "SBIN", "NSE", true),
                new CatalogEntry("ITC", "NSE:ITC", "NSE", "ITC Ltd.", "STOCK", "NSE", "FMCG & Consumer", "INR", null, "ITC", "NSE", true),
                new CatalogEntry("TATAMOTORS", "NSE:TATAMOTORS", "NSE", "Tata Motors Ltd.", "STOCK", "NSE", "Automobiles", "INR", null, "TATAMOTORS", "NSE", true),
                new CatalogEntry("SUNPHARMA", "NSE:SUNPHARMA", "NSE", "Sun Pharmaceutical Industries", "STOCK", "NSE", "Healthcare", "INR", null, "SUNPHARMA", "NSE", true),
                new CatalogEntry("LT", "NSE:LT", "NSE", "Larsen & Toubro Ltd.", "STOCK", "NSE", "Infrastructure", "INR", null, "LT", "NSE", true),
                new CatalogEntry("WIPRO", "NSE:WIPRO", "NSE", "Wipro Ltd.", "STOCK", "NSE", "IT Services", "INR", null, "WIPRO", "NSE", true),
                new CatalogEntry("BHARTIARTL", "NSE:BHARTIARTL", "NSE", "Bharti Airtel Ltd.", "STOCK", "NSE", "Telecom", "INR", null, "BHARTIARTL", "NSE", true),
                new CatalogEntry("NIFTYBEES", "NSE:NIFTYBEES", "NSE", "Nippon India ETF Nifty 50 BeES", "ETF", "NSE", "Broad Market Index ETF", "INR", null, "NIFTYBEES", "NSE", true),
                new CatalogEntry("GOLDBEES", "NSE:GOLDBEES", "NSE", "Nippon India ETF Gold BeES", "ETF", "NSE", "Gold Commodity ETF", "INR", null, "GOLDBEES", "NSE", true),
                new CatalogEntry("JUNIORBEES", "NSE:JUNIORBEES", "NSE", "Nippon India ETF Nifty Next 50", "ETF", "NSE", "Large/Mid Index ETF", "INR", null, "JUNIORBEES", "NSE", true),
                // BSE Listings (explicit BSE exchange suffix/identifier)
                new CatalogEntry("RELIANCE_BSE", "BSE:RELIANCE", "BSE", "Reliance Industries Ltd. (BSE)", "STOCK", "BSE", "Energy & Telecom", "INR", "RELIANCE.BSE", "RELIANCE", "BSE", true),
                new CatalogEntry("TCS_BSE", "BSE:TCS", "BSE", "Tata Consultancy Services (BSE)", "STOCK", "BSE", "IT Services", "INR", "TCS.BSE", "TCS", "BSE", true),
                new CatalogEntry("INFY_BSE", "BSE:INFY", "BSE", "Infosys Ltd. (BSE)", "STOCK", "BSE", "IT Services", "INR", "INFY.BSE", "INFY", "BSE", true),
                new CatalogEntry("HDFCBANK_BSE", "BSE:HDFCBANK", "BSE", "HDFC Bank Ltd. (BSE)", "STOCK", "BSE", "Banking & Finance", "INR", "HDFCBANK.BSE", "HDFCBANK", "BSE", true),
                new CatalogEntry("ICICIBANK_BSE", "BSE:ICICIBANK", "BSE", "ICICI Bank Ltd. (BSE)", "STOCK", "BSE", "Banking & Finance", "INR", "ICICIBANK.BSE", "ICICIBANK", "BSE", true),
                new CatalogEntry("SBIN_BSE", "BSE:SBIN", "BSE", "State Bank of India (BSE)", "STOCK", "BSE", "PSU Banking", "INR", "SBIN.BSE", "SBIN", "BSE", true),
                // International US Stocks
                new CatalogEntry("AAPL", "NASDAQ:AAPL", "NASDAQ", "Apple Inc.", "STOCK", "US", "Consumer Tech", "USD", "AAPL", "AAPL", "NASDAQ", true),
                new CatalogEntry("MSFT", "NASDAQ:MSFT", "NASDAQ", "Microsoft Corporation", "STOCK", "US", "Enterprise Cloud", "USD", "MSFT", "MSFT", "NASDAQ", true),
                new CatalogEntry("NVDA", "NASDAQ:NVDA", "NASDAQ", "NVIDIA Corporation", "STOCK", "US", "Semiconductors", "USD", "NVDA", "NVDA", "NASDAQ", true),
                new CatalogEntry("GOOGL", "NASDAQ:GOOGL", "NASDAQ", "Alphabet Inc.", "STOCK", "US", "Internet & AI", "USD", "GOOGL", "GOOGL", "NASDAQ", true),
                // Indices (Chart-Only via TradingView)
                new CatalogEntry("NIFTY", "NSE:NIFTY", "NSE", "Nifty 50 Benchmark Index", "INDEX", "INDEX", "Indian Equity Index", "INR", null, null, null, false),
                new CatalogEntry("BANKNIFTY", "NSE:BANKNIFTY", "NSE", "Nifty Bank Benchmark Index", "INDEX", "INDEX", "Indian Banking Index", "INR", null, null, null, false),
                new CatalogEntry("SENSEX", "BSE:SENSEX", "BSE", "S&P BSE Sensex Index", "INDEX", "INDEX", "Indian Equity Index", "INR", null, null, null, false),
                // Forex Pairs
                new CatalogEntry("EURUSD", "FX:EURUSD", "FX", "EUR / USD Spot Pair", "FOREX", "FOREX", "Major FX Pair", "USD", "EUR/USD", "EUR/USD", null, true),
                new CatalogEntry("USDINR", "FX:USDINR", "FX", "USD / INR Spot Pair", "FOREX", "FOREX", "INR Reference Rate", "INR", "USD/INR", "USD/INR", null, true),
                new CatalogEntry("GBPUSD", "FX:GBPUSD", "FX", "GBP / USD Spot Pair", "FOREX", "FOREX", "Major FX Pair", "USD", "GBP/USD", "GBP/USD", null, true),
                // Commodities
                new CatalogEntry("GOLD", "TVC:GOLD", "TVC", "Gold Spot (USD/oz)", "COMMODITY", "COMMODITY", "Precious Metals", "USD", null, "XAU/USD", null, true),
                new CatalogEntry("SILVER", "TVC:SILVER", "TVC", "Silver Spot (USD/oz)", "COMMODITY", "COMMODITY", "Precious Metals", "USD", null, "XAG/USD", null, true),
                new CatalogEntry("USOIL", "TVC:USOIL", "TVC", "WTI Crude Oil Spot", "COMMODITY", "COMMODITY", "Energy Commodity", "USD", null, "WTI/USD", null, true)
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
