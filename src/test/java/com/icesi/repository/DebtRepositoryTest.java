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
@DisplayName("Repositorio de deudas: pertenencia y bloqueo")
class DebtRepositoryTest {

    @Autowired private IDebtRepository repository;
    @Autowired private EntityManager entityManager;
    private AccessAccount owner;
    private AccessAccount other;
    private Debt debt;

    @BeforeEach
    void setUp() {
        owner = account("owner@icesi.edu.co");
        other = account("other@icesi.edu.co");
        debt = Debt.builder().accessAccount(owner).counterparty("Librería").type('D')
                .totalAmount(new BigDecimal("100000.00"))
                .originDate(LocalDate.of(2026, 11, 1)).dueDate(LocalDate.of(2026, 12, 1))
                .status('P').build();
        entityManager.persist(debt);
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("CA-01: lista solo las deudas del propietario y retorna vacío para otro usuario")
    void shouldListOnlyOwnedDebts() {
        assertEquals(1, repository.findByAccessAccountId(owner.getId()).size());
        assertEquals(debt.getId(), repository.findByAccessAccountId(owner.getId()).get(0).getId());
        assertTrue(repository.findByAccessAccountId(other.getId()).isEmpty());
    }

    @Test
    @DisplayName("CA-04: consultar por id no permite leer deuda ajena o inexistente")
    void shouldScopeDebtLookupToOwner() {
        assertTrue(repository.findByIdAndAccessAccountId(debt.getId(), owner.getId()).isPresent());
        assertTrue(repository.findByIdAndAccessAccountId(debt.getId(), other.getId()).isEmpty());
        assertTrue(repository.findByIdAndAccessAccountId(Long.MAX_VALUE, owner.getId()).isEmpty());
    }

    @Test
    @DisplayName("RN-07: la consulta de escritura bloquea una deuda propia sin devolver una ajena")
    void shouldLockOnlyOwnedDebt() {
        assertEquals(debt.getId(), repository.findOwnedByIdForUpdate(debt.getId(), owner.getId())
                .orElseThrow().getId());
        assertTrue(repository.findOwnedByIdForUpdate(debt.getId(), other.getId()).isEmpty());
        assertTrue(repository.findOwnedByIdForUpdate(Long.MAX_VALUE, owner.getId()).isEmpty());
    }

    private AccessAccount account(String email) {
        AccessAccount account = AccessAccount.builder().email(email).passwordHash("test-hash")
                .fullName("Usuario de prueba").status('A').registrationDate(LocalDate.of(2026, 1, 1)).build();
        entityManager.persist(account);
        return account;
    }

    @Test
    @DisplayName("CA-03/04: saldo sin pagos y propiedad se resuelven en una sola consulta")
    void shouldReadUnpaidBalanceWithOwnerFilter() {
        var snapshot = repository.findBalanceByIdAndAccessAccountId(debt.getId(), owner.getId()).orElseThrow();
        assertEquals(debt.getId(), snapshot.getDebtId());
        assertEquals(0, BigDecimal.ZERO.compareTo(snapshot.getPaidAmount()));
        assertEquals(0, debt.getTotalAmount().compareTo(snapshot.getPendingAmount()));
        assertEquals('P', snapshot.getStatus());
        assertTrue(repository.findBalanceByIdAndAccessAccountId(debt.getId(), other.getId()).isEmpty());
        assertTrue(repository.findBalanceByIdAndAccessAccountId(Long.MAX_VALUE, owner.getId()).isEmpty());
    }

    @Test
    @DisplayName("CA-03: saldo agrupa pagos y conserva total, pendiente y estado consistentes")
    void shouldReadSettledBalanceFromAggregate() {
        Debt managed = entityManager.find(Debt.class, debt.getId());
        entityManager.persist(DebtPayment.builder().debt(managed).amount(new BigDecimal("40000.00"))
                .date(LocalDate.of(2026, 11, 2)).build());
        entityManager.persist(DebtPayment.builder().debt(managed).amount(new BigDecimal("60000.00"))
                .date(LocalDate.of(2026, 11, 3)).build());
        managed.setStatus('C');
        entityManager.flush();
        entityManager.clear();
        var snapshot = repository.findBalanceByIdAndAccessAccountId(debt.getId(), owner.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("100000.00").compareTo(snapshot.getTotalAmount()));
        assertEquals(0, snapshot.getTotalAmount().compareTo(snapshot.getPaidAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(snapshot.getPendingAmount()));
        assertEquals('C', snapshot.getStatus());
    }
}
