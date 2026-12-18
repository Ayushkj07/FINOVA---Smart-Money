package com.finova;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.dto.ai.AiStatusResponse;
import com.finova.exception.GeminiIntegrationException;
import com.finova.service.GeminiService;
import com.finova.service.impl.GeminiServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.net.SocketTimeoutException;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class GeminiServiceUnitTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void generateChatResponseUsesHeaderNotUrlAndParsesMultiTurnHistory() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

        GeminiServiceImpl service = new GeminiServiceImpl(
                objectMapper, null, null, restTemplate,
                true, "test-secret-key-12345", "gemini-2.5-flash", 40
        );

        String geminiResponseJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          { "text": "SIP stands for Systematic Investment Plan. Even ₹1,000/month builds discipline." }
                        ]
                      },
                      "finishReason": "STOP"
                    }
                  ]
                }
                """;

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-secret-key-12345"))
                .andExpect(requestTo(not(containsString("test-secret-key-12345"))))
                .andExpect(jsonPath("$.contents[0].role").value("user"))
                .andExpect(jsonPath("$.contents[1].role").value("model"))
                .andExpect(jsonPath("$.contents[2].parts[0].text").value("Explain SIP with an example"))
                .andRespond(withSuccess(geminiResponseJson, MediaType.APPLICATION_JSON));

        String answer = service.generateChatResponse(
                10L,
                "FINANCIAL_ASSISTANT",
                "Explain clearly in simple language",
                List.of(
                        new GeminiService.GeminiTurn("USER", "Hi"),
                        new GeminiService.GeminiTurn("ASSISTANT", "Hello! How can I help?")
                ),
                "Explain SIP with an example"
        );

        assertTrue(answer.contains("Systematic Investment Plan"));
        server.verify();

        AiStatusResponse status = service.getStatus(10L);
        assertTrue(status.isLiveReady());
        assertEquals(39, status.getRemainingQuotaThisHour());
        assertEquals("gemini-2.5-flash", status.getConfiguredModel());
    }

    @Test
    void invalidApiKeyReturnsBadGatewayWithoutLeakingKey() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

        GeminiServiceImpl service = new GeminiServiceImpl(
                objectMapper, null, null, restTemplate,
                true, "bad-key-xyz", "gemini-2.5-flash", 40
        );

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"code\":403,\"message\":\"API key not valid\"}}"));

        GeminiIntegrationException ex = assertThrows(GeminiIntegrationException.class, () ->
                service.generateChatResponse(1L, "TEST", "sys", List.of(), "hello"));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getHttpStatus());
        assertEquals("GEMINI_INVALID_API_KEY", ex.getErrorCode());
        assertFalse(ex.getMessage().contains("bad-key-xyz"));
        server.verify();
    }

    @Test
    void quotaExceededReturnsTooManyRequests() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

        GeminiServiceImpl service = new GeminiServiceImpl(
                objectMapper, null, null, restTemplate,
                true, "valid-key-xyz", "gemini-2.5-flash", 40
        );

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"code\":429,\"message\":\"Resource has been exhausted\"}}"));

        GeminiIntegrationException ex = assertThrows(GeminiIntegrationException.class, () ->
                service.generateChatResponse(1L, "TEST", "sys", List.of(), "hello"));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getHttpStatus());
        assertEquals("GEMINI_QUOTA_EXCEEDED", ex.getErrorCode());
        server.verify();
    }

    @Test
    void unavailableModelReturnsBadGatewayWithClearCode() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

        GeminiServiceImpl service = new GeminiServiceImpl(
                objectMapper, null, null, restTemplate,
                true, "valid-key-xyz", "gemini-unknown-model", 40
        );

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-unknown-model:generateContent"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"code\":404,\"message\":\"models/gemini-unknown-model is not found\"}}"));

        GeminiIntegrationException ex = assertThrows(GeminiIntegrationException.class, () ->
                service.generateChatResponse(1L, "TEST", "sys", List.of(), "hello"));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getHttpStatus());
        assertEquals("GEMINI_MODEL_UNAVAILABLE", ex.getErrorCode());
        server.verify();
    }

    @Test
    void timeoutReturnsGatewayTimeout() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

        GeminiServiceImpl service = new GeminiServiceImpl(
                objectMapper, null, null, restTemplate,
                true, "valid-key-xyz", "gemini-2.5-flash", 40
        );

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(request -> {
                    throw new ResourceAccessException("Read timed out", new SocketTimeoutException("Read timed out"));
                });

        GeminiIntegrationException ex = assertThrows(GeminiIntegrationException.class, () ->
                service.generateChatResponse(1L, "TEST", "sys", List.of(), "hello"));

        assertEquals(HttpStatus.GATEWAY_TIMEOUT, ex.getHttpStatus());
        assertEquals("GEMINI_TIMEOUT", ex.getErrorCode());
        server.verify();
    }

    @Test
    void malformedJsonResponseIsRejectedCleanly() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

        GeminiServiceImpl service = new GeminiServiceImpl(
                objectMapper, null, null, restTemplate,
                true, "valid-key-xyz", "gemini-2.5-flash", 40
        );

        String nonJsonCandidate = """
                {
                  "candidates": [
                    {
                      "content": { "parts": [ { "text": "Not valid JSON at all!" } ] }
                    }
                  ]
                }
                """;

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withSuccess(nonJsonCandidate, MediaType.APPLICATION_JSON));

        GeminiIntegrationException ex = assertThrows(GeminiIntegrationException.class, () ->
                service.generateStructuredJson(1L, "BUDGET", "sys", "analyze", "executiveSummary"));

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getHttpStatus());
        assertEquals("GEMINI_MALFORMED_RESPONSE", ex.getErrorCode());
        server.verify();
    }

    @Test
    void missingApiKeyFailsWithServiceUnavailableAndNoFakeReply() {
        GeminiServiceImpl missingKeyService = new GeminiServiceImpl(
                objectMapper, null, null, new RestTemplate(),
                true, "", "gemini-2.5-flash", 40
        );

        assertFalse(missingKeyService.isLiveReady());
        GeminiIntegrationException ex = assertThrows(GeminiIntegrationException.class, () ->
                missingKeyService.generateChatResponse(1L, "TEST", "sys", List.of(), "hello"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getHttpStatus());
        assertEquals("GEMINI_API_KEY_MISSING", ex.getErrorCode());
    }

    @Test
    void localHourlyRateLimitEnforcedPerUser() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

        GeminiServiceImpl service = new GeminiServiceImpl(
                objectMapper, null, null, restTemplate,
                true, "valid-key-xyz", "gemini-2.5-flash", 1
        );

        String ok = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"First ok\"}]}}]}";
        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withSuccess(ok, MediaType.APPLICATION_JSON));

        String first = service.generateChatResponse(7L, "TEST", "sys", List.of(), "q1");
        assertEquals("First ok", first);

        GeminiIntegrationException ex = assertThrows(GeminiIntegrationException.class, () ->
                service.generateChatResponse(7L, "TEST", "sys", List.of(), "q2"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getHttpStatus());
        assertEquals("AI_RATE_LIMIT_EXCEEDED", ex.getErrorCode());
    }

    @Test
    void validStructuredJsonUnwrapsMarkdownFencesCorrectly() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

        GeminiServiceImpl service = new GeminiServiceImpl(
                objectMapper, null, null, restTemplate,
                true, "valid-key-xyz", "gemini-2.5-flash", 40
        );

        String fencedJson = """
                {
                  "candidates": [
                    {
                      "content": {
                        "parts": [
                          { "text": "```json\\n{\\"executiveSummary\\": \\"Healthy 40% savings rate.\\", \\"smartBudgetRecommendations\\": [\\"Keep Food under ₹6000\\"], \\"savingsRecommendations\\": [\\"Transfer ₹5000 on payday\\"]}\\n```" }
                        ]
                      }
                    }
                  ]
                }
                """;

        server.expect(requestTo("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"))
                .andRespond(withSuccess(fencedJson, MediaType.APPLICATION_JSON));

        JsonNode parsed = service.generateStructuredJson(
                5L, "BUDGET", "sys", "analyze",
                "executiveSummary", "smartBudgetRecommendations", "savingsRecommendations"
        );
        assertEquals("Healthy 40% savings rate.", parsed.get("executiveSummary").asText());
        server.verify();
    }
}
