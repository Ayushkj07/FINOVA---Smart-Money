package com.finova.controller;

import com.finova.dto.ai.*;
import com.finova.security.UserPrincipal;
import com.finova.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@Tag(name = "FINOVA AI", description = "Real Google Gemini AI Financial Assistant and Personal Budget AI")
public class AiController {

    private final AiService aiService;
    private final FinancialAssistantService financialAssistantService;
    private final PersonalBudgetAIService personalBudgetAIService;
    private final FinancialContextService financialContextService;
    private final GeminiService geminiService;

    public AiController(
            AiService aiService,
            FinancialAssistantService financialAssistantService,
            PersonalBudgetAIService personalBudgetAIService,
            FinancialContextService financialContextService,
            GeminiService geminiService
    ) {
        this.aiService = aiService;
        this.financialAssistantService = financialAssistantService;
        this.personalBudgetAIService = personalBudgetAIService;
        this.financialContextService = financialContextService;
        this.geminiService = geminiService;
    }

    @GetMapping("/status")
    @Operation(summary = "Check Google Gemini integration readiness and remaining hourly quota")
    public ResponseEntity<AiStatusResponse> getStatus(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(geminiService.getStatus(userPrincipal.getId()));
    }

    @PostMapping("/chat")
    @Operation(summary = "Send a message to FINOVA AI powered by Google Gemini with persistent conversation history")
    public ResponseEntity<AiChatResponse> chat(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody AiChatRequest request) {
        return ResponseEntity.ok(financialAssistantService.chat(userPrincipal.getId(), request));
    }

    @GetMapping("/conversations")
    @Operation(summary = "List saved AI conversations belonging to the authenticated user")
    public ResponseEntity<List<AiConversationSummaryDto>> listConversations(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(value = "type", required = false) String type) {
        return ResponseEntity.ok(financialAssistantService.listConversations(userPrincipal.getId(), type));
    }

    @GetMapping("/conversations/{id}")
    @Operation(summary = "Fetch messages for an owned AI conversation")
    public ResponseEntity<AiConversationDetailDto> getConversation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        return ResponseEntity.ok(financialAssistantService.getConversation(userPrincipal.getId(), id));
    }

    @DeleteMapping("/conversations/{id}")
    @Operation(summary = "Delete an owned AI conversation and its messages")
    public ResponseEntity<Map<String, Object>> deleteConversation(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        financialAssistantService.deleteConversation(userPrincipal.getId(), id);
        return ResponseEntity.ok(Map.of("deleted", true, "conversationId", id));
    }

    @GetMapping("/budget/context")
    @Operation(summary = "Retrieve verified MySQL financial context snapshot for Personal Budget AI")
    public ResponseEntity<FinancialContextSnapshotDto> getBudgetContext(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(value = "month", required = false) Integer month,
            @RequestParam(value = "year", required = false) Integer year) {
        return ResponseEntity.ok(financialContextService.buildFinancialContext(userPrincipal.getId(), month, year));
    }

    @PostMapping("/budget/analyze")
    @Operation(summary = "Run real Google Gemini Personal Budget AI analysis over authenticated MySQL financial data")
    public ResponseEntity<BudgetAnalysisResponse> analyzeBudget(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody(required = false) BudgetAnalysisRequest request) {
        return ResponseEntity.ok(personalBudgetAIService.analyzeBudget(userPrincipal.getId(), request));
    }

    @PostMapping("/budget/recommendations")
    @Operation(summary = "Generate real Google Gemini smart budget and savings recommendations from MySQL financial data")
    public ResponseEntity<BudgetAnalysisResponse> generateRecommendations(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody(required = false) BudgetAnalysisRequest request) {
        return ResponseEntity.ok(personalBudgetAIService.generateRecommendations(userPrincipal.getId(), request));
    }

    @GetMapping("/budget/history")
    @Operation(summary = "Retrieve saved Personal Budget AI analyses for the authenticated user")
    public ResponseEntity<List<BudgetAnalysisResponse>> getBudgetHistory(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(personalBudgetAIService.getAnalysisHistory(userPrincipal.getId()));
    }

    @GetMapping("/insights")
    @Operation(summary = "Get AI financial insights backed by verified MySQL records and Google Gemini")
    public ResponseEntity<AiInsightsResponse> getInsights(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(aiService.getInsights(userPrincipal.getId()));
    }
}
