package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Debt;
import com.icesi.model.DebtPayment;
import com.icesi.repository.projection.UpcomingDebtView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@DisplayName("Consulta de deudas próximas a vencer para reportes")
class DebtReportQueriesTest {

    private static final LocalDate LIMIT = LocalDate.of(2026, 12, 8);

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private IDebtRepository debtRepository;

    private AccessAccount owner;
    private AccessAccount otherUser;

    @BeforeEach
    void setUp() {
        owner = persistUser("dueno.deudas@icesi.edu.co");
        otherUser = persistUser("otro.deudas@icesi.edu.co");
    }

    @Test
    @DisplayName("CA-03 / RN-08: incluye una deuda vencida y una que vence justo en el límite, ordenadas por vencimiento")
    void includesOverdueAndLimitOrderedByDueDate() {
        Debt atLimit = persistDebt(owner, "Banco", 'D', "500000.00", LIMIT, 'P');
        Debt overdue = persistDebt(owner, "Ana", 'A', "80000.00", LocalDate.of(2026, 10, 1), 'P');
        entityManager.flush();

        List<UpcomingDebtView> debts = debtRepository.findPendingDueUntil(owner.getId(), LIMIT);

        assertEquals(2, debts.size());
        assertEquals(overdue.getId(), debts.get(0).getDebtId());
        assertEquals(atLimit.getId(), debts.get(1).getDebtId());
        assertEquals("Ana", debts.get(0).getCounterparty());
        assertEquals(LocalDate.of(2026, 10, 1), debts.get(0).getDueDate());
    }

    @Test
    @DisplayName("CA-04 / RN-08: excluye una deuda cerrada y una que vence después del límite")
    void excludesClosedAndAfterLimit() {
        persistDebt(owner, "Cerrada", 'D', "10000.00", LocalDate.of(2026, 11, 20), 'C');
        persistDebt(owner, "Posterior", 'D', "10000.00", LIMIT.plusDays(1), 'P');
        entityManager.flush();

        assertTrue(debtRepository.findPendingDueUntil(owner.getId(), LIMIT).isEmpty());
    }

    @Test
    @DisplayName("CA-06: excluye las deudas de otro usuario")
    void excludesOtherUser() {
        Debt own = persistDebt(owner, "Propia", 'D', "10000.00", LocalDate.of(2026, 11, 20), 'P');
        persistDebt(otherUser, "Ajena", 'D', "20000.00", LocalDate.of(2026, 11, 20), 'P');
        entityManager.flush();

        List<UpcomingDebtView> debts = debtRepository.findPendingDueUntil(owner.getId(), LIMIT);

        assertEquals(1, debts.size());
        assertEquals(own.getId(), debts.get(0).getDebtId());
    }

    @Test
    @DisplayName("RN-08: el saldo pendiente descuenta los abonos de la deuda")
    void pendingAmountSubtractsPayments() {
        Debt debt = persistDebt(owner, "Banco", 'D', "300000.00", LocalDate.of(2026, 11, 30), 'P');
        persistPayment(debt, "100000.00");
        persistPayment(debt, "50000.50");
        entityManager.flush();

        List<UpcomingDebtView> debts = debtRepository.findPendingDueUntil(owner.getId(), LIMIT);

        assertEquals(1, debts.size());
        assertAmount("149999.50", debts.get(0).getPendingAmount());
    }

    @Test
    @DisplayName("RN-08: una deuda sin abonos devuelve su total como saldo pendiente")
    void pendingAmountWithoutPaymentsIsTotal() {
        persistDebt(owner, "Banco", 'D', "75000.00", LocalDate.of(2026, 11, 30), 'P');
        entityManager.flush();

        assertAmount("75000.00", debtRepository.findPendingDueUntil(owner.getId(), LIMIT).get(0).getPendingAmount());
    }

    @Test
    @DisplayName("CA-03 / RN-08: incluye deudas de ambos tipos (D y A)")
    void includesBothTypes() {
        persistDebt(owner, "Le debo", 'D', "10000.00", LocalDate.of(2026, 11, 15), 'P');
        persistDebt(owner, "Me debe", 'A', "20000.00", LocalDate.of(2026, 11, 16), 'P');
        entityManager.flush();

        List<UpcomingDebtView> debts = debtRepository.findPendingDueUntil(owner.getId(), LIMIT);

        assertEquals(2, debts.size());
        assertEquals('D', debts.get(0).getType());
        assertEquals('A', debts.get(1).getType());
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual));
    }

    private AccessAccount persistUser(String email) {
        return entityManager.persist(AccessAccount.builder()
                .email(email)
                .passwordHash("hash")
                .fullName("Usuario de prueba")
                .status('A')
                .registrationDate(LocalDate.of(2026, 1, 1))
                .build());
    }

    private Debt persistDebt(AccessAccount debtOwner, String counterparty, char type, String total,
                             LocalDate dueDate, char status) {
        return entityManager.persist(Debt.builder()
                .accessAccount(debtOwner)
                .counterparty(counterparty)
                .type(type)
                .totalAmount(new BigDecimal(total))
                .originDate(LocalDate.of(2026, 1, 15))
                .dueDate(dueDate)
                .status(status)
                .build());
    }

    private DebtPayment persistPayment(Debt debt, String amount) {
        return entityManager.persist(DebtPayment.builder()
                .debt(debt)
                .amount(new BigDecimal(amount))
                .date(LocalDate.of(2026, 2, 1))
                .build());
    }
}
