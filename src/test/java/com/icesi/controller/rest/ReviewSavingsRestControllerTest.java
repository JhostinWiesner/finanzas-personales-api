package com.icesi.controller.rest;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import com.icesi.model.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("RF25/RF28: avance completo del plan")
class ReviewSavingsRestControllerTest extends SavingsRestFixture {
    @Test @DisplayName("RF30 CA-10/11: salida propia conserva aportes y acceso al historial propio")
    void voluntaryWithdrawal() throws Exception {
        var person = account();
        var participation = participants.save(PlanParticipant.builder()
            .plan(plan).accessAccount(person).status("accepted").build());
        var ownAccount = financialAccounts.save(FinancialAccount.builder()
            .accessAccount(person).financialAccountType(financial.getFinancialAccountType())
            .name("Cuenta del participante").initialBalance(new BigDecimal("10000.00")).status('A').build());
        var contribution = contributions.save(PlanContribution.builder()
            .planParticipant(participation).financialAccount(ownAccount).date(today)
            .amount(new BigDecimal("1000.00")).status('A').build());
        var identity = principal(person,"SAVINGS_MANAGE");
        var route = base()+"/participants/me/withdraw";
        mvc.perform(patch(route).with(user(identity)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(participation.getId()))
            .andExpect(jsonPath("$.status").value("withdrawn"));
        mvc.perform(patch(route).with(user(identity)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("withdrawn"));
        assertEquals(0,new BigDecimal("1000").compareTo(contributions.sumActiveByPlanId(plan.getId())));
        mvc.perform(get(base()).with(user(identity))).andExpect(status().isNotFound());
        mvc.perform(get(base()+"/contributions?mine=true").with(user(identity)))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(contribution.getId()));
        mvc.perform(patch(
            base()+"/contributions/"+contribution.getId()+"/withdraw").with(user(identity)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("R"));
    }

    @ParameterizedTest
    @CsvSource({"invited,A","rejected,A","accepted,C","accepted,R"})
    @DisplayName("RF30 CA-12: invitación pendiente, rechazo y plan cerrado/archivado no admiten salida")
    void voluntaryInvalidState(String membership, char planStatus) throws Exception {
        var person = account();
        participants.save(PlanParticipant.builder().plan(plan).accessAccount(person).status(membership).build());
        plan.setStatus(planStatus); plans.saveAndFlush(plan);
        mvc.perform(patch(
            base()+"/participants/me/withdraw").with(user(principal(person,"SAVINGS_MANAGE"))))
            .andExpect(status().isBadRequest());
    }

    @Test @DisplayName("RF30 CA-12/13: propietario400, ajeno404 y permisos401/403")
    void voluntaryOwnershipAndPermissions() throws Exception {
        var route = base()+"/participants/me/withdraw";
        mvc.perform(patch(route).with(user(principal)))
            .andExpect(status().isBadRequest());
        mvc.perform(patch(route)
            .with(user(principal(account(),"SAVINGS_MANAGE")))).andExpect(status().isNotFound());
        assertSecurity("PATCH",route,"");
    }

    @Test @DisplayName("CA-05: restante, cuota por meses completos y nombre por participante")
    void remainingAndName() throws Exception {
        plan.setTargetDate(today.plusMonths(2));
        plans.saveAndFlush(plan);
        contribute(member,"10000.00");
        mvc.perform(get(base()+"/progress").with(user(principal)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.remainingAmount").value(90000))
            .andExpect(jsonPath("$.monthlyRequired").value(45000))
            .andExpect(jsonPath("$.participants[0].participantName").value(owner.getFullName()));
    }

    @Test @DisplayName("CA-06: meta superada conserva porcentaje real y restante/cuota cero")
    void excess() throws Exception {
        contribute(member,"120000.00");
        mvc.perform(get(base()+"/progress").with(user(principal)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.percentage").value(120))
            .andExpect(jsonPath("$.remainingAmount").value(0))
            .andExpect(jsonPath("$.monthlyRequired").value(0));
    }

    @Test @DisplayName("CA-07: meta vencida conserva restante y cuota null")
    void expired() throws Exception {
        plan.setTargetDate(today.minusDays(1));
        plans.saveAndFlush(plan);
        mvc.perform(get(base()+"/progress").with(user(principal)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.remainingAmount").value(100000))
            .andExpect(jsonPath("$.monthlyRequired").value(org.hamcrest.Matchers.nullValue()));
    }
}
