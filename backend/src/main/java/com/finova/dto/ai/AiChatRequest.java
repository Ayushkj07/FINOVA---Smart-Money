package com.finova.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AiChatRequest {

    @NotBlank(message = "Message prompt cannot be empty")
    @Size(max = 4000, message = "Message cannot exceed 4000 characters")
    private String message;

    @Size(max = 4000, message = "Conversation context cannot exceed 4000 characters")
    private String conversationContext;

    private Long conversationId;

    @Size(max = 10, message = "Language code too long")
    private String language = "en";

    @Size(max = 20, message = "Difficulty level too long")
    private String difficultyLevel = "BEGINNER";

    @Size(max = 30, message = "Conversation type too long")
    private String conversationType = "FINANCIAL_ASSISTANT";

    public AiChatRequest() {}

    public AiChatRequest(String message, String conversationContext) {
        this.message = message;
        this.conversationContext = conversationContext;
    }

    public String getMessage() {
        return this.message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getConversationContext() {
        return this.conversationContext;
    }

    public void setConversationContext(String conversationContext) {
        this.conversationContext = conversationContext;
    }

    public Long getConversationId() {
        return conversationId;
    }

    public void setConversationId(Long conversationId) {
        this.conversationId = conversationId;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getDifficultyLevel() {
        return difficultyLevel;
    }

    public void setDifficultyLevel(String difficultyLevel) {
        this.difficultyLevel = difficultyLevel;
    }

    public String getConversationType() {
        return conversationType;
    }

    public void setConversationType(String conversationType) {
        this.conversationType = conversationType;
    }

    public static AiChatRequestBuilder builder() {
        return new AiChatRequestBuilder();
    }

    public static class AiChatRequestBuilder {
        private String message;
        private String conversationContext;
        private Long conversationId;
        private String language = "en";
        private String difficultyLevel = "BEGINNER";
        private String conversationType = "FINANCIAL_ASSISTANT";

        public AiChatRequestBuilder() {}

        public AiChatRequestBuilder message(String message) {
            this.message = message;
            return this;
        }

        public AiChatRequestBuilder conversationContext(String conversationContext) {
            this.conversationContext = conversationContext;
            return this;
        }

        public AiChatRequestBuilder conversationId(Long conversationId) {
            this.conversationId = conversationId;
            return this;
        }

        public AiChatRequestBuilder language(String language) {
            this.language = language;
            return this;
        }

        public AiChatRequestBuilder difficultyLevel(String difficultyLevel) {
            this.difficultyLevel = difficultyLevel;
            return this;
        }

        public AiChatRequestBuilder conversationType(String conversationType) {
            this.conversationType = conversationType;
            return this;
        }

        public AiChatRequest build() {
            AiChatRequest instance = new AiChatRequest();
            instance.setMessage(this.message);
            instance.setConversationContext(this.conversationContext);
            instance.setConversationId(this.conversationId);
            instance.setLanguage(this.language);
            instance.setDifficultyLevel(this.difficultyLevel);
            instance.setConversationType(this.conversationType);
            return instance;
        }
    }
}
