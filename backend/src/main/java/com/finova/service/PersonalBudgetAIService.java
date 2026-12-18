package com.finova.service;

import com.finova.dto.ai.BudgetAnalysisRequest;
import com.finova.dto.ai.BudgetAnalysisResponse;

import java.util.List;

public interface PersonalBudgetAIService {

    BudgetAnalysisResponse analyzeBudget(Long userId, BudgetAnalysisRequest request);

    BudgetAnalysisResponse generateRecommendations(Long userId, BudgetAnalysisRequest request);

    List<BudgetAnalysisResponse> getAnalysisHistory(Long userId);
}
