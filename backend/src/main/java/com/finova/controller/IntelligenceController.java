package com.finova.controller;

import com.finova.dto.intelligence.IntelligenceDtos.*;
import com.finova.security.UserPrincipal;
import com.finova.service.IntelligenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/intelligence")
@Tag(name = "Smart Financial Intelligence", description = "Personalised Financial Health Score, Smart Goal Planner & AI Financial Reports")
public class IntelligenceController {

    private final IntelligenceService intelligenceService;

    public IntelligenceController(IntelligenceService intelligenceService) {
        this.intelligenceService = intelligenceService;
    }

    @GetMapping("/health-score")
    @Operation(summary = "Get persisted personalised financial health score with category breakdown and methodology")
    public ResponseEntity<SmartHealthScoreResponse> getHealthScore(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(defaultValue = "false") boolean recalculate) {
        return ResponseEntity.ok(intelligenceService.getOrCalculateHealthScore(userPrincipal.getId(), recalculate));
    }

    @PostMapping("/health-score/recalculate")
    @Operation(summary = "Recalculate and record a fresh Financial Health Score snapshot")
    public ResponseEntity<SmartHealthScoreResponse> recalculateHealthScore(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(intelligenceService.getOrCalculateHealthScore(userPrincipal.getId(), true));
    }

    @GetMapping("/goals/plan")
    @Operation(summary = "Get Smart Financial Goal Planner with required monthly & daily savings")
    public ResponseEntity<SmartGoalPlanResponse> getGoalPlan(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(intelligenceService.getSmartGoalPlan(userPrincipal.getId()));
    }

    @PostMapping("/goals/reminders")
    @Operation(summary = "Generate goal deadline reminders in notification center")
    public ResponseEntity<Map<String, Object>> sendGoalReminders(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<String> messages = intelligenceService.triggerGoalReminders(userPrincipal.getId());
        return ResponseEntity.ok(Map.of("remindersSent", messages.size(), "details", messages));
    }

    @PostMapping("/reports/generate")
    @Operation(summary = "Generate and save a monthly or yearly AI Financial Report")
    public ResponseEntity<AiFinancialReportDto> generateReport(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(defaultValue = "MONTHLY") String period) {
        return ResponseEntity.ok(intelligenceService.generateAiReport(userPrincipal.getId(), period));
    }

    @GetMapping("/reports")
    @Operation(summary = "List user's generated AI financial reports")
    public ResponseEntity<List<AiFinancialReportDto>> listReports(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(intelligenceService.listGeneratedReports(userPrincipal.getId()));
    }

    @GetMapping("/reports/{reportId}/pdf")
    @Operation(summary = "Download generated AI Financial Report as PDF")
    public ResponseEntity<byte[]> downloadPdf(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long reportId) {
        byte[] pdf = intelligenceService.downloadGeneratedReportPdf(userPrincipal.getId(), reportId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=finova_ai_report_" + reportId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
