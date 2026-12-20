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

    public record LearningResourceDto(
            Long id,
            Long moduleId,
            String category,
            String categoryLabel,
            String learningPath,
            String resourceType,
            String title,
            String description,
            String providerName,
            String url,
            String resolvedUrl,
            String verificationStatus,
            Integer httpStatusCode,
            String statusNote,
            boolean isYoutube,
            String youtubeTitle,
            Instant lastCheckedAt,
            int displayOrder
    ) {}

    public record LinkVerificationHistoryDto(
            Long id,
            String checkedUrl,
            String resolvedUrl,
            String verificationStatus,
            Integer httpStatusCode,
            String titleDetected,
            String message,
            Instant checkedAt
    ) {}

    public record LearningResourceDetailDto(
            LearningResourceDto resource,
            List<LinkVerificationHistoryDto> verificationHistory
    ) {}

    public record LearningCategoryDto(
            String key,
            String label,
            long resourceCount
    ) {}

    public record LinkHealthSummaryDto(
            long totalResources,
            long workingCount,
            long brokenCount,
            long redirectedCount,
            long unverifiedCount,
            long unavailableCount,
            long rateLimitedCount,
            boolean verificationRunning,
            Instant lastVerificationDate,
            List<LearningResourceDto> resources
    ) {}

    public record VerifyLinksTriggerResponse(
            boolean started,
            boolean alreadyRunning,
            String message,
            LinkHealthSummaryDto summary
    ) {}

    public record ReplaceLearningUrlRequest(
            String url,
            String title,
            String providerName,
            String note
    ) {}

    public record UpdateLearningStatusRequest(
            String verificationStatus,
            String statusNote
    ) {}
}
