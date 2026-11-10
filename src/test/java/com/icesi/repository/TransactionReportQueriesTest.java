package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.FinancialAccountType;
import com.icesi.model.Transaction;
import com.icesi.repository.projection.CategoryExpenseTotal;
import com.icesi.repository.projection.MonthTypeAmountTotal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@DisplayName("Consultas de movimientos para reportes")
class TransactionReportQueriesTest {

    private static final Character INCOME = 'I';
    private static final Character EXPENSE = 'G';
    private static final LocalDate OCTOBER_FIRST = LocalDate.of(2026, 10, 1);
    private static final LocalDate OCTOBER_LAST = LocalDate.of(2026, 10, 31);
    private static final LocalDate YEAR_FIRST = LocalDate.of(2026, 1, 1);
    private static final LocalDate YEAR_LAST = LocalDate.of(2026, 12, 31);

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private ITransactionRepository transactionRepository;

    private AccessAccount owner;
    private FinancialAccountType accountType;
    private FinancialAccount account;
    private FinancialAccount otherUserAccount;
    private Category salary;
    private Category food;
    private Category transport;

    @BeforeEach
    void setUp() {
        owner = persistUser("dueno.reportes@icesi.edu.co");
        AccessAccount otherUser = persistUser("otro.reportes@icesi.edu.co");
        accountType = entityManager.persist(FinancialAccountType.builder().name("Tipo de prueba").build());
        account = persistAccount(owner, "Cuenta de prueba", 'A');
        otherUserAccount = persistAccount(otherUser, "Cuenta ajena", 'A');
        salary = persistCategory("Salario de prueba", 'I');
        food = persistCategory("Comida de prueba", 'G');
        transport = persistCategory("Transporte de prueba", 'G');
    }

    @Test
    @DisplayName("RN-03 / CA-01: sumAmountByTypeAndPeriod separa ingresos y gastos del usuario")
    void sumByTypeSeparatesIncomeAndExpense() {
        persistTransaction(account, salary, "100000.00", LocalDate.of(2026, 10, 15));
        persistTransaction(account, food, "30000.00", LocalDate.of(2026, 10, 15));
        persistTransaction(account, transport, "5000.50", LocalDate.of(2026, 10, 16));
        persistTransaction(otherUserAccount, food, "70000.00", LocalDate.of(2026, 10, 15));

        assertAmount("100000.00", transactionRepository.sumAmountByTypeAndPeriod(
                owner.getId(), INCOME, OCTOBER_FIRST, OCTOBER_LAST));
        assertAmount("35000.50", transactionRepository.sumAmountByTypeAndPeriod(
                owner.getId(), EXPENSE, OCTOBER_FIRST, OCTOBER_LAST));
    }

    @Test
    @DisplayName("RN-03: sumAmountByTypeAndPeriod incluye el primer y el último día y excluye fuera del periodo")
    void sumByTypeIncludesPeriodLimits() {
        persistTransaction(account, food, "1000.00", OCTOBER_FIRST);
        persistTransaction(account, food, "2000.00", OCTOBER_LAST);
        persistTransaction(account, food, "4000.00", LocalDate.of(2026, 9, 30));
        persistTransaction(account, food, "8000.00", LocalDate.of(2026, 11, 1));

        assertAmount("3000.00", transactionRepository.sumAmountByTypeAndPeriod(
                owner.getId(), EXPENSE, OCTOBER_FIRST, OCTOBER_LAST));
    }

    @Test
    @DisplayName("CA-05: sin movimientos sumAmountByTypeAndPeriod devuelve 0")
    void sumByTypeWithoutTransactionsIsZero() {
        assertAmount("0", transactionRepository.sumAmountByTypeAndPeriod(
                owner.getId(), INCOME, OCTOBER_FIRST, OCTOBER_LAST));
    }

    @Test
    @DisplayName("CA-09 / CA-11 / RN-04: sumExpensesByCategory agrupa solo gastos por categoría con su nombre")
    void expensesByCategoryGroupsOnlyExpenses() {
        persistTransaction(account, food, "30000.00", LocalDate.of(2026, 10, 2));
        persistTransaction(account, food, "5000.00", LocalDate.of(2026, 10, 20));
        persistTransaction(account, transport, "12000.00", LocalDate.of(2026, 10, 5));
        persistTransaction(account, salary, "900000.00", LocalDate.of(2026, 10, 1));

        Map<String, CategoryExpenseTotal> totals = byName(transactionRepository.sumExpensesByCategory(
                owner.getId(), OCTOBER_FIRST, OCTOBER_LAST));

        assertEquals(2, totals.size());
        assertEquals(food.getId(), totals.get("Comida de prueba").getCategoryId());
        assertAmount("35000.00", totals.get("Comida de prueba").getTotal());
        assertAmount("12000.00", totals.get("Transporte de prueba").getTotal());
    }

    @Test
    @DisplayName("CA-12: sumExpensesByCategory excluye otro usuario y otro mes")
    void expensesByCategoryExcludesOtherUserAndMonth() {
        persistTransaction(account, food, "10000.00", LocalDate.of(2026, 10, 10));
        persistTransaction(account, food, "20000.00", LocalDate.of(2026, 9, 10));
        persistTransaction(otherUserAccount, food, "40000.00", LocalDate.of(2026, 10, 10));
        persistTransaction(otherUserAccount, transport, "50000.00", LocalDate.of(2026, 10, 10));

        List<CategoryExpenseTotal> totals = transactionRepository.sumExpensesByCategory(
                owner.getId(), OCTOBER_FIRST, OCTOBER_LAST);

        assertEquals(1, totals.size());
        assertAmount("10000.00", totals.get(0).getTotal());
    }

    @Test
    @DisplayName("CA-13: sin gastos en el mes sumExpensesByCategory no devuelve filas")
    void expensesByCategoryWithoutExpensesIsEmpty() {
        persistTransaction(account, salary, "100000.00", LocalDate.of(2026, 10, 10));

        assertTrue(transactionRepository.sumExpensesByCategory(owner.getId(), OCTOBER_FIRST, OCTOBER_LAST).isEmpty());
    }

    @Test
    @DisplayName("CA-17 / RN-05: sumAmountByMonthAndType agrupa por mes y por tipo de categoría")
    void monthAndTypeGroupsByMonthAndType() {
        persistTransaction(account, salary, "500000.00", LocalDate.of(2026, 1, 5));
        persistTransaction(account, food, "20000.00", LocalDate.of(2026, 1, 6));
        persistTransaction(account, food, "15000.00", LocalDate.of(2026, 3, 2));
        persistTransaction(account, transport, "5000.00", LocalDate.of(2026, 3, 20));

        Map<String, BigDecimal> totals = byMonthAndType(transactionRepository.sumAmountByMonthAndType(
                owner.getId(), YEAR_FIRST, YEAR_LAST));

        assertEquals(3, totals.size());
        assertAmount("500000.00", totals.get("1-I"));
        assertAmount("20000.00", totals.get("1-G"));
        assertAmount("20000.00", totals.get("3-G"));
    }

    @Test
    @DisplayName("CA-19: un movimiento del último día del mes queda en su mes y no en el siguiente")
    void monthAndTypeKeepsLastDayInItsMonth() {
        persistTransaction(account, food, "7000.00", LocalDate.of(2026, 1, 31));
        persistTransaction(account, food, "3000.00", LocalDate.of(2026, 2, 1));

        Map<String, BigDecimal> totals = byMonthAndType(transactionRepository.sumAmountByMonthAndType(
                owner.getId(), YEAR_FIRST, YEAR_LAST));

        assertAmount("7000.00", totals.get("1-G"));
        assertAmount("3000.00", totals.get("2-G"));
    }

    @Test
    @DisplayName("CA-20: sumAmountByMonthAndType excluye otro usuario y otro año")
    void monthAndTypeExcludesOtherUserAndYear() {
        persistTransaction(account, food, "1000.00", LocalDate.of(2026, 4, 10));
        persistTransaction(account, food, "9000.00", LocalDate.of(2025, 4, 10));
        persistTransaction(otherUserAccount, food, "9000.00", LocalDate.of(2026, 4, 10));

        Map<String, BigDecimal> totals = byMonthAndType(transactionRepository.sumAmountByMonthAndType(
                owner.getId(), YEAR_FIRST, YEAR_LAST));

        assertEquals(1, totals.size());
        assertAmount("1000.00", totals.get("4-G"));
    }

    @Test
    @DisplayName("CA-16 / RN-12: los movimientos de una cuenta archivada cuentan en los reportes")
    void archivedAccountTransactionsCount() {
        FinancialAccount archived = persistAccount(owner, "Cuenta archivada", 'R');
        persistTransaction(archived, transport, "10000.00", LocalDate.of(2026, 10, 15));

        List<CategoryExpenseTotal> byCategory = transactionRepository.sumExpensesByCategory(
                owner.getId(), OCTOBER_FIRST, OCTOBER_LAST);

        assertEquals(1, byCategory.size());
        assertAmount("10000.00", byCategory.get(0).getTotal());
        assertAmount("10000.00", transactionRepository.sumAmountByTypeAndPeriod(
                owner.getId(), EXPENSE, OCTOBER_FIRST, OCTOBER_LAST));
        assertAmount("10000.00", byMonthAndType(transactionRepository.sumAmountByMonthAndType(
                owner.getId(), YEAR_FIRST, YEAR_LAST)).get("10-G"));
    }

    private Map<String, CategoryExpenseTotal> byName(List<CategoryExpenseTotal> totals) {
        return totals.stream().collect(Collectors.toMap(CategoryExpenseTotal::getCategoryName, total -> total));
    }

    private Map<String, BigDecimal> byMonthAndType(List<MonthTypeAmountTotal> totals) {
        return totals.stream().collect(Collectors.toMap(
                total -> total.getMonth() + "-" + total.getType(), MonthTypeAmountTotal::getTotal));
    }

    private void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                () -> "esperado " + expected + " pero fue " + actual);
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
                .financialAccountType(accountType)
                .name(name)
                .initialBalance(BigDecimal.ZERO)
                .status(status)
                .build());
    }

    private Category persistCategory(String name, char type) {
        return entityManager.persist(Category.builder()
                .name(name)
                .type(type)
                .build());
    }

    private Transaction persistTransaction(FinancialAccount financialAccount, Category category,
                                           String amount, LocalDate date) {
        return entityManager.persistAndFlush(Transaction.builder()
                .financialAccount(financialAccount)
                .category(category)
                .amount(new BigDecimal(amount))
                .date(date)
                .build());
    }
}
