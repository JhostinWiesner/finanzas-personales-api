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
import com.icesi.service.impl.TransactionServiceImpl;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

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

    @Mock
    private ITransactionRepository transactionRepository;
    @Mock
    private IFinancialAccountRepository financialAccountRepository;
    @Mock
    private ICategoryRepository categoryRepository;

    @InjectMocks
    private TransactionServiceImpl service;

    @Test
    @DisplayName("CA-01 / CA-02: findAll consulta con los filtros y ordena por fecha descendente")
    void findAllWithFilters() {
        List<Transaction> expected = List.of(buildTransaction());
        Sort byDateDescending = Sort.by(Sort.Direction.DESC, "date");
        when(transactionRepository.findAll(any(Specification.class), eq(byDateDescending))).thenReturn(expected);

        List<Transaction> result = service.findAll(USER_ID, ACCOUNT_ID,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));

        assertSame(expected, result);
        ArgumentCaptor<Specification<Transaction>> captor = ArgumentCaptor.forClass(Specification.class);
        verify(transactionRepository).findAll(captor.capture(), eq(byDateDescending));
        assertNotNull(captor.getValue());
    }

    @Test
    @DisplayName("CA-01: findAll sin filtros consulta solo los movimientos del usuario")
    void findAllWithoutFilters() {
        List<Transaction> expected = List.of(buildTransaction(), buildTransaction());
        when(transactionRepository.findAll(any(Specification.class), any(Sort.class))).thenReturn(expected);

        List<Transaction> result = service.findAll(USER_ID, null, null, null);

        assertEquals(2, result.size());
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
        Transaction draft = buildDraft(LocalDate.now(), null);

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

        Transaction result = service.create(USER_ID, buildDraft(LocalDate.now(), null), ACCOUNT_ID, CATEGORY_ID);

        assertSame(ownCategory, result.getCategory());
    }

    @Test
    @DisplayName("CA-07: create de un ingreso sin soporte se guarda")
    void createIncomeWithoutReceipt() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('I', null));
        stubSave();

        Transaction result = service.create(USER_ID, buildDraft(LocalDate.now(), null), ACCOUNT_ID, CATEGORY_ID);

        assertNotNull(result);
    }

    @Test
    @DisplayName("CA-11: create de un gasto con soporte guarda el soporte")
    void createExpenseWithReceipt() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        stubSave();

        Transaction result = service.create(USER_ID, buildDraft(LocalDate.now(), "recibo.jpg"),
                ACCOUNT_ID, CATEGORY_ID);

        assertEquals("recibo.jpg", result.getReceiptImage());
    }

    @Test
    @DisplayName("CA-10 / RN-06: create de un ingreso con soporte lanza ValidationException y no guarda")
    void createIncomeWithReceipt() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('I', null));
        Transaction draft = buildDraft(LocalDate.now(), "recibo.jpg");

        assertThrows(ValidationException.class, () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-12 / RN-03: create con una cuenta ajena lanza EntityNotFoundException y no guarda")
    void createWithForeignAccount() {
        when(financialAccountRepository.findByIdAndAccessAccount_Id(ACCOUNT_ID, USER_ID))
                .thenReturn(Optional.empty());
        Transaction draft = buildDraft(LocalDate.now(), null);

        assertThrows(EntityNotFoundException.class, () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        verifyNoInteractions(categoryRepository);
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-13 / RN-03: create con una categoría ajena lanza EntityNotFoundException y no guarda")
    void createWithForeignCategory() {
        stubOwnAccount(buildAccount('A'));
        when(categoryRepository.findVisibleById(CATEGORY_ID, USER_ID)).thenReturn(Optional.empty());
        Transaction draft = buildDraft(LocalDate.now(), null);

        assertThrows(EntityNotFoundException.class, () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-48 / RN-15: create sobre una cuenta archivada lanza ValidationException y no guarda")
    void createOnArchivedAccount() {
        stubOwnAccount(buildAccount('R'));
        Transaction draft = buildDraft(LocalDate.now(), null);

        assertThrows(ValidationException.class, () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        verifyNoInteractions(categoryRepository);
        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-49 / RN-16: create con una fecha posterior a hoy lanza ValidationException y no guarda")
    void createWithFutureDate() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        Transaction draft = buildDraft(LocalDate.now().plusDays(1), null);

        assertThrows(ValidationException.class, () -> service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID));

        verify(transactionRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-49 / RN-16: create con la fecha de hoy se acepta")
    void createWithTodayDate() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        stubSave();

        Transaction result = service.create(USER_ID, buildDraft(LocalDate.now(), null), ACCOUNT_ID, CATEGORY_ID);

        assertEquals(LocalDate.now(), result.getDate());
    }

    @Test
    @DisplayName("RN-17: create ignora la referencia a un recurrente que llegue en el borrador")
    void createIgnoresRecurringReference() {
        stubOwnAccount(buildAccount('A'));
        stubVisibleCategory(buildCategory('G', null));
        stubSave();
        Transaction draft = buildDraft(LocalDate.now(), null);
        draft.setRecurringTransaction(RecurringTransaction.builder().id(99L).build());

        Transaction result = service.create(USER_ID, draft, ACCOUNT_ID, CATEGORY_ID);

        assertNull(result.getRecurringTransaction());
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
        return FinancialAccount.builder()
                .id(ACCOUNT_ID)
                .accessAccount(AccessAccount.builder().id(USER_ID).build())
                .name("Cuenta de prueba")
                .status(status)
                .build();
    }

    private Category buildCategory(Character type, AccessAccount owner) {
        return Category.builder().id(CATEGORY_ID).accessAccount(owner).name("Categoría de prueba").type(type).build();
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
}
