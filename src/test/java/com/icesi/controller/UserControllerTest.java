package com.icesi.controller;

import com.icesi.config.WebSecurityConfig;
import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Role;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import java.util.List;
import java.util.Set;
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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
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

    private AccessAccount sampleAccount() {
        Role role = Role.builder().id(1L).name("ADMIN").build();
        return AccessAccount.builder()
                .id(1L)
                .email("ana@icesi.edu.co")
                .fullName("Ana Perez")
                .status('A')
                .roles(Set.of(role))
                .build();
    }

    @Test
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("GET /usuarios con USER_READ muestra la tabla sin botones de escritura")
    void listWithReadAuthorityShowsTableWithoutWriteButtons() throws Exception {
        when(accessAccountService.findAll(PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(sampleAccount()), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/usuarios"))
                .andExpect(status().isOk())
                .andExpect(view().name("usuarios/list"))
                .andExpect(model().attributeExists("usuarios"))
                .andExpect(content().string(containsString("ana@icesi.edu.co")))
                .andExpect(content().string(containsString("Editar")))
                .andExpect(content().string(not(containsString("Eliminar"))));
    }

    @Test
    @WithMockUser(authorities = {"USER_READ", "USER_WRITE"})
    @DisplayName("GET /usuarios con USER_WRITE muestra Desactivar y Eliminar con confirmacion")
    void listWithWriteAuthorityShowsActionsAndConfirm() throws Exception {
        when(accessAccountService.findAll(PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(sampleAccount()), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/usuarios"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Desactivar")))
                .andExpect(content().string(containsString("Eliminar")))
                .andExpect(content().string(containsString("confirm(")));
    }

    @Test
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("GET /usuarios sin cuentas muestra 'Sin usuarios'")
    void listWithoutAccountsShowsEmptyMessage() throws Exception {
        when(accessAccountService.findAll(PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        mockMvc.perform(get("/usuarios"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sin usuarios")));
    }

    @Test
    @WithMockUser(authorities = {"USER_READ", "USER_WRITE"})
    @DisplayName("GET /usuarios/{id} con USER_WRITE muestra detalles, roles y formulario de asignacion")
    void detailWithWriteAuthorityShowsRolesAndAssignForm() throws Exception {
        when(accessAccountService.findById(1L)).thenReturn(sampleAccount());
        when(roleService.getAll()).thenReturn(List.of(Role.builder().id(1L).name("ADMIN").build()));

        mockMvc.perform(get("/usuarios/1"))
                .andExpect(status().isOk())
                .andExpect(view().name("usuarios/edit"))
                .andExpect(model().attributeExists("usuario", "roles"))
                .andExpect(content().string(containsString("Ana Perez")))
                .andExpect(content().string(containsString("Quitar")))
                .andExpect(content().string(containsString("Asignar rol")));
    }

    @Test
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("GET /usuarios/{id} con solo USER_READ no muestra Quitar ni el formulario de asignacion")
    void detailWithReadAuthorityHidesWriteForms() throws Exception {
        when(accessAccountService.findById(1L)).thenReturn(sampleAccount());
        when(roleService.getAll()).thenReturn(List.of());

        mockMvc.perform(get("/usuarios/1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ana@icesi.edu.co")))
                .andExpect(content().string(not(containsString("Quitar"))))
                .andExpect(content().string(not(containsString("Asignar rol"))));
    }

    @Test
    @WithMockUser(authorities = "USER_WRITE")
    @DisplayName("ConflictException vuelve a la pagina anterior con el mensaje en flash")
    void conflictExceptionRedirectsToPreviousPageWithFlash() throws Exception {
        doThrow(new ConflictException("Ya existe")).when(accessAccountService).assignRole(1L, "ADMIN");

        mockMvc.perform(post("/usuarios/1/roles").param("roleName", "ADMIN").with(csrf())
                        .header("Referer", "http://localhost/usuarios/1"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/usuarios/1"))
                .andExpect(flash().attribute("error", "Ya existe"));
    }

    @Test
    @WithMockUser(authorities = "USER_WRITE")
    @DisplayName("ValidationException vuelve a la pagina anterior con el mensaje en flash")
    void validationExceptionRedirectsToPreviousPageWithFlash() throws Exception {
        doThrow(new ValidationException("Evite usuarios sin Rol")).when(accessAccountService).removeRole(1L, "ADMIN");

        mockMvc.perform(post("/usuarios/1/roles/ADMIN/remove").with(csrf())
                        .header("Referer", "http://localhost/usuarios/1"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/usuarios/1"))
                .andExpect(flash().attribute("error", "Evite usuarios sin Rol"));
    }

    @Test
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("EntityNotFoundException muestra 'Recurso no encontrado' y usa /usuarios si no hay Referer")
    void entityNotFoundRedirectsToDefaultPageWithFixedMessage() throws Exception {
        when(accessAccountService.findById(999L)).thenThrow(new EntityNotFoundException("Cuenta 999 no existe"));

        mockMvc.perform(get("/usuarios/999"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/usuarios"))
                .andExpect(flash().attribute("error", "Recurso no encontrado"));
    }

    @Test
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("Un Referer de otro host se ignora y se usa /usuarios")
    void externalRefererFallsBackToDefaultPage() throws Exception {
        when(accessAccountService.findById(999L)).thenThrow(new EntityNotFoundException("no existe"));

        mockMvc.perform(get("/usuarios/999").header("Referer", "http://evil.com/usuarios/1"))
                .andExpect(redirectedUrl("/usuarios"));
    }

    @Test
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("Un Referer igual a la URL que fallo se ignora para evitar un bucle")
    void sameUrlRefererFallsBackToDefaultPage() throws Exception {
        when(accessAccountService.findById(999L)).thenThrow(new EntityNotFoundException("no existe"));

        mockMvc.perform(get("/usuarios/999").header("Referer", "http://localhost/usuarios/999"))
                .andExpect(redirectedUrl("/usuarios"));
    }

    @Test
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("Un Referer que empieza con // se ignora para evitar una redireccion externa")
    void protocolRelativeRefererFallsBackToDefaultPage() throws Exception {
        when(accessAccountService.findById(999L)).thenThrow(new EntityNotFoundException("no existe"));

        mockMvc.perform(get("/usuarios/999").header("Referer", "http://localhost//evil.com/x"))
                .andExpect(redirectedUrl("/usuarios"));
    }

    @Test
    @WithMockUser(authorities = "USER_READ")
    @DisplayName("Un Referer mal formado se ignora y se usa /usuarios")
    void malformedRefererFallsBackToDefaultPage() throws Exception {
        when(accessAccountService.findById(999L)).thenThrow(new EntityNotFoundException("no existe"));

        mockMvc.perform(get("/usuarios/999").header("Referer", "http://localhost/usuarios/ 1"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/usuarios"));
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
