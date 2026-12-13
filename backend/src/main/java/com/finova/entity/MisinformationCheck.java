package com.finova.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "misinformation_checks", indexes = {
    @Index(name = "idx_mc_user_created", columnList = "user_id, created_at")
})
public class MisinformationCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "input_text", nullable = false, columnDefinition = "TEXT")
    private String inputText;

    @Column(name = "extracted_claims_json", columnDefinition = "TEXT")
    private String extractedClaimsJson;

    @Column(nullable = false, length = 30)
    private String verdict;

    @Column(name = "confidence_score", nullable = false)
    private Integer confidenceScore;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "source_citations_json", columnDefinition = "TEXT")
    private String sourceCitationsJson;

    @Column(name = "insufficient_information", nullable = false)
    private Boolean insufficientInformation = false;

    @Column(name = "analysis_mode", nullable = false, length = 30)
    private String analysisMode = "HYBRID_RULES";

    @Column(name = "user_flagged_incorrect", nullable = false)
    private Boolean userFlaggedIncorrect = false;

    @Column(name = "user_feedback_note", columnDefinition = "TEXT")
    private String userFeedbackNote;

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
    public String getInputText() { return inputText; }
    public void setInputText(String inputText) { this.inputText = inputText; }
    public String getExtractedClaimsJson() { return extractedClaimsJson; }
    public void setExtractedClaimsJson(String extractedClaimsJson) { this.extractedClaimsJson = extractedClaimsJson; }
    public String getVerdict() { return verdict; }
    public void setVerdict(String verdict) { this.verdict = verdict; }
    public Integer getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(Integer confidenceScore) { this.confidenceScore = confidenceScore; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public String getSourceCitationsJson() { return sourceCitationsJson; }
    public void setSourceCitationsJson(String sourceCitationsJson) { this.sourceCitationsJson = sourceCitationsJson; }
    public Boolean getInsufficientInformation() { return insufficientInformation; }
    public void setInsufficientInformation(Boolean insufficientInformation) { this.insufficientInformation = insufficientInformation; }
    public String getAnalysisMode() { return analysisMode; }
    public void setAnalysisMode(String analysisMode) { this.analysisMode = analysisMode; }
    public Boolean getUserFlaggedIncorrect() { return userFlaggedIncorrect; }
    public void setUserFlaggedIncorrect(Boolean userFlaggedIncorrect) { this.userFlaggedIncorrect = userFlaggedIncorrect; }
    public String getUserFeedbackNote() { return userFeedbackNote; }
    public void setUserFeedbackNote(String userFeedbackNote) { this.userFeedbackNote = userFeedbackNote; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
