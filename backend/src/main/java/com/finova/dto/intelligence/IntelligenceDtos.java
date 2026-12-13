package com.finova.dto.intelligence;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public class IntelligenceDtos {

    public record OrderRequest(String symbol, String orderType, int quantity) {}

    public record HoldingDto(
            String symbol,
            String assetName,
            String assetType,
            int quantity,
            BigDecimal averageBuyPrice,
            BigDecimal currentPrice,
            BigDecimal marketValue,
            BigDecimal investedValue,
            BigDecimal unrealizedPnl,
            BigDecimal unrealizedPnlPct,
            String dataSource,
            boolean sampleData
    ) {}

    public record TransactionDto(
            Long id,
            String symbol,
            String assetName,
            String orderType,
            int quantity,
            BigDecimal price,
            BigDecimal totalValue,
            BigDecimal realizedPnl,
            String dataSource,
            Instant createdAt
    ) {}

    public record WatchlistDto(
            Long id,
            String symbol,
            String assetName,
            String assetType,
            BigDecimal currentPrice,
            BigDecimal changePct,
            boolean sampleData
    ) {}

    public record PerformancePointDto(String label, BigDecimal portfolioValue, BigDecimal benchmarkCapital) {}

    public record PortfolioResponse(
            BigDecimal cashBalance,
            BigDecimal initialCapital,
            BigDecimal holdingsValue,
            BigDecimal totalPortfolioValue,
            BigDecimal unrealizedPnl,
            BigDecimal realizedPnl,
            BigDecimal totalPnl,
            BigDecimal totalReturnPct,
            int resetCount,
            List<HoldingDto> holdings,
            List<TransactionDto> transactions,
            List<WatchlistDto> watchlist,
            List<PerformancePointDto> performanceSeries,
            String simulationDisclaimer
    ) {}

    public record LeaderboardEntryDto(
            int rank,
            String displayName,
            BigDecimal totalPortfolioValue,
            BigDecimal totalReturnPct,
            int tradeCount,
            boolean currentUser
    ) {}

    public record HealthCategoryScoreDto(
            String category,
            int score,
            int maxScore,
            String status,
            String explanation
    ) {}

    public record HealthHistoryPointDto(
            Long id,
            int overallScore,
            String grade,
            Instant calculatedAt
    ) {}

    public record SmartHealthScoreResponse(
            int overallScore,
            String grade,
            List<HealthCategoryScoreDto> categories,
            String methodology,
            List<String> recommendations,
            List<HealthHistoryPointDto> history,
            String disclaimer,
            Instant calculatedAt
    ) {}

    public record SmartGoalItemDto(
            Long id,
            String name,
            String category,
            BigDecimal targetAmount,
            BigDecimal currentAmount,
            BigDecimal remainingAmount,
            double completionPct,
            LocalDate targetDate,
            long daysRemaining,
            long monthsRemaining,
            BigDecimal requiredMonthlySavings,
            BigDecimal requiredDailySavings,
            String status,
            boolean urgentReminderRecommended
    ) {}

    public record SmartGoalPlanResponse(
            BigDecimal totalTargetAmount,
            BigDecimal totalSavedAmount,
            BigDecimal totalMonthlyRequired,
            int activeGoalCount,
            int completedGoalCount,
            List<SmartGoalItemDto> goals
    ) {}

    public record AiFinancialReportDto(
            Long id,
            String reportType,
            String periodLabel,
            BigDecimal totalIncome,
            BigDecimal totalExpenses,
            BigDecimal netSavings,
            BigDecimal savingsRate,
            BigDecimal budgetLimit,
            int healthScore,
            List<Map<String, Object>> categoryBreakdown,
            List<Map<String, Object>> goalsSnapshot,
            String aiObservations,
            String analysisMode,
            Instant generatedAt
    ) {}
}
