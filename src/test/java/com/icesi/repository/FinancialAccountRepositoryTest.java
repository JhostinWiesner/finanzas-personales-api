package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.FinancialAccount;
import com.icesi.model.FinancialAccountType;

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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@DisplayName("Consultas de cuentas financieras")
class FinancialAccountRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private IFinancialAccountRepository accountRepository;

    private AccessAccount owner;
    private AccessAccount otherUser;
    private FinancialAccountType usedType;
    private FinancialAccountType unusedType;

    @BeforeEach
    void setUp() {
        owner = persistUser("dueno.cuentas@icesi.edu.co");
        otherUser = persistUser("otro.cuentas@icesi.edu.co");
        usedType = entityManager.persist(FinancialAccountType.builder().name("Tipo usado").build());
        unusedType = entityManager.persist(FinancialAccountType.builder().name("Tipo sin uso").build());
    }

    @Test
    @DisplayName("CA-14 / RN-22: el listado devuelve solo las cuentas del propietario, ordenadas por nombre")
    void listsOnlyOwnAccountsSortedByName() {
        persistAccount(owner, "Zeta", 'A');
        persistAccount(owner, "Alfa", 'R');
        persistAccount(otherUser, "Ajena", 'A');

        List<FinancialAccount> result = accountRepository.findByAccessAccount_IdOrderByNameAsc(owner.getId());

        assertEquals(List.of("Alfa", "Zeta"), result.stream().map(FinancialAccount::getName).toList());
    }

    @Test
    @DisplayName("CA-15: el filtro por estado separa activas (A) y archivadas (R)")
    void filtersByStatus() {
        persistAccount(owner, "Activa", 'A');
        persistAccount(owner, "Archivada", 'R');
        persistAccount(otherUser, "Ajena activa", 'A');

        List<FinancialAccount> active = accountRepository
                .findByAccessAccount_IdAndStatusOrderByNameAsc(owner.getId(), 'A');
        List<FinancialAccount> archived = accountRepository
                .findByAccessAccount_IdAndStatusOrderByNameAsc(owner.getId(), 'R');

        assertEquals(List.of("Activa"), active.stream().map(FinancialAccount::getName).toList());
        assertEquals(List.of("Archivada"), archived.stream().map(FinancialAccount::getName).toList());
    }

    @Test
    @DisplayName("CA-02 / CA-05 / RN-01: las cuentas activas del usuario salen por id ascendente, sin archivadas ni ajenas")
    void listsOnlyOwnActiveAccountsById() {
        FinancialAccount zeta = persistAccount(owner, "Zeta", 'A');
        persistAccount(owner, "Archivada", 'R');
        persistAccount(otherUser, "Ajena", 'A');
        FinancialAccount alfa = persistAccount(owner, "Alfa", 'A');

        List<FinancialAccount> result = accountRepository
                .findByAccessAccount_IdAndStatusOrderByIdAsc(owner.getId(), 'A');

        assertEquals(List.of(zeta.getId(), alfa.getId()), result.stream().map(FinancialAccount::getId).toList());
    }

    @Test
    @DisplayName("CA-14: el listado trae el tipo de cuenta ya cargado (sin consultas adicionales)")
    void listLoadsAccountType() {
        persistAccount(owner, "Con tipo", 'A');
        entityManager.flush();
        entityManager.clear();

        FinancialAccount result = accountRepository.findByAccessAccount_IdOrderByNameAsc(owner.getId()).get(0);

        assertTrue(entityManager.getEntityManager().getEntityManagerFactory().getPersistenceUnitUtil()
                .isLoaded(result, "financialAccountType"));
        assertEquals("Tipo usado", result.getFinancialAccountType().getName());
    }

    @Test
    @DisplayName("RN-05: existsByFinancialAccountType_Id es verdadero con una cuenta asociada y falso sin ella")
    void existsByAccountType() {
        persistAccount(owner, "Cuenta del tipo", 'A');
        entityManager.flush();

        assertTrue(accountRepository.existsByFinancialAccountType_Id(usedType.getId()));
        assertFalse(accountRepository.existsByFinancialAccountType_Id(unusedType.getId()));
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

    private FinancialAccount persistAccount(AccessAccount accountOwner, String name, char status) {
        return entityManager.persist(FinancialAccount.builder()
                .accessAccount(accountOwner)
                .financialAccountType(usedType)
                .name(name)
                .initialBalance(BigDecimal.ZERO)
                .status(status)
                .build());
    }
}
