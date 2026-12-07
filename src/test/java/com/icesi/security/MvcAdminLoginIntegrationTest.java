package com.icesi.security;

import com.icesi.service.IAccessAccountService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Login del panel MVC: solo para administradores")
class MvcAdminLoginIntegrationTest {

    private static final String LOGIN = "/mvc/auth/login";
    private static final String NOT_ADMIN = LOGIN + "?notAdmin=true";
    private static final String BAD_CREDENTIALS = LOGIN + "?error=true";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IAccessAccountService accountService;

    private ResultActions login(String email, String password, MockHttpSession session) throws Exception {
        return mockMvc.perform(post(LOGIN).session(session).with(csrf())
                .param("email", email)
                .param("password", password));
    }

    @Test
    @DisplayName("CA-01: un ADMIN entra a /mvc y su sesión abre el panel")
    void adminSignsIn() throws Exception {
        MockHttpSession session = new MockHttpSession();

        login("admin@example.com", "password123", session).andExpect(redirectedUrl("/mvc"));

        mockMvc.perform(get("/mvc").session(session)).andExpect(status().isOk());
        mockMvc.perform(get("/mvc/admin/users").session(session)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("CA-02: una cuenta con ADMIN y USER entra al panel")
    void adminWhoIsAlsoUserSignsIn() throws Exception {
        accountService.assignRole(accountService.findByEmail("admin@example.com").getId(), "USER");

        login("admin@example.com", "password123", new MockHttpSession()).andExpect(redirectedUrl("/mvc"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"laura.perez@example.com", "sin.permisos@example.com"})
    @DisplayName("CA-03 / CA-04 / RN-02: sin rol ADMIN se rechaza y no queda sesión autenticada")
    void nonAdminIsRejectedWithoutSession(String email) throws Exception {
        MockHttpSession session = new MockHttpSession();

        login(email, "password123", session)
                .andExpect(redirectedUrl(NOT_ADMIN))
                .andExpect(unauthenticated());

        mockMvc.perform(get("/mvc").session(session)).andExpect(redirectedUrl(LOGIN));
        mockMvc.perform(get("/mvc/admin/users").session(session)).andExpect(redirectedUrl(LOGIN));
    }

    @ParameterizedTest(name = "{0} / {1}")
    @CsvSource({
            "laura.perez@example.com, incorrecta",
            "admin@example.com, incorrecta",
            "nadie@example.com, password123",
            "camilo.inactivo@example.com, password123"
    })
    @DisplayName("CA-05: credenciales erróneas o cuenta inactiva muestran el mensaje genérico")
    void badCredentialsAndInactiveAccountsGetTheGenericError(String email, String password) throws Exception {
        login(email, password, new MockHttpSession())
                .andExpect(redirectedUrl(BAD_CREDENTIALS))
                .andExpect(unauthenticated());
    }

    @Test
    @DisplayName("CA-05: un ADMIN inactivo recibe el mensaje genérico")
    void inactiveAdminGetsTheGenericError() throws Exception {
        accountService.deactivateAccount(accountService.findByEmail("admin@example.com").getId());

        login("admin@example.com", "password123", new MockHttpSession()).andExpect(redirectedUrl(BAD_CREDENTIALS));
    }

    @Test
    @DisplayName("CA-07 / RN-04: la cuenta rechazada por el panel sigue obteniendo su token en la API")
    void apiLoginIsUnaffected() throws Exception {
        mockMvc.perform(post("/rest/public/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"laura.perez@example.com\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }
}
