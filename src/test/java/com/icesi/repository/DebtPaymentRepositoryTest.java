package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Debt;
import com.icesi.model.DebtPayment;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties = "spring.sql.init.mode=never", showSql = false)
@DisplayName("Repositorio de abonos: agregados y relación con la deuda")
class DebtPaymentRepositoryTest {

    @Autowired private IDebtPaymentRepository repository;
    @Autowired private EntityManager entityManager;
    private AccessAccount owner;
    private AccessAccount other;
    private Debt debt;
    private Debt emptyDebt;
    private DebtPayment payment;

    @BeforeEach
    void setUp() {
        owner = account("owner@icesi.edu.co");
        other = account("other@icesi.edu.co");
        debt = debt(owner);
        emptyDebt = debt(owner);
        payment = payment(debt, "30000.00", LocalDate.of(2026, 11, 2));
        payment(debt, "20000.00", LocalDate.of(2026, 11, 3));
        payment(debt(other), "90000.00", LocalDate.of(2026, 11, 2));
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("CA-03: suma solo pagos de la deuda y devuelve cero sin registros")
    void shouldSumOnlyPaymentsOfRequestedDebt() {
        assertEquals(0, new BigDecimal("50000.00").compareTo(repository.sumByDebtId(debt.getId())));
        assertEquals(0, BigDecimal.ZERO.compareTo(repository.sumByDebtId(emptyDebt.getId())));
        assertEquals(0, BigDecimal.ZERO.compareTo(repository.sumByDebtId(Long.MAX_VALUE)));
    }

    @Test
    @DisplayName("CA-16: filtra listado de abonos por deuda y propietario")
    void shouldScopePaymentListToDebtAndOwner() {
        assertEquals(2, repository.findByDebtIdAndDebtAccessAccountId(debt.getId(), owner.getId()).size());
        assertTrue(repository.findByDebtIdAndDebtAccessAccountId(debt.getId(), other.getId()).isEmpty());
        assertTrue(repository.findByDebtIdAndDebtAccessAccountId(emptyDebt.getId(), owner.getId()).isEmpty());
    }

    @Test
    @DisplayName("CA-14: consultar un pago valida tanto el padre como su propietario")
    void shouldRejectPaymentUnderDifferentDebtOrOwner() {
        assertTrue(repository.findByIdAndDebtIdAndDebtAccessAccountId(
                payment.getId(), debt.getId(), owner.getId()).isPresent());
        assertTrue(repository.findByIdAndDebtIdAndDebtAccessAccountId(
                payment.getId(), emptyDebt.getId(), owner.getId()).isEmpty());
        assertTrue(repository.findByIdAndDebtIdAndDebtAccessAccountId(
                payment.getId(), debt.getId(), other.getId()).isEmpty());
        assertTrue(repository.findByIdAndDebtIdAndDebtAccessAccountId(
                Long.MAX_VALUE, debt.getId(), owner.getId()).isEmpty());
    }

    @Test
    @DisplayName("CA-08: identifica deudas que tienen pagos antes de eliminarlas")
    void shouldDetectPaymentDependencies() {
        assertTrue(repository.existsByDebtId(debt.getId()));
        assertFalse(repository.existsByDebtId(emptyDebt.getId()));
    }

    @Test
    @DisplayName("CA-23: detecta abonos anteriores al nuevo origen, con comparación estricta")
    void shouldDetectPaymentsBeforeProposedOrigin() {
        assertTrue(repository.existsByDebtIdAndDateBefore(debt.getId(), LocalDate.of(2026, 11, 3)));
        assertFalse(repository.existsByDebtIdAndDateBefore(debt.getId(), LocalDate.of(2026, 11, 2)));
        assertFalse(repository.existsByDebtIdAndDateBefore(emptyDebt.getId(), LocalDate.of(2026, 12, 1)));
    }

    private AccessAccount account(String email) {
        AccessAccount account = AccessAccount.builder().email(email).passwordHash("test-hash")
                .fullName("Usuario de prueba").status('A').registrationDate(LocalDate.of(2026, 1, 1)).build();
        entityManager.persist(account);
        return account;
    }

    private Debt debt(AccessAccount account) {
        Debt result = Debt.builder().accessAccount(account).counterparty("Librería").type('D')
                .totalAmount(new BigDecimal("100000.00")).originDate(LocalDate.of(2026, 11, 1))
                .dueDate(LocalDate.of(2026, 12, 1)).status('P').build();
        entityManager.persist(result);
        return result;
    }

    private DebtPayment payment(Debt parent, String amount, LocalDate date) {
        DebtPayment result = DebtPayment.builder().debt(parent).amount(new BigDecimal(amount)).date(date).build();
        entityManager.persist(result);
        return result;
    }
}
