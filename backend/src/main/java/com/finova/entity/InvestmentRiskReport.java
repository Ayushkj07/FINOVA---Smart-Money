package com.finova.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "investment_risk_reports", indexes = {
    @Index(name = "idx_irr_user_created", columnList = "user_id, created_at")
})
public class InvestmentRiskReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 40)
    private String symbol;

    @Column(name = "asset_name", nullable = false, length = 200)
    private String assetName;

    @Column(name = "asset_type", nullable = false, length = 30)
    private String assetType;

    @Column(name = "risk_score", nullable = false)
    private Integer riskScore;

    @Column(name = "risk_category", nullable = false, length = 30)
    private String riskCategory;

    @Column(name = "confidence_score", nullable = false)
    private Integer confidenceScore;

    @Column(name = "volatility_pct", nullable = false, precision = 8, scale = 2)
    private BigDecimal volatilityPct = BigDecimal.ZERO;

    @Column(name = "max_drawdown_pct", nullable = false, precision = 8, scale = 2)
    private BigDecimal maxDrawdownPct = BigDecimal.ZERO;

    @Column(name = "concentration_note", length = 500)
    private String concentrationNote;

    @Column(name = "data_source", nullable = false, length = 100)
    private String dataSource;

    @Column(name = "is_sample_data", nullable = false)
    private Boolean isSampleData = true;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String methodology;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "historical_series_json", columnDefinition = "TEXT")
    private String historicalSeriesJson;

    @Column(name = "risk_factors_json", columnDefinition = "TEXT")
    private String riskFactorsJson;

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
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public String getAssetType() { return assetType; }
    public void setAssetType(String assetType) { this.assetType = assetType; }
    public Integer getRiskScore() { return riskScore; }
    public void setRiskScore(Integer riskScore) { this.riskScore = riskScore; }
    public String getRiskCategory() { return riskCategory; }
    public void setRiskCategory(String riskCategory) { this.riskCategory = riskCategory; }
    public Integer getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(Integer confidenceScore) { this.confidenceScore = confidenceScore; }
    public BigDecimal getVolatilityPct() { return volatilityPct; }
    public void setVolatilityPct(BigDecimal volatilityPct) { this.volatilityPct = volatilityPct; }
    public BigDecimal getMaxDrawdownPct() { return maxDrawdownPct; }
    public void setMaxDrawdownPct(BigDecimal maxDrawdownPct) { this.maxDrawdownPct = maxDrawdownPct; }
    public String getConcentrationNote() { return concentrationNote; }
    public void setConcentrationNote(String concentrationNote) { this.concentrationNote = concentrationNote; }
    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
    public Boolean getIsSampleData() { return isSampleData; }
    public void setIsSampleData(Boolean isSampleData) { this.isSampleData = isSampleData; }
    public String getMethodology() { return methodology; }
    public void setMethodology(String methodology) { this.methodology = methodology; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public String getHistoricalSeriesJson() { return historicalSeriesJson; }
    public void setHistoricalSeriesJson(String historicalSeriesJson) { this.historicalSeriesJson = historicalSeriesJson; }
    public String getRiskFactorsJson() { return riskFactorsJson; }
    public void setRiskFactorsJson(String riskFactorsJson) { this.riskFactorsJson = riskFactorsJson; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
