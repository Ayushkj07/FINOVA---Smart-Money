package com.finova.dto.protection;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class ProtectionDtos {

    public record EvidenceDto(
            String indicatorType,
            String severity,
            String matchedExcerpt,
            String explanation,
            boolean verifiedFact
    ) {}

    public record ScamAnalysisResponse(
            Long id,
            Long documentId,
            String inputType,
            String extractedText,
            int riskScore,
            String riskCategory,
            int confidenceScore,
            boolean insufficientInformation,
            String summary,
            List<EvidenceDto> evidenceItems,
            List<String> recommendedActions,
            String analysisMode,
            String disclaimer,
            Instant createdAt
    ) {}

    public record SourceCitationDto(
            String authority,
            String title,
            String url,
            String relevanceNote
    ) {}

    public record MisinformationRequest(String text) {}

    public record MisinformationFlagRequest(String feedbackNote) {}

    public record MisinformationResponse(
            Long id,
            String inputText,
            List<String> extractedClaims,
            String verdict,
            int confidenceScore,
            String explanation,
            List<SourceCitationDto> sourceCitations,
            boolean insufficientInformation,
            String analysisMode,
            boolean userFlaggedIncorrect,
            String userFeedbackNote,
            Instant createdAt
    ) {}

    public record FinfluencerRequest(
            String sourceUrl,
            String influencerHandle,
            String copiedContent
    ) {}

    public record FinfluencerResponse(
            Long id,
            String sourceUrl,
            String influencerHandle,
            String credibilityRating,
            int riskScore,
            int confidenceScore,
            List<String> findings,
            List<String> promotionalIndicators,
            List<String> unrealisticClaims,
            String registrationNote,
            String explanation,
            String analysisMode,
            Instant createdAt
    ) {}

    public record MarketInstrumentDto(
            String symbol,
            String name,
            String assetType,
            String sector,
            BigDecimal currentPrice,
            BigDecimal previousClose,
            BigDecimal changePct,
            BigDecimal annualizedVolatilityPct,
            BigDecimal maxDrawdownPct,
            String concentrationNote,
            String dataSource,
            boolean sampleData
    ) {}

    public record RiskAnalyzeRequest(String symbol) {}

    public record HistoricalPointDto(String period, BigDecimal price) {}

    public record InvestmentRiskResponse(
            Long id,
            String symbol,
            String assetName,
            String assetType,
            int riskScore,
            String riskCategory,
            int confidenceScore,
            BigDecimal volatilityPct,
            BigDecimal maxDrawdownPct,
            String concentrationNote,
            String dataSource,
            boolean sampleData,
            String methodology,
            String explanation,
            List<HistoricalPointDto> historicalSeries,
            List<String> riskFactors,
            String disclaimer,
            Instant createdAt
    ) {}

    public record UserReportRequest(
            String reportCategory,
            String referenceType,
            Long referenceId,
            Long documentId,
            String title,
            String description,
            String suspectedEntity,
            String suspectedContactOrUrl
    ) {}

    public record UserReportResponse(
            Long id,
            String reportCategory,
            String referenceType,
            Long referenceId,
            Long documentId,
            String title,
            String description,
            String suspectedEntity,
            String suspectedContactOrUrl,
            String status,
            String adminNotes,
            Instant createdAt,
            Instant updatedAt
    ) {}
}
