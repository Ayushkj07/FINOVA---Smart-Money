package com.finova.controller;

import com.finova.dto.protection.ProtectionDtos.UserReportResponse;
import com.finova.entity.*;
import com.finova.entity.enums.NotificationType;
import com.finova.exception.BadRequestException;
import com.finova.exception.ResourceNotFoundException;
import com.finova.repository.*;
import com.finova.security.UserPrincipal;
import com.finova.service.NotificationService;
import com.finova.service.impl.UserReportServiceImpl;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/admin/v2")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Portal v2", description = "Manage learning modules, quizzes, scam reports, AI feedback, notifications & awareness resources")
@SecurityRequirement(name = "BearerAuth")
public class AdminFinova2Controller {

    private final UserRepository userRepository;
    private final ScamAnalysisRepository scamAnalysisRepository;
    private final MisinformationCheckRepository misinformationCheckRepository;
    private final UserReportRepository userReportRepository;
    private final LearningModuleRepository learningModuleRepository;
    private final QuizRepository quizRepository;
    private final VirtualPortfolioRepository virtualPortfolioRepository;
    private final RegulatoryResourceRepository regulatoryResourceRepository;
    private final AiAssessmentAuditRepository aiAuditRepository;
    private final AuditLogRepository auditLogRepository;
    private final NotificationService notificationService;

    public AdminFinova2Controller(
            UserRepository userRepository,
            ScamAnalysisRepository scamAnalysisRepository,
            MisinformationCheckRepository misinformationCheckRepository,
            UserReportRepository userReportRepository,
            LearningModuleRepository learningModuleRepository,
            QuizRepository quizRepository,
            VirtualPortfolioRepository virtualPortfolioRepository,
            RegulatoryResourceRepository regulatoryResourceRepository,
            AiAssessmentAuditRepository aiAuditRepository,
            AuditLogRepository auditLogRepository,
            NotificationService notificationService) {
        this.userRepository = userRepository;
        this.scamAnalysisRepository = scamAnalysisRepository;
        this.misinformationCheckRepository = misinformationCheckRepository;
        this.userReportRepository = userReportRepository;
        this.learningModuleRepository = learningModuleRepository;
        this.quizRepository = quizRepository;
        this.virtualPortfolioRepository = virtualPortfolioRepository;
        this.regulatoryResourceRepository = regulatoryResourceRepository;
        this.aiAuditRepository = aiAuditRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationService = notificationService;
    }

    @GetMapping("/analytics")
    @Operation(summary = "Get FINOVA 2.0 platform intelligence & safety analytics")
    public ResponseEntity<Map<String, Object>> getAnalytics() {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalUsers", userRepository.count());
        stats.put("totalScamAnalyses", scamAnalysisRepository.count());
        stats.put("totalMisinformationChecks", misinformationCheckRepository.count());
        stats.put("flaggedMisinformationCount", misinformationCheckRepository.findByUserFlaggedIncorrectTrueOrderByUpdatedAtDesc().size());
        stats.put("totalUserReports", userReportRepository.count());
        stats.put("pendingUserReports", userReportRepository.countByStatus("SUBMITTED"));
        stats.put("learningModulesCount", learningModuleRepository.count());
        stats.put("quizzesCount", quizRepository.count());
        stats.put("virtualPortfoliosCount", virtualPortfolioRepository.count());
        stats.put("aiAuditsCount", aiAuditRepository.count());
        stats.put("recentAiAudits", aiAuditRepository.findTop50ByOrderByCreatedAtDesc());
        return ResponseEntity.ok(stats);
    }

    // --- Learning Modules ---
    @GetMapping("/modules")
    public ResponseEntity<List<LearningModule>> listModules() {
        return ResponseEntity.ok(learningModuleRepository.findAllByOrderByDisplayOrderAsc());
    }

    @PostMapping("/modules")
    @Transactional
    public ResponseEntity<LearningModule> createModule(
            @AuthenticationPrincipal UserPrincipal admin,
            @RequestBody LearningModule payload) {
        if (payload.getTitle() == null || payload.getTitle().isBlank() || payload.getContentEn() == null || payload.getContentEn().isBlank()) {
            throw new BadRequestException("Module title and English content are required.");
        }
        if (payload.getSlug() == null || payload.getSlug().isBlank()) {
            payload.setSlug(payload.getTitle().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-") + "-" + System.currentTimeMillis());
        }
        if (payload.getSummary() == null || payload.getSummary().isBlank()) {
            payload.setSummary(payload.getTitle());
        }
        LearningModule saved = learningModuleRepository.save(payload);
        logAdminAction(admin, "CREATE_LEARNING_MODULE", "LEARNING_MODULE", saved.getId(), "Created module: " + saved.getTitle());
        return new ResponseEntity<>(saved, HttpStatus.CREATED);
    }

    @DeleteMapping("/modules/{id}")
    @Transactional
    public ResponseEntity<Map<String, String>> deleteModule(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id) {
        LearningModule m = learningModuleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Module not found"));
        learningModuleRepository.delete(m);
        logAdminAction(admin, "DELETE_LEARNING_MODULE", "LEARNING_MODULE", id, "Deleted module: " + m.getTitle());
        return ResponseEntity.ok(Map.of("message", "Learning module deleted."));
    }

    // --- Quizzes ---
    @GetMapping("/quizzes")
    public ResponseEntity<List<Quiz>> listQuizzes() {
        return ResponseEntity.ok(quizRepository.findAll());
    }

    @PostMapping("/quizzes")
    @Transactional
    public ResponseEntity<Quiz> createQuiz(
            @AuthenticationPrincipal UserPrincipal admin,
            @RequestBody Quiz payload) {
        if (payload.getTitle() == null || payload.getTitle().isBlank() || payload.getQuestionsJson() == null || payload.getQuestionsJson().isBlank()) {
            throw new BadRequestException("Quiz title and questions JSON are required.");
        }
        Quiz saved = quizRepository.save(payload);
        logAdminAction(admin, "CREATE_QUIZ", "QUIZ", saved.getId(), "Created quiz: " + saved.getTitle());
        return new ResponseEntity<>(saved, HttpStatus.CREATED);
    }

    @DeleteMapping("/quizzes/{id}")
    @Transactional
    public ResponseEntity<Map<String, String>> deleteQuiz(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id) {
        Quiz q = quizRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Quiz not found"));
        quizRepository.delete(q);
        logAdminAction(admin, "DELETE_QUIZ", "QUIZ", id, "Deleted quiz: " + q.getTitle());
        return ResponseEntity.ok(Map.of("message", "Quiz deleted."));
    }

    // --- Reported Scams & AI Analysis Feedback ---
    @GetMapping("/reports")
    public ResponseEntity<List<UserReportResponse>> listReports() {
        return ResponseEntity.ok(userReportRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(UserReportServiceImpl::mapToResponse)
                .toList());
    }

    @PatchMapping("/reports/{id}")
    @Transactional
    public ResponseEntity<UserReportResponse> updateReportStatus(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        UserReport report = userReportRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User report not found."));
        String status = body.getOrDefault("status", "UNDER_REVIEW").toUpperCase(Locale.ROOT);
        if (!Set.of("SUBMITTED", "UNDER_REVIEW", "RESOLVED", "DISMISSED").contains(status)) {
            throw new BadRequestException("Invalid status value.");
        }
        report.setStatus(status);
        report.setAdminNotes(body.get("adminNotes"));
        report.setReviewedBy(admin.getId());
        report.setReviewedAt(Instant.now());
        UserReport saved = userReportRepository.save(report);

        logAdminAction(admin, "REVIEW_USER_REPORT", "USER_REPORT", id, "Updated report status to " + status);
        notificationService.createNotification(
                report.getUser().getId(),
                "Report Status Updated: " + status,
                "Your report '" + report.getTitle() + "' was reviewed by FINOVA Admin (" + status + ").",
                NotificationType.AWARENESS_ALERT,
                "/investor-protection/report"
        );
        return ResponseEntity.ok(UserReportServiceImpl.mapToResponse(saved));
    }

    @GetMapping("/ai-feedback")
    public ResponseEntity<List<MisinformationCheck>> listFlaggedAiFeedback() {
        return ResponseEntity.ok(misinformationCheckRepository.findByUserFlaggedIncorrectTrueOrderByUpdatedAtDesc());
    }

    // --- Regulatory Resources ---
    @GetMapping("/resources")
    public ResponseEntity<List<RegulatoryResource>> listResources() {
        return ResponseEntity.ok(regulatoryResourceRepository.findByIsActiveTrueOrderByDisplayOrderAsc());
    }

    @PostMapping("/resources")
    @Transactional
    public ResponseEntity<RegulatoryResource> createResource(
            @AuthenticationPrincipal UserPrincipal admin,
            @RequestBody RegulatoryResource payload) {
        if (payload.getTitle() == null || payload.getTitle().isBlank() || payload.getOfficialUrl() == null || payload.getOfficialUrl().isBlank()) {
            throw new BadRequestException("Resource title and officialUrl are required.");
        }
        RegulatoryResource saved = regulatoryResourceRepository.save(payload);
        logAdminAction(admin, "CREATE_REGULATORY_RESOURCE", "REGULATORY_RESOURCE", saved.getId(), saved.getTitle());
        return new ResponseEntity<>(saved, HttpStatus.CREATED);
    }

    @DeleteMapping("/resources/{id}")
    @Transactional
    public ResponseEntity<Map<String, String>> deleteResource(
            @AuthenticationPrincipal UserPrincipal admin,
            @PathVariable Long id) {
        RegulatoryResource r = regulatoryResourceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));
        regulatoryResourceRepository.delete(r);
        logAdminAction(admin, "DELETE_REGULATORY_RESOURCE", "REGULATORY_RESOURCE", id, r.getTitle());
        return ResponseEntity.ok(Map.of("message", "Regulatory resource removed."));
    }

    // --- Broadcast Investor Awareness / Fraud Notification ---
    @PostMapping("/notifications/broadcast")
    @Transactional
    public ResponseEntity<Map<String, Object>> broadcastNotification(
            @AuthenticationPrincipal UserPrincipal admin,
            @RequestBody Map<String, String> payload) {
        String title = payload.get("title");
        String message = payload.get("message");
        String actionUrl = payload.getOrDefault("actionUrl", "/investor-awareness");
        NotificationType type = NotificationType.AWARENESS_ALERT;
        try {
            if (payload.containsKey("type")) {
                type = NotificationType.valueOf(payload.get("type").toUpperCase(Locale.ROOT));
            }
        } catch (IllegalArgumentException ignored) {}

        if (title == null || title.isBlank() || message == null || message.isBlank()) {
            throw new BadRequestException("Notification title and message are required.");
        }

        List<User> activeUsers = userRepository.findAll().stream()
                .filter(u -> Boolean.TRUE.equals(u.getIsActive()))
                .toList();
        for (User u : activeUsers) {
            notificationService.createNotification(u.getId(), title.trim(), message.trim(), type, actionUrl);
        }
        logAdminAction(admin, "BROADCAST_NOTIFICATION", "NOTIFICATION", null, "Sent to " + activeUsers.size() + " users: " + title);
        return ResponseEntity.ok(Map.of("sentCount", activeUsers.size(), "message", "Broadcast sent to active users."));
    }

    private void logAdminAction(UserPrincipal admin, String action, String entityName, Long entityId, String details) {
        auditLogRepository.save(AuditLog.builder()
                .userId(admin != null ? admin.getId() : null)
                .action(action)
                .entityName(entityName)
                .entityId(entityId)
                .details(details)
                .build());
    }
}
