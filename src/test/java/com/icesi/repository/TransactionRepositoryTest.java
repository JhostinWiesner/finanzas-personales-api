package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.FinancialAccountType;
import com.icesi.model.RecurringTransaction;
import com.icesi.model.Transaction;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@DisplayName("Consultas de movimientos, recurrentes, cuentas y categorías")
class TransactionRepositoryTest {

    private static final LocalDate NOVEMBER_FIRST = LocalDate.of(2026, 11, 1);
    private static final LocalDate DECEMBER_FIRST = LocalDate.of(2026, 12, 1);

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private ITransactionRepository transactionRepository;
    @Autowired
    private IRecurringTransactionRepository recurringRepository;
    @Autowired
    private IFinancialAccountRepository accountRepository;
    @Autowired
    private ICategoryRepository categoryRepository;

    private AccessAccount owner;
    private AccessAccount otherUser;
    private FinancialAccountType accountType;
    private FinancialAccount account;
    private Category income;
    private Category expense;

    @BeforeEach
    void setUp() {
        owner = persistUser("dueno.prueba@icesi.edu.co");
        otherUser = persistUser("otro.prueba@icesi.edu.co");
        accountType = entityManager.persist(FinancialAccountType.builder().name("Tipo de prueba").build());
        account = persistAccount(owner, "Cuenta de prueba");
        income = persistCategory(null, "Ingreso de prueba", 'I');
        expense = persistCategory(null, "Gasto de prueba", 'G');
    }

    @Test
    @DisplayName("CA-08 / CA-40: la suma con signo son los ingresos menos los gastos")
    void signedSumIsIncomeMinusExpense() {
        persistTransaction(account, income, "100000.00", null);
        persistTransaction(account, expense, "30000.50", null);

        assertAmount("69999.50", transactionRepository.sumSignedAmountByAccount(account.getId()));
    }

    @Test
    @DisplayName("CA-40: la suma con signo puede ser negativa")
    void signedSumCanBeNegative() {
        persistTransaction(account, income, "10000.00", null);
        persistTransaction(account, expense, "25000.00", null);

        assertAmount("-15000.00", transactionRepository.sumSignedAmountByAccount(account.getId()));
    }

    @Test
    @DisplayName("CA-41: la suma con signo de una cuenta sin movimientos es 0")
    void signedSumWithoutTransactionsIsZero() {
        assertAmount("0", transactionRepository.sumSignedAmountByAccount(account.getId()));
    }

    @Test
    @DisplayName("CA-42: la suma con signo no incluye movimientos de otras cuentas")
    void signedSumExcludesOtherAccounts() {
        FinancialAccount otherAccount = persistAccount(owner, "Otra cuenta");
        persistTransaction(account, income, "5000.00", null);
        persistTransaction(otherAccount, income, "90000.00", null);

        assertAmount("5000.00", transactionRepository.sumSignedAmountByAccount(account.getId()));
    }

    @Test
    @DisplayName("RN-01: un movimiento se encuentra solo con el id de su dueño")
    void transactionIsFoundOnlyByItsOwner() {
        Transaction transaction = persistTransaction(account, expense, "1000.00", null);

        assertTrue(transactionRepository
                .findByIdAndFinancialAccount_AccessAccount_Id(transaction.getId(), owner.getId()).isPresent());
        assertTrue(transactionRepository
                .findByIdAndFinancialAccount_AccessAccount_Id(transaction.getId(), otherUser.getId()).isEmpty());
    }

    @Test
    @DisplayName("RN-01: un recurrente se encuentra solo con el id de su dueño")
    void recurringIsFoundOnlyByItsOwner() {
        RecurringTransaction recurring = persistRecurring(account, "Recurrente", NOVEMBER_FIRST);

        assertTrue(recurringRepository
                .findByIdAndFinancialAccount_AccessAccount_Id(recurring.getId(), owner.getId()).isPresent());
        assertTrue(recurringRepository
                .findByIdAndFinancialAccount_AccessAccount_Id(recurring.getId(), otherUser.getId()).isEmpty());
    }

    @Test
    @DisplayName("RN-01: una cuenta financiera se encuentra solo con el id de su dueño")
    void accountIsFoundOnlyByItsOwner() {
        assertTrue(accountRepository.findByIdAndAccessAccount_Id(account.getId(), owner.getId()).isPresent());
        assertTrue(accountRepository.findByIdAndAccessAccount_Id(account.getId(), otherUser.getId()).isEmpty());
    }

    @Test
    @DisplayName("RN-01: el listado de recurrentes trae solo los del dueño, por próxima fecha ascendente")
    void recurringListIsOwnAndOrderedByNextDate() {
        RecurringTransaction later = persistRecurring(account, "Después", DECEMBER_FIRST);
        RecurringTransaction sooner = persistRecurring(account, "Antes", NOVEMBER_FIRST);
        persistRecurring(persistAccount(otherUser, "Cuenta ajena"), "Ajeno", NOVEMBER_FIRST);

        List<RecurringTransaction> result = recurringRepository
                .findByFinancialAccount_AccessAccount_IdOrderByNextDateAsc(owner.getId());

        assertEquals(List.of(sooner, later), result);
    }

    @Test
    @DisplayName("CA-02: findAll aplica la Specification y el orden indicados")
    void findAllAppliesSpecificationAndSort() {
        Transaction older = persistTransaction(account, expense, "1000.00", null, LocalDate.of(2026, 10, 1));
        Transaction newer = persistTransaction(account, expense, "2000.00", null, LocalDate.of(2026, 10, 20));
        persistTransaction(persistAccount(owner, "Otra cuenta"), expense, "3000.00", null, LocalDate.of(2026, 10, 10));
        Long accountId = account.getId();
        Specification<Transaction> byAccount = (root, query, builder) ->
                builder.equal(root.get("financialAccount").get("id"), accountId);

        List<Transaction> result = transactionRepository.findAll(byAccount, Sort.by(Sort.Direction.DESC, "date"));

        assertEquals(List.of(newer, older), result);
    }

    @Test
    @DisplayName("CA-30: detecta si un recurrente tiene movimientos asociados")
    void detectsRecurringWithTransactions() {
        RecurringTransaction withTransactions = persistRecurring(account, "Con movimientos", NOVEMBER_FIRST);
        RecurringTransaction withoutTransactions = persistRecurring(account, "Sin movimientos", NOVEMBER_FIRST);
        persistTransaction(account, expense, "1000.00", withTransactions);

        assertTrue(transactionRepository.existsByRecurringTransaction_Id(withTransactions.getId()));
        assertFalse(transactionRepository.existsByRecurringTransaction_Id(withoutTransactions.getId()));
    }

    @Test
    @DisplayName("CA-53 / CA-55: advanceNextDate avanza una sola vez con la misma fecha esperada")
    void advanceNextDateOnlySucceedsOnce() {
        RecurringTransaction recurring = persistRecurring(account, "Recurrente", NOVEMBER_FIRST);

        assertEquals(1, recurringRepository.advanceNextDate(recurring.getId(), NOVEMBER_FIRST, DECEMBER_FIRST));
        assertEquals(0, recurringRepository.advanceNextDate(recurring.getId(), NOVEMBER_FIRST, DECEMBER_FIRST));

        entityManager.clear();
        assertEquals(DECEMBER_FIRST, entityManager.find(RecurringTransaction.class, recurring.getId()).getNextDate());
    }

    @Test
    @DisplayName("RN-03: findVisibleById encuentra categorías globales y propias, pero no ajenas")
    void findVisibleByIdFindsGlobalAndOwnOnly() {
        Category own = persistCategory(owner, "Propia", 'G');
        Category foreign = persistCategory(otherUser, "Ajena", 'G');

        assertTrue(categoryRepository.findVisibleById(income.getId(), owner.getId()).isPresent());
        assertTrue(categoryRepository.findVisibleById(own.getId(), owner.getId()).isPresent());
        assertTrue(categoryRepository.findVisibleById(foreign.getId(), owner.getId()).isEmpty());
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

    private Category persistCategory(AccessAccount categoryOwner, String name, char type) {
        return entityManager.persist(Category.builder()
                .accessAccount(categoryOwner)
                .name(name)
                .type(type)
                .build());
    }

    private Transaction persistTransaction(FinancialAccount financialAccount, Category category,
                                           String amount, RecurringTransaction origin) {
        return persistTransaction(financialAccount, category, amount, origin, LocalDate.of(2026, 10, 15));
    }

    private Transaction persistTransaction(FinancialAccount financialAccount, Category category,
                                           String amount, RecurringTransaction origin, LocalDate date) {
        return entityManager.persistAndFlush(Transaction.builder()
                .financialAccount(financialAccount)
                .category(category)
                .recurringTransaction(origin)
                .amount(new BigDecimal(amount))
                .date(date)
                .build());
    }

    private RecurringTransaction persistRecurring(FinancialAccount financialAccount, String name, LocalDate nextDate) {
        return entityManager.persistAndFlush(RecurringTransaction.builder()
                .financialAccount(financialAccount)
                .category(expense)
                .name(name)
                .amount(new BigDecimal("1000.00"))
                .frequency("M")
                .cutoffDate(LocalDate.of(2026, 10, 1))
                .nextDate(nextDate)
                .status('A')
                .build());
    }
}
