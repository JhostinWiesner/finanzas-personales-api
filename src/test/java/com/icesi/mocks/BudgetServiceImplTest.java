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
import com.icesi.service.impl.BudgetServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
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
    private ICategoryRepository categoryRepository;
    @Mock
    private IAccessAccountRepository accountRepository;

    @InjectMocks
    private BudgetServiceImpl service;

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
    @DisplayName("CA-13 / RN-13: update cambia solo el tope y deja categoría, mes y año")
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
    @DisplayName("CA-14 / RN-12: delete borra el presupuesto propio")
    void deleteRemovesOwnBudget() {
        Budget existing = buildBudget(10, 2026, "400000.00");
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.of(existing));

        service.delete(USER_ID, BUDGET_ID);

        verify(budgetRepository).delete(existing);
    }

    @Test
    @DisplayName("CA-15: delete de un presupuesto ajeno o inexistente lanza EntityNotFoundException")
    void deleteOfForeignBudgetThrows() {
        when(budgetRepository.findByIdAndAccessAccount_Id(BUDGET_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.delete(USER_ID, BUDGET_ID));
        verify(budgetRepository, never()).delete(any(Budget.class));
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
}
