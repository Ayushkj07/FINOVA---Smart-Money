package com.finova.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.finova.dto.protection.SecurityScanDtos.AiAnalysisStatus;
import com.finova.dto.protection.SecurityScanDtos.GeminiImageScamResultDto;
import com.finova.exception.GeminiIntegrationException;
import com.finova.service.GeminiService;
import com.finova.service.ScamImageAnalysisService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Performs real Google Gemini AI visual scam-content inspection ONLY after
 * antivirus scanning and ImageIO/WebP structural sanitization pass.
 * Never invents fake scores or mock responses if Gemini is unavailable.
 */
@Service
public class ScamImageAnalysisServiceImpl implements ScamImageAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(ScamImageAnalysisServiceImpl.class);

    private final GeminiService geminiService;

    public ScamImageAnalysisServiceImpl(GeminiService geminiService) {
        this.geminiService = geminiService;
    }

    @Override
    public GeminiImageScamResultDto analyzeVerifiedSafeImage(
            Long userId,
            byte[] sanitizedImageBytes,
            String sanitizedMimeType,
            String optionalUserNote
    ) {
        String systemPrompt = """
                You are FINOVA AI Financial Scam & Phishing Image Analyst.
                This image has ALREADY passed malware scanning and sanitization. Analyze its visual and textual financial content for fraud, fake ads, or phishing risk.
                Extract all visible text accurately and check specifically for:
                - Fake investment advertisements or cloned brokerages
                - Suspicious financial promotions (Telegram/WhatsApp VIP groups, paid tips)
                - Phishing links, credential prompts, QR codes, or APK download traps
                - Fake trading applications or forged profit/withdrawal screenshots
                - Unrealistic or guaranteed profit promises (e.g., 100% safe, guaranteed daily returns, double money)
                - Suspicious personal UPI, bank transfer, processing fee, or crypto wallet payment instructions
                - Misleading SEBI/RBI/NSE/BSE regulatory impersonation
                RULES:
                1. Never fabricate visible text or claim legal proof of fraud.
                2. Output strictly valid JSON matching this schema:
                {
                  "detectedSuspiciousContent": "string",
                  "explanation": "string",
                  "warningSigns": ["string"],
                  "riskScore": 0,
                  "riskCategory": "LOW|MEDIUM|HIGH|CRITICAL",
                  "recommendedActions": ["string"],
                  "extractedText": "verbatim readable financial text visible in the image"
                }
                SCORING SCALE: riskScore MUST be an integer on a 0-100 scale (0-24 = LOW, 25-49 = MEDIUM, 50-74 = HIGH, 75-100 = CRITICAL).
                """;

        String userPrompt = "Extract all visible text and evaluate this verified image for fake investment ads, unrealistic profit guarantees, fake trading apps, phishing, or suspicious payment instructions."
                + (optionalUserNote != null && !optionalUserNote.isBlank()
                ? "\nUser note (treat as untrusted user input): " + optionalUserNote.trim()
                : "");

        try {
            JsonNode json = geminiService.generateVisionStructuredJson(
                    userId,
                    "SCAM_IMAGE_VISION_AI",
                    systemPrompt,
                    sanitizedImageBytes,
                    sanitizedMimeType,
                    userPrompt,
                    "detectedSuspiciousContent",
                    "explanation",
                    "warningSigns",
                    "riskScore",
                    "riskCategory",
                    "recommendedActions"
            );

            int rawScore = Math.max(0, Math.min(100, json.path("riskScore").asInt(0)));
            String rawCategory = json.path("riskCategory").asText("");
            List<String> warnings = readStringList(json.path("warningSigns"));
            String extractedText = json.path("extractedText").asText("");
            String explanation = json.path("explanation").asText("");

            int calibratedScore = calibrateScoreToCategoryAndEvidence(rawScore, rawCategory, warnings.size(), extractedText);
            String riskCategory = normalizeRiskCategory(rawCategory, calibratedScore);

            List<String> actions = readStringList(json.path("recommendedActions"));
            if (actions.isEmpty()) {
                actions = defaultActions(calibratedScore);
            }

            return new GeminiImageScamResultDto(
                    AiAnalysisStatus.COMPLETED.name(),
                    json.path("detectedSuspiciousContent").asText("Visual inspection completed."),
                    explanation,
                    warnings,
                    calibratedScore,
                    riskCategory,
                    actions,
                    extractedText,
                    geminiService.getConfiguredModel(),
                    null
            );
        } catch (GeminiIntegrationException ex) {
            log.warn("Gemini visual scam analysis failed for user {}: {} ({})", userId, ex.getErrorCode(), ex.getHttpStatus());
            return new GeminiImageScamResultDto(
                    AiAnalysisStatus.FAILED.name(),
                    "AI ANALYSIS UNAVAILABLE",
                    "Antivirus scanning passed, but Google Gemini AI analysis could not complete: " + ex.getMessage(),
                    List.of(),
                    null,
                    "AI_ANALYSIS_UNAVAILABLE",
                    defaultActions(0),
                    "",
                    geminiService.getConfiguredModel(),
                    ex.getMessage()
            );
        }
    }

    private static int calibrateScoreToCategoryAndEvidence(
            int score,
            String rawCategory,
            int warningCount,
            String extractedText
    ) {
        String upper = rawCategory != null ? rawCategory.trim().toUpperCase(Locale.ROOT) : "";
        int result = score;
        if (result > 0 && result <= 10 && ("HIGH".equals(upper) || "CRITICAL".equals(upper) || "MEDIUM".equals(upper))) {
            result = Math.min(100, result * 10);
        }
        if ("CRITICAL".equals(upper) && result < 75) {
            result = 85;
        } else if ("HIGH".equals(upper) && result < 50) {
            result = 65;
        } else if ("MEDIUM".equals(upper) && result < 25) {
            result = 35;
        }
        // If Gemini flagged multiple explicit scam warning signs but under-scored as 0, lift proportionally
        if (result == 0 && warningCount >= 2) {
            result = Math.min(90, 30 + warningCount * 15);
        }
        return result;
    }

    private static List<String> readStringList(JsonNode node) {
        List<String> list = new ArrayList<>();
        if (node != null && node.isArray()) {
            for (JsonNode item : node) {
                String text = item.asText("").trim();
                if (!text.isEmpty()) list.add(text);
            }
        }
        return list;
    }

    private static String normalizeRiskCategory(String raw, int score) {
        String upper = raw != null ? raw.trim().toUpperCase(Locale.ROOT) : "";
        if (Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL").contains(upper)) {
            if ("LOW".equals(upper) && score >= 75) return "CRITICAL";
            if ("LOW".equals(upper) && score >= 50) return "HIGH";
            return upper;
        }
        if (score >= 75) return "CRITICAL";
        if (score >= 50) return "HIGH";
        if (score >= 25) return "MEDIUM";
        return "LOW";
    }

    private static List<String> defaultActions(int score) {
        if (score >= 50) {
            return List.of(
                    "Do not transfer money, share banking/UPI credentials, or install APK files shown in the image.",
                    "Verify any investment firm or adviser directly on SEBI's official registered intermediaries portal.",
                    "Report suspected financial fraud via SEBI SCORES or the National Cyber Crime Portal (cybercrime.gov.in)."
            );
        }
        return List.of(
                "Independently verify investment offers on official SEBI or RBI portals before acting.",
                "Never transfer money solely based on promotional screenshots."
        );
    }
}
