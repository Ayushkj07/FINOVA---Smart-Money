package com.finova.service;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Optional;

public interface AiGatewayService {

    boolean isGeminiConfigured();

    Optional<String> generateText(Long userId, String moduleName, String systemPrompt, String userPrompt);

    Optional<JsonNode> generateStructuredJson(Long userId, String moduleName, String systemPrompt, String userPrompt, String... requiredFields);

    Optional<String> extractTextFromImage(Long userId, byte[] imageBytes, String mimeType);

    void recordAudit(Long userId, String moduleName, String engineMode, int estimatedTokens,
                     int confidenceScore, boolean insufficientInformation, String status, String summary);
}
