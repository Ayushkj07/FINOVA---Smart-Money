package com.finova.repository;

import com.finova.entity.AiChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AiChatMessageRepository extends JpaRepository<AiChatMessage, Long> {
    List<AiChatMessage> findByUserIdAndSessionTypeOrderByCreatedAtAsc(Long userId, String sessionType);
    List<AiChatMessage> findTop30ByUserIdOrderByCreatedAtDesc(Long userId);
    void deleteByUserIdAndSessionType(Long userId, String sessionType);
}
