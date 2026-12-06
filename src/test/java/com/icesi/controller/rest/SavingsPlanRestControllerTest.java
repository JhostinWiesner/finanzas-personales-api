package com.icesi.controller.rest;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.icesi.model.*;
import com.icesi.repository.*;
import com.icesi.security.SecurityUser;
import com.icesi.util.BusinessClock;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import com.icesi.security.TestAccounts;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("M6 REST: planes privados, progreso y ciclo de vida")
class SavingsPlanRestControllerTest extends SavingsRestFixture {
    @Test
    @DisplayName("CA-01/02: crea dueño aceptado y Location contextual sin permitir suplantación")
    void createAndRead() throws Exception {
        mvc.perform(post("/finanzas-personales/rest/savings-plans")
                        .contextPath("/finanzas-personales")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(planBody().replace("{", "{\"ownerId\":999,\"status\":\"R\",")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("A"))
            .andExpect(jsonPath("$.ownerName").value(owner.getFullName()))
            .andExpect(header().string("Location",
                matchesPattern("http://localhost/finanzas-personales/rest/savings-plans/[0-9]+")));
        assertEquals(2, plans.findVisibleByAccountId(owner.getId()).size());
        mvc.perform(get("/rest/savings-plans").with(user(principal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get(base()).with(user(principal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(plan.getId()))
            .andExpect(jsonPath("$.owner").doesNotExist())
            .andExpect(jsonPath("$.participants").doesNotExist())
            .andExpect(content().string(not(containsString("private-hash"))));
    }

    @Test
    @DisplayName("CA-07/08/24: progreso agregado con meta opcional y cierre manual")
    void progressCloseArchive() throws Exception {
        contribute(member, "100000.00");
        mvc.perform(get(base() + "/progress").with(user(principal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accumulatedAmount").value(100000))
            .andExpect(jsonPath("$.percentage").value(100))
            .andExpect(jsonPath("$.participants[0].accumulatedAmount").value(100000))
            .andExpect(jsonPath("$.participants[0].percentage").isEmpty());
        mvc.perform(get(base()).with(user(principal))).andExpect(jsonPath("$.status").value("A"));
        mvc.perform(patch(base() + "/close").with(user(principal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("C"));
        mvc.perform(
               put(base()).with(user(principal)).contentType(MediaType.APPLICATION_JSON).content(planBody()))
            .andExpect(status().isBadRequest());
        mvc.perform(patch(base() + "/archive").with(user(principal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("R"));
        assertEquals(0, contributions.sumActiveByPlanId(plan.getId()).compareTo(new BigDecimal("100000")));
    }

    @Test
    @DisplayName("CA-04/05/25: reemplazo, borrado seguro, meta no alcanzada y conflictos")
    void updateDeleteAndInvalidClose() throws Exception {
        mvc.perform(put(base())
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(planBody().replace("Viaje", "Universidad")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Universidad"));
        mvc.perform(patch(base() + "/close").with(user(principal))).andExpect(status().isBadRequest());
        var empty = plan(owner);
        mvc.perform(delete("/rest/savings-plans/{id}", empty.getId()).with(user(principal)))
            .andExpect(status().isNoContent());
        assertFalse(plans.existsById(empty.getId()));
        contribute(member, "100.00");
        mvc.perform(delete(base()).with(user(principal))).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("CA-02/04: ajeno obtiene 404 y miembro aceptado carece de autoridad de dueño")
    void privacyAndOwnership() throws Exception {
        var other = account();
        mvc.perform(get(base()).with(user(principal(other, "SAVINGS_MANAGE"))))
            .andExpect(status().isNotFound());
        membership(other, "accepted");
        mvc.perform(get(base()).with(user(principal(other, "SAVINGS_MANAGE")))).andExpect(status().isOk());
        mvc.perform(put(base())
                        .with(user(principal(other, "SAVINGS_MANAGE")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(planBody()))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CA-03/33: validaciones y JSON inválido producen ProblemDetail 400")
    void validation() throws Exception {
        mvc.perform(post("/rest/savings-plans")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(planBody().replace("100000.00", "0.001").replace("\"S\"", "\"X\"")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.targetAmount").exists())
            .andExpect(jsonPath("$.errors.shared").exists());
        mvc.perform(post("/rest/savings-plans")
                        .with(user(principal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
            .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @CsvSource({"GET,", "GET,/1", "GET,/1/progress", "POST,", "PUT,/1", "DELETE,/1", "PATCH,/1/close",
        "PATCH,/1/archive"})
    @DisplayName("CA-27/28: cada operación exige autenticación y SAVINGS_MANAGE")
    void security(String method, String suffix) throws Exception {
        assertSecurity(method, "/rest/savings-plans" + (suffix == null ? "" : suffix), planBody());
    }
}

abstract class SavingsRestFixture {
    @Autowired MockMvc mvc;
    @Autowired IAccessAccountRepository accounts;
    @Autowired ISavingsPlanRepository plans;
    @Autowired IPlanParticipantRepository participants;
    @Autowired IPlanContributionRepository contributions;
    @Autowired IFinancialAccountRepository financialAccounts;
    @Autowired IFinancialAccountTypeRepository types;
    AccessAccount owner;
    SavingsPlan plan;
    PlanParticipant member;
    FinancialAccount financial;
    SecurityUser principal;
    LocalDate today = LocalDate.now(BusinessClock.ZONE);

    @BeforeEach
    void setupSavings() {
        owner = account();
        principal = principal(owner, "SAVINGS_MANAGE");
        plan = plan(owner);
        member = participants.findByPlanIdAndAccessAccountId(plan.getId(), owner.getId()).orElseThrow();
        var type = types.save(FinancialAccountType.builder().name("Tipo " + UUID.randomUUID()).build());
        financial = financialAccounts.save(FinancialAccount.builder()
                .accessAccount(owner)
                .financialAccountType(type)
                .name("Cuenta privada")
                .initialBalance(new BigDecimal("1000000.00"))
                .status('A')
                .build());
    }
    AccessAccount account() {
        return account("COP");
    }
    /** Cuenta guardada con la moneda indicada; {@code null} para una que todavía no la elige. */
    AccessAccount account(String currency) {
        var account = AccessAccount.builder()
                .email(UUID.randomUUID() + "@icesi.edu.co")
                .fullName("Persona " + UUID.randomUUID())
                .passwordHash("private-hash")
                .registrationDate(today)
                .status('A')
                .build();
        if (currency != null) TestAccounts.withCurrency(account, currency);
        return accounts.save(account);
    }
    SecurityUser principal(AccessAccount account, String... permissions) {
        var role = Role.builder().id(1L).name("USER").build();
        long id = 1;
        for (var permission : permissions)
            role.getPermissions().add(Permission.builder().id(id++).name(permission).build());
        return new SecurityUser(AccessAccount.builder()
                .id(account.getId())
                .email(account.getEmail())
                .fullName(account.getFullName())
                .passwordHash(account.getPasswordHash())
                .status('A')
                .userSettings(account.getUserSettings())
                .roles(java.util.Set.of(role))
                .build());
    }
    SavingsPlan plan(AccessAccount account) {
        var saved = plans.save(SavingsPlan.builder()
                .owner(account)
                .name("Viaje")
                .targetAmount(new BigDecimal("100000.00"))
                .targetDate(today.plusMonths(1))
                .shared('S')
                .status('A')
                .build());
        participants.save(
            PlanParticipant.builder().plan(saved).accessAccount(account).status("accepted").build());
        return saved;
    }
    PlanParticipant membership(AccessAccount account, String status) {
        return participants.save(
            PlanParticipant.builder().plan(plan).accessAccount(account).status(status).build());
    }
    PlanContribution contribute(PlanParticipant author, String amount) {
        return contributions.save(PlanContribution.builder()
                .planParticipant(author)
                .financialAccount(financial)
                .amount(new BigDecimal(amount))
                .date(today)
                .status('A')
                .build());
    }
    String base() {
        return "/rest/savings-plans/" + plan.getId();
    }
    String planBody() {
        return "{\"name\":\"Viaje\",\"targetAmount\":100000.00,\"targetDate\":\"" + today.plusMonths(1)
            + "\",\"shared\":\"S\"}";
    }
    String contributionBody(String amount) {
        return "{\"financialAccountId\":" + financial.getId() + ",\"amount\":" + amount + ",\"date\":\""
            + today + "\"}";
    }
    void assertSecurity(String method, String route, String body) throws Exception {
        var http = org.springframework.http.HttpMethod.valueOf(method);
        mvc.perform(request(http, route).contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isUnauthorized());
        mvc.perform(request(http, route)
                        .with(user(principal(owner, "FINANCE_READ")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
            .andExpect(status().isForbidden());
    }
}
