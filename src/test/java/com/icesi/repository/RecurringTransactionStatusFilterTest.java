package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.FinancialAccountType;
import com.icesi.model.RecurringTransaction;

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
@DisplayName("Filtro por estado de IRecurringTransactionRepository contra la base de datos")
class RecurringTransactionStatusFilterTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private IRecurringTransactionRepository repository;

    private AccessAccount owner;
    private AccessAccount otherUser;
    private RecurringTransaction activeLater;
    private RecurringTransaction activeSooner;
    private RecurringTransaction suspended;
    private RecurringTransaction discontinued;
    private RecurringTransaction foreignActive;

    @BeforeEach
    void setUp() {
        owner = persistUser("dueno.recurrentes@icesi.edu.co");
        otherUser = persistUser("otro.recurrentes@icesi.edu.co");
        FinancialAccountType type = entityManager.persist(FinancialAccountType.builder().name("Tipo de prueba").build());
        FinancialAccount ownAccount = persistAccount(owner, type, "Cuenta propia");
        FinancialAccount foreignAccount = persistAccount(otherUser, type, "Cuenta ajena");
        Category expense = entityManager.persist(Category.builder().name("Gasto de prueba").type('G').build());

        activeLater = persistRecurring(ownAccount, expense, "Arriendo", LocalDate.of(2026, 12, 1), 'A');
        activeSooner = persistRecurring(ownAccount, expense, "Internet", LocalDate.of(2026, 11, 15), 'A');
        suspended = persistRecurring(ownAccount, expense, "Gimnasio", LocalDate.of(2026, 11, 20), 'S');
        discontinued = persistRecurring(ownAccount, expense, "Streaming", LocalDate.of(2026, 11, 25), 'B');
        foreignActive = persistRecurring(foreignAccount, expense, "Arriendo ajeno", LocalDate.of(2026, 11, 1), 'A');
        persistRecurring(foreignAccount, expense, "Suspendido ajeno", LocalDate.of(2026, 11, 2), 'S');
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("CA-16: status A devuelve solo los activos propios, ordenados por próxima fecha")
    void filtersActive() {
        List<RecurringTransaction> result = repository
                .findByFinancialAccount_AccessAccount_IdAndStatusOrderByNextDateAsc(owner.getId(), 'A');

        assertEquals(List.of(activeSooner.getId(), activeLater.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-16: status S devuelve solo los suspendidos propios")
    void filtersSuspended() {
        List<RecurringTransaction> result = repository
                .findByFinancialAccount_AccessAccount_IdAndStatusOrderByNextDateAsc(owner.getId(), 'S');

        assertEquals(List.of(suspended.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-16: status B devuelve solo los descontinuados propios")
    void filtersDiscontinued() {
        List<RecurringTransaction> result = repository
                .findByFinancialAccount_AccessAccount_IdAndStatusOrderByNextDateAsc(owner.getId(), 'B');

        assertEquals(List.of(discontinued.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-19 / RN-01: los recurrentes de otro usuario con el estado pedido no aparecen")
    void excludesForeign() {
        List<RecurringTransaction> ownActive = repository
                .findByFinancialAccount_AccessAccount_IdAndStatusOrderByNextDateAsc(owner.getId(), 'A');
        List<RecurringTransaction> foreign = repository
                .findByFinancialAccount_AccessAccount_IdAndStatusOrderByNextDateAsc(otherUser.getId(), 'A');

        assertTrue(ids(ownActive).stream().noneMatch(foreignActive.getId()::equals));
        assertEquals(List.of(foreignActive.getId()), ids(foreign));
    }

    @Test
    @DisplayName("CA-16: un estado sin recurrentes del usuario devuelve una lista vacía")
    void emptyWhenNoneWithStatus() {
        List<RecurringTransaction> result = repository
                .findByFinancialAccount_AccessAccount_IdAndStatusOrderByNextDateAsc(otherUser.getId(), 'B');

        assertTrue(result.isEmpty());
    }

    private List<Long> ids(List<RecurringTransaction> recurring) {
        return recurring.stream().map(RecurringTransaction::getId).toList();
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

    private FinancialAccount persistAccount(AccessAccount accountOwner, FinancialAccountType type, String name) {
        return entityManager.persist(FinancialAccount.builder()
                .accessAccount(accountOwner)
                .financialAccountType(type)
                .name(name)
                .initialBalance(BigDecimal.ZERO)
                .status('A')
                .build());
    }

    private RecurringTransaction persistRecurring(FinancialAccount account, Category category, String name,
                                                  LocalDate nextDate, Character status) {
        return entityManager.persist(RecurringTransaction.builder()
                .financialAccount(account)
                .category(category)
                .name(name)
                .amount(new BigDecimal("1000.00"))
                .frequency("M")
                .cutoffDate(LocalDate.of(2026, 10, 1))
                .nextDate(nextDate)
                .status(status)
                .build());
    }
}
