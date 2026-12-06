package com.icesi.controller.mvc;

import com.icesi.dto.UserListFilter;
import com.icesi.model.AccessAccount;
import com.icesi.model.Role;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IAcademicProgramRepository;
import com.icesi.repository.IRoleRepository;
import com.icesi.security.TestSecurityUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Pantallas MVC de administración de cuentas ({@code /mvc/admin/users}) con los usuarios semilla de {@code dev}. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("MVC: administración de cuentas en /mvc/admin/users")
class UserControllerTest {

    private static final String USERS = "/mvc/admin/users";
    private static final Long ADMIN_ID = 1L;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private IAccessAccountRepository accountRepository;
    @Autowired
    private IRoleRepository roleRepository;
    @Autowired
    private IAcademicProgramRepository academicProgramRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private Role userRole;

    private final RequestPostProcessor admin =
            TestSecurityUsers.asUser(ADMIN_ID, "ADMIN", "USER_READ", "USER_WRITE");

    @BeforeEach
    void setUp() {
        userRole = roleRepository.findByName("USER").orElseThrow();
    }

    private AccessAccount save(String email, String fullName, char status) {
        return accountRepository.save(AccessAccount.builder()
                .email(email).passwordHash("hash").fullName(fullName).status(status)
                .registrationDate(LocalDate.of(2026, 1, 1)).roles(new HashSet<>(Set.of(userRole))).build());
    }

    @SuppressWarnings("unchecked")
    private Page<AccessAccount> pageOf(MvcResult result) {
        return (Page<AccessAccount>) result.getModelAndView().getModel().get("usuarios");
    }

    private UserListFilter filterOf(MvcResult result) {
        return (UserListFilter) result.getModelAndView().getModel().get("filter");
    }

    private List<String> emails(Page<AccessAccount> page) {
        return page.getContent().stream().map(AccessAccount::getEmail).toList();
    }

    // ---------- HU-02: listado con búsqueda y filtros ----------

    @Test
    @DisplayName("CA-11: sin filtros muestra todas las cuentas y el filtro vacío")
    void listWithoutFilters() throws Exception {
        MvcResult result = mockMvc.perform(get(USERS).with(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("usuarios/list"))
                .andExpect(model().attributeExists("usuarios", "roles", "filter"))
                .andReturn();

        assertTrue(emails(pageOf(result)).containsAll(List.of(
                "admin.sistema@icesi.edu.co", "laura.perez@icesi.edu.co", "camilo.inactivo@icesi.edu.co")));
        UserListFilter filter = filterOf(result);
        assertEquals(0, filter.getPage());
        assertTrue(filter.getQ() == null || filter.getQ().isEmpty());
    }

    @Test
    @DisplayName("CA-08 / CA-09: texto, rol y estado combinados muestran la intersección y conservan el filtro")
    void listWithCombinedFilters() throws Exception {
        save("comb.activo@icesi.edu.co", "Combinada Activa", 'A');
        save("comb.inactivo@icesi.edu.co", "Combinada Inactiva", 'I');

        MvcResult result = mockMvc.perform(get(USERS).with(admin)
                        .param("q", "COMBINADA").param("roleName", "USER").param("status", "I"))
                .andExpect(status().isOk())
                .andReturn();

        assertEquals(List.of("comb.inactivo@icesi.edu.co"), emails(pageOf(result)));
        UserListFilter filter = filterOf(result);
        assertEquals("COMBINADA", filter.getQ());
        assertEquals("USER", filter.getRoleName());
        assertEquals("I", filter.getStatus());
    }

    @Test
    @DisplayName("CA-08: el texto busca también en el correo")
    void listSearchesByEmail() throws Exception {
        MvcResult result = mockMvc.perform(get(USERS).with(admin).param("q", "mateo.rios@"))
                .andExpect(status().isOk())
                .andReturn();

        assertEquals(List.of("mateo.rios@icesi.edu.co"), emails(pageOf(result)));
    }

    @Test
    @DisplayName("CA-34: filtros inválidos y página negativa se descartan sin error")
    void listIgnoresInvalidFilters() throws Exception {
        long total = accountRepository.count();

        MvcResult result = mockMvc.perform(get(USERS).with(admin)
                        .param("status", "X").param("roleName", "NOEXISTE").param("page", "-3"))
                .andExpect(status().isOk())
                .andExpect(view().name("usuarios/list"))
                .andReturn();

        assertEquals(total, pageOf(result).getTotalElements());
        assertEquals(0, pageOf(result).getNumber());
    }

    @Test
    @DisplayName("CA-10: una página fuera de rango muestra la última y los enlaces conservan los filtros")
    void listOutOfRangePageShowsLastAndKeepsFilters() throws Exception {
        for (int i = 1; i <= 12; i++) {
            save(String.format("pag.%02d@icesi.edu.co", i), String.format("Paginada %02d", i), 'A');
        }

        MvcResult last = mockMvc.perform(get(USERS).with(admin).param("q", "paginada").param("page", "99"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Página 2 de 2")))
                .andExpect(content().string(containsString("page=0&amp;q=paginada")))
                .andReturn();
        assertEquals(1, pageOf(last).getNumber());
        assertEquals(2, pageOf(last).getContent().size());
        assertEquals(1, filterOf(last).getPage());

        mockMvc.perform(get(USERS).with(admin).param("q", "paginada").param("roleName", "USER").param("status", "A"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Página 1 de 2")))
                .andExpect(content().string(containsString("page=1&amp;q=paginada&amp;roleName=USER&amp;status=A")));
    }

    @Test
    @DisplayName("CA-12: sin coincidencias muestra el listado vacío y deja visible el filtro")
    void listWithoutMatchesKeepsFilterVisible() throws Exception {
        mockMvc.perform(get(USERS).with(admin).param("q", "zzzz-no-existe"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sin usuarios que coincidan")))
                .andExpect(content().string(containsString("value=\"zzzz-no-existe\"")));
    }

    @Test
    @DisplayName("CA-14 / RN-01: sin USER_READ el listado responde acceso denegado")
    void listRequiresUserRead() throws Exception {
        mockMvc.perform(get(USERS).with(TestSecurityUsers.asUser(ADMIN_ID, "ADMIN", "USER_WRITE")))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/mvc/auth/access-denied"));
    }

    @Test
    @DisplayName("CA-06 / RN-01: una cuenta con rol USER no entra a /mvc/admin/users")
    void listRejectsPlainUsers() throws Exception {
        mockMvc.perform(get(USERS).with(TestSecurityUsers.asUser(2L, "USER", "FINANCE_READ")))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/mvc/auth/access-denied"));
    }

    // ---------- HU-05 / HU-06: activar, desactivar, eliminar y autoprotecciones ----------

    private static final String FILTERED_LIST = USERS + "?q=ana&roleName=USER&status=A&page=2";

    private Long idOf(String email) {
        return accountRepository.findByEmail(email).orElseThrow().getId();
    }

    private MockHttpServletRequestBuilder withFilter(MockHttpServletRequestBuilder request) {
        return request.with(admin).with(csrf())
                .param("q", "ana").param("roleName", "USER").param("status", "A").param("page", "2");
    }

    @Test
    @DisplayName("CA-28 / RN-09: un admin no puede desactivarse a sí mismo y vuelve al listado con sus filtros")
    void adminCannotDeactivateSelf() throws Exception {
        mockMvc.perform(withFilter(post(USERS + "/" + ADMIN_ID + "/deactivate")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(FILTERED_LIST))
                .andExpect(flash().attribute("errorMessage", "No puedes desactivarte a ti mismo."));

        assertEquals('A', accountRepository.findById(ADMIN_ID).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("CA-28 / RN-09: un admin no puede eliminarse a sí mismo")
    void adminCannotDeleteSelf() throws Exception {
        mockMvc.perform(withFilter(post(USERS + "/" + ADMIN_ID + "/delete")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(FILTERED_LIST))
                .andExpect(flash().attribute("errorMessage", "No puedes eliminarte a ti mismo."));

        assertTrue(accountRepository.existsById(ADMIN_ID));
    }

    @Test
    @DisplayName("CA-28 / RN-09: un admin no puede quitarse el rol ADMIN a sí mismo")
    void adminCannotRemoveOwnAdminRole() throws Exception {
        mockMvc.perform(post(USERS + "/" + ADMIN_ID + "/roles/ADMIN/remove").with(admin).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(USERS + "/" + ADMIN_ID))
                .andExpect(flash().attribute("errorMessage", "No puedes quitarte el rol ADMIN a ti mismo."));

        assertTrue(accountRepository.findById(ADMIN_ID).orElseThrow().getRoles().stream()
                .anyMatch(role -> "ADMIN".equals(role.getName())));
    }

    @Test
    @DisplayName("CA-29 / CA-13: desactivar a otra cuenta la desactiva y vuelve al listado con los filtros")
    void deactivateOtherAccountKeepsFilters() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");

        mockMvc.perform(withFilter(post(USERS + "/" + id + "/deactivate")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(FILTERED_LIST))
                .andExpect(flash().attribute("successMessage", "Usuario desactivado"));

        assertEquals('I', accountRepository.findById(id).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("CA-13: activar una cuenta la activa y vuelve al listado con los filtros")
    void activateKeepsFilters() throws Exception {
        Long id = idOf("camilo.inactivo@icesi.edu.co");

        mockMvc.perform(withFilter(post(USERS + "/" + id + "/activate")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(FILTERED_LIST))
                .andExpect(flash().attribute("successMessage", "Usuario activado"));

        assertEquals('A', accountRepository.findById(id).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("CA-29 / CA-13: eliminar a otra cuenta la elimina y vuelve al listado con los filtros")
    void deleteOtherAccountKeepsFilters() throws Exception {
        Long id = save("borrar.me@icesi.edu.co", "Borrar Me", 'A').getId();

        mockMvc.perform(withFilter(post(USERS + "/" + id + "/delete")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(FILTERED_LIST))
                .andExpect(flash().attribute("successMessage", "Usuario eliminado"));

        assertFalse(accountRepository.existsById(id));
    }

    @Test
    @DisplayName("CA-13: sin filtros ni página el redirect va al listado sin query string")
    void redirectWithoutFiltersHasNoQuery() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");

        mockMvc.perform(post(USERS + "/" + id + "/deactivate").with(admin).with(csrf())
                        .param("q", "").param("roleName", "").param("status", "").param("page", "0"))
                .andExpect(redirectedUrl(USERS));
    }

    @Test
    @DisplayName("RN-01: sin USER_WRITE no se puede desactivar ni eliminar y nada cambia")
    void writeActionsRequireUserWrite() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");
        RequestPostProcessor readOnly = TestSecurityUsers.asUser(ADMIN_ID, "ADMIN", "USER_READ");

        mockMvc.perform(post(USERS + "/" + id + "/deactivate").with(readOnly).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(USERS + "/" + id + "/delete").with(readOnly).with(csrf()))
                .andExpect(status().isForbidden());

        assertEquals('A', accountRepository.findById(id).orElseThrow().getStatus());
        assertTrue(accountRepository.existsById(id));
    }

    @Test
    @DisplayName("RN-10: un POST sin token CSRF es rechazado y nada cambia")
    void postWithoutCsrfIsRejected() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");

        mockMvc.perform(post(USERS + "/" + id + "/deactivate").with(admin))
                .andExpect(status().isForbidden());

        assertEquals('A', accountRepository.findById(id).orElseThrow().getStatus());
    }

    // ---------- HU-01: crear cuenta ----------

    private static final String NEW_FORM = USERS + "/new";

    private MockHttpServletRequestBuilder createRequest(String email, String fullName, String password,
                                                        String confirmPassword, String roleName) {
        return post(USERS).with(admin).with(csrf())
                .header("Referer", "http://localhost" + NEW_FORM)
                .param("email", email).param("fullName", fullName)
                .param("password", password).param("confirmPassword", confirmPassword)
                .param("roleName", roleName);
    }

    private void assertCreateRejected(MockHttpServletRequestBuilder request, String messagePart) throws Exception {
        long before = accountRepository.count();

        mockMvc.perform(request)
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(NEW_FORM))
                .andExpect(flash().attribute("errorMessage", containsString(messagePart)));

        assertEquals(before, accountRepository.count(), "no debe crearse ninguna cuenta");
    }

    @Test
    @DisplayName("CA-01: el formulario de creación trae el formulario, los programas y las monedas")
    void createFormShowsFields() throws Exception {
        mockMvc.perform(get(NEW_FORM).with(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("usuarios/create"))
                .andExpect(model().attributeExists("form", "academicPrograms", "currencies"))
                .andExpect(content().string(containsString("name=\"confirmPassword\"")))
                .andExpect(content().string(containsString("<option value=\"ADMIN\"")))
                .andExpect(content().string(containsString("<option value=\"USER\"")));
    }

    @Test
    @DisplayName("CA-02 / RN-03: crear con rol USER deja una cuenta activa con su programa y su moneda")
    void createUserAccount() throws Exception {
        Long programId = academicProgramRepository.findAll().get(0).getId();

        mockMvc.perform(createRequest("nueva.usuaria@u.icesi.edu.co", "  Nueva Usuaria ", "Clave12345", "Clave12345", "USER")
                        .param("academicProgramId", programId.toString()).param("currencyCode", "USD"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(USERS))
                .andExpect(flash().attribute("successMessage", "Cuenta creada: nueva.usuaria@u.icesi.edu.co"));

        AccessAccount created = accountRepository.findByEmail("nueva.usuaria@u.icesi.edu.co").orElseThrow();
        assertEquals('A', created.getStatus());
        assertEquals("Nueva Usuaria", created.getFullName());
        assertEquals(Set.of("USER"), created.getRoles().stream().map(Role::getName).collect(Collectors.toSet()));
        assertEquals(programId, created.getUserSettings().getAcademicProgram().getId());
        assertEquals("USD", created.getUserSettings().getCurrency().getCode());
    }

    @Test
    @DisplayName("CA-02: sin moneda ni programa se usa la moneda por defecto")
    void createUserAccountWithDefaults() throws Exception {
        mockMvc.perform(createRequest("defecto.usuaria@icesi.edu.co", "Por Defecto", "Clave12345", "Clave12345", "USER")
                        .param("academicProgramId", "").param("currencyCode", ""))
                .andExpect(redirectedUrl(USERS));

        AccessAccount created = accountRepository.findByEmail("defecto.usuaria@icesi.edu.co").orElseThrow();
        assertEquals("COP", created.getUserSettings().getCurrency().getCode());
        assertNull(created.getUserSettings().getAcademicProgram());
    }

    @Test
    @DisplayName("CA-03 / RN-02 / C-01: con rol ADMIN la cuenta es ADMIN, sin configuración, y programa y moneda se ignoran")
    void createAdminAccount() throws Exception {
        Long programId = academicProgramRepository.findAll().get(0).getId();

        mockMvc.perform(createRequest("nuevo.admin@icesi.edu.co", "Nuevo Admin", "Clave12345", "Clave12345", "ADMIN")
                        .param("academicProgramId", programId.toString()).param("currencyCode", "USD"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(USERS))
                .andExpect(flash().attribute("successMessage", "Cuenta creada: nuevo.admin@icesi.edu.co"));

        AccessAccount created = accountRepository.findByEmail("nuevo.admin@icesi.edu.co").orElseThrow();
        assertEquals('A', created.getStatus());
        assertEquals(Set.of("ADMIN"), created.getRoles().stream().map(Role::getName).collect(Collectors.toSet()));
        assertNull(created.getUserSettings());
    }

    @Test
    @DisplayName("CA-04 / RN-01: el administrador crea una cuenta con un correo de cualquier dominio")
    void createAcceptsAnyDomain() throws Exception {
        mockMvc.perform(createRequest("alguien@gmail.com", "Alguien", "Clave12345", "Clave12345", "USER"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(USERS));
        assertTrue(accountRepository.existsByEmail("alguien@gmail.com"));
    }

    @Test
    @DisplayName("CA-02 / CA-04: un correo sin formato válido se rechaza al crear")
    void createRejectsInvalidEmail() throws Exception {
        assertCreateRejected(createRequest("alguien.gmail.com", "Alguien", "Clave12345", "Clave12345", "USER"),
                "formato válido");
    }

    @Test
    @DisplayName("CA-04 / RN-04: un correo ya registrado se rechaza con rol USER y con rol ADMIN")
    void createRejectsDuplicateEmail() throws Exception {
        assertCreateRejected(createRequest("laura.perez@icesi.edu.co", "Otra Laura", "Clave12345", "Clave12345", "USER"),
                "ya se encuentra registrado");
        assertCreateRejected(createRequest("LAURA.PEREZ@icesi.edu.co", "Otra Laura", "Clave12345", "Clave12345", "ADMIN"),
                "ya se encuentra registrado");
    }

    @Test
    @DisplayName("CA-04 / RN-04: un nombre vacío o de más de 150 caracteres se rechaza")
    void createRejectsInvalidName() throws Exception {
        assertCreateRejected(createRequest("sin.nombre@icesi.edu.co", "   ", "Clave12345", "Clave12345", "USER"),
                "nombre completo es obligatorio");
        assertCreateRejected(createRequest("largo.nombre@icesi.edu.co", "x".repeat(151), "Clave12345", "Clave12345", "USER"),
                "150 caracteres");
    }

    @Test
    @DisplayName("CA-04 / RN-05: una contraseña que incumple la política se rechaza")
    void createRejectsWeakPassword() throws Exception {
        assertCreateRejected(createRequest("debil@icesi.edu.co", "Clave Debil", "abc", "abc", "USER"), "contrasena");
        assertCreateRejected(createRequest("debil.admin@icesi.edu.co", "Clave Debil", "sinnumeros", "sinnumeros", "ADMIN"),
                "contrasena");
    }

    @Test
    @DisplayName("CA-04 / RN-05: una confirmación distinta de la contraseña se rechaza")
    void createRejectsPasswordMismatch() throws Exception {
        assertCreateRejected(createRequest("distinta@icesi.edu.co", "Distinta", "Clave12345", "Otra12345", "USER"),
                "Las contraseñas no coinciden.");
    }

    @Test
    @DisplayName("CA-05: un rol inicial distinto de USER o ADMIN se rechaza")
    void createRejectsUnknownRole() throws Exception {
        assertCreateRejected(createRequest("rol.raro@icesi.edu.co", "Rol Raro", "Clave12345", "Clave12345", "AUDITOR"),
                "USER o ADMIN");
    }

    @Test
    @DisplayName("CA-06 / RN-01: sin USER_WRITE o con rol USER no se abre el formulario ni se crea nada")
    void createRequiresUserWrite() throws Exception {
        long before = accountRepository.count();
        RequestPostProcessor readOnly = TestSecurityUsers.asUser(ADMIN_ID, "ADMIN", "USER_READ");
        RequestPostProcessor plainUser = TestSecurityUsers.asUser(2L, "USER", "FINANCE_READ");

        mockMvc.perform(get(NEW_FORM).with(readOnly)).andExpect(status().isForbidden());
        mockMvc.perform(get(NEW_FORM).with(plainUser)).andExpect(status().isForbidden());
        mockMvc.perform(createRequest("sin.permiso@icesi.edu.co", "Sin Permiso", "Clave12345", "Clave12345", "USER")
                .with(readOnly)).andExpect(status().isForbidden());
        mockMvc.perform(createRequest("rol.usuario@icesi.edu.co", "Rol Usuario", "Clave12345", "Clave12345", "ADMIN")
                .with(plainUser)).andExpect(status().isForbidden());

        assertEquals(before, accountRepository.count());
    }

    @Test
    @DisplayName("RN-10: crear sin token CSRF es rechazado y no crea nada")
    void createWithoutCsrfIsRejected() throws Exception {
        long before = accountRepository.count();

        mockMvc.perform(post(USERS).with(admin)
                        .param("email", "sin.csrf@icesi.edu.co").param("fullName", "Sin Csrf")
                        .param("password", "Clave12345").param("confirmPassword", "Clave12345").param("roleName", "USER"))
                .andExpect(status().isForbidden());

        assertEquals(before, accountRepository.count());
    }

    // ---------- HU-03: editar nombre, correo y foto ----------

    private MockHttpServletRequestBuilder updateRequest(Long id, String fullName, String email, String photo) {
        return post(USERS + "/" + id).with(admin).with(csrf())
                .header("Referer", "http://localhost" + USERS + "/" + id + "/edit")
                .param("fullName", fullName).param("email", email).param("photo", photo);
    }

    private void assertUpdateRejected(Long id, MockHttpServletRequestBuilder request, String messagePart)
            throws Exception {
        mockMvc.perform(request)
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(USERS + "/" + id + "/edit"))
                .andExpect(flash().attribute("errorMessage", containsString(messagePart)));
    }

    @Test
    @DisplayName("CA-15: el formulario de edición trae los valores actuales y no marca el correo como solo lectura")
    void editFormShowsCurrentValues() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");

        MvcResult result = mockMvc.perform(get(USERS + "/" + id + "/edit").with(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("usuarios/update"))
                .andExpect(model().attribute("isSelf", false))
                .andExpect(model().attribute("form", hasProperty("fullName", is("Laura Pérez"))))
                .andExpect(content().string(containsString("value=\"laura.perez@icesi.edu.co\"")))
                .andExpect(content().string(containsString("value=\"https://example.com/avatars/laura.png\"")))
                .andReturn();

        assertFalse(result.getResponse().getContentAsString().contains("readonly"));
    }

    @Test
    @DisplayName("CA-37: en la propia cuenta el correo aparece de solo lectura")
    void editFormOwnAccountEmailIsReadOnly() throws Exception {
        mockMvc.perform(get(USERS + "/" + ADMIN_ID + "/edit").with(admin))
                .andExpect(status().isOk())
                .andExpect(model().attribute("isSelf", true))
                .andExpect(content().string(containsString("readonly")));
    }

    @Test
    @DisplayName("CA-16: editar con datos válidos guarda nombre, correo y foto y vuelve al detalle")
    void updateSavesFields() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");

        mockMvc.perform(updateRequest(id, "  Laura P. Gómez ", "Laura.Gomez@u.icesi.edu.co", " https://example.com/nueva.png "))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(USERS + "/" + id))
                .andExpect(flash().attribute("successMessage", "Cuenta actualizada"));

        AccessAccount updated = accountRepository.findById(id).orElseThrow();
        assertEquals("Laura P. Gómez", updated.getFullName());
        assertEquals("laura.gomez@u.icesi.edu.co", updated.getEmail());
        assertEquals("https://example.com/nueva.png", updated.getPhoto());
    }

    @Test
    @DisplayName("CA-17: un correo sin formato válido o ya usado por otra cuenta se rechaza y nada cambia")
    void updateRejectsInvalidOrDuplicateEmail() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");

        assertUpdateRejected(id, updateRequest(id, "Laura Nueva", "laura.gmail.com", ""), "formato válido");
        assertUpdateRejected(id, updateRequest(id, "Laura Nueva", "mateo.rios@icesi.edu.co", ""), "ya se encuentra en uso");

        AccessAccount unchanged = accountRepository.findById(id).orElseThrow();
        assertEquals("laura.perez@icesi.edu.co", unchanged.getEmail());
        assertEquals("Laura Pérez", unchanged.getFullName());
    }

    @Test
    @DisplayName("CA-18: el mismo correo con otras mayúsculas no cuenta como duplicado y se guarda")
    void updateKeepsSameEmailIgnoringCase() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");

        mockMvc.perform(updateRequest(id, "Laura Renombrada", "LAURA.PEREZ@icesi.edu.co", ""))
                .andExpect(redirectedUrl(USERS + "/" + id))
                .andExpect(flash().attribute("successMessage", "Cuenta actualizada"));

        AccessAccount updated = accountRepository.findById(id).orElseThrow();
        assertEquals("Laura Renombrada", updated.getFullName());
        assertEquals("laura.perez@icesi.edu.co", updated.getEmail());
    }

    @Test
    @DisplayName("CA-19: un nombre vacío o de más de 150 caracteres se rechaza y los datos no cambian")
    void updateRejectsInvalidName() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");

        assertUpdateRejected(id, updateRequest(id, "   ", "laura.perez@icesi.edu.co", ""), "nombre completo es obligatorio");
        assertUpdateRejected(id, updateRequest(id, "x".repeat(151), "laura.perez@icesi.edu.co", ""), "150 caracteres");

        assertEquals("Laura Pérez", accountRepository.findById(id).orElseThrow().getFullName());
    }

    @Test
    @DisplayName("CA-38: una foto vacía no cambia la foto actual; una de más de 1024 caracteres se rechaza")
    void updatePhotoRules() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");

        mockMvc.perform(updateRequest(id, "Laura Pérez", "laura.perez@icesi.edu.co", "   "))
                .andExpect(redirectedUrl(USERS + "/" + id));
        assertEquals("https://example.com/avatars/laura.png", accountRepository.findById(id).orElseThrow().getPhoto());

        assertUpdateRejected(id, updateRequest(id, "Laura Pérez", "laura.perez@icesi.edu.co", "h".repeat(1025)), "1024 caracteres");
        assertEquals("https://example.com/avatars/laura.png", accountRepository.findById(id).orElseThrow().getPhoto());
    }

    @Test
    @DisplayName("CA-20: un id inexistente vuelve a la página anterior con «Recurso no encontrado»")
    void updateUnknownAccount() throws Exception {
        mockMvc.perform(updateRequest(999999L, "Alguien", "alguien@icesi.edu.co", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(USERS + "/999999/edit"))
                .andExpect(flash().attribute("errorMessage", "Recurso no encontrado"));

        mockMvc.perform(get(USERS + "/999999/edit").with(admin))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(USERS))
                .andExpect(flash().attribute("errorMessage", "Recurso no encontrado"));
    }

    @Test
    @DisplayName("CA-37 / C-03: en la propia cuenta cambian nombre y foto, pero un correo enviado se ignora")
    void updateOwnAccountIgnoresEmail() throws Exception {
        mockMvc.perform(updateRequest(ADMIN_ID, "Carlos G. Gómez", "otro.correo@icesi.edu.co", "https://example.com/yo.png"))
                .andExpect(redirectedUrl(USERS + "/" + ADMIN_ID))
                .andExpect(flash().attribute("successMessage", "Cuenta actualizada"));

        AccessAccount updated = accountRepository.findById(ADMIN_ID).orElseThrow();
        assertEquals("Carlos G. Gómez", updated.getFullName());
        assertEquals("https://example.com/yo.png", updated.getPhoto());
        assertEquals("admin.sistema@icesi.edu.co", updated.getEmail());
    }

    @Test
    @DisplayName("CA-21 / RN-01: sin USER_WRITE no se abre ni se envía la edición; sin CSRF tampoco")
    void updateRequiresUserWriteAndCsrf() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");
        RequestPostProcessor readOnly = TestSecurityUsers.asUser(ADMIN_ID, "ADMIN", "USER_READ");

        mockMvc.perform(get(USERS + "/" + id + "/edit").with(readOnly)).andExpect(status().isForbidden());
        mockMvc.perform(updateRequest(id, "Intruso", "laura.perez@icesi.edu.co", "").with(readOnly))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(USERS + "/" + id).with(admin)
                        .param("fullName", "Sin Csrf").param("email", "laura.perez@icesi.edu.co"))
                .andExpect(status().isForbidden());

        assertEquals("Laura Pérez", accountRepository.findById(id).orElseThrow().getFullName());
    }

    @Test
    @DisplayName("HU-03: el detalle sigue respondiendo y ofrece el botón «Editar datos»")
    void detailOffersEditButton() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");

        mockMvc.perform(get(USERS + "/" + id).with(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("usuarios/edit"))
                .andExpect(content().string(containsString(USERS + "/" + id + "/edit")));
    }

    // ---------- HU-04: restablecer la contraseña de otra cuenta ----------

    private static final String OWN_PASSWORD_ERROR =
            "Para cambiar tu propia contraseña usa el cambio de contraseña propio.";

    private MockHttpServletRequestBuilder resetRequest(Long id, String newPassword, String confirmPassword) {
        return post(USERS + "/" + id + "/password/reset").with(admin).with(csrf())
                .header("Referer", "http://localhost" + USERS + "/" + id + "/password")
                .param("newPassword", newPassword).param("confirmPassword", confirmPassword);
    }

    private String hashOf(Long id) {
        return accountRepository.findById(id).orElseThrow().getPasswordHash();
    }

    @Test
    @DisplayName("HU-04: el formulario de restablecimiento de otra cuenta pide nueva contraseña y confirmación")
    void resetFormShowsFields() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");

        mockMvc.perform(get(USERS + "/" + id + "/password").with(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("usuarios/reset-password"))
                .andExpect(model().attributeExists("usuario", "form"))
                .andExpect(content().string(containsString("name=\"newPassword\"")))
                .andExpect(content().string(containsString("name=\"confirmPassword\"")))
                .andExpect(content().string(not(containsString("oldPassword"))));
    }

    @Test
    @DisplayName("CA-25: el formulario de la propia cuenta redirige al detalle con el aviso")
    void resetFormOwnAccountRedirects() throws Exception {
        mockMvc.perform(get(USERS + "/" + ADMIN_ID + "/password").with(admin))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(USERS + "/" + ADMIN_ID))
                .andExpect(flash().attribute("errorMessage", OWN_PASSWORD_ERROR));
    }

    @Test
    @DisplayName("CA-22 / RN-06: restablecer cambia la contraseña sin pedir la anterior y no la revela")
    void resetChangesPassword() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");
        String before = hashOf(id);

        mockMvc.perform(resetRequest(id, "NuevaClave123", "NuevaClave123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(USERS + "/" + id))
                .andExpect(flash().attribute("successMessage",
                        "Contraseña restablecida para laura.perez@icesi.edu.co."))
                .andExpect(flash().attribute("successMessage", not(containsString("NuevaClave123"))));

        String after = hashOf(id);
        assertNotEquals(before, after);
        assertTrue(passwordEncoder.matches("NuevaClave123", after));
        assertFalse(passwordEncoder.matches("password123", after));
    }

    @Test
    @DisplayName("C-02: se puede restablecer la contraseña de una cuenta inactiva y sigue inactiva")
    void resetWorksOnInactiveAccount() throws Exception {
        Long id = idOf("camilo.inactivo@icesi.edu.co");

        mockMvc.perform(resetRequest(id, "NuevaClave123", "NuevaClave123"))
                .andExpect(redirectedUrl(USERS + "/" + id))
                .andExpect(flash().attributeExists("successMessage"));

        AccessAccount account = accountRepository.findById(id).orElseThrow();
        assertTrue(passwordEncoder.matches("NuevaClave123", account.getPasswordHash()));
        assertEquals('I', account.getStatus());
    }

    @Test
    @DisplayName("CA-23 / RN-05: una contraseña que incumple la política se rechaza y el hash no cambia")
    void resetRejectsWeakPassword() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");
        String before = hashOf(id);

        mockMvc.perform(resetRequest(id, "corta", "corta"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(USERS + "/" + id + "/password"))
                .andExpect(flash().attribute("errorMessage", containsString("contrasena")));

        assertEquals(before, hashOf(id));
    }

    @Test
    @DisplayName("CA-24: una confirmación distinta de la nueva contraseña se rechaza y el hash no cambia")
    void resetRejectsMismatch() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");
        String before = hashOf(id);

        mockMvc.perform(resetRequest(id, "NuevaClave123", "OtraClave123"))
                .andExpect(redirectedUrl(USERS + "/" + id + "/password"))
                .andExpect(flash().attribute("errorMessage", "Las contraseñas no coinciden."));

        assertEquals(before, hashOf(id));
    }

    @Test
    @DisplayName("CA-25 / RN-06: un admin no restablece su propia contraseña por esta vía")
    void resetRejectsOwnAccount() throws Exception {
        String before = hashOf(ADMIN_ID);

        mockMvc.perform(resetRequest(ADMIN_ID, "NuevaClave123", "NuevaClave123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(USERS + "/" + ADMIN_ID))
                .andExpect(flash().attribute("errorMessage", OWN_PASSWORD_ERROR));

        assertEquals(before, hashOf(ADMIN_ID));
    }

    @Test
    @DisplayName("CA-26: un id inexistente vuelve a la página anterior con «Recurso no encontrado»")
    void resetUnknownAccount() throws Exception {
        mockMvc.perform(resetRequest(999999L, "NuevaClave123", "NuevaClave123"))
                .andExpect(redirectedUrl(USERS + "/999999/password"))
                .andExpect(flash().attribute("errorMessage", "Recurso no encontrado"));

        mockMvc.perform(get(USERS + "/999999/password").with(admin))
                .andExpect(redirectedUrl(USERS))
                .andExpect(flash().attribute("errorMessage", "Recurso no encontrado"));
    }

    @Test
    @DisplayName("CA-27 / RN-01: sin USER_WRITE no se abre ni se envía el restablecimiento; sin CSRF tampoco")
    void resetRequiresUserWriteAndCsrf() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");
        String before = hashOf(id);
        RequestPostProcessor readOnly = TestSecurityUsers.asUser(ADMIN_ID, "ADMIN", "USER_READ");

        mockMvc.perform(get(USERS + "/" + id + "/password").with(readOnly)).andExpect(status().isForbidden());
        mockMvc.perform(resetRequest(id, "NuevaClave123", "NuevaClave123").with(readOnly))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(USERS + "/" + id + "/password/reset").with(admin)
                        .param("newPassword", "NuevaClave123").param("confirmPassword", "NuevaClave123"))
                .andExpect(status().isForbidden());

        assertEquals(before, hashOf(id));
    }

    @Test
    @DisplayName("HU-04: el detalle ofrece «Restablecer contraseña» en otra cuenta y no en la propia")
    void detailOffersResetOnlyForOthers() throws Exception {
        Long id = idOf("laura.perez@icesi.edu.co");

        mockMvc.perform(get(USERS + "/" + id).with(admin))
                .andExpect(status().isOk())
                .andExpect(model().attribute("isSelf", false))
                .andExpect(content().string(containsString(USERS + "/" + id + "/password")));
        mockMvc.perform(get(USERS + "/" + ADMIN_ID).with(admin))
                .andExpect(status().isOk())
                .andExpect(model().attribute("isSelf", true))
                .andExpect(content().string(not(containsString(USERS + "/" + ADMIN_ID + "/password"))));
    }
}
