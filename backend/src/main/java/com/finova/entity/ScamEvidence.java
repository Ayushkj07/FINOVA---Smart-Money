package com.finova.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "scam_evidence", indexes = {
    @Index(name = "idx_se_analysis", columnList = "scam_analysis_id")
})
public class ScamEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scam_analysis_id", nullable = false)
    private ScamAnalysis scamAnalysis;

    @Column(name = "indicator_type", nullable = false, length = 50)
    private String indicatorType;

    @Column(nullable = false, length = 20)
    private String severity;

    @Column(name = "matched_excerpt", columnDefinition = "TEXT")
    private String matchedExcerpt;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "is_verified_fact", nullable = false)
    private Boolean isVerifiedFact = true;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ScamAnalysis getScamAnalysis() { return scamAnalysis; }
    public void setScamAnalysis(ScamAnalysis scamAnalysis) { this.scamAnalysis = scamAnalysis; }
    public String getIndicatorType() { return indicatorType; }
    public void setIndicatorType(String indicatorType) { this.indicatorType = indicatorType; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getMatchedExcerpt() { return matchedExcerpt; }
    public void setMatchedExcerpt(String matchedExcerpt) { this.matchedExcerpt = matchedExcerpt; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public Boolean getIsVerifiedFact() { return isVerifiedFact; }
    public void setIsVerifiedFact(Boolean isVerifiedFact) { this.isVerifiedFact = isVerifiedFact; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
