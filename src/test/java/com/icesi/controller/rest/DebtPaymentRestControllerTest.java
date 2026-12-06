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
@DisplayName("M5 REST: abonos anidados con servicios reales")
class DebtPaymentRestControllerTest {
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
    String paymentBody(String amount) {
        return "{\"amount\":"+amount+",\"date\":\"2026-11-01\"}";
    }
    DebtPayment payment(Debt parent,String amount) {
        return payments.save(DebtPayment.builder().debt(parent).amount(new BigDecimal(amount)).date(LocalDate.of(2026,11,1)).build());
    }
    @Test @DisplayName("CA-10/11/12/16: abono parcial, exacto y sobrepago con saldo y estado persistidos")
    void paymentLifecycle() throws Exception {
        mvc.perform(get("/rest/debts/{id}/payments",debt.getId()).with(user(principal))).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(post("/finanzas-personales/rest/debts/{id}/payments",debt.getId()).contextPath("/finanzas-personales")
                .with(user(principal)).contentType(MediaType.APPLICATION_JSON).content(paymentBody("40000.00")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.debtId").value(debt.getId()))
                .andExpect(jsonPath("$.amount").value(40000)).andExpect(jsonPath("$.date").value("2026-11-01"))
                .andExpect(header().string("Location",matchesPattern("http://localhost/finanzas-personales/rest/debts/"+debt.getId()+"/payments/[0-9]+")));
        mvc.perform(post("/rest/debts/{id}/payments",debt.getId()).with(user(principal)).contentType(MediaType.APPLICATION_JSON).content(paymentBody("60000.01")))
                .andExpect(status().isBadRequest()).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        assertEquals(1,payments.findByDebtIdAndDebtAccessAccountId(debt.getId(),owner.getId()).size());
        mvc.perform(get("/rest/debts/{id}/balance",debt.getId()).with(user(principal))).andExpect(jsonPath("$.pendingAmount").value(60000)).andExpect(jsonPath("$.status").value("P"));
        mvc.perform(post("/rest/debts/{id}/payments",debt.getId()).with(user(principal)).contentType(MediaType.APPLICATION_JSON).content(paymentBody("60000.00")))
                .andExpect(status().isCreated());
        mvc.perform(get("/rest/debts/{id}/balance",debt.getId()).with(user(principal))).andExpect(jsonPath("$.pendingAmount").value(0)).andExpect(jsonPath("$.status").value("C"));
        mvc.perform(get("/rest/debts/{id}/payments",debt.getId()).with(user(principal))).andExpect(status().isOk()).andExpect(jsonPath("$",hasSize(2)));
    }
    @Test @DisplayName("CA-14/16/17: consulta, corrección y eliminación reabren deuda cerrada")
    void readUpdateDelete() throws Exception {
        var payment=payment(debt,"100000.00"); debt.setStatus('C');debts.flush();
        mvc.perform(get("/rest/debts/{debtId}/payments/{id}",debt.getId(),payment.getId()).with(user(principal)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(payment.getId())).andExpect(jsonPath("$.debtId").value(debt.getId()))
                .andExpect(jsonPath("$.debt").doesNotExist());
        mvc.perform(put("/rest/debts/{debtId}/payments/{id}",debt.getId(),payment.getId()).with(user(principal))
                .contentType(MediaType.APPLICATION_JSON).content(paymentBody("80000.00").replace("{","{\"debtId\":999,\"id\":999,")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(payment.getId())).andExpect(jsonPath("$.debtId").value(debt.getId()))
                .andExpect(jsonPath("$.amount").value(80000));
        mvc.perform(get("/rest/debts/{id}/balance",debt.getId()).with(user(principal))).andExpect(jsonPath("$.pendingAmount").value(20000)).andExpect(jsonPath("$.status").value("P"));
        mvc.perform(delete("/rest/debts/{debtId}/payments/{id}",debt.getId(),payment.getId()).with(user(principal)))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get("/rest/debts/{id}/balance",debt.getId()).with(user(principal))).andExpect(jsonPath("$.pendingAmount").value(100000)).andExpect(jsonPath("$.status").value("P"));
        assertFalse(payments.existsById(payment.getId()));
    }
    @ParameterizedTest @CsvSource({"GET,/rest/debts/ID/payments","GET,/rest/debts/ID/payments/PAYMENT","POST,/rest/debts/ID/payments","PUT,/rest/debts/ID/payments/PAYMENT","DELETE,/rest/debts/ID/payments/PAYMENT"})
    @DisplayName("CA-04/14: no accede a padre ajeno ni a pagos bajo padre incorrecto")
    void foreign(String method,String route) throws Exception {
        var otherDebt=debt(account());var otherPayment=payment(otherDebt,"1.00");
        mvc.perform(request(org.springframework.http.HttpMethod.valueOf(method),route.replace("ID",otherDebt.getId().toString()).replace("PAYMENT",otherPayment.getId().toString()))
                .with(user(principal)).contentType(MediaType.APPLICATION_JSON).content(paymentBody("1.00")))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.detail").value("Recurso no encontrado."));
        if(route.contains("PAYMENT")) {
            var ownOther=debt(owner);var ownPayment=payment(ownOther,"1.00");
            mvc.perform(request(org.springframework.http.HttpMethod.valueOf(method),route.replace("ID",debt.getId().toString()).replace("PAYMENT",ownPayment.getId().toString()))
                    .with(user(principal)).contentType(MediaType.APPLICATION_JSON).content(paymentBody("1.00")))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.detail").value("Recurso no encontrado."));
            assertTrue(payments.existsById(ownPayment.getId()));
        }
    }
    @ParameterizedTest @CsvSource({"GET,/rest/debts/1/payments","GET,/rest/debts/1/payments/1","POST,/rest/debts/1/payments","PUT,/rest/debts/1/payments/1","DELETE,/rest/debts/1/payments/1"})
    @DisplayName("CA-18/19: cada operación de abonos requiere autenticación y permiso")
    void security(String method,String route) throws Exception {
        var http=org.springframework.http.HttpMethod.valueOf(method);
        mvc.perform(request(http,route).contentType(MediaType.APPLICATION_JSON).content(paymentBody("1")))
                .andExpect(status().isUnauthorized()).andExpect(content().string(""));
        mvc.perform(request(http,route).with(user(principal(owner,method.equals("GET")?"FINANCE_WRITE":"FINANCE_READ")))
                .contentType(MediaType.APPLICATION_JSON).content(paymentBody("1")))
                .andExpect(status().isForbidden()).andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }
    @ParameterizedTest @CsvSource({"POST","PUT"})
    @DisplayName("CA-13/20/22: monto, fecha obligatoria y fecha de negocio inválidos responden 400")
    void invalid(String method) throws Exception {
        var payment=payment(debt,"1.00");
        String route="/rest/debts/"+debt.getId()+"/payments"+(method.equals("PUT")?"/"+payment.getId():"");
        var http=org.springframework.http.HttpMethod.valueOf(method);
        mvc.perform(request(http,route).with(user(principal)).contentType(MediaType.APPLICATION_JSON).content("{\"amount\":0}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.amount").exists()).andExpect(jsonPath("$.errors.date").exists());
        mvc.perform(request(http,route).with(user(principal)).contentType(MediaType.APPLICATION_JSON).content(paymentBody("1.001")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.amount").exists());
        mvc.perform(request(http,route).with(user(principal)).contentType(MediaType.APPLICATION_JSON).content(paymentBody("1").replace("2026-11-01","2026-10-31")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").exists());
        mvc.perform(request(http,route).with(user(principal)).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
    }
}
