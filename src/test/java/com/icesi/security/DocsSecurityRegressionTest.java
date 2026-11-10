package com.icesi.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.emptyString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Abrir la documentación no cambia la seguridad de la API ni del MVC")
class DocsSecurityRegressionTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("CA-14: el login del MVC con credenciales válidas sigue entrando a /mvc")
    void mvcLoginStillWorks() throws Exception {
        mockMvc.perform(post("/mvc/auth/login").with(csrf())
                        .param("email", "laura.perez@icesi.edu.co")
                        .param("password", "password123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/mvc"));
    }

    @Test
    @DisplayName("CA-14: el login del MVC con una contraseña errónea sigue volviendo al formulario con el error")
    void mvcLoginWithWrongPasswordStillFails() throws Exception {
        mockMvc.perform(post("/mvc/auth/login").with(csrf())
                        .param("email", "laura.perez@icesi.edu.co")
                        .param("password", "incorrecta"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/mvc/auth/login?error=true"));
    }

    @Test
    @DisplayName("CA-15: un endpoint protegido de la API sin token sigue respondiendo 401 sin cuerpo")
    void protectedRestEndpointStillReturns401() throws Exception {
        mockMvc.perform(get("/rest/accounts"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(emptyString()));
    }

    @Test
    @DisplayName("CA-15: /mvc/admin/** sin sesión sigue redirigiendo al login del MVC")
    void mvcAdminStillRequiresLogin() throws Exception {
        mockMvc.perform(get("/mvc/admin/users"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/mvc/auth/login"));
    }

    @Test
    @DisplayName("CA-16: una ruta fuera de /rest, /mvc y la documentación sigue denegada")
    void unrelatedPathsAreStillDenied() throws Exception {
        mockMvc.perform(get("/ruta-desconocida")).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CA-16: la regla de la documentación no abre rutas vecinas (/v3/otra, /swagger-uix)")
    void neighbourPathsOfTheDocsAreNotOpened() throws Exception {
        mockMvc.perform(get("/v3/otra")).andExpect(status().isForbidden());
        mockMvc.perform(get("/swagger-uix")).andExpect(status().isForbidden());
    }
}
