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
import com.icesi.service.result.BudgetAlertLevel;
import com.icesi.service.result.BudgetExecution;
import com.icesi.service.result.CategoryExpense;
import com.icesi.service.result.ExpenseDistribution;
import com.icesi.service.result.IncomeExpenseComparison;
import com.icesi.service.result.MonthlyIncomeExpense;
import com.icesi.service.result.MonthlySavings;
import com.icesi.service.result.MonthlySummary;
import com.icesi.service.result.SavingsEvolution;
import com.icesi.service.result.UpcomingDebt;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Mapper de reportes: records de servicio a responses")
class ReportMapperTest {

    private final ReportMapper mapper = Mappers.getMapper(ReportMapper.class);

    @Test
    @DisplayName("CA-01 / CA-02 / CA-03: el resumen conserva totales, presupuestos y deudas próximas")
    void mapsMonthlySummary() {
        MonthlySummary summary = new MonthlySummary(11, 2026, new BigDecimal("900000.00"),
                new BigDecimal("350000.50"), new BigDecimal("549999.50"),
                List.of(new BudgetExecution(5L, 1L, "Alimentación", 11, 2026, new BigDecimal("300000.00"),
                        new BigDecimal("120000.00"), new BigDecimal("180000.00"), new BigDecimal("40.00"),
                        BudgetAlertLevel.OK, new BigDecimal("0.00"))),
                List.of(new UpcomingDebt(1L, "Carlos Ruiz", 'D', LocalDate.of(2026, 10, 15),
                        new BigDecimal("50000.00"))));

        MonthlySummaryResponse response = mapper.toResponse(summary);

        assertEquals(11, response.month());
        assertEquals(2026, response.year());
        assertEquals(new BigDecimal("900000.00"), response.totalIncome());
        assertEquals(new BigDecimal("350000.50"), response.totalExpense());
        assertEquals(new BigDecimal("549999.50"), response.balance());
        assertEquals(List.of(new BudgetExecutionResponse(5L, 1L, "Alimentación", 11, 2026,
                new BigDecimal("300000.00"), new BigDecimal("120000.00"), new BigDecimal("180000.00"),
                new BigDecimal("40.00"), "OK", new BigDecimal("0.00"))), response.budgets());
        assertEquals(List.of(new UpcomingDebtResponse(1L, "Carlos Ruiz", 'D', LocalDate.of(2026, 10, 15),
                new BigDecimal("50000.00"))), response.upcomingDebts());
    }

    @Test
    @DisplayName("CA-05: el resumen sin datos conserva los totales 0.00 y las listas vacías")
    void mapsEmptyMonthlySummary() {
        MonthlySummaryResponse response = mapper.toResponse(new MonthlySummary(11, 2026,
                new BigDecimal("0.00"), new BigDecimal("0.00"), new BigDecimal("0.00"), List.of(), List.of()));

        assertEquals(new BigDecimal("0.00"), response.balance());
        assertTrue(response.budgets().isEmpty());
        assertTrue(response.upcomingDebts().isEmpty());
    }

    @Test
    @DisplayName("CA-09 / RN-10: la distribución conserva totales y cada categoría con su porcentaje")
    void mapsExpenseDistribution() {
        ExpenseDistribution distribution = new ExpenseDistribution(10, 2026, new BigDecimal("134000.00"), List.of(
                new CategoryExpense(4L, "Gimnasio y Deporte", new BigDecimal("99000.00"), new BigDecimal("73.88")),
                new CategoryExpense(1L, "Alimentación", new BigDecimal("35000.00"), new BigDecimal("26.12"))));

        ExpenseDistributionResponse response = mapper.toResponse(distribution);

        assertEquals(10, response.month());
        assertEquals(2026, response.year());
        assertEquals(new BigDecimal("134000.00"), response.totalExpense());
        assertEquals(List.of(
                new CategoryExpenseResponse(4L, "Gimnasio y Deporte", new BigDecimal("99000.00"),
                        new BigDecimal("73.88")),
                new CategoryExpenseResponse(1L, "Alimentación", new BigDecimal("35000.00"),
                        new BigDecimal("26.12"))), response.categories());
    }

    @Test
    @DisplayName("CA-13: la distribución sin gastos conserva el total 0.00 y la lista vacía")
    void mapsEmptyExpenseDistribution() {
        ExpenseDistributionResponse response = mapper.toResponse(
                new ExpenseDistribution(11, 2026, new BigDecimal("0.00"), List.of()));

        assertEquals(new BigDecimal("0.00"), response.totalExpense());
        assertTrue(response.categories().isEmpty());
    }

    @Test
    @DisplayName("CA-17: la comparación conserva el año y los meses con ingresos, gastos y balance")
    void mapsIncomeExpenseComparison() {
        IncomeExpenseComparison comparison = new IncomeExpenseComparison(2026, List.of(
                new MonthlyIncomeExpense(1, new BigDecimal("0.00"), new BigDecimal("0.00"), new BigDecimal("0.00")),
                new MonthlyIncomeExpense(7, new BigDecimal("100.00"), new BigDecimal("180.50"),
                        new BigDecimal("-80.50"))));

        IncomeExpenseComparisonResponse response = mapper.toResponse(comparison);

        assertEquals(2026, response.year());
        assertEquals(List.of(
                new MonthlyIncomeExpenseResponse(1, new BigDecimal("0.00"), new BigDecimal("0.00"),
                        new BigDecimal("0.00")),
                new MonthlyIncomeExpenseResponse(7, new BigDecimal("100.00"), new BigDecimal("180.50"),
                        new BigDecimal("-80.50"))), response.months());
    }

    @Test
    @DisplayName("CA-23: la evolución conserva el año y cada mes con aporte y acumulado")
    void mapsSavingsEvolution() {
        SavingsEvolution evolution = new SavingsEvolution(2026, List.of(
                new MonthlySavings(1, new BigDecimal("0.00"), new BigDecimal("50000.00")),
                new MonthlySavings(10, new BigDecimal("200000.00"), new BigDecimal("250000.00"))));

        SavingsEvolutionResponse response = mapper.toResponse(evolution);

        assertEquals(2026, response.year());
        assertEquals(List.of(
                new MonthlySavingsResponse(1, new BigDecimal("0.00"), new BigDecimal("50000.00")),
                new MonthlySavingsResponse(10, new BigDecimal("200000.00"), new BigDecimal("250000.00"))),
                response.months());
    }
}
