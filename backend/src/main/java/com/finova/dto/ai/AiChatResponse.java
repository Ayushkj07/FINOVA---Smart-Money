package com.finova.dto.ai;

import java.time.Instant;
import java.util.List;

public class AiChatResponse {

    private Long conversationId;
    private String conversationTitle;
    private String conversationType;
    private String language;
    private Long messageId;
    private String response;
    private List<String> suggestions;
    private String modelUsed;
    private Instant timestamp = Instant.now();
    private String disclaimer;

    public AiChatResponse() {}

    public AiChatResponse(String response, List<String> suggestions, String modelUsed, Instant timestamp, String disclaimer) {
        this.response = response;
        this.suggestions = suggestions;
        this.modelUsed = modelUsed;
        this.timestamp = timestamp;
        this.disclaimer = disclaimer;
    }

    public Long getConversationId() { return conversationId; }
    public void setConversationId(Long conversationId) { this.conversationId = conversationId; }
    public String getConversationTitle() { return conversationTitle; }
    public void setConversationTitle(String conversationTitle) { this.conversationTitle = conversationTitle; }
    public String getConversationType() { return conversationType; }
    public void setConversationType(String conversationType) { this.conversationType = conversationType; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public Long getMessageId() { return messageId; }
    public void setMessageId(Long messageId) { this.messageId = messageId; }
    public String getResponse() { return this.response; }
    public void setResponse(String response) { this.response = response; }
    public List<String> getSuggestions() { return this.suggestions; }
    public void setSuggestions(List<String> suggestions) { this.suggestions = suggestions; }
    public String getModelUsed() { return this.modelUsed; }
    public void setModelUsed(String modelUsed) { this.modelUsed = modelUsed; }
    public Instant getTimestamp() { return this.timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
    public String getDisclaimer() { return this.disclaimer; }
    public void setDisclaimer(String disclaimer) { this.disclaimer = disclaimer; }

    public static AiChatResponseBuilder builder() {
        return new AiChatResponseBuilder();
    }

    public static class AiChatResponseBuilder {
        private Long conversationId;
        private String conversationTitle;
        private String conversationType;
        private String language;
        private Long messageId;
        private String response;
        private List<String> suggestions;
        private String modelUsed;
        private Instant timestamp = Instant.now();
        private String disclaimer;

        public AiChatResponseBuilder() {}

        public AiChatResponseBuilder conversationId(Long conversationId) {
            this.conversationId = conversationId;
            return this;
        }

        public AiChatResponseBuilder conversationTitle(String conversationTitle) {
            this.conversationTitle = conversationTitle;
            return this;
        }

        public AiChatResponseBuilder conversationType(String conversationType) {
            this.conversationType = conversationType;
            return this;
        }

        public AiChatResponseBuilder language(String language) {
            this.language = language;
            return this;
        }

        public AiChatResponseBuilder messageId(Long messageId) {
            this.messageId = messageId;
            return this;
        }

        public AiChatResponseBuilder response(String response) {
            this.response = response;
            return this;
        }

        public AiChatResponseBuilder suggestions(List<String> suggestions) {
            this.suggestions = suggestions;
            return this;
        }

        public AiChatResponseBuilder modelUsed(String modelUsed) {
            this.modelUsed = modelUsed;
            return this;
        }

        public AiChatResponseBuilder timestamp(Instant timestamp) {
            this.timestamp = timestamp;
            return this;
        }

        public AiChatResponseBuilder disclaimer(String disclaimer) {
            this.disclaimer = disclaimer;
            return this;
        }

        public AiChatResponse build() {
            AiChatResponse instance = new AiChatResponse();
            instance.setConversationId(this.conversationId);
            instance.setConversationTitle(this.conversationTitle);
            instance.setConversationType(this.conversationType);
            instance.setLanguage(this.language);
            instance.setMessageId(this.messageId);
            instance.setResponse(this.response);
            instance.setSuggestions(this.suggestions);
            instance.setModelUsed(this.modelUsed);
            instance.setTimestamp(this.timestamp != null ? this.timestamp : Instant.now());
            instance.setDisclaimer(this.disclaimer);
            return instance;
        }
    }
}
