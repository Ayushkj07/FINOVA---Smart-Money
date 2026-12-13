package com.finova.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.service.MarketDataProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class MarketDataProviderImpl implements MarketDataProvider {

    private static final Logger log = LoggerFactory.getLogger(MarketDataProviderImpl.class);
    private static final String SAMPLE_SOURCE = "FINOVA Curated Sample Dataset (Not Live Exchange Feed)";

    @Value("${app.market.alpha-vantage-key:}")
    private String alphaVantageKey;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate;
    private final Map<String, CachedLiveQuote> liveCache = new ConcurrentHashMap<>();

    private record CachedLiveQuote(BigDecimal price, BigDecimal prevClose, BigDecimal changePct, Instant fetchedAt) {}

    public MarketDataProviderImpl() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(6000);
        factory.setReadTimeout(8000);
        this.restTemplate = new RestTemplate(factory);
    }

    private static final List<MarketInstrument> SAMPLE_UNIVERSE = buildSampleUniverse();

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
                out.add(enrichWithOptionalLiveQuote(item));
            }
        }
        return out;
    }

    @Override
    public Optional<MarketInstrument> getInstrument(String symbol) {
        if (symbol == null || symbol.isBlank()) return Optional.empty();
        String norm = symbol.trim().toUpperCase(Locale.ROOT);
        return SAMPLE_UNIVERSE.stream()
                .filter(i -> i.symbol().equalsIgnoreCase(norm))
                .findFirst()
                .map(this::enrichWithOptionalLiveQuote);
    }

    private MarketInstrument enrichWithOptionalLiveQuote(MarketInstrument base) {
        if (alphaVantageKey == null || alphaVantageKey.isBlank() || alphaVantageKey.startsWith("${")
                || !"STOCK".equalsIgnoreCase(base.assetType())) {
            return base;
        }
        CachedLiveQuote cached = liveCache.get(base.symbol());
        if (cached != null && cached.fetchedAt().isAfter(Instant.now().minusSeconds(300))) {
            return withLiveQuote(base, cached);
        }
        try {
            String querySymbol = base.symbol() + ".BSE";
            String url = "https://www.alphavantage.co/query?function=GLOBAL_QUOTE&symbol=" + querySymbol + "&apikey=" + alphaVantageKey.trim();
            ResponseEntity<String> res = restTemplate.getForEntity(url, String.class);
            if (res.getStatusCode().is2xxSuccessful() && res.getBody() != null) {
                JsonNode quote = objectMapper.readTree(res.getBody()).path("Global Quote");
                String priceStr = quote.path("05. price").asText("");
                String prevStr = quote.path("08. previous close").asText("");
                if (!priceStr.isBlank()) {
                    BigDecimal price = new BigDecimal(priceStr).setScale(2, RoundingMode.HALF_UP);
                    BigDecimal prev = !prevStr.isBlank() ? new BigDecimal(prevStr).setScale(2, RoundingMode.HALF_UP) : base.previousClose();
                    BigDecimal chg = prev.compareTo(BigDecimal.ZERO) > 0
                            ? price.subtract(prev).divide(prev, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO;
                    CachedLiveQuote live = new CachedLiveQuote(price, prev, chg, Instant.now());
                    liveCache.put(base.symbol(), live);
                    return withLiveQuote(base, live);
                }
            }
        } catch (Exception ex) {
            log.debug("Live market lookup unavailable for {}, using labelled sample dataset: {}", base.symbol(), ex.getMessage());
        }
        return base;
    }

    private MarketInstrument withLiveQuote(MarketInstrument base, CachedLiveQuote live) {
        return new MarketInstrument(
                base.symbol(), base.name(), base.assetType(), base.sector(),
                live.price(), live.prevClose(), live.changePct(),
                base.annualizedVolatilityPct(), base.maxDrawdownPct(),
                base.concentrationNote(), "Alpha Vantage Live Quote + Historical Baseline", false,
                base.history()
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
