package com.icesi.mocks;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Budget;
import com.icesi.model.Category;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IBudgetRepository;
import com.icesi.repository.ICategoryRepository;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.repository.projection.CategoryAmountTotal;
import com.icesi.service.OwnershipLookup;
import com.icesi.service.impl.BudgetServiceImpl;
import com.icesi.util.BusinessClock;
import com.icesi.service.result.BudgetAlertLevel;
import com.icesi.service.result.BudgetExecution;
import com.icesi.service.result.BudgetProposal;
import com.icesi.service.result.BudgetSuggestion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests para BudgetServiceImpl")
class BudgetServiceImplTest {

    private static final Long USER_ID = 2L;
    private static final Long CATEGORY_ID = 20L;
    private static final Long BUDGET_ID = 30L;

    @Mock
    private IBudgetRepository budgetRepository;
    @Mock
    private ITransactionRepository transactionRepository;
    @Mock
    private ICategoryRepository categoryRepository;
    @Mock
    private IAccessAccountRepository accountRepository;
    @Mock
    private IFinancialAccountRepository financialAccountRepository;

    /** 03:00Z = 22:00 del 14 de marzo de 2026 en Bogotá: UTC ya está en el día siguiente. */
    @Spy
    private BusinessClock clock = clockAt("2026-03-15T03:00:00Z");

    private BudgetServiceImpl service;

    @BeforeEach
    void setUpService() {
        service = new BudgetServiceImpl(budgetRepository, transactionRepository,
                new OwnershipLookup(financialAccountRepository, categoryRepository), accountRepository, clock);
    }

    private static BusinessClock clockAt(String utcInstant) {
        return new BusinessClock(Clock.fixed(Instant.parse(utcInstant), ZoneOffset.UTC));
    }

    @Test
    @DisplayName("CA-01 / CA-02: findAll consulta con los filtros de mes y año")
    void findAllWithFilters() {
        List<Budget> expected = List.of(buildBudget(10, 2026, "400000.00"));
        when(budgetRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(expected);

        List<Budget> result = service.findAll(USER_ID, 10, 2026);

        assertSame(expected, result);
        ArgumentCaptor<Specification<Budget>> captor = ArgumentCaptor.forClass(Specification.class);
        verify(budgetRepository).findAll(captor.capture(), any(Sort.class));
        assertNotNull(captor.getValue());
    }

    @Test
    @DisplayName("CA-01: findAll sin filtros consulta solo los presupuestos del usuario")
    void findAllWithoutFilters() {
        List<Budget> expected = List.of(buildBudget(10, 2026, "400000.00"), buildBudget(11, 2026, "300000.00"));
        when(budgetRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(expected);

        assertEquals(2, service.findAll(USER_ID, null, null).size());
    }

    @Test
    @DisplayName("CA-09: findAll rechaza un mes fuera de 1 a 12")
    void findAllRejectsInvalidMonth() {
        assertThrows(ValidationException.class, () -> service.findAll(USER_ID, 13, 2026));
        assertThrows(ValidationException.class, () -> service.findAll(USER_ID, 0, 2026));
        verifyNoInteractions(budgetRepository);
    }

    @Test
    @DisplayName("CA-09: findAll rechaza un año que no tiene 4 dígitos")
    void findAllRejectsInvalidYear() {
        assertThrows(ValidationException.class, () -> service.findAll(USER_ID, 10, 26));
        assertThrows(ValidationException.class, () -> service.findAll(USER_ID, 10, 10000));
        verifyNoInteractions(budgetRepository);
    }

    @Test
    @DisplayName("CA-03: findById devuelve el presupuesto propio")
    void findByIdReturnsOwnBudget() {
        Budget expected = buildBudget(10, 2026, "400000.00");
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.of(expected));

        assertSame(expected, service.findById(USER_ID, BUDGET_ID));
    }

    @Test
    @DisplayName("CA-04 / RN-01: findById de un presupuesto ajeno o inexistente lanza EntityNotFoundException")
    void findByIdOfForeignBudgetThrows() {
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.findById(USER_ID, BUDGET_ID));
    }

    @Test
    @DisplayName("CA-07: create con datos válidos asigna propietario y categoría y guarda")
    void createSavesWithOwnerAndCategory() {
        AccessAccount owner = buildOwner();
        Category category = buildCategory('G');
        Budget draft = buildDraft(10, 2026, "400000.00");
        when(categoryRepository.findVisibleById(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));
        when(budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(USER_ID, CATEGORY_ID, 10, 2026))
                .thenReturn(false);
        when(accountRepository.findById(USER_ID)).thenReturn(Optional.of(owner));
        when(budgetRepository.save(draft)).thenReturn(draft);

        Budget result = service.create(USER_ID, draft, CATEGORY_ID);

        assertSame(owner, result.getAccessAccount());
        assertSame(category, result.getCategory());
        assertEquals(0, new BigDecimal("400000.00").compareTo(result.getCapAmount()));
        verify(budgetRepository).save(draft);
    }

    @Test
    @DisplayName("CA-08 / RN-04: create con una categoría de ingreso lanza ValidationException y no guarda")
    void createWithIncomeCategoryThrows() {
        when(categoryRepository.findVisibleById(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(buildCategory('I')));

        assertThrows(ValidationException.class,
                () -> service.create(USER_ID, buildDraft(10, 2026, "400000.00"), CATEGORY_ID));
        verify(budgetRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-11 / RN-03: create con una categoría ajena o inexistente lanza EntityNotFoundException")
    void createWithForeignCategoryThrows() {
        when(categoryRepository.findVisibleById(CATEGORY_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> service.create(USER_ID, buildDraft(10, 2026, "400000.00"), CATEGORY_ID));
        verify(budgetRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-10 / RN-05: create duplicado para la misma categoría, mes y año lanza ConflictException")
    void createDuplicateThrows() {
        when(categoryRepository.findVisibleById(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(buildCategory('G')));
        when(budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(USER_ID, CATEGORY_ID, 10, 2026))
                .thenReturn(true);

        assertThrows(ConflictException.class,
                () -> service.create(USER_ID, buildDraft(10, 2026, "400000.00"), CATEGORY_ID));
        verify(budgetRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-38 / RN-14: create acepta un mes de un año pasado y uno de un año futuro")
    void createAcceptsPastAndFuturePeriods() {
        Category category = buildCategory('G');
        when(categoryRepository.findVisibleById(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));
        when(budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(any(), any(), any(), any()))
                .thenReturn(false);
        when(accountRepository.findById(USER_ID)).thenReturn(Optional.of(buildOwner()));
        when(budgetRepository.save(any(Budget.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Budget past = service.create(USER_ID, buildDraft(1, 2020, "1000.00"), CATEGORY_ID);
        Budget future = service.create(USER_ID, buildDraft(12, 2035, "1000.00"), CATEGORY_ID);

        assertEquals(2020, past.getYear());
        assertEquals(2035, future.getYear());
    }

    @Test
    @DisplayName("CA-13 / RN-07 / RN-13: update cambia solo el tope del presupuesto indicado y deja categoría, mes y año")
    void updateChangesOnlyTheCap() {
        Budget existing = buildBudget(10, 2026, "400000.00");
        Category category = existing.getCategory();
        Budget changes = Budget.builder().month(1).year(2030).capAmount(new BigDecimal("500000.00")).build();
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.of(existing));
        when(budgetRepository.save(existing)).thenReturn(existing);

        Budget result = service.update(USER_ID, BUDGET_ID, changes);

        assertEquals(0, new BigDecimal("500000.00").compareTo(result.getCapAmount()));
        assertEquals(10, result.getMonth());
        assertEquals(2026, result.getYear());
        assertSame(category, result.getCategory());
    }

    @Test
    @DisplayName("CA-15: update de un presupuesto ajeno o inexistente lanza EntityNotFoundException")
    void updateOfForeignBudgetThrows() {
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> service.update(USER_ID, BUDGET_ID, buildDraft(10, 2026, "500000.00")));
        verify(budgetRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-14 / RN-07 / RN-12: delete borra solo el presupuesto indicado y no toca movimientos ni otros meses")
    void deleteRemovesOwnBudget() {
        Budget existing = buildBudget(10, 2026, "400000.00");
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.of(existing));

        service.delete(USER_ID, BUDGET_ID);

        verify(budgetRepository).delete(existing);
        verify(budgetRepository, never()).deleteAll();
        verifyNoInteractions(transactionRepository);
    }

    @Test
    @DisplayName("CA-15: delete de un presupuesto ajeno o inexistente lanza EntityNotFoundException")
    void deleteOfForeignBudgetThrows() {
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.delete(USER_ID, BUDGET_ID));
        verify(budgetRepository, never()).delete(any(Budget.class));
    }

    @Test
    @DisplayName("CA-17 / RN-08 / RN-09: getExecution calcula consumido, disponible y porcentaje con 2 decimales sin guardar nada")
    void getExecutionWithExpenses() {
        Budget budget = buildBudget(10, 2026, "120000.00");
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.of(budget));
        when(transactionRepository.sumAmountByCategoryAndPeriod(USER_ID, CATEGORY_ID,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31))).thenReturn(new BigDecimal("99000.00"));

        BudgetExecution result = service.getExecution(USER_ID, BUDGET_ID);

        assertEquals(BUDGET_ID, result.budgetId());
        assertEquals(CATEGORY_ID, result.categoryId());
        assertEquals("Alimentación", result.categoryName());
        assertEquals(10, result.month());
        assertEquals(2026, result.year());
        assertAmount("120000.00", result.capAmount());
        assertAmount("99000.00", result.consumedAmount());
        assertAmount("21000.00", result.availableAmount());
        assertEquals(new BigDecimal("82.50"), result.percentage());
        verify(budgetRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-18: getExecution sin gastos devuelve consumido 0, disponible igual al tope y porcentaje 0.00")
    void getExecutionWithoutExpenses() {
        Budget budget = buildBudget(10, 2026, "400000.00");
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.of(budget));
        when(transactionRepository.sumAmountByCategoryAndPeriod(eq(USER_ID), eq(CATEGORY_ID), any(), any()))
                .thenReturn(BigDecimal.ZERO);

        BudgetExecution result = service.getExecution(USER_ID, BUDGET_ID);

        assertAmount("0", result.consumedAmount());
        assertAmount("400000.00", result.availableAmount());
        assertEquals(new BigDecimal("0.00"), result.percentage());
    }

    @Test
    @DisplayName("CA-19 / RN-15: getExecution por encima del tope da disponible negativo y porcentaje mayor que 100")
    void getExecutionAboveTheCap() {
        Budget budget = buildBudget(9, 2026, "5000.00");
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.of(budget));
        when(transactionRepository.sumAmountByCategoryAndPeriod(eq(USER_ID), eq(CATEGORY_ID), any(), any()))
                .thenReturn(new BigDecimal("10000.00"));

        BudgetExecution result = service.getExecution(USER_ID, BUDGET_ID);

        assertAmount("-5000.00", result.availableAmount());
        assertEquals(new BigDecimal("200.00"), result.percentage());
    }

    @Test
    @DisplayName("CA-24 / RN-07: sin gastos el nivel es OK y el exceso 0.00")
    void alertLevelOkWithoutExpenses() {
        BudgetExecution result = executionOf("100000.00", "0");

        assertEquals(BudgetAlertLevel.OK, result.alertLevel());
        assertEquals(new BigDecimal("0.00"), result.exceededAmount());
    }

    @Test
    @DisplayName("CA-21 / RN-07: 79,996 % del tope es OK aunque el porcentaje se muestre como 80.00")
    void alertLevelUsesExactPercentageBelowThreshold() {
        BudgetExecution result = executionOf("100000.00", "79996.00");

        assertEquals(new BigDecimal("80.00"), result.percentage());
        assertEquals(BudgetAlertLevel.OK, result.alertLevel());
        assertEquals(new BigDecimal("0.00"), result.exceededAmount());
    }

    @Test
    @DisplayName("CA-21 / RN-07: exactamente el 80 % del tope es NEAR")
    void alertLevelNearAtThreshold() {
        BudgetExecution result = executionOf("100000.00", "80000.00");

        assertEquals(BudgetAlertLevel.NEAR, result.alertLevel());
        assertEquals(new BigDecimal("0.00"), result.exceededAmount());
    }

    @Test
    @DisplayName("CA-23 / RN-07 / RN-08: un consumido igual al tope es NEAR con exceso 0.00")
    void alertLevelNearWhenEqualToCap() {
        BudgetExecution result = executionOf("100000.00", "100000.00");

        assertEquals(BudgetAlertLevel.NEAR, result.alertLevel());
        assertEquals(new BigDecimal("0.00"), result.exceededAmount());
    }

    @Test
    @DisplayName("CA-22 / RN-07 / RN-08: un consumido mayor que el tope es EXCEEDED y el exceso es la diferencia")
    void alertLevelExceededAboveCap() {
        BudgetExecution result = executionOf("8000.00", "10000.00");

        assertEquals(BudgetAlertLevel.EXCEEDED, result.alertLevel());
        assertEquals(new BigDecimal("2000.00"), result.exceededAmount());
    }

    @Test
    @DisplayName("RN-08: el exceso se devuelve con 2 decimales aunque el tope o el consumido no los traigan")
    void exceededAmountHasTwoDecimals() {
        BudgetExecution result = executionOf("8000", "8000.5");

        assertEquals(BudgetAlertLevel.EXCEEDED, result.alertLevel());
        assertEquals(new BigDecimal("0.50"), result.exceededAmount());
    }

    @Test
    @DisplayName("RN-15: el porcentaje se redondea a 2 decimales hacia arriba en la mitad")
    void percentageIsRoundedHalfUp() {
        Budget budget = buildBudget(10, 2026, "3.00");
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.of(budget));
        when(transactionRepository.sumAmountByCategoryAndPeriod(eq(USER_ID), eq(CATEGORY_ID), any(), any()))
                .thenReturn(new BigDecimal("1.00"))
                .thenReturn(new BigDecimal("2.00"));

        assertEquals(new BigDecimal("33.33"), service.getExecution(USER_ID, BUDGET_ID).percentage());
        assertEquals(new BigDecimal("66.67"), service.getExecution(USER_ID, BUDGET_ID).percentage());
    }

    @Test
    @DisplayName("CA-20 / RN-09: getExecution consulta del día 1 al último día de cada mes (28, 29, 30 y 31 días)")
    void getExecutionUsesTheWholeMonth() {
        assertMonthRange(2, 2026, LocalDate.of(2026, 2, 28));
        assertMonthRange(2, 2028, LocalDate.of(2028, 2, 29));
        assertMonthRange(4, 2026, LocalDate.of(2026, 4, 30));
        assertMonthRange(10, 2026, LocalDate.of(2026, 10, 31));
    }

    @Test
    @DisplayName("CA-21: getExecution de un presupuesto ajeno o inexistente lanza EntityNotFoundException")
    void getExecutionOfForeignBudgetThrows() {
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.getExecution(USER_ID, BUDGET_ID));
        verifyNoInteractions(transactionRepository);
    }

    @Test
    @DisplayName("CA-23 / CA-25 / RN-17: getExecutions usa una sola consulta agrupada y cada entrada trae su propio nivel de alerta")
    void getExecutionsUsesGroupedQuery() {
        Budget food = buildBudgetOf(1L, 20L, "Alimentación", "400000.00");
        Budget gym = buildBudgetOf(2L, 21L, "Gimnasio y Deporte", "120000.00");
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, 10, 2026))
                .thenReturn(List.of(food, gym));
        when(transactionRepository.sumAmountByCategoriesAndPeriod(eq(USER_ID), any(Collection.class),
                eq(LocalDate.of(2026, 10, 1)), eq(LocalDate.of(2026, 10, 31))))
                .thenReturn(List.of(total(20L, "35000.00"), total(21L, "99000.00")));

        List<BudgetExecution> result = service.getExecutions(USER_ID, 10, 2026);

        assertEquals(2, result.size());
        assertAmount("35000.00", result.get(0).consumedAmount());
        assertEquals(new BigDecimal("8.75"), result.get(0).percentage());
        assertAmount("99000.00", result.get(1).consumedAmount());
        assertEquals(new BigDecimal("82.50"), result.get(1).percentage());
        assertEquals(BudgetAlertLevel.OK, result.get(0).alertLevel());
        assertEquals(BudgetAlertLevel.NEAR, result.get(1).alertLevel());
        verify(transactionRepository, never()).sumAmountByCategoryAndPeriod(any(), any(), any(), any());
    }

    @Test
    @DisplayName("CA-18 / RN-17: getExecutions asigna 0 a la categoría sin gastos")
    void getExecutionsAssignsZeroToCategoryWithoutExpenses() {
        Budget food = buildBudgetOf(1L, 20L, "Alimentación", "400000.00");
        Budget gym = buildBudgetOf(2L, 21L, "Gimnasio y Deporte", "120000.00");
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, 10, 2026))
                .thenReturn(List.of(food, gym));
        when(transactionRepository.sumAmountByCategoriesAndPeriod(eq(USER_ID), any(Collection.class), any(), any()))
                .thenReturn(List.of(total(20L, "35000.00")));

        List<BudgetExecution> result = service.getExecutions(USER_ID, 10, 2026);

        assertAmount("0", result.get(1).consumedAmount());
        assertAmount("120000.00", result.get(1).availableAmount());
        assertEquals(new BigDecimal("0.00"), result.get(1).percentage());
    }

    @Test
    @DisplayName("RN-17: getExecutions ordena las entradas por nombre de categoría")
    void getExecutionsAreOrderedByCategoryName() {
        Budget transport = buildBudgetOf(1L, 22L, "Transporte", "100000.00");
        Budget gym = buildBudgetOf(2L, 21L, "Gimnasio y Deporte", "120000.00");
        Budget food = buildBudgetOf(3L, 20L, "Alimentación", "400000.00");
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, 10, 2026))
                .thenReturn(List.of(transport, gym, food));
        when(transactionRepository.sumAmountByCategoriesAndPeriod(eq(USER_ID), any(Collection.class), any(), any()))
                .thenReturn(List.of());

        List<BudgetExecution> result = service.getExecutions(USER_ID, 10, 2026);

        assertEquals(List.of("Alimentación", "Gimnasio y Deporte", "Transporte"),
                result.stream().map(BudgetExecution::categoryName).toList());
    }

    @Test
    @DisplayName("CA-24: getExecutions de un mes sin presupuestos devuelve lista vacía sin consultar movimientos")
    void getExecutionsOfEmptyMonth() {
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, 12, 2026)).thenReturn(List.of());

        assertTrue(service.getExecutions(USER_ID, 12, 2026).isEmpty());
        verifyNoInteractions(transactionRepository);
    }

    @Test
    @DisplayName("CA-25: getExecutions sin mes ni año usa el mes y el año en curso")
    void getExecutionsDefaultsToCurrentMonth() {
        YearMonth current = clock.currentMonth();
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, current.getMonthValue(), current.getYear()))
                .thenReturn(List.of());

        assertTrue(service.getExecutions(USER_ID, null, null).isEmpty());
        verify(budgetRepository).findByAccessAccount_IdAndMonthAndYear(USER_ID, current.getMonthValue(), current.getYear());
    }

    @Test
    @DisplayName("CA-04 / CA-07: getExecutions sin mes ni año a las 23:30 del último día del mes en Bogotá usa ese mes")
    void getExecutionsKeepsMonthUntilBogotaMidnight() {
        BudgetServiceImpl atMonthEnd = new BudgetServiceImpl(budgetRepository, transactionRepository,
                new OwnershipLookup(financialAccountRepository, categoryRepository), accountRepository,
                clockAt("2026-04-01T04:30:00Z"));
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, 3, 2026)).thenReturn(List.of());

        assertTrue(atMonthEnd.getExecutions(USER_ID, null, null).isEmpty());

        verify(budgetRepository).findByAccessAccount_IdAndMonthAndYear(USER_ID, 3, 2026);
    }

    @Test
    @DisplayName("CA-25: getExecutions con solo el mes completa el año en curso")
    void getExecutionsWithOnlyMonthUsesCurrentYear() {
        YearMonth current = clock.currentMonth();
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, 3, current.getYear()))
                .thenReturn(List.of());

        service.getExecutions(USER_ID, 3, null);

        verify(budgetRepository).findByAccessAccount_IdAndMonthAndYear(USER_ID, 3, current.getYear());
    }

    @Test
    @DisplayName("CA-25: getExecutions con solo el año completa el mes en curso")
    void getExecutionsWithOnlyYearUsesCurrentMonth() {
        YearMonth current = clock.currentMonth();
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, current.getMonthValue(), 2030))
                .thenReturn(List.of());

        service.getExecutions(USER_ID, null, 2030);

        verify(budgetRepository).findByAccessAccount_IdAndMonthAndYear(USER_ID, current.getMonthValue(), 2030);
    }

    @Test
    @DisplayName("CA-09: getExecutions rechaza un mes o un año fuera de rango sin consultar")
    void getExecutionsRejectsInvalidPeriod() {
        assertThrows(ValidationException.class, () -> service.getExecutions(USER_ID, 13, 2026));
        assertThrows(ValidationException.class, () -> service.getExecutions(USER_ID, 10, 26));
        verifyNoInteractions(budgetRepository, transactionRepository);
    }

    @Test
    @DisplayName("CA-26 / RN-10: getSuggestions de un mes sin presupuestos propone los del mes anterior y no guarda")
    void getSuggestionsFromPreviousMonth() {
        Budget food = buildBudgetOf(1L, 20L, "Alimentación", "400000.00");
        Budget gym = buildBudgetOf(2L, 21L, "Gimnasio y Deporte", "120000.00");
        when(budgetRepository.existsByAccessAccount_IdAndMonthAndYear(USER_ID, 11, 2026)).thenReturn(false);
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, 10, 2026))
                .thenReturn(List.of(food, gym));

        List<BudgetSuggestion> result = service.getSuggestions(USER_ID, 11, 2026);

        assertEquals(2, result.size());
        assertEquals(20L, result.get(0).categoryId());
        assertEquals("Alimentación", result.get(0).categoryName());
        assertAmount("400000.00", result.get(0).capAmount());
        assertEquals(21L, result.get(1).categoryId());
        assertAmount("120000.00", result.get(1).capAmount());
        verify(budgetRepository, never()).save(any());
        verify(budgetRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("CA-27 / RN-16: getSuggestions con el mes ya presupuestado devuelve lista vacía sin mirar el mes anterior")
    void getSuggestionsOfAlreadyBudgetedMonth() {
        when(budgetRepository.existsByAccessAccount_IdAndMonthAndYear(USER_ID, 11, 2026)).thenReturn(true);

        assertTrue(service.getSuggestions(USER_ID, 11, 2026).isEmpty());
        verify(budgetRepository, never()).findByAccessAccount_IdAndMonthAndYear(any(), any(), any());
    }

    @Test
    @DisplayName("CA-28: getSuggestions con el mes anterior sin presupuestos devuelve lista vacía")
    void getSuggestionsWithEmptyPreviousMonth() {
        when(budgetRepository.existsByAccessAccount_IdAndMonthAndYear(USER_ID, 11, 2026)).thenReturn(false);
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, 10, 2026)).thenReturn(List.of());

        assertTrue(service.getSuggestions(USER_ID, 11, 2026).isEmpty());
    }

    @Test
    @DisplayName("CA-29: getSuggestions de enero toma diciembre del año anterior")
    void getSuggestionsOfJanuaryUsesPreviousDecember() {
        when(budgetRepository.existsByAccessAccount_IdAndMonthAndYear(USER_ID, 1, 2027)).thenReturn(false);
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, 12, 2026))
                .thenReturn(List.of(buildBudgetOf(1L, 20L, "Alimentación", "400000.00")));

        List<BudgetSuggestion> result = service.getSuggestions(USER_ID, 1, 2027);

        assertEquals(1, result.size());
        verify(budgetRepository).findByAccessAccount_IdAndMonthAndYear(USER_ID, 12, 2026);
    }

    @Test
    @DisplayName("RN-16 / C-05: getSuggestions omite la categoría que el usuario no puede ver")
    void getSuggestionsOmitsInvisibleCategory() {
        Budget visible = buildBudgetOf(1L, 20L, "Alimentación", "400000.00");
        Budget foreign = buildBudgetOf(2L, 21L, "Categoría ajena", "100000.00");
        foreign.getCategory().setAccessAccount(AccessAccount.builder().id(99L).build());
        Budget own = buildBudgetOf(3L, 22L, "Categoría propia", "50000.00");
        own.getCategory().setAccessAccount(buildOwner());
        when(budgetRepository.existsByAccessAccount_IdAndMonthAndYear(USER_ID, 11, 2026)).thenReturn(false);
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, 10, 2026))
                .thenReturn(List.of(visible, foreign, own));

        List<BudgetSuggestion> result = service.getSuggestions(USER_ID, 11, 2026);

        assertEquals(List.of("Alimentación", "Categoría propia"),
                result.stream().map(BudgetSuggestion::categoryName).toList());
    }

    @Test
    @DisplayName("C-08: getSuggestions ordena las propuestas por nombre de categoría")
    void getSuggestionsAreOrderedByCategoryName() {
        when(budgetRepository.existsByAccessAccount_IdAndMonthAndYear(USER_ID, 11, 2026)).thenReturn(false);
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, 10, 2026)).thenReturn(List.of(
                buildBudgetOf(1L, 22L, "Transporte", "100000.00"),
                buildBudgetOf(2L, 20L, "Alimentación", "400000.00")));

        assertEquals(List.of("Alimentación", "Transporte"),
                service.getSuggestions(USER_ID, 11, 2026).stream().map(BudgetSuggestion::categoryName).toList());
    }

    @Test
    @DisplayName("C-09: getSuggestions sin mes ni año usa el mes en curso y sugiere desde el anterior")
    void getSuggestionsDefaultsToCurrentMonth() {
        YearMonth current = clock.currentMonth();
        YearMonth previous = current.minusMonths(1);
        when(budgetRepository.existsByAccessAccount_IdAndMonthAndYear(USER_ID, current.getMonthValue(), current.getYear()))
                .thenReturn(false);
        when(budgetRepository.findByAccessAccount_IdAndMonthAndYear(USER_ID, previous.getMonthValue(), previous.getYear()))
                .thenReturn(List.of());

        assertTrue(service.getSuggestions(USER_ID, null, null).isEmpty());
        verify(budgetRepository).findByAccessAccount_IdAndMonthAndYear(
                USER_ID, previous.getMonthValue(), previous.getYear());
    }

    @Test
    @DisplayName("CA-09: getSuggestions rechaza un mes fuera de rango sin consultar")
    void getSuggestionsRejectsInvalidPeriod() {
        assertThrows(ValidationException.class, () -> service.getSuggestions(USER_ID, 13, 2026));
        verifyNoInteractions(budgetRepository);
    }

    @Test
    @DisplayName("CA-31: confirmSuggestions válido crea los presupuestos del mes con dueño y categoría")
    void confirmSuggestionsCreatesTheBudgets() {
        AccessAccount owner = buildOwner();
        Category food = Category.builder().id(20L).name("Alimentación").type('G').build();
        Category gym = Category.builder().id(21L).name("Gimnasio y Deporte").type('G').build();
        when(accountRepository.findById(USER_ID)).thenReturn(Optional.of(owner));
        when(categoryRepository.findVisibleById(20L, USER_ID)).thenReturn(Optional.of(food));
        when(categoryRepository.findVisibleById(21L, USER_ID)).thenReturn(Optional.of(gym));
        when(budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(any(), any(), any(), any()))
                .thenReturn(false);
        when(budgetRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<Budget> result = service.confirmSuggestions(USER_ID, 11, 2026, List.of(
                new BudgetProposal(20L, new BigDecimal("450000.00")),
                new BudgetProposal(21L, new BigDecimal("130000.00"))));

        assertEquals(2, result.size());
        assertSame(owner, result.get(0).getAccessAccount());
        assertSame(food, result.get(0).getCategory());
        assertEquals(11, result.get(0).getMonth());
        assertEquals(2026, result.get(0).getYear());
        assertAmount("450000.00", result.get(0).getCapAmount());
        assertSame(gym, result.get(1).getCategory());
        assertAmount("130000.00", result.get(1).getCapAmount());
    }

    @Test
    @DisplayName("CA-32: confirmSuggestions guarda solo las propuestas enviadas y con los topes enviados")
    void confirmSuggestionsSavesOnlyWhatWasSent() {
        Category gym = Category.builder().id(21L).name("Gimnasio y Deporte").type('G').build();
        when(accountRepository.findById(USER_ID)).thenReturn(Optional.of(buildOwner()));
        when(categoryRepository.findVisibleById(21L, USER_ID)).thenReturn(Optional.of(gym));
        when(budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(USER_ID, 21L, 11, 2026))
                .thenReturn(false);
        when(budgetRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<Budget> result = service.confirmSuggestions(USER_ID, 11, 2026,
                List.of(new BudgetProposal(21L, new BigDecimal("90000.00"))));

        assertEquals(1, result.size());
        assertAmount("90000.00", result.get(0).getCapAmount());
        verify(categoryRepository, never()).findVisibleById(eq(20L), any());
    }

    @Test
    @DisplayName("CA-39 / RN-18: confirmSuggestions acepta una categoría de gasto que no estaba en el mes anterior (C-10)")
    void confirmSuggestionsAcceptsCategoryNotInPreviousMonth() {
        Category transport = Category.builder().id(22L).name("Transporte").type('G').build();
        when(accountRepository.findById(USER_ID)).thenReturn(Optional.of(buildOwner()));
        when(categoryRepository.findVisibleById(22L, USER_ID)).thenReturn(Optional.of(transport));
        when(budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(USER_ID, 22L, 11, 2026))
                .thenReturn(false);
        when(budgetRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        List<Budget> result = service.confirmSuggestions(USER_ID, 11, 2026,
                List.of(new BudgetProposal(22L, new BigDecimal("70000.00"))));

        assertEquals(1, result.size());
        verify(budgetRepository, never()).findByAccessAccount_IdAndMonthAndYear(any(), any(), any());
    }

    @Test
    @DisplayName("CA-33 / RN-11: confirmSuggestions con una categoría de ingreso lanza ValidationException y no guarda nada")
    void confirmSuggestionsWithIncomeCategoryThrows() {
        Category food = Category.builder().id(20L).name("Alimentación").type('G').build();
        Category salary = Category.builder().id(23L).name("Nómina").type('I').build();
        when(accountRepository.findById(USER_ID)).thenReturn(Optional.of(buildOwner()));
        when(categoryRepository.findVisibleById(20L, USER_ID)).thenReturn(Optional.of(food));
        when(categoryRepository.findVisibleById(23L, USER_ID)).thenReturn(Optional.of(salary));
        when(budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(USER_ID, 20L, 11, 2026))
                .thenReturn(false);

        assertThrows(ValidationException.class, () -> service.confirmSuggestions(USER_ID, 11, 2026, List.of(
                new BudgetProposal(20L, new BigDecimal("450000.00")),
                new BudgetProposal(23L, new BigDecimal("100.00")))));
        verify(budgetRepository, never()).saveAll(any());
        verify(budgetRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-33 / RN-11: confirmSuggestions con una categoría ajena lanza EntityNotFoundException y no guarda nada")
    void confirmSuggestionsWithForeignCategoryThrows() {
        when(accountRepository.findById(USER_ID)).thenReturn(Optional.of(buildOwner()));
        when(categoryRepository.findVisibleById(99L, USER_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.confirmSuggestions(USER_ID, 11, 2026,
                List.of(new BudgetProposal(99L, new BigDecimal("1000.00")))));
        verify(budgetRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("CA-34 / RN-11: confirmSuggestions con un presupuesto ya existente lanza ConflictException y no guarda nada")
    void confirmSuggestionsWithExistingBudgetThrows() {
        Category food = Category.builder().id(20L).name("Alimentación").type('G').build();
        Category gym = Category.builder().id(21L).name("Gimnasio y Deporte").type('G').build();
        when(accountRepository.findById(USER_ID)).thenReturn(Optional.of(buildOwner()));
        when(categoryRepository.findVisibleById(20L, USER_ID)).thenReturn(Optional.of(food));
        when(categoryRepository.findVisibleById(21L, USER_ID)).thenReturn(Optional.of(gym));
        when(budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(USER_ID, 20L, 11, 2026))
                .thenReturn(false);
        when(budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(USER_ID, 21L, 11, 2026))
                .thenReturn(true);

        assertThrows(ConflictException.class, () -> service.confirmSuggestions(USER_ID, 11, 2026, List.of(
                new BudgetProposal(20L, new BigDecimal("450000.00")),
                new BudgetProposal(21L, new BigDecimal("130000.00")))));
        verify(budgetRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("CA-34: confirmSuggestions con una categoría repetida en la lista lanza ConflictException")
    void confirmSuggestionsWithRepeatedCategoryThrows() {
        Category food = Category.builder().id(20L).name("Alimentación").type('G').build();
        when(accountRepository.findById(USER_ID)).thenReturn(Optional.of(buildOwner()));
        when(categoryRepository.findVisibleById(20L, USER_ID)).thenReturn(Optional.of(food));
        when(budgetRepository.existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(USER_ID, 20L, 11, 2026))
                .thenReturn(false);

        assertThrows(ConflictException.class, () -> service.confirmSuggestions(USER_ID, 11, 2026, List.of(
                new BudgetProposal(20L, new BigDecimal("450000.00")),
                new BudgetProposal(20L, new BigDecimal("500000.00")))));
        verify(budgetRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("CA-09: confirmSuggestions rechaza un mes fuera de rango sin consultar")
    void confirmSuggestionsRejectsInvalidPeriod() {
        assertThrows(ValidationException.class, () -> service.confirmSuggestions(USER_ID, 13, 2026,
                List.of(new BudgetProposal(20L, new BigDecimal("1000.00")))));
        verifyNoInteractions(budgetRepository, categoryRepository, accountRepository);
    }

    private void assertMonthRange(int month, int year, LocalDate lastDay) {
        Budget budget = buildBudget(month, year, "100000.00");
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.of(budget));
        when(transactionRepository.sumAmountByCategoryAndPeriod(eq(USER_ID), eq(CATEGORY_ID), any(), any()))
                .thenReturn(BigDecimal.ZERO);

        service.getExecution(USER_ID, BUDGET_ID);

        verify(transactionRepository).sumAmountByCategoryAndPeriod(
                USER_ID, CATEGORY_ID, LocalDate.of(year, month, 1), lastDay);
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Se esperaba " + expected + " y se obtuvo " + actual);
    }

    private CategoryAmountTotal total(Long categoryId, String amount) {
        return new CategoryAmountTotal() {
            @Override
            public Long getCategoryId() {
                return categoryId;
            }

            @Override
            public BigDecimal getTotal() {
                return new BigDecimal(amount);
            }
        };
    }

    private Budget buildBudgetOf(Long id, Long categoryId, String categoryName, String cap) {
        return Budget.builder()
                .id(id)
                .accessAccount(buildOwner())
                .category(Category.builder().id(categoryId).name(categoryName).type('G').build())
                .month(10)
                .year(2026)
                .capAmount(new BigDecimal(cap))
                .build();
    }

    private AccessAccount buildOwner() {
        return AccessAccount.builder().id(USER_ID).email("laura.perez@icesi.edu.co").build();
    }

    private Category buildCategory(char type) {
        return Category.builder().id(CATEGORY_ID).name("Alimentación").type(type).build();
    }

    private Budget buildDraft(int month, int year, String cap) {
        return Budget.builder().month(month).year(year).capAmount(new BigDecimal(cap)).build();
    }

    private Budget buildBudget(int month, int year, String cap) {
        return Budget.builder()
                .id(BUDGET_ID)
                .accessAccount(buildOwner())
                .category(buildCategory('G'))
                .month(month)
                .year(year)
                .capAmount(new BigDecimal(cap))
                .build();
    }

    private BudgetExecution executionOf(String cap, String consumed) {
        Budget budget = buildBudget(10, 2026, cap);
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.of(budget));
        when(transactionRepository.sumAmountByCategoryAndPeriod(eq(USER_ID), eq(CATEGORY_ID), any(), any()))
                .thenReturn(new BigDecimal(consumed));
        return service.getExecution(USER_ID, BUDGET_ID);
    }
}
