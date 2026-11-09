package com.icesi.dto.response;

import java.math.BigDecimal;

public record BudgetSuggestionResponse(
        Long categoryId,
        String categoryName,
        BigDecimal capAmount
) {
}
