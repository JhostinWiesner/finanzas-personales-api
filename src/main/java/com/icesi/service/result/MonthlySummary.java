package com.icesi.service.result;

import java.math.BigDecimal;
import java.util.List;

public record MonthlySummary(Integer month, Integer year, BigDecimal totalIncome, BigDecimal totalExpense,
                             BigDecimal balance, List<BudgetExecution> budgets,
                             List<UpcomingDebt> upcomingDebts) {
}
