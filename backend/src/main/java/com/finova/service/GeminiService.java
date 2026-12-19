package com.finova.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.finova.dto.ai.AiStatusResponse;

import java.util.List;

public interface GeminiService {

    record GeminiTurn(String role, String text) {}

    boolean isEnabled();

    boolean isApiKeyConfigured();

    boolean isLiveReady();

    String getConfiguredModel();

    AiStatusResponse getStatus(Long userId);

    String generateChatResponse(
            Long userId,
            String moduleName,
            String systemInstruction,
            List<GeminiTurn> history,
            String userMessage
    );

    JsonNode generateStructuredJson(
            Long userId,
            String moduleName,
            String systemInstruction,
            String userMessage,
            String... requiredFields
    );

    JsonNode generateVisionStructuredJson(
            Long userId,
            String moduleName,
            String systemInstruction,
            byte[] imageBytes,
            String mimeType,
            String promptText,
            String... requiredFields
    );
}
