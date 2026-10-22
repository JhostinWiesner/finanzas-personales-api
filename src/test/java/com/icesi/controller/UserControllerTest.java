package com.icesi.controller;

import com.icesi.config.WebSecurityConfig;
import com.icesi.service.IAccessAccountService;
import com.icesi.service.IRoleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@Import(WebSecurityConfig.class)
@DisplayName("UserController: permisos y redirecciones")
class UserControllerTest {

    // @WebMvcTest no activa Spring Security solo: este @EnableWebSecurity aporta el HttpSecurity
    // que necesita la WebSecurityConfig real.
    @TestConfiguration
    @EnableWebSecurity
    static class SecurityTestConfig {
    }

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    // springSecurity() hace que @WithMockUser llegue al request; sin esto todo llega como anonimo.
    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @MockitoBean
    private IAccessAccountService accessAccountService;

    @MockitoBean
    private IRoleService roleService;

    @Test
    @WithMockUser(authorities = "USER_WRITE")
    @DisplayName("POST /usuarios/{id}/roles con USER_WRITE asigna el rol y redirige al detalle")
    void assignRoleWithWriteAuthorityRedirects() throws Exception {
        mockMvc.perform(post("/usuarios/1/roles").param("roleName", "ADMIN").with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/usuarios/1"));

        verify(accessAccountService).assignRole(1L, "ADMIN");
    }

    @Test
    @WithMockUser(authorities = "USER_WRITE")
    @DisplayName("POST /usuarios/{id}/roles/{roleName}/remove con USER_WRITE quita el rol y redirige al detalle")
    void removeRoleWithWriteAuthorityRedirects() throws Exception {
        mockMvc.perform(post("/usuarios/1/roles/ADMIN/remove").with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/usuarios/1"));

        verify(accessAccountService).removeRole(1L, "ADMIN");
    }

    @Test
    @WithMockUser(authorities = "USER_WRITE")
    @DisplayName("POST /usuarios/{id}/activate con USER_WRITE activa la cuenta y redirige a la lista")
    void activateWithWriteAuthorityRedirects() throws Exception {
        mockMvc.perform(post("/usuarios/1/activate").with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/usuarios"));

        verify(accessAccountService).activateAccount(1L);
    }

    @Test
    @WithMockUser(authorities = "USER_WRITE")
    @DisplayName("POST /usuarios/{id}/deactivate con USER_WRITE desactiva la cuenta y redirige a la lista")
    void deactivateWithWriteAuthorityRedirects() throws Exception {
        mockMvc.perform(post("/usuarios/1/deactivate").with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/usuarios"));

        verify(accessAccountService).deactivateAccount(1L);
    }

    @Test
    @WithMockUser(authorities = "USER_WRITE")
    @DisplayName("POST /usuarios/{id}/delete con USER_WRITE elimina la cuenta y redirige a la lista")
    void deleteWithWriteAuthorityRedirects() throws Exception {
        mockMvc.perform(post("/usuarios/1/delete").with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/usuarios"));

        verify(accessAccountService).deleteAccount(1L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"activate", "deactivate", "delete"})
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("POST de activar/desactivar/eliminar sin USER_WRITE responde 403 y no llama al servicio")
    void statusAndDeleteWithoutWriteAuthorityAreForbidden(String action) throws Exception {
        mockMvc.perform(post("/usuarios/1/" + action).with(csrf()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessAccountService);
    }

    @Test
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("POST /usuarios/{id}/roles sin USER_WRITE responde 403 y no llama al servicio")
    void assignRoleWithoutWriteAuthorityIsForbidden() throws Exception {
        mockMvc.perform(post("/usuarios/1/roles").param("roleName", "ADMIN").with(csrf()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessAccountService);
    }

    @Test
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("POST /usuarios/{id}/roles/{roleName}/remove sin USER_WRITE responde 403 y no llama al servicio")
    void removeRoleWithoutWriteAuthorityIsForbidden() throws Exception {
        mockMvc.perform(post("/usuarios/1/roles/ADMIN/remove").with(csrf()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessAccountService);
    }

    @Test
    @WithMockUser(authorities = "USER_WRITE")
    @DisplayName("GET /usuarios sin USER_READ responde 403 y no llama al servicio")
    void listWithoutReadAuthorityIsForbidden() throws Exception {
        mockMvc.perform(get("/usuarios"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessAccountService);
    }

    @Test
    @WithMockUser(authorities = "USER_WRITE")
    @DisplayName("GET /usuarios/{id} sin USER_READ responde 403 y no llama a los servicios")
    void detailWithoutReadAuthorityIsForbidden() throws Exception {
        mockMvc.perform(get("/usuarios/1"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessAccountService, roleService);
    }
}
