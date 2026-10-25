package com.icesi.controller.mvc;

import com.icesi.config.WebSecurityConfig;
import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.security.SecurityUser;
import com.icesi.service.IAccessAccountService;
import com.icesi.service.IRoleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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

@WebMvcTest(UserController.class)
@Import(WebSecurityConfig.class)
@DisplayName("UserController: permisos, vistas, redirecciones y mensajes flash")
class UserControllerTest {

    private static final String BASE = "/mvc/admin/users";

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

    @MockitoBean
    private IRoleService roleService;

    // springSecurity() hace que el usuario de cada request llegue al filtro; sin esto todo llega como anonimo.
    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    /** Usuario autenticado igual al del login real (SecurityUser): rol + permisos como autoridades. */
    private RequestPostProcessor loggedAs(String roleName, String... permissionNames) {
        Set<Permission> permissions = Stream.of(permissionNames)
                // Permission compara por id: sin ids distintos el HashSet colapsa todos en uno.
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

    // ---------- Acceso: autenticacion y rol ----------

    @Test
    @DisplayName("Un visitante sin sesion es enviado al login")
    void anonymousUserIsRedirectedToLogin() throws Exception {
        mockMvc.perform(get(BASE))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/mvc/auth/login"));

        verifyNoInteractions(accessAccountService);
    }

    @Test
    @DisplayName("Un usuario con rol USER recibe 403 aunque tenga USER_READ (/mvc/admin exige ROLE_ADMIN)")
    void nonAdminRoleIsForbiddenEvenWithReadAuthority() throws Exception {
        mockMvc.perform(get(BASE).with(loggedAs("USER", "USER_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessAccountService);
    }

    // ---------- GET con permiso: vistas ----------

    @Test
    @DisplayName("GET /mvc/admin/users con USER_READ muestra la tabla sin botones de escritura")
    void listWithReadAuthorityShowsTableWithoutWriteButtons() throws Exception {
        when(accessAccountService.findAll(PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(sampleAccount()), PageRequest.of(0, 10), 1));

        mockMvc.perform(get(BASE).with(admin("USER_READ")))
                .andExpect(status().isOk())
                .andExpect(view().name("usuarios/list"))
                .andExpect(model().attributeExists("usuarios"))
                .andExpect(content().string(containsString("ana@icesi.edu.co")))
                .andExpect(content().string(containsString("Editar")))
                .andExpect(content().string(not(containsString("Eliminar"))));
    }

    @Test
    @DisplayName("GET /mvc/admin/users con USER_WRITE muestra Desactivar y Eliminar con confirmacion")
    void listWithWriteAuthorityShowsActionsAndConfirm() throws Exception {
        when(accessAccountService.findAll(PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(sampleAccount()), PageRequest.of(0, 10), 1));

        mockMvc.perform(get(BASE).with(admin("USER_READ", "USER_WRITE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Desactivar")))
                .andExpect(content().string(containsString("Eliminar")))
                .andExpect(content().string(containsString("confirm(")));
    }

    @Test
    @DisplayName("GET /mvc/admin/users sin cuentas muestra 'Sin usuarios'")
    void listWithoutAccountsShowsEmptyMessage() throws Exception {
        when(accessAccountService.findAll(PageRequest.of(0, 10)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        mockMvc.perform(get(BASE).with(admin("USER_READ")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sin usuarios")));
    }

    @Test
    @DisplayName("GET /mvc/admin/users/{id} con USER_WRITE muestra detalles, roles y formulario de asignacion")
    void detailWithWriteAuthorityShowsRolesAndAssignForm() throws Exception {
        when(accessAccountService.findById(1L)).thenReturn(sampleAccount());
        when(roleService.getAll()).thenReturn(List.of(
                Role.builder().id(1L).name("ADMIN").build(),
                Role.builder().id(2L).name("USER").build()));

        mockMvc.perform(get(BASE + "/1").with(admin("USER_READ", "USER_WRITE")))
                .andExpect(status().isOk())
                .andExpect(view().name("usuarios/edit"))
                .andExpect(model().attributeExists("usuario", "availableRoles"))
                .andExpect(content().string(containsString("Ana Perez")))
                .andExpect(content().string(containsString("Quitar")))
                .andExpect(content().string(containsString("Asignar rol")));
    }

    @Test
    @DisplayName("GET /mvc/admin/users/{id} con solo USER_READ no muestra Quitar ni el formulario de asignacion")
    void detailWithReadAuthorityHidesWriteForms() throws Exception {
        when(accessAccountService.findById(1L)).thenReturn(sampleAccount());
        when(roleService.getAll()).thenReturn(List.of());

        mockMvc.perform(get(BASE + "/1").with(admin("USER_READ")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("ana@icesi.edu.co")))
                .andExpect(content().string(not(containsString("Quitar"))))
                .andExpect(content().string(not(containsString("Asignar rol"))));
    }

    // ---------- GET sin USER_READ ----------

    @Test
    @DisplayName("GET /mvc/admin/users sin USER_READ responde 403 y no llama al servicio")
    void listWithoutReadAuthorityIsForbidden() throws Exception {
        mockMvc.perform(get(BASE).with(admin("USER_WRITE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessAccountService);
    }

    @Test
    @DisplayName("GET /mvc/admin/users/{id} sin USER_READ responde 403 y no llama a los servicios")
    void detailWithoutReadAuthorityIsForbidden() throws Exception {
        mockMvc.perform(get(BASE + "/1").with(admin("USER_WRITE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessAccountService, roleService);
    }

    // ---------- POST con USER_WRITE: redireccion y flash de exito ----------

    @Test
    @DisplayName("POST roles con USER_WRITE asigna el rol, redirige al detalle y avisa con flash")
    void assignRoleWithWriteAuthorityRedirects() throws Exception {
        mockMvc.perform(post(BASE + "/1/roles").param("roleName", "ADMIN").with(admin("USER_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE + "/1"))
                .andExpect(flash().attribute("successMessage", "Rol ADMIN asignado"));

        verify(accessAccountService).assignRole(1L, "ADMIN");
    }

    @Test
    @DisplayName("POST roles/{roleName}/remove con USER_WRITE quita el rol, redirige al detalle y avisa con flash")
    void removeRoleWithWriteAuthorityRedirects() throws Exception {
        mockMvc.perform(post(BASE + "/1/roles/ADMIN/remove").with(admin("USER_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE + "/1"))
                .andExpect(flash().attribute("successMessage", "Rol ADMIN quitado"));

        verify(accessAccountService).removeRole(1L, "ADMIN");
    }

    @Test
    @DisplayName("POST activate con USER_WRITE activa la cuenta, redirige a la lista y avisa con flash")
    void activateWithWriteAuthorityRedirects() throws Exception {
        mockMvc.perform(post(BASE + "/1/activate").with(admin("USER_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("successMessage", "Usuario activado"));

        verify(accessAccountService).activateAccount(1L);
    }

    @Test
    @DisplayName("POST deactivate con USER_WRITE desactiva la cuenta, redirige a la lista y avisa con flash")
    void deactivateWithWriteAuthorityRedirects() throws Exception {
        mockMvc.perform(post(BASE + "/1/deactivate").with(admin("USER_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("successMessage", "Usuario desactivado"));

        verify(accessAccountService).deactivateAccount(1L);
    }

    @Test
    @DisplayName("POST delete con USER_WRITE elimina la cuenta, redirige a la lista y avisa con flash")
    void deleteWithWriteAuthorityRedirects() throws Exception {
        mockMvc.perform(post(BASE + "/1/delete").with(admin("USER_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("successMessage", "Usuario eliminado"));

        verify(accessAccountService).deleteAccount(1L);
    }

    // ---------- POST sin USER_WRITE ----------

    @Test
    @DisplayName("POST sin token CSRF muestra la pagina de acceso denegado en vez de 405")
    void postWithoutCsrfShowsAccessDeniedPage() throws Exception {
        mockMvc.perform(post(BASE + "/1/activate").with(admin("USER_WRITE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessAccountService);
    }

    @Test
    @DisplayName("POST roles sin USER_WRITE responde 403 y no llama al servicio")
    void assignRoleWithoutWriteAuthorityIsForbidden() throws Exception {
        mockMvc.perform(post(BASE + "/1/roles").param("roleName", "ADMIN").with(admin("USER_READ")).with(csrf()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessAccountService);
    }

    @Test
    @DisplayName("POST roles/{roleName}/remove sin USER_WRITE responde 403 y no llama al servicio")
    void removeRoleWithoutWriteAuthorityIsForbidden() throws Exception {
        mockMvc.perform(post(BASE + "/1/roles/ADMIN/remove").with(admin("USER_READ")).with(csrf()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessAccountService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"activate", "deactivate", "delete"})
    @DisplayName("POST de activar/desactivar/eliminar sin USER_WRITE responde 403 y no llama al servicio")
    void statusAndDeleteWithoutWriteAuthorityAreForbidden(String action) throws Exception {
        mockMvc.perform(post(BASE + "/1/" + action).with(admin("USER_READ")).with(csrf()))
                .andExpect(status().isForbidden());

        verifyNoInteractions(accessAccountService);
    }

    // ---------- GlobalExceptionHandler: flash de error y destino ----------

    @Test
    @DisplayName("ConflictException vuelve a la pagina anterior con el mensaje en flash de error")
    void conflictExceptionRedirectsToPreviousPageWithFlash() throws Exception {
        doThrow(new ConflictException("Ya existe")).when(accessAccountService).assignRole(1L, "ADMIN");

        mockMvc.perform(post(BASE + "/1/roles").param("roleName", "ADMIN").with(admin("USER_WRITE")).with(csrf())
                        .header("Referer", "http://localhost" + BASE + "/1"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE + "/1"))
                .andExpect(flash().attribute("errorMessage", "Ya existe"))
                .andExpect(flash().attributeCount(1));
    }

    @Test
    @DisplayName("ValidationException vuelve a la pagina anterior con el mensaje en flash de error")
    void validationExceptionRedirectsToPreviousPageWithFlash() throws Exception {
        doThrow(new ValidationException("Evite usuarios sin Rol")).when(accessAccountService).removeRole(1L, "ADMIN");

        mockMvc.perform(post(BASE + "/1/roles/ADMIN/remove").with(admin("USER_WRITE")).with(csrf())
                        .header("Referer", "http://localhost" + BASE + "/1"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE + "/1"))
                .andExpect(flash().attribute("errorMessage", "Evite usuarios sin Rol"))
                .andExpect(flash().attributeCount(1));
    }

    @Test
    @DisplayName("EntityNotFoundException muestra 'Recurso no encontrado' y usa la lista si no hay Referer")
    void entityNotFoundRedirectsToDefaultPageWithFixedMessage() throws Exception {
        when(accessAccountService.findById(999L)).thenThrow(new EntityNotFoundException("Cuenta 999 no existe"));

        mockMvc.perform(get(BASE + "/999").with(admin("USER_READ")))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("errorMessage", "Recurso no encontrado"));
    }

    @Test
    @DisplayName("Un Referer de otro host se ignora y se usa la lista")
    void externalRefererFallsBackToDefaultPage() throws Exception {
        when(accessAccountService.findById(999L)).thenThrow(new EntityNotFoundException("no existe"));

        mockMvc.perform(get(BASE + "/999").with(admin("USER_READ"))
                        .header("Referer", "http://evil.com" + BASE + "/1"))
                .andExpect(redirectedUrl(BASE));
    }

    @Test
    @DisplayName("Un Referer igual a la URL que fallo se ignora para evitar un bucle")
    void sameUrlRefererFallsBackToDefaultPage() throws Exception {
        when(accessAccountService.findById(999L)).thenThrow(new EntityNotFoundException("no existe"));

        mockMvc.perform(get(BASE + "/999").with(admin("USER_READ"))
                        .header("Referer", "http://localhost" + BASE + "/999"))
                .andExpect(redirectedUrl(BASE));
    }

    @Test
    @DisplayName("Un Referer que empieza con // se ignora para evitar una redireccion externa")
    void protocolRelativeRefererFallsBackToDefaultPage() throws Exception {
        when(accessAccountService.findById(999L)).thenThrow(new EntityNotFoundException("no existe"));

        mockMvc.perform(get(BASE + "/999").with(admin("USER_READ"))
                        .header("Referer", "http://localhost//evil.com/x"))
                .andExpect(redirectedUrl(BASE));
    }

    @Test
    @DisplayName("Un Referer mal formado se ignora y se usa la lista")
    void malformedRefererFallsBackToDefaultPage() throws Exception {
        when(accessAccountService.findById(999L)).thenThrow(new EntityNotFoundException("no existe"));

        mockMvc.perform(get(BASE + "/999").with(admin("USER_READ"))
                        .header("Referer", "http://localhost" + BASE + "/ 1"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE));
    }

    // ---------- Auto-proteccion del usuario logueado (id 10) ----------

    @Test
    @DisplayName("Desactivarse a si mismo no llama al servicio y avisa con flash de error")
    void deactivateSelfIsRejected() throws Exception {
        mockMvc.perform(post(BASE + "/10/deactivate").with(admin("USER_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("errorMessage", "No puedes desactivarte a ti mismo."));

        verifyNoInteractions(accessAccountService);
    }

    @Test
    @DisplayName("Eliminarse a si mismo no llama al servicio y avisa con flash de error")
    void deleteSelfIsRejected() throws Exception {
        mockMvc.perform(post(BASE + "/10/delete").with(admin("USER_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("errorMessage", "No puedes eliminarte a ti mismo."));

        verifyNoInteractions(accessAccountService);
    }

    @Test
    @DisplayName("Quitarse el rol ADMIN a si mismo no llama al servicio y avisa con flash de error")
    void removeOwnAdminRoleIsRejected() throws Exception {
        mockMvc.perform(post(BASE + "/10/roles/ADMIN/remove").with(admin("USER_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE + "/10"))
                .andExpect(flash().attribute("errorMessage", "No puedes quitarte el rol ADMIN a ti mismo."));

        verifyNoInteractions(accessAccountService);
    }

    @Test
    @DisplayName("Quitarse un rol distinto de ADMIN si llama al servicio")
    void removeOwnNonAdminRoleIsAllowed() throws Exception {
        mockMvc.perform(post(BASE + "/10/roles/USER/remove").with(admin("USER_WRITE")).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE + "/10"))
                .andExpect(flash().attribute("successMessage", "Rol USER quitado"));

        verify(accessAccountService).removeRole(10L, "USER");
    }

    // ---------- Roles disponibles en el detalle ----------

    @Test
    @DisplayName("El detalle solo ofrece los roles que el usuario aun no tiene")
    void detailOffersOnlyUnassignedRoles() throws Exception {
        Role userRole = Role.builder().id(2L).name("USER").build();
        when(accessAccountService.findById(1L)).thenReturn(sampleAccount());
        when(roleService.getAll()).thenReturn(List.of(Role.builder().id(1L).name("ADMIN").build(), userRole));

        mockMvc.perform(get(BASE + "/1").with(admin("USER_READ", "USER_WRITE")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("availableRoles", List.of(userRole)))
                .andExpect(content().string(not(containsString("El usuario ya tiene todos los roles"))));
    }

    @Test
    @DisplayName("Si el usuario ya tiene todos los roles se muestra un aviso en lugar del formulario")
    void detailWithAllRolesAssignedShowsNotice() throws Exception {
        when(accessAccountService.findById(1L)).thenReturn(sampleAccount());
        when(roleService.getAll()).thenReturn(List.of(Role.builder().id(1L).name("ADMIN").build()));

        mockMvc.perform(get(BASE + "/1").with(admin("USER_READ", "USER_WRITE")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("availableRoles", List.of()))
                .andExpect(content().string(containsString("El usuario ya tiene todos los roles")))
                .andExpect(content().string(not(containsString("name=\"roleName\""))));
    }

    // ---------- Errores de integridad ----------

    @Test
    @DisplayName("DataIntegrityViolationException al eliminar vuelve a la lista con el mensaje en flash de error")
    void dataIntegrityViolationOnDeleteRedirectsWithFlash() throws Exception {
        doThrow(new DataIntegrityViolationException("FK")).when(accessAccountService).deleteAccount(1L);

        mockMvc.perform(post(BASE + "/1/delete").with(admin("USER_WRITE")).with(csrf())
                        .header("Referer", "http://localhost" + BASE))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(BASE))
                .andExpect(flash().attribute("errorMessage",
                        "No se puede completar la operación porque el registro tiene información asociada."));
    }
}
