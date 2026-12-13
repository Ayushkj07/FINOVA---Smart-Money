package com.finova.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ai_assessment_audits", indexes = {
    @Index(name = "idx_aaa_user_created", columnList = "user_id, created_at")
})
public class AiAssessmentAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "module_name", nullable = false, length = 60)
    private String moduleName;

    @Column(name = "engine_mode", nullable = false, length = 30)
    private String engineMode;

    @Column(name = "estimated_tokens", nullable = false)
    private Integer estimatedTokens = 0;

    @Column(name = "confidence_score", nullable = false)
    private Integer confidenceScore = 0;

    @Column(name = "insufficient_information", nullable = false)
    private Boolean insufficientInformation = false;

    @Column(nullable = false, length = 30)
    private String status = "SUCCESS";

    @Column(length = 500)
    private String summary;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getModuleName() { return moduleName; }
    public void setModuleName(String moduleName) { this.moduleName = moduleName; }
    public String getEngineMode() { return engineMode; }
    public void setEngineMode(String engineMode) { this.engineMode = engineMode; }
    public Integer getEstimatedTokens() { return estimatedTokens; }
    public void setEstimatedTokens(Integer estimatedTokens) { this.estimatedTokens = estimatedTokens; }
    public Integer getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(Integer confidenceScore) { this.confidenceScore = confidenceScore; }
    public Boolean getInsufficientInformation() { return insufficientInformation; }
    public void setInsufficientInformation(Boolean insufficientInformation) { this.insufficientInformation = insufficientInformation; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
