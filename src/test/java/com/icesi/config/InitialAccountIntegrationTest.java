package com.icesi.config;

import com.icesi.repository.IAccessAccountRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Arranque como en una base recién migrada: solo los catálogos, sin data.sql y con las variables ADMIN_*. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:initial-account;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
        "spring.sql.init.mode=never",
        "app.admin.email=Owner@Example.com",
        "app.admin.password=Owner12345",
        "app.admin.name=Owner"
})
@AutoConfigureMockMvc
@DisplayName("Cuenta inicial al arrancar sobre una base solo con catálogos")
class InitialAccountIntegrationTest {

    private static final String LOGIN = "{\"email\":\"owner@example.com\",\"password\":\"Owner12345\"}";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private IAccessAccountRepository accounts;
    @Autowired
    private InitialAccountInitializer initializer;

    @Test
    @DisplayName("CA-02 / CA-07: queda una única cuenta, activa y con los roles ADMIN y USER")
    void createsExactlyOneAccount() {
        assertEquals(1, accounts.count());
        assertEquals(List.of("ADMIN", "USER"), jdbc.queryForList(
                "SELECT r.name FROM roles r JOIN access_account_roles ar ON ar.role_id = r.id "
                        + "JOIN access_accounts a ON a.id = ar.access_account_id "
                        + "WHERE a.email = 'owner@example.com' AND a.status = 'A' ORDER BY r.name", String.class));
    }

    @Test
    @DisplayName("CA-07: la cuenta entra al panel MVC")
    void logsIntoThePanel() throws Exception {
        mockMvc.perform(post("/mvc/auth/login").with(csrf())
                        .param("email", "owner@example.com").param("password", "Owner12345"))
                .andExpect(redirectedUrl("/mvc"));
    }

    @Test
    @DisplayName("CA-07 / CA-37: entra a la API; sin moneda las finanzas dan 409 hasta elegirla")
    void logsIntoTheApiAndChoosesTheCurrency() throws Exception {
        String body = mockMvc.perform(post("/rest/public/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(LOGIN))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = "Bearer " + body.replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");

        mockMvc.perform(get("/rest/accounts").header("Authorization", token)).andExpect(status().isConflict());
        mockMvc.perform(put("/rest/me/settings").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"currencyCode\":\"COP\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/rest/accounts").header("Authorization", token)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("CA-39: se resuelve durante la creación de los beans, antes de abrir el puerto")
    void runsBeforeTheServerStarts() {
        assertInstanceOf(SmartInitializingSingleton.class, initializer);
    }
}
