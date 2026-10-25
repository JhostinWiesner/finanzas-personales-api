package com.icesi.controller.mvc;

import com.icesi.config.WebSecurityConfig;
import com.icesi.dto.RegisterForm;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.service.IAccessAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(AuthController.class)
@Import(WebSecurityConfig.class)
@DisplayName("AuthController: login, registro y mensajes")
class AuthControllerTest {

    private static final String BASE = "/mvc/auth";

    // @WebMvcTest no activa Spring Security solo: este @EnableWebSecurity aporta el HttpSecurity
    // que necesita la WebSecurityConfig real.
    @TestConfiguration
    @EnableWebSecurity
    static class SecurityTestConfig {
    }

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @MockitoBean
    private IAccessAccountService accessAccountService;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private MockHttpServletRequestBuilder registerRequest(String password, String confirmPassword) {
        return post(BASE + "/register")
                .param("email", "nuevo@u.icesi.edu.co")
                .param("fullName", "Nuevo Estudiante")
                .param("password", password)
                .param("confirmPassword", confirmPassword)
                .param("academicProgram", "Ingenieria de Sistemas")
                .param("currency", "COP")
                .with(csrf());
    }

    // ---------- Login ----------

    @Test
    @DisplayName("GET login sin parametros muestra la vista sin mensajes")
    void loginPageWithoutParameters() throws Exception {
        mockMvc.perform(get(BASE + "/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/login"))
                .andExpect(model().attributeDoesNotExist("errorMessage", "infoMessage"));
    }

    @Test
    @DisplayName("GET login con error agrega errorMessage")
    void loginPageWithError() throws Exception {
        mockMvc.perform(get(BASE + "/login").param("error", "true"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("errorMessage",
                        "Correo o contraseña incorrectos, o la cuenta está inactiva."))
                .andExpect(model().attributeDoesNotExist("infoMessage"));
    }

    @Test
    @DisplayName("GET login con logout agrega infoMessage")
    void loginPageWithLogout() throws Exception {
        mockMvc.perform(get(BASE + "/login").param("logout", "true"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("infoMessage", "Has cerrado sesión correctamente."))
                .andExpect(model().attributeDoesNotExist("errorMessage"));
    }

    // ---------- Registro ----------

    @Test
    @DisplayName("GET register agrega un formulario vacio")
    void registerPageAddsForm() throws Exception {
        mockMvc.perform(get(BASE + "/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/register"))
                .andExpect(model().attributeExists("form"));
    }

    @Test
    @DisplayName("POST register exitoso redirige al login con successMessage y llama al servicio")
    void registerSuccessRedirectsToLogin() throws Exception {
        mockMvc.perform(registerRequest("Password1", "Password1"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE + "/login"))
                .andExpect(flash().attribute("successMessage", "Cuenta creada. Ya puedes iniciar sesión."));

        ArgumentCaptor<AccessAccount> captor = ArgumentCaptor.forClass(AccessAccount.class);
        verify(accessAccountService).registerStudentOrStaff(
                captor.capture(), eq("Password1"), eq("Ingenieria de Sistemas"), eq("COP"));
        assertEquals("nuevo@u.icesi.edu.co", captor.getValue().getEmail());
        assertEquals("Nuevo Estudiante", captor.getValue().getFullName());
    }

    @Test
    @DisplayName("POST register con contrasenas distintas vuelve al registro sin llamar al servicio")
    void registerWithMismatchedPasswords() throws Exception {
        mockMvc.perform(registerRequest("Password1", "Password2"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE + "/register"))
                .andExpect(flash().attribute("errorMessage", "Las contraseñas no coinciden."))
                .andExpect(flash().attributeExists("form"));

        verifyNoInteractions(accessAccountService);
    }

    @Test
    @DisplayName("ValidationException del servicio vuelve al registro con el mensaje y sin contrasenas")
    void registerWithServiceValidationError() throws Exception {
        when(accessAccountService.registerStudentOrStaff(any(), anyString(), anyString(), anyString()))
                .thenThrow(new ValidationException("El correo ya se encuentra registrado: nuevo@u.icesi.edu.co"));

        RegisterForm form = (RegisterForm) mockMvc.perform(registerRequest("Password1", "Password1"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE + "/register"))
                .andExpect(flash().attribute("errorMessage",
                        "El correo ya se encuentra registrado: nuevo@u.icesi.edu.co"))
                .andReturn().getFlashMap().get("form");

        assertEquals("nuevo@u.icesi.edu.co", form.getEmail());
        assertEquals(null, form.getPassword());
        assertEquals(null, form.getConfirmPassword());
    }
}
