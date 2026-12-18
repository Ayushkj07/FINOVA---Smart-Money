package com.finova.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "ai_budget_analyses", indexes = {
    @Index(name = "idx_ai_budget_analyses_user_created", columnList = "user_id, created_at")
})
public class AiBudgetAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "analysis_period", nullable = false, length = 60)
    private String analysisPeriod;

    @Column(name = "analysis_type", nullable = false, length = 40)
    private String analysisType = "MONTHLY_ANALYSIS";

    @Column(nullable = false, length = 10)
    private String language = "en";

    @Column(name = "model_used", length = 100)
    private String modelUsed;

    @Column(name = "financial_snapshot", columnDefinition = "TEXT")
    private String financialSnapshot;

    @Column(name = "analysis_result", nullable = false, columnDefinition = "TEXT")
    private String analysisResult;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public AiBudgetAnalysis() {}

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getAnalysisPeriod() {
        return analysisPeriod;
    }

    public void setAnalysisPeriod(String analysisPeriod) {
        this.analysisPeriod = analysisPeriod;
    }

    public String getAnalysisType() {
        return analysisType;
    }

    public void setAnalysisType(String analysisType) {
        this.analysisType = analysisType;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getModelUsed() {
        return modelUsed;
    }

    public void setModelUsed(String modelUsed) {
        this.modelUsed = modelUsed;
    }

    public String getFinancialSnapshot() {
        return financialSnapshot;
    }

    public void setFinancialSnapshot(String financialSnapshot) {
        this.financialSnapshot = financialSnapshot;
    }

    public String getAnalysisResult() {
        return analysisResult;
    }

    public void setAnalysisResult(String analysisResult) {
        this.analysisResult = analysisResult;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
