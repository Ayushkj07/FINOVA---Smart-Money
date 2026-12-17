package com.finova.dto.features;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public class FinancialChallengeCreateRequest {

    @NotBlank(message = "Challenge title is required")
    private String title;

    @NotBlank(message = "Challenge description is required")
    private String description;

    @NotNull(message = "Target savings amount is required")
    @Positive(message = "Target savings must be positive")
    private BigDecimal targetSavings;

    @NotNull(message = "Duration in days is required")
    @Min(value = 1, message = "Duration must be at least 1 day")
    private Integer durationDays;

    private String badgeName = "Finova Saver";
    private String badgeIcon = "Award";
    private String category = "SAVINGS";

    public FinancialChallengeCreateRequest() {}

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getTargetSavings() { return targetSavings; }
    public void setTargetSavings(BigDecimal targetSavings) { this.targetSavings = targetSavings; }
    public Integer getDurationDays() { return durationDays; }
    public void setDurationDays(Integer durationDays) { this.durationDays = durationDays; }
    public String getBadgeName() { return badgeName; }
    public void setBadgeName(String badgeName) { this.badgeName = badgeName; }
    public String getBadgeIcon() { return badgeIcon; }
    public void setBadgeIcon(String badgeIcon) { this.badgeIcon = badgeIcon; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
}
