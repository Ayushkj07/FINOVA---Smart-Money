package com.finova.controller;

import com.finova.dto.education.EducationDtos.*;
import com.finova.security.UserPrincipal;
import com.finova.service.EducationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/education")
@Tag(name = "Financial Education", description = "AI Learning Assistant, Learning Hub, Knowledge Assessments & SEBI Awareness Centre")
public class EducationController {

    private final EducationService educationService;

    public EducationController(EducationService educationService) {
        this.educationService = educationService;
    }

    // Feature 5: AI Financial Learning Assistant
    @PostMapping("/assistant/chat")
    @Operation(summary = "Ask the multilingual AI Financial Learning Assistant")
    public ResponseEntity<AssistantMessageDto> askAssistant(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody AssistantChatRequest request) {
        return ResponseEntity.ok(educationService.askLearningAssistant(userPrincipal.getId(), request));
    }

    @GetMapping("/assistant/history")
    @Operation(summary = "Get persisted learning assistant conversation history")
    public ResponseEntity<List<AssistantMessageDto>> getAssistantHistory(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(educationService.getAssistantHistory(userPrincipal.getId()));
    }

    @DeleteMapping("/assistant/history")
    @Operation(summary = "Clear learning assistant history")
    public ResponseEntity<Map<String, String>> clearAssistantHistory(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        educationService.clearAssistantHistory(userPrincipal.getId());
        return ResponseEntity.ok(Map.of("message", "Learning assistant history cleared."));
    }

    // Feature 6: Interactive Learning Hub
    @GetMapping("/hub/modules")
    @Operation(summary = "List curated financial learning modules with user progress")
    public ResponseEntity<List<LearningModuleDto>> getModules(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(educationService.getLearningModules(userPrincipal.getId()));
    }

    @PostMapping("/hub/modules/{moduleId}/progress")
    @Operation(summary = "Update module completion progress and issue certificate code")
    public ResponseEntity<LearningModuleDto> updateProgress(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long moduleId,
            @RequestBody UpdateProgressRequest request) {
        return ResponseEntity.ok(educationService.updateModuleProgress(
                userPrincipal.getId(), moduleId, request.progressPct(), request.completed()));
    }

    @GetMapping("/hub/modules/{moduleId}/certificate")
    @Operation(summary = "Download PDF completion certificate for a completed learning module")
    public ResponseEntity<byte[]> downloadCertificate(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long moduleId) {
        byte[] pdf = educationService.exportModuleCertificatePdf(userPrincipal.getId(), moduleId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=finova_certificate_" + moduleId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    // Features 6 & 11: Quizzes & Investment Knowledge Assessments
    @GetMapping("/quizzes")
    @Operation(summary = "List quizzes and knowledge assessments")
    public ResponseEntity<List<QuizSummaryDto>> getQuizzes(@RequestParam(defaultValue = "false") boolean assessmentsOnly) {
        return ResponseEntity.ok(educationService.getQuizzes(assessmentsOnly));
    }

    @PostMapping("/quizzes/{quizId}/submit")
    @Operation(summary = "Submit quiz or assessment answers for grading and weak-topic diagnostics")
    public ResponseEntity<QuizResultDto> submitQuiz(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long quizId,
            @RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        Map<String, Integer> selections = (Map<String, Integer>) body.getOrDefault("selections", Map.of());
        boolean timedMode = Boolean.TRUE.equals(body.get("timedMode"));
        int durationSeconds = body.get("durationSeconds") instanceof Number n ? n.intValue() : 0;
        return ResponseEntity.ok(educationService.submitQuizAttempt(
                userPrincipal.getId(), quizId, selections, timedMode, durationSeconds));
    }

    @GetMapping("/quizzes/history")
    @Operation(summary = "Get user's quiz and assessment attempt history")
    public ResponseEntity<List<QuizAttemptHistoryDto>> getAttemptHistory(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(educationService.getAttemptHistory(userPrincipal.getId()));
    }

    // Feature 8: SEBI Investor Awareness Centre
    @GetMapping("/awareness")
    @Operation(summary = "Get verified SEBI and RBI investor awareness resources")
    public ResponseEntity<List<RegulatoryResourceDto>> getAwareness(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String language) {
        return ResponseEntity.ok(educationService.getAwarenessResources(category, language));
    }
}
