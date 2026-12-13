package com.finova.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "influencer_analyses", indexes = {
    @Index(name = "idx_ia_user_created", columnList = "user_id, created_at")
})
public class InfluencerAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "source_url", length = 500)
    private String sourceUrl;

    @Column(name = "influencer_handle", length = 150)
    private String influencerHandle;

    @Column(name = "copied_content", nullable = false, columnDefinition = "TEXT")
    private String copiedContent;

    @Column(name = "credibility_rating", nullable = false, length = 30)
    private String credibilityRating;

    @Column(name = "risk_score", nullable = false)
    private Integer riskScore;

    @Column(name = "confidence_score", nullable = false)
    private Integer confidenceScore;

    @Column(name = "findings_json", columnDefinition = "TEXT")
    private String findingsJson;

    @Column(name = "promotional_indicators_json", columnDefinition = "TEXT")
    private String promotionalIndicatorsJson;

    @Column(name = "unrealistic_claims_json", columnDefinition = "TEXT")
    private String unrealisticClaimsJson;

    @Column(name = "registration_note", nullable = false, length = 500)
    private String registrationNote;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "analysis_mode", nullable = false, length = 30)
    private String analysisMode = "HYBRID_RULES";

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
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public String getInfluencerHandle() { return influencerHandle; }
    public void setInfluencerHandle(String influencerHandle) { this.influencerHandle = influencerHandle; }
    public String getCopiedContent() { return copiedContent; }
    public void setCopiedContent(String copiedContent) { this.copiedContent = copiedContent; }
    public String getCredibilityRating() { return credibilityRating; }
    public void setCredibilityRating(String credibilityRating) { this.credibilityRating = credibilityRating; }
    public Integer getRiskScore() { return riskScore; }
    public void setRiskScore(Integer riskScore) { this.riskScore = riskScore; }
    public Integer getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(Integer confidenceScore) { this.confidenceScore = confidenceScore; }
    public String getFindingsJson() { return findingsJson; }
    public void setFindingsJson(String findingsJson) { this.findingsJson = findingsJson; }
    public String getPromotionalIndicatorsJson() { return promotionalIndicatorsJson; }
    public void setPromotionalIndicatorsJson(String promotionalIndicatorsJson) { this.promotionalIndicatorsJson = promotionalIndicatorsJson; }
    public String getUnrealisticClaimsJson() { return unrealisticClaimsJson; }
    public void setUnrealisticClaimsJson(String unrealisticClaimsJson) { this.unrealisticClaimsJson = unrealisticClaimsJson; }
    public String getRegistrationNote() { return registrationNote; }
    public void setRegistrationNote(String registrationNote) { this.registrationNote = registrationNote; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public String getAnalysisMode() { return analysisMode; }
    public void setAnalysisMode(String analysisMode) { this.analysisMode = analysisMode; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
