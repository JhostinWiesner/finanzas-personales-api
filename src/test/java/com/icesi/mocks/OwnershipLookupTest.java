package com.icesi.mocks;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.repository.ICategoryRepository;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.service.OwnershipLookup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("OwnershipLookup: cuenta financiera propia y categoría visible")
class OwnershipLookupTest {

    private static final Long USER = 7L;

    @Mock
    private IFinancialAccountRepository financialAccountRepository;
    @Mock
    private ICategoryRepository categoryRepository;

    private OwnershipLookup lookup;

    @BeforeEach
    void setUp() {
        lookup = new OwnershipLookup(financialAccountRepository, categoryRepository);
    }

    // ---------- cuenta financiera propia ----------

    @Test
    @DisplayName("RN-01 / CA-02: una cuenta propia se devuelve")
    void ownAccountIsReturned() {
        FinancialAccount account = FinancialAccount.builder().id(10L).build();
        when(financialAccountRepository.findByIdAndAccessAccount_Id(10L, USER)).thenReturn(Optional.of(account));

        assertSame(account, lookup.ownFinancialAccount(USER, 10L));
        verify(financialAccountRepository).findByIdAndAccessAccount_Id(10L, USER);
        verifyNoMoreInteractions(financialAccountRepository, categoryRepository);
    }

    @Test
    @DisplayName("RN-01 / CA-01: una cuenta ajena o inexistente es un 404 con el mensaje de siempre")
    void foreignOrMissingAccountIsNotFound() {
        when(financialAccountRepository.findByIdAndAccessAccount_Id(10L, USER)).thenReturn(Optional.empty());

        EntityNotFoundException error = assertThrows(EntityNotFoundException.class,
                () -> lookup.ownFinancialAccount(USER, 10L));
        assertEquals("Cuenta financiera con ID 10 no encontrada.", error.getMessage());
    }

    @Test
    @DisplayName("CA-12: un id nulo, 0 o negativo de cuenta no se valida: consulta y responde 404, nunca 400")
    void nonPositiveAccountIdIsNotValidated() {
        for (Long id : new Long[]{null, 0L, -5L}) {
            when(financialAccountRepository.findByIdAndAccessAccount_Id(id, USER)).thenReturn(Optional.empty());

            EntityNotFoundException error = assertThrows(EntityNotFoundException.class,
                    () -> lookup.ownFinancialAccount(USER, id));
            assertEquals("Cuenta financiera con ID " + id + " no encontrada.", error.getMessage());
            verify(financialAccountRepository).findByIdAndAccessAccount_Id(id, USER);
        }
    }

    // ---------- categoría visible ----------

    @Test
    @DisplayName("RN-02 / CA-06: una categoría global o propia se devuelve")
    void globalAndOwnCategoriesAreReturned() {
        Category global = Category.builder().id(1L).build();
        Category own = Category.builder().id(2L).build();
        when(categoryRepository.findVisibleById(1L, USER)).thenReturn(Optional.of(global));
        when(categoryRepository.findVisibleById(2L, USER)).thenReturn(Optional.of(own));

        assertSame(global, lookup.visibleCategory(USER, 1L));
        assertSame(own, lookup.visibleCategory(USER, 2L));
    }

    @Test
    @DisplayName("RN-02 / CA-05: una categoría ajena o inexistente es un 404 con el mensaje de siempre")
    void foreignOrMissingCategoryIsNotFound() {
        when(categoryRepository.findVisibleById(3L, USER)).thenReturn(Optional.empty());

        EntityNotFoundException error = assertThrows(EntityNotFoundException.class,
                () -> lookup.visibleCategory(USER, 3L));
        assertEquals("Categoría con ID 3 no encontrada.", error.getMessage());
    }

    @Test
    @DisplayName("CA-12: un id nulo, 0 o negativo de categoría no se valida: consulta y responde 404, nunca 400")
    void nonPositiveCategoryIdIsNotValidated() {
        for (Long id : new Long[]{null, 0L, -5L}) {
            when(categoryRepository.findVisibleById(id, USER)).thenReturn(Optional.empty());

            EntityNotFoundException error = assertThrows(EntityNotFoundException.class,
                    () -> lookup.visibleCategory(USER, id));
            assertEquals("Categoría con ID " + id + " no encontrada.", error.getMessage());
        }
    }
}
