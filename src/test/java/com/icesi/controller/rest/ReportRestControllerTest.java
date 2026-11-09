package com.icesi.controller.rest;

import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.security.SecurityUser;
import com.icesi.service.IReportService;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Tests para ReportRestController: distribución, comparación y evolución")
class ReportRestControllerTest {

    private static final Long USER_ID = 2L;
    private static final String BASE = "/rest/reports";
    private static final String SUMMARY = BASE + "/monthly-summary";
    private static final String DISTRIBUTION = BASE + "/expenses-by-category";
    private static final String COMPARISON = BASE + "/income-vs-expenses";
    private static final String EVOLUTION = BASE + "/savings-evolution";
    private static final String YEAR_MESSAGE = "El año debe tener 4 dígitos.";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IReportService reportService;

    @Test
    @DisplayName("CA-01 / CA-02 / CA-03 / RN-10: GET monthly-summary responde 200 con totales, presupuestos y deudas")
    void summaryReturns200() throws Exception {
        when(reportService.getMonthlySummary(USER_ID)).thenReturn(new MonthlySummary(11, 2026,
                new BigDecimal("900000.00"), new BigDecimal("350000.50"), new BigDecimal("549999.50"),
                List.of(new BudgetExecution(5L, 1L, "Alimentación", 11, 2026, new BigDecimal("300000.00"),
                        new BigDecimal("120000.00"), new BigDecimal("180000.00"), new BigDecimal("40.00"),
                        BudgetAlertLevel.OK, new BigDecimal("0.00"))),
                List.of(new UpcomingDebt(1L, "Carlos Ruiz", 'D', LocalDate.of(2026, 10, 15),
                        new BigDecimal("50000.00")))));

        mockMvc.perform(get(SUMMARY).with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value(11))
                .andExpect(jsonPath("$.year").value(2026))
                .andExpect(jsonPath("$.budgets.length()").value(1))
                .andExpect(jsonPath("$.budgets[0].budgetId").value(5))
                .andExpect(jsonPath("$.budgets[0].categoryName").value("Alimentación"))
                .andExpect(jsonPath("$.budgets[0].alertLevel").value("OK"))
                .andExpect(jsonPath("$.budgets[0].exceededAmount").value(0.00))
                .andExpect(jsonPath("$.upcomingDebts.length()").value(1))
                .andExpect(jsonPath("$.upcomingDebts[0].debtId").value(1))
                .andExpect(jsonPath("$.upcomingDebts[0].counterparty").value("Carlos Ruiz"))
                .andExpect(jsonPath("$.upcomingDebts[0].type").value("D"))
                .andExpect(jsonPath("$.upcomingDebts[0].dueDate").value("2026-10-15"))
                .andExpect(content().string(containsString("\"totalIncome\":900000.00")))
                .andExpect(content().string(containsString("\"balance\":549999.50")))
                .andExpect(content().string(containsString("\"percentage\":40.00")))
                .andExpect(content().string(containsString("\"pendingAmount\":50000.00")));

        verify(reportService).getMonthlySummary(USER_ID);
    }

    @Test
    @DisplayName("CA-05: GET monthly-summary sin datos responde 200 con totales 0.00 y listas vacías")
    void summaryWithoutDataReturns200() throws Exception {
        when(reportService.getMonthlySummary(USER_ID)).thenReturn(new MonthlySummary(11, 2026,
                new BigDecimal("0.00"), new BigDecimal("0.00"), new BigDecimal("0.00"), List.of(), List.of()));

        mockMvc.perform(get(SUMMARY).with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.budgets.length()").value(0))
                .andExpect(jsonPath("$.upcomingDebts.length()").value(0))
                .andExpect(content().string(containsString("\"totalExpense\":0.00")));
    }

    @Test
    @DisplayName("CA-09 / RN-10: GET expenses-by-category responde 200 con el total y las categorías con 2 decimales")
    void distributionReturns200() throws Exception {
        when(reportService.getExpenseDistribution(USER_ID, 10, 2026)).thenReturn(new ExpenseDistribution(
                10, 2026, new BigDecimal("134000.00"), List.of(
                new CategoryExpense(4L, "Gimnasio y Deporte", new BigDecimal("99000.00"), new BigDecimal("73.88")),
                new CategoryExpense(1L, "Alimentación", new BigDecimal("35000.00"), new BigDecimal("26.12")))));

        mockMvc.perform(get(DISTRIBUTION).param("month", "10").param("year", "2026")
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value(10))
                .andExpect(jsonPath("$.year").value(2026))
                .andExpect(jsonPath("$.categories.length()").value(2))
                .andExpect(jsonPath("$.categories[0].categoryId").value(4))
                .andExpect(jsonPath("$.categories[0].categoryName").value("Gimnasio y Deporte"))
                .andExpect(content().string(containsString("\"totalExpense\":134000.00")))
                .andExpect(content().string(containsString("\"percentage\":73.88")))
                .andExpect(content().string(containsString("\"amount\":35000.00")));
    }

    @Test
    @DisplayName("CA-14 / RN-01: GET expenses-by-category sin parámetros pasa nulos y el id del usuario autenticado")
    void distributionWithoutParamsPassesNulls() throws Exception {
        when(reportService.getExpenseDistribution(USER_ID, null, null)).thenReturn(
                new ExpenseDistribution(11, 2026, new BigDecimal("0.00"), List.of()));

        mockMvc.perform(get(DISTRIBUTION).with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value(11))
                .andExpect(jsonPath("$.categories.length()").value(0))
                .andExpect(content().string(containsString("\"totalExpense\":0.00")));

        verify(reportService).getExpenseDistribution(USER_ID, null, null);
    }

    @Test
    @DisplayName("CA-15: GET expenses-by-category con month=abc responde 400 sin llamar al servicio")
    void distributionWithNonNumericMonthReturns400() throws Exception {
        mockMvc.perform(get(DISTRIBUTION).param("month", "abc").with(usuario("FINANCE_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El valor del parámetro 'month' no es válido."));

        verifyNoInteractions(reportService);
    }

    @Test
    @DisplayName("CA-15: GET expenses-by-category con mes fuera de rango responde 400 con el mensaje del servicio")
    void distributionWithInvalidMonthReturns400() throws Exception {
        when(reportService.getExpenseDistribution(USER_ID, 13, 2026))
                .thenThrow(new ValidationException("El mes debe estar entre 1 y 12."));

        mockMvc.perform(get(DISTRIBUTION).param("month", "13").param("year", "2026")
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El mes debe estar entre 1 y 12."));
    }

    @Test
    @DisplayName("CA-17 / RN-11: GET income-vs-expenses responde 200 con el año y los meses")
    void comparisonReturns200() throws Exception {
        when(reportService.getIncomeExpenseComparison(USER_ID, 2026)).thenReturn(new IncomeExpenseComparison(
                2026, List.of(
                new MonthlyIncomeExpense(1, new BigDecimal("0.00"), new BigDecimal("0.00"), new BigDecimal("0.00")),
                new MonthlyIncomeExpense(2, new BigDecimal("100.00"), new BigDecimal("180.50"),
                        new BigDecimal("-80.50")))));

        mockMvc.perform(get(COMPARISON).param("year", "2026").with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(2026))
                .andExpect(jsonPath("$.months.length()").value(2))
                .andExpect(jsonPath("$.months[1].month").value(2))
                .andExpect(content().string(containsString("\"totalIncome\":0.00")))
                .andExpect(content().string(containsString("\"balance\":-80.50")));
    }

    @Test
    @DisplayName("CA-21: GET income-vs-expenses sin año pasa nulo al servicio")
    void comparisonWithoutYearPassesNull() throws Exception {
        when(reportService.getIncomeExpenseComparison(USER_ID, null))
                .thenReturn(new IncomeExpenseComparison(2026, List.of()));

        mockMvc.perform(get(COMPARISON).with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(2026));

        verify(reportService).getIncomeExpenseComparison(USER_ID, null);
    }

    @Test
    @DisplayName("CA-22: GET income-vs-expenses con year=abc responde 400 sin llamar al servicio")
    void comparisonWithNonNumericYearReturns400() throws Exception {
        mockMvc.perform(get(COMPARISON).param("year", "abc").with(usuario("FINANCE_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El valor del parámetro 'year' no es válido."));

        verifyNoInteractions(reportService);
    }

    @Test
    @DisplayName("CA-22: GET income-vs-expenses con año inválido responde 400 con el mensaje del servicio")
    void comparisonWithInvalidYearReturns400() throws Exception {
        when(reportService.getIncomeExpenseComparison(USER_ID, 26)).thenThrow(new ValidationException(YEAR_MESSAGE));

        mockMvc.perform(get(COMPARISON).param("year", "26").with(usuario("FINANCE_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(YEAR_MESSAGE));
    }

    @Test
    @DisplayName("CA-23: GET savings-evolution responde 200 con el año, el aporte y el acumulado por mes")
    void evolutionReturns200() throws Exception {
        when(reportService.getSavingsEvolution(USER_ID, 2026)).thenReturn(new SavingsEvolution(2026, List.of(
                new MonthlySavings(1, new BigDecimal("0.00"), new BigDecimal("50000.00")),
                new MonthlySavings(2, new BigDecimal("200000.00"), new BigDecimal("250000.00")))));

        mockMvc.perform(get(EVOLUTION).param("year", "2026").with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(2026))
                .andExpect(jsonPath("$.months.length()").value(2))
                .andExpect(jsonPath("$.months[1].month").value(2))
                .andExpect(content().string(containsString("\"contributed\":0.00")))
                .andExpect(content().string(containsString("\"accumulated\":250000.00")));
    }

    @Test
    @DisplayName("CA-28: GET savings-evolution sin año pasa nulo al servicio")
    void evolutionWithoutYearPassesNull() throws Exception {
        when(reportService.getSavingsEvolution(USER_ID, null)).thenReturn(new SavingsEvolution(2026, List.of()));

        mockMvc.perform(get(EVOLUTION).with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(2026));

        verify(reportService).getSavingsEvolution(USER_ID, null);
    }

    @Test
    @DisplayName("CA-28: GET savings-evolution con year=abc responde 400 sin llamar al servicio")
    void evolutionWithNonNumericYearReturns400() throws Exception {
        mockMvc.perform(get(EVOLUTION).param("year", "abc").with(usuario("FINANCE_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El valor del parámetro 'year' no es válido."));

        verifyNoInteractions(reportService);
    }

    @Test
    @DisplayName("CA-28: GET savings-evolution con año inválido responde 400 con el mensaje del servicio")
    void evolutionWithInvalidYearReturns400() throws Exception {
        when(reportService.getSavingsEvolution(USER_ID, 10000)).thenThrow(new ValidationException(YEAR_MESSAGE));

        mockMvc.perform(get(EVOLUTION).param("year", "10000").with(usuario("FINANCE_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(YEAR_MESSAGE));
    }

    @ParameterizedTest
    @ValueSource(strings = {SUMMARY, DISTRIBUTION, COMPARISON, EVOLUTION})
    @DisplayName("CA-07: GET de un reporte sin token responde 401")
    void reportWithoutTokenReturns401(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(reportService);
    }

    @ParameterizedTest
    @ValueSource(strings = {SUMMARY, DISTRIBUTION, COMPARISON, EVOLUTION})
    @DisplayName("CA-08: GET de un reporte sin FINANCE_READ responde 403 sin llamar al servicio")
    void reportWithoutFinanceReadReturns403(String path) throws Exception {
        mockMvc.perform(get(path).with(usuario("FINANCE_WRITE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(reportService);
    }

    private RequestPostProcessor usuario(String... permisos) {
        Set<Permission> permissions = Arrays.stream(permisos)
                .map(nombre -> Permission.builder().name(nombre).build())
                .collect(Collectors.toSet());
        Role role = Role.builder().name("FINANZAS").permissions(permissions).build();
        AccessAccount account = AccessAccount.builder()
                .id(USER_ID)
                .email("ana@icesi.edu.co")
                .passwordHash("hash")
                .fullName("Ana Prueba")
                .status('A')
                .roles(Set.of(role))
                .build();
        UserDetails principal = new SecurityUser(account);
        return user(principal);
    }
}
