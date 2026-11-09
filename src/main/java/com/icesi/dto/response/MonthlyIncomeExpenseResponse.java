package com.icesi.dto.response;

import java.math.BigDecimal;

public record MonthlyIncomeExpenseResponse(Integer month, BigDecimal totalIncome, BigDecimal totalExpense,
                                           BigDecimal balance) {
}
