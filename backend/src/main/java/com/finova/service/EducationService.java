package com.finova.service;

import com.finova.dto.education.EducationDtos.*;

import java.util.List;
import java.util.Map;

public interface EducationService {

    AssistantMessageDto askLearningAssistant(Long userId, AssistantChatRequest request);
    List<AssistantMessageDto> getAssistantHistory(Long userId);
    void clearAssistantHistory(Long userId);

    List<LearningModuleDto> getLearningModules(Long userId);
    LearningModuleDto updateModuleProgress(Long userId, Long moduleId, int progressPct, boolean completed);
    byte[] exportModuleCertificatePdf(Long userId, Long moduleId);

    List<QuizSummaryDto> getQuizzes(boolean assessmentsOnly);
    QuizResultDto submitQuizAttempt(Long userId, Long quizId, Map<String, Integer> selections, boolean timedMode, int durationSeconds);
    List<QuizAttemptHistoryDto> getAttemptHistory(Long userId);

    List<RegulatoryResourceDto> getAwarenessResources(String category, String language);
}
