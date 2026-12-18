package com.finova.service;

import com.finova.dto.ai.AiChatRequest;
import com.finova.dto.ai.AiChatResponse;
import com.finova.dto.ai.AiConversationDetailDto;
import com.finova.dto.ai.AiConversationSummaryDto;

import java.util.List;

public interface FinancialAssistantService {

    AiChatResponse chat(Long userId, AiChatRequest request);

    List<AiConversationSummaryDto> listConversations(Long userId, String conversationType);

    AiConversationDetailDto getConversation(Long userId, Long conversationId);

    void deleteConversation(Long userId, Long conversationId);
}
