package com.icesi.controller.mvc;

import com.icesi.config.WebSecurityConfig;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.security.SecurityUser;
import com.icesi.service.IPermissionService;
import com.icesi.service.IRoleService;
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

@WebMvcTest(RoleController.class)
@Import(WebSecurityConfig.class)
@DisplayName("RoleController: permisos, vistas, redirecciones y mensajes flash")
class RoleControllerTest {

    private static final String BASE = "/mvc/admin/roles";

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
    private IRoleService roleService;

    @MockitoBean
    private IPermissionService permissionService;

    private Permission readPermission;
    private Permission writePermission;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        readPermission = Permission.builder().id(1L).name("USER_READ").build();
        writePermission = Permission.builder().id(2L).name("USER_WRITE").build();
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

    private Role sampleRole() {
        return Role.builder().id(5L).name("AUDITOR").permissions(Set.of(readPermission)).build();
    }

    // ---------- Acceso: autenticacion y rol ----------

    @Test
    @DisplayName("Un visitante sin sesion es enviado al login")
    void anonymousUserIsRedirectedToLogin() throws Exception {
        mockMvc.perform(get(BASE))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/mvc/auth/login"));

        verifyNoInteractions(roleService);
    }

    @Test
    @DisplayName("Un usuario con rol USER recibe 403 aunque tenga ROLES_READ")
    void nonAdminRoleIsForbidden() throws Exception {
        mockMvc.perform(get(BASE).with(loggedAs("USER", "ROLES_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(roleService);
    }

    // ---------- GET ----------

    @Test
    @DisplayName("GET lista con ROLES_READ muestra la tabla sin botones de escritura")
    void listWithReadAuthorityShowsTable() throws Exception {
        when(roleService.getAll()).thenReturn(List.of(sampleRole()));

        mockMvc.perform(get(BASE).with(admin("ROLES_READ")))
                .andExpect(status().isOk())
                .andExpect(view().name("roles/list"))
                .andExpect(model().attributeExists("roles"))
                .andExpect(content().string(containsString("AUDITOR")))
                .andExpect(content().string(containsString("Permisos")))
                .andExpect(content().string(not(containsString("Nuevo rol"))))
                .andExpect(content().string(not(containsString("Eliminar"))));
    }

    @Test
    @DisplayName("GET lista con ROLES_WRITE muestra Nuevo rol, Editar y Eliminar con confirmacion")
    void listWithWriteAuthorityShowsActions() throws Exception {
        when(roleService.getAll()).thenReturn(List.of(sampleRole()));

        mockMvc.perform(get(BASE).with(admin("ROLES_READ", "ROLES_WRITE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nuevo rol")))
                .andExpect(content().string(containsString("Editar")))
                .andExpect(content().string(containsString("confirm(")));
    }

    @Test
    @DisplayName("GET lista sin ROLES_READ responde 403")
    void listWithoutReadAuthorityIsForbidden() throws Exception {
        mockMvc.perform(get(BASE).with(admin("USER_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(roleService);
    }

    @Test
    @DisplayName("GET /new con ROLES_WRITE muestra el formulario de creacion con los permisos")
    void newFormShowsPermissions() throws Exception {
        when(permissionService.getAll()).thenReturn(List.of(readPermission, writePermission));

        mockMvc.perform(get(BASE + "/new").with(admin("ROLES_WRITE")))
                .andExpect(status().isOk())
                .andExpect(view().name("roles/form"))
                .andExpect(model().attributeExists("permissions"))
                .andExpect(model().attributeDoesNotExist("role"))
                .andExpect(content().string(containsString("Nuevo rol")))
                .andExpect(content().string(containsString("Se requiere al menos un permiso")));
    }

    @Test
    @DisplayName("GET /new sin ROLES_WRITE responde 403")
    void newFormWithoutWriteAuthorityIsForbidden() throws Exception {
        mockMvc.perform(get(BASE + "/new").with(admin("ROLES_READ")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /{id}/edit carga el rol y marca sus permisos actuales")
    void editFormMarksCurrentPermissions() throws Exception {
        when(roleService.getById(5L)).thenReturn(sampleRole());
        when(permissionService.getAll()).thenReturn(List.of(readPermission, writePermission));

        mockMvc.perform(get(BASE + "/5/edit").with(admin("ROLES_WRITE")))
                .andExpect(status().isOk())
                .andExpect(view().name("roles/form"))
                .andExpect(model().attributeExists("role", "permissions"))
                .andExpect(content().string(containsString("Editar rol")))
                .andExpect(content().string(containsString("value=\"AUDITOR\"")))
                .andExpect(content().string(containsString("checked")));
    }

    @Test
    @DisplayName("GET /{id}/permissions ofrece solo los permisos que el rol no tiene")
    void permissionsPageOffersOnlyUnassignedPermissions() throws Exception {
        when(roleService.getById(5L)).thenReturn(sampleRole());
        when(permissionService.getAll()).thenReturn(List.of(readPermission, writePermission));

        mockMvc.perform(get(BASE + "/5/permissions").with(admin("ROLES_READ", "ROLES_WRITE")))
                .andExpect(status().isOk())
                .andExpect(view().name("roles/permissions"))
                .andExpect(model().attribute("availablePermissions", List.of(writePermission)))
                .andExpect(content().string(containsString("Quitar")))
                .andExpect(content().string(containsString("Asociar permiso")));
    }

    @Test
    @DisplayName("GET /{id}/permissions avisa cuando el rol ya tiene todos los permisos")
    void permissionsPageShowsNoticeWhenNothingAvailable() throws Exception {
        when(roleService.getById(5L)).thenReturn(sampleRole());
        when(permissionService.getAll()).thenReturn(List.of(readPermission));

        mockMvc.perform(get(BASE + "/5/permissions").with(admin("ROLES_READ", "ROLES_WRITE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("El rol ya tiene todos los permisos")));
    }

    // ---------- POST con ROLES_WRITE ----------

    @Test
    @DisplayName("POST crear redirige a la lista con 'Rol creado'")
    void createRedirectsWithFlash() throws Exception {
        mockMvc.perform(post(BASE).param("name", "AUDITOR").param("permissionIds", "1", "2")
                        .with(admin("ROLES_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("successMessage", "Rol creado"));

        verify(roleService).create("AUDITOR", Set.of(1L, 2L));
    }

    @Test
    @DisplayName("POST actualizar redirige a la lista con 'Rol actualizado'")
    void updateRedirectsWithFlash() throws Exception {
        mockMvc.perform(post(BASE + "/5").param("name", "AUDITOR").param("permissionIds", "1")
                        .with(admin("ROLES_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("successMessage", "Rol actualizado"));

        verify(roleService).update(5L, "AUDITOR", Set.of(1L));
    }

    @Test
    @DisplayName("POST asociar permiso vuelve a la pagina de permisos con 'Permiso asociado'")
    void assignPermissionRedirectsWithFlash() throws Exception {
        mockMvc.perform(post(BASE + "/5/permissions").param("permissionId", "2")
                        .with(admin("ROLES_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE + "/5/permissions"))
                .andExpect(flash().attribute("successMessage", "Permiso asociado"));

        verify(roleService).assignPermission(5L, 2L);
    }

    @Test
    @DisplayName("POST quitar permiso vuelve a la pagina de permisos con 'Permiso quitado'")
    void removePermissionRedirectsWithFlash() throws Exception {
        mockMvc.perform(post(BASE + "/5/permissions/1/remove").with(admin("ROLES_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE + "/5/permissions"))
                .andExpect(flash().attribute("successMessage", "Permiso quitado"));

        verify(roleService).removePermission(5L, 1L);
    }

    @Test
    @DisplayName("POST eliminar redirige a la lista con 'Rol eliminado'")
    void deleteRedirectsWithFlash() throws Exception {
        mockMvc.perform(post(BASE + "/5/delete").with(admin("ROLES_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("successMessage", "Rol eliminado"));

        verify(roleService).delete(5L);
    }

    // ---------- POST sin autoridad o sin CSRF ----------

    @Test
    @DisplayName("POST sin ROLES_WRITE responde 403 y no llama al servicio")
    void postWithoutWriteAuthorityIsForbidden() throws Exception {
        mockMvc.perform(post(BASE + "/5/delete").with(admin("ROLES_READ")).with(csrf()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(roleService);
    }

    @Test
    @DisplayName("POST sin token CSRF muestra acceso denegado y no llama al servicio")
    void postWithoutCsrfIsForbidden() throws Exception {
        mockMvc.perform(post(BASE + "/5/delete").with(admin("ROLES_WRITE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(roleService);
    }

    // ---------- Errores del servicio ----------

    @Test
    @DisplayName("ValidationException vuelve a la pagina anterior con el mensaje en flash de error")
    void validationExceptionRedirectsWithErrorFlash() throws Exception {
        doThrow(new ValidationException("El rol del sistema ADMIN no se puede eliminar."))
                .when(roleService).delete(1L);

        mockMvc.perform(post(BASE + "/1/delete").with(admin("ROLES_WRITE")).with(csrf())
                        .header("Referer", "http://localhost" + BASE))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("errorMessage", "El rol del sistema ADMIN no se puede eliminar."));
    }
}
