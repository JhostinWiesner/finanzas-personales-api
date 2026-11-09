package com.icesi.dto.response;

import java.util.List;

public record IncomeExpenseComparisonResponse(Integer year, List<MonthlyIncomeExpenseResponse> months) {
}
