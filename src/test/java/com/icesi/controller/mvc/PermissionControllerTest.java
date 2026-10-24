package com.icesi.controller.mvc;

import com.icesi.config.WebSecurityConfig;
import com.icesi.exception.ConflictException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.security.SecurityUser;
import com.icesi.service.IPermissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(PermissionController.class)
@Import(WebSecurityConfig.class)
@DisplayName("PermissionController: permisos, vistas, redirecciones y mensajes flash")
class PermissionControllerTest {

    private static final String BASE = "/mvc/admin/permissions";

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
    private IPermissionService permissionService;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    /** Usuario autenticado igual al del login real (SecurityUser): rol + permisos como autoridades. */
    private RequestPostProcessor loggedAs(String roleName, String... permissionNames) {
        Set<Permission> permissions = Stream.of(permissionNames)
                .map(name -> Permission.builder().id((long) name.hashCode()).name(name).build())
                .collect(Collectors.toCollection(HashSet::new));
        Role role = Role.builder().id(1L).name(roleName).permissions(permissions).build();
        AccessAccount account = AccessAccount.builder()
                .id(10L)
                .email("admin@icesi.edu.co")
                .passwordHash("hash")
                .fullName("Admin Prueba")
                .status('A')
                .roles(Set.of(role))
                .build();
        return user(new SecurityUser(account));
    }

    private RequestPostProcessor admin(String... permissionNames) {
        return loggedAs("ADMIN", permissionNames);
    }

    private Permission samplePermission() {
        return Permission.builder().id(7L).name("REPORTS_READ").description("Consultar reportes").build();
    }

    // ---------- Acceso: autenticacion y rol ----------

    @Test
    @DisplayName("Un visitante sin sesion es enviado al login")
    void anonymousUserIsRedirectedToLogin() throws Exception {
        mockMvc.perform(get(BASE))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/mvc/auth/login"));

        verifyNoInteractions(permissionService);
    }

    @Test
    @DisplayName("Un usuario con rol USER recibe 403 aunque tenga ROLES_READ")
    void nonAdminRoleIsForbidden() throws Exception {
        mockMvc.perform(get(BASE).with(loggedAs("USER", "ROLES_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(permissionService);
    }

    // ---------- GET ----------

    @Test
    @DisplayName("GET lista con ROLES_READ muestra la tabla sin botones de escritura")
    void listWithReadAuthorityShowsTable() throws Exception {
        when(permissionService.getAll()).thenReturn(List.of(samplePermission()));

        mockMvc.perform(get(BASE).with(admin("ROLES_READ")))
                .andExpect(status().isOk())
                .andExpect(view().name("permissions/list"))
                .andExpect(model().attributeExists("permissions"))
                .andExpect(content().string(containsString("REPORTS_READ")))
                .andExpect(content().string(containsString("Consultar reportes")))
                .andExpect(content().string(not(containsString("Nuevo permiso"))))
                .andExpect(content().string(not(containsString("Eliminar"))));
    }

    @Test
    @DisplayName("GET lista con PERMISSIONS_WRITE muestra Nuevo permiso, Editar y Eliminar con confirmacion")
    void listWithWriteAuthorityShowsActions() throws Exception {
        when(permissionService.getAll()).thenReturn(List.of(samplePermission()));

        mockMvc.perform(get(BASE).with(admin("ROLES_READ", "PERMISSIONS_WRITE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nuevo permiso")))
                .andExpect(content().string(containsString("Editar")))
                .andExpect(content().string(containsString("confirm(")));
    }

    @Test
    @DisplayName("GET lista sin ROLES_READ responde 403")
    void listWithoutReadAuthorityIsForbidden() throws Exception {
        mockMvc.perform(get(BASE).with(admin("PERMISSIONS_WRITE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(permissionService);
    }

    @Test
    @DisplayName("GET /new con PERMISSIONS_WRITE muestra el formulario de creacion")
    void newFormIsShown() throws Exception {
        mockMvc.perform(get(BASE + "/new").with(admin("PERMISSIONS_WRITE")))
                .andExpect(status().isOk())
                .andExpect(view().name("permissions/form"))
                .andExpect(content().string(containsString("Nuevo permiso")))
                .andExpect(content().string(containsString("<textarea")));
    }

    @Test
    @DisplayName("GET /{id}/edit carga el permiso en el formulario")
    void editFormLoadsPermission() throws Exception {
        when(permissionService.getById(7L)).thenReturn(samplePermission());

        mockMvc.perform(get(BASE + "/7/edit").with(admin("PERMISSIONS_WRITE")))
                .andExpect(status().isOk())
                .andExpect(view().name("permissions/form"))
                .andExpect(model().attributeExists("permission"))
                .andExpect(content().string(containsString("Editar permiso")))
                .andExpect(content().string(containsString("value=\"REPORTS_READ\"")));
    }

    @Test
    @DisplayName("GET /{id}/edit sin PERMISSIONS_WRITE responde 403")
    void editFormWithoutWriteAuthorityIsForbidden() throws Exception {
        mockMvc.perform(get(BASE + "/7/edit").with(admin("ROLES_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(permissionService);
    }

    // ---------- POST con PERMISSIONS_WRITE ----------

    @Test
    @DisplayName("POST crear redirige a la lista con 'Permiso creado'")
    void createRedirectsWithFlash() throws Exception {
        mockMvc.perform(post(BASE).param("name", "REPORTS_READ").param("description", "Consultar reportes")
                        .with(admin("PERMISSIONS_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("successMessage", "Permiso creado"));

        verify(permissionService).create("REPORTS_READ", "Consultar reportes");
    }

    @Test
    @DisplayName("POST actualizar redirige a la lista con 'Permiso actualizado'")
    void updateRedirectsWithFlash() throws Exception {
        mockMvc.perform(post(BASE + "/7").param("name", "REPORTS_READ").param("description", "Nueva")
                        .with(admin("PERMISSIONS_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("successMessage", "Permiso actualizado"));

        verify(permissionService).update(7L, "REPORTS_READ", "Nueva");
    }

    @Test
    @DisplayName("POST eliminar redirige a la lista con 'Permiso eliminado'")
    void deleteRedirectsWithFlash() throws Exception {
        mockMvc.perform(post(BASE + "/7/delete").with(admin("PERMISSIONS_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("successMessage", "Permiso eliminado"));

        verify(permissionService).delete(7L);
    }

    // ---------- POST sin autoridad o sin CSRF ----------

    @Test
    @DisplayName("POST sin PERMISSIONS_WRITE responde 403 y no llama al servicio")
    void postWithoutWriteAuthorityIsForbidden() throws Exception {
        mockMvc.perform(post(BASE + "/7/delete").with(admin("ROLES_READ", "ROLES_WRITE")).with(csrf()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(permissionService);
    }

    @Test
    @DisplayName("POST sin token CSRF muestra acceso denegado y no llama al servicio")
    void postWithoutCsrfIsForbidden() throws Exception {
        mockMvc.perform(post(BASE + "/7/delete").with(admin("PERMISSIONS_WRITE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(permissionService);
    }

    // ---------- Errores del servicio ----------

    @Test
    @DisplayName("ConflictException vuelve a la pagina anterior con el mensaje en flash de error")
    void conflictExceptionRedirectsWithErrorFlash() throws Exception {
        doThrow(new ConflictException("No se puede eliminar un permiso asignado a un rol."))
                .when(permissionService).delete(7L);

        mockMvc.perform(post(BASE + "/7/delete").with(admin("PERMISSIONS_WRITE")).with(csrf())
                        .header("Referer", "http://localhost" + BASE))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("errorMessage", "No se puede eliminar un permiso asignado a un rol."));
    }
}
