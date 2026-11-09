package com.icesi.service;

import com.icesi.service.result.ExpenseDistribution;
import com.icesi.service.result.IncomeExpenseComparison;

public interface IReportService {

    ExpenseDistribution getExpenseDistribution(Long accessAccountId, Integer month, Integer year);

    IncomeExpenseComparison getIncomeExpenseComparison(Long accessAccountId, Integer year);
}
