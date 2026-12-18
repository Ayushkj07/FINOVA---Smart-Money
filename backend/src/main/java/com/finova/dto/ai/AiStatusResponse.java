package com.finova.dto.ai;

public class AiStatusResponse {
    private boolean enabled;
    private boolean apiKeyConfigured;
    private boolean liveReady;
    private String configuredModel;
    private int rateLimitPerHour;
    private long remainingQuotaThisHour;
    private String statusMessage;

    public AiStatusResponse() {}

    public AiStatusResponse(boolean enabled, boolean apiKeyConfigured, boolean liveReady,
                            String configuredModel, int rateLimitPerHour, long remainingQuotaThisHour,
                            String statusMessage) {
        this.enabled = enabled;
        this.apiKeyConfigured = apiKeyConfigured;
        this.liveReady = liveReady;
        this.configuredModel = configuredModel;
        this.rateLimitPerHour = rateLimitPerHour;
        this.remainingQuotaThisHour = remainingQuotaThisHour;
        this.statusMessage = statusMessage;
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isApiKeyConfigured() { return apiKeyConfigured; }
    public void setApiKeyConfigured(boolean apiKeyConfigured) { this.apiKeyConfigured = apiKeyConfigured; }
    public boolean isLiveReady() { return liveReady; }
    public void setLiveReady(boolean liveReady) { this.liveReady = liveReady; }
    public String getConfiguredModel() { return configuredModel; }
    public void setConfiguredModel(String configuredModel) { this.configuredModel = configuredModel; }
    public int getRateLimitPerHour() { return rateLimitPerHour; }
    public void setRateLimitPerHour(int rateLimitPerHour) { this.rateLimitPerHour = rateLimitPerHour; }
    public long getRemainingQuotaThisHour() { return remainingQuotaThisHour; }
    public void setRemainingQuotaThisHour(long remainingQuotaThisHour) { this.remainingQuotaThisHour = remainingQuotaThisHour; }
    public String getStatusMessage() { return statusMessage; }
    public void setStatusMessage(String statusMessage) { this.statusMessage = statusMessage; }
}
