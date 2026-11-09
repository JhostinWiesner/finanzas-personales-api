package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.FinancialAccount;
import com.icesi.model.FinancialAccountType;
import com.icesi.model.PlanContribution;
import com.icesi.model.PlanParticipant;
import com.icesi.model.SavingsPlan;
import com.icesi.repository.projection.MonthAmountTotal;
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
@DisplayName("Consultas de aportes propios para reportes")
class PlanContributionReportQueriesTest {

    private static final LocalDate YEAR_FIRST = LocalDate.of(2026, 1, 1);
    private static final LocalDate YEAR_LAST = LocalDate.of(2026, 12, 31);

    @Autowired
    private TestEntityManager entityManager;
    @Autowired
    private IPlanContributionRepository contributionRepository;

    private AccessAccount owner;
    private PlanParticipant ownerParticipant;
    private PlanParticipant otherParticipant;
    private FinancialAccount ownerAccount;
    private FinancialAccount otherAccount;

    @BeforeEach
    void setUp() {
        owner = persistUser("dueno.ahorro@icesi.edu.co");
        AccessAccount otherUser = persistUser("otro.ahorro@icesi.edu.co");
        FinancialAccountType accountType = entityManager.persist(
                FinancialAccountType.builder().name("Tipo de prueba").build());
        ownerAccount = persistAccount(owner, accountType);
        otherAccount = persistAccount(otherUser, accountType);
        SavingsPlan sharedPlan = entityManager.persist(SavingsPlan.builder()
                .owner(owner)
                .name("Viaje compartido")
                .targetAmount(new BigDecimal("1000000.00"))
                .targetDate(LocalDate.of(2027, 6, 30))
                .shared('S')
                .status('A')
                .build());
        ownerParticipant = persistParticipant(sharedPlan, owner);
        otherParticipant = persistParticipant(sharedPlan, otherUser);
    }

    @Test
    @DisplayName("RN-06: sumActiveOwnByMonth agrupa los aportes activos propios por mes")
    void sumByMonthGroupsOwnActiveContributions() {
        persistContribution(ownerParticipant, ownerAccount, "10000.00", LocalDate.of(2026, 3, 1), 'A');
        persistContribution(ownerParticipant, ownerAccount, "5000.50", LocalDate.of(2026, 3, 31), 'A');
        persistContribution(ownerParticipant, ownerAccount, "20000.00", LocalDate.of(2026, 7, 15), 'A');

        Map<Integer, BigDecimal> totals = byMonth(contributionRepository.sumActiveOwnByMonth(
                owner.getId(), YEAR_FIRST, YEAR_LAST));

        assertEquals(2, totals.size());
        assertAmount("15000.50", totals.get(3));
        assertAmount("20000.00", totals.get(7));
    }

    @Test
    @DisplayName("CA-25: sumActiveOwnByMonth excluye los aportes retirados")
    void sumByMonthExcludesWithdrawn() {
        persistContribution(ownerParticipant, ownerAccount, "10000.00", LocalDate.of(2026, 4, 10), 'A');
        persistContribution(ownerParticipant, ownerAccount, "90000.00", LocalDate.of(2026, 4, 11), 'R');

        Map<Integer, BigDecimal> totals = byMonth(contributionRepository.sumActiveOwnByMonth(
                owner.getId(), YEAR_FIRST, YEAR_LAST));

        assertEquals(1, totals.size());
        assertAmount("10000.00", totals.get(4));
    }

    @Test
    @DisplayName("CA-26: sumActiveOwnByMonth excluye los aportes de otros participantes del mismo plan")
    void sumByMonthExcludesOtherParticipants() {
        persistContribution(otherParticipant, otherAccount, "50000.00", LocalDate.of(2026, 5, 10), 'A');

        assertTrue(contributionRepository.sumActiveOwnByMonth(owner.getId(), YEAR_FIRST, YEAR_LAST).isEmpty());
    }

    @Test
    @DisplayName("CA-24: sumActiveOwnByMonth excluye los aportes fuera del año consultado")
    void sumByMonthExcludesOtherYears() {
        persistContribution(ownerParticipant, ownerAccount, "30000.00", LocalDate.of(2025, 12, 31), 'A');
        persistContribution(ownerParticipant, ownerAccount, "40000.00", LocalDate.of(2027, 1, 1), 'A');

        assertTrue(contributionRepository.sumActiveOwnByMonth(owner.getId(), YEAR_FIRST, YEAR_LAST).isEmpty());
    }

    @Test
    @DisplayName("CA-24 / CA-25 / CA-26: sumActiveOwnBefore suma solo los aportes activos propios anteriores a la fecha")
    void sumBeforeOnlyCountsEarlierOwnActive() {
        persistContribution(ownerParticipant, ownerAccount, "30000.00", LocalDate.of(2025, 6, 1), 'A');
        persistContribution(ownerParticipant, ownerAccount, "12000.00", LocalDate.of(2025, 12, 31), 'A');
        persistContribution(ownerParticipant, ownerAccount, "70000.00", LocalDate.of(2025, 8, 1), 'R');
        persistContribution(ownerParticipant, ownerAccount, "1000.00", YEAR_FIRST, 'A');
        persistContribution(otherParticipant, otherAccount, "80000.00", LocalDate.of(2025, 5, 1), 'A');

        assertAmount("42000.00", contributionRepository.sumActiveOwnBefore(owner.getId(), YEAR_FIRST));
    }

    @Test
    @DisplayName("CA-24: sin aportes sumActiveOwnBefore devuelve 0")
    void sumBeforeWithoutContributionsIsZero() {
        assertAmount("0", contributionRepository.sumActiveOwnBefore(owner.getId(), YEAR_FIRST));
    }

    private Map<Integer, BigDecimal> byMonth(List<MonthAmountTotal> totals) {
        return totals.stream().collect(Collectors.toMap(MonthAmountTotal::getMonth, MonthAmountTotal::getTotal));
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

    private FinancialAccount persistAccount(AccessAccount accountOwner, FinancialAccountType accountType) {
        return entityManager.persist(FinancialAccount.builder()
                .accessAccount(accountOwner)
                .financialAccountType(accountType)
                .name("Cuenta de prueba")
                .initialBalance(BigDecimal.ZERO)
                .status('A')
                .build());
    }

    private PlanParticipant persistParticipant(SavingsPlan plan, AccessAccount participant) {
        return entityManager.persist(PlanParticipant.builder()
                .plan(plan)
                .accessAccount(participant)
                .status("accepted")
                .build());
    }

    private PlanContribution persistContribution(PlanParticipant participant, FinancialAccount account,
                                                 String amount, LocalDate date, char status) {
        return entityManager.persistAndFlush(PlanContribution.builder()
                .planParticipant(participant)
                .financialAccount(account)
                .amount(new BigDecimal(amount))
                .date(date)
                .status(status)
                .build());
    }
}
