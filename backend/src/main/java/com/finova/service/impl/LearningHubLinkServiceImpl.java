package com.finova.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.dto.education.EducationDtos.*;
import com.finova.entity.LearningResource;
import com.finova.entity.LinkVerificationHistory;
import com.finova.exception.BadRequestException;
import com.finova.exception.ResourceNotFoundException;
import com.finova.repository.LearningResourceRepository;
import com.finova.repository.LinkVerificationHistoryRepository;
import com.finova.service.LearningHubLinkService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class LearningHubLinkServiceImpl implements LearningHubLinkService {

    private static final Logger log = LoggerFactory.getLogger(LearningHubLinkServiceImpl.class);
    private static final int MAX_REDIRECTS = 5;
    private static final long PER_HOST_COOLDOWN_MS = 250L;
    private static final Pattern TITLE_PATTERN = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    public static final Map<String, String> CATEGORY_LABELS = buildCategoryLabels();

    private final LearningResourceRepository resourceRepository;
    private final LinkVerificationHistoryRepository historyRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpExchangeExecutor httpExecutor;
    private final AtomicBoolean verificationRunning = new AtomicBoolean(false);
    private final ConcurrentHashMap<String, Long> lastHostProbeMs = new ConcurrentHashMap<>();

    @FunctionalInterface
    public interface HttpExchangeExecutor {
        HttpResponse<String> execute(HttpRequest request) throws Exception;
    }

    @Autowired
    public LearningHubLinkServiceImpl(LearningResourceRepository resourceRepository,
                                      LinkVerificationHistoryRepository historyRepository) {
        this(resourceRepository, historyRepository, defaultExecutor());
    }

    public LearningHubLinkServiceImpl(LearningResourceRepository resourceRepository,
                                      LinkVerificationHistoryRepository historyRepository,
                                      HttpExchangeExecutor httpExecutor) {
        this.resourceRepository = resourceRepository;
        this.historyRepository = historyRepository;
        this.httpExecutor = httpExecutor;
    }

    private static HttpExchangeExecutor defaultExecutor() {
        HttpClient client = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(8))
                .build();
        return req -> client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static Map<String, String> buildCategoryLabels() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("STOCK_BASICS", "Stock Market Basics");
        map.put("FUNDAMENTAL_ANALYSIS", "Fundamental Analysis");
        map.put("TECHNICAL_ANALYSIS", "Technical Analysis");
        map.put("INTRADAY_TRADING", "Intraday Trading");
        map.put("OPTIONS_TRADING", "Options Trading");
        map.put("FUTURES_TRADING", "Futures Trading");
        map.put("FOREX_TRADING", "Forex Trading");
        map.put("CRYPTO_EDUCATION", "Cryptocurrency Education");
        map.put("MUTUAL_FUNDS", "Mutual Funds and SIPs");
        map.put("RISK_MANAGEMENT", "Risk Management");
        map.put("ALGO_TRADING", "Algo Trading");
        map.put("PYTHON_TRADING", "Python for Trading");
        map.put("FINANCIAL_LITERACY", "Financial Literacy");
        map.put("FRAUD_AWARENESS", "Investment Scams and Fraud Awareness");
        return Collections.unmodifiableMap(map);
    }

    @Override
    public List<LearningResourceDto> listResources(String category, String learningPath, String status) {
        String catFilter = normalizeFilter(category);
        String pathFilter = normalizeFilter(learningPath);
        String statusFilter = normalizeFilter(status);

        return resourceRepository.findByIsActiveTrueOrderByDisplayOrderAscIdAsc().stream()
                .filter(r -> catFilter == null || catFilter.equalsIgnoreCase(r.getCategory()))
                .filter(r -> pathFilter == null || pathFilter.equalsIgnoreCase(r.getLearningPath()))
                .filter(r -> statusFilter == null || statusFilter.equalsIgnoreCase(r.getVerificationStatus()))
                .map(this::toDto)
                .toList();
    }

    @Override
    public List<LearningCategoryDto> listCategories() {
        List<LearningResource> all = resourceRepository.findByIsActiveTrueOrderByDisplayOrderAscIdAsc();
        Map<String, Long> counts = new HashMap<>();
        for (LearningResource r : all) {
            counts.merge(r.getCategory(), 1L, Long::sum);
        }
        List<LearningCategoryDto> result = new ArrayList<>();
        for (Map.Entry<String, String> entry : CATEGORY_LABELS.entrySet()) {
            result.add(new LearningCategoryDto(entry.getKey(), entry.getValue(), counts.getOrDefault(entry.getKey(), 0L)));
        }
        return result;
    }

    @Override
    public LearningResourceDetailDto getResourceDetail(Long id) {
        LearningResource r = resourceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Learning resource not found."));
        List<LinkVerificationHistoryDto> history = historyRepository.findTop20ByResourceIdOrderByCheckedAtDesc(id).stream()
                .map(h -> new LinkVerificationHistoryDto(
                        h.getId(), h.getCheckedUrl(), h.getResolvedUrl(),
                        h.getVerificationStatus(), h.getHttpStatusCode(),
                        h.getTitleDetected(), h.getMessage(), h.getCheckedAt()
                ))
                .toList();
        return new LearningResourceDetailDto(toDto(r), history);
    }

    @Override
    public LinkHealthSummaryDto getLinkHealthSummary() {
        List<LearningResource> all = resourceRepository.findAllByOrderByDisplayOrderAscIdAsc();
        long working = all.stream().filter(r -> "WORKING".equalsIgnoreCase(r.getVerificationStatus())).count();
        long broken = all.stream().filter(r -> "BROKEN".equalsIgnoreCase(r.getVerificationStatus())).count();
        long redirected = all.stream().filter(r -> "REDIRECTED".equalsIgnoreCase(r.getVerificationStatus())).count();
        long unverified = all.stream().filter(r -> "UNVERIFIED".equalsIgnoreCase(r.getVerificationStatus())).count();
        long unavailable = all.stream().filter(r -> "UNAVAILABLE".equalsIgnoreCase(r.getVerificationStatus())).count();
        long rateLimited = all.stream().filter(r -> "RATE_LIMITED".equalsIgnoreCase(r.getVerificationStatus())).count();
        Instant lastChecked = all.stream()
                .map(LearningResource::getLastCheckedAt)
                .filter(Objects::nonNull)
                .max(Instant::compareTo)
                .orElse(null);

        return new LinkHealthSummaryDto(
                all.size(), working, broken, redirected, unverified, unavailable, rateLimited,
                verificationRunning.get(), lastChecked,
                all.stream().map(this::toDto).toList()
        );
    }

    @Override
    public VerifyLinksTriggerResponse triggerVerifyAllLinks(boolean sync) {
        if (!verificationRunning.compareAndSet(false, true)) {
            return new VerifyLinksTriggerResponse(false, true,
                    "Link health verification is already running in the background.", getLinkHealthSummary());
        }
        if (sync) {
            try {
                runVerificationBatch();
            } finally {
                verificationRunning.set(false);
            }
            return new VerifyLinksTriggerResponse(true, false,
                    "All Learning Hub links verified synchronously.", getLinkHealthSummary());
        }

        CompletableFuture.runAsync(() -> {
            try {
                runVerificationBatch();
            } finally {
                verificationRunning.set(false);
            }
        });
        return new VerifyLinksTriggerResponse(true, false,
                "Link verification started in the background without blocking Learning Hub access.", getLinkHealthSummary());
    }

    @Scheduled(cron = "${app.learning.link-check-cron:0 30 3 * * *}")
    public void scheduledNightlyAudit() {
        if (verificationRunning.compareAndSet(false, true)) {
            try {
                runVerificationBatch();
            } finally {
                verificationRunning.set(false);
            }
        }
    }

    protected void runVerificationBatch() {
        List<LearningResource> resources = resourceRepository.findByIsActiveTrueOrderByDisplayOrderAscIdAsc();
        for (LearningResource res : resources) {
            try {
                probeAndSave(res);
            } catch (Exception ex) {
                log.warn("Failed verifying resource {}: {}", res.getId(), ex.getMessage());
            }
        }
    }

    @Override
    @Transactional
    public LearningResourceDto verifySingleResource(Long id) {
        LearningResource res = resourceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Learning resource not found."));
        return toDto(probeAndSave(res));
    }

    @Override
    @Transactional
    public LearningResourceDto replaceResourceUrl(Long id, ReplaceLearningUrlRequest request) {
        LearningResource res = resourceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Learning resource not found."));
        if (request == null || request.url() == null || request.url().isBlank()) {
            throw new BadRequestException("Replacement URL is required.");
        }
        String trimmedUrl = request.url().trim();
        validatePublicHttpUrl(trimmedUrl);

        res.setUrl(trimmedUrl);
        res.setResolvedUrl(null);
        res.setIsYoutube(isYoutubeUrl(trimmedUrl));
        if (request.title() != null && !request.title().isBlank()) {
            res.setTitle(request.title().trim());
        }
        if (request.providerName() != null && !request.providerName().isBlank()) {
            res.setProviderName(request.providerName().trim());
        }
        if (request.note() != null && !request.note().isBlank()) {
            res.setStatusNote(request.note().trim());
        }
        return toDto(probeAndSave(res));
    }

    @Override
    @Transactional
    public LearningResourceDto updateResourceStatus(Long id, UpdateLearningStatusRequest request) {
        LearningResource res = resourceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Learning resource not found."));
        String targetStatus = request != null && request.verificationStatus() != null
                ? request.verificationStatus().trim().toUpperCase(Locale.ROOT)
                : "";
        if (!Set.of("WORKING", "BROKEN", "REDIRECTED", "UNAVAILABLE", "UNVERIFIED", "RATE_LIMITED").contains(targetStatus)) {
            throw new BadRequestException("Invalid verification status.");
        }
        res.setVerificationStatus(targetStatus);
        res.setStatusNote(request.statusNote());
        res.setLastCheckedAt(Instant.now());
        LearningResource saved = resourceRepository.save(res);

        LinkVerificationHistory hist = new LinkVerificationHistory();
        hist.setResource(saved);
        hist.setCheckedUrl(saved.getUrl());
        hist.setResolvedUrl(saved.getResolvedUrl());
        hist.setVerificationStatus(targetStatus);
        hist.setHttpStatusCode(saved.getHttpStatusCode());
        hist.setMessage("Manual status update by admin: " + (request.statusNote() != null ? request.statusNote() : targetStatus));
        historyRepository.save(hist);
        return toDto(saved);
    }

    @Override
    public void validatePublicHttpUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new BadRequestException("URL cannot be blank.");
        }
        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Malformed URL syntax.");
        }
        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            throw new BadRequestException("Only http and https URLs are permitted.");
        }
        if (uri.getRawUserInfo() != null) {
            throw new BadRequestException("Embedded credentials in URLs are forbidden.");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new BadRequestException("URL must include a valid public hostname.");
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(lowerHost) || lowerHost.endsWith(".local") || lowerHost.endsWith(".internal")) {
            throw new BadRequestException("Internal or local hostnames are blocked for security.");
        }
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses.length == 0) {
                throw new BadRequestException("Unable to resolve host: " + host);
            }
            for (InetAddress addr : addresses) {
                if (isBlockedAddress(addr)) {
                    throw new BadRequestException("Blocked private, loopback, or metadata IP address for host: " + host);
                }
            }
        } catch (BadRequestException bre) {
            throw bre;
        } catch (Exception ex) {
            throw new BadRequestException("Host DNS validation failed for " + host + ": " + ex.getMessage());
        }
    }

    private boolean isBlockedAddress(InetAddress addr) {
        if (addr.isAnyLocalAddress()
                || addr.isLoopbackAddress()
                || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress()
                || addr.isMulticastAddress()) {
            return true;
        }
        byte[] raw = addr.getAddress();
        if (raw.length == 4) {
            int b0 = raw[0] & 0xFF;
            int b1 = raw[1] & 0xFF;
            // Carrier-grade NAT 100.64.0.0/10 & 169.254.0.0/16 metadata
            if (b0 == 100 && b1 >= 64 && b1 <= 127) return true;
            if (b0 == 169 && b1 == 254) return true;
            if (b0 == 0) return true;
        } else if (addr instanceof Inet6Address) {
            // Unique local fc00::/7
            int firstByte = raw[0] & 0xFF;
            if ((firstByte & 0xFE) == 0xFC) return true;
        }
        return false;
    }

    protected LearningResource probeAndSave(LearningResource res) {
        ProbeResult probe = probeUrlSafely(res.getUrl(), Boolean.TRUE.equals(res.getIsYoutube()) || isYoutubeUrl(res.getUrl()));
        res.setVerificationStatus(probe.status());
        res.setHttpStatusCode(probe.httpStatusCode());
        res.setResolvedUrl(probe.resolvedUrl());
        res.setStatusNote(probe.message());
        if (probe.youtubeTitle() != null && !probe.youtubeTitle().isBlank()) {
            res.setYoutubeTitle(probe.youtubeTitle());
        }
        res.setLastCheckedAt(Instant.now());
        LearningResource saved = resourceRepository.save(res);

        LinkVerificationHistory hist = new LinkVerificationHistory();
        hist.setResource(saved);
        hist.setCheckedUrl(saved.getUrl());
        hist.setResolvedUrl(probe.resolvedUrl());
        hist.setVerificationStatus(probe.status());
        hist.setHttpStatusCode(probe.httpStatusCode());
        hist.setTitleDetected(probe.detectedTitle());
        hist.setMessage(probe.message());
        historyRepository.save(hist);

        return saved;
    }

    private record ProbeResult(
            String status,
            Integer httpStatusCode,
            String resolvedUrl,
            String detectedTitle,
            String youtubeTitle,
            String message
    ) {}

    private ProbeResult probeUrlSafely(String startUrl, boolean youtube) {
        try {
            validatePublicHttpUrl(startUrl);
        } catch (BadRequestException ex) {
            return new ProbeResult("UNAVAILABLE", 0, null, null, null, "Security validation rejected URL: " + ex.getMessage());
        }

        if (youtube) {
            ProbeResult ytRes = probeYoutubeOembed(startUrl);
            if (ytRes != null) {
                return ytRes;
            }
        }

        String currentUrl = startUrl;
        boolean redirected = false;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            URI uri = URI.create(currentUrl);
            respectPerHostCooldown(uri.getHost());
            try {
                HttpRequest req = HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(10))
                        .header("User-Agent", "Mozilla/5.0 (compatible; FINOVA-LinkHealthMonitor/2.0)")
                        .header("Accept", "text/html,application/xhtml+xml,application/pdf,*/*")
                        .GET()
                        .build();
                HttpResponse<String> resp = httpExecutor.execute(req);
                int code = resp.statusCode();
                if (code >= 300 && code < 400) {
                    Optional<String> loc = resp.headers().firstValue("Location");
                    if (loc.isEmpty() || loc.get().isBlank()) {
                        return new ProbeResult("BROKEN", code, currentUrl, null, null,
                                "Redirect response HTTP " + code + " missing Location header.");
                    }
                    URI nextUri = uri.resolve(loc.get().trim());
                    String nextUrl = nextUri.toString();
                    try {
                        validatePublicHttpUrl(nextUrl);
                    } catch (BadRequestException ex) {
                        return new ProbeResult("UNAVAILABLE", code, nextUrl, null, null,
                                "Redirect target blocked by SSRF policy: " + ex.getMessage());
                    }
                    if (!normalizeComparableUrl(nextUrl).equals(normalizeComparableUrl(startUrl))) {
                        redirected = true;
                    }
                    currentUrl = nextUrl;
                    continue;
                }

                String title = extractHtmlTitle(resp.body());
                if (code == 404 || code == 410) {
                    return new ProbeResult("BROKEN", code, redirected ? currentUrl : null, title, null,
                            "HTTP " + code + " — Target resource does not exist or was removed.");
                }
                if (code == 429) {
                    return new ProbeResult("RATE_LIMITED", code, redirected ? currentUrl : null, title, null,
                            "HTTP 429 — Target server rate-limited automated checks. Try verifying individually later.");
                }
                if (code == 403) {
                    return new ProbeResult("RATE_LIMITED", code, redirected ? currentUrl : null, title, null,
                            "HTTP 403 — Destination blocks automated bots/crawlers; verify manually in browser.");
                }
                if (code >= 200 && code < 300) {
                    if (title != null && (title.toLowerCase(Locale.ROOT).contains("page not found")
                            || title.toLowerCase(Locale.ROOT).contains("404 not found"))) {
                        return new ProbeResult("BROKEN", 404, currentUrl, title, null,
                                "Soft-404 detected from destination page title: " + title);
                    }
                    String status = redirected ? "REDIRECTED" : "WORKING";
                    String msg = redirected
                            ? "HTTP " + code + " after redirect to " + currentUrl
                            : "HTTP " + code + " OK — verified destination reachable.";
                    return new ProbeResult(status, code, redirected ? currentUrl : null, title, null, msg);
                }
                return new ProbeResult("BROKEN", code, redirected ? currentUrl : null, title, null,
                        "Unexpected HTTP status " + code + ".");
            } catch (Exception ex) {
                return new ProbeResult("UNAVAILABLE", 0, redirected ? currentUrl : null, null, null,
                        "Connection error while checking link: " + ex.getMessage());
            }
        }
        return new ProbeResult("BROKEN", 310, currentUrl, null, null,
                "Exceeded maximum redirect limit (" + MAX_REDIRECTS + ").");
    }

    private ProbeResult probeYoutubeOembed(String youtubeUrl) {
        try {
            respectPerHostCooldown("www.youtube.com");
            String encoded = URLEncoder.encode(youtubeUrl, StandardCharsets.UTF_8);
            URI oembedUri = URI.create("https://www.youtube.com/oembed?url=" + encoded + "&format=json");
            HttpRequest req = HttpRequest.newBuilder(oembedUri)
                    .timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "FINOVA-LinkHealthMonitor/2.0")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpExecutor.execute(req);
            int code = resp.statusCode();
            if (code == 200 && resp.body() != null) {
                JsonNode node = objectMapper.readTree(resp.body());
                String ytTitle = node.path("title").asText("");
                String author = node.path("author_name").asText("");
                if (ytTitle.isBlank()) {
                    return new ProbeResult("BROKEN", 404, null, null, null,
                            "YouTube oEmbed returned empty video metadata.");
                }
                String msg = "YouTube verified via oEmbed: \"" + ytTitle + "\""
                        + (!author.isBlank() ? " (" + author + ")" : "");
                return new ProbeResult("WORKING", 200, null, ytTitle, ytTitle, msg);
            }
            if (code == 400 || code == 401 || code == 404) {
                return new ProbeResult("BROKEN", code, null, null, null,
                        "YouTube video unavailable, private, or removed (oEmbed HTTP " + code + ").");
            }
        } catch (Exception ex) {
            log.debug("YouTube oEmbed check fallback for {}: {}", youtubeUrl, ex.getMessage());
        }
        return null;
    }

    private void respectPerHostCooldown(String host) {
        if (host == null) return;
        long now = System.currentTimeMillis();
        Long prev = lastHostProbeMs.put(host.toLowerCase(Locale.ROOT), now);
        if (prev != null) {
            long elapsed = now - prev;
            if (elapsed >= 0 && elapsed < PER_HOST_COOLDOWN_MS) {
                try {
                    Thread.sleep(PER_HOST_COOLDOWN_MS - elapsed);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    private static boolean isYoutubeUrl(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.contains("youtube.com/") || lower.contains("youtu.be/");
    }

    private static String normalizeComparableUrl(String u) {
        return u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
    }

    private static String extractHtmlTitle(String body) {
        if (body == null || body.isBlank()) return null;
        String slice = body.length() > 8192 ? body.substring(0, 8192) : body;
        Matcher m = TITLE_PATTERN.matcher(slice);
        if (m.find()) {
            return m.group(1).replaceAll("\\s+", " ").trim();
        }
        return null;
    }

    private static String normalizeFilter(String value) {
        if (value == null || value.isBlank() || "ALL".equalsIgnoreCase(value.trim())) {
            return null;
        }
        return value.trim();
    }

    private LearningResourceDto toDto(LearningResource r) {
        String catLabel = CATEGORY_LABELS.getOrDefault(r.getCategory(), r.getCategory().replace('_', ' '));
        return new LearningResourceDto(
                r.getId(),
                r.getModule() != null ? r.getModule().getId() : null,
                r.getCategory(),
                catLabel,
                r.getLearningPath(),
                r.getResourceType(),
                r.getTitle(),
                r.getDescription(),
                r.getProviderName(),
                r.getUrl(),
                r.getResolvedUrl(),
                r.getVerificationStatus(),
                r.getHttpStatusCode(),
                r.getStatusNote(),
                Boolean.TRUE.equals(r.getIsYoutube()),
                r.getYoutubeTitle(),
                r.getLastCheckedAt(),
                r.getDisplayOrder() != null ? r.getDisplayOrder() : 1
        );
    }
}
