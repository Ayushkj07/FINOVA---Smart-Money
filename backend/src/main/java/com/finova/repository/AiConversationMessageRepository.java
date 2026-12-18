package com.finova.repository;

import com.finova.entity.AiConversationMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiConversationMessageRepository extends JpaRepository<AiConversationMessage, Long> {
    List<AiConversationMessage> findByConversationIdOrderByCreatedAtAscIdAsc(Long conversationId);
    long countByConversationId(Long conversationId);
    void deleteByConversationId(Long conversationId);
}
