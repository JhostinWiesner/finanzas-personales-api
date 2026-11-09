package com.icesi.service.result;

import java.math.BigDecimal;

public record CategoryExpense(Long categoryId, String categoryName, BigDecimal amount, BigDecimal percentage) {
}
