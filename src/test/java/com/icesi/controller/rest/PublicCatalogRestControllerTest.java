package com.icesi.controller.rest;

import com.jayway.jsonpath.JsonPath;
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
    @DisplayName("CA-10: una moneda se consulta por código sin token con código, nombre y símbolo")
    void currencyByCodeWithoutToken() throws Exception {
        mockMvc.perform(get("/rest/public/currencies/USD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("USD"))
                .andExpect(jsonPath("$.name").value("Dólar estadounidense"))
                .andExpect(jsonPath("$.symbol").value("US$"));
    }

    @Test
    @DisplayName("CA-11: el código en minúsculas se acepta y se devuelve en mayúsculas")
    void currencyByLowercaseCode() throws Exception {
        mockMvc.perform(get("/rest/public/currencies/cop"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COP"));
    }

    @Test
    @DisplayName("CA-12: un código inexistente o mal formado responde 404")
    void currencyByUnknownCode() throws Exception {
        mockMvc.perform(get("/rest/public/currencies/ZZZ")).andExpect(status().isNotFound());
        mockMvc.perform(get("/rest/public/currencies/PESOS")).andExpect(status().isNotFound());
        mockMvc.perform(get("/rest/public/currencies/12")).andExpect(status().isNotFound());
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
    @DisplayName("CA-25: un programa se consulta por id sin token con id y nombre")
    void academicProgramByIdWithoutToken() throws Exception {
        String body = mockMvc.perform(get("/rest/public/academic-programs"))
                .andReturn().getResponse().getContentAsString();
        Integer id = JsonPath.read(body, "$[0].id");

        mockMvc.perform(get("/rest/public/academic-programs/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").isString());
    }

    @Test
    @DisplayName("CA-26: un id inexistente responde 404 y uno no numérico responde 400")
    void academicProgramByUnknownId() throws Exception {
        mockMvc.perform(get("/rest/public/academic-programs/999999")).andExpect(status().isNotFound());
        mockMvc.perform(get("/rest/public/academic-programs/abc")).andExpect(status().isBadRequest());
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
