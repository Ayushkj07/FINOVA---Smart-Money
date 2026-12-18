package com.finova.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finova.dto.ai.FinancialContextSnapshotDto;
import com.finova.entity.*;
import com.finova.entity.enums.BillingCycle;
import com.finova.entity.enums.DebtStatus;
import com.finova.entity.enums.DebtType;
import com.finova.repository.*;
import com.finova.service.FinancialContextService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;

@Service
public class FinancialContextServiceImpl implements FinancialContextService {

    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;
    private final BudgetRepository budgetRepository;
    private final SavingsGoalRepository savingsGoalRepository;
    private final DebtRepository debtRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final ObjectMapper objectMapper;

    public FinancialContextServiceImpl(
            IncomeRepository incomeRepository,
            ExpenseRepository expenseRepository,
            BudgetRepository budgetRepository,
            SavingsGoalRepository savingsGoalRepository,
            DebtRepository debtRepository,
            SubscriptionRepository subscriptionRepository,
            ObjectMapper objectMapper
    ) {
        this.incomeRepository = incomeRepository;
        this.expenseRepository = expenseRepository;
        this.budgetRepository = budgetRepository;
        this.savingsGoalRepository = savingsGoalRepository;
        this.debtRepository = debtRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public FinancialContextSnapshotDto buildFinancialContext(Long userId, Integer month, Integer year) {
        YearMonth targetYm = (month != null && year != null)
                ? YearMonth.of(year, month)
                : YearMonth.now();

        LocalDate monthStart = targetYm.atDay(1);
        LocalDate monthEnd = targetYm.atEndOfMonth();

        BigDecimal monthlyIncome = safe(incomeRepository.sumAmountByUserIdAndDateBetween(userId, monthStart, monthEnd));
        BigDecimal monthlyExpenses = safe(expenseRepository.sumAmountByUserIdAndDateBetween(userId, monthStart, monthEnd));
        BigDecimal monthlyNetSavings = monthlyIncome.subtract(monthlyExpenses);

        BigDecimal savingsRatePercent = BigDecimal.ZERO;
        if (monthlyIncome.compareTo(BigDecimal.ZERO) > 0) {
            savingsRatePercent = monthlyNetSavings
                    .multiply(BigDecimal.valueOf(100))
                    .divide(monthlyIncome, 2, RoundingMode.HALF_UP);
        }

        // Category breakdown from real Expense records for the target month
        List<Object[]> rawCategories = expenseRepository.sumAmountGroupByCategoryAndDateBetween(userId, monthStart, monthEnd);
        Map<String, BigDecimal> categoryBreakdown = new LinkedHashMap<>();
        rawCategories.stream()
                .sorted((a, b) -> safe((BigDecimal) b[1]).compareTo(safe((BigDecimal) a[1])))
                .forEach(row -> {
                    String cat = row[0] != null ? row[0].toString() : "Uncategorized";
                    categoryBreakdown.put(cat, safe((BigDecimal) row[1]));
                });

        List<Expense> monthExpenses = expenseRepository.findByUserIdAndDateBetweenOrderByDateDesc(userId, monthStart, monthEnd);
        List<Income> monthIncomes = incomeRepository.findByUserIdAndDateBetweenOrderByDateDesc(userId, monthStart, monthEnd);

        // Budget & category comparisons
        Optional<Budget> budgetOpt = budgetRepository.findByUserIdAndMonthAndYear(userId, targetYm.getMonthValue(), targetYm.getYear());
        BigDecimal budgetLimit = budgetOpt.map(b -> safe(b.getTotalBudgetLimit())).orElse(BigDecimal.ZERO);
        BigDecimal budgetRemaining = budgetLimit.subtract(monthlyExpenses);
        BigDecimal budgetUtilization = BigDecimal.ZERO;
        if (budgetLimit.compareTo(BigDecimal.ZERO) > 0) {
            budgetUtilization = monthlyExpenses
                    .multiply(BigDecimal.valueOf(100))
                    .divide(budgetLimit, 2, RoundingMode.HALF_UP);
        }

        List<FinancialContextSnapshotDto.CategoryBudgetComparisonDto> categoryComparisons = new ArrayList<>();
        if (budgetOpt.isPresent() && budgetOpt.get().getCategories() != null) {
            for (BudgetCategory bc : budgetOpt.get().getCategories()) {
                BigDecimal limit = safe(bc.getLimitAmount());
                BigDecimal actual = categoryBreakdown.getOrDefault(bc.getCategoryName(), BigDecimal.ZERO);
                FinancialContextSnapshotDto.CategoryBudgetComparisonDto cmp = new FinancialContextSnapshotDto.CategoryBudgetComparisonDto();
                cmp.setCategory(bc.getCategoryName());
                cmp.setBudgetedLimit(limit);
                cmp.setActualSpent(actual);
                cmp.setRemaining(limit.subtract(actual));
                double util = limit.compareTo(BigDecimal.ZERO) > 0
                        ? actual.multiply(BigDecimal.valueOf(100)).divide(limit, 2, RoundingMode.HALF_UP).doubleValue()
                        : 0.0;
                cmp.setUtilizationPercent(util);
                categoryComparisons.add(cmp);
            }
        }

        // 3-month trend (T-2, T-1, T)
        List<FinancialContextSnapshotDto.MonthlyTrendDto> threeMonthTrend = new ArrayList<>();
        for (int offset = 2; offset >= 0; offset--) {
            YearMonth ym = targetYm.minusMonths(offset);
            LocalDate start = ym.atDay(1);
            LocalDate end = ym.atEndOfMonth();
            BigDecimal inc = safe(incomeRepository.sumAmountByUserIdAndDateBetween(userId, start, end));
            BigDecimal exp = safe(expenseRepository.sumAmountByUserIdAndDateBetween(userId, start, end));
            String label = ym.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + ym.getYear();
            threeMonthTrend.add(new FinancialContextSnapshotDto.MonthlyTrendDto(label, inc, exp, inc.subtract(exp)));
        }

        // Active subscriptions normalized to monthly recurring impact
        List<Subscription> activeSubs = subscriptionRepository.findByUserIdAndIsActiveTrueOrderByNextRenewalDateAsc(userId);
        List<FinancialContextSnapshotDto.SubscriptionItemDto> subItems = new ArrayList<>();
        BigDecimal monthlySubscriptionTotal = BigDecimal.ZERO;
        for (Subscription sub : activeSubs) {
            FinancialContextSnapshotDto.SubscriptionItemDto item = new FinancialContextSnapshotDto.SubscriptionItemDto();
            item.setName(sub.getName());
            item.setAmount(safe(sub.getAmount()));
            item.setBillingCycle(sub.getBillingCycle() != null ? sub.getBillingCycle().name() : "MONTHLY");
            item.setCategory(sub.getCategory());
            subItems.add(item);
            monthlySubscriptionTotal = monthlySubscriptionTotal.add(normalizeMonthlyAmount(sub.getAmount(), sub.getBillingCycle()));
        }

        // Savings goals
        List<SavingsGoal> goals = savingsGoalRepository.findByUserIdOrderByCreatedAtDesc(userId);
        BigDecimal totalSavingsBalance = safe(savingsGoalRepository.sumTotalSavingsByUserId(userId));
        List<FinancialContextSnapshotDto.GoalProgressDto> goalDtos = new ArrayList<>();
        for (SavingsGoal goal : goals) {
            BigDecimal curr = safe(goal.getCurrentAmount());
            BigDecimal target = safe(goal.getTargetAmount());
            double pct = target.compareTo(BigDecimal.ZERO) > 0
                    ? curr.multiply(BigDecimal.valueOf(100)).divide(target, 2, RoundingMode.HALF_UP).doubleValue()
                    : 0.0;
            FinancialContextSnapshotDto.GoalProgressDto dto = new FinancialContextSnapshotDto.GoalProgressDto();
            dto.setName(goal.getName());
            dto.setCurrentAmount(curr);
            dto.setTargetAmount(target);
            dto.setProgressPercent(pct);
            dto.setTargetDate(goal.getTargetDate() != null ? goal.getTargetDate().toString() : null);
            goalDtos.add(dto);
        }

        // Active borrowed debts (exclude personal contact PII)
        List<Debt> allDebts = debtRepository.findByUserIdOrderByCreatedAtDesc(userId);
        BigDecimal totalDebtBalance = safe(debtRepository.sumTotalBorrowedDebtByUserId(userId));
        List<FinancialContextSnapshotDto.DebtSummaryDto> debtDtos = new ArrayList<>();
        for (Debt debt : allDebts) {
            if (debt.getType() == DebtType.BORROWED && debt.getStatus() != DebtStatus.PAID) {
                FinancialContextSnapshotDto.DebtSummaryDto dto = new FinancialContextSnapshotDto.DebtSummaryDto();
                dto.setCounterparty(debt.getCounterpartyName());
                dto.setOutstandingBalance(safe(debt.getOutstandingBalance()));
                dto.setEmiAmount(debt.getEmiAmount() != null ? debt.getEmiAmount() : BigDecimal.ZERO);
                dto.setInterestRate(safe(debt.getInterestRate()));
                dto.setDueDate(debt.getDueDate() != null ? debt.getDueDate().toString() : null);
                debtDtos.add(dto);
            }
        }

        boolean hasData = !monthIncomes.isEmpty()
                || !monthExpenses.isEmpty()
                || budgetOpt.isPresent()
                || !goals.isEmpty()
                || !debtDtos.isEmpty()
                || !activeSubs.isEmpty()
                || threeMonthTrend.stream().anyMatch(m -> m.getIncome().compareTo(BigDecimal.ZERO) > 0 || m.getExpenses().compareTo(BigDecimal.ZERO) > 0);

        FinancialContextSnapshotDto snapshot = new FinancialContextSnapshotDto();
        snapshot.setPeriodLabel(targetYm.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + targetYm.getYear());
        snapshot.setMonth(targetYm.getMonthValue());
        snapshot.setYear(targetYm.getYear());
        snapshot.setHasSufficientData(hasData);
        snapshot.setMonthlyIncome(monthlyIncome);
        snapshot.setMonthlyExpenses(monthlyExpenses);
        snapshot.setMonthlyNetSavings(monthlyNetSavings);
        snapshot.setSavingsRatePercent(savingsRatePercent);
        snapshot.setBudgetLimit(budgetLimit);
        snapshot.setBudgetRemaining(budgetRemaining);
        snapshot.setBudgetUtilizationPercent(budgetUtilization);
        snapshot.setTotalSavingsBalance(totalSavingsBalance);
        snapshot.setTotalDebtBalance(totalDebtBalance);
        snapshot.setMonthlySubscriptionTotal(monthlySubscriptionTotal);
        snapshot.setActiveSubscriptionCount(activeSubs.size());
        snapshot.setSavingsGoalCount(goals.size());
        snapshot.setActiveDebtCount(debtDtos.size());
        snapshot.setTransactionCountThisMonth(monthIncomes.size() + monthExpenses.size());
        snapshot.setCategoryBreakdown(categoryBreakdown);
        snapshot.setBudgetCategoryComparisons(categoryComparisons);
        snapshot.setThreeMonthTrend(threeMonthTrend);
        snapshot.setActiveSubscriptions(subItems);
        snapshot.setSavingsGoals(goalDtos);
        snapshot.setActiveDebts(debtDtos);
        return snapshot;
    }

    @Override
    public String serializeContextForPrompt(FinancialContextSnapshotDto snapshot) {
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(snapshot);
        } catch (Exception ex) {
            return "Period: " + snapshot.getPeriodLabel()
                    + ", Income: " + snapshot.getMonthlyIncome()
                    + ", Expenses: " + snapshot.getMonthlyExpenses();
        }
    }

    private BigDecimal normalizeMonthlyAmount(BigDecimal amount, BillingCycle cycle) {
        BigDecimal safeAmt = safe(amount);
        if (cycle == null) return safeAmt;
        return switch (cycle) {
            case WEEKLY -> safeAmt.multiply(BigDecimal.valueOf(4.33)).setScale(2, RoundingMode.HALF_UP);
            case ANNUAL -> safeAmt.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
            default -> safeAmt;
        };
    }

    private static BigDecimal safe(BigDecimal value) {
        return value != null ? value.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
}
