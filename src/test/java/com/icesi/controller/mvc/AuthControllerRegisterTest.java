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

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
