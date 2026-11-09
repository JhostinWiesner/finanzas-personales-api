package com.icesi.service;

import com.icesi.service.result.ExpenseDistribution;
import com.icesi.service.result.IncomeExpenseComparison;
import com.icesi.service.result.MonthlySummary;
import com.icesi.service.result.SavingsEvolution;

public interface IReportService {

    MonthlySummary getMonthlySummary(Long accessAccountId);

    ExpenseDistribution getExpenseDistribution(Long accessAccountId, Integer month, Integer year);

    IncomeExpenseComparison getIncomeExpenseComparison(Long accessAccountId, Integer year);

    SavingsEvolution getSavingsEvolution(Long accessAccountId, Integer year);
}
