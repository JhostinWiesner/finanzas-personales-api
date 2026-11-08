package com.icesi.mocks;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.model.FinancialAccount;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.IPlanContributionRepository;
import com.icesi.repository.ITransactionRepository;
import com.icesi.service.impl.BalanceServiceImpl;
import com.icesi.service.result.AccountBalance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Tests para BalanceServiceImpl")
class BalanceServiceImplTest {

    private static final Long USER_ID = 7L;
    private static final Long ACCOUNT_ID = 11L;

    @Mock
    private IFinancialAccountRepository accountRepository;
    @Mock
    private ITransactionRepository transactionRepository;
    @Mock
    private IPlanContributionRepository contributionRepository;

    @InjectMocks
    private BalanceServiceImpl service;

    private void givenAccount(String initial, Character status) {
        when(accountRepository.findByIdAndAccessAccount_Id(ACCOUNT_ID, USER_ID)).thenReturn(Optional.of(
                FinancialAccount.builder().id(ACCOUNT_ID).initialBalance(new BigDecimal(initial))
                        .status(status).build()));
    }

    private void givenSums(String net, String contributions) {
        when(transactionRepository.sumSignedAmountByAccount(ACCOUNT_ID)).thenReturn(new BigDecimal(net));
        when(contributionRepository.sumActiveContributionsByAccount(ACCOUNT_ID))
                .thenReturn(new BigDecimal(contributions));
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), "esperado " + expected + " y fue " + actual);
    }

    @Test
    @DisplayName("CA-32 / RN-09: saldo = inicial + neto de movimientos − aportes activos")
    void balanceWithAllComponents() {
        givenAccount("100000.00", 'A');
        givenSums("50000.00", "20000.00");

        AccountBalance result = service.getBalance(USER_ID, ACCOUNT_ID);

        assertEquals(ACCOUNT_ID, result.accountId());
        assertAmount("100000.00", result.initialBalance());
        assertAmount("50000.00", result.transactionsNet());
        assertAmount("20000.00", result.activeContributions());
        assertAmount("130000.00", result.currentBalance());
    }

    @Test
    @DisplayName("CA-33: cuenta sin movimientos ni aportes → saldo igual al inicial")
    void balanceWithoutActivity() {
        givenAccount("250000.00", 'A');
        givenSums("0", "0");

        AccountBalance result = service.getBalance(USER_ID, ACCOUNT_ID);

        assertAmount("0.00", result.transactionsNet());
        assertAmount("0.00", result.activeContributions());
        assertAmount("250000.00", result.currentBalance());
    }

    @Test
    @DisplayName("CA-34: neto negativo y aportes mayores a lo disponible → saldo negativo tal cual")
    void negativeBalanceIsReturned() {
        givenAccount("10000.00", 'A');
        givenSums("-30000.00", "5000.00");

        assertAmount("-25000.00", service.getBalance(USER_ID, ACCOUNT_ID).currentBalance());
    }

    @Test
    @DisplayName("CA-37 / RN-08: una cuenta archivada también calcula su saldo")
    void archivedAccountCalculates() {
        givenAccount("1000.00", 'R');
        givenSums("500.00", "0");

        assertAmount("1500.00", service.getBalance(USER_ID, ACCOUNT_ID).currentBalance());
    }

    @Test
    @DisplayName("CA-39 / RN-01: cuenta ajena o inexistente → EntityNotFoundException sin consultar las sumas")
    void foreignAccountNotFound() {
        when(accountRepository.findByIdAndAccessAccount_Id(ACCOUNT_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> service.getBalance(USER_ID, ACCOUNT_ID));
        verifyNoInteractions(transactionRepository, contributionRepository);
    }

    @Test
    @DisplayName("RN-09: los cuatro valores se devuelven con escala 2")
    void allValuesHaveScaleTwo() {
        givenAccount("100", 'A');
        givenSums("50", "20");

        AccountBalance result = service.getBalance(USER_ID, ACCOUNT_ID);

        assertEquals(2, result.initialBalance().scale());
        assertEquals(2, result.transactionsNet().scale());
        assertEquals(2, result.activeContributions().scale());
        assertEquals(2, result.currentBalance().scale());
    }
}
