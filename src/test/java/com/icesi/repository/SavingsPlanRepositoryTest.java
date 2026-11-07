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
@DisplayName("M6: privacidad y bloqueo de planes")
class SavingsPlanRepositoryTest {
    @Autowired ISavingsPlanRepository repository;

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

    @Test @DisplayName("RN-01: solo accepted consulta planes; invitado no obtiene detalle")
    void visibility() {
        assertEquals(1,repository.findVisibleByAccountId(owner.getId()).size());
        assertTrue(repository.findVisibleById(plan.getId(),other.getId()).isEmpty());
        var invitation=PlanParticipant.builder().plan(plan).accessAccount(other).status("invited").build(); em.persist(invitation); em.flush();
        assertTrue(repository.findVisibleByAccountId(other.getId()).isEmpty());
        invitation.setStatus("accepted"); em.flush();
        assertTrue(repository.findVisibleById(plan.getId(),other.getId()).isPresent());
        invitation.setStatus("withdrawn"); em.flush();
        assertTrue(repository.findVisibleByAccountId(other.getId()).isEmpty());
    }
    @Test @DisplayName("RN-07: propietario y bloqueo se resuelven por id")
    void ownershipAndLock() {
        assertTrue(repository.findByIdAndOwnerId(plan.getId(),owner.getId()).isPresent());
        assertTrue(repository.findByIdAndOwnerId(plan.getId(),other.getId()).isEmpty());
        assertEquals(plan.getId(),repository.findByIdForUpdate(plan.getId()).orElseThrow().getId());
        assertTrue(repository.findByIdForUpdate(Long.MAX_VALUE).isEmpty());
    }
}
