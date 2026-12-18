package com.finova.service.impl;

import com.finova.dto.ai.*;
import com.finova.service.AiService;
import com.finova.service.FinancialAssistantService;
import com.finova.service.PersonalBudgetAIService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
public class AiServiceImpl implements AiService {

    private final FinancialAssistantService financialAssistantService;
    private final PersonalBudgetAIService personalBudgetAIService;

    public AiServiceImpl(
            FinancialAssistantService financialAssistantService,
            PersonalBudgetAIService personalBudgetAIService
    ) {
        this.financialAssistantService = financialAssistantService;
        this.personalBudgetAIService = personalBudgetAIService;
    }

    @Override
    public AiChatResponse chat(Long userId, AiChatRequest request) {
        return financialAssistantService.chat(userId, request);
    }

    @Override
    public AiInsightsResponse getInsights(Long userId) {
        BudgetAnalysisRequest req = new BudgetAnalysisRequest();
        req.setLanguage("en");
        BudgetAnalysisResponse analysis = personalBudgetAIService.analyzeBudget(userId, req);

        FinancialContextSnapshotDto snap = analysis.getSnapshot();
        List<AiInsightsResponse.InsightCard> cards = new ArrayList<>();

        if (analysis.getOverspendingAlerts() != null) {
            for (String alert : analysis.getOverspendingAlerts()) {
                cards.add(AiInsightsResponse.InsightCard.builder()
                        .type("WARNING")
                        .title("Budget & Overspending Alert")
                        .description(alert)
                        .severity("WARNING")
                        .icon("warning")
                        .actionText("Review Smart Budgets")
                        .build());
            }
        }
        if (analysis.getFinancialHealthInsights() != null && !analysis.getFinancialHealthInsights().isBlank()) {
            cards.add(AiInsightsResponse.InsightCard.builder()
                    .type("BUDGET")
                    .title("Financial Health Assessment")
                    .description(analysis.getFinancialHealthInsights())
                    .severity("INFO")
                    .icon("health")
                    .actionText("View Financial Health")
                    .build());
        }
        if (analysis.getSpendingBehaviourAnalysis() != null && !analysis.getSpendingBehaviourAnalysis().isBlank()) {
            cards.add(AiInsightsResponse.InsightCard.builder()
                    .type("SAVING_TIP")
                    .title("Spending Behaviour Pattern")
                    .description(analysis.getSpendingBehaviourAnalysis())
                    .severity("SUCCESS")
                    .icon("trending")
                    .actionText("Open Expenses")
                    .build());
        }

        List<String> opportunities = new ArrayList<>();
        if (analysis.getSavingsRecommendations() != null) {
            opportunities.addAll(analysis.getSavingsRecommendations());
        }
        if (analysis.getSmartBudgetRecommendations() != null && opportunities.size() < 3) {
            opportunities.addAll(analysis.getSmartBudgetRecommendations());
        }

        BigDecimal predictedSpend = snap != null && snap.getMonthlyExpenses() != null
                ? snap.getMonthlyExpenses()
                : BigDecimal.ZERO;

        return AiInsightsResponse.builder()
                .monthlySummary(analysis.getExecutiveSummary())
                .insights(cards)
                .topSavingOpportunities(opportunities)
                .predictedNextMonthSpending(predictedSpend)
                .disclaimer(analysis.getDisclaimer())
                .build();
    }
}
