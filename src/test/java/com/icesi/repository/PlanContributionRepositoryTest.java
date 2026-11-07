package com.icesi.repository;

import com.icesi.model.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(properties="spring.sql.init.mode=never", showSql=false)
@DisplayName("M6 CA-20/21/23: agregados e historial de aportes")
class PlanContributionRepositoryTest {
    @Autowired IPlanContributionRepository repository;
    @Autowired EntityManager em;
    @Test @DisplayName("CA-20/23: suma A, excluye R y conserva dinero de retirados y planes cerrados")
    void aggregatesAndPrivateHistory() {
        var owner=AccessAccount.builder().email("owner@icesi.edu.co").passwordHash("hash").fullName("Owner").status('A').registrationDate(LocalDate.now()).build(); em.persist(owner);
        var type=FinancialAccountType.builder().name("Banco").build(); em.persist(type);
        var account=FinancialAccount.builder().accessAccount(owner).financialAccountType(type).name("Cuenta").initialBalance(BigDecimal.ZERO).status('A').build(); em.persist(account);
        var plan=SavingsPlan.builder().owner(owner).name("Meta").targetAmount(new BigDecimal("100000")).targetDate(LocalDate.now()).shared('S').status('C').build(); em.persist(plan);
        var member=PlanParticipant.builder().plan(plan).accessAccount(owner).status("withdrawn").build(); em.persist(member);
        for (String amount:new String[]{"30000","20000","10000"}) em.persist(PlanContribution.builder().planParticipant(member).financialAccount(account).amount(new BigDecimal(amount)).date(LocalDate.now()).status(amount.equals("10000")?'R':'A').build());
        em.flush();
        assertEquals(0,new BigDecimal("50000").compareTo(repository.sumActiveByPlanId(plan.getId())));
        assertEquals(0,new BigDecimal("50000").compareTo(repository.sumActiveByParticipantId(member.getId())));
        assertEquals(0,new BigDecimal("50000").compareTo(repository.sumActiveContributionsByAccount(account.getId())));
        assertEquals(0,BigDecimal.ZERO.compareTo(repository.sumActiveContributionsByAccount(Long.MAX_VALUE)));
        assertEquals(0,BigDecimal.ZERO.compareTo(repository.sumActiveByPlanId(Long.MAX_VALUE)));
        assertEquals(member.getId(),repository.sumActiveByParticipantForPlan(plan.getId()).get(0).getParticipantId());
        assertEquals(3,repository.findByPlanParticipantPlanIdAndPlanParticipantAccessAccountId(plan.getId(),owner.getId()).size());
        var contribution=repository.findByPlanParticipantPlanId(plan.getId()).get(0);
        assertTrue(repository.findByIdAndPlanParticipantPlanId(contribution.getId(),Long.MAX_VALUE).isEmpty());
        assertTrue(repository.findByIdAndPlanParticipantPlanIdAndPlanParticipantAccessAccountId(contribution.getId(),plan.getId(),Long.MAX_VALUE).isEmpty());
        assertTrue(repository.existsByPlanParticipantPlanId(plan.getId()));
    }
}
