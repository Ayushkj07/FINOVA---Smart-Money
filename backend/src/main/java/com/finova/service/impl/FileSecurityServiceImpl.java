package com.finova.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.dto.protection.SecurityScanDtos.*;
import com.finova.entity.*;
import com.finova.entity.enums.NotificationType;
import com.finova.exception.BadRequestException;
import com.finova.exception.ResourceNotFoundException;
import com.finova.repository.AiAssessmentAuditRepository;
import com.finova.repository.FileSecurityScanRepository;
import com.finova.repository.ScamAnalysisRepository;
import com.finova.repository.UserRepository;
import com.finova.service.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class FileSecurityServiceImpl implements FileSecurityService {

    private static final Logger log = LoggerFactory.getLogger(FileSecurityServiceImpl.class);

    public static final String MSG_CLEAN =
            "No known malware was detected by the security scanner. The file can proceed to content analysis.";
    public static final String MSG_MALICIOUS =
            "SECURITY ALERT: This file has been identified as potentially malicious. Do not open, download, forward or share it. The file has been blocked and isolated.";
    public static final String MSG_SUSPICIOUS =
            "SECURITY WARNING: Unusual structural characteristics or embedded payloads were detected. Processing has been blocked and the file was isolated for safety.";
    public static final String MSG_SCAN_FAILED =
            "Security scan could not be completed. This file has not been verified as safe. Do not open or share it until the scan is completed.";
    public static final String MSG_AI_UNAVAILABLE =
            "Antivirus scan passed, but Gemini AI content analysis could not be completed. No scam risk score was generated.";
    private static final String SAFETY_DISCLAIMER =
            "A clean antivirus scan means no known malware signatures matched at scan time; it does not guarantee absolute safety. AI scam indicators are informational and do not prove fraud.";

    private final AntivirusScannerService antivirusScannerService;
    private final ImageValidationService imageValidationService;
    private final QuarantineService quarantineService;
    private final ScamImageAnalysisService scamImageAnalysisService;
    private final FileSecurityScanRepository scanRepository;
    private final ScamAnalysisRepository scamAnalysisRepository;
    private final AiAssessmentAuditRepository auditRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    private final Map<Long, Deque<Instant>> rateLimitBuckets = new ConcurrentHashMap<>();

    @Value("${app.security.scanner.max-image-bytes:5242880}")
    private long maxImageBytes = 5242880L;

    @Value("${app.security.scanner.rate-limit-per-hour:30}")
    private int rateLimitPerHour = 30;

    public FileSecurityServiceImpl(
            AntivirusScannerService antivirusScannerService,
            ImageValidationService imageValidationService,
            QuarantineService quarantineService,
            ScamImageAnalysisService scamImageAnalysisService,
            FileSecurityScanRepository scanRepository,
            ScamAnalysisRepository scamAnalysisRepository,
            AiAssessmentAuditRepository auditRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            ObjectMapper objectMapper
    ) {
        this.antivirusScannerService = antivirusScannerService;
        this.imageValidationService = imageValidationService;
        this.quarantineService = quarantineService;
        this.scamImageAnalysisService = scamImageAnalysisService;
        this.scanRepository = scanRepository;
        this.scamAnalysisRepository = scamAnalysisRepository;
        this.auditRepository = auditRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
    }

    @Override
    public ScannerHealthStatusDto getScannerHealth() {
        return antivirusScannerService.checkHealth();
    }

    @Override
    @Transactional
    public SecureImageScanResponse scanAndAnalyzeImage(Long userId, MultipartFile file, String optionalText) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        enforceRateLimit(userId);

        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please upload a non-empty JPG, JPEG, PNG, or WEBP image file.");
        }
        if (file.getSize() > maxImageBytes) {
            throw new BadRequestException("Image exceeds maximum permitted size of " + (maxImageBytes / (1024 * 1024)) + " MB.");
        }

        String safeFilename = sanitizeFilename(file.getOriginalFilename());
        String ext = extractExtension(safeFilename);
        if (!imageValidationService.isAllowedImageExtension(ext)) {
            throw new BadRequestException("Unsupported file format '." + (ext.isBlank() ? "unknown" : ext)
                    + "'. Supported formats: JPG, JPEG, PNG, WEBP.");
        }

        byte[] rawBytes;
        try {
            rawBytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Unable to read uploaded image bytes.");
        }
        if (rawBytes.length == 0 || rawBytes.length > maxImageBytes) {
            throw new BadRequestException("Uploaded image size is invalid or exceeds limit.");
        }

        String declaredMime = file.getContentType() != null ? file.getContentType() : "application/octet-stream";
        String sha256 = computeSha256(rawBytes);
        String scanId = "SCAN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT);

        Path tempPath = quarantineService.stageTemporaryFile(scanId, rawBytes);
        try {
            // STEP 1: Mandatory Real Antivirus Scan BEFORE decoding, OCR, or Gemini
            AntivirusScannerService.AntivirusScanResult avResult = antivirusScannerService.scanBytes(rawBytes);

            if (avResult.status() == AntivirusStatus.MALICIOUS) {
                String quarantinePath = quarantineService.quarantineFile(userId, scanId, rawBytes,
                        "AV_THREAT:" + avResult.detectedThreat());

                FileSecurityScan scan = buildBaseRecord(scanId, user, safeFilename, ext.toUpperCase(Locale.ROOT),
                        declaredMime, rawBytes.length, sha256);
                scan.setAntivirusStatus(AntivirusStatus.MALICIOUS.name());
                scan.setDetectedThreat(avResult.detectedThreat());
                scan.setScannerEngine(avResult.scannerEngine());
                scan.setAiAnalysisStatus(AiAnalysisStatus.BLOCKED.name());
                scan.setQuarantinePath(quarantinePath);
                scan.setRiskScore(null);
                scan.setRiskCategory("CRITICAL_MALWARE");
                scan.setFinalSecurityResult("MALICIOUS_BLOCKED");
                scan.setFindingsJson(writeJsonSafe(Map.of(
                        "securityNotice", MSG_MALICIOUS,
                        "detectedThreat", avResult.detectedThreat() != null ? avResult.detectedThreat() : "Malware.Signature"
                )));
                scan = scanRepository.save(scan);

                recordAudit(user, "MALICIOUS", 100, "Malicious file quarantined: " + avResult.detectedThreat());
                sendSecurityAlert(userId, "Malicious Upload Blocked & Quarantined",
                        "File '" + safeFilename + "' matched malware signature (" + avResult.detectedThreat() + ") and was isolated.");

                return new SecureImageScanResponse(
                        scan.getScanId(),
                        scan.getOriginalFilename(),
                        scan.getFileType(),
                        scan.getFileSize(),
                        scan.getFileHash(),
                        AntivirusStatus.MALICIOUS.name(),
                        avResult.detectedThreat(),
                        avResult.scannerEngine(),
                        AiAnalysisStatus.BLOCKED.name(),
                        "MALICIOUS_BLOCKED",
                        null,
                        "CRITICAL_MALWARE",
                        false,
                        MSG_MALICIOUS,
                        SAFETY_DISCLAIMER,
                        true,
                        null,
                        null,
                        null,
                        scan.getScanTimestamp()
                );
            }

            if (avResult.status() == AntivirusStatus.SCAN_FAILED) {
                FileSecurityScan scan = buildBaseRecord(scanId, user, safeFilename, ext.toUpperCase(Locale.ROOT),
                        declaredMime, rawBytes.length, sha256);
                scan.setAntivirusStatus(AntivirusStatus.SCAN_FAILED.name());
                scan.setScannerEngine(avResult.scannerEngine());
                scan.setAiAnalysisStatus(AiAnalysisStatus.NOT_RUN.name());
                scan.setRiskScore(null);
                scan.setRiskCategory("UNKNOWN");
                scan.setFinalSecurityResult("UNKNOWN");
                scan.setFindingsJson(writeJsonSafe(Map.of(
                        "securityNotice", MSG_SCAN_FAILED,
                        "detail", avResult.detailMessage() != null ? avResult.detailMessage() : "Antivirus engine unavailable"
                )));
                scan = scanRepository.save(scan);

                recordAudit(user, "SCAN_FAILED", 0, avResult.detailMessage());

                return new SecureImageScanResponse(
                        scan.getScanId(),
                        scan.getOriginalFilename(),
                        scan.getFileType(),
                        scan.getFileSize(),
                        scan.getFileHash(),
                        AntivirusStatus.SCAN_FAILED.name(),
                        null,
                        avResult.scannerEngine(),
                        AiAnalysisStatus.NOT_RUN.name(),
                        "UNKNOWN",
                        null,
                        "UNKNOWN",
                        false,
                        MSG_SCAN_FAILED,
                        SAFETY_DISCLAIMER,
                        false,
                        null,
                        null,
                        null,
                        scan.getScanTimestamp()
                );
            }

            // STEP 2: Deep Structural File & Image Validation + Sanitized Re-Encoding
            ImageValidationService.ImageValidationOutcome validation =
                    imageValidationService.validateAndSanitize(safeFilename, declaredMime, rawBytes);

            if (!validation.passed()) {
                String quarantinePath = quarantineService.quarantineFile(userId, scanId, rawBytes,
                        "STRUCTURAL_ANOMALY:" + validation.failureReason());

                FileSecurityScan scan = buildBaseRecord(scanId, user, safeFilename,
                        validation.canonicalFormat() != null ? validation.canonicalFormat() : ext.toUpperCase(Locale.ROOT),
                        declaredMime, rawBytes.length, sha256);
                scan.setImageWidth(validation.summary().width());
                scan.setImageHeight(validation.summary().height());
                scan.setAntivirusStatus(AntivirusStatus.SUSPICIOUS.name());
                scan.setDetectedThreat(validation.failureReason());
                scan.setScannerEngine(avResult.scannerEngine());
                scan.setAiAnalysisStatus(AiAnalysisStatus.BLOCKED.name());
                scan.setQuarantinePath(quarantinePath);
                scan.setRiskScore(null);
                scan.setRiskCategory("SUSPICIOUS");
                scan.setFinalSecurityResult("SUSPICIOUS_BLOCKED");
                scan.setFindingsJson(writeJsonSafe(Map.of(
                        "securityNotice", MSG_SUSPICIOUS,
                        "structuralChecks", validation.summary(),
                        "failureReason", validation.failureReason()
                )));
                scan = scanRepository.save(scan);

                recordAudit(user, "SUSPICIOUS", 0, validation.failureReason());

                return new SecureImageScanResponse(
                        scan.getScanId(),
                        scan.getOriginalFilename(),
                        scan.getFileType(),
                        scan.getFileSize(),
                        scan.getFileHash(),
                        AntivirusStatus.SUSPICIOUS.name(),
                        validation.failureReason(),
                        avResult.scannerEngine(),
                        AiAnalysisStatus.BLOCKED.name(),
                        "SUSPICIOUS_BLOCKED",
                        null,
                        "SUSPICIOUS",
                        false,
                        MSG_SUSPICIOUS,
                        SAFETY_DISCLAIMER,
                        true,
                        validation.summary(),
                        null,
                        null,
                        scan.getScanTimestamp()
                );
            }

            // STEP 3: Gemini Vision Scam Analysis ONLY on clean sanitized bytes
            GeminiImageScamResultDto aiResult = scamImageAnalysisService.analyzeVerifiedSafeImage(
                    userId,
                    validation.sanitizedBytes(),
                    validation.sanitizedMimeType(),
                    optionalText
            );

            boolean aiCompleted = AiAnalysisStatus.COMPLETED.name().equals(aiResult.aiAnalysisStatus());
            Integer nullableRiskScore = aiCompleted ? aiResult.riskScore() : null;
            String effectiveRiskCategory = aiCompleted ? aiResult.riskCategory() : "AI_ANALYSIS_UNAVAILABLE";
            String finalResult = aiCompleted ? "CLEAN_AND_ANALYZED" : "AI_ANALYSIS_UNAVAILABLE";
            String effectiveNotice = aiCompleted ? MSG_CLEAN : MSG_AI_UNAVAILABLE;

            boolean scamDetected = aiCompleted && nullableRiskScore != null
                    && (nullableRiskScore >= 40
                    || "HIGH".equals(effectiveRiskCategory)
                    || "CRITICAL".equals(effectiveRiskCategory));

            ScamAnalysis linkedScamAnalysis = null;
            if (aiCompleted) {
                linkedScamAnalysis = persistLinkedScamAnalysis(user, optionalText, aiResult);
            }

            FileSecurityScan scan = buildBaseRecord(scanId, user, safeFilename, validation.canonicalFormat(),
                    declaredMime, rawBytes.length, sha256);
            scan.setImageWidth(validation.summary().width());
            scan.setImageHeight(validation.summary().height());
            scan.setAntivirusStatus(AntivirusStatus.CLEAN.name());
            scan.setScannerEngine(avResult.scannerEngine());
            scan.setAiAnalysisStatus(aiResult.aiAnalysisStatus());
            scan.setScamAnalysis(linkedScamAnalysis);
            scan.setRiskScore(nullableRiskScore);
            scan.setRiskCategory(effectiveRiskCategory);
            scan.setFinalSecurityResult(finalResult);
            scan.setFindingsJson(writeJsonSafe(Map.of(
                    "securityNotice", effectiveNotice,
                    "structuralChecks", validation.summary(),
                    "aiScamAnalysis", aiResult
            )));
            scan = scanRepository.save(scan);

            recordAudit(user, "CLEAN", nullableRiskScore != null ? nullableRiskScore : 0,
                    "AV CLEAN (" + validation.canonicalFormat() + ") + Gemini " + aiResult.aiAnalysisStatus());

            return new SecureImageScanResponse(
                    scan.getScanId(),
                    scan.getOriginalFilename(),
                    scan.getFileType(),
                    scan.getFileSize(),
                    scan.getFileHash(),
                    AntivirusStatus.CLEAN.name(),
                    null,
                    avResult.scannerEngine(),
                    aiResult.aiAnalysisStatus(),
                    finalResult,
                    nullableRiskScore,
                    effectiveRiskCategory,
                    scamDetected,
                    effectiveNotice,
                    SAFETY_DISCLAIMER,
                    false,
                    validation.summary(),
                    aiResult,
                    linkedScamAnalysis != null ? linkedScamAnalysis.getId() : null,
                    scan.getScanTimestamp()
            );
        } finally {
            quarantineService.cleanupTemporaryFile(tempPath);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<SecureImageScanResponse> getUserScanHistory(Long userId) {
        return scanRepository.findTop20ByUserIdOrderByScanTimestampDesc(userId)
                .stream()
                .map(this::toSummaryResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SecureImageScanResponse getOwnedScan(Long userId, String scanId) {
        FileSecurityScan scan = scanRepository.findByScanId(scanId)
                .orElseThrow(() -> new ResourceNotFoundException("Security scan record not found."));
        if (!scan.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("You do not have permission to access this security scan record.");
        }
        return toSummaryResponse(scan);
    }

    private ScamAnalysis persistLinkedScamAnalysis(User user, String optionalText, GeminiImageScamResultDto aiResult) {
        int score = aiResult.riskScore() != null ? aiResult.riskScore() : 0;
        ScamAnalysis sa = new ScamAnalysis();
        sa.setUser(user);
        sa.setInputType("IMAGE");
        sa.setSubmittedText(optionalText);
        sa.setExtractedText(aiResult.extractedText());
        sa.setRiskScore(score);
        sa.setRiskCategory(aiResult.riskCategory() != null ? aiResult.riskCategory() : "LOW");
        sa.setConfidenceScore(85);
        sa.setInsufficientInformation(false);
        sa.setSummary(aiResult.explanation() != null && !aiResult.explanation().isBlank()
                ? aiResult.explanation()
                : aiResult.detectedSuspiciousContent());
        sa.setRecommendedActionsJson(writeJsonSafe(aiResult.recommendedActions()));
        sa.setAnalysisMode("GEMINI_VISION_SAFE_SCAN");
        sa.setDisclaimer(SAFETY_DISCLAIMER);

        if (aiResult.warningSigns() != null) {
            for (String sign : aiResult.warningSigns()) {
                ScamEvidence ev = new ScamEvidence();
                ev.setScamAnalysis(sa);
                ev.setIndicatorType("VISUAL_SCAM_INDICATOR");
                ev.setSeverity(sa.getRiskCategory());
                ev.setMatchedExcerpt("");
                ev.setExplanation(sign);
                ev.setIsVerifiedFact(false);
                sa.getEvidenceItems().add(ev);
            }
        }
        return scamAnalysisRepository.save(sa);
    }

    private SecureImageScanResponse toSummaryResponse(FileSecurityScan scan) {
        StructuralCheckSummaryDto structural = null;
        GeminiImageScamResultDto aiResult = null;

        if (scan.getFindingsJson() != null && !scan.getFindingsJson().isBlank()) {
            try {
                var root = objectMapper.readTree(scan.getFindingsJson());
                if (root.has("structuralChecks") && !root.get("structuralChecks").isNull()) {
                    structural = objectMapper.treeToValue(root.get("structuralChecks"), StructuralCheckSummaryDto.class);
                }
                if (root.has("aiScamAnalysis") && !root.get("aiScamAnalysis").isNull()) {
                    aiResult = objectMapper.treeToValue(root.get("aiScamAnalysis"), GeminiImageScamResultDto.class);
                }
            } catch (Exception ignored) {
            }
        }

        boolean aiCompleted = "COMPLETED".equals(scan.getAiAnalysisStatus());
        Integer riskScore = scan.getRiskScore();
        if (riskScore == null && aiCompleted && aiResult != null) {
            riskScore = aiResult.riskScore();
        }
        if (!aiCompleted) {
            riskScore = null;
        }

        String riskCategory = scan.getRiskCategory();
        if (riskCategory == null || riskCategory.isBlank()) {
            riskCategory = switch (scan.getAntivirusStatus()) {
                case "MALICIOUS" -> "CRITICAL_MALWARE";
                case "SUSPICIOUS" -> "SUSPICIOUS";
                case "SCAN_FAILED" -> "UNKNOWN";
                default -> aiCompleted && aiResult != null ? aiResult.riskCategory() : "AI_ANALYSIS_UNAVAILABLE";
            };
        }

        String finalResult = scan.getFinalSecurityResult();
        if (finalResult == null || finalResult.isBlank()) {
            finalResult = switch (scan.getAntivirusStatus()) {
                case "MALICIOUS" -> "MALICIOUS_BLOCKED";
                case "SUSPICIOUS" -> "SUSPICIOUS_BLOCKED";
                case "SCAN_FAILED" -> "UNKNOWN";
                default -> aiCompleted ? "CLEAN_AND_ANALYZED" : "AI_ANALYSIS_UNAVAILABLE";
            };
        }

        String notice = switch (scan.getAntivirusStatus()) {
            case "MALICIOUS" -> MSG_MALICIOUS;
            case "SUSPICIOUS" -> MSG_SUSPICIOUS;
            case "SCAN_FAILED" -> MSG_SCAN_FAILED;
            default -> aiCompleted ? MSG_CLEAN : MSG_AI_UNAVAILABLE;
        };

        boolean scamDetected = aiCompleted && riskScore != null
                && (riskScore >= 40 || "HIGH".equals(riskCategory) || "CRITICAL".equals(riskCategory));

        return new SecureImageScanResponse(
                scan.getScanId(),
                scan.getOriginalFilename(),
                scan.getFileType(),
                scan.getFileSize(),
                scan.getFileHash(),
                scan.getAntivirusStatus(),
                scan.getDetectedThreat(),
                scan.getScannerEngine(),
                scan.getAiAnalysisStatus(),
                finalResult,
                riskScore,
                riskCategory,
                scamDetected,
                notice,
                SAFETY_DISCLAIMER,
                scan.getQuarantinePath() != null && !scan.getQuarantinePath().isBlank(),
                structural,
                aiResult,
                scan.getScamAnalysis() != null ? scan.getScamAnalysis().getId() : null,
                scan.getScanTimestamp()
        );
    }

    private FileSecurityScan buildBaseRecord(
            String scanId,
            User user,
            String originalFilename,
            String fileType,
            String declaredMime,
            long size,
            String hash
    ) {
        FileSecurityScan scan = new FileSecurityScan();
        scan.setScanId(scanId);
        scan.setUser(user);
        scan.setOriginalFilename(originalFilename);
        scan.setFileType(fileType);
        scan.setDeclaredMimeType(declaredMime);
        scan.setFileSize(size);
        scan.setFileHash(hash);
        scan.setScanTimestamp(Instant.now());
        scan.setUpdatedAt(Instant.now());
        return scan;
    }

    private void enforceRateLimit(Long userId) {
        if (rateLimitPerHour <= 0) return;
        Instant cutoff = Instant.now().minus(1, ChronoUnit.HOURS);
        Deque<Instant> bucket = rateLimitBuckets.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (bucket) {
            while (!bucket.isEmpty() && bucket.peekFirst().isBefore(cutoff)) {
                bucket.pollFirst();
            }
            if (bucket.size() >= rateLimitPerHour) {
                throw new BadRequestException("Hourly image security scan limit (" + rateLimitPerHour + "/hr) exceeded. Please wait before scanning another file.");
            }
            bucket.addLast(Instant.now());
        }
    }

    private void sendSecurityAlert(Long userId, String title, String message) {
        try {
            notificationService.createNotification(userId, title, message, NotificationType.FRAUD_ALERT,
                    "/investor-protection/scam-detector");
        } catch (Exception ex) {
            log.debug("Could not store security notification: {}", ex.getMessage());
        }
    }

    private void recordAudit(User user, String status, int score, String summary) {
        try {
            AiAssessmentAudit audit = new AiAssessmentAudit();
            audit.setUser(user);
            audit.setModuleName("FILE_SECURITY_SCANNER");
            audit.setEngineMode("ANTIVIRUS_AND_IMAGEIO");
            audit.setEstimatedTokens(0);
            audit.setConfidenceScore(score);
            audit.setInsufficientInformation("SCAN_FAILED".equals(status));
            audit.setStatus(status);
            audit.setSummary(summary != null && summary.length() > 450 ? summary.substring(0, 450) : summary);
            auditRepository.save(audit);
        } catch (Exception ex) {
            log.debug("Could not save security scan audit: {}", ex.getMessage());
        }
    }

    private String writeJsonSafe(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private static String sanitizeFilename(String raw) {
        if (raw == null || raw.isBlank()) return "upload.bin";
        return Paths.get(raw).getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static String extractExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0 || idx == filename.length() - 1) return "";
        return filename.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    private static String computeSha256(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception ex) {
            return "unavailable";
        }
    }
}
