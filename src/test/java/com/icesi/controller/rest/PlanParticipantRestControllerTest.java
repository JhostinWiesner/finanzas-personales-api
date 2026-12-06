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
@DisplayName("M6 REST: invitaciones y privacidad de miembros")
class PlanParticipantRestControllerTest extends SavingsRestFixture {
    @Test
    @DisplayName(
        "CA-10/11/12/31: invita, rechaza, reinvita misma fila y acepta sin exponer el plan al invitado")
    void
    invitationLifecycle() throws Exception {
        var invitee = account();
        var invitedPrincipal = principal(invitee, "SAVINGS_MANAGE");
        String body = "{\"inviteeEmail\":\"" + invitee.getEmail() + "\",\"individualGoal\":50000.00}";
        mvc.perform(post(base() + "/participants")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("invited"))
            .andExpect(header().string(
                "Location", matchesPattern("http://localhost" + base() + "/participants/[0-9]+")));
        var invited =
            participants.findByPlanIdAndAccessAccountId(plan.getId(), invitee.getId()).orElseThrow();
        mvc.perform(get("/rest/savings-plans/invitations").with(user(invitedPrincipal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].participantId").value(invited.getId()))
            .andExpect(jsonPath("$[0].planName").value(plan.getName()))
            .andExpect(jsonPath("$[0].ownerName").value(owner.getFullName()))
            .andExpect(jsonPath("$[0].targetAmount").doesNotExist())
            .andExpect(jsonPath("$[0].owner").doesNotExist());
        mvc.perform(get(base()).with(user(invitedPrincipal))).andExpect(status().isNotFound());
        mvc.perform(get(base() + "/participants").with(user(invitedPrincipal)))
            .andExpect(status().isNotFound());
        mvc.perform(post(base() + "/participants")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
            .andExpect(status().isConflict());
        mvc.perform(patch(base() + "/participants/me/reject").with(user(invitedPrincipal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("rejected"));
        mvc.perform(post(base() + "/participants")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(invited.getId()));
        mvc.perform(patch(base() + "/participants/me/accept").with(user(invitedPrincipal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("accepted"));
        mvc.perform(get(base() + "/participants").with(user(invitedPrincipal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get(base() + "/participants/" + invited.getId()).with(user(invitedPrincipal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.participantName").value(invitee.getFullName()))
            .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    @DisplayName("CA-33 / CA-34: invitar a quien tiene otra moneda o ninguna responde 409 sin crear la membresía")
    void incompatibleCurrency() throws Exception {
        var expected = java.util.Map.of(
            "USD", "Solo puedes invitar a personas con la misma moneda base del plan.",
            "", "La persona invitada todavía no ha elegido su moneda base.");
        for (var entry : expected.entrySet()) {
            var invitee = account(entry.getKey().isEmpty() ? null : entry.getKey());
            mvc.perform(post(base() + "/participants")
                            .with(user(principal))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"inviteeEmail\":\"" + invitee.getEmail() + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(entry.getValue()));
            assertTrue(participants.findByPlanIdAndAccessAccountId(plan.getId(), invitee.getId()).isEmpty());
        }
    }

    @Test
    @DisplayName("CA-13/23: actualiza meta opcional y retiro conserva aportes activos")
    void updateAndWithdraw() throws Exception {
        var other = account();
        var membership = membership(other, "accepted");
        contribute(membership, "100.00");
        var path = base() + "/participants/" + membership.getId();
        mvc.perform(put(path)
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"individualGoal\":1000.00}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.individualGoal").value(1000));
        mvc.perform(put(path)
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"individualGoal\":null}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.individualGoal").isEmpty());
        mvc.perform(patch(path + "/withdraw").with(user(principal(other, "SAVINGS_MANAGE"))))
            .andExpect(status().isForbidden());
        mvc.perform(patch(path + "/withdraw").with(user(principal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("withdrawn"));
        assertEquals(
            0, contributions.sumActiveByPlanId(plan.getId()).compareTo(new java.math.BigDecimal("100.00")));
        mvc.perform(delete(path).with(user(principal))).andExpect(status().isNoContent());
        mvc.perform(delete(base() + "/participants/" + member.getId()).with(user(principal)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("CA-10/12/14: tercero no responde invitación, padre erróneo 404 y entradas inválidas 400")
    void errors() throws Exception {
        membership(account(), "invited");
        mvc.perform(
               patch(base() + "/participants/me/accept").with(user(principal(account(), "SAVINGS_MANAGE"))))
            .andExpect(status().isNotFound());
        mvc.perform(get("/rest/savings-plans/999999/participants/" + member.getId()).with(user(principal)))
            .andExpect(status().isNotFound());
        mvc.perform(post(base() + "/participants")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inviteeEmail\":\"inválido\",\"individualGoal\":0}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.inviteeEmail").exists())
            .andExpect(jsonPath("$.errors.individualGoal").exists());
        mvc.perform(put(base() + "/participants/" + member.getId())
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"individualGoal\":-1}"))
            .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @CsvSource({"GET,/invitations", "GET,/1/participants", "GET,/1/participants/1", "POST,/1/participants",
        "PUT,/1/participants/1", "PATCH,/1/participants/me/accept", "PATCH,/1/participants/me/reject",
        "PATCH,/1/participants/1/withdraw", "DELETE,/1/participants/1"})
    @DisplayName("CA-27/28: invitaciones y miembros exigen SAVINGS_MANAGE en cada método")
    void security(String method, String suffix) throws Exception {
        assertSecurity(method, "/rest/savings-plans" + suffix,
            "{\"inviteeEmail\":\"mateo@icesi.edu.co\",\"individualGoal\":100.00}");
    }
}
