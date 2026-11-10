package com.icesi.service.result;

import java.math.BigDecimal;

public record BudgetExecution(Long budgetId, Long categoryId, String categoryName, Integer month, Integer year,
                              BigDecimal capAmount, BigDecimal consumedAmount, BigDecimal availableAmount,
                              BigDecimal percentage, BudgetAlertLevel alertLevel, BigDecimal exceededAmount) {
}
