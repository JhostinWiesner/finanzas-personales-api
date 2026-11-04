package com.icesi.mocks;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.RecurringTransaction;
import com.icesi.repository.ICategoryRepository;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.IRecurringTransactionRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.service.impl.RecurringTransactionServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests para RecurringTransactionServiceImpl")
class RecurringTransactionServiceImplTest {

    private static final Long USER_ID = 2L;
    private static final Long ACCOUNT_ID = 10L;
    private static final Long CATEGORY_ID = 20L;
    private static final Long RECURRING_ID = 40L;
    private static final Long NEW_ACCOUNT_ID = 11L;
    private static final Long NEW_CATEGORY_ID = 21L;

    @Mock
    private IRecurringTransactionRepository recurringRepository;
    @Mock
    private ITransactionRepository transactionRepository;
    @Mock
    private IFinancialAccountRepository financialAccountRepository;
    @Mock
    private ICategoryRepository categoryRepository;

    @InjectMocks
    private RecurringTransactionServiceImpl service;

    @Test
    @DisplayName("CA-20: findAll retorna solo los recurrentes del usuario")
    void findAllReturnsOwnRecurrings() {
        List<RecurringTransaction> expected = List.of(buildRecurring(), buildRecurring());
        when(recurringRepository.findByFinancialAccount_AccessAccount_IdOrderByNextDateAsc(USER_ID))
                .thenReturn(expected);

        assertSame(expected, service.findAll(USER_ID));
    }

    @Test
    @DisplayName("CA-21: findById retorna el recurrente propio")
    void findByIdOwn() {
        RecurringTransaction recurring = buildRecurring();
        stubFindExisting(recurring);

        assertSame(recurring, service.findById(USER_ID, RECURRING_ID));
    }

    @Test
    @DisplayName("CA-22 / RN-01: findById de un recurrente ajeno o inexistente lanza EntityNotFoundException")
    void findByIdForeignOrMissing() {
        when(recurringRepository.findByIdAndFinancialAccount_AccessAccount_Id(RECURRING_ID, USER_ID))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.findById(USER_ID, RECURRING_ID));
    }

    @Test
    @DisplayName("CA-24 / CA-51 / RN-18: create guarda el recurrente con la cuenta, la categoría y estado activo")
    void createSavesActive() {
        FinancialAccount account = buildAccount(ACCOUNT_ID, 'A');
        Category category = buildCategory(CATEGORY_ID);
        stubOwnAccount(account);
        stubVisibleCategory(category);
        stubSave();
        RecurringTransaction draft = buildDraft();

        RecurringTransaction result = service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID);

        assertSame(account, result.getFinancialAccount());
        assertSame(category, result.getCategory());
        assertEquals('A', result.getStatus());
        verify(recurringRepository).save(draft);
    }

    @Test
    @DisplayName("RN-18: create ignora el estado que llegue en el borrador y siempre guarda activo")
    void createIgnoresDraftStatus() {
        stubOwnAccount(buildAccount(ACCOUNT_ID, 'A'));
        stubVisibleCategory(buildCategory(CATEGORY_ID));
        stubSave();
        RecurringTransaction draft = buildDraft();
        draft.setStatus('B');

        RecurringTransaction result = service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID);

        assertEquals('A', result.getStatus());
    }

    @Test
    @DisplayName("RN-22: create guarda cutoffDate tal como llega, sin ninguna regla")
    void createKeepsCutoffDate() {
        stubOwnAccount(buildAccount(ACCOUNT_ID, 'A'));
        stubVisibleCategory(buildCategory(CATEGORY_ID));
        stubSave();
        RecurringTransaction draft = buildDraft();
        draft.setCutoffDate(LocalDate.of(2030, 1, 1));

        RecurringTransaction result = service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID);

        assertEquals(LocalDate.of(2030, 1, 1), result.getCutoffDate());
    }

    @Test
    @DisplayName("CA-27 / RN-03: create con una cuenta ajena lanza EntityNotFoundException y no guarda")
    void createWithForeignAccount() {
        when(financialAccountRepository.findByIdAndAccessAccount_Id(ACCOUNT_ID, USER_ID))
                .thenReturn(Optional.empty());
        RecurringTransaction draft = buildDraft();

        assertThrows(EntityNotFoundException.class, () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        verifyNoInteractions(categoryRepository);
        verify(recurringRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-27 / RN-03: create con una categoría ajena lanza EntityNotFoundException y no guarda")
    void createWithForeignCategory() {
        stubOwnAccount(buildAccount(ACCOUNT_ID, 'A'));
        when(categoryRepository.findVisibleById(CATEGORY_ID, USER_ID)).thenReturn(Optional.empty());
        RecurringTransaction draft = buildDraft();

        assertThrows(EntityNotFoundException.class, () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        verify(recurringRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-48 / RN-15: create sobre una cuenta archivada lanza ValidationException y no guarda")
    void createOnArchivedAccount() {
        stubOwnAccount(buildAccount(ACCOUNT_ID, 'R'));
        RecurringTransaction draft = buildDraft();

        assertThrows(ValidationException.class, () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        verifyNoInteractions(categoryRepository);
        verify(recurringRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-28 / RN-09: update cambia los datos de la plantilla sin tocar los movimientos")
    void updateChangesTemplateOnly() {
        RecurringTransaction existing = buildRecurring();
        stubFindExisting(existing);
        stubOwnAccount(buildAccount(ACCOUNT_ID, 'A'));
        stubVisibleCategory(buildCategory(CATEGORY_ID));
        stubSave();
        RecurringTransaction changes = buildChanges('S');

        RecurringTransaction result = service.update(USER_ID, RECURRING_ID, changes, ACCOUNT_ID, CATEGORY_ID);

        assertSame(existing, result);
        assertEquals("Nombre nuevo", result.getName());
        assertEquals("Descripción nueva", result.getDescription());
        assertEquals(0, new BigDecimal("120000.00").compareTo(result.getAmount()));
        assertEquals("T", result.getFrequency());
        assertEquals(LocalDate.of(2026, 12, 15), result.getNextDate());
        assertEquals(LocalDate.of(2026, 11, 15), result.getCutoffDate());
        assertEquals('S', result.getStatus());
        verifyNoInteractions(transactionRepository);
    }

    @Test
    @DisplayName("CA-26: update puede cambiar el estado a suspendido y a descontinuado")
    void updateChangesStatus() {
        RecurringTransaction existing = buildRecurring();
        stubFindExisting(existing);
        stubOwnAccount(buildAccount(ACCOUNT_ID, 'A'));
        stubVisibleCategory(buildCategory(CATEGORY_ID));
        stubSave();

        service.update(USER_ID, RECURRING_ID, buildChanges('B'), ACCOUNT_ID, CATEGORY_ID);

        assertEquals('B', existing.getStatus());
    }

    @Test
    @DisplayName("CA-27: update puede mover el recurrente a otra cuenta y categoría propias")
    void updateChangesAccountAndCategory() {
        RecurringTransaction existing = buildRecurring();
        FinancialAccount newAccount = buildAccount(NEW_ACCOUNT_ID, 'A');
        Category newCategory = buildCategory(NEW_CATEGORY_ID);
        stubFindExisting(existing);
        when(financialAccountRepository.findByIdAndAccessAccount_Id(NEW_ACCOUNT_ID, USER_ID))
                .thenReturn(Optional.of(newAccount));
        when(categoryRepository.findVisibleById(NEW_CATEGORY_ID, USER_ID)).thenReturn(Optional.of(newCategory));
        stubSave();

        RecurringTransaction result = service.update(USER_ID, RECURRING_ID, buildChanges('A'),
                NEW_ACCOUNT_ID, NEW_CATEGORY_ID);

        assertSame(newAccount, result.getFinancialAccount());
        assertSame(newCategory, result.getCategory());
    }

    @Test
    @DisplayName("CA-31 / RN-01: update de un recurrente ajeno o inexistente lanza EntityNotFoundException")
    void updateForeignRecurring() {
        when(recurringRepository.findByIdAndFinancialAccount_AccessAccount_Id(RECURRING_ID, USER_ID))
                .thenReturn(Optional.empty());
        RecurringTransaction changes = buildChanges('A');

        assertThrows(EntityNotFoundException.class,
                () -> service.update(USER_ID, RECURRING_ID, changes, ACCOUNT_ID, CATEGORY_ID));

        verifyNoInteractions(financialAccountRepository, categoryRepository);
        verify(recurringRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-27: update con una cuenta ajena lanza EntityNotFoundException y no cambia nada")
    void updateWithForeignAccount() {
        RecurringTransaction existing = buildRecurring();
        FinancialAccount originalAccount = existing.getFinancialAccount();
        stubFindExisting(existing);
        when(financialAccountRepository.findByIdAndAccessAccount_Id(NEW_ACCOUNT_ID, USER_ID))
                .thenReturn(Optional.empty());
        RecurringTransaction changes = buildChanges('A');

        assertThrows(EntityNotFoundException.class,
                () -> service.update(USER_ID, RECURRING_ID, changes, NEW_ACCOUNT_ID, CATEGORY_ID));

        assertSame(originalAccount, existing.getFinancialAccount());
        verify(recurringRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-27: update con una categoría ajena lanza EntityNotFoundException y no cambia nada")
    void updateWithForeignCategory() {
        RecurringTransaction existing = buildRecurring();
        Category originalCategory = existing.getCategory();
        stubFindExisting(existing);
        stubOwnAccount(buildAccount(ACCOUNT_ID, 'A'));
        when(categoryRepository.findVisibleById(NEW_CATEGORY_ID, USER_ID)).thenReturn(Optional.empty());
        RecurringTransaction changes = buildChanges('A');

        assertThrows(EntityNotFoundException.class,
                () -> service.update(USER_ID, RECURRING_ID, changes, ACCOUNT_ID, NEW_CATEGORY_ID));

        assertSame(originalCategory, existing.getCategory());
        verify(recurringRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-29: delete de un recurrente sin movimientos lo elimina")
    void deleteWithoutTransactions() {
        RecurringTransaction existing = buildRecurring();
        stubFindExisting(existing);
        when(transactionRepository.existsByRecurringTransaction_Id(RECURRING_ID)).thenReturn(false);

        service.delete(USER_ID, RECURRING_ID);

        verify(recurringRepository).delete(existing);
    }

    @Test
    @DisplayName("CA-30 / RN-11: delete de un recurrente con movimientos lanza ConflictException y no elimina")
    void deleteWithTransactions() {
        stubFindExisting(buildRecurring());
        when(transactionRepository.existsByRecurringTransaction_Id(RECURRING_ID)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.delete(USER_ID, RECURRING_ID));

        verify(recurringRepository, never()).delete(any(RecurringTransaction.class));
    }

    @Test
    @DisplayName("CA-31 / RN-01: delete de un recurrente ajeno o inexistente lanza EntityNotFoundException")
    void deleteForeignRecurring() {
        when(recurringRepository.findByIdAndFinancialAccount_AccessAccount_Id(RECURRING_ID, USER_ID))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.delete(USER_ID, RECURRING_ID));

        verifyNoInteractions(transactionRepository);
        verify(recurringRepository, never()).delete(any(RecurringTransaction.class));
    }

    private void stubFindExisting(RecurringTransaction existing) {
        when(recurringRepository.findByIdAndFinancialAccount_AccessAccount_Id(RECURRING_ID, USER_ID))
                .thenReturn(Optional.of(existing));
    }

    private void stubOwnAccount(FinancialAccount account) {
        when(financialAccountRepository.findByIdAndAccessAccount_Id(account.getId(), USER_ID))
                .thenReturn(Optional.of(account));
    }

    private void stubVisibleCategory(Category category) {
        when(categoryRepository.findVisibleById(category.getId(), USER_ID)).thenReturn(Optional.of(category));
    }

    private void stubSave() {
        when(recurringRepository.save(any(RecurringTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private FinancialAccount buildAccount(Long id, Character status) {
        return FinancialAccount.builder()
                .id(id)
                .accessAccount(AccessAccount.builder().id(USER_ID).build())
                .name("Cuenta de prueba")
                .status(status)
                .build();
    }

    private Category buildCategory(Long id) {
        return Category.builder().id(id).name("Categoría de prueba").type('G').build();
    }

    private RecurringTransaction buildRecurring() {
        return RecurringTransaction.builder()
                .id(RECURRING_ID)
                .financialAccount(buildAccount(ACCOUNT_ID, 'A'))
                .category(buildCategory(CATEGORY_ID))
                .name("Membresía gimnasio")
                .description("Plantilla gimnasio")
                .amount(new BigDecimal("99000.00"))
                .frequency("M")
                .cutoffDate(LocalDate.of(2026, 10, 1))
                .nextDate(LocalDate.of(2026, 11, 1))
                .status('A')
                .build();
    }

    private RecurringTransaction buildDraft() {
        return RecurringTransaction.builder()
                .name("Membresía gimnasio")
                .description("Plantilla gimnasio")
                .amount(new BigDecimal("99000.00"))
                .frequency("M")
                .cutoffDate(LocalDate.of(2026, 10, 1))
                .nextDate(LocalDate.of(2026, 11, 1))
                .build();
    }

    private RecurringTransaction buildChanges(Character status) {
        return RecurringTransaction.builder()
                .name("Nombre nuevo")
                .description("Descripción nueva")
                .amount(new BigDecimal("120000.00"))
                .frequency("T")
                .cutoffDate(LocalDate.of(2026, 11, 15))
                .nextDate(LocalDate.of(2026, 12, 15))
                .status(status)
                .build();
    }
}
