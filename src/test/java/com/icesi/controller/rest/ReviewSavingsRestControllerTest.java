package com.icesi.controller.rest;

import org.junit.jupiter.api.*;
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
