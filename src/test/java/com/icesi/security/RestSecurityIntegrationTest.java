package com.icesi.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Cadena de seguridad /rest/**")
class RestSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("CA-01: GET /rest/anything sin Authorization responde 401")
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/rest/anything"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CA-02: ruta inexistente bajo /rest sin autenticar responde 401 y no 404")
    void unknownPathWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/rest/no-existe"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CA-03 / RN-02: no redirige al login, no crea sesión ni cookie JSESSIONID")
    void noRedirectNoSession() throws Exception {
        MvcResult result = mockMvc.perform(get("/rest/anything")).andReturn();

        assertFalse(result.getResponse().getStatus() / 100 == 3);
        assertNull(result.getResponse().getHeader(HttpHeaders.LOCATION));
        assertNull(result.getRequest().getSession(false));
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertFalse(setCookie != null && setCookie.contains("JSESSIONID"));
    }

    @Test
    @DisplayName("CA-04 / RN-01: POST sin token ni CSRF responde 401 y no 403")
    void postWithoutTokenOrCsrfReturns401() throws Exception {
        mockMvc.perform(post("/rest/anything"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CA-25: /rest/public/** es accesible sin autenticar (404 y no 401 al no existir el recurso)")
    void publicPathIsPermitted() throws Exception {
        mockMvc.perform(get("/rest/public/anything"))
                .andExpect(status().isNotFound());
    }
}
