package com.finova.dto.protection;

import java.time.Instant;
import java.util.List;

public class SecurityScanDtos {

    public enum AntivirusStatus {
        CLEAN,
        MALICIOUS,
        SUSPICIOUS,
        SCAN_FAILED
    }

    public enum AiAnalysisStatus {
        COMPLETED,
        BLOCKED,
        FAILED,
        NOT_RUN
    }

    public record ScannerHealthStatusDto(
            boolean enabled,
            boolean daemonReachable,
            boolean signaturesLoaded,
            String engineVersion,
            String hostConfigured,
            int portConfigured,
            String message
    ) {}

    public record StructuralCheckSummaryDto(
            String detectedFormat,
            String declaredMimeType,
            boolean mimeMatched,
            boolean magicBytesValid,
            boolean imageDecoded,
            boolean reEncodedSanitized,
            Integer width,
            Integer height,
            List<String> anomalyFlags
    ) {}

    public record GeminiImageScamResultDto(
            String aiAnalysisStatus,
            String detectedSuspiciousContent,
            String explanation,
            List<String> warningSigns,
            Integer riskScore,
            String riskCategory,
            List<String> recommendedActions,
            String extractedText,
            String modelUsed,
            String errorMessage
    ) {}

    public record SecureImageScanResponse(
            String scanId,
            String originalFilename,
            String fileType,
            long fileSize,
            String fileHash,
            String antivirusStatus,
            String detectedThreat,
            String scannerEngine,
            String aiAnalysisStatus,
            String finalSecurityResult,
            Integer riskScore,
            String riskCategory,
            boolean scamDetected,
            String securityNotice,
            String safetyDisclaimer,
            boolean quarantined,
            StructuralCheckSummaryDto structuralChecks,
            GeminiImageScamResultDto aiScamAnalysis,
            Long scamAnalysisId,
            Instant scanTimestamp
    ) {}
}
