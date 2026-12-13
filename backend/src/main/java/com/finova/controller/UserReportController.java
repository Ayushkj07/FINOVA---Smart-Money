package com.finova.controller;

import com.finova.dto.protection.ProtectionDtos.UserReportRequest;
import com.finova.dto.protection.ProtectionDtos.UserReportResponse;
import com.finova.security.UserPrincipal;
import com.finova.service.UserReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/user-reports")
@Tag(name = "Scam & Feedback Reporting", description = "Submit and track suspicious scheme reports, AI feedback, and fact-check disputes")
public class UserReportController {

    private final UserReportService userReportService;

    public UserReportController(UserReportService userReportService) {
        this.userReportService = userReportService;
    }

    @PostMapping
    @Operation(summary = "Submit a scam scheme report, AI feedback, or misinformation dispute")
    public ResponseEntity<UserReportResponse> submit(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody UserReportRequest request) {
        return new ResponseEntity<>(userReportService.submitReport(userPrincipal.getId(), request), HttpStatus.CREATED);
    }

    @GetMapping
    @Operation(summary = "List user's submitted reports and current status")
    public ResponseEntity<List<UserReportResponse>> list(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(userReportService.getMyReports(userPrincipal.getId()));
    }
}
