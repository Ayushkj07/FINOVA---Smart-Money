package com.finova.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "user_preferences")
public class UserPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false, length = 10)
    private String language = "en";

    @Column(name = "ai_learning_level", nullable = false, length = 20)
    private String aiLearningLevel = "BEGINNER";

    @Column(name = "in_app_alerts", nullable = false)
    private Boolean inAppAlerts = true;

    @Column(name = "email_alerts", nullable = false)
    private Boolean emailAlerts = true;

    @Column(name = "fraud_alerts", nullable = false)
    private Boolean fraudAlerts = true;

    @Column(name = "goal_reminders", nullable = false)
    private Boolean goalReminders = true;

    @Column(name = "learning_reminders", nullable = false)
    private Boolean learningReminders = true;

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
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getAiLearningLevel() { return aiLearningLevel; }
    public void setAiLearningLevel(String aiLearningLevel) { this.aiLearningLevel = aiLearningLevel; }
    public Boolean getInAppAlerts() { return inAppAlerts; }
    public void setInAppAlerts(Boolean inAppAlerts) { this.inAppAlerts = inAppAlerts; }
    public Boolean getEmailAlerts() { return emailAlerts; }
    public void setEmailAlerts(Boolean emailAlerts) { this.emailAlerts = emailAlerts; }
    public Boolean getFraudAlerts() { return fraudAlerts; }
    public void setFraudAlerts(Boolean fraudAlerts) { this.fraudAlerts = fraudAlerts; }
    public Boolean getGoalReminders() { return goalReminders; }
    public void setGoalReminders(Boolean goalReminders) { this.goalReminders = goalReminders; }
    public Boolean getLearningReminders() { return learningReminders; }
    public void setLearningReminders(Boolean learningReminders) { this.learningReminders = learningReminders; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
