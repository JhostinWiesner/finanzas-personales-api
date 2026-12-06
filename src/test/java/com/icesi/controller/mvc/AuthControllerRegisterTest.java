package com.icesi.controller.mvc;

import com.icesi.repository.IAccessAccountRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("MVC: POST /mvc/auth/register (sin regresiones, CA-42)")
class AuthControllerRegisterTest {

    private static final String REGISTER = "/mvc/auth/register";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IAccessAccountRepository accountRepository;

    private MockHttpServletRequestBuilder register(String email, String password, String confirmPassword) {
        return post(REGISTER).with(csrf())
                .param("email", email)
                .param("fullName", "Persona de Prueba")
                .param("password", password)
                .param("confirmPassword", confirmPassword)
                .param("currencyCode", "COP");
    }

    @Test
    @DisplayName("CA-42 / RN-18: un correo duplicado vuelve al formulario con el mensaje y el formulario conservado")
    void duplicateEmailRedirectsBackToForm() throws Exception {
        long before = accountRepository.count();

        mockMvc.perform(register("laura.perez@icesi.edu.co", "Clave12345", "Clave12345"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(REGISTER))
                .andExpect(flash().attributeExists("form"))
                .andExpect(flash().attribute("errorMessage",
                        org.hamcrest.Matchers.containsString("ya se encuentra registrado")));

        assertTrue(accountRepository.count() == before, "no debe crearse ninguna cuenta");
    }

    @Test
    @Transactional
    @DisplayName("CA-04 / RN-01: el registro del MVC acepta un correo de cualquier dominio")
    void anyDomainIsAccepted() throws Exception {
        mockMvc.perform(register("mvc.nuevo@gmail.com", "Clave12345", "Clave12345"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/mvc/auth/login"));
        assertTrue(accountRepository.existsByEmail("mvc.nuevo@gmail.com"));
    }

    @Test
    @DisplayName("CA-02 / CA-04: un correo sin formato válido vuelve al formulario con el mensaje")
    void invalidEmailRedirectsBackToForm() throws Exception {
        mockMvc.perform(register("mvc.sin.arroba", "Clave12345", "Clave12345"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(REGISTER))
                .andExpect(flash().attribute("errorMessage", "El correo no tiene un formato válido."));
    }

    @Test
    @DisplayName("CA-23 / RN-09: sin moneda vuelve al formulario con el mensaje y no crea la cuenta")
    void missingCurrencyRedirectsBackToForm() throws Exception {
        long before = accountRepository.count();

        mockMvc.perform(post(REGISTER).with(csrf())
                        .param("email", "mvc.sin.moneda@example.com").param("fullName", "Persona de Prueba")
                        .param("password", "Clave12345").param("confirmPassword", "Clave12345")
                        .param("currencyCode", ""))
                .andExpect(redirectedUrl(REGISTER))
                .andExpect(flash().attribute("errorMessage", "La moneda es obligatoria."));
        assertTrue(accountRepository.count() == before);
    }

    @Test
    @DisplayName("CA-05 / CA-23: el formulario ofrece la lista de monedas con COP preseleccionada")
    void formListsCurrencies() throws Exception {
        mockMvc.perform(get(REGISTER))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Selecciona una moneda")))
                .andExpect(content().string(containsString("<option value=\"COP\" selected=\"selected\">")))
                .andExpect(content().string(containsString("USD — Dólar estadounidense")));
    }

    @Test
    @DisplayName("CA-42: contraseñas distintas siguen volviendo al formulario con su mensaje")
    void passwordMismatchRedirectsBackToForm() throws Exception {
        mockMvc.perform(register("mvc.mismatch@u.icesi.edu.co", "Clave12345", "Otra12345"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(REGISTER))
                .andExpect(flash().attribute("errorMessage", "Las contraseñas no coinciden."));
    }

    @Test
    @Transactional
    @DisplayName("CA-42: un registro válido sigue enviando a /mvc/auth/login con el mensaje de éxito")
    void validRegistrationRedirectsToLogin() throws Exception {
        mockMvc.perform(register("mvc.nuevo@u.icesi.edu.co", "Clave12345", "Clave12345"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/mvc/auth/login"))
                .andExpect(flash().attribute("successMessage", "Cuenta creada. Ya puedes iniciar sesión."));
    }
}
