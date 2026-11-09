package com.icesi.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record MonthlySummaryResponse(Integer month, Integer year, BigDecimal totalIncome, BigDecimal totalExpense,
                                     BigDecimal balance, List<BudgetExecutionResponse> budgets,
                                     List<UpcomingDebtResponse> upcomingDebts) {
}
