package com.icesi.controller.mvc;

import com.icesi.repository.IAccessAccountRepository;
import com.icesi.security.SecurityUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("MVC: pantalla de login del panel, sin registro")
class AuthControllerTest {

    private static final String LOGIN = "/mvc/auth/login";
    private static final String REGISTER = "/mvc/auth/register";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IAccessAccountRepository accountRepository;

    private RequestPostProcessor admin() {
        return user(new SecurityUser(accountRepository.findByEmail("admin@example.com").orElseThrow()));
    }

    private MockHttpServletRequestBuilder registration() {
        return post(REGISTER).with(csrf())
                .param("email", "mvc.nuevo@example.com")
                .param("fullName", "Persona de Prueba")
                .param("password", "Clave12345")
                .param("confirmPassword", "Clave12345")
                .param("currencyCode", "COP");
    }

    @Test
    @DisplayName("CA-08 / CA-28: el login no invita a registrarse y enlaza la app web (URL por defecto)")
    void loginLinksTheWebAppInsteadOfRegistration() throws Exception {
        mockMvc.perform(get(LOGIN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"http://localhost:5173/finanzas-personales-front/\"")))
                .andExpect(content().string(containsString("Ir a la aplicación web")))
                .andExpect(content().string(not(containsString("Regístrate"))))
                .andExpect(content().string(not(containsString(REGISTER))));
    }

    @Test
    @DisplayName("CA-03: el rechazo por falta de rol explica que el panel es solo para administradores")
    void notAdminMessage() throws Exception {
        mockMvc.perform(get(LOGIN).param("notAdmin", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("El panel es solo para administradores.")))
                .andExpect(content().string(containsString("Ir a la aplicación web")));
    }

    @Test
    @DisplayName("CA-23 / RN-08: el cierre por cambios en la cuenta se avisa sin detallar el motivo")
    void expiredSessionMessage() throws Exception {
        mockMvc.perform(get(LOGIN).param("expired", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "Tu sesión se cerró porque tu cuenta cambió. Inicia sesión de nuevo.")));
    }

    @Test
    @DisplayName("CA-14 / CA-15: el login lleva la marca Squared² y dice que es el panel de administración")
    void loginShowsTheBrand() throws Exception {
        mockMvc.perform(get(LOGIN))
                .andExpect(content().string(containsString("<title>Iniciar sesión · Squared²</title>")))
                .andExpect(content().string(containsString("Squared<sup>²</sup>")))
                .andExpect(content().string(containsString("Panel de administración")))
                .andExpect(content().string(not(containsString("Finanzas Personales"))));
    }

    @Test
    @DisplayName("CA-14 / CA-15: las pantallas del panel llevan la marca en el título y la barra")
    void panelShowsTheBrand() throws Exception {
        mockMvc.perform(get("/mvc").with(admin()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<title>Inicio · Squared²</title>")))
                .andExpect(content().string(containsString("Squared<sup>²</sup>")))
                .andExpect(content().string(not(containsString("Finanzas Personales"))));
    }

    @Test
    @DisplayName("CA-28 / RN-09: el enlace usa la URL configurada")
    void configuredUrlReachesTheModel() {
        assertEquals("https://app.example.com/", new AuthController("https://app.example.com/").webAppUrl());
    }

    @Test
    @DisplayName("CA-09 / CA-11: sin sesión, el registro del MVC redirige al login y no crea cuentas")
    void anonymousRegistrationIsGone() throws Exception {
        long before = accountRepository.count();

        mockMvc.perform(get(REGISTER))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(LOGIN));
        mockMvc.perform(registration())
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(LOGIN));

        assertEquals(before, accountRepository.count());
    }

    @Test
    @DisplayName("CA-10 / CA-11: para un ADMIN con sesión el registro del MVC no existe (404)")
    void registrationDoesNotExistForAdmins() throws Exception {
        long before = accountRepository.count();

        mockMvc.perform(get(REGISTER).with(admin())).andExpect(status().isNotFound());
        mockMvc.perform(registration().with(admin())).andExpect(status().isNotFound());

        assertEquals(before, accountRepository.count());
    }
}
