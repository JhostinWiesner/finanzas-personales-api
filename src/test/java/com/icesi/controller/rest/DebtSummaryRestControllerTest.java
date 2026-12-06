package com.icesi.controller.rest;

import com.icesi.security.TestAccounts;
import com.icesi.model.*;
import com.icesi.repository.*;
import com.icesi.security.*;
import com.icesi.util.BusinessClock;
import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("RF22: resumen privado de deudas")
class DebtSummaryRestControllerTest {
    @Autowired MockMvc mvc;
    @Autowired IAccessAccountRepository accounts;
    @Autowired IDebtRepository debts;
    @Autowired IDebtPaymentRepository payments;
    @Autowired IJwtService jwt;
    @Autowired IRoleRepository roles;
    AccessAccount owner;
    LocalDate today = LocalDate.now(BusinessClock.ZONE);

    @BeforeEach void setup() {
        owner = accounts.save(TestAccounts.withCurrency(AccessAccount.builder().email(UUID.randomUUID()+"@icesi.edu.co")
            .fullName("Resumen privado").passwordHash("unused").status('A').registrationDate(today).build(), "COP"));
        var role = roles.findByName("USER").orElseThrow();
        owner.getRoles().add(role);
    }

    String token() { accounts.flush(); return jwt.generateToken(new SecurityUser(owner)); }

    Debt debt(AccessAccount account, char type, char status, int days, String amount) {
        return debts.save(Debt.builder().accessAccount(account).counterparty("Privada")
            .type(type).status(status).totalAmount(new BigDecimal(amount))
            .originDate(today.minusDays(60)).dueDate(today.plusDays(days)).build());
    }

    @Test @DisplayName("CA-01/02: descuenta varios abonos una sola vez, separa tipos y ventanas")
    void separatesBalancesAndWindows() throws Exception {
        var d = debt(owner,'D','P',-1,"100.00");
        payments.save(DebtPayment.builder().debt(d).amount(new BigDecimal("20.00")).date(today.minusDays(2)).build());
        payments.save(DebtPayment.builder().debt(d).amount(new BigDecimal("30.00")).date(today.minusDays(2)).build());
        debt(owner,'A','P',0,"70.00");
        debt(owner,'D','P',30,"40.00");
        debt(owner,'A','P',31,"10.00");
        debt(owner,'D','C',-2,"900.00");
        mvc.perform(get("/rest/debts/summary").header("Authorization", "Bearer " + token()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalOwed").value(90))
            .andExpect(jsonPath("$.totalReceivable").value(80))
            .andExpect(jsonPath("$.overdueDebts",hasSize(1)))
            .andExpect(jsonPath("$.overdueDebts[0].pendingAmount").value(50))
            .andExpect(jsonPath("$.upcomingDebts",hasSize(2)))
            .andExpect(jsonPath("$.upcomingDebts[0].dueDate").value(today.toString()))
            .andExpect(jsonPath("$.upcomingDebts[1].dueDate").value(today.plusDays(30).toString()));
    }

    @Test @DisplayName("CA-03: cuenta nueva recibe ceros y nunca deudas de la semilla")
    void emptyAndPrivate() throws Exception {
        mvc.perform(get("/rest/debts/summary").header("Authorization", "Bearer " + token()))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalOwed").value(0))
            .andExpect(jsonPath("$.totalReceivable").value(0))
            .andExpect(jsonPath("$.overdueDebts",hasSize(0))).andExpect(jsonPath("$.upcomingDebts",hasSize(0)));
    }

    @Test @DisplayName("CA-03: sin sesión401 y autenticado sin permiso403")
    void permissions() throws Exception {
        mvc.perform(get("/rest/debts/summary")).andExpect(status().isUnauthorized());
        owner.getRoles().clear();
        mvc.perform(get("/rest/debts/summary").header("Authorization", "Bearer " + token()))
            .andExpect(status().isForbidden());
    }
}
