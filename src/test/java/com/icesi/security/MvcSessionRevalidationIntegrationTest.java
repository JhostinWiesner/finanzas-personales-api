package com.icesi.security;

import com.icesi.model.AccessAccount;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.service.IAccessAccountService;
import com.icesi.service.IRoleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sesiones abiertas por el login real y cambios posteriores en la cuenta. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Panel MVC: la cuenta se revisa en cada petición")
class MvcSessionRevalidationIntegrationTest {

    private static final String LOGIN = "/mvc/auth/login";
    private static final String EXPIRED = LOGIN + "?expired=true";
    private static final String USERS = "/mvc/admin/users";
    private static final String EMAIL = "otro.admin@example.com";
    private static final String PASSWORD = "Clave12345";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private IAccessAccountService accountService;
    @Autowired
    private IRoleService roleService;

    private Long accountId;

    @BeforeEach
    void setUp() {
        AccessAccount account = AccessAccount.builder().email(EMAIL).fullName("Otro Admin").build();
        accountId = accountService.createAdminAccount(account, PASSWORD).getId();
    }

    private MockHttpSession signIn() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mockMvc.perform(post(LOGIN).session(session).with(csrf())
                        .param("email", EMAIL).param("password", PASSWORD))
                .andExpect(redirectedUrl("/mvc"));
        return session;
    }

    private void assertOpen(MockHttpSession session) throws Exception {
        mockMvc.perform(get(USERS).session(session)).andExpect(status().isOk());
    }

    private void assertClosed(MockHttpSession session) throws Exception {
        mockMvc.perform(get(USERS).session(session)).andExpect(redirectedUrl(EXPIRED));
        assertTrue(session.isInvalid(), "la sesión debe quedar invalidada");
    }

    private Role adminRole() {
        return roleService.getByName("ADMIN");
    }

    private Permission permissionOfAdmin(String name) {
        return adminRole().getPermissions().stream()
                .filter(permission -> name.equals(permission.getName()))
                .findFirst().orElseThrow();
    }

    @Test
    @DisplayName("RN-06: una cuenta sin cambios conserva la sesión entre peticiones")
    void untouchedAccountKeepsItsSession() throws Exception {
        MockHttpSession session = signIn();

        assertOpen(session);
        mockMvc.perform(get("/mvc").session(session)).andExpect(status().isOk());
        assertOpen(session);
    }

    @Test
    @DisplayName("CA-23 / RN-07: desactivar la cuenta cierra su sesión abierta")
    void deactivationClosesTheSession() throws Exception {
        MockHttpSession session = signIn();

        accountService.deactivateAccount(accountId);

        assertClosed(session);
    }

    @Test
    @DisplayName("CA-23 / RN-07: eliminar la cuenta cierra su sesión abierta")
    void deletionClosesTheSession() throws Exception {
        MockHttpSession session = signIn();

        accountService.deleteAccount(accountId);

        assertClosed(session);
    }

    @Test
    @DisplayName("CA-06 / CA-23: quitar el rol ADMIN cierra la sesión abierta")
    void losingTheAdminRoleClosesTheSession() throws Exception {
        MockHttpSession session = signIn();

        accountService.assignRole(accountId, "USER");
        accountService.removeRole(accountId, "ADMIN");

        assertClosed(session);
    }

    @Test
    @DisplayName("CA-23: la acción pedida con una sesión que ya no vale no se ejecuta")
    void revokedSessionCannotChangeData() throws Exception {
        MockHttpSession session = signIn();
        Long lauraId = accountService.findByEmail("laura.perez@example.com").getId();

        accountService.deactivateAccount(accountId);

        mockMvc.perform(post(USERS + "/" + lauraId + "/deactivate").session(session).with(csrf()))
                .andExpect(redirectedUrl(EXPIRED));
        assertEquals('A', accountService.findById(lauraId).getStatus());
    }

    @Test
    @DisplayName("CA-24: que otro administrador restablezca la contraseña cierra la sesión")
    void passwordResetClosesTheSession() throws Exception {
        MockHttpSession session = signIn();

        accountService.resetPassword(accountId, "Nueva12345");

        assertClosed(session);
    }

    @Test
    @DisplayName("CA-24: cambiar la propia contraseña cierra la sesión del panel")
    void ownPasswordChangeClosesTheSession() throws Exception {
        MockHttpSession session = signIn();

        accountService.changePassword(accountId, PASSWORD, "Nueva12345");

        assertClosed(session);
    }

    @Test
    @DisplayName("CA-25: tras el cierre, una ruta protegida redirige al login")
    void closedSessionStaysClosed() throws Exception {
        MockHttpSession session = signIn();
        accountService.deactivateAccount(accountId);
        assertClosed(session);

        // El navegador ya no tiene sesión: la siguiente petición llega sin ella.
        mockMvc.perform(get(USERS)).andExpect(redirectedUrl(LOGIN));
    }

    @Test
    @DisplayName("CA-26: un permiso quitado rige desde la siguiente petición sin cerrar la sesión")
    void removedPermissionAppliesAtOnce() throws Exception {
        MockHttpSession session = signIn();
        Long lauraId = accountService.findByEmail("laura.perez@example.com").getId();

        roleService.removePermission(adminRole().getId(), permissionOfAdmin("USER_WRITE").getId());

        mockMvc.perform(post(USERS + "/" + lauraId + "/deactivate").session(session).with(csrf()))
                .andExpect(status().isForbidden());
        assertEquals('A', accountService.findById(lauraId).getStatus());
        assertOpen(session);
    }

    @Test
    @DisplayName("CA-26: un permiso agregado rige sin volver a iniciar sesión")
    void addedPermissionAppliesAtOnce() throws Exception {
        Long userWriteId = permissionOfAdmin("USER_WRITE").getId();
        roleService.removePermission(adminRole().getId(), userWriteId);
        MockHttpSession session = signIn();
        mockMvc.perform(get(USERS + "/new").session(session)).andExpect(status().isForbidden());

        roleService.assignPermission(adminRole().getId(), userWriteId);

        mockMvc.perform(get(USERS + "/new").session(session)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("CA-27: cambiar el nombre, el correo o la foto no cierra la sesión")
    void profileChangesKeepTheSession() throws Exception {
        MockHttpSession session = signIn();

        accountService.updateAccount(accountId, AccessAccount.builder()
                .fullName("Nombre Nuevo").email("correo.nuevo@example.com")
                .photo("https://example.com/avatars/nueva.png").build());

        assertOpen(session);
    }
}
