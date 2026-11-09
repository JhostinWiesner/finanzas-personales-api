package com.icesi.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record ExpenseDistributionResponse(Integer month, Integer year, BigDecimal totalExpense,
                                          List<CategoryExpenseResponse> categories) {
}
