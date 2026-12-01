package com.icesi.mocks;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.FinancialAccount;
import com.icesi.model.FinancialAccountType;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.ICategoryRepository;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.IFinancialAccountTypeRepository;
import com.icesi.repository.IPlanContributionRepository;
import com.icesi.repository.IRecurringTransactionRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.service.OwnershipLookup;
import com.icesi.service.impl.FinancialAccountServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests para FinancialAccountServiceImpl")
class FinancialAccountServiceImplTest {

    private static final Long USER_ID = 7L;
    private static final Long ACCOUNT_ID = 11L;
    private static final Long TYPE_ID = 3L;

    @Mock
    private IFinancialAccountRepository accountRepository;
    @Mock
    private IFinancialAccountTypeRepository typeRepository;
    @Mock
    private IAccessAccountRepository accessAccountRepository;
    @Mock
    private ITransactionRepository transactionRepository;
    @Mock
    private IRecurringTransactionRepository recurringRepository;
    @Mock
    private IPlanContributionRepository contributionRepository;

    @Mock
    private ICategoryRepository categoryRepository;

    private FinancialAccountServiceImpl service;

    @BeforeEach
    void setUpService() {
        service = new FinancialAccountServiceImpl(accountRepository, typeRepository, accessAccountRepository, transactionRepository,
                recurringRepository, contributionRepository,
                new OwnershipLookup(accountRepository, categoryRepository));
    }

    private FinancialAccountType type() {
        return FinancialAccountType.builder().id(TYPE_ID).name("Cuenta Bancaria").build();
    }

    private FinancialAccount existing(char status) {
        return FinancialAccount.builder().id(ACCOUNT_ID).name("Ahorros").initialBalance(new BigDecimal("1000.00"))
                .status(status).financialAccountType(type()).build();
    }

    private void givenOwnAccount(FinancialAccount account) {
        when(accountRepository.findByIdAndAccessAccount_Id(ACCOUNT_ID, USER_ID)).thenReturn(Optional.of(account));
    }

    @Test
    @DisplayName("CA-14: findAll sin filtro devuelve todas las cuentas del usuario")
    void findAllWithoutFilter() {
        List<FinancialAccount> all = List.of(existing('A'));
        when(accountRepository.findByAccessAccount_IdOrderByNameAsc(USER_ID)).thenReturn(all);

        assertEquals(all, service.findAll(USER_ID, null));
    }

    @Test
    @DisplayName("CA-15: findAll con estado A o R usa el listado filtrado")
    void findAllWithStatus() {
        List<FinancialAccount> active = List.of(existing('A'));
        List<FinancialAccount> archived = List.of(existing('R'));
        when(accountRepository.findByAccessAccount_IdAndStatusOrderByNameAsc(USER_ID, 'A')).thenReturn(active);
        when(accountRepository.findByAccessAccount_IdAndStatusOrderByNameAsc(USER_ID, 'R')).thenReturn(archived);

        assertEquals(active, service.findAll(USER_ID, 'A'));
        assertEquals(archived, service.findAll(USER_ID, 'R'));
    }

    @Test
    @DisplayName("CA-15: findAll con estado X lanza ValidationException")
    void findAllInvalidStatus() {
        assertThrows(ValidationException.class, () -> service.findAll(USER_ID, 'X'));
    }

    @Test
    @DisplayName("CA-16: findById de una cuenta propia la devuelve")
    void findByIdOwn() {
        FinancialAccount account = existing('A');
        givenOwnAccount(account);

        assertSame(account, service.findById(USER_ID, ACCOUNT_ID));
    }

    @Test
    @DisplayName("CA-17 / RN-01: findById de una cuenta ajena lanza EntityNotFoundException")
    void findByIdForeign() {
        when(accountRepository.findByIdAndAccessAccount_Id(ACCOUNT_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.findById(USER_ID, ACCOUNT_ID));
    }

    @Test
    @DisplayName("CA-20 / RN-20: create asigna propietario y estado 'A', y recorta el nombre")
    void createValid() {
        AccessAccount owner = AccessAccount.builder().id(USER_ID).build();
        when(typeRepository.findById(TYPE_ID)).thenReturn(Optional.of(type()));
        when(accessAccountRepository.findById(USER_ID)).thenReturn(Optional.of(owner));
        when(accountRepository.save(any(FinancialAccount.class))).thenAnswer(i -> i.getArgument(0));
        FinancialAccount input = FinancialAccount.builder().name("  Nequi  ")
                .initialBalance(new BigDecimal("500.00")).status('R').build();

        FinancialAccount result = service.create(USER_ID, input, TYPE_ID);

        assertEquals("Nequi", result.getName());
        assertSame(owner, result.getAccessAccount());
        assertEquals('A', result.getStatus());
        assertEquals(TYPE_ID, result.getFinancialAccountType().getId());
    }

    @Test
    @DisplayName("CA-21: create con saldo inicial 0 guarda")
    void createWithZeroInitialBalance() {
        when(typeRepository.findById(TYPE_ID)).thenReturn(Optional.of(type()));
        when(accessAccountRepository.findById(USER_ID))
                .thenReturn(Optional.of(AccessAccount.builder().id(USER_ID).build()));
        when(accountRepository.save(any(FinancialAccount.class))).thenAnswer(i -> i.getArgument(0));

        FinancialAccount result = service.create(USER_ID,
                FinancialAccount.builder().name("Vacía").initialBalance(BigDecimal.ZERO).build(), TYPE_ID);

        assertEquals(0, BigDecimal.ZERO.compareTo(result.getInitialBalance()));
    }

    @Test
    @DisplayName("CA-23: create con tipo inexistente lanza EntityNotFoundException y no guarda")
    void createUnknownType() {
        when(typeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.create(USER_ID,
                FinancialAccount.builder().name("X").initialBalance(BigDecimal.ZERO).build(), 99L));
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-25 / RN-21: update copia nombre, tipo y estado")
    void updateCopiesFields() {
        FinancialAccount account = existing('A');
        givenOwnAccount(account);
        FinancialAccountType newType = FinancialAccountType.builder().id(4L).name("Efectivo").build();
        when(typeRepository.findById(4L)).thenReturn(Optional.of(newType));
        when(accountRepository.save(account)).thenReturn(account);

        FinancialAccount result = service.update(USER_ID, ACCOUNT_ID,
                FinancialAccount.builder().name(" Nuevo nombre ").status('R').build(), 4L);

        assertEquals("Nuevo nombre", result.getName());
        assertSame(newType, result.getFinancialAccountType());
        assertEquals('R', result.getStatus());
    }

    @Test
    @DisplayName("CA-26 / CA-62 / RN-06: update no cambia initialBalance aunque los cambios lo traigan")
    void updateKeepsInitialBalance() {
        FinancialAccount account = existing('A');
        givenOwnAccount(account);
        when(typeRepository.findById(TYPE_ID)).thenReturn(Optional.of(type()));
        when(accountRepository.save(account)).thenReturn(account);

        FinancialAccount result = service.update(USER_ID, ACCOUNT_ID, FinancialAccount.builder()
                .name("Ahorros").initialBalance(new BigDecimal("999999.00")).status('A').build(), TYPE_ID);

        assertEquals(0, new BigDecimal("1000.00").compareTo(result.getInitialBalance()));
    }

    @Test
    @DisplayName("CA-25 / RN-20: update edita y reactiva una cuenta archivada")
    void updateReactivatesArchived() {
        FinancialAccount account = existing('R');
        givenOwnAccount(account);
        when(typeRepository.findById(TYPE_ID)).thenReturn(Optional.of(type()));
        when(accountRepository.save(account)).thenReturn(account);

        FinancialAccount result = service.update(USER_ID, ACCOUNT_ID,
                FinancialAccount.builder().name("Reactivada").status('A').build(), TYPE_ID);

        assertEquals('A', result.getStatus());
        assertEquals("Reactivada", result.getName());
    }

    @Test
    @DisplayName("CA-28: update con tipo inexistente lanza EntityNotFoundException y deja la cuenta intacta")
    void updateUnknownType() {
        FinancialAccount account = existing('A');
        givenOwnAccount(account);
        when(typeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.update(USER_ID, ACCOUNT_ID,
                FinancialAccount.builder().name("Otro").status('A').build(), 99L));
        assertEquals("Ahorros", account.getName());
        verify(accountRepository, never()).save(any());
    }

    @Test
    @DisplayName("CA-29: update y delete de una cuenta ajena lanzan EntityNotFoundException")
    void updateAndDeleteForeign() {
        when(accountRepository.findByIdAndAccessAccount_Id(ACCOUNT_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.update(USER_ID, ACCOUNT_ID,
                FinancialAccount.builder().name("X").status('A').build(), TYPE_ID));
        assertThrows(EntityNotFoundException.class, () -> service.delete(USER_ID, ACCOUNT_ID));
        verify(accountRepository, never()).delete(any());
    }

    @Test
    @DisplayName("CA-30 / RN-22: delete sin historial borra la cuenta")
    void deleteWithoutHistory() {
        FinancialAccount account = existing('A');
        givenOwnAccount(account);

        service.delete(USER_ID, ACCOUNT_ID);

        verify(accountRepository).delete(account);
    }

    @Test
    @DisplayName("CA-61 / RN-22: delete con movimientos lanza ConflictException y no borra")
    void deleteWithTransactions() {
        givenOwnAccount(existing('A'));
        when(transactionRepository.existsByFinancialAccount_Id(ACCOUNT_ID)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.delete(USER_ID, ACCOUNT_ID));
        verify(accountRepository, never()).delete(any());
    }

    @Test
    @DisplayName("CA-61 / RN-22: delete con recurrentes lanza ConflictException y no borra")
    void deleteWithRecurring() {
        givenOwnAccount(existing('A'));
        when(transactionRepository.existsByFinancialAccount_Id(ACCOUNT_ID)).thenReturn(false);
        when(recurringRepository.existsByFinancialAccount_Id(ACCOUNT_ID)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.delete(USER_ID, ACCOUNT_ID));
        verify(accountRepository, never()).delete(any());
    }

    @Test
    @DisplayName("CA-61 / RN-22: delete con aportes (incluso retirados) lanza ConflictException y no borra")
    void deleteWithContributions() {
        givenOwnAccount(existing('A'));
        when(transactionRepository.existsByFinancialAccount_Id(ACCOUNT_ID)).thenReturn(false);
        when(recurringRepository.existsByFinancialAccount_Id(ACCOUNT_ID)).thenReturn(false);
        when(contributionRepository.existsByFinancialAccount_Id(ACCOUNT_ID)).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.delete(USER_ID, ACCOUNT_ID));
        verify(accountRepository, never()).delete(any());
    }
}
