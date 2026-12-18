package com.finova.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.entity.AiAssessmentAudit;
import com.finova.entity.User;
import com.finova.exception.BadRequestException;
import com.finova.repository.AiAssessmentAuditRepository;
import com.finova.repository.UserRepository;
import com.finova.service.AiGatewayService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AiGatewayServiceImpl implements AiGatewayService {

    private static final Logger log = LoggerFactory.getLogger(AiGatewayServiceImpl.class);
    private static final int MAX_PROMPT_CHARS = 12000;

    private final AiAssessmentAuditRepository auditRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate;
    private final Map<Long, Deque<Instant>> rateLimitBuckets = new ConcurrentHashMap<>();

    @Value("${app.gemini.api-key:}")
    private String geminiApiKey;

    @Value("${app.gemini.model:gemini-1.5-flash}")
    private String geminiModel;

    @Value("${app.ai.rate-limit-per-hour:40}")
    private int rateLimitPerHour;

    public AiGatewayServiceImpl(AiAssessmentAuditRepository auditRepository, UserRepository userRepository) {
        this.auditRepository = auditRepository;
        this.userRepository = userRepository;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000);
        factory.setReadTimeout(20000);
        this.restTemplate = new RestTemplate(factory);
    }

    @Override
    public boolean isGeminiConfigured() {
        return geminiApiKey != null
                && !geminiApiKey.isBlank()
                && !geminiApiKey.contains("YourActualGoogleGeminiApiKeyHere")
                && !geminiApiKey.startsWith("${");
    }

    private void checkRateLimit(Long userId, String moduleName) {
        if (userId == null) return;
        Deque<Instant> timestamps = rateLimitBuckets.computeIfAbsent(userId, k -> new ArrayDeque<>());
        Instant cutoff = Instant.now().minus(1, ChronoUnit.HOURS);
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= rateLimitPerHour) {
                recordAudit(userId, moduleName, "HYBRID_RULES", 0, 0, false, "RATE_LIMITED",
                        "Hourly AI request quota reached (" + rateLimitPerHour + "/hr).");
                throw new BadRequestException("AI analysis rate limit reached (" + rateLimitPerHour + " requests/hour). Please try again shortly.");
            }
            timestamps.addLast(Instant.now());
        }
    }

    private String clampText(String input) {
        if (input == null) return "";
        return input.length() <= MAX_PROMPT_CHARS ? input : input.substring(0, MAX_PROMPT_CHARS);
    }

    private int estimateTokens(String prompt, String response) {
        int chars = (prompt != null ? prompt.length() : 0) + (response != null ? response.length() : 0);
        return Math.max(1, chars / 4);
    }

    @Override
    public Optional<String> generateText(Long userId, String moduleName, String systemPrompt, String userPrompt) {
        checkRateLimit(userId, moduleName);
        if (!isGeminiConfigured()) {
            return Optional.empty();
        }
        String safePrompt = clampText(systemPrompt + "\n\n" + userPrompt);
        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/" + geminiModel.trim() + ":generateContent";
            Map<String, Object> body = Map.of(
                    "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", safePrompt)))),
                    "generationConfig", Map.of("temperature", 0.25, "maxOutputTokens", 1400)
            );
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("x-goog-api-key", geminiApiKey.trim());
            ResponseEntity<String> res = restTemplate.postForEntity(url, new HttpEntity<>(body, headers), String.class);
            if (res.getStatusCode().is2xxSuccessful() && res.getBody() != null) {
                JsonNode root = objectMapper.readTree(res.getBody());
                JsonNode candidates = root.path("candidates");
                if (candidates.isArray() && !candidates.isEmpty()) {
                    String text = candidates.get(0).path("content").path("parts").get(0).path("text").asText(null);
                    if (text != null && !text.isBlank()) {
                        return Optional.of(text.trim());
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Gemini text generation fallback for module {}: {}", moduleName, ex.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public Optional<JsonNode> generateStructuredJson(Long userId, String moduleName, String systemPrompt, String userPrompt, String... requiredFields) {
        checkRateLimit(userId, moduleName);
        if (!isGeminiConfigured()) {
            return Optional.empty();
        }
        String jsonInstruction = "\nRespond with ONLY valid raw JSON matching the requested schema. Do not wrap in markdown or include extra prose.";
        String safePrompt = clampText(systemPrompt + jsonInstruction + "\n\n" + userPrompt);
        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/" + geminiModel.trim() + ":generateContent";
            Map<String, Object> body = Map.of(
                    "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text", safePrompt)))),
                    "generationConfig", Map.of(
                            "temperature", 0.15,
                            "maxOutputTokens", 1600,
                            "responseMimeType", "application/json"
                    )
            );
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("x-goog-api-key", geminiApiKey.trim());
            ResponseEntity<String> res = restTemplate.postForEntity(url, new HttpEntity<>(body, headers), String.class);
            if (res.getStatusCode().is2xxSuccessful() && res.getBody() != null) {
                JsonNode root = objectMapper.readTree(res.getBody());
                JsonNode candidates = root.path("candidates");
                if (candidates.isArray() && !candidates.isEmpty()) {
                    String rawText = candidates.get(0).path("content").path("parts").get(0).path("text").asText("");
                    String cleaned = stripCodeFences(rawText);
                    JsonNode parsed = objectMapper.readTree(cleaned);
                    if (hasRequiredFields(parsed, requiredFields)) {
                        return Optional.of(parsed);
                    }
                    log.warn("Gemini JSON for module {} failed required-field validation, using hybrid fallback.", moduleName);
                }
            }
        } catch (Exception ex) {
            log.warn("Gemini JSON generation fallback for module {}: {}", moduleName, ex.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public Optional<String> extractTextFromImage(Long userId, byte[] imageBytes, String mimeType) {
        if (!isGeminiConfigured() || imageBytes == null || imageBytes.length == 0) {
            return Optional.empty();
        }
        checkRateLimit(userId, "DOCUMENT_OCR");
        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/" + geminiModel.trim() + ":generateContent";
            String base64 = Base64.getEncoder().encodeToString(imageBytes);
            Map<String, Object> body = Map.of(
                    "contents", List.of(Map.of(
                            "role", "user",
                            "parts", List.of(
                                    Map.of("text", "Transcribe all readable text in this financial screenshot or document accurately. Preserve amounts, URLs, handles, and phone numbers verbatim. Do not invent text that is not visible."),
                                    Map.of("inline_data", Map.of("mime_type", mimeType, "data", base64))
                            )
                    )),
                    "generationConfig", Map.of("temperature", 0.0, "maxOutputTokens", 1500)
            );
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("x-goog-api-key", geminiApiKey.trim());
            ResponseEntity<String> res = restTemplate.postForEntity(url, new HttpEntity<>(body, headers), String.class);
            if (res.getStatusCode().is2xxSuccessful() && res.getBody() != null) {
                JsonNode root = objectMapper.readTree(res.getBody());
                JsonNode candidates = root.path("candidates");
                if (candidates.isArray() && !candidates.isEmpty()) {
                    String text = candidates.get(0).path("content").path("parts").get(0).path("text").asText("");
                    if (!text.isBlank()) {
                        recordAudit(userId, "DOCUMENT_OCR", "GEMINI_VISION", estimateTokens("OCR", text), 85, false, "SUCCESS",
                                "OCR text extracted (" + Math.min(text.length(), 120) + " chars)");
                        return Optional.of(text.trim());
                    }
                }
            }
        } catch (Exception ex) {
            log.warn("Gemini Vision OCR fallback triggered: {}", ex.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public void recordAudit(Long userId, String moduleName, String engineMode, int estimatedTokens,
                            int confidenceScore, boolean insufficientInformation, String status, String summary) {
        if (userId == null) return;
        try {
            User user = userRepository.findById(userId).orElse(null);
            if (user == null) return;
            AiAssessmentAudit audit = new AiAssessmentAudit();
            audit.setUser(user);
            audit.setModuleName(moduleName != null ? moduleName : "GENERAL");
            audit.setEngineMode(engineMode != null ? engineMode : "HYBRID_RULES");
            audit.setEstimatedTokens(Math.max(0, estimatedTokens));
            audit.setConfidenceScore(Math.max(0, Math.min(100, confidenceScore)));
            audit.setInsufficientInformation(insufficientInformation);
            audit.setStatus(status != null ? status : "SUCCESS");
            audit.setSummary(summary != null && summary.length() > 490 ? summary.substring(0, 490) : summary);
            auditRepository.save(audit);
        } catch (Exception ex) {
            log.warn("Unable to write AI assessment audit log: {}", ex.getMessage());
        }
    }

    private String stripCodeFences(String raw) {
        if (raw == null) return "{}";
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    private boolean hasRequiredFields(JsonNode node, String... requiredFields) {
        if (node == null || !node.isObject()) return false;
        if (requiredFields == null) return true;
        for (String field : requiredFields) {
            if (!node.has(field) || node.get(field).isNull()) {
                return false;
            }
        }
        return true;
    }
}
