package com.icesi.service.result;

import java.util.List;

public record IncomeExpenseComparison(Integer year, List<MonthlyIncomeExpense> months) {
}
