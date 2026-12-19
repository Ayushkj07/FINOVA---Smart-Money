package com.finova.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.dto.ai.AiStatusResponse;
import com.finova.entity.AiAssessmentAudit;
import com.finova.entity.User;
import com.finova.exception.GeminiIntegrationException;
import com.finova.repository.AiAssessmentAuditRepository;
import com.finova.repository.UserRepository;
import com.finova.service.GeminiService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.net.SocketTimeoutException;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class GeminiServiceImpl implements GeminiService {

    private static final Logger log = LoggerFactory.getLogger(GeminiServiceImpl.class);
    private static final String GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent";

    private final ObjectMapper objectMapper;
    private final AiAssessmentAuditRepository auditRepository;
    private final UserRepository userRepository;
    private final RestTemplate restTemplate;
    private final Map<Long, Deque<Instant>> hourlyCallBuckets = new ConcurrentHashMap<>();

    @Value("${app.gemini.enabled:true}")
    private boolean enabled = true;

    @Value("${app.gemini.api-key:}")
    private String apiKey = "";

    @Value("${app.gemini.model:gemini-3.1-flash-lite}")
    private String model = "gemini-3.1-flash-lite";

    @Value("${app.gemini.timeout-ms:45000}")
    private int timeoutMs = 45000;

    @Value("${app.ai.rate-limit-per-hour:40}")
    private int rateLimitPerHour = 40;

    @Autowired
    public GeminiServiceImpl(
            ObjectMapper objectMapper,
            AiAssessmentAuditRepository auditRepository,
            UserRepository userRepository,
            @Value("${app.gemini.timeout-ms:45000}") int timeoutMs
    ) {
        this.objectMapper = objectMapper;
        this.auditRepository = auditRepository;
        this.userRepository = userRepository;
        this.timeoutMs = timeoutMs;
        this.restTemplate = buildRestTemplate(timeoutMs);
    }

    /**
     * Package/test constructor allowing injection of a MockRestServiceServer-backed RestTemplate.
     */
    public GeminiServiceImpl(
            ObjectMapper objectMapper,
            AiAssessmentAuditRepository auditRepository,
            UserRepository userRepository,
            RestTemplate restTemplate,
            boolean enabled,
            String apiKey,
            String model,
            int rateLimitPerHour
    ) {
        this.objectMapper = objectMapper;
        this.auditRepository = auditRepository;
        this.userRepository = userRepository;
        this.restTemplate = restTemplate;
        this.enabled = enabled;
        this.apiKey = apiKey;
        this.model = model;
        this.rateLimitPerHour = rateLimitPerHour;
    }

    private static RestTemplate buildRestTemplate(int timeoutMs) {
        int safeTimeout = Math.max(2000, Math.min(timeoutMs, 60000));
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(Math.min(safeTimeout, 10000)))
                .version(HttpClient.Version.HTTP_2)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(safeTimeout));
        return new RestTemplate(factory);
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public boolean isApiKeyConfigured() {
        if (apiKey == null) return false;
        String trimmed = apiKey.trim();
        if (trimmed.isEmpty()) return false;
        String lower = trimmed.toLowerCase(Locale.ROOT);
        return !lower.startsWith("your") && !lower.contains("placeholder") && !lower.contains("actualgoogle");
    }

    @Override
    public boolean isLiveReady() {
        return isEnabled() && isApiKeyConfigured() && model != null && !model.isBlank();
    }

    @Override
    public String getConfiguredModel() {
        return model != null && !model.isBlank() ? model.trim() : "gemini-3.1-flash-lite";
    }

    @Override
    public AiStatusResponse getStatus(Long userId) {
        long remaining = calculateRemainingQuota(userId);
        boolean keyConfigured = isApiKeyConfigured();
        boolean liveReady = isLiveReady();
        String msg;
        if (!enabled) {
            msg = "Gemini AI integration is disabled via GEMINI_ENABLED=false.";
        } else if (!keyConfigured) {
            msg = "GEMINI_API_KEY is missing or unconfigured on the backend.";
        } else {
            msg = "Google Gemini API is configured and ready.";
        }
        return new AiStatusResponse(
                enabled,
                keyConfigured,
                liveReady,
                getConfiguredModel(),
                rateLimitPerHour,
                remaining,
                msg
        );
    }

    @Override
    public String generateChatResponse(
            Long userId,
            String moduleName,
            String systemInstruction,
            List<GeminiTurn> history,
            String userMessage
    ) {
        return callGemini(userId, moduleName, systemInstruction, history, userMessage, false);
    }

    @Override
    public JsonNode generateStructuredJson(
            Long userId,
            String moduleName,
            String systemInstruction,
            String userMessage,
            String... requiredFields
    ) {
        String rawText = callGemini(userId, moduleName, systemInstruction, List.of(), userMessage, true);
        return parseAndValidateJson(userId, moduleName, rawText, requiredFields);
    }

    @Override
    public JsonNode generateVisionStructuredJson(
            Long userId,
            String moduleName,
            String systemInstruction,
            byte[] imageBytes,
            String mimeType,
            String promptText,
            String... requiredFields
    ) {
        if (imageBytes == null || imageBytes.length == 0) {
            throw new GeminiIntegrationException(
                    HttpStatus.BAD_REQUEST,
                    "EMPTY_IMAGE_PAYLOAD",
                    "Cannot send empty image to Gemini Vision analysis."
            );
        }
        Map<String, Object> body = buildVisionRequestBody(systemInstruction, imageBytes, mimeType, promptText);
        String rawText = executeGeminiRequest(userId, moduleName, promptText, body);
        return parseAndValidateJson(userId, moduleName, rawText, requiredFields);
    }

    private JsonNode parseAndValidateJson(Long userId, String moduleName, String rawText, String... requiredFields) {
        String cleaned = stripMarkdownCodeFences(rawText);
        try {
            JsonNode node = objectMapper.readTree(cleaned);
            if (node == null || !node.isObject()) {
                recordSafeAudit(userId, moduleName, 0, "MALFORMED_JSON", "Gemini JSON root was not an object");
                throw new GeminiIntegrationException(
                        HttpStatus.BAD_GATEWAY,
                        "GEMINI_MALFORMED_RESPONSE",
                        "Google Gemini returned an unexpected non-JSON structure. Please retry."
                );
            }
            if (requiredFields != null) {
                for (String field : requiredFields) {
                    if (!node.has(field) || node.get(field).isNull()) {
                        recordSafeAudit(userId, moduleName, 0, "INCOMPLETE_JSON", "Missing required field: " + field);
                        throw new GeminiIntegrationException(
                                HttpStatus.BAD_GATEWAY,
                                "GEMINI_MALFORMED_RESPONSE",
                                "Google Gemini response omitted expected structured data (" + field + "). Please retry."
                        );
                    }
                }
            }
            return node;
        } catch (GeminiIntegrationException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Gemini structured JSON parse failed for module={}", moduleName);
            recordSafeAudit(userId, moduleName, 0, "PARSE_ERROR", "Malformed JSON from Gemini");
            throw new GeminiIntegrationException(
                    HttpStatus.BAD_GATEWAY,
                    "GEMINI_MALFORMED_RESPONSE",
                    "Google Gemini returned malformed JSON output. Please retry.",
                    ex
            );
        }
    }

    private String callGemini(
            Long userId,
            String moduleName,
            String systemInstruction,
            List<GeminiTurn> history,
            String userMessage,
            boolean jsonMode
    ) {
        Map<String, Object> body = buildRequestBody(systemInstruction, history, userMessage, jsonMode);
        return executeGeminiRequest(userId, moduleName, userMessage, body);
    }

    private String executeGeminiRequest(
            Long userId,
            String moduleName,
            String userMessageForEstimate,
            Map<String, Object> body
    ) {
        validateConfiguration();
        enforceRateLimit(userId);

        String targetModel = getConfiguredModel();
        String endpointUrl = String.format(GEMINI_BASE_URL, targetModel);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-goog-api-key", apiKey.trim());

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

        int maxAttempts = 2;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                ResponseEntity<String> response = restTemplate.exchange(
                        endpointUrl,
                        HttpMethod.POST,
                        entity,
                        String.class
                );
                String responseBody = response.getBody();
                if (responseBody == null || responseBody.isBlank()) {
                    recordSafeAudit(userId, moduleName, 0, "EMPTY_RESPONSE", "Empty body from Gemini");
                    throw new GeminiIntegrationException(
                            HttpStatus.BAD_GATEWAY,
                            "GEMINI_MALFORMED_RESPONSE",
                            "Google Gemini returned an empty response body."
                    );
                }

                String extractedText = extractCandidateText(responseBody);
                int estimatedTokens = estimateTokens(userMessageForEstimate, extractedText);
                recordSafeAudit(userId, moduleName, estimatedTokens, "SUCCESS", "Live Gemini call succeeded");
                return extractedText;
            } catch (GeminiIntegrationException ex) {
                throw ex;
            } catch (HttpClientErrorException | HttpServerErrorException ex) {
                int rawStatus = ex.getStatusCode().value();
                if (rawStatus == 503 && attempt < maxAttempts) {
                    log.debug("Transient Gemini 503 on attempt {} for module={}, retrying once...", attempt, moduleName);
                    try {
                        Thread.sleep(400L);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                    continue;
                }
                throw mapHttpException(userId, moduleName, targetModel, rawStatus, ex.getResponseBodyAsString(), ex);
            } catch (ResourceAccessException ex) {
                boolean isTimeout = ex.getCause() instanceof SocketTimeoutException
                        || ex.getCause() instanceof HttpTimeoutException
                        || (ex.getMessage() != null && ex.getMessage().toLowerCase(Locale.ROOT).contains("timed out"));
                String code = isTimeout ? "GEMINI_TIMEOUT" : "GEMINI_NETWORK_ERROR";
                HttpStatus status = isTimeout ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.BAD_GATEWAY;
                String msg = isTimeout
                        ? "Google Gemini API timed out before responding. Please retry."
                        : "Unable to reach Google Gemini API due to a network error. Please try again.";
                log.warn("Gemini connectivity issue module={} status={} reason={}", moduleName, status.value(), code);
                recordSafeAudit(userId, moduleName, 0, code, msg);
                throw new GeminiIntegrationException(status, code, msg, ex);
            } catch (RestClientException ex) {
                log.warn("Gemini client error module={} msg={}", moduleName, ex.getClass().getSimpleName());
                recordSafeAudit(userId, moduleName, 0, "GEMINI_CLIENT_ERROR", "RestClient failure");
                throw new GeminiIntegrationException(
                        HttpStatus.BAD_GATEWAY,
                        "GEMINI_UPSTREAM_ERROR",
                        "Failed to communicate with Google Gemini API. Please retry.",
                        ex
                );
            }
        }
        throw new GeminiIntegrationException(
                HttpStatus.BAD_GATEWAY,
                "GEMINI_UPSTREAM_ERROR",
                "Google Gemini API did not respond after retry."
        );
    }

    private void validateConfiguration() {
        if (!isEnabled()) {
            throw new GeminiIntegrationException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "GEMINI_DISABLED",
                    "Google Gemini AI is currently disabled (GEMINI_ENABLED=false)."
            );
        }
        if (!isApiKeyConfigured()) {
            throw new GeminiIntegrationException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "GEMINI_API_KEY_MISSING",
                    "Google Gemini API key is not configured on the server. Set GEMINI_API_KEY in backend environment variables."
            );
        }
        if (model == null || model.isBlank()) {
            throw new GeminiIntegrationException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "GEMINI_MODEL_MISSING",
                    "Google Gemini model is not configured on the server. Set GEMINI_MODEL."
            );
        }
    }

    private void enforceRateLimit(Long userId) {
        if (userId == null || rateLimitPerHour <= 0) {
            return;
        }
        Instant cutoff = Instant.now().minus(1, ChronoUnit.HOURS);
        Deque<Instant> timestamps = hourlyCallBuckets.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= rateLimitPerHour) {
                throw new GeminiIntegrationException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "AI_RATE_LIMIT_EXCEEDED",
                        "Hourly AI request limit (" + rateLimitPerHour + "/hour) reached. Please wait before sending more requests."
                );
            }
            timestamps.addLast(Instant.now());
        }
    }

    private long calculateRemainingQuota(Long userId) {
        if (userId == null || rateLimitPerHour <= 0) {
            return Math.max(0, rateLimitPerHour);
        }
        Instant cutoff = Instant.now().minus(1, ChronoUnit.HOURS);
        Deque<Instant> timestamps = hourlyCallBuckets.get(userId);
        if (timestamps == null) {
            return rateLimitPerHour;
        }
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            return Math.max(0, rateLimitPerHour - timestamps.size());
        }
    }

    private Map<String, Object> buildRequestBody(
            String systemInstruction,
            List<GeminiTurn> history,
            String userMessage,
            boolean jsonMode
    ) {
        Map<String, Object> body = new LinkedHashMap<>();

        if (systemInstruction != null && !systemInstruction.isBlank()) {
            body.put("system_instruction", Map.of(
                    "parts", List.of(Map.of("text", systemInstruction))
            ));
        }

        List<Map<String, Object>> contents = new ArrayList<>();
        if (history != null) {
            for (GeminiTurn turn : history) {
                if (turn == null || turn.text() == null || turn.text().isBlank()) continue;
                String role = "ASSISTANT".equalsIgnoreCase(turn.role()) || "model".equalsIgnoreCase(turn.role())
                        ? "model"
                        : "user";
                contents.add(Map.of(
                        "role", role,
                        "parts", List.of(Map.of("text", turn.text()))
                ));
            }
        }
        contents.add(Map.of(
                "role", "user",
                "parts", List.of(Map.of("text", userMessage != null ? userMessage : ""))
        ));
        body.put("contents", contents);

        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("temperature", jsonMode ? 0.25 : 0.45);
        generationConfig.put("maxOutputTokens", 2048);
        if (jsonMode) {
            generationConfig.put("responseMimeType", "application/json");
        }
        body.put("generationConfig", generationConfig);
        return body;
    }

    private Map<String, Object> buildVisionRequestBody(
            String systemInstruction,
            byte[] imageBytes,
            String mimeType,
            String promptText
    ) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (systemInstruction != null && !systemInstruction.isBlank()) {
            body.put("system_instruction", Map.of(
                    "parts", List.of(Map.of("text", systemInstruction))
            ));
        }

        String safeMime = (mimeType != null && !mimeType.isBlank()) ? mimeType : "image/png";
        String base64 = Base64.getEncoder().encodeToString(imageBytes);

        body.put("contents", List.of(Map.of(
                "role", "user",
                "parts", List.of(
                        Map.of("text", promptText != null ? promptText : "Analyze this verified financial image."),
                        Map.of("inline_data", Map.of("mime_type", safeMime, "data", base64))
                )
        )));

        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("temperature", 0.2);
        generationConfig.put("maxOutputTokens", 1800);
        generationConfig.put("responseMimeType", "application/json");
        body.put("generationConfig", generationConfig);
        return body;
    }

    private String extractCandidateText(String rawJson) {
        try {
            JsonNode root = objectMapper.readTree(rawJson);

            JsonNode promptFeedback = root.path("promptFeedback");
            if (!promptFeedback.isMissingNode() && promptFeedback.hasNonNull("blockReason")) {
                String reason = promptFeedback.get("blockReason").asText("SAFETY");
                throw new GeminiIntegrationException(
                        HttpStatus.BAD_REQUEST,
                        "GEMINI_CONTENT_BLOCKED",
                        "Request could not be processed by Gemini safety filters (" + reason + "). Please rephrase your question."
                );
            }

            JsonNode candidates = root.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                throw new GeminiIntegrationException(
                        HttpStatus.BAD_GATEWAY,
                        "GEMINI_MALFORMED_RESPONSE",
                        "Google Gemini returned no response candidates. Please retry."
                );
            }

            JsonNode first = candidates.get(0);
            String finishReason = first.path("finishReason").asText("");
            if ("SAFETY".equalsIgnoreCase(finishReason) || "PROHIBITED_CONTENT".equalsIgnoreCase(finishReason)) {
                throw new GeminiIntegrationException(
                        HttpStatus.BAD_REQUEST,
                        "GEMINI_CONTENT_BLOCKED",
                        "Response was filtered by Gemini safety policies. Please ask an educational financial question."
                );
            }

            JsonNode parts = first.path("content").path("parts");
            if (!parts.isArray() || parts.isEmpty()) {
                throw new GeminiIntegrationException(
                        HttpStatus.BAD_GATEWAY,
                        "GEMINI_MALFORMED_RESPONSE",
                        "Google Gemini candidate contained no text parts."
                );
            }

            StringBuilder sb = new StringBuilder();
            for (JsonNode part : parts) {
                String text = part.path("text").asText("");
                if (!text.isEmpty()) {
                    if (!sb.isEmpty()) sb.append("\n");
                    sb.append(text);
                }
            }

            String result = sb.toString().trim();
            if (result.isEmpty()) {
                throw new GeminiIntegrationException(
                        HttpStatus.BAD_GATEWAY,
                        "GEMINI_MALFORMED_RESPONSE",
                        "Google Gemini returned an empty response."
                );
            }
            return result;
        } catch (GeminiIntegrationException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new GeminiIntegrationException(
                    HttpStatus.BAD_GATEWAY,
                    "GEMINI_MALFORMED_RESPONSE",
                    "Failed to parse Google Gemini API response payload.",
                    ex
            );
        }
    }

    private GeminiIntegrationException mapHttpException(
            Long userId,
            String moduleName,
            String targetModel,
            int statusCode,
            String responseBody,
            Exception cause
    ) {
        String sanitizedDetail = extractSanitizedGoogleError(responseBody);
        String lowerDetail = sanitizedDetail.toLowerCase(Locale.ROOT);

        HttpStatus httpStatus;
        String errorCode;
        String userMessage;

        if (statusCode == 401 || statusCode == 403 || lowerDetail.contains("api key not valid") || lowerDetail.contains("api_key_invalid")) {
            httpStatus = HttpStatus.BAD_GATEWAY;
            errorCode = "GEMINI_INVALID_API_KEY";
            userMessage = "Google Gemini rejected the backend API key. Verify GEMINI_API_KEY configuration on the server.";
        } else if (statusCode == 404 || lowerDetail.contains("not found") || lowerDetail.contains("not supported")) {
            httpStatus = HttpStatus.BAD_GATEWAY;
            errorCode = "GEMINI_MODEL_UNAVAILABLE";
            userMessage = "Configured Gemini model '" + targetModel + "' is unavailable or unsupported for generateContent.";
        } else if (statusCode == 429 || lowerDetail.contains("quota") || lowerDetail.contains("resource_exhausted")) {
            httpStatus = HttpStatus.TOO_MANY_REQUESTS;
            errorCode = "GEMINI_QUOTA_EXCEEDED";
            userMessage = "Google Gemini API rate limit or quota exceeded. Please wait a moment and retry.";
        } else if (statusCode >= 500) {
            httpStatus = HttpStatus.BAD_GATEWAY;
            errorCode = "GEMINI_UPSTREAM_ERROR";
            userMessage = "Google Gemini API is temporarily unavailable (HTTP " + statusCode + "). Please retry.";
        } else {
            httpStatus = HttpStatus.BAD_GATEWAY;
            errorCode = "GEMINI_API_ERROR";
            userMessage = sanitizedDetail.isBlank()
                    ? "Google Gemini API returned HTTP " + statusCode + "."
                    : "Google Gemini API error: " + sanitizedDetail;
        }

        log.warn("Gemini HTTP failure module={} upstreamStatus={} mappedCode={}", moduleName, statusCode, errorCode);
        recordSafeAudit(userId, moduleName, 0, errorCode, "Upstream HTTP " + statusCode);
        return new GeminiIntegrationException(httpStatus, errorCode, userMessage, cause);
    }

    private String extractSanitizedGoogleError(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) return "";
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            String message = root.path("error").path("message").asText("");
            if (message.length() > 220) {
                message = message.substring(0, 220) + "...";
            }
            return message;
        } catch (Exception ignored) {
            return "";
        }
    }

    private static String stripMarkdownCodeFences(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1).trim();
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3).trim();
            }
        }
        return trimmed;
    }

    private int estimateTokens(String prompt, String output) {
        int chars = (prompt != null ? prompt.length() : 0) + (output != null ? output.length() : 0);
        return Math.max(1, chars / 4);
    }

    private void recordSafeAudit(Long userId, String moduleName, int estimatedTokens, String status, String summary) {
        if (userId == null || auditRepository == null || userRepository == null) return;
        try {
            User user = userRepository.findById(userId).orElse(null);
            if (user == null) return;
            AiAssessmentAudit audit = new AiAssessmentAudit();
            audit.setUser(user);
            audit.setModuleName(moduleName != null ? moduleName : "AI");
            audit.setEngineMode("GEMINI_LIVE");
            audit.setEstimatedTokens(estimatedTokens);
            audit.setConfidenceScore("SUCCESS".equals(status) ? 90 : 0);
            audit.setInsufficientInformation(false);
            audit.setStatus(status);
            audit.setSummary(summary != null && summary.length() > 450 ? summary.substring(0, 450) : summary);
            auditRepository.save(audit);
        } catch (Exception ex) {
            log.debug("Could not persist AI audit row: {}", ex.getMessage());
        }
    }
}
