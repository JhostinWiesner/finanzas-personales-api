package com.icesi.service.result;

import java.math.BigDecimal;

public record BudgetSuggestion(Long categoryId, String categoryName, BigDecimal capAmount) {
}
