package com.icesi.mocks;

import com.icesi.exception.ValidationException;
import com.icesi.repository.ITransactionRepository;
import com.icesi.repository.projection.CategoryExpenseTotal;
import com.icesi.repository.projection.MonthTypeAmountTotal;
import com.icesi.service.impl.ReportServiceImpl;
import com.icesi.service.result.CategoryExpense;
import com.icesi.service.result.ExpenseDistribution;
import com.icesi.service.result.IncomeExpenseComparison;
import com.icesi.service.result.MonthlyIncomeExpense;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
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
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Bogota");
    private static final LocalDate OCTOBER_FIRST = LocalDate.of(2026, 10, 1);
    private static final LocalDate OCTOBER_LAST = LocalDate.of(2026, 10, 31);

    @Mock private ITransactionRepository transactionRepository;
    @InjectMocks private ReportServiceImpl service;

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
        YearMonth current = YearMonth.now(BUSINESS_ZONE);
        when(transactionRepository.sumExpensesByCategory(USER_ID, current.atDay(1), current.atEndOfMonth()))
                .thenReturn(List.of());

        ExpenseDistribution result = service.getExpenseDistribution(USER_ID, null, null);

        assertEquals(current.getMonthValue(), result.month());
        assertEquals(current.getYear(), result.year());
    }

    @Test
    @DisplayName("RN-13: distribución con solo el mes completa el año en curso")
    void distributionWithOnlyMonth() {
        int currentYear = YearMonth.now(BUSINESS_ZONE).getYear();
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
        int currentMonth = YearMonth.now(BUSINESS_ZONE).getMonthValue();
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
        int currentYear = YearMonth.now(BUSINESS_ZONE).getYear();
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

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }

    private static void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual));
    }

    private record CategoryRow(Long getCategoryId, String getCategoryName, BigDecimal getTotal)
            implements CategoryExpenseTotal {
    }

    private record MonthTypeRow(Integer getMonth, Character getType, BigDecimal getTotal)
            implements MonthTypeAmountTotal {
    }
}
