package com.icesi.mocks;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.RecurringTransaction;
import com.icesi.model.Transaction;
import com.icesi.repository.ICategoryRepository;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.service.OwnershipLookup;
import com.icesi.service.impl.TransactionServiceImpl;
import com.icesi.util.BusinessClock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests para TransactionServiceImpl")
class TransactionServiceImplTest {

    private static final Long USER_ID = 2L;
    private static final Long ACCOUNT_ID = 10L;
    private static final Long CATEGORY_ID = 20L;
    private static final Long TRANSACTION_ID = 30L;
    private static final Long NEW_ACCOUNT_ID = 11L;
    private static final Long NEW_CATEGORY_ID = 21L;
    private static final Long RECURRING_ID = 40L;

    @Mock
    private ITransactionRepository transactionRepository;
    @Mock
    private IFinancialAccountRepository financialAccountRepository;
    @Mock
    private ICategoryRepository categoryRepository;

    /** 03:00Z = 22:00 del 14 de marzo de 2026 en Bogotá: UTC ya está en el día siguiente. */
    @Spy
    private BusinessClock clock = clockAt("2026-03-15T03:00:00Z");

    private TransactionServiceImpl service;

    private final TimeZone originalTimeZone = TimeZone.getDefault();

    @BeforeEach
    void setUpService() {
        service = new TransactionServiceImpl(transactionRepository,
                new OwnershipLookup(financialAccountRepository, categoryRepository), clock);
    }

    @AfterEach
    void restoreTimeZone() {
        TimeZone.setDefault(originalTimeZone);
    }

    @Test
    @DisplayName("CA-01 / CA-09: findAll consulta con los filtros y la página pedida, con desempate por id descendente")
    void findAllWithFiltersAndPage() {
        Page<Transaction> expected = new PageImpl<>(List.of(buildTransaction()));
        Pageable requested = PageRequest.of(1, 5, Sort.by(Sort.Direction.ASC, "amount"));
        Pageable expectedPageable = PageRequest.of(1, 5,
                Sort.by(Sort.Direction.ASC, "amount").and(Sort.by(Sort.Direction.DESC, "id")));
        when(transactionRepository.findAll(any(Specification.class), eq(expectedPageable))).thenReturn(expected);

        Page<Transaction> result = service.findAll(USER_ID, ACCOUNT_ID, CATEGORY_ID, 'G',
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), requested);

        assertSame(expected, result);
        ArgumentCaptor<Specification<Transaction>> captor = ArgumentCaptor.forClass(Specification.class);
        verify(transactionRepository).findAll(captor.capture(), eq(expectedPageable));
        assertNotNull(captor.getValue());
    }

    @Test
    @DisplayName("CA-01: findAll sin filtros consulta solo los movimientos del usuario")
    void findAllWithoutFilters() {
        Page<Transaction> expected = new PageImpl<>(List.of(buildTransaction(), buildTransaction()));
        when(transactionRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(expected);

        Page<Transaction> result = service.findAll(USER_ID, null, null, null, null, null,
                PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "date")));

        assertEquals(2, result.getContent().size());
    }

    @Test
    @DisplayName("CA-12: findAll con from igual a to consulta sin error")
    void findAllSameDayRange() {
        LocalDate day = LocalDate.of(2026, 10, 10);
        when(transactionRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        Page<Transaction> result = service.findAll(USER_ID, null, null, null, day, day, PageRequest.of(0, 20));

        assertEquals(0, result.getTotalElements());
    }

    @Test
    @DisplayName("CA-10 / RN-04: findAll ordenando por un campo distinto de date o amount lanza ValidationException")
    void findAllRejectsUnsupportedSort() {
        Pageable bySomethingElse = PageRequest.of(0, 20, Sort.by("date").and(Sort.by("category")));

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.findAll(USER_ID, null, null, null, null, null, bySomethingElse));

        assertEquals("Solo se puede ordenar por date o amount.", ex.getMessage());
        verifyNoInteractions(transactionRepository);
    }

    @Test
    @DisplayName("CA-11 / RN-13: findAll con un tipo distinto de I o G lanza ValidationException")
    void findAllRejectsInvalidType() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.findAll(USER_ID, null, null, 'X', null, null, PageRequest.of(0, 20)));

        assertEquals("El tipo debe ser I o G.", ex.getMessage());
        verifyNoInteractions(transactionRepository);
    }

    @Test
    @DisplayName("CA-12 / RN-12: findAll con from posterior a to lanza ValidationException")
    void findAllRejectsInvertedRange() {
        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.findAll(USER_ID, null, null, null,
                        LocalDate.of(2026, 11, 1), LocalDate.of(2026, 10, 1), PageRequest.of(0, 20)));

        assertEquals("La fecha inicial no puede ser posterior a la final.", ex.getMessage());
        verifyNoInteractions(transactionRepository);
    }

    @Test
    @DisplayName("CA-03: findById retorna el movimiento propio")
    void findByIdOwn() {
        Transaction transaction = buildTransaction();
        when(transactionRepository.findByIdAndFinancialAccount_AccessAccount_Id(TRANSACTION_ID, USER_ID))
                .thenReturn(Optional.of(transaction));

        assertSame(transaction, service.findById(USER_ID, TRANSACTION_ID));
    }

    @Test
    @DisplayName("CA-04 / RN-01: findById de un movimiento ajeno o inexistente lanza EntityNotFoundException")
    void findByIdForeignOrMissing() {
        when(transactionRepository.findByIdAndFinancialAccount_AccessAccount_Id(TRANSACTION_ID, USER_ID))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.findById(USER_ID, TRANSACTION_ID));
    }

    @Test
    @DisplayName("CA-07: create guarda el movimiento con la cuenta propia y una categoría global")
    void createWithGlobalCategory() {
        FinancialAccount account = buildAccount('A');
        Category category = buildCategory('G', null);
        stubOwnAccount(account);
        stubVisibleCategory(category);
        stubSave();
        Transaction draft = buildDraft(today(), null);

        Transaction result = service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID);

        assertSame(account, result.getFinancialAccount());
        assertSame(category, result.getCategory());
        verify(transactionRepository).save(draft);
    }

    @Test
    @DisplayName("CA-07 / RN-03: create acepta una categoría propia del usuario")
    void createWithOwnCategory() {
        AccessAccount user = AccessAccount.builder().id(USER_ID).build();
        Category ownCategory = buildCategory('G', user);
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(ownCategory);
        stubSave();

        Transaction result = service.create(USER_ID, buildDraft(today(), null), ACCOUNT_ID, CATEGORY_ID);

        assertSame(ownCategory, result.getCategory());
    }

    @Test
    @DisplayName("CA-07: create de un ingreso sin soporte se guarda")
    void createIncomeWithoutReceipt() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('I', null));
        stubSave();

        Transaction result = service.create(USER_ID, buildDraft(today(), null), ACCOUNT_ID, CATEGORY_ID);

        assertNotNull(result);
    }

    @Test
    @DisplayName("CA-11: create de un gasto con soporte guarda el soporte")
    void createExpenseWithReceipt() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        stubSave();

        Transaction result = service.create(USER_ID, buildDraft(today(), "recibo.jpg"),
                ACCOUNT_ID, CATEGORY_ID);

        assertEquals("recibo.jpg", result.getReceiptImage());
    }

    @Test
    @DisplayName("CA-10 / RN-06: create de un ingreso con soporte lanza ValidationException y no guarda")
    void createIncomeWithReceipt() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('I', null));
        Transaction draft = buildDraft(today(), "recibo.jpg");

        assertThrows(ValidationException.class, () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-12 / RN-03: create con una cuenta ajena lanza EntityNotFoundException y no guarda")
    void createWithForeignAccount() {
        when(financialAccountRepository.findByIdAndAccessAccount_Id(ACCOUNT_ID, USER_ID))
                .thenReturn(Optional.empty());
        Transaction draft = buildDraft(today(), null);

        assertThrows(EntityNotFoundException.class, () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        verifyNoInteractions(categoryRepository);
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-13 / RN-03: create con una categoría ajena lanza EntityNotFoundException y no guarda")
    void createWithForeignCategory() {
        stubOwnAccount(buildAccount('A'));
        when(categoryRepository.findVisibleById(CATEGORY_ID, USER_ID)).thenReturn(Optional.empty());
        Transaction draft = buildDraft(today(), null);

        assertThrows(EntityNotFoundException.class, () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-48 / RN-15: create sobre una cuenta archivada lanza ValidationException y no guarda")
    void createOnArchivedAccount() {
        stubOwnAccount(buildAccount('R'));
        Transaction draft = buildDraft(today(), null);

        assertThrows(ValidationException.class, () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        verifyNoInteractions(categoryRepository);
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-49 / RN-16: create con una fecha posterior a hoy lanza ValidationException y no guarda")
    void createWithFutureDate() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        Transaction draft = buildDraft(today().plusDays(1), null);

        assertThrows(ValidationException.class, () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-49 / RN-16: create con la fecha de hoy se acepta")
    void createWithTodayDate() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        stubSave();

        Transaction result = service.create(USER_ID, buildDraft(today(), null), ACCOUNT_ID, CATEGORY_ID);

        assertEquals(today(), result.getDate());
    }

    @Test
    @DisplayName("CA-01 / RN-05: a las 22:00 de Bogotá (UTC ya en el día siguiente) create rechaza D+1")
    void createRejectsTomorrowAtTenPmBogota() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        Transaction draft = buildDraft(LocalDate.of(2026, 3, 15), null);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        assertEquals("La fecha del movimiento no puede ser posterior a hoy.", ex.getMessage());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-01 / RN-05: a las 22:00 de Bogotá (UTC ya en el día siguiente) create acepta D")
    void createAcceptsTodayAtTenPmBogota() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        stubSave();

        Transaction result = service.create(USER_ID, buildDraft(LocalDate.of(2026, 3, 14), null), ACCOUNT_ID, CATEGORY_ID);

        assertEquals(LocalDate.of(2026, 3, 14), result.getDate());
    }

    @Test
    @DisplayName("CA-07 / RN-05: a las 23:59:59 de Bogotá todavía rige D y D+1 se rechaza")
    void createAtLastSecondOfTheDay() {
        TransactionServiceImpl atEndOfDay = serviceAt("2026-03-15T04:59:59Z");
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        stubSave();

        Transaction accepted = atEndOfDay.create(USER_ID, buildDraft(LocalDate.of(2026, 3, 14), null), ACCOUNT_ID, CATEGORY_ID);
        Transaction tomorrow = buildDraft(LocalDate.of(2026, 3, 15), null);

        assertEquals(LocalDate.of(2026, 3, 14), accepted.getDate());
        assertThrows(ValidationException.class, () -> atEndOfDay.create(USER_ID, tomorrow, ACCOUNT_ID, CATEGORY_ID));
    }

    @Test
    @DisplayName("CA-07 / RN-05: a las 00:00 de Bogotá ya rige D+1: se acepta y D+2 se rechaza")
    void createAtFirstSecondOfTheNextDay() {
        TransactionServiceImpl atStartOfDay = serviceAt("2026-03-15T05:00:00Z");
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        stubSave();

        Transaction accepted = atStartOfDay.create(USER_ID, buildDraft(LocalDate.of(2026, 3, 15), null), ACCOUNT_ID, CATEGORY_ID);
        Transaction dayAfter = buildDraft(LocalDate.of(2026, 3, 16), null);

        assertEquals(LocalDate.of(2026, 3, 15), accepted.getDate());
        assertThrows(ValidationException.class, () -> atStartOfDay.create(USER_ID, dayAfter, ACCOUNT_ID, CATEGORY_ID));
    }

    @Test
    @DisplayName("CA-27 / RN-10: create acepta la fecha de hoy en Bogotá aunque el servidor vaya atrasado")
    void createAcceptsBusinessTodayWhenServerZoneIsBehind() {
        TimeZone.setDefault(TimeZone.getTimeZone("Etc/GMT+12"));
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        stubSave();
        LocalDate businessToday = today();

        Transaction result = service.create(USER_ID, buildDraft(businessToday, null), ACCOUNT_ID, CATEGORY_ID);

        assertEquals(businessToday, result.getDate());
    }

    @Test
    @DisplayName("CA-28 / RN-10: create rechaza mañana en Bogotá aunque el servidor vaya adelantado")
    void createRejectsBusinessTomorrowWhenServerZoneIsAhead() {
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        Transaction draft = buildDraft(today().plusDays(1), null);

        ValidationException ex = assertThrows(ValidationException.class,
                () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        assertEquals("La fecha del movimiento no puede ser posterior a hoy.", ex.getMessage());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("RN-17: create ignora la referencia a un recurrente que llegue en el borrador")
    void createIgnoresRecurringReference() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        stubSave();
        Transaction draft = buildDraft(today(), null);
        draft.setRecurringTransaction(RecurringTransaction.builder().id(99L).build());

        Transaction result = service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID);

        assertNull(result.getRecurringTransaction());
    }

    @Test
    @DisplayName("CA-15: update con datos válidos actualiza monto, fecha, descripción y soporte")
    void updateEditableFields() {
        Transaction existing = buildExisting();
        stubFindExisting(existing);
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        stubSave();
        Transaction changes = buildChanges(today(), "recibo-nuevo.jpg");

        Transaction result = service.update(USER_ID, TRANSACTION_ID, changes, ACCOUNT_ID, CATEGORY_ID);

        assertSame(existing, result);
        assertEquals(0, new BigDecimal("20000.00").compareTo(result.getAmount()));
        assertEquals(today(), result.getDate());
        assertEquals("Descripción nueva", result.getDescription());
        assertEquals("recibo-nuevo.jpg", result.getReceiptImage());
    }

    @Test
    @DisplayName("CA-50 / RN-17: update cambia la cuenta y la categoría sin cambiar la referencia al recurrente")
    void updateChangesAccountAndCategory() {
        Transaction existing = buildExisting();
        RecurringTransaction origin = existing.getRecurringTransaction();
        FinancialAccount newAccount = buildAccount(NEW_ACCOUNT_ID, 'A');
        Category newCategory = buildCategory(NEW_CATEGORY_ID, 'G', null);
        stubFindExisting(existing);
        when(financialAccountRepository.findByIdAndAccessAccount_Id(NEW_ACCOUNT_ID, USER_ID))
                .thenReturn(Optional.of(newAccount));
        when(categoryRepository.findVisibleById(NEW_CATEGORY_ID, USER_ID)).thenReturn(Optional.of(newCategory));
        stubSave();

        Transaction result = service.update(USER_ID, TRANSACTION_ID, buildChanges(today(), null),
                NEW_ACCOUNT_ID, NEW_CATEGORY_ID);

        assertSame(newAccount, result.getFinancialAccount());
        assertSame(newCategory, result.getCategory());
        assertSame(origin, result.getRecurringTransaction());
    }

    @Test
    @DisplayName("CA-16 / RN-06: update a una categoría de ingreso conservando el soporte lanza ValidationException")
    void updateToIncomeKeepingReceipt() {
        Transaction existing = buildExisting();
        Category originalCategory = existing.getCategory();
        stubFindExisting(existing);
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('I', null));
        Transaction changes = buildChanges(today(), "viejo.jpg");

        assertThrows(ValidationException.class,
                () -> service.update(USER_ID, TRANSACTION_ID, changes, ACCOUNT_ID, CATEGORY_ID));

        assertSame(originalCategory, existing.getCategory());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-18 / RN-01: update de un movimiento ajeno o inexistente lanza EntityNotFoundException")
    void updateForeignTransaction() {
        when(transactionRepository.findByIdAndFinancialAccount_AccessAccount_Id(TRANSACTION_ID, USER_ID))
                .thenReturn(Optional.empty());
        Transaction changes = buildChanges(today(), null);

        assertThrows(EntityNotFoundException.class,
                () -> service.update(USER_ID, TRANSACTION_ID, changes, ACCOUNT_ID, CATEGORY_ID));

        verifyNoInteractions(financialAccountRepository, categoryRepository);
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-54 / RN-21: update de un movimiento que está en una cuenta archivada lanza ValidationException")
    void updateFromArchivedAccount() {
        Transaction existing = buildExisting();
        existing.setFinancialAccount(buildAccount('R'));
        stubFindExisting(existing);
        Transaction changes = buildChanges(today(), null);

        assertThrows(ValidationException.class,
                () -> service.update(USER_ID, TRANSACTION_ID, changes, ACCOUNT_ID, CATEGORY_ID));

        verifyNoInteractions(financialAccountRepository, categoryRepository);
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-54 / RN-21: update que mueve el movimiento a una cuenta archivada lanza ValidationException")
    void updateToArchivedAccount() {
        Transaction existing = buildExisting();
        FinancialAccount originalAccount = existing.getFinancialAccount();
        stubFindExisting(existing);
        when(financialAccountRepository.findByIdAndAccessAccount_Id(NEW_ACCOUNT_ID, USER_ID))
                .thenReturn(Optional.of(buildAccount(NEW_ACCOUNT_ID, 'R')));
        Transaction changes = buildChanges(today(), null);

        assertThrows(ValidationException.class,
                () -> service.update(USER_ID, TRANSACTION_ID, changes, NEW_ACCOUNT_ID, CATEGORY_ID));

        assertSame(originalAccount, existing.getFinancialAccount());
        verifyNoInteractions(categoryRepository);
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("RN-03: update con una cuenta nueva ajena lanza EntityNotFoundException")
    void updateToForeignAccount() {
        stubFindExisting(buildExisting());
        when(financialAccountRepository.findByIdAndAccessAccount_Id(NEW_ACCOUNT_ID, USER_ID))
                .thenReturn(Optional.empty());
        Transaction changes = buildChanges(today(), null);

        assertThrows(EntityNotFoundException.class,
                () -> service.update(USER_ID, TRANSACTION_ID, changes, NEW_ACCOUNT_ID, CATEGORY_ID));

        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("RN-03: update con una categoría nueva ajena lanza EntityNotFoundException")
    void updateToForeignCategory() {
        stubFindExisting(buildExisting());
        stubOwnAccount(buildAccount('A'));
        when(categoryRepository.findVisibleById(NEW_CATEGORY_ID, USER_ID)).thenReturn(Optional.empty());
        Transaction changes = buildChanges(today(), null);

        assertThrows(EntityNotFoundException.class,
                () -> service.update(USER_ID, TRANSACTION_ID, changes, ACCOUNT_ID, NEW_CATEGORY_ID));

        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-49 / RN-16: update con una fecha posterior a hoy lanza ValidationException")
    void updateWithFutureDate() {
        Transaction existing = buildExisting();
        LocalDate originalDate = existing.getDate();
        stubFindExisting(existing);
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        Transaction changes = buildChanges(today().plusDays(1), null);

        assertThrows(ValidationException.class,
                () -> service.update(USER_ID, TRANSACTION_ID, changes, ACCOUNT_ID, CATEGORY_ID));

        assertEquals(originalDate, existing.getDate());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-17: delete de un movimiento propio lo elimina")
    void deleteOwnTransaction() {
        Transaction existing = buildExisting();
        stubFindExisting(existing);

        service.delete(USER_ID, TRANSACTION_ID);

        verify(transactionRepository).delete(existing);
    }

    @Test
    @DisplayName("CA-18 / RN-01: delete de un movimiento ajeno o inexistente lanza EntityNotFoundException")
    void deleteForeignTransaction() {
        when(transactionRepository.findByIdAndFinancialAccount_AccessAccount_Id(TRANSACTION_ID, USER_ID))
                .thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.delete(USER_ID, TRANSACTION_ID));

        verify(transactionRepository, never()).delete(any(Transaction.class));
    }

    @Test
    @DisplayName("CA-54 / RN-21: delete de un movimiento en una cuenta archivada lanza ValidationException")
    void deleteInArchivedAccount() {
        Transaction existing = buildExisting();
        existing.setFinancialAccount(buildAccount('R'));
        stubFindExisting(existing);

        assertThrows(ValidationException.class, () -> service.delete(USER_ID, TRANSACTION_ID));

        verify(transactionRepository, never()).delete(any(Transaction.class));
    }

    @Test
    @DisplayName("CA-52 / RN-19: delete de un movimiento confirmado no cambia la próxima fecha del recurrente")
    void deleteDoesNotChangeRecurring() {
        Transaction existing = buildExisting();
        RecurringTransaction origin = existing.getRecurringTransaction();
        LocalDate nextDate = origin.getNextDate();
        stubFindExisting(existing);

        service.delete(USER_ID, TRANSACTION_ID);

        assertEquals(nextDate, origin.getNextDate());
    }

    @Test
    @DisplayName("CA-33 / CA-34: createFromRecurring copia la cuenta y la categoría de la plantilla y guarda la referencia")
    void createFromRecurringCopiesTemplate() {
        RecurringTransaction origin = buildRecurring('G');
        stubSave();
        Transaction draft = buildDraft(today(), null);

        Transaction result = service.createFromRecurring(origin, draft);

        assertSame(origin.getFinancialAccount(), result.getFinancialAccount());
        assertSame(origin.getCategory(), result.getCategory());
        assertSame(origin, result.getRecurringTransaction());
        verify(transactionRepository).save(draft);
    }

    @Test
    @DisplayName("CA-47: createFromRecurring con descripción usa la indicada")
    void createFromRecurringKeepsGivenDescription() {
        stubSave();
        Transaction draft = buildDraft(today(), null);
        draft.setDescription("Pago de noviembre");

        Transaction result = service.createFromRecurring(buildRecurring('G'), draft);

        assertEquals("Pago de noviembre", result.getDescription());
    }

    @Test
    @DisplayName("CA-47: createFromRecurring sin descripción o con una vacía copia la de la plantilla")
    void createFromRecurringCopiesDescription() {
        RecurringTransaction origin = buildRecurring('G');
        stubSave();
        Transaction withoutDescription = buildDraft(today(), null);
        Transaction blankDescription = buildDraft(today(), null);
        blankDescription.setDescription("   ");

        assertEquals("Plantilla gimnasio", service.createFromRecurring(origin, withoutDescription).getDescription());
        assertEquals("Plantilla gimnasio", service.createFromRecurring(origin, blankDescription).getDescription());
    }

    @Test
    @DisplayName("CA-11: createFromRecurring de un gasto con soporte guarda el soporte")
    void createFromRecurringExpenseWithReceipt() {
        stubSave();

        Transaction result = service.createFromRecurring(buildRecurring('G'),
                buildDraft(today(), "recibo.jpg"));

        assertEquals("recibo.jpg", result.getReceiptImage());
    }

    @Test
    @DisplayName("CA-37 / RN-06: createFromRecurring de un ingreso con soporte lanza ValidationException y no guarda")
    void createFromRecurringIncomeWithReceipt() {
        RecurringTransaction origin = buildRecurring('I');
        Transaction draft = buildDraft(today(), "recibo.jpg");

        assertThrows(ValidationException.class, () -> service.createFromRecurring(origin, draft));

        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-49 / RN-16: createFromRecurring con una fecha posterior a hoy lanza ValidationException")
    void createFromRecurringWithFutureDate() {
        RecurringTransaction origin = buildRecurring('G');
        Transaction draft = buildDraft(today().plusDays(1), null);

        assertThrows(ValidationException.class, () -> service.createFromRecurring(origin, draft));

        verify(transactionRepository, never()).save(any());
    }

    private void stubFindExisting(Transaction existing) {
        when(transactionRepository.findByIdAndFinancialAccount_AccessAccount_Id(TRANSACTION_ID, USER_ID))
                .thenReturn(Optional.of(existing));
    }

    private void stubOwnAccount(FinancialAccount account) {
        when(financialAccountRepository.findByIdAndAccessAccount_Id(ACCOUNT_ID, USER_ID))
                .thenReturn(Optional.of(account));
    }

    private void stubVisibleCategory(Category category) {
        when(categoryRepository.findVisibleById(CATEGORY_ID, USER_ID)).thenReturn(Optional.of(category));
    }

    private void stubSave() {
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private FinancialAccount buildAccount(Character status) {
        return buildAccount(ACCOUNT_ID, status);
    }

    private FinancialAccount buildAccount(Long id, Character status) {
        return FinancialAccount.builder()
                .id(id)
                .accessAccount(AccessAccount.builder().id(USER_ID).build())
                .name("Cuenta de prueba")
                .status(status)
                .build();
    }

    private Category buildCategory(Character type, AccessAccount owner) {
        return buildCategory(CATEGORY_ID, type, owner);
    }

    private Category buildCategory(Long id, Character type, AccessAccount owner) {
        return Category.builder().id(id).accessAccount(owner).name("Categoría de prueba").type(type).build();
    }

    private RecurringTransaction buildRecurring(Character categoryType) {
        return RecurringTransaction.builder()
                .id(RECURRING_ID)
                .financialAccount(buildAccount('A'))
                .category(buildCategory(categoryType, null))
                .name("Membresía gimnasio")
                .description("Plantilla gimnasio")
                .amount(new BigDecimal("99000.00"))
                .frequency("M")
                .nextDate(LocalDate.of(2026, 11, 1))
                .status('A')
                .build();
    }

    private Transaction buildExisting() {
        Transaction existing = buildTransaction();
        existing.setRecurringTransaction(buildRecurring('G'));
        existing.setReceiptImage("viejo.jpg");
        return existing;
    }

    private Transaction buildChanges(LocalDate date, String receiptImage) {
        return Transaction.builder()
                .amount(new BigDecimal("20000.00"))
                .date(date)
                .description("Descripción nueva")
                .receiptImage(receiptImage)
                .build();
    }

    private Transaction buildTransaction() {
        return Transaction.builder()
                .id(TRANSACTION_ID)
                .financialAccount(buildAccount('A'))
                .category(buildCategory('G', null))
                .amount(new BigDecimal("15000.00"))
                .date(LocalDate.of(2026, 10, 15))
                .build();
    }

    private Transaction buildDraft(LocalDate date, String receiptImage) {
        return Transaction.builder()
                .amount(new BigDecimal("15000.00"))
                .date(date)
                .receiptImage(receiptImage)
                .build();
    }

    private LocalDate today() {
        return clock.today();
    }

    private static BusinessClock clockAt(String utcInstant) {
        return new BusinessClock(Clock.fixed(Instant.parse(utcInstant), ZoneOffset.UTC));
    }

    private TransactionServiceImpl serviceAt(String utcInstant) {
        return new TransactionServiceImpl(transactionRepository,
                new OwnershipLookup(financialAccountRepository, categoryRepository), clockAt(utcInstant));
    }
}
