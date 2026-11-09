package com.icesi.mapper;

import com.icesi.dto.response.BudgetExecutionResponse;
import com.icesi.dto.response.CategoryExpenseResponse;
import com.icesi.dto.response.ExpenseDistributionResponse;
import com.icesi.dto.response.IncomeExpenseComparisonResponse;
import com.icesi.dto.response.MonthlyIncomeExpenseResponse;
import com.icesi.dto.response.MonthlySavingsResponse;
import com.icesi.dto.response.MonthlySummaryResponse;
import com.icesi.dto.response.SavingsEvolutionResponse;
import com.icesi.dto.response.UpcomingDebtResponse;
import com.icesi.service.result.BudgetExecution;
import com.icesi.service.result.CategoryExpense;
import com.icesi.service.result.ExpenseDistribution;
import com.icesi.service.result.IncomeExpenseComparison;
import com.icesi.service.result.MonthlyIncomeExpense;
import com.icesi.service.result.MonthlySavings;
import com.icesi.service.result.MonthlySummary;
import com.icesi.service.result.SavingsEvolution;
import com.icesi.service.result.UpcomingDebt;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ReportMapper {

    MonthlySummaryResponse toResponse(MonthlySummary summary);

    UpcomingDebtResponse toResponse(UpcomingDebt upcomingDebt);

    BudgetExecutionResponse toResponse(BudgetExecution budgetExecution);

    ExpenseDistributionResponse toResponse(ExpenseDistribution distribution);

    CategoryExpenseResponse toResponse(CategoryExpense categoryExpense);

    IncomeExpenseComparisonResponse toResponse(IncomeExpenseComparison comparison);

    MonthlyIncomeExpenseResponse toResponse(MonthlyIncomeExpense monthlyIncomeExpense);

    SavingsEvolutionResponse toResponse(SavingsEvolution evolution);

    MonthlySavingsResponse toResponse(MonthlySavings monthlySavings);
}
