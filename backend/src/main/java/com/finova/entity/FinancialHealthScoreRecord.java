package com.finova.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "financial_health_scores", indexes = {
    @Index(name = "idx_fhs_user_calc", columnList = "user_id, calculated_at")
})
public class FinancialHealthScoreRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "overall_score", nullable = false)
    private Integer overallScore;

    @Column(nullable = false, length = 40)
    private String grade;

    @Column(name = "savings_score", nullable = false)
    private Integer savingsScore;

    @Column(name = "expense_score", nullable = false)
    private Integer expenseScore;

    @Column(name = "budget_score", nullable = false)
    private Integer budgetScore;

    @Column(name = "goals_score", nullable = false)
    private Integer goalsScore;

    @Column(name = "emergency_score", nullable = false)
    private Integer emergencyScore;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String methodology;

    @Column(name = "recommendations_json", columnDefinition = "TEXT")
    private String recommendationsJson;

    @Column(name = "calculated_at", updatable = false)
    private Instant calculatedAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Integer getOverallScore() { return overallScore; }
    public void setOverallScore(Integer overallScore) { this.overallScore = overallScore; }
    public String getGrade() { return grade; }
    public void setGrade(String grade) { this.grade = grade; }
    public Integer getSavingsScore() { return savingsScore; }
    public void setSavingsScore(Integer savingsScore) { this.savingsScore = savingsScore; }
    public Integer getExpenseScore() { return expenseScore; }
    public void setExpenseScore(Integer expenseScore) { this.expenseScore = expenseScore; }
    public Integer getBudgetScore() { return budgetScore; }
    public void setBudgetScore(Integer budgetScore) { this.budgetScore = budgetScore; }
    public Integer getGoalsScore() { return goalsScore; }
    public void setGoalsScore(Integer goalsScore) { this.goalsScore = goalsScore; }
    public Integer getEmergencyScore() { return emergencyScore; }
    public void setEmergencyScore(Integer emergencyScore) { this.emergencyScore = emergencyScore; }
    public String getMethodology() { return methodology; }
    public void setMethodology(String methodology) { this.methodology = methodology; }
    public String getRecommendationsJson() { return recommendationsJson; }
    public void setRecommendationsJson(String recommendationsJson) { this.recommendationsJson = recommendationsJson; }
    public Instant getCalculatedAt() { return calculatedAt; }
    public void setCalculatedAt(Instant calculatedAt) { this.calculatedAt = calculatedAt; }
}
