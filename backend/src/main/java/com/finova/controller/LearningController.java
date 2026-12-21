package com.finova.controller;

import com.finova.dto.education.EducationDtos.*;
import com.finova.service.LearningHubLinkService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/learning")
@Tag(name = "Learning Resources & Link Health", description = "14-category Learning Hub resources, 3 structured Learning Paths & Link Health Monitor")
@SecurityRequirement(name = "BearerAuth")
public class LearningController {

    private final LearningHubLinkService linkService;

    public LearningController(LearningHubLinkService linkService) {
        this.linkService = linkService;
    }

    @GetMapping("/resources")
    @Operation(summary = "List curated learning resources filtered by category, learning path, and verification status")
    public ResponseEntity<List<LearningResourceDto>> getResources(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String learningPath,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(linkService.listResources(category, learningPath, status));
    }

    @GetMapping("/categories")
    @Operation(summary = "List all 14 Learning Hub categories with resource counts")
    public ResponseEntity<List<LearningCategoryDto>> getCategories() {
        return ResponseEntity.ok(linkService.listCategories());
    }

    @GetMapping("/resources/{id}")
    @Operation(summary = "Get single learning resource and its verification check history")
    public ResponseEntity<LearningResourceDetailDto> getResource(@PathVariable Long id) {
        return ResponseEntity.ok(linkService.getResourceDetail(id));
    }

    @GetMapping("/link-health")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get Link Health Monitor dashboard summary and verification statuses (Admin only)")
    public ResponseEntity<LinkHealthSummaryDto> getLinkHealth() {
        return ResponseEntity.ok(linkService.getLinkHealthSummary());
    }

    @PostMapping("/verify-links")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Verify all Learning Hub external URLs (non-blocking async by default)")
    public ResponseEntity<VerifyLinksTriggerResponse> verifyAllLinks(
            @RequestParam(defaultValue = "false") boolean sync) {
        return ResponseEntity.ok(linkService.triggerVerifyAllLinks(sync));
    }

    @PostMapping("/resources/{id}/verify")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Verify a single learning resource link immediately")
    public ResponseEntity<LearningResourceDto> verifySingleResource(@PathVariable Long id) {
        return ResponseEntity.ok(linkService.verifySingleResource(id));
    }

    @PatchMapping("/resources/{id}/replace")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Replace a broken or outdated resource URL with a verified public URL")
    public ResponseEntity<LearningResourceDto> replaceResourceUrl(
            @PathVariable Long id,
            @RequestBody ReplaceLearningUrlRequest request) {
        return ResponseEntity.ok(linkService.replaceResourceUrl(id, request));
    }

    @PatchMapping("/resources/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Mark a learning resource as UNAVAILABLE or update verification status")
    public ResponseEntity<LearningResourceDto> updateResourceStatus(
            @PathVariable Long id,
            @RequestBody UpdateLearningStatusRequest request) {
        return ResponseEntity.ok(linkService.updateResourceStatus(id, request));
    }
}
