package com.finova.controller;

import com.finova.dto.protection.ProtectionDtos.*;
import com.finova.dto.protection.SecurityScanDtos.ScannerHealthStatusDto;
import com.finova.dto.protection.SecurityScanDtos.SecureImageScanResponse;
import com.finova.entity.AiAssessmentAudit;
import com.finova.security.UserPrincipal;
import com.finova.service.FileSecurityService;
import com.finova.service.InvestorProtectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/protection")
@Tag(name = "AI Investor Protection", description = "Scam Detector, Misinformation Checker, Finfluencer Checker, Risk Analyzer & AI Audits")
public class InvestorProtectionController {

    private final InvestorProtectionService protectionService;
    private final FileSecurityService fileSecurityService;

    public InvestorProtectionController(
            InvestorProtectionService protectionService,
            FileSecurityService fileSecurityService
    ) {
        this.protectionService = protectionService;
        this.fileSecurityService = fileSecurityService;
    }

    @GetMapping("/scam-detector/scanner-status")
    @Operation(summary = "Check isolated ClamAV antivirus engine health and signature database readiness")
    public ResponseEntity<ScannerHealthStatusDto> getScannerStatus() {
        return ResponseEntity.ok(fileSecurityService.getScannerHealth());
    }

    @PostMapping(value = "/scam-detector/scan-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Scan uploaded JPG/JPEG/PNG/WEBP image with ClamAV + ImageIO before running Gemini scam analysis")
    public ResponseEntity<SecureImageScanResponse> scanImageForMalwareAndScam(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "text", required = false) String text) {
        return ResponseEntity.ok(fileSecurityService.scanAndAnalyzeImage(userPrincipal.getId(), file, text));
    }

    @GetMapping("/scam-detector/scans")
    @Operation(summary = "List user's image security and malware scan history")
    public ResponseEntity<List<SecureImageScanResponse>> getImageScanHistory(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(fileSecurityService.getUserScanHistory(userPrincipal.getId()));
    }

    @GetMapping("/scam-detector/scans/{scanId}")
    @Operation(summary = "Inspect an owned image security scan record by scanId")
    public ResponseEntity<SecureImageScanResponse> getImageScanDetail(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable String scanId) {
        return ResponseEntity.ok(fileSecurityService.getOwnedScan(userPrincipal.getId(), scanId));
    }

    @PostMapping(value = "/scam-detector/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Analyze suspicious text or uploaded JPG/PNG/PDF/TXT document for scam indicators")
    public ResponseEntity<ScamAnalysisResponse> analyzeScamMultipart(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(value = "text", required = false) String text,
            @RequestParam(value = "documentId", required = false) Long documentId,
            @RequestParam(value = "file", required = false) MultipartFile file) {
        return ResponseEntity.ok(protectionService.analyzeScam(userPrincipal.getId(), text, documentId, file));
    }

    @PostMapping(value = "/scam-detector/analyze-text", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Analyze text message for scam indicators")
    public ResponseEntity<ScamAnalysisResponse> analyzeScamText(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody MisinformationRequest request) {
        return ResponseEntity.ok(protectionService.analyzeScam(userPrincipal.getId(), request.text(), null, null));
    }

    @GetMapping("/scam-detector/history")
    @Operation(summary = "Get user's scam detection analysis history")
    public ResponseEntity<List<ScamAnalysisResponse>> getScamHistory(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(protectionService.getScamHistory(userPrincipal.getId()));
    }

    @PostMapping("/misinformation/check")
    @Operation(summary = "Fact-check financial claims against verified SEBI/RBI/NSE/BSE rules")
    public ResponseEntity<MisinformationResponse> checkMisinformation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody MisinformationRequest request) {
        return ResponseEntity.ok(protectionService.checkMisinformation(userPrincipal.getId(), request.text()));
    }

    @PostMapping("/misinformation/{id}/flag")
    @Operation(summary = "Report an incorrect misinformation assessment for admin review")
    public ResponseEntity<MisinformationResponse> flagMisinformation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestBody MisinformationFlagRequest request) {
        return ResponseEntity.ok(protectionService.flagMisinformation(userPrincipal.getId(), id, request.feedbackNote()));
    }

    @GetMapping("/misinformation/history")
    @Operation(summary = "Get user's misinformation fact-check history")
    public ResponseEntity<List<MisinformationResponse>> getMisinformationHistory(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(protectionService.getMisinformationHistory(userPrincipal.getId()));
    }

    @PostMapping("/finfluencer/analyze")
    @Operation(summary = "Analyze financial influencer posts and copied recommendations")
    public ResponseEntity<FinfluencerResponse> analyzeFinfluencer(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody FinfluencerRequest request) {
        return ResponseEntity.ok(protectionService.analyzeFinfluencer(userPrincipal.getId(), request));
    }

    @GetMapping("/finfluencer/history")
    @Operation(summary = "Get user's finfluencer analysis history")
    public ResponseEntity<List<FinfluencerResponse>> getFinfluencerHistory(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(protectionService.getFinfluencerHistory(userPrincipal.getId()));
    }

    @GetMapping("/risk-analyzer/instruments")
    @Operation(summary = "Search supported stocks, ETFs, and mutual funds for risk analysis")
    public ResponseEntity<List<MarketInstrumentDto>> searchInstruments(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String assetType) {
        return ResponseEntity.ok(protectionService.searchRiskInstruments(query, assetType));
    }

    @PostMapping("/risk-analyzer/analyze")
    @Operation(summary = "Generate explainable historical investment risk report")
    public ResponseEntity<InvestmentRiskResponse> analyzeRisk(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody RiskAnalyzeRequest request) {
        return ResponseEntity.ok(protectionService.analyzeInvestmentRisk(userPrincipal.getId(), request.symbol()));
    }

    @GetMapping("/risk-analyzer/history")
    @Operation(summary = "Get user's investment risk analysis history")
    public ResponseEntity<List<InvestmentRiskResponse>> getRiskHistory(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(protectionService.getRiskHistory(userPrincipal.getId()));
    }

    @GetMapping("/audits")
    @Operation(summary = "Get user's shared AI assessment audit trail")
    public ResponseEntity<List<AiAssessmentAudit>> getAudits(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(protectionService.getAssessmentAudits(userPrincipal.getId()));
    }
}
