package com.icesi.mocks;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IBudgetRepository;
import com.icesi.repository.ICategoryRepository;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.IRecurringTransactionRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.service.OwnershipLookup;
import com.icesi.service.impl.CategoryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests para CategoryServiceImpl")
class CategoryServiceImplTest {

    private static final Long USER_ID = 7L;
    private static final Long CATEGORY_ID = 21L;

    @Mock
    private ICategoryRepository categoryRepository;
    @Mock
    private IAccessAccountRepository accessAccountRepository;
    @Mock
    private ITransactionRepository transactionRepository;
    @Mock
    private IRecurringTransactionRepository recurringRepository;
    @Mock
    private IBudgetRepository budgetRepository;

    @Mock
    private IFinancialAccountRepository financialAccountRepository;

    private CategoryServiceImpl service;

    @BeforeEach
    void setUpService() {
        service = new CategoryServiceImpl(categoryRepository, accessAccountRepository, transactionRepository, recurringRepository,
                budgetRepository, new OwnershipLookup(financialAccountRepository, categoryRepository));
    }

    private final AccessAccount user = AccessAccount.builder().id(USER_ID).build();

    private Category category(Long id, AccessAccount owner, String name, char type) {
        return Category.builder().id(id).accessAccount(owner).name(name).type(type).build();
    }

    private Category input(String name, char type) {
        return Category.builder().name(name).type(type).build();
    }

    private void givenVisible(Category category) {
        when(categoryRepository.findVisibleById(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));
    }

    private void givenOwnerLookup() {
        when(accessAccountRepository.findById(USER_ID)).thenReturn(Optional.of(user));
    }

    private void givenSaveReturnsArgument() {
        when(categoryRepository.save(any(Category.class))).thenAnswer(i -> i.getArgument(0));
    }

    // ---- findAll / findById ----

    @Test
    @DisplayName("CA-41: findAll sin tipo usa findVisible")
    void findAllWithoutType() {
        List<Category> all = List.of(category(1L, null, "Global", 'G'));
        when(categoryRepository.findVisible(USER_ID)).thenReturn(all);

        assertEquals(all, service.findAll(USER_ID, null));
    }

    @Test
    @DisplayName("CA-42: findAll con tipo I o G usa findVisibleByType")
    void findAllWithType() {
        List<Category> income = List.of(category(1L, null, "Nómina", 'I'));
        List<Category> expense = List.of(category(2L, null, "Transporte", 'G'));
        when(categoryRepository.findVisibleByType(USER_ID, 'I')).thenReturn(income);
        when(categoryRepository.findVisibleByType(USER_ID, 'G')).thenReturn(expense);

        assertEquals(income, service.findAll(USER_ID, 'I'));
        assertEquals(expense, service.findAll(USER_ID, 'G'));
    }

    @Test
    @DisplayName("CA-42: findAll con tipo X lanza ValidationException")
    void findAllInvalidType() {
        assertThrows(ValidationException.class, () -> service.findAll(USER_ID, 'X'));
    }

    @Test
    @DisplayName("CA-43 / CA-44 / RN-17: findById devuelve global o propia; ajena → EntityNotFoundException")
    void findById() {
        Category global = category(1L, null, "Global", 'G');
        Category own = category(2L, user, "Propia", 'G');
        when(categoryRepository.findVisibleById(1L, USER_ID)).thenReturn(Optional.of(global));
        when(categoryRepository.findVisibleById(2L, USER_ID)).thenReturn(Optional.of(own));
        when(categoryRepository.findVisibleById(5L, USER_ID)).thenReturn(Optional.empty());

        assertSame(global, service.findById(USER_ID, 1L));
        assertSame(own, service.findById(USER_ID, 2L));
        assertThrows(EntityNotFoundException.class, () -> service.findById(USER_ID, 5L));
    }

    // ---- create ----

    @Test
    @DisplayName("CA-46: create propia válida asigna al usuario como propietario y recorta el nombre")
    void createOwn() {
        givenOwnerLookup();
        givenSaveReturnsArgument();

        Category result = service.create(USER_ID, false, true, false, input("  Mascotas  ", 'G'));

        assertEquals("Mascotas", result.getName());
        assertSame(user, result.getAccessAccount());
    }

    @Test
    @DisplayName("CA-48 / CA-63: create propia con nombre repetido entre las propias (otra capitalización) → ConflictException")
    void createOwnDuplicateAmongOwn() {
        when(categoryRepository.existsByAccessAccount_IdAndNameIgnoreCase(USER_ID, "mascotas")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.create(USER_ID, false, true, false, input("mascotas", 'G')));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-63 / RN-15: create propia con el nombre de una global → ConflictException")
    void createOwnDuplicateOfGlobal() {
        when(categoryRepository.existsByAccessAccount_IdAndNameIgnoreCase(USER_ID, "transporte")).thenReturn(false);
        when(categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCase("transporte")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.create(USER_ID, false, true, false, input("transporte", 'G')));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-55: create global por ADMIN deja accessAccount en null")
    void createGlobalByAdmin() {
        givenSaveReturnsArgument();

        Category result = service.create(USER_ID, true, true, true, input("Salud", 'G'));

        assertNull(result.getAccessAccount());
        assertEquals("Salud", result.getName());
    }

    @Test
    @DisplayName("CA-65: create global sin ADMIN → AccessDeniedException y no guarda")
    void createGlobalWithoutAdmin() {
        assertThrows(AccessDeniedException.class, () -> service.create(USER_ID, false, true, true, input("Salud", 'G')));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-56 / RN-16: create global con nombre repetido entre globales → ConflictException")
    void createGlobalDuplicate() {
        when(categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCase("salud")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.create(USER_ID, true, true, true, input("salud", 'G')));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-64: create global cuyo nombre ya es propio de un usuario guarda (no se compara con las propias)")
    void createGlobalWithNameOfUsersOwn() {
        when(categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCase("Becas")).thenReturn(false);
        givenSaveReturnsArgument();

        Category result = service.create(USER_ID, true, true, true, input("Becas", 'I'));

        assertNull(result.getAccessAccount());
        verify(categoryRepository, never()).existsByAccessAccount_IdAndNameIgnoreCase(any(), any());
    }

    @Test
    @DisplayName("CA-66 / RN-19: cuenta con ambos roles: global=false crea propia y global=true crea global")
    void createWithBothRoles() {
        givenOwnerLookup();
        givenSaveReturnsArgument();

        Category own = service.create(USER_ID, true, true, false, input("Mi categoría", 'G'));
        Category global = service.create(USER_ID, true, true, true, input("Categoría global", 'G'));

        assertSame(user, own.getAccessAccount());
        assertNull(global.getAccessAccount());
    }

    // ---- update ----

    @Test
    @DisplayName("CA-49 / RN-24: update propia sin usos cambia nombre y tipo")
    void updateOwn() {
        Category own = category(CATEGORY_ID, user, "Vieja", 'G');
        givenVisible(own);
        when(categoryRepository.existsByAccessAccount_IdAndNameIgnoreCaseAndIdNot(USER_ID, "Nueva", CATEGORY_ID))
                .thenReturn(false);
        when(categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCase("Nueva")).thenReturn(false);
        when(categoryRepository.save(own)).thenReturn(own);

        Category result = service.update(USER_ID, false, true, CATEGORY_ID, input(" Nueva ", 'I'));

        assertEquals("Nueva", result.getName());
        assertEquals('I', result.getType());
    }

    @Test
    @DisplayName("CA-51 / RN-14: update propia con movimientos → ConflictException")
    void updateInUseByTransactions() {
        givenVisible(category(CATEGORY_ID, user, "Vieja", 'G'));
        when(transactionRepository.existsByCategory_Id(CATEGORY_ID)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.update(USER_ID, false, true, CATEGORY_ID, input("Nueva", 'G')));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-51 / RN-14: update propia con recurrentes → ConflictException")
    void updateInUseByRecurring() {
        givenVisible(category(CATEGORY_ID, user, "Vieja", 'G'));
        when(recurringRepository.existsByCategory_Id(CATEGORY_ID)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.update(USER_ID, false, true, CATEGORY_ID, input("Nueva", 'G')));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-51 / RN-14: update propia con presupuestos → ConflictException")
    void updateInUseByBudgets() {
        givenVisible(category(CATEGORY_ID, user, "Vieja", 'G'));
        when(budgetRepository.existsByCategory_Id(CATEGORY_ID)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.update(USER_ID, false, true, CATEGORY_ID, input("Nueva", 'G')));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-48: update propia con el nombre de otra propia → ConflictException")
    void updateDuplicateOwn() {
        givenVisible(category(CATEGORY_ID, user, "Vieja", 'G'));
        when(categoryRepository.existsByAccessAccount_IdAndNameIgnoreCaseAndIdNot(USER_ID, "Otra", CATEGORY_ID))
                .thenReturn(true);

        assertThrows(ConflictException.class, () -> service.update(USER_ID, false, true, CATEGORY_ID, input("Otra", 'G')));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-63 / RN-15: update propia al nombre de una global → ConflictException")
    void updateDuplicateOfGlobal() {
        givenVisible(category(CATEGORY_ID, user, "Vieja", 'G'));
        when(categoryRepository.existsByAccessAccount_IdAndNameIgnoreCaseAndIdNot(USER_ID, "Transporte", CATEGORY_ID))
                .thenReturn(false);
        when(categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCase("Transporte")).thenReturn(true);

        assertThrows(ConflictException.class,
                () -> service.update(USER_ID, false, true, CATEGORY_ID, input("Transporte", 'G')));
    }

    @Test
    @DisplayName("CA-63 (borde): update propia conservando su nombre no falla aunque exista una global igual")
    void updateKeepingNameWithEqualGlobal() {
        Category own = category(CATEGORY_ID, user, "Transporte", 'G');
        givenVisible(own);
        when(categoryRepository.save(own)).thenReturn(own);

        Category result = service.update(USER_ID, false, true, CATEGORY_ID, input("Transporte", 'I'));

        assertEquals("Transporte", result.getName());
        assertEquals('I', result.getType());
        verify(categoryRepository, never()).existsByAccessAccountIsNullAndNameIgnoreCase(any());
    }

    @Test
    @DisplayName("CA-63 (borde): update propia que solo cambia mayúsculas no se compara con las globales")
    void updateOnlyCapitalizationSkipsGlobals() {
        Category own = category(CATEGORY_ID, user, "transporte", 'G');
        givenVisible(own);
        when(categoryRepository.existsByAccessAccount_IdAndNameIgnoreCaseAndIdNot(USER_ID, "Transporte", CATEGORY_ID))
                .thenReturn(false);
        when(categoryRepository.save(own)).thenReturn(own);

        Category result = service.update(USER_ID, false, true, CATEGORY_ID, input("Transporte", 'G'));

        assertEquals("Transporte", result.getName());
        verify(categoryRepository, never()).existsByAccessAccountIsNullAndNameIgnoreCase(any());
    }

    @Test
    @DisplayName("CA-53 / RN-13: update de una global por USER → AccessDeniedException")
    void updateGlobalByUser() {
        givenVisible(category(CATEGORY_ID, null, "Global", 'G'));

        assertThrows(AccessDeniedException.class,
                () -> service.update(USER_ID, false, true, CATEGORY_ID, input("Nueva", 'G')));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-57: update de una global por ADMIN sin usos cambia el nombre")
    void updateGlobalByAdmin() {
        Category global = category(CATEGORY_ID, null, "Global", 'G');
        givenVisible(global);
        when(categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCaseAndIdNot("Nueva global", CATEGORY_ID))
                .thenReturn(false);
        when(categoryRepository.save(global)).thenReturn(global);

        assertEquals("Nueva global", service.update(USER_ID, true, true, CATEGORY_ID, input("Nueva global", 'G')).getName());
    }

    @Test
    @DisplayName("CA-58 / RN-14: update de una global por ADMIN con usos de cualquier usuario → ConflictException")
    void updateGlobalInUse() {
        givenVisible(category(CATEGORY_ID, null, "Global", 'G'));
        when(transactionRepository.existsByCategory_Id(CATEGORY_ID)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.update(USER_ID, true, true, CATEGORY_ID, input("Nueva", 'G')));
    }

    @Test
    @DisplayName("CA-56: update de una global al nombre de otra global → ConflictException")
    void updateGlobalDuplicate() {
        givenVisible(category(CATEGORY_ID, null, "Global", 'G'));
        when(categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCaseAndIdNot("Otra", CATEGORY_ID))
                .thenReturn(true);

        assertThrows(ConflictException.class, () -> service.update(USER_ID, true, true, CATEGORY_ID, input("Otra", 'G')));
    }

    @Test
    @DisplayName("CA-52 / CA-59 / RN-17: update de una propia de otro usuario, incluso por ADMIN → EntityNotFoundException")
    void updateForeignOwn() {
        when(categoryRepository.findVisibleById(CATEGORY_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> service.update(USER_ID, false, true, CATEGORY_ID, input("X", 'G')));
        assertThrows(EntityNotFoundException.class,
                () -> service.update(USER_ID, true, true, CATEGORY_ID, input("X", 'G')));
    }

    // ---- delete ----

    @Test
    @DisplayName("CA-50: delete propia sin usos borra")
    void deleteOwn() {
        Category own = category(CATEGORY_ID, user, "Propia", 'G');
        givenVisible(own);

        service.delete(USER_ID, false, true, CATEGORY_ID);

        verify(categoryRepository).delete(own);
    }

    @Test
    @DisplayName("CA-51 / RN-14: delete con movimientos, recurrentes o presupuestos → ConflictException")
    void deleteInUse() {
        givenVisible(category(CATEGORY_ID, user, "Propia", 'G'));
        when(transactionRepository.existsByCategory_Id(CATEGORY_ID)).thenReturn(false);
        when(recurringRepository.existsByCategory_Id(CATEGORY_ID)).thenReturn(false);
        when(budgetRepository.existsByCategory_Id(CATEGORY_ID)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.delete(USER_ID, false, true, CATEGORY_ID));
        verify(categoryRepository, never()).delete(any());
    }

    @Test
    @DisplayName("CA-53 / RN-13: delete de una global por USER → AccessDeniedException")
    void deleteGlobalByUser() {
        givenVisible(category(CATEGORY_ID, null, "Global", 'G'));

        assertThrows(AccessDeniedException.class, () -> service.delete(USER_ID, false, true, CATEGORY_ID));
        verify(categoryRepository, never()).delete(any());
    }

    @Test
    @DisplayName("CA-57: delete de una global por ADMIN sin usos borra")
    void deleteGlobalByAdmin() {
        Category global = category(CATEGORY_ID, null, "Global", 'G');
        givenVisible(global);

        service.delete(USER_ID, true, true, CATEGORY_ID);

        verify(categoryRepository).delete(global);
    }

    @Test
    @DisplayName("CA-52 / CA-59 / RN-17: delete de una propia de otro usuario, por USER o ADMIN → EntityNotFoundException")
    void deleteForeignOwn() {
        when(categoryRepository.findVisibleById(CATEGORY_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.delete(USER_ID, false, true, CATEGORY_ID));
        assertThrows(EntityNotFoundException.class, () -> service.delete(USER_ID, true, true, CATEGORY_ID));
        verify(categoryRepository, never()).delete(any());
    }

    // ---- backend-admin-permissions: ADMIN sin FINANCE_WRITE (solo CATALOG_ADMIN) ----

    @Test
    @DisplayName("CA-06 / RN-05: create propia por quien no tiene FINANCE_WRITE (ADMIN sin rol USER) → AccessDeniedException sin guardar")
    void createOwnWithoutFinanceWriter() {
        assertThrows(AccessDeniedException.class,
                () -> service.create(USER_ID, true, false, false, input("Mascotas", 'G')));

        verify(categoryRepository, never()).save(any());
        verify(categoryRepository, never()).existsByAccessAccount_IdAndNameIgnoreCase(any(), any());
    }

    @Test
    @DisplayName("CA-06: create global por ADMIN sin FINANCE_WRITE guarda sin propietario")
    void createGlobalByAdminWithoutFinanceWriter() {
        givenSaveReturnsArgument();

        Category result = service.create(USER_ID, true, false, true, input("Mascotas", 'G'));

        assertNull(result.getAccessAccount());
    }

    @Test
    @DisplayName("RN-02: create global sin rol ADMIN ni FINANCE_WRITE → AccessDeniedException")
    void createGlobalWithoutAdminNorFinanceWriter() {
        assertThrows(AccessDeniedException.class,
                () -> service.create(USER_ID, false, false, true, input("Mascotas", 'G')));

        verify(categoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-07: update de una global por ADMIN sin FINANCE_WRITE cambia el nombre")
    void updateGlobalByAdminWithoutFinanceWriter() {
        Category global = category(CATEGORY_ID, null, "Global", 'G');
        givenVisible(global);
        when(categoryRepository.existsByAccessAccountIsNullAndNameIgnoreCaseAndIdNot("Nueva global", CATEGORY_ID))
                .thenReturn(false);
        when(categoryRepository.save(global)).thenReturn(global);

        assertEquals("Nueva global",
                service.update(USER_ID, true, false, CATEGORY_ID, input("Nueva global", 'G')).getName());
    }

    @Test
    @DisplayName("RN-03 / RN-05: update de una propia por quien no tiene FINANCE_WRITE → AccessDeniedException sin guardar")
    void updateOwnWithoutFinanceWriter() {
        givenVisible(category(CATEGORY_ID, user, "Propia", 'G'));

        assertThrows(AccessDeniedException.class,
                () -> service.update(USER_ID, true, false, CATEGORY_ID, input("Nueva", 'G')));
        verify(categoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-07: update de una propia de otro usuario por ADMIN sin FINANCE_WRITE → EntityNotFoundException (el 404 gana al 403)")
    void updateForeignOwnByAdminWithoutFinanceWriter() {
        when(categoryRepository.findVisibleById(CATEGORY_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> service.update(USER_ID, true, false, CATEGORY_ID, input("Nueva", 'G')));
    }

    @Test
    @DisplayName("CA-07: delete de una global en uso por ADMIN sin FINANCE_WRITE → ConflictException")
    void deleteGlobalInUseByAdminWithoutFinanceWriter() {
        givenVisible(category(CATEGORY_ID, null, "Global", 'G'));
        when(transactionRepository.existsByCategory_Id(CATEGORY_ID)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.delete(USER_ID, true, false, CATEGORY_ID));
        verify(categoryRepository, never()).delete(any());
    }

    @Test
    @DisplayName("CA-07: delete de una global sin usos por ADMIN sin FINANCE_WRITE borra")
    void deleteGlobalByAdminWithoutFinanceWriter() {
        Category global = category(CATEGORY_ID, null, "Global", 'G');
        givenVisible(global);

        service.delete(USER_ID, true, false, CATEGORY_ID);

        verify(categoryRepository).delete(global);
    }

    @Test
    @DisplayName("RN-03 / RN-05: delete de una propia por quien no tiene FINANCE_WRITE → AccessDeniedException sin borrar")
    void deleteOwnWithoutFinanceWriter() {
        givenVisible(category(CATEGORY_ID, user, "Propia", 'G'));

        assertThrows(AccessDeniedException.class, () -> service.delete(USER_ID, true, false, CATEGORY_ID));
        verify(categoryRepository, never()).delete(any());
    }

    @Test
    @DisplayName("CA-04: delete de una propia por ADMIN que conserva FINANCE_WRITE borra")
    void deleteOwnByAdminWithFinanceWriter() {
        Category own = category(CATEGORY_ID, user, "Propia", 'G');
        givenVisible(own);

        service.delete(USER_ID, true, true, CATEGORY_ID);

        verify(categoryRepository).delete(own);
    }
}
