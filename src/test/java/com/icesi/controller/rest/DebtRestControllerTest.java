package com.icesi.controller.rest;

import com.icesi.security.TestAccounts;
import com.icesi.model.*;
import com.icesi.repository.*;
import com.icesi.security.SecurityUser;
import com.icesi.util.BusinessClock;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("M5 REST: deudas privadas con servicios reales")
class DebtRestControllerTest {
    @Autowired MockMvc mvc;
    @Autowired IAccessAccountRepository accounts;
    @Autowired IDebtRepository debts;
    @Autowired IDebtPaymentRepository payments;
    AccessAccount owner;
    SecurityUser principal;
    Debt debt;
    static final String BODY = """
            {"counterparty":"Librería","type":"D","totalAmount":100000.00,
             "originDate":"2026-11-01","dueDate":"2026-11-30","description":"Libros"}
            """;
    @BeforeEach void setup() {
        owner=account(); principal=principal(owner,"FINANCE_READ","FINANCE_WRITE"); debt=debt(owner);
    }
    AccessAccount account() {
        return accounts.save(TestAccounts.withCurrency(AccessAccount.builder().email(UUID.randomUUID()+"@test.co").passwordHash("private-hash")
                .fullName("Usuario REST").status('A').registrationDate(LocalDate.now(BusinessClock.ZONE)).build(), "COP"));
    }
    SecurityUser principal(AccessAccount account,String... permissions) {
        var role=Role.builder().id(1L).name("USER").build();
        long permissionId=1;
        for(var permission:permissions) role.getPermissions().add(Permission.builder().id(permissionId++).name(permission).build());
        return new SecurityUser(AccessAccount.builder().id(account.getId()).email(account.getEmail())
                .passwordHash(account.getPasswordHash()).fullName(account.getFullName()).status('A').userSettings(account.getUserSettings()).roles(java.util.Set.of(role)).build());
    }
    Debt debt(AccessAccount account) {
        return debts.save(Debt.builder().accessAccount(account).counterparty("Librería").type('D').totalAmount(new BigDecimal("100000.00"))
                .originDate(LocalDate.of(2026,11,1)).dueDate(LocalDate.of(2026,11,30)).description("Libros").status('P').build());
    }
    @Test @DisplayName("CA-01/02/20: lista privada y salida sin propietario, pagos ni contraseña")
    void listAndRead() throws Exception {
        debt(account());
        mvc.perform(get("/rest/debts").with(user(principal))).andExpect(status().isOk()).andExpect(jsonPath("$",hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(debt.getId()));
        mvc.perform(get("/rest/debts/{id}",debt.getId()).with(user(principal))).andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("D")).andExpect(jsonPath("$.status").value("P"))
                .andExpect(jsonPath("$.counterparty").value("Librería")).andExpect(jsonPath("$.accessAccount").doesNotExist())
                .andExpect(jsonPath("$.payments").doesNotExist()).andExpect(content().string(not(containsString("private-hash"))));
        mvc.perform(get("/rest/debts").with(user(principal(account(),"FINANCE_READ")))).andExpect(status().isOk()).andExpect(content().json("[]"));
    }
    @Test @DisplayName("CA-05/07: crea con Location contextual, ignora propietario y estado enviados y reemplaza campos editables")
    void createUpdate() throws Exception {
        var body=BODY.strip().replace("{","{\"accessAccountId\":999,\"status\":\"C\",\"id\":999,");
        var result=mvc.perform(post("/finanzas-personales/rest/debts").contextPath("/finanzas-personales").with(user(principal))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated())
                .andExpect(header().string("Location",matchesPattern("http://localhost/finanzas-personales/rest/debts/[0-9]+")))
                .andExpect(jsonPath("$.status").value("P")).andExpect(jsonPath("$.id").value(not(999))).andReturn();
        assertEquals(2,debts.findByAccessAccountId(owner.getId()).size());
        mvc.perform(put("/rest/debts/{id}",debt.getId()).with(user(principal)).contentType(MediaType.APPLICATION_JSON)
                .content(BODY.replace("100000.00","80000.00").replace("Librería","Universidad")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(debt.getId()))
                .andExpect(jsonPath("$.counterparty").value("Universidad")).andExpect(jsonPath("$.totalAmount").value(80000));
    }
    @Test @DisplayName("CA-03/08: saldo agregado y borrado sin dependientes")
    void balanceDelete() throws Exception {
        payments.save(DebtPayment.builder().debt(debt).amount(new BigDecimal("30000.00")).date(LocalDate.of(2026,11,1)).build());
        payments.save(DebtPayment.builder().debt(debt).amount(new BigDecimal("20000.00")).date(LocalDate.of(2026,11,2)).build());
        mvc.perform(get("/rest/debts/{id}/balance",debt.getId()).with(user(principal))).andExpect(status().isOk())
                .andExpect(jsonPath("$.debtId").value(debt.getId())).andExpect(jsonPath("$.totalAmount").value(100000))
                .andExpect(jsonPath("$.paidAmount").value(50000)).andExpect(jsonPath("$.pendingAmount").value(50000)).andExpect(jsonPath("$.status").value("P"));
        mvc.perform(delete("/rest/debts/{id}",debt.getId()).with(user(principal))).andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        var empty=debt(owner);
        mvc.perform(delete("/rest/debts/{id}",empty.getId()).with(user(principal))).andExpect(status().isNoContent()).andExpect(content().string(""));
        assertFalse(debts.existsById(empty.getId()));
    }
    @ParameterizedTest @CsvSource({"GET,/rest/debts/ID","GET,/rest/debts/ID/balance","PUT,/rest/debts/ID","DELETE,/rest/debts/ID"})
    @DisplayName("CA-04/09: deuda ajena responde 404 sin revelar propietario")
    void foreign(String method,String route) throws Exception {
        var foreign=debt(account());
        mvc.perform(request(org.springframework.http.HttpMethod.valueOf(method),route.replace("ID",foreign.getId().toString()))
                .with(user(principal)).contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Recurso no encontrado."));
    }
    @ParameterizedTest @CsvSource({"GET,/rest/debts","GET,/rest/debts/1","GET,/rest/debts/1/balance","POST,/rest/debts","PUT,/rest/debts/1","DELETE,/rest/debts/1"})
    @DisplayName("CA-18/19: cada operación requiere autenticación y su permiso correspondiente")
    void security(String method,String route) throws Exception {
        var http=org.springframework.http.HttpMethod.valueOf(method);
        mvc.perform(request(http,route).contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isUnauthorized()).andExpect(content().string(""));
        var wrongPermission=method.equals("GET")?"FINANCE_WRITE":"FINANCE_READ";
        mvc.perform(request(http,route).with(user(principal(owner,wrongPermission))).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden()).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }
    @ParameterizedTest @CsvSource({"POST,/rest/debts","PUT,/rest/debts/1"})
    @DisplayName("CA-06/20: validación de body devuelve ProblemDetail con errors")
    void invalidBody(String method,String route) throws Exception {
        mvc.perform(request(org.springframework.http.HttpMethod.valueOf(method),route).with(user(principal)).contentType(MediaType.APPLICATION_JSON)
                .content(BODY.replace("100000.00","1.001").replace("\"D\"","\"X\""))).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.totalAmount").exists()).andExpect(jsonPath("$.errors.type").exists());
    }
    @Test @DisplayName("CA-20/21: JSON, id y fechas inválidas responden 400")
    void invalidJsonAndDates() throws Exception {
        mvc.perform(post("/rest/debts").with(user(principal)).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/rest/debts/no-numero").with(user(principal))).andExpect(status().isBadRequest());
        mvc.perform(post("/rest/debts").with(user(principal)).contentType(MediaType.APPLICATION_JSON)
                .content(BODY.replace("2026-11-30","2026-10-30"))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").exists());
    }
}
