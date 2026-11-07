package com.icesi.controller.rest;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("M6 REST: aportes privados y retiro lógico")
class PlanContributionRestControllerTest extends SavingsRestFixture {
    @Test
    @DisplayName("CA-15/16/19: crea con Location, consulta sin cuenta privada y corrige aporte propio")
    void createReadUpdate() throws Exception {
        mvc.perform(post("/finanzas-personales" + base() + "/contributions")
                        .contextPath("/finanzas-personales")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contributionBody("30000.00")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.amount").value(30000))
            .andExpect(jsonPath("$.participantId").value(member.getId()))
            .andExpect(jsonPath("$.status").value("A"))
            .andExpect(jsonPath("$.financialAccountId").doesNotExist())
            .andExpect(jsonPath("$.financialAccount").doesNotExist())
            .andExpect(header().string("Location",
                matchesPattern("http://localhost/finanzas-personales" + base() + "/contributions/[0-9]+")));
        var contribution = contributions.findByPlanParticipantPlanId(plan.getId()).get(0);
        String path = base() + "/contributions/" + contribution.getId();
        mvc.perform(get(path).with(user(principal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.planId").value(plan.getId()));
        mvc.perform(get(base() + "/contributions").with(user(principal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(put(path)
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contributionBody("20000.00")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value(20000));
    }

    @Test
    @DisplayName(
        "CA-20/21/23/32: retirado consulta y retira lo propio en plan archivado de forma idempotente")
    void
    historicalWithdrawal() throws Exception {
        var actor = account();
        var membership = membership(actor, "accepted");
        var contribution = contribute(membership, "500.00");
        membership.setStatus("withdrawn");
        participants.flush();
        plan.setStatus('R');
        plans.flush();
        var actorPrincipal = principal(actor, "SAVINGS_MANAGE");
        String path = base() + "/contributions/" + contribution.getId();
        mvc.perform(get(base() + "/contributions").queryParam("mine", "true").with(user(actorPrincipal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get(base() + "/contributions").with(user(actorPrincipal)))
            .andExpect(status().isNotFound());
        mvc.perform(get(path).with(user(actorPrincipal))).andExpect(status().isOk());
        mvc.perform(patch(path + "/withdraw").with(user(actorPrincipal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("R"));
        mvc.perform(delete(path).with(user(actorPrincipal))).andExpect(status().isNoContent());
        assertTrue(contributions.existsById(contribution.getId()));
        assertEquals(0, contributions.sumActiveByPlanId(plan.getId()).signum());
        mvc.perform(put(path)
                        .with(user(actorPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contributionBody("600.00")))
            .andExpect(status().isBadRequest());
        mvc.perform(post(base() + "/contributions")
                        .with(user(actorPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contributionBody("600.00")))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-14/17/18: dueño no edita aporte ajeno, padre erróneo y ajeno son 404")
    void privacy() throws Exception {
        var another = membership(account(), "accepted");
        var contribution = contribute(another, "100.00");
        String path = base() + "/contributions/" + contribution.getId();
        mvc.perform(get(path).with(user(principal))).andExpect(status().isOk());
        mvc.perform(put(path)
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contributionBody("200.00")))
            .andExpect(status().isNotFound());
        mvc.perform(delete(path).with(user(principal))).andExpect(status().isNotFound());
        mvc.perform(
               get("/rest/savings-plans/999999/contributions/" + contribution.getId()).with(user(principal)))
            .andExpect(status().isNotFound());
        mvc.perform(get(path).with(user(principal(account(), "SAVINGS_MANAGE"))))
            .andExpect(status().isNotFound());
        mvc.perform(get("/rest/savings-plans/999999/contributions")
                        .queryParam("mine", "true")
                        .with(user(principal)))
            .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-15/33: precisión, cuenta, fecha y monto se validan con 400")
    void validation() throws Exception {
        mvc.perform(post(base() + "/contributions")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contributionBody("1.001")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.amount").exists());
        mvc.perform(post(base() + "/contributions")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"financialAccountId\":0,\"amount\":-1}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.financialAccountId").exists())
            .andExpect(jsonPath("$.errors.date").exists());
        mvc.perform(post(base() + "/contributions")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contributionBody("100.00").replace(
                            today.toString(), today.plusDays(1).toString())))
            .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @CsvSource({"GET,", "GET,/1", "POST,", "PUT,/1", "PATCH,/1/withdraw", "DELETE,/1"})
    @DisplayName("CA-27/28: cada operación de aportes exige autenticación y permiso")
    void security(String method, String suffix) throws Exception {
        assertSecurity(method, "/rest/savings-plans/1/contributions" + (suffix == null ? "" : suffix),
            contributionBody("100.00"));
    }
}
