package com.finova.service;

import com.finova.dto.intelligence.IntelligenceDtos.*;

import java.util.List;

public interface IntelligenceService {
    SmartHealthScoreResponse getOrCalculateHealthScore(Long userId, boolean forceRecalculate);
    SmartGoalPlanResponse getSmartGoalPlan(Long userId);
    List<String> triggerGoalReminders(Long userId);
    AiFinancialReportDto generateAiReport(Long userId, String period);
    List<AiFinancialReportDto> listGeneratedReports(Long userId);
    byte[] downloadGeneratedReportPdf(Long userId, Long reportId);
}
