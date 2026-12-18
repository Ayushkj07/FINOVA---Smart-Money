package com.finova.dto.ai;

import java.time.Instant;
import java.util.List;

public class AiConversationDetailDto {
    private Long id;
    private String title;
    private String conversationType;
    private String language;
    private Instant createdAt;
    private Instant updatedAt;
    private List<AiMessageDto> messages;

    public AiConversationDetailDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getConversationType() { return conversationType; }
    public void setConversationType(String conversationType) { this.conversationType = conversationType; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public List<AiMessageDto> getMessages() { return messages; }
    public void setMessages(List<AiMessageDto> messages) { this.messages = messages; }
}
