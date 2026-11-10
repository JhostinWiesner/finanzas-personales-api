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
@DisplayName("M6: consultas de membresía e invitaciones")
class PlanParticipantRepositoryTest {
    @Autowired IPlanParticipantRepository repository;

    @Autowired EntityManager em;
    AccessAccount owner, other;
    SavingsPlan plan;
    PlanParticipant member;
    @BeforeEach void setup() {
        owner=account("owner"); other=account("other");
        plan=SavingsPlan.builder().owner(owner).name("Viaje").targetAmount(new BigDecimal("100000.00"))
            .targetDate(LocalDate.now().plusDays(10)).shared('S').status('A').build(); em.persist(plan);
        member=PlanParticipant.builder().plan(plan).accessAccount(owner).status("accepted").build(); em.persist(member); em.flush();
    }
    AccessAccount account(String name) {
        var a=AccessAccount.builder().email(name+"@icesi.edu.co").passwordHash("hash").fullName(name)
            .status('A').registrationDate(LocalDate.now()).build(); em.persist(a); return a;
    }

    @Test @DisplayName("RN-03: consulta por padre y cuenta; invitaciones solo del actor")
    void parentAndActor() {
        assertTrue(repository.findByIdAndPlanId(member.getId(),Long.MAX_VALUE).isEmpty());
        assertTrue(repository.findByPlanIdAndAccessAccountId(plan.getId(),other.getId()).isEmpty());
        assertTrue(repository.existsByPlanIdAndAccessAccountId(plan.getId(),owner.getId()));
        assertEquals(1,repository.findByPlanId(plan.getId()).size());
        assertTrue(repository.findByAccessAccountIdAndStatus(owner.getId(),"invited").isEmpty());
        member.setStatus("invited"); em.flush();
        assertEquals(1,repository.findByAccessAccountIdAndStatus(owner.getId(),"invited").size());
    }
    @Test @DisplayName("RN-03: base impide dos membresías para el mismo usuario y plan")
    void uniqueMembership() {
        assertThrows(RuntimeException.class,()-> { em.persist(PlanParticipant.builder().plan(plan).accessAccount(owner).status("invited").build()); em.flush(); });
    }
}
