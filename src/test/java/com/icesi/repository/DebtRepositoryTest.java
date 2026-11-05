package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Debt;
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
}
