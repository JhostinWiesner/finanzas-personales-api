package com.icesi.controller.rest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static com.icesi.security.TestSecurityUsers.asUser;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Lista pública de monedas: /rest/public/currencies")
class PublicCatalogRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("CA-05: las monedas vigentes se listan sin token con código, nombre y símbolo")
    void currenciesWithoutToken() throws Exception {
        mockMvc.perform(get("/rest/public/currencies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItems("COP", "USD", "EUR")))
                .andExpect(jsonPath("$[*].code", not(hasItem("DEM"))))
                .andExpect(jsonPath("$[?(@.code=='USD')].name").value("Dólar estadounidense"))
                .andExpect(jsonPath("$[?(@.code=='USD')].symbol").value("US$"));
    }

    @Test
    @DisplayName("CA-05: un Bearer inválido no bloquea la lista pública")
    void invalidBearerDoesNotBlockPublicList() throws Exception {
        mockMvc.perform(get("/rest/public/currencies").header("Authorization", "Bearer basura"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("CA-05: la lista es de solo lectura (POST, PUT y DELETE responden 405)")
    void listIsReadOnly() throws Exception {
        mockMvc.perform(post("/rest/public/currencies").contentType("application/json").content("{}"))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(put("/rest/public/currencies").contentType("application/json").content("{}"))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(delete("/rest/public/currencies")).andExpect(status().isMethodNotAllowed());
    }

    @Test
    @DisplayName("CA-14 (personal-edition): las rutas de programas académicos ya no existen")
    void academicProgramRoutesAreGone() throws Exception {
        mockMvc.perform(get("/rest/public/academic-programs")).andExpect(status().isNotFound());
        mockMvc.perform(get("/rest/public/academic-programs/1")).andExpect(status().isNotFound());
        mockMvc.perform(post("/rest/academic-programs").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/rest/academic-programs").with(asUser(2L, "USER", "FINANCE_READ"))
                        .contentType("application/json").content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-15 (personal-edition): la consulta por código y la escritura de monedas ya no existen")
    void currencyCatalogRoutesAreGone() throws Exception {
        mockMvc.perform(get("/rest/public/currencies/COP")).andExpect(status().isNotFound());
        mockMvc.perform(post("/rest/currencies").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/rest/currencies").with(asUser(1L, "ADMIN"))
                        .contentType("application/json").content("{}"))
                .andExpect(status().isNotFound());
    }
}
