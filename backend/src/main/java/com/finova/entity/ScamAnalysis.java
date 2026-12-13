package com.finova.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "scam_analyses", indexes = {
    @Index(name = "idx_sa_user_created", columnList = "user_id, created_at")
})
public class ScamAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id")
    private UploadedDocument document;

    @Column(name = "input_type", nullable = false, length = 20)
    private String inputType = "TEXT";

    @Column(name = "submitted_text", columnDefinition = "TEXT")
    private String submittedText;

    @Column(name = "extracted_text", columnDefinition = "TEXT")
    private String extractedText;

    @Column(name = "risk_score", nullable = false)
    private Integer riskScore;

    @Column(name = "risk_category", nullable = false, length = 20)
    private String riskCategory;

    @Column(name = "confidence_score", nullable = false)
    private Integer confidenceScore;

    @Column(name = "insufficient_information", nullable = false)
    private Boolean insufficientInformation = false;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String summary;

    @Column(name = "recommended_actions_json", columnDefinition = "TEXT")
    private String recommendedActionsJson;

    @Column(name = "analysis_mode", nullable = false, length = 30)
    private String analysisMode = "HYBRID_RULES";

    @Column(nullable = false, length = 500)
    private String disclaimer;

    @OneToMany(mappedBy = "scamAnalysis", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ScamEvidence> evidenceItems = new ArrayList<>();

    @Column(name = "created_at", updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public UploadedDocument getDocument() { return document; }
    public void setDocument(UploadedDocument document) { this.document = document; }
    public String getInputType() { return inputType; }
    public void setInputType(String inputType) { this.inputType = inputType; }
    public String getSubmittedText() { return submittedText; }
    public void setSubmittedText(String submittedText) { this.submittedText = submittedText; }
    public String getExtractedText() { return extractedText; }
    public void setExtractedText(String extractedText) { this.extractedText = extractedText; }
    public Integer getRiskScore() { return riskScore; }
    public void setRiskScore(Integer riskScore) { this.riskScore = riskScore; }
    public String getRiskCategory() { return riskCategory; }
    public void setRiskCategory(String riskCategory) { this.riskCategory = riskCategory; }
    public Integer getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(Integer confidenceScore) { this.confidenceScore = confidenceScore; }
    public Boolean getInsufficientInformation() { return insufficientInformation; }
    public void setInsufficientInformation(Boolean insufficientInformation) { this.insufficientInformation = insufficientInformation; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getRecommendedActionsJson() { return recommendedActionsJson; }
    public void setRecommendedActionsJson(String recommendedActionsJson) { this.recommendedActionsJson = recommendedActionsJson; }
    public String getAnalysisMode() { return analysisMode; }
    public void setAnalysisMode(String analysisMode) { this.analysisMode = analysisMode; }
    public String getDisclaimer() { return disclaimer; }
    public void setDisclaimer(String disclaimer) { this.disclaimer = disclaimer; }
    public List<ScamEvidence> getEvidenceItems() { return evidenceItems; }
    public void setEvidenceItems(List<ScamEvidence> evidenceItems) { this.evidenceItems = evidenceItems; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
