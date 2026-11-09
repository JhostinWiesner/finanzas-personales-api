package com.icesi.controller.rest;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Catálogos públicos: /rest/public/currencies y /rest/public/academic-programs")
class PublicCatalogRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("CA-14: las monedas se listan sin token con código, nombre y símbolo")
    void currenciesWithoutToken() throws Exception {
        mockMvc.perform(get("/rest/public/currencies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].code", containsInAnyOrder("COP", "USD", "EUR")))
                .andExpect(jsonPath("$[?(@.code=='USD')].name").value("Dólar estadounidense"))
                .andExpect(jsonPath("$[?(@.code=='USD')].symbol").value("US$"));
    }

    @Test
    @DisplayName("CA-15: los programas académicos se listan sin token con id y nombre")
    void academicProgramsWithoutToken() throws Exception {
        mockMvc.perform(get("/rest/public/academic-programs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[*].id").exists())
                .andExpect(jsonPath("$[*].name", org.hamcrest.Matchers.hasItem("Ingeniería de Sistemas")));
    }

    @Test
    @DisplayName("CA-14 / CA-15: un Bearer inválido no bloquea los catálogos públicos")
    void invalidBearerDoesNotBlockPublicCatalogs() throws Exception {
        mockMvc.perform(get("/rest/public/currencies").header("Authorization", "Bearer basura"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("CA-16: los catálogos son de solo lectura (POST, PUT y DELETE responden 405)")
    void catalogsAreReadOnly() throws Exception {
        for (String path : new String[]{"/rest/public/currencies", "/rest/public/academic-programs"}) {
            mockMvc.perform(post(path).contentType("application/json").content("{}"))
                    .andExpect(status().isMethodNotAllowed());
            mockMvc.perform(put(path).contentType("application/json").content("{}"))
                    .andExpect(status().isMethodNotAllowed());
            mockMvc.perform(delete(path)).andExpect(status().isMethodNotAllowed());
        }
    }
}
