package com.icesi.mocks;

import com.icesi.exception.ValidationException;
import com.icesi.repository.IDebtRepository;
import com.icesi.repository.IPlanContributionRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.repository.projection.CategoryExpenseTotal;
import com.icesi.repository.projection.MonthAmountTotal;
import com.icesi.repository.projection.MonthTypeAmountTotal;
import com.icesi.repository.projection.UpcomingDebtView;
import com.icesi.service.IBudgetService;
import com.icesi.service.impl.ReportServiceImpl;
import com.icesi.service.result.BudgetAlertLevel;
import com.icesi.service.result.BudgetExecution;
import com.icesi.service.result.CategoryExpense;
import com.icesi.service.result.ExpenseDistribution;
import com.icesi.service.result.IncomeExpenseComparison;
import com.icesi.service.result.MonthlyIncomeExpense;
import com.icesi.service.result.MonthlySummary;
import com.icesi.service.result.MonthlySavings;
import com.icesi.service.result.SavingsEvolution;
import com.icesi.service.result.UpcomingDebt;
import com.icesi.util.BusinessClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Servicio de reportes: cálculos sobre las consultas agregadas")
class ReportServiceImplTest {

    private static final Long USER_ID = 2L;
    private static final LocalDate OCTOBER_FIRST = LocalDate.of(2026, 10, 1);
    private static final LocalDate OCTOBER_LAST = LocalDate.of(2026, 10, 31);

    @Mock private ITransactionRepository transactionRepository;
    @Mock private IPlanContributionRepository contributionRepository;
    @Mock private IDebtRepository debtRepository;
    @Mock private IBudgetService budgetService;
    @Spy private BusinessClock clock = clockAt("2026-03-15T03:00:00Z"); // 22:00 del 14 de marzo en Bogotá
    @InjectMocks private ReportServiceImpl service;

    private static BusinessClock clockAt(String utcInstant) {
        return new BusinessClock(Clock.fixed(Instant.parse(utcInstant), ZoneOffset.UTC));
    }

    @Test
    @DisplayName("CA-01 / RN-03 / RN-09: el resumen suma ingresos y gastos del mes en curso y calcula el balance")
    void summaryComputesTotalsForCurrentMonth() {
        YearMonth current = clock.currentMonth();
        LocalDate from = current.atDay(1);
        LocalDate to = current.atEndOfMonth();
        when(transactionRepository.sumAmountByTypeAndPeriod(USER_ID, 'I', from, to)).thenReturn(amount("900000.00"));
        when(transactionRepository.sumAmountByTypeAndPeriod(USER_ID, 'G', from, to)).thenReturn(amount("350000.50"));
        when(budgetService.getExecutions(USER_ID, current.getMonthValue(), current.getYear())).thenReturn(List.of());
        when(debtRepository.findPendingDueUntil(USER_ID, clock.today().plusDays(30)))
                .thenReturn(List.of());

        MonthlySummary result = service.getMonthlySummary(USER_ID);

        assertEquals(current.getMonthValue(), result.month());
        assertEquals(current.getYear(), result.year());
        assertEquals(new BigDecimal("900000.00"), result.totalIncome());
        assertEquals(new BigDecimal("350000.50"), result.totalExpense());
        assertEquals(new BigDecimal("549999.50"), result.balance());
    }

    @Test
    @DisplayName("CA-04 / CA-07: a las 22:00 de Bogotá el resumen es del mes de D y la ventana de deudas parte de D")
    void summaryUsesBusinessDayAtTenPmBogota() {
        YearMonth march = YearMonth.of(2026, 3);
        stubTotals(march, "0.00", "0.00");
        when(budgetService.getExecutions(USER_ID, 3, 2026)).thenReturn(List.of());
        when(debtRepository.findPendingDueUntil(USER_ID, LocalDate.of(2026, 4, 13))).thenReturn(List.of());

        MonthlySummary result = service.getMonthlySummary(USER_ID);

        assertEquals(3, result.month());
        assertEquals(2026, result.year());
    }

    @Test
    @DisplayName("CA-04 / CA-07: a las 23:30 del último día del mes en Bogotá el resumen sigue en ese mes")
    void summaryKeepsMonthUntilBogotaMidnight() {
        ReportServiceImpl atMonthEnd = new ReportServiceImpl(transactionRepository, contributionRepository,
                debtRepository, budgetService, clockAt("2026-04-01T04:30:00Z"));
        stubTotals(YearMonth.of(2026, 3), "0.00", "0.00");
        when(budgetService.getExecutions(USER_ID, 3, 2026)).thenReturn(List.of());
        when(debtRepository.findPendingDueUntil(USER_ID, LocalDate.of(2026, 4, 30))).thenReturn(List.of());

        MonthlySummary result = atMonthEnd.getMonthlySummary(USER_ID);

        assertEquals(3, result.month());
        assertEquals(2026, result.year());
    }

    @Test
    @DisplayName("CA-02 / RN-07: el resumen delega el estado de los presupuestos en IBudgetService con el mes en curso")
    void summaryDelegatesBudgets() {
        YearMonth current = clock.currentMonth();
        List<BudgetExecution> executions = List.of(new BudgetExecution(5L, 1L, "Alimentación",
                current.getMonthValue(), current.getYear(), amount("300000.00"), amount("120000.00"),
                amount("180000.00"), amount("40.00"), BudgetAlertLevel.OK, amount("0.00")));
        stubTotals(current, "0.00", "0.00");
        when(budgetService.getExecutions(USER_ID, current.getMonthValue(), current.getYear())).thenReturn(executions);
        when(debtRepository.findPendingDueUntil(USER_ID, clock.today().plusDays(30)))
                .thenReturn(List.of());

        MonthlySummary result = service.getMonthlySummary(USER_ID);

        assertEquals(executions, result.budgets());
        verify(budgetService).getExecutions(USER_ID, current.getMonthValue(), current.getYear());
    }

    @Test
    @DisplayName("CA-03 / CA-04 / RN-08: el resumen pide las deudas hasta hoy + 30 días y las mapea en el mismo orden")
    void summaryRequestsDebtsUntilThirtyDays() {
        YearMonth current = clock.currentMonth();
        LocalDate limit = clock.today().plusDays(30);
        stubTotals(current, "0.00", "0.00");
        when(budgetService.getExecutions(USER_ID, current.getMonthValue(), current.getYear())).thenReturn(List.of());
        when(debtRepository.findPendingDueUntil(USER_ID, limit)).thenReturn(List.of(
                new DebtRow(1L, "Carlos Ruiz", 'D', LocalDate.of(2026, 10, 15), amount("50000.00")),
                new DebtRow(3L, "Ana Gómez", 'A', LocalDate.of(2026, 11, 20), amount("120000.00"))));

        MonthlySummary result = service.getMonthlySummary(USER_ID);

        assertEquals(List.of(
                new UpcomingDebt(1L, "Carlos Ruiz", 'D', LocalDate.of(2026, 10, 15), amount("50000.00")),
                new UpcomingDebt(3L, "Ana Gómez", 'A', LocalDate.of(2026, 11, 20), amount("120000.00"))),
                result.upcomingDebts());
        verify(debtRepository).findPendingDueUntil(USER_ID, limit);
    }

    @Test
    @DisplayName("CA-05 / RN-10: el resumen sin datos devuelve totales 0.00 y listas vacías")
    void summaryWithoutData() {
        YearMonth current = clock.currentMonth();
        stubTotals(current, "0", "0");
        when(budgetService.getExecutions(USER_ID, current.getMonthValue(), current.getYear())).thenReturn(List.of());
        when(debtRepository.findPendingDueUntil(USER_ID, clock.today().plusDays(30)))
                .thenReturn(List.of());

        MonthlySummary result = service.getMonthlySummary(USER_ID);

        assertEquals(new BigDecimal("0.00"), result.totalIncome());
        assertEquals(new BigDecimal("0.00"), result.totalExpense());
        assertEquals(new BigDecimal("0.00"), result.balance());
        assertTrue(result.budgets().isEmpty());
        assertTrue(result.upcomingDebts().isEmpty());
    }

    @Test
    @DisplayName("CA-09 / CA-10 / RN-04: distribución con total, porcentajes de 2 decimales y orden por total y nombre")
    void distributionComputesTotalPercentagesAndOrder() {
        when(transactionRepository.sumExpensesByCategory(USER_ID, OCTOBER_FIRST, OCTOBER_LAST)).thenReturn(List.of(
                new CategoryRow(1L, "Transporte", amount("20000.00")),
                new CategoryRow(2L, "Alimentación", amount("40000.00")),
                new CategoryRow(3L, "Arriendo", amount("20000.00")),
                new CategoryRow(4L, "Ocio", amount("10000.00"))));

        ExpenseDistribution result = service.getExpenseDistribution(USER_ID, 10, 2026);

        assertEquals(10, result.month());
        assertEquals(2026, result.year());
        assertAmount("90000.00", result.totalExpense());
        List<CategoryExpense> categories = result.categories();
        assertEquals(List.of("Alimentación", "Arriendo", "Transporte", "Ocio"),
                categories.stream().map(CategoryExpense::categoryName).toList());
        assertEquals(new BigDecimal("44.44"), categories.get(0).percentage());
        assertEquals(new BigDecimal("22.22"), categories.get(1).percentage());
        assertEquals(new BigDecimal("22.22"), categories.get(2).percentage());
        assertEquals(new BigDecimal("11.11"), categories.get(3).percentage());
        assertEquals(2L, categories.get(0).categoryId());
        assertAmount("40000.00", categories.get(0).amount());
    }

    @Test
    @DisplayName("RN-10: el porcentaje redondea a 2 decimales con HALF_UP")
    void distributionRoundsHalfUp() {
        when(transactionRepository.sumExpensesByCategory(USER_ID, OCTOBER_FIRST, OCTOBER_LAST)).thenReturn(List.of(
                new CategoryRow(4L, "Gimnasio y Deporte", amount("99000.00")),
                new CategoryRow(1L, "Alimentación", amount("35000.00"))));

        ExpenseDistribution result = service.getExpenseDistribution(USER_ID, 10, 2026);

        assertEquals(new BigDecimal("73.88"), result.categories().get(0).percentage());
        assertEquals(new BigDecimal("26.12"), result.categories().get(1).percentage());
    }

    @Test
    @DisplayName("CA-13: distribución sin gastos devuelve total 0 y lista vacía sin dividir")
    void distributionWithoutExpenses() {
        when(transactionRepository.sumExpensesByCategory(USER_ID, OCTOBER_FIRST, OCTOBER_LAST)).thenReturn(List.of());

        ExpenseDistribution result = service.getExpenseDistribution(USER_ID, 10, 2026);

        assertEquals(new BigDecimal("0.00"), result.totalExpense());
        assertTrue(result.categories().isEmpty());
    }

    @Test
    @DisplayName("CA-14 / RN-09 / RN-13: distribución sin mes ni año usa el mes en curso de America/Bogota")
    void distributionDefaultsToCurrentMonth() {
        YearMonth current = clock.currentMonth();
        when(transactionRepository.sumExpensesByCategory(USER_ID, current.atDay(1), current.atEndOfMonth()))
                .thenReturn(List.of());

        ExpenseDistribution result = service.getExpenseDistribution(USER_ID, null, null);

        assertEquals(current.getMonthValue(), result.month());
        assertEquals(current.getYear(), result.year());
    }

    @Test
    @DisplayName("RN-13: distribución con solo el mes completa el año en curso")
    void distributionWithOnlyMonth() {
        int currentYear = clock.currentMonth().getYear();
        LocalDate from = LocalDate.of(currentYear, 2, 1);
        when(transactionRepository.sumExpensesByCategory(USER_ID, from, from.withDayOfMonth(from.lengthOfMonth())))
                .thenReturn(List.of());

        ExpenseDistribution result = service.getExpenseDistribution(USER_ID, 2, null);

        assertEquals(2, result.month());
        assertEquals(currentYear, result.year());
    }

    @Test
    @DisplayName("RN-13: distribución con solo el año completa el mes en curso")
    void distributionWithOnlyYear() {
        int currentMonth = clock.currentMonth().getMonthValue();
        YearMonth period = YearMonth.of(2025, currentMonth);
        when(transactionRepository.sumExpensesByCategory(USER_ID, period.atDay(1), period.atEndOfMonth()))
                .thenReturn(List.of());

        ExpenseDistribution result = service.getExpenseDistribution(USER_ID, null, 2025);

        assertEquals(currentMonth, result.month());
        assertEquals(2025, result.year());
    }

    @ParameterizedTest
    @CsvSource({"0, 2026, El mes debe estar entre 1 y 12.", "13, 2026, El mes debe estar entre 1 y 12.",
            "10, 26, El año debe tener 4 dígitos.", "10, 10000, El año debe tener 4 dígitos."})
    @DisplayName("CA-15: distribución con mes o año inválido lanza ValidationException sin consultar")
    void distributionRejectsInvalidPeriod(int month, int year, String message) {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> service.getExpenseDistribution(USER_ID, month, year));

        assertEquals(message, exception.getMessage());
        verifyNoInteractions(transactionRepository);
    }

    @Test
    @DisplayName("CA-17 / CA-18 / RN-05 / RN-11: comparación con 12 meses, 0 en meses vacíos y balance negativo")
    void comparisonBuildsTwelveMonths() {
        when(transactionRepository.sumAmountByMonthAndType(USER_ID, LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31))).thenReturn(List.of(
                new MonthTypeRow(3, 'I', amount("500000.00")),
                new MonthTypeRow(3, 'G', amount("200000.00")),
                new MonthTypeRow(7, 'G', amount("80000.50"))));

        IncomeExpenseComparison result = service.getIncomeExpenseComparison(USER_ID, 2026);

        assertEquals(2026, result.year());
        assertEquals(12, result.months().size());
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12),
                result.months().stream().map(MonthlyIncomeExpense::month).toList());
        MonthlyIncomeExpense march = result.months().get(2);
        assertAmount("500000.00", march.totalIncome());
        assertAmount("200000.00", march.totalExpense());
        assertAmount("300000.00", march.balance());
        MonthlyIncomeExpense july = result.months().get(6);
        assertAmount("0", july.totalIncome());
        assertAmount("-80000.50", july.balance());
        MonthlyIncomeExpense january = result.months().get(0);
        assertEquals(new BigDecimal("0.00"), january.totalIncome());
        assertEquals(new BigDecimal("0.00"), january.totalExpense());
        assertEquals(new BigDecimal("0.00"), january.balance());
    }

    @Test
    @DisplayName("CA-21 / RN-09: comparación sin año usa el año en curso")
    void comparisonDefaultsToCurrentYear() {
        int currentYear = clock.currentMonth().getYear();
        when(transactionRepository.sumAmountByMonthAndType(USER_ID, LocalDate.of(currentYear, 1, 1),
                LocalDate.of(currentYear, 12, 31))).thenReturn(List.of());

        IncomeExpenseComparison result = service.getIncomeExpenseComparison(USER_ID, null);

        assertEquals(currentYear, result.year());
        assertEquals(12, result.months().size());
        verify(transactionRepository).sumAmountByMonthAndType(USER_ID, LocalDate.of(currentYear, 1, 1),
                LocalDate.of(currentYear, 12, 31));
    }

    @ParameterizedTest
    @ValueSource(ints = {26, 999, 10000})
    @DisplayName("CA-22: comparación con año inválido lanza ValidationException sin consultar")
    void comparisonRejectsInvalidYear(int year) {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> service.getIncomeExpenseComparison(USER_ID, year));

        assertEquals("El año debe tener 4 dígitos.", exception.getMessage());
        verifyNoInteractions(transactionRepository);
    }

    @Test
    @DisplayName("CA-23 / CA-24 / RN-06 / RN-11: evolución suma el acumulado previo y los aportes mes a mes en 12 entradas")
    void savingsEvolutionAccumulatesMonthByMonth() {
        LocalDate yearFirst = LocalDate.of(2026, 1, 1);
        when(contributionRepository.sumActiveOwnBefore(USER_ID, yearFirst)).thenReturn(amount("50000.00"));
        when(contributionRepository.sumActiveOwnByMonth(USER_ID, yearFirst, LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(new MonthRow(3, amount("10000.00")), new MonthRow(10, amount("200000.50"))));

        SavingsEvolution result = service.getSavingsEvolution(USER_ID, 2026);

        assertEquals(2026, result.year());
        assertEquals(12, result.months().size());
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12),
                result.months().stream().map(MonthlySavings::month).toList());
        MonthlySavings january = result.months().get(0);
        assertEquals(new BigDecimal("0.00"), january.contributed());
        assertAmount("50000.00", january.accumulated());
        assertAmount("10000.00", result.months().get(2).contributed());
        assertAmount("60000.00", result.months().get(2).accumulated());
        assertAmount("60000.00", result.months().get(8).accumulated());
        assertAmount("200000.50", result.months().get(9).contributed());
        assertAmount("260000.50", result.months().get(9).accumulated());
        assertEquals(new BigDecimal("0.00"), result.months().get(11).contributed());
        assertAmount("260000.50", result.months().get(11).accumulated());
    }

    @Test
    @DisplayName("CA-27: evolución sin aportes devuelve 12 entradas en 0")
    void savingsEvolutionWithoutContributions() {
        LocalDate yearFirst = LocalDate.of(2026, 1, 1);
        when(contributionRepository.sumActiveOwnBefore(USER_ID, yearFirst)).thenReturn(BigDecimal.ZERO);
        when(contributionRepository.sumActiveOwnByMonth(USER_ID, yearFirst, LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of());

        SavingsEvolution result = service.getSavingsEvolution(USER_ID, 2026);

        assertEquals(12, result.months().size());
        result.months().forEach(month -> {
            assertEquals(new BigDecimal("0.00"), month.contributed());
            assertEquals(new BigDecimal("0.00"), month.accumulated());
        });
    }

    @Test
    @DisplayName("CA-28 / RN-09: evolución sin año usa el año en curso")
    void savingsEvolutionDefaultsToCurrentYear() {
        int currentYear = clock.currentMonth().getYear();
        LocalDate yearFirst = LocalDate.of(currentYear, 1, 1);
        when(contributionRepository.sumActiveOwnBefore(USER_ID, yearFirst)).thenReturn(BigDecimal.ZERO);
        when(contributionRepository.sumActiveOwnByMonth(USER_ID, yearFirst, LocalDate.of(currentYear, 12, 31)))
                .thenReturn(List.of());

        SavingsEvolution result = service.getSavingsEvolution(USER_ID, null);

        assertEquals(currentYear, result.year());
        assertEquals(12, result.months().size());
    }

    @ParameterizedTest
    @ValueSource(ints = {26, 999, 10000})
    @DisplayName("CA-28: evolución con año inválido lanza ValidationException sin consultar")
    void savingsEvolutionRejectsInvalidYear(int year) {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> service.getSavingsEvolution(USER_ID, year));

        assertEquals("El año debe tener 4 dígitos.", exception.getMessage());
        verifyNoInteractions(contributionRepository);
    }

    private void stubTotals(YearMonth period, String income, String expense) {
        when(transactionRepository.sumAmountByTypeAndPeriod(USER_ID, 'I', period.atDay(1), period.atEndOfMonth()))
                .thenReturn(amount(income));
        when(transactionRepository.sumAmountByTypeAndPeriod(USER_ID, 'G', period.atDay(1), period.atEndOfMonth()))
                .thenReturn(amount(expense));
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }

    private static void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual));
    }

    private record CategoryRow(Long getCategoryId, String getCategoryName, BigDecimal getTotal)
            implements CategoryExpenseTotal {
    }

    private record DebtRow(Long getDebtId, String getCounterparty, Character getType, LocalDate getDueDate,
                           BigDecimal getPendingAmount) implements UpcomingDebtView {
    }

    private record MonthRow(Integer getMonth, BigDecimal getTotal) implements MonthAmountTotal {
    }

    private record MonthTypeRow(Integer getMonth, Character getType, BigDecimal getTotal)
            implements MonthTypeAmountTotal {
    }
}
