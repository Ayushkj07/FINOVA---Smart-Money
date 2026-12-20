package com.finova.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "file_security_scans", indexes = {
    @Index(name = "idx_fss_user_ts", columnList = "user_id, scan_timestamp"),
    @Index(name = "idx_fss_status", columnList = "antivirus_status")
})
public class FileSecurityScan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "scan_id", nullable = false, unique = true, length = 64)
    private String scanId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "file_type", nullable = false, length = 60)
    private String fileType;

    @Column(name = "declared_mime_type", length = 100)
    private String declaredMimeType;

    @Column(name = "file_size", nullable = false)
    private Long fileSize;

    @Column(name = "file_hash", nullable = false, length = 64)
    private String fileHash;

    @Column(name = "image_width")
    private Integer imageWidth;

    @Column(name = "image_height")
    private Integer imageHeight;

    @Column(name = "antivirus_status", nullable = false, length = 30)
    private String antivirusStatus; // CLEAN, MALICIOUS, SUSPICIOUS, SCAN_FAILED

    @Column(name = "detected_threat", length = 255)
    private String detectedThreat;

    @Column(name = "scanner_engine", length = 120)
    private String scannerEngine;

    @Column(name = "ai_analysis_status", nullable = false, length = 40)
    private String aiAnalysisStatus; // NOT_RUN, COMPLETED, BLOCKED, FAILED

    @Column(name = "quarantine_path", length = 500)
    private String quarantinePath;

    @Column(name = "findings_json", columnDefinition = "TEXT")
    private String findingsJson;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scam_analysis_id")
    private ScamAnalysis scamAnalysis;

    @Column(name = "risk_score")
    private Integer riskScore;

    @Column(name = "risk_category", length = 40)
    private String riskCategory;

    @Column(name = "final_security_result", length = 50)
    private String finalSecurityResult;

    @Column(name = "scan_timestamp", nullable = false, updatable = false)
    private Instant scanTimestamp = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getScanId() { return scanId; }
    public void setScanId(String scanId) { this.scanId = scanId; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getOriginalFilename() { return originalFilename; }
    public void setOriginalFilename(String originalFilename) { this.originalFilename = originalFilename; }
    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }
    public String getDeclaredMimeType() { return declaredMimeType; }
    public void setDeclaredMimeType(String declaredMimeType) { this.declaredMimeType = declaredMimeType; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public String getFileHash() { return fileHash; }
    public void setFileHash(String fileHash) { this.fileHash = fileHash; }
    public Integer getImageWidth() { return imageWidth; }
    public void setImageWidth(Integer imageWidth) { this.imageWidth = imageWidth; }
    public Integer getImageHeight() { return imageHeight; }
    public void setImageHeight(Integer imageHeight) { this.imageHeight = imageHeight; }
    public String getAntivirusStatus() { return antivirusStatus; }
    public void setAntivirusStatus(String antivirusStatus) { this.antivirusStatus = antivirusStatus; }
    public String getDetectedThreat() { return detectedThreat; }
    public void setDetectedThreat(String detectedThreat) { this.detectedThreat = detectedThreat; }
    public String getScannerEngine() { return scannerEngine; }
    public void setScannerEngine(String scannerEngine) { this.scannerEngine = scannerEngine; }
    public String getAiAnalysisStatus() { return aiAnalysisStatus; }
    public void setAiAnalysisStatus(String aiAnalysisStatus) { this.aiAnalysisStatus = aiAnalysisStatus; }
    public String getQuarantinePath() { return quarantinePath; }
    public void setQuarantinePath(String quarantinePath) { this.quarantinePath = quarantinePath; }
    public String getFindingsJson() { return findingsJson; }
    public void setFindingsJson(String findingsJson) { this.findingsJson = findingsJson; }
    public ScamAnalysis getScamAnalysis() { return scamAnalysis; }
    public void setScamAnalysis(ScamAnalysis scamAnalysis) { this.scamAnalysis = scamAnalysis; }
    public Integer getRiskScore() { return riskScore; }
    public void setRiskScore(Integer riskScore) { this.riskScore = riskScore; }
    public String getRiskCategory() { return riskCategory; }
    public void setRiskCategory(String riskCategory) { this.riskCategory = riskCategory; }
    public String getFinalSecurityResult() { return finalSecurityResult; }
    public void setFinalSecurityResult(String finalSecurityResult) { this.finalSecurityResult = finalSecurityResult; }
    public Instant getScanTimestamp() { return scanTimestamp; }
    public void setScanTimestamp(Instant scanTimestamp) { this.scanTimestamp = scanTimestamp; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
