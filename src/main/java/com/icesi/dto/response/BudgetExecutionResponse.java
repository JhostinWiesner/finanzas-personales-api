package com.icesi.dto.response;

import java.math.BigDecimal;

public record BudgetExecutionResponse(
        Long budgetId,
        Long categoryId,
        String categoryName,
        Integer month,
        Integer year,
        BigDecimal capAmount,
        BigDecimal consumedAmount,
        BigDecimal availableAmount,
        BigDecimal percentage,
        String alertLevel,
        BigDecimal exceededAmount
) {
}
