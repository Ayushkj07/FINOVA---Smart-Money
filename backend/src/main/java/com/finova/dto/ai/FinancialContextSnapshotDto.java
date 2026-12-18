package com.finova.dto.ai;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class FinancialContextSnapshotDto {

    private String periodLabel;
    private int month;
    private int year;
    private boolean hasSufficientData;

    private BigDecimal monthlyIncome;
    private BigDecimal monthlyExpenses;
    private BigDecimal monthlyNetSavings;
    private BigDecimal savingsRatePercent;

    private BigDecimal budgetLimit;
    private BigDecimal budgetUtilizationPercent;
    private BigDecimal budgetRemaining;

    private BigDecimal totalSavingsBalance;
    private BigDecimal totalDebtBalance;
    private BigDecimal monthlySubscriptionTotal;
    private int activeSubscriptionCount;
    private int savingsGoalCount;
    private int activeDebtCount;
    private int transactionCountThisMonth;

    private Map<String, BigDecimal> categoryBreakdown;
    private List<CategoryBudgetComparisonDto> budgetCategoryComparisons;
    private List<MonthlyTrendDto> threeMonthTrend;
    private List<SubscriptionItemDto> activeSubscriptions;
    private List<GoalProgressDto> savingsGoals;
    private List<DebtSummaryDto> activeDebts;

    public static class CategoryBudgetComparisonDto {
        private String category;
        private BigDecimal budgetedLimit;
        private BigDecimal actualSpent;
        private BigDecimal remaining;
        private double utilizationPercent;

        public CategoryBudgetComparisonDto() {}

        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
        public BigDecimal getBudgetedLimit() { return budgetedLimit; }
        public void setBudgetedLimit(BigDecimal budgetedLimit) { this.budgetedLimit = budgetedLimit; }
        public BigDecimal getActualSpent() { return actualSpent; }
        public void setActualSpent(BigDecimal actualSpent) { this.actualSpent = actualSpent; }
        public BigDecimal getRemaining() { return remaining; }
        public void setRemaining(BigDecimal remaining) { this.remaining = remaining; }
        public double getUtilizationPercent() { return utilizationPercent; }
        public void setUtilizationPercent(double utilizationPercent) { this.utilizationPercent = utilizationPercent; }
    }

    public static class MonthlyTrendDto {
        private String monthLabel;
        private BigDecimal income;
        private BigDecimal expenses;
        private BigDecimal netSavings;

        public MonthlyTrendDto() {}

        public MonthlyTrendDto(String monthLabel, BigDecimal income, BigDecimal expenses, BigDecimal netSavings) {
            this.monthLabel = monthLabel;
            this.income = income;
            this.expenses = expenses;
            this.netSavings = netSavings;
        }

        public String getMonthLabel() { return monthLabel; }
        public void setMonthLabel(String monthLabel) { this.monthLabel = monthLabel; }
        public BigDecimal getIncome() { return income; }
        public void setIncome(BigDecimal income) { this.income = income; }
        public BigDecimal getExpenses() { return expenses; }
        public void setExpenses(BigDecimal expenses) { this.expenses = expenses; }
        public BigDecimal getNetSavings() { return netSavings; }
        public void setNetSavings(BigDecimal netSavings) { this.netSavings = netSavings; }
    }

    public static class SubscriptionItemDto {
        private String name;
        private BigDecimal amount;
        private String billingCycle;
        private String category;

        public SubscriptionItemDto() {}

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
        public String getBillingCycle() { return billingCycle; }
        public void setBillingCycle(String billingCycle) { this.billingCycle = billingCycle; }
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
    }

    public static class GoalProgressDto {
        private String name;
        private BigDecimal currentAmount;
        private BigDecimal targetAmount;
        private double progressPercent;
        private String targetDate;

        public GoalProgressDto() {}

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public BigDecimal getCurrentAmount() { return currentAmount; }
        public void setCurrentAmount(BigDecimal currentAmount) { this.currentAmount = currentAmount; }
        public BigDecimal getTargetAmount() { return targetAmount; }
        public void setTargetAmount(BigDecimal targetAmount) { this.targetAmount = targetAmount; }
        public double getProgressPercent() { return progressPercent; }
        public void setProgressPercent(double progressPercent) { this.progressPercent = progressPercent; }
        public String getTargetDate() { return targetDate; }
        public void setTargetDate(String targetDate) { this.targetDate = targetDate; }
    }

    public static class DebtSummaryDto {
        private String counterparty;
        private BigDecimal outstandingBalance;
        private BigDecimal emiAmount;
        private BigDecimal interestRate;
        private String dueDate;

        public DebtSummaryDto() {}

        public String getCounterparty() { return counterparty; }
        public void setCounterparty(String counterparty) { this.counterparty = counterparty; }
        public BigDecimal getOutstandingBalance() { return outstandingBalance; }
        public void setOutstandingBalance(BigDecimal outstandingBalance) { this.outstandingBalance = outstandingBalance; }
        public BigDecimal getEmiAmount() { return emiAmount; }
        public void setEmiAmount(BigDecimal emiAmount) { this.emiAmount = emiAmount; }
        public BigDecimal getInterestRate() { return interestRate; }
        public void setInterestRate(BigDecimal interestRate) { this.interestRate = interestRate; }
        public String getDueDate() { return dueDate; }
        public void setDueDate(String dueDate) { this.dueDate = dueDate; }
    }

    public String getPeriodLabel() { return periodLabel; }
    public void setPeriodLabel(String periodLabel) { this.periodLabel = periodLabel; }
    public int getMonth() { return month; }
    public void setMonth(int month) { this.month = month; }
    public int getYear() { return year; }
    public void setYear(int year) { this.year = year; }
    public boolean isHasSufficientData() { return hasSufficientData; }
    public void setHasSufficientData(boolean hasSufficientData) { this.hasSufficientData = hasSufficientData; }
    public BigDecimal getMonthlyIncome() { return monthlyIncome; }
    public void setMonthlyIncome(BigDecimal monthlyIncome) { this.monthlyIncome = monthlyIncome; }
    public BigDecimal getMonthlyExpenses() { return monthlyExpenses; }
    public void setMonthlyExpenses(BigDecimal monthlyExpenses) { this.monthlyExpenses = monthlyExpenses; }
    public BigDecimal getMonthlyNetSavings() { return monthlyNetSavings; }
    public void setMonthlyNetSavings(BigDecimal monthlyNetSavings) { this.monthlyNetSavings = monthlyNetSavings; }
    public BigDecimal getSavingsRatePercent() { return savingsRatePercent; }
    public void setSavingsRatePercent(BigDecimal savingsRatePercent) { this.savingsRatePercent = savingsRatePercent; }
    public BigDecimal getBudgetLimit() { return budgetLimit; }
    public void setBudgetLimit(BigDecimal budgetLimit) { this.budgetLimit = budgetLimit; }
    public BigDecimal getBudgetUtilizationPercent() { return budgetUtilizationPercent; }
    public void setBudgetUtilizationPercent(BigDecimal budgetUtilizationPercent) { this.budgetUtilizationPercent = budgetUtilizationPercent; }
    public BigDecimal getBudgetRemaining() { return budgetRemaining; }
    public void setBudgetRemaining(BigDecimal budgetRemaining) { this.budgetRemaining = budgetRemaining; }
    public BigDecimal getTotalSavingsBalance() { return totalSavingsBalance; }
    public void setTotalSavingsBalance(BigDecimal totalSavingsBalance) { this.totalSavingsBalance = totalSavingsBalance; }
    public BigDecimal getTotalDebtBalance() { return totalDebtBalance; }
    public void setTotalDebtBalance(BigDecimal totalDebtBalance) { this.totalDebtBalance = totalDebtBalance; }
    public BigDecimal getMonthlySubscriptionTotal() { return monthlySubscriptionTotal; }
    public void setMonthlySubscriptionTotal(BigDecimal monthlySubscriptionTotal) { this.monthlySubscriptionTotal = monthlySubscriptionTotal; }
    public int getActiveSubscriptionCount() { return activeSubscriptionCount; }
    public void setActiveSubscriptionCount(int activeSubscriptionCount) { this.activeSubscriptionCount = activeSubscriptionCount; }
    public int getSavingsGoalCount() { return savingsGoalCount; }
    public void setSavingsGoalCount(int savingsGoalCount) { this.savingsGoalCount = savingsGoalCount; }
    public int getActiveDebtCount() { return activeDebtCount; }
    public void setActiveDebtCount(int activeDebtCount) { this.activeDebtCount = activeDebtCount; }
    public int getTransactionCountThisMonth() { return transactionCountThisMonth; }
    public void setTransactionCountThisMonth(int transactionCountThisMonth) { this.transactionCountThisMonth = transactionCountThisMonth; }
    public Map<String, BigDecimal> getCategoryBreakdown() { return categoryBreakdown; }
    public void setCategoryBreakdown(Map<String, BigDecimal> categoryBreakdown) { this.categoryBreakdown = categoryBreakdown; }
    public List<CategoryBudgetComparisonDto> getBudgetCategoryComparisons() { return budgetCategoryComparisons; }
    public void setBudgetCategoryComparisons(List<CategoryBudgetComparisonDto> budgetCategoryComparisons) { this.budgetCategoryComparisons = budgetCategoryComparisons; }
    public List<MonthlyTrendDto> getThreeMonthTrend() { return threeMonthTrend; }
    public void setThreeMonthTrend(List<MonthlyTrendDto> threeMonthTrend) { this.threeMonthTrend = threeMonthTrend; }
    public List<SubscriptionItemDto> getActiveSubscriptions() { return activeSubscriptions; }
    public void setActiveSubscriptions(List<SubscriptionItemDto> activeSubscriptions) { this.activeSubscriptions = activeSubscriptions; }
    public List<GoalProgressDto> getSavingsGoals() { return savingsGoals; }
    public void setSavingsGoals(List<GoalProgressDto> savingsGoals) { this.savingsGoals = savingsGoals; }
    public List<DebtSummaryDto> getActiveDebts() { return activeDebts; }
    public void setActiveDebts(List<DebtSummaryDto> activeDebts) { this.activeDebts = activeDebts; }
}
