package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.FinancialAccountType;
import com.icesi.model.Transaction;
import com.icesi.repository.projection.CategoryAmountTotal;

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
@DisplayName("Consultas de consumido de presupuesto sobre movimientos")
class TransactionBudgetQueriesTest {

    private static final LocalDate FIRST = LocalDate.of(2026, 10, 1);
    private static final LocalDate LAST = LocalDate.of(2026, 10, 31);

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private ITransactionRepository transactionRepository;

    private AccessAccount owner;
    private AccessAccount otherUser;
    private FinancialAccountType accountType;
    private FinancialAccount ownerAccount;
    private FinancialAccount secondOwnerAccount;
    private FinancialAccount otherAccount;
    private Category food;
    private Category transport;

    @BeforeEach
    void setUp() {
        owner = persistUser("dueno.consumido@icesi.edu.co");
        otherUser = persistUser("otro.consumido@icesi.edu.co");
        accountType = entityManager.persist(FinancialAccountType.builder().name("Tipo consumido").build());
        ownerAccount = persistAccount(owner, "Cuenta uno");
        secondOwnerAccount = persistAccount(owner, "Cuenta dos");
        otherAccount = persistAccount(otherUser, "Cuenta ajena");
        food = persistCategory("Comida consumido");
        transport = persistCategory("Transporte consumido");
    }

    @Test
    @DisplayName("RN-09: suma los movimientos de la categoría del usuario en todas sus cuentas")
    void sumsTheCategoryAcrossTheOwnerAccounts() {
        persistTransaction(ownerAccount, food, "35000.00", LocalDate.of(2026, 10, 2));
        persistTransaction(secondOwnerAccount, food, "15000.50", LocalDate.of(2026, 10, 20));

        assertAmount("50000.50", transactionRepository.sumAmountByCategoryAndPeriod(
                owner.getId(), food.getId(), FIRST, LAST));
    }

    @Test
    @DisplayName("CA-20: no cuenta otra categoría, otro mes ni otro usuario")
    void excludesOtherCategoryMonthAndUser() {
        persistTransaction(ownerAccount, food, "10000.00", LocalDate.of(2026, 10, 10));
        persistTransaction(ownerAccount, transport, "99999.00", LocalDate.of(2026, 10, 10));
        persistTransaction(ownerAccount, food, "88888.00", LocalDate.of(2026, 9, 30));
        persistTransaction(ownerAccount, food, "77777.00", LocalDate.of(2026, 11, 1));
        persistTransaction(otherAccount, food, "66666.00", LocalDate.of(2026, 10, 10));

        assertAmount("10000.00", transactionRepository.sumAmountByCategoryAndPeriod(
                owner.getId(), food.getId(), FIRST, LAST));
    }

    @Test
    @DisplayName("RN-09: incluye el primer y el último día del mes")
    void includesFirstAndLastDay() {
        persistTransaction(ownerAccount, food, "1000.00", FIRST);
        persistTransaction(ownerAccount, food, "2000.00", LAST);

        assertAmount("3000.00", transactionRepository.sumAmountByCategoryAndPeriod(
                owner.getId(), food.getId(), FIRST, LAST));
    }

    @Test
    @DisplayName("CA-18: sin movimientos la suma es 0")
    void sumWithoutTransactionsIsZero() {
        assertAmount("0", transactionRepository.sumAmountByCategoryAndPeriod(
                owner.getId(), food.getId(), FIRST, LAST));
    }

    @Test
    @DisplayName("CA-23: la consulta agrupada devuelve una fila por categoría con gastos")
    void groupedQueryReturnsOneRowPerCategory() {
        persistTransaction(ownerAccount, food, "35000.00", LocalDate.of(2026, 10, 2));
        persistTransaction(secondOwnerAccount, food, "5000.00", LocalDate.of(2026, 10, 3));
        persistTransaction(ownerAccount, transport, "12000.00", LocalDate.of(2026, 10, 4));

        List<CategoryAmountTotal> totals = transactionRepository.sumAmountByCategoriesAndPeriod(
                owner.getId(), List.of(food.getId(), transport.getId()), FIRST, LAST);

        assertEquals(2, totals.size());
        assertAmount("40000.00", totalOf(totals, food));
        assertAmount("12000.00", totalOf(totals, transport));
    }

    @Test
    @DisplayName("CA-20: la consulta agrupada excluye otro mes, otro usuario y categorías no pedidas")
    void groupedQueryExcludesOtherMonthUserAndCategories() {
        persistTransaction(ownerAccount, food, "10000.00", LocalDate.of(2026, 10, 10));
        persistTransaction(ownerAccount, food, "88888.00", LocalDate.of(2026, 9, 30));
        persistTransaction(otherAccount, food, "66666.00", LocalDate.of(2026, 10, 10));
        persistTransaction(ownerAccount, transport, "5000.00", LocalDate.of(2026, 10, 10));

        List<CategoryAmountTotal> totals = transactionRepository.sumAmountByCategoriesAndPeriod(
                owner.getId(), List.of(food.getId()), FIRST, LAST);

        assertEquals(1, totals.size());
        assertAmount("10000.00", totalOf(totals, food));
    }

    @Test
    @DisplayName("CA-18: la consulta agrupada no devuelve filas para categorías sin gastos")
    void groupedQueryOmitsCategoriesWithoutExpenses() {
        persistTransaction(ownerAccount, food, "10000.00", LocalDate.of(2026, 10, 10));

        List<CategoryAmountTotal> totals = transactionRepository.sumAmountByCategoriesAndPeriod(
                owner.getId(), List.of(food.getId(), transport.getId()), FIRST, LAST);

        assertEquals(1, totals.size());
        assertTrue(totals.stream().noneMatch(total -> total.getCategoryId().equals(transport.getId())));
    }

    private BigDecimal totalOf(List<CategoryAmountTotal> totals, Category category) {
        return totals.stream()
                .filter(total -> total.getCategoryId().equals(category.getId()))
                .findFirst()
                .orElseThrow()
                .getTotal();
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "Se esperaba " + expected + " y se obtuvo " + actual);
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

    private FinancialAccount persistAccount(AccessAccount accountOwner, String name) {
        return entityManager.persist(FinancialAccount.builder()
                .accessAccount(accountOwner)
                .financialAccountType(accountType)
                .name(name)
                .initialBalance(BigDecimal.ZERO)
                .status('A')
                .build());
    }

    private Category persistCategory(String name) {
        return entityManager.persist(Category.builder().name(name).type('G').build());
    }

    private Transaction persistTransaction(FinancialAccount account, Category category, String amount, LocalDate date) {
        return entityManager.persistAndFlush(Transaction.builder()
                .financialAccount(account)
                .category(category)
                .amount(new BigDecimal(amount))
                .date(date)
                .build());
    }
}
