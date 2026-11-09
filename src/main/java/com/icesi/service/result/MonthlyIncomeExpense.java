package com.icesi.service.result;

import java.math.BigDecimal;

public record MonthlyIncomeExpense(Integer month, BigDecimal totalIncome, BigDecimal totalExpense,
                                   BigDecimal balance) {
}
