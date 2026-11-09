package com.icesi.mapper;

import com.icesi.dto.response.CategoryExpenseResponse;
import com.icesi.dto.response.ExpenseDistributionResponse;
import com.icesi.dto.response.IncomeExpenseComparisonResponse;
import com.icesi.dto.response.MonthlyIncomeExpenseResponse;
import com.icesi.dto.response.MonthlySavingsResponse;
import com.icesi.dto.response.SavingsEvolutionResponse;
import com.icesi.service.result.CategoryExpense;
import com.icesi.service.result.ExpenseDistribution;
import com.icesi.service.result.IncomeExpenseComparison;
import com.icesi.service.result.MonthlyIncomeExpense;
import com.icesi.service.result.MonthlySavings;
import com.icesi.service.result.SavingsEvolution;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Mapper de reportes: records de servicio a responses")
class ReportMapperTest {

    private final ReportMapper mapper = Mappers.getMapper(ReportMapper.class);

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
