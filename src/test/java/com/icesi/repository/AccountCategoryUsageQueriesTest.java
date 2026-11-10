package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Budget;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.FinancialAccountType;
import com.icesi.model.PlanContribution;
import com.icesi.model.PlanParticipant;
import com.icesi.model.RecurringTransaction;
import com.icesi.model.SavingsPlan;
import com.icesi.model.Transaction;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@DisplayName("Consultas de uso de cuentas y categorías (RN-14, RN-22)")
class AccountCategoryUsageQueriesTest {

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private ITransactionRepository transactionRepository;
    @Autowired
    private IRecurringTransactionRepository recurringRepository;
    @Autowired
    private IPlanContributionRepository contributionRepository;
    @Autowired
    private IBudgetRepository budgetRepository;

    private AccessAccount owner;
    private FinancialAccountType type;

    @BeforeEach
    void setUp() {
        owner = entityManager.persist(AccessAccount.builder()
                .email("uso.prueba@icesi.edu.co").passwordHash("hash").fullName("Usuario de prueba")
                .status('A').registrationDate(LocalDate.of(2026, 1, 1)).build());
        type = entityManager.persist(FinancialAccountType.builder().name("Tipo uso prueba").build());
    }

    @Test
    @DisplayName("CA-30 / CA-58: movimientos por cuenta y por categoría")
    void transactionUsage() {
        FinancialAccount used = persistAccount("Con movimiento");
        FinancialAccount free = persistAccount("Sin movimiento");
        Category usedCategory = persistCategory("Con movimiento");
        Category freeCategory = persistCategory("Sin movimiento");
        entityManager.persist(Transaction.builder().financialAccount(used).category(usedCategory)
                .amount(new BigDecimal("100.00")).date(LocalDate.of(2026, 10, 15)).build());
        entityManager.flush();

        assertTrue(transactionRepository.existsByFinancialAccount_Id(used.getId()));
        assertFalse(transactionRepository.existsByFinancialAccount_Id(free.getId()));
        assertTrue(transactionRepository.existsByCategory_Id(usedCategory.getId()));
        assertFalse(transactionRepository.existsByCategory_Id(freeCategory.getId()));
    }

    @Test
    @DisplayName("CA-51 / CA-61: recurrentes por cuenta y por categoría")
    void recurringUsage() {
        FinancialAccount used = persistAccount("Con recurrente");
        FinancialAccount free = persistAccount("Sin recurrente");
        Category usedCategory = persistCategory("Con recurrente");
        Category freeCategory = persistCategory("Sin recurrente");
        entityManager.persist(RecurringTransaction.builder().financialAccount(used).category(usedCategory)
                .name("Arriendo").amount(new BigDecimal("1000.00")).frequency("M")
                .cutoffDate(LocalDate.of(2026, 10, 1)).nextDate(LocalDate.of(2026, 11, 1)).status('A').build());
        entityManager.flush();

        assertTrue(recurringRepository.existsByFinancialAccount_Id(used.getId()));
        assertFalse(recurringRepository.existsByFinancialAccount_Id(free.getId()));
        assertTrue(recurringRepository.existsByCategory_Id(usedCategory.getId()));
        assertFalse(recurringRepository.existsByCategory_Id(freeCategory.getId()));
    }

    @Test
    @DisplayName("CA-61: aportes por cuenta, contando también un aporte retirado (R)")
    void contributionUsageIncludesWithdrawn() {
        FinancialAccount withdrawnOnly = persistAccount("Con aporte retirado");
        FinancialAccount free = persistAccount("Sin aporte");
        SavingsPlan plan = entityManager.persist(SavingsPlan.builder().owner(owner).name("Meta")
                .targetAmount(new BigDecimal("100000")).targetDate(LocalDate.of(2027, 1, 1))
                .shared('N').status('A').build());
        PlanParticipant member = entityManager.persist(PlanParticipant.builder().plan(plan)
                .accessAccount(owner).status("accepted").build());
        entityManager.persist(PlanContribution.builder().planParticipant(member).financialAccount(withdrawnOnly)
                .amount(new BigDecimal("10000")).date(LocalDate.of(2026, 10, 1)).status('R').build());
        entityManager.flush();

        assertTrue(contributionRepository.existsByFinancialAccount_Id(withdrawnOnly.getId()));
        assertFalse(contributionRepository.existsByFinancialAccount_Id(free.getId()));
    }

    @Test
    @DisplayName("CA-58: presupuestos por categoría")
    void budgetUsage() {
        Category used = persistCategory("Con presupuesto");
        Category free = persistCategory("Sin presupuesto");
        entityManager.persist(Budget.builder().accessAccount(owner).category(used)
                .month(11).year(2026).capAmount(new BigDecimal("50000.00")).build());
        entityManager.flush();

        assertTrue(budgetRepository.existsByCategory_Id(used.getId()));
        assertFalse(budgetRepository.existsByCategory_Id(free.getId()));
    }

    private FinancialAccount persistAccount(String name) {
        return entityManager.persist(FinancialAccount.builder().accessAccount(owner)
                .financialAccountType(type).name(name).initialBalance(BigDecimal.ZERO).status('A').build());
    }

    private Category persistCategory(String name) {
        return entityManager.persist(Category.builder().accessAccount(owner).name(name).type('G').build());
    }
}
