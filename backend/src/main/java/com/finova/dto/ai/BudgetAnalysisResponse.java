package com.finova.dto.ai;

import java.time.Instant;
import java.util.List;

public class BudgetAnalysisResponse {

    private Long analysisId;
    private String analysisType;
    private String analysisPeriod;
    private String language;
    private String modelUsed;
    private boolean insufficientData;
    private FinancialContextSnapshotDto snapshot;

    private String executiveSummary;
    private String spendingBehaviourAnalysis;
    private String financialHealthInsights;
    private String debtBurdenAnalysis;
    private String monthOverMonthAnalysis;
    private String recommendedMonthlyBudgetTarget;
    private String recommendedSavingsTarget;

    private List<String> overspendingAlerts;
    private List<String> unnecessaryExpenses;
    private List<String> unusualPatterns;
    private List<String> recurringExpenseInsights;
    private List<String> smartBudgetRecommendations;
    private List<String> savingsRecommendations;
    private List<String> actionableSteps;
    private List<RecommendedCategoryLimit> suggestedCategoryLimits;

    private String disclaimer;
    private Instant createdAt = Instant.now();

    public static class RecommendedCategoryLimit {
        private String category;
        private String suggestedMonthlyLimitInr;
        private String rationale;

        public RecommendedCategoryLimit() {}

        public RecommendedCategoryLimit(String category, String suggestedMonthlyLimitInr, String rationale) {
            this.category = category;
            this.suggestedMonthlyLimitInr = suggestedMonthlyLimitInr;
            this.rationale = rationale;
        }

        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public String getSuggestedMonthlyLimitInr() { return suggestedMonthlyLimitInr; }
        public void setSuggestedMonthlyLimitInr(String suggestedMonthlyLimitInr) { this.suggestedMonthlyLimitInr = suggestedMonthlyLimitInr; }
        public String getRationale() { return rationale; }
        public void setRationale(String rationale) { this.rationale = rationale; }
    }

    public Long getAnalysisId() { return analysisId; }
    public void setAnalysisId(Long analysisId) { this.analysisId = analysisId; }
    public String getAnalysisType() { return analysisType; }
    public void setAnalysisType(String analysisType) { this.analysisType = analysisType; }
    public String getAnalysisPeriod() { return analysisPeriod; }
    public void setAnalysisPeriod(String analysisPeriod) { this.analysisPeriod = analysisPeriod; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getModelUsed() { return modelUsed; }
    public void setModelUsed(String modelUsed) { this.modelUsed = modelUsed; }
    public boolean isInsufficientData() { return insufficientData; }
    public void setInsufficientData(boolean insufficientData) { this.insufficientData = insufficientData; }
    public FinancialContextSnapshotDto getSnapshot() { return snapshot; }
    public void setSnapshot(FinancialContextSnapshotDto snapshot) { this.snapshot = snapshot; }
    public String getExecutiveSummary() { return executiveSummary; }
    public void setExecutiveSummary(String executiveSummary) { this.executiveSummary = executiveSummary; }
    public String getSpendingBehaviourAnalysis() { return spendingBehaviourAnalysis; }
    public void setSpendingBehaviourAnalysis(String spendingBehaviourAnalysis) { this.spendingBehaviourAnalysis = spendingBehaviourAnalysis; }
    public String getFinancialHealthInsights() { return financialHealthInsights; }
    public void setFinancialHealthInsights(String financialHealthInsights) { this.financialHealthInsights = financialHealthInsights; }
    public String getDebtBurdenAnalysis() { return debtBurdenAnalysis; }
    public void setDebtBurdenAnalysis(String debtBurdenAnalysis) { this.debtBurdenAnalysis = debtBurdenAnalysis; }
    public String getMonthOverMonthAnalysis() { return monthOverMonthAnalysis; }
    public void setMonthOverMonthAnalysis(String monthOverMonthAnalysis) { this.monthOverMonthAnalysis = monthOverMonthAnalysis; }
    public String getRecommendedMonthlyBudgetTarget() { return recommendedMonthlyBudgetTarget; }
    public void setRecommendedMonthlyBudgetTarget(String recommendedMonthlyBudgetTarget) { this.recommendedMonthlyBudgetTarget = recommendedMonthlyBudgetTarget; }
    public String getRecommendedSavingsTarget() { return recommendedSavingsTarget; }
    public void setRecommendedSavingsTarget(String recommendedSavingsTarget) { this.recommendedSavingsTarget = recommendedSavingsTarget; }
    public List<String> getOverspendingAlerts() { return overspendingAlerts; }
    public void setOverspendingAlerts(List<String> overspendingAlerts) { this.overspendingAlerts = overspendingAlerts; }
    public List<String> getUnnecessaryExpenses() { return unnecessaryExpenses; }
    public void setUnnecessaryExpenses(List<String> unnecessaryExpenses) { this.unnecessaryExpenses = unnecessaryExpenses; }
    public List<String> getUnusualPatterns() { return unusualPatterns; }
    public void setUnusualPatterns(List<String> unusualPatterns) { this.unusualPatterns = unusualPatterns; }
    public List<String> getRecurringExpenseInsights() { return recurringExpenseInsights; }
    public void setRecurringExpenseInsights(List<String> recurringExpenseInsights) { this.recurringExpenseInsights = recurringExpenseInsights; }
    public List<String> getSmartBudgetRecommendations() { return smartBudgetRecommendations; }
    public void setSmartBudgetRecommendations(List<String> smartBudgetRecommendations) { this.smartBudgetRecommendations = smartBudgetRecommendations; }
    public List<String> getSavingsRecommendations() { return savingsRecommendations; }
    public void setSavingsRecommendations(List<String> savingsRecommendations) { this.savingsRecommendations = savingsRecommendations; }
    public List<String> getActionableSteps() { return actionableSteps; }
    public void setActionableSteps(List<String> actionableSteps) { this.actionableSteps = actionableSteps; }
    public List<RecommendedCategoryLimit> getSuggestedCategoryLimits() { return suggestedCategoryLimits; }
    public void setSuggestedCategoryLimits(List<RecommendedCategoryLimit> suggestedCategoryLimits) { this.suggestedCategoryLimits = suggestedCategoryLimits; }
    public String getDisclaimer() { return disclaimer; }
    public void setDisclaimer(String disclaimer) { this.disclaimer = disclaimer; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
