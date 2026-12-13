package com.finova.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.dto.intelligence.IntelligenceDtos.*;
import com.finova.entity.*;
import com.finova.entity.enums.NotificationType;
import com.finova.exception.BadRequestException;
import com.finova.exception.ResourceNotFoundException;
import com.finova.repository.*;
import com.finova.service.AiGatewayService;
import com.finova.service.IntelligenceService;
import com.finova.service.NotificationService;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.List;

@Service
public class IntelligenceServiceImpl implements IntelligenceService {

    private static final String HEALTH_DISCLAIMER =
            "This Financial Health Score is an educational personal money-management metric and is not a formal credit bureau score or regulated advisory rating.";

    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;
    private final BudgetRepository budgetRepository;
    private final SavingsGoalRepository savingsGoalRepository;
    private final FinancialHealthScoreRecordRepository healthScoreRepository;
    private final FinancialReportRepository financialReportRepository;
    private final UserPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;
    private final AiGatewayService aiGatewayService;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public IntelligenceServiceImpl(
            IncomeRepository incomeRepository,
            ExpenseRepository expenseRepository,
            BudgetRepository budgetRepository,
            SavingsGoalRepository savingsGoalRepository,
            FinancialHealthScoreRecordRepository healthScoreRepository,
            FinancialReportRepository financialReportRepository,
            UserPreferenceRepository preferenceRepository,
            UserRepository userRepository,
            AiGatewayService aiGatewayService,
            NotificationService notificationService) {
        this.incomeRepository = incomeRepository;
        this.expenseRepository = expenseRepository;
        this.budgetRepository = budgetRepository;
        this.savingsGoalRepository = savingsGoalRepository;
        this.healthScoreRepository = healthScoreRepository;
        this.financialReportRepository = financialReportRepository;
        this.preferenceRepository = preferenceRepository;
        this.userRepository = userRepository;
        this.aiGatewayService = aiGatewayService;
        this.notificationService = notificationService;
    }

    // -------------------------------------------------------------------------
    // Feature 9: Personalised Financial Health Score
    // -------------------------------------------------------------------------

    @Override
    @Transactional
    public SmartHealthScoreResponse getOrCalculateHealthScore(Long userId, boolean forceRecalculate) {
        User user = getUser(userId);
        List<FinancialHealthScoreRecord> history = healthScoreRepository.findTop12ByUserIdOrderByCalculatedAtDesc(userId);
        if (!forceRecalculate && !history.isEmpty()) {
            return buildHealthResponse(history.get(0), history);
        }

        LocalDate today = LocalDate.now();
        LocalDate startOfMonth = today.withDayOfMonth(1);
        LocalDate endOfMonth = today.withDayOfMonth(today.lengthOfMonth());

        BigDecimal income = nonNull(incomeRepository.sumAmountByUserIdAndDateBetween(userId, startOfMonth, endOfMonth));
        BigDecimal expense = nonNull(expenseRepository.sumAmountByUserIdAndDateBetween(userId, startOfMonth, endOfMonth));
        BigDecimal totalSavings = nonNull(savingsGoalRepository.sumTotalSavingsByUserId(userId));
        Optional<Budget> budgetOpt = budgetRepository.findByUserIdAndMonthAndYear(userId, today.getMonthValue(), today.getYear());
        List<SavingsGoal> goals = savingsGoalRepository.findByUserIdOrderByTargetDateAsc(userId);

        // 1. Savings Behaviour (0-20)
        int savingsScore = 8;
        if (income.compareTo(BigDecimal.ZERO) > 0) {
            double rate = income.subtract(expense).max(BigDecimal.ZERO)
                    .divide(income, 4, RoundingMode.HALF_UP).doubleValue();
            if (rate >= 0.30) savingsScore = 20;
            else if (rate >= 0.20) savingsScore = 17;
            else if (rate >= 0.10) savingsScore = 13;
            else if (rate > 0) savingsScore = 9;
            else savingsScore = 4;
        }

        // 2. Expense Management (0-20)
        int expenseScore = 12;
        if (income.compareTo(BigDecimal.ZERO) > 0) {
            double expRatio = expense.divide(income, 4, RoundingMode.HALF_UP).doubleValue();
            if (expRatio <= 0.65) expenseScore = 20;
            else if (expRatio <= 0.80) expenseScore = 16;
            else if (expRatio <= 0.95) expenseScore = 11;
            else expenseScore = 5;
        } else if (expense.compareTo(BigDecimal.ZERO) == 0) {
            expenseScore = 10;
        }

        // 3. Budget Discipline (0-20)
        int budgetScore = 10;
        if (budgetOpt.isPresent() && budgetOpt.get().getTotalBudgetLimit().compareTo(BigDecimal.ZERO) > 0) {
            double util = expense.divide(budgetOpt.get().getTotalBudgetLimit(), 4, RoundingMode.HALF_UP).doubleValue();
            if (util <= 0.75) budgetScore = 20;
            else if (util <= 0.90) budgetScore = 17;
            else if (util <= 1.00) budgetScore = 13;
            else budgetScore = 5;
        }

        // 4. Financial Goals Progress (0-20)
        int goalsScore = 8;
        if (!goals.isEmpty()) {
            double avgRatio = goals.stream().mapToDouble(g -> {
                if (g.getTargetAmount() == null || g.getTargetAmount().compareTo(BigDecimal.ZERO) <= 0) return 0.0;
                return Math.min(1.0, nonNull(g.getCurrentAmount()).divide(g.getTargetAmount(), 4, RoundingMode.HALF_UP).doubleValue());
            }).average().orElse(0.0);
            goalsScore = Math.max(6, Math.min(20, (int) Math.round(6 + avgRatio * 14)));
        }

        // 5. Emergency Savings Progress (0-20): benchmark = 3x monthly expenses (or ₹15,000 minimum baseline)
        BigDecimal emergencyTarget = expense.multiply(BigDecimal.valueOf(3)).max(BigDecimal.valueOf(15000));
        double emRatio = emergencyTarget.compareTo(BigDecimal.ZERO) > 0
                ? totalSavings.divide(emergencyTarget, 4, RoundingMode.HALF_UP).doubleValue()
                : 0.0;
        int emergencyScore = Math.max(4, Math.min(20, (int) Math.round(4 + Math.min(1.0, emRatio) * 16)));

        int overall = Math.max(0, Math.min(100, savingsScore + expenseScore + budgetScore + goalsScore + emergencyScore));
        String grade = overall >= 85 ? "Excellent" : (overall >= 70 ? "Good" : (overall >= 50 ? "Fair" : "Needs Attention"));

        String methodology = "Your score (0–100) sums five equal 20-point pillars calculated from live records: "
                + "(1) Savings Rate vs monthly income, (2) Expense-to-Income ratio, (3) Budget utilization discipline, "
                + "(4) Average completion across active savings goals, and (5) Emergency reserve progress against 3x monthly expenses (min ₹15,000 baseline).";

        List<String> recommendations = new ArrayList<>();
        if (savingsScore < 16) recommendations.add("Target saving at least 20% of monthly income before discretionary expenses.");
        if (expenseScore < 16) recommendations.add("Keep recurring monthly expenses below 75% of monthly income to preserve positive surplus.");
        if (budgetScore < 16) recommendations.add("Set or tighten your monthly category budget limit and review top outflow categories weekly.");
        if (goalsScore < 16) recommendations.add("Automate small weekly contributions toward your nearest target-date savings goal.");
        if (emergencyScore < 16) recommendations.add("Build your emergency reserve toward ₹" + emergencyTarget.setScale(0, RoundingMode.HALF_UP) + " (3 months core buffer) before high-risk investments.");
        if (recommendations.isEmpty()) {
            recommendations.add("Maintain your strong savings rate and periodically rebalance surplus toward diversified long-term goals.");
        }

        FinancialHealthScoreRecord record = new FinancialHealthScoreRecord();
        record.setUser(user);
        record.setOverallScore(overall);
        record.setGrade(grade);
        record.setSavingsScore(savingsScore);
        record.setExpenseScore(expenseScore);
        record.setBudgetScore(budgetScore);
        record.setGoalsScore(goalsScore);
        record.setEmergencyScore(emergencyScore);
        record.setMethodology(methodology);
        record.setRecommendationsJson(writeJson(recommendations));

        FinancialHealthScoreRecord saved = healthScoreRepository.save(record);
        List<FinancialHealthScoreRecord> updatedHistory = healthScoreRepository.findTop12ByUserIdOrderByCalculatedAtDesc(userId);
        return buildHealthResponse(saved, updatedHistory);
    }

    private SmartHealthScoreResponse buildHealthResponse(FinancialHealthScoreRecord rec, List<FinancialHealthScoreRecord> history) {
        List<HealthCategoryScoreDto> categories = List.of(
                new HealthCategoryScoreDto("Savings Behaviour", rec.getSavingsScore(), 20, pillStatus(rec.getSavingsScore()),
                        "Evaluates net monthly surplus saved relative to monthly income."),
                new HealthCategoryScoreDto("Expense Management", rec.getExpenseScore(), 20, pillStatus(rec.getExpenseScore()),
                        "Measures monthly outflow discipline as a share of income."),
                new HealthCategoryScoreDto("Budget Discipline", rec.getBudgetScore(), 20, pillStatus(rec.getBudgetScore()),
                        "Tracks adherence to your active monthly budget ceiling."),
                new HealthCategoryScoreDto("Financial Goals", rec.getGoalsScore(), 20, pillStatus(rec.getGoalsScore()),
                        "Reflects average funding progress across active savings goals."),
                new HealthCategoryScoreDto("Emergency Savings", rec.getEmergencyScore(), 20, pillStatus(rec.getEmergencyScore()),
                        "Compares accumulated reserves against a 3-month safety buffer.")
        );
        List<HealthHistoryPointDto> pts = history.stream()
                .map(h -> new HealthHistoryPointDto(h.getId(), h.getOverallScore(), h.getGrade(), h.getCalculatedAt()))
                .toList();
        return new SmartHealthScoreResponse(
                rec.getOverallScore(),
                rec.getGrade(),
                categories,
                rec.getMethodology(),
                readStringList(rec.getRecommendationsJson()),
                pts,
                HEALTH_DISCLAIMER,
                rec.getCalculatedAt()
        );
    }

    private String pillStatus(int score) {
        if (score >= 16) return "STRONG";
        if (score >= 11) return "MODERATE";
        return "NEEDS_WORK";
    }

    // -------------------------------------------------------------------------
    // Feature 10: Smart Financial Goal Planner
    // -------------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public SmartGoalPlanResponse getSmartGoalPlan(Long userId) {
        List<SavingsGoal> goals = savingsGoalRepository.findByUserIdOrderByTargetDateAsc(userId);
        LocalDate today = LocalDate.now();
        BigDecimal totalTarget = BigDecimal.ZERO;
        BigDecimal totalSaved = BigDecimal.ZERO;
        BigDecimal totalMonthlyReq = BigDecimal.ZERO;
        int active = 0;
        int completed = 0;

        List<SmartGoalItemDto> items = new ArrayList<>();
        for (SavingsGoal g : goals) {
            BigDecimal target = nonNull(g.getTargetAmount());
            BigDecimal current = nonNull(g.getCurrentAmount());
            BigDecimal remaining = target.subtract(current).max(BigDecimal.ZERO);
            double pct = target.compareTo(BigDecimal.ZERO) > 0
                    ? Math.min(100.0, current.divide(target, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).doubleValue())
                    : 0.0;
            long daysLeft = g.getTargetDate() != null ? Math.max(1, ChronoUnit.DAYS.between(today, g.getTargetDate())) : 30;
            long monthsLeft = Math.max(1, (long) Math.ceil(daysLeft / 30.0));
            BigDecimal monthlyReq = remaining.divide(BigDecimal.valueOf(monthsLeft), 2, RoundingMode.HALF_UP);
            BigDecimal dailyReq = remaining.divide(BigDecimal.valueOf(daysLeft), 2, RoundingMode.HALF_UP);
            boolean urgent = remaining.compareTo(BigDecimal.ZERO) > 0 && daysLeft <= 45;

            totalTarget = totalTarget.add(target);
            totalSaved = totalSaved.add(current);
            if ("COMPLETED".equalsIgnoreCase(g.getStatus()) || remaining.compareTo(BigDecimal.ZERO) == 0) {
                completed++;
            } else {
                active++;
                totalMonthlyReq = totalMonthlyReq.add(monthlyReq);
            }

            items.add(new SmartGoalItemDto(
                    g.getId(), g.getName(), g.getCategory(), target, current, remaining,
                    Math.round(pct * 10.0) / 10.0, g.getTargetDate(), daysLeft, monthsLeft,
                    monthlyReq, dailyReq, g.getStatus(), urgent
            ));
        }

        return new SmartGoalPlanResponse(
                totalTarget.setScale(2, RoundingMode.HALF_UP),
                totalSaved.setScale(2, RoundingMode.HALF_UP),
                totalMonthlyReq.setScale(2, RoundingMode.HALF_UP),
                active,
                completed,
                items
        );
    }

    @Override
    @Transactional
    public List<String> triggerGoalReminders(Long userId) {
        boolean enabled = preferenceRepository.findByUserId(userId)
                .map(p -> Boolean.TRUE.equals(p.getGoalReminders()) && Boolean.TRUE.equals(p.getInAppAlerts()))
                .orElse(true);
        if (!enabled) {
            return List.of("Goal reminders are currently paused in your Notification Preferences.");
        }
        SmartGoalPlanResponse plan = getSmartGoalPlan(userId);
        List<String> sent = new ArrayList<>();
        for (SmartGoalItemDto g : plan.goals()) {
            if (g.remainingAmount().compareTo(BigDecimal.ZERO) > 0) {
                String msg = String.format("Goal '%s': ₹%.2f remaining (%d days left). Save ₹%.2f/month to stay on schedule.",
                        g.name(), g.remainingAmount(), g.daysRemaining(), g.requiredMonthlySavings());
                notificationService.createNotification(
                        userId,
                        "Goal Savings Reminder: " + g.name(),
                        msg,
                        NotificationType.GOAL_REMINDER,
                        "/goal-planner"
                );
                sent.add(msg);
            }
        }
        if (sent.isEmpty()) {
            sent.add("All existing goals are complete or no active goals require reminders yet.");
        }
        return sent;
    }

    // -------------------------------------------------------------------------
    // Feature 12: AI Financial Report Generator
    // -------------------------------------------------------------------------

    @Override
    @Transactional
    public AiFinancialReportDto generateAiReport(Long userId, String period) {
        User user = getUser(userId);
        String reportType = "YEARLY".equalsIgnoreCase(period) || "ANNUAL".equalsIgnoreCase(period) ? "YEARLY" : "MONTHLY";
        LocalDate today = LocalDate.now();
        LocalDate start = "YEARLY".equals(reportType) ? today.withDayOfYear(1) : today.withDayOfMonth(1);
        LocalDate end = "YEARLY".equals(reportType) ? today : today.withDayOfMonth(today.lengthOfMonth());
        String periodLabel = start + " to " + end;

        BigDecimal income = nonNull(incomeRepository.sumAmountByUserIdAndDateBetween(userId, start, end));
        BigDecimal expenses = nonNull(expenseRepository.sumAmountByUserIdAndDateBetween(userId, start, end));
        BigDecimal netSavings = income.subtract(expenses);
        BigDecimal savingsRate = income.compareTo(BigDecimal.ZERO) > 0
                ? netSavings.max(BigDecimal.ZERO).divide(income, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal budgetLimit = budgetRepository.findByUserIdAndMonthAndYear(userId, today.getMonthValue(), today.getYear())
                .map(Budget::getTotalBudgetLimit).orElse(BigDecimal.ZERO);

        List<Object[]> rawCats = expenseRepository.sumAmountGroupByCategoryAndDateBetween(userId, start, end);
        List<Map<String, Object>> categoryBreakdown = new ArrayList<>();
        for (Object[] row : rawCats) {
            categoryBreakdown.add(Map.of("category", String.valueOf(row[0]), "amount", row[1]));
        }

        SmartGoalPlanResponse goalPlan = getSmartGoalPlan(userId);
        List<Map<String, Object>> goalsSnapshot = goalPlan.goals().stream()
                .map(g -> Map.<String, Object>of(
                        "name", g.name(),
                        "target", g.targetAmount(),
                        "saved", g.currentAmount(),
                        "completionPct", g.completionPct()
                ))
                .toList();

        SmartHealthScoreResponse health = getOrCalculateHealthScore(userId, true);

        String fallbackObs = String.format(
                "%s Financial Review (%s): Total Income ₹%.2f against Total Expenses ₹%.2f (Net Savings ₹%.2f, Savings Rate %.1f%%). "
                        + "Monthly Budget Limit is ₹%.2f and Financial Health Score stands at %d/100 (%s). "
                        + "Focus on tracking your highest category outflow and channeling monthly surplus toward %d active savings goal(s).",
                reportType, periodLabel, income, expenses, netSavings, savingsRate, budgetLimit,
                health.overallScore(), health.grade(), goalPlan.activeGoalCount());

        Optional<String> aiObs = aiGatewayService.generateText(
                userId,
                "FINANCIAL_REPORT_GENERATOR",
                "Write 3 concise, factual personal finance observations using ONLY the exact user metrics supplied. Include one actionable budgeting/savings suggestion. Do not invent numbers.",
                "Period: " + reportType + " (" + periodLabel + "), Income: ₹" + income + ", Expenses: ₹" + expenses
                        + ", Net Savings: ₹" + netSavings + ", Savings Rate: " + savingsRate + "%, Budget: ₹" + budgetLimit
                        + ", Health Score: " + health.overallScore() + "/100, Active Goals: " + goalPlan.activeGoalCount()
        );
        String observations = aiObs.orElse(fallbackObs);
        String mode = aiObs.isPresent() ? "GEMINI_AI" : "HYBRID_RULES";

        Map<String, Object> summaryPayload = new LinkedHashMap<>();
        summaryPayload.put("budgetLimit", budgetLimit);
        summaryPayload.put("healthScore", health.overallScore());
        summaryPayload.put("categoryBreakdown", categoryBreakdown);
        summaryPayload.put("goalsSnapshot", goalsSnapshot);
        summaryPayload.put("aiObservations", observations);
        summaryPayload.put("analysisMode", mode);

        FinancialReport fr = new FinancialReport();
        fr.setUser(user);
        fr.setReportType(reportType);
        fr.setPeriodLabel(periodLabel);
        fr.setTotalIncome(income);
        fr.setTotalExpenses(expenses);
        fr.setNetSavings(netSavings);
        fr.setSavingsRate(savingsRate);
        fr.setSummaryJson(writeJson(summaryPayload));
        FinancialReport saved = financialReportRepository.save(fr);

        aiGatewayService.recordAudit(userId, "REPORT_GENERATOR", mode, 150, 90, false, "SUCCESS",
                reportType + " report generated");

        return toReportDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiFinancialReportDto> listGeneratedReports(Long userId) {
        return financialReportRepository.findByUserIdOrderByGeneratedAtDesc(userId).stream()
                .map(this::toReportDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadGeneratedReportPdf(Long userId, Long reportId) {
        FinancialReport fr = financialReportRepository.findByIdAndUserId(reportId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Financial report not found."));
        AiFinancialReportDto dto = toReportDto(fr);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font brand = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, new Color(123, 100, 235));
            Font heading = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, new Color(41, 39, 53));
            Font body = FontFactory.getFont(FontFactory.HELVETICA, 10, new Color(60, 58, 74));
            Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, new Color(41, 39, 53));

            Paragraph title = new Paragraph("FINOVA 2.0 — AI Financial Intelligence Report", brand);
            title.setAlignment(Element.ALIGN_CENTER);
            title.setSpacingAfter(8);
            doc.add(title);

            doc.add(new Paragraph("Report Type: " + dto.reportType() + "  |  Period: " + dto.periodLabel(), bold));
            doc.add(new Paragraph("Prepared For: " + fr.getUser().getFullName() + "  |  Engine: " + dto.analysisMode(), body));
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100);
            table.setSpacingAfter(14);
            addRow(table, "Total Income", "INR " + dto.totalIncome(), bold, body);
            addRow(table, "Total Expenses", "INR " + dto.totalExpenses(), bold, body);
            addRow(table, "Net Savings", "INR " + dto.netSavings(), bold, body);
            addRow(table, "Savings Rate", dto.savingsRate() + "%", bold, body);
            addRow(table, "Monthly Budget Limit", "INR " + dto.budgetLimit(), bold, body);
            addRow(table, "Financial Health Score", dto.healthScore() + " / 100", bold, body);
            doc.add(table);

            doc.add(new Paragraph("AI Observations & Recommendations", heading));
            Paragraph obs = new Paragraph(dto.aiObservations(), body);
            obs.setSpacingBefore(6);
            obs.setSpacingAfter(14);
            doc.add(obs);

            if (!dto.categoryBreakdown().isEmpty()) {
                doc.add(new Paragraph("Spending Categories", heading));
                for (Map<String, Object> cat : dto.categoryBreakdown()) {
                    doc.add(new Paragraph("• " + cat.get("category") + ": INR " + cat.get("amount"), body));
                }
            }

            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new BadRequestException("Unable to generate PDF report.");
        }
    }

    private void addRow(PdfPTable t, String k, String v, Font kf, Font vf) {
        PdfPCell c1 = new PdfPCell(new Phrase(k, kf));
        c1.setPadding(6);
        PdfPCell c2 = new PdfPCell(new Phrase(v, vf));
        c2.setPadding(6);
        t.addCell(c1);
        t.addCell(c2);
    }

    @SuppressWarnings("unchecked")
    private AiFinancialReportDto toReportDto(FinancialReport fr) {
        Map<String, Object> meta = Map.of();
        if (fr.getSummaryJson() != null && !fr.getSummaryJson().isBlank()) {
            try {
                meta = objectMapper.readValue(fr.getSummaryJson(), new TypeReference<>() {});
            } catch (Exception ignored) {}
        }
        BigDecimal budget = meta.get("budgetLimit") != null ? new BigDecimal(String.valueOf(meta.get("budgetLimit"))) : BigDecimal.ZERO;
        int healthScore = meta.get("healthScore") instanceof Number n ? n.intValue() : 0;
        List<Map<String, Object>> cats = meta.get("categoryBreakdown") instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
        List<Map<String, Object>> goals = meta.get("goalsSnapshot") instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
        String obs = meta.get("aiObservations") != null ? String.valueOf(meta.get("aiObservations")) : "Summary generated.";
        String mode = meta.get("analysisMode") != null ? String.valueOf(meta.get("analysisMode")) : "HYBRID_RULES";
        return new AiFinancialReportDto(
                fr.getId(), fr.getReportType(), fr.getPeriodLabel(),
                fr.getTotalIncome(), fr.getTotalExpenses(), fr.getNetSavings(), fr.getSavingsRate(),
                budget, healthScore, cats, goals, obs, mode, fr.getGeneratedAt()
        );
    }

    private BigDecimal nonNull(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> readStringList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }
}
