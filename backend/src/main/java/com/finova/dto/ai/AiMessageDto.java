package com.finova.dto.ai;

import java.time.Instant;

public class AiMessageDto {
    private Long id;
    private String role;
    private String content;
    private String modelUsed;
    private Instant createdAt;

    public AiMessageDto() {}

    public AiMessageDto(Long id, String role, String content, String modelUsed, Instant createdAt) {
        this.id = id;
        this.role = role;
        this.content = content;
        this.modelUsed = modelUsed;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getModelUsed() { return modelUsed; }
    public void setModelUsed(String modelUsed) { this.modelUsed = modelUsed; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
