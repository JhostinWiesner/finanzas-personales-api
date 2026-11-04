package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.FinancialAccountType;
import com.icesi.model.Transaction;
import com.icesi.service.impl.TransactionServiceImpl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@Import(TransactionServiceImpl.class)
@DisplayName("Filtros de TransactionServiceImpl.findAll contra la base de datos")
class TransactionFindAllFiltersTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private TransactionServiceImpl service;

    private AccessAccount owner;
    private AccessAccount otherUser;
    private FinancialAccount firstAccount;
    private FinancialAccount secondAccount;
    private FinancialAccount foreignAccount;
    private Transaction oct1;
    private Transaction oct10;
    private Transaction oct20;

    @BeforeEach
    void setUp() {
        owner = persistUser("dueno.filtros@icesi.edu.co");
        otherUser = persistUser("otro.filtros@icesi.edu.co");
        FinancialAccountType type = entityManager.persist(FinancialAccountType.builder().name("Tipo de prueba").build());
        firstAccount = persistAccount(owner, type, "Primera cuenta");
        secondAccount = persistAccount(owner, type, "Segunda cuenta");
        foreignAccount = persistAccount(otherUser, type, "Cuenta ajena");
        Category expense = entityManager.persist(Category.builder().name("Gasto de prueba").type('G').build());

        oct1 = persistTransaction(firstAccount, expense, LocalDate.of(2026, 10, 1));
        oct20 = persistTransaction(firstAccount, expense, LocalDate.of(2026, 10, 20));
        oct10 = persistTransaction(secondAccount, expense, LocalDate.of(2026, 10, 10));
        persistTransaction(foreignAccount, expense, LocalDate.of(2026, 10, 10));
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("CA-01: sin filtros devuelve solo los movimientos del usuario, del más reciente al más antiguo")
    void withoutFilters() {
        List<Transaction> result = service.findAll(owner.getId(), null, null, null);

        assertEquals(List.of(oct20.getId(), oct10.getId(), oct1.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-02: el filtro por cuenta devuelve solo los movimientos de esa cuenta")
    void byAccount() {
        List<Transaction> result = service.findAll(owner.getId(), firstAccount.getId(), null, null);

        assertEquals(List.of(oct20.getId(), oct1.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-02: el filtro from incluye la fecha indicada y las posteriores")
    void fromDate() {
        List<Transaction> result = service.findAll(owner.getId(), null, LocalDate.of(2026, 10, 10), null);

        assertEquals(List.of(oct20.getId(), oct10.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-02: el filtro to incluye la fecha indicada y las anteriores")
    void toDate() {
        List<Transaction> result = service.findAll(owner.getId(), null, null, LocalDate.of(2026, 10, 10));

        assertEquals(List.of(oct10.getId(), oct1.getId()), ids(result));
    }

    @Test
    @DisplayName("CA-02: cuenta y rango de un solo día combinados incluyen ambos extremos")
    void accountAndSingleDayRange() {
        LocalDate day = LocalDate.of(2026, 10, 10);

        List<Transaction> result = service.findAll(owner.getId(), secondAccount.getId(), day, day);

        assertEquals(List.of(oct10.getId()), ids(result));
    }

    @Test
    @DisplayName("RN-01: filtrar por la cuenta de otro usuario devuelve una lista vacía")
    void foreignAccountFilter() {
        List<Transaction> result = service.findAll(owner.getId(), foreignAccount.getId(), null, null);

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("from posterior a to devuelve una lista vacía")
    void fromAfterTo() {
        List<Transaction> result = service.findAll(owner.getId(), null,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 10, 1));

        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("RN-01: otro usuario ve únicamente sus propios movimientos")
    void otherUserSeesOnlyOwn() {
        List<Transaction> result = service.findAll(otherUser.getId(), null, null, null);

        assertEquals(1, result.size());
        assertEquals(foreignAccount.getId(), result.get(0).getFinancialAccount().getId());
    }

    private List<Long> ids(List<Transaction> transactions) {
        return transactions.stream().map(Transaction::getId).toList();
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

    private Transaction persistTransaction(FinancialAccount account, Category category, LocalDate date) {
        return entityManager.persist(Transaction.builder()
                .financialAccount(account)
                .category(category)
                .amount(new BigDecimal("1000.00"))
                .date(date)
                .build());
    }
}
