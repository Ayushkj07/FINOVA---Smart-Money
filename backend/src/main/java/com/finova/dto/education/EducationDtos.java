package com.finova.dto.education;

import java.time.Instant;
import java.util.List;

public class EducationDtos {

    public record AssistantChatRequest(
            String message,
            String difficultyLevel,
            String language
    ) {}

    public record AssistantMessageDto(
            Long id,
            String role,
            String content,
            String difficultyLevel,
            String language,
            List<String> followUpQuestions,
            String modelUsed,
            Instant createdAt
    ) {}

    public record LearningModuleDto(
            Long id,
            String slug,
            String category,
            String difficulty,
            String title,
            String titleHi,
            String titleMr,
            String summary,
            String contentEn,
            String contentHi,
            String contentMr,
            String videoUrl,
            String readingSourceName,
            String readingSourceUrl,
            int durationMinutes,
            int displayOrder,
            String userStatus,
            int progressPct,
            boolean quizPassed,
            String certificateCode,
            Long quizId
    ) {}

    public record UpdateProgressRequest(int progressPct, boolean completed) {}

    public record QuizQuestionDto(
            String id,
            String topic,
            String prompt,
            List<String> options,
            int correctIndex,
            String explanation
    ) {}

    public record QuizSummaryDto(
            Long id,
            Long moduleId,
            String title,
            String topic,
            String difficulty,
            boolean assessment,
            int timeLimitSeconds,
            List<QuizQuestionPublicDto> questions
    ) {}

    public record QuizQuestionPublicDto(
            String id,
            String topic,
            String prompt,
            List<String> options
    ) {}

    public record QuizSubmissionRequest(
            MapAnswers answers,
            boolean timedMode,
            int durationSeconds
    ) {
        public record MapAnswers(java.util.Map<String, Integer> selections) {}
    }

    public record QuestionFeedbackDto(
            String questionId,
            String topic,
            boolean correct,
            int selectedIndex,
            int correctIndex,
            String explanation
    ) {}

    public record QuizResultDto(
            Long attemptId,
            Long quizId,
            String quizTitle,
            int scorePct,
            int correctCount,
            int totalQuestions,
            boolean timedMode,
            int durationSeconds,
            List<String> weakTopics,
            List<LearningModuleDto> recommendedModules,
            List<QuestionFeedbackDto> feedback,
            Instant createdAt
    ) {}

    public record QuizAttemptHistoryDto(
            Long id,
            Long quizId,
            String quizTitle,
            String topic,
            String difficulty,
            int scorePct,
            int correctCount,
            int totalQuestions,
            boolean timedMode,
            int durationSeconds,
            List<String> weakTopics,
            Instant createdAt
    ) {}

    public record RegulatoryResourceDto(
            Long id,
            String category,
            String title,
            String summary,
            String officialSource,
            String officialUrl,
            String language,
            int displayOrder
    ) {}
}
