package com.icesi.service.result;

import java.math.BigDecimal;
import java.util.List;

public record ExpenseDistribution(Integer month, Integer year, BigDecimal totalExpense,
                                  List<CategoryExpense> categories) {
}
