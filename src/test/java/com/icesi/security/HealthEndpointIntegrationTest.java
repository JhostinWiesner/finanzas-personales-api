package com.icesi.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("GET /actuator/health: comprobación de salud")
class HealthEndpointIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("CA-24 / CA-25: responde 200 sin token y solo trae el estado")
    void answersOnlyTheStatus() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"UP\"}", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator", "/actuator/env", "/actuator/info", "/actuator/beans",
            "/actuator/health/liveness", "/actuator/health/ping", "/actuator/shutdown"})
    @DisplayName("CA-26: ningún otro endpoint de Actuator es accesible")
    void hidesEverythingElse(String path) throws Exception {
        mockMvc.perform(get(path)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CA-26: la API sigue exigiendo token")
    void keepsTheApiProtected() throws Exception {
        mockMvc.perform(get("/rest/accounts")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CA-15: en dev la consola H2 sigue permitida y puede usar marcos propios")
    void keepsTheH2ConsoleInDev() throws Exception {
        // MockMvc no registra el servlet de la consola: se comprueba que la seguridad no la bloquea.
        mockMvc.perform(get("/h2-console/"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("X-Frame-Options", "SAMEORIGIN"));
    }
}
