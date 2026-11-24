package com.icesi.controller.mvc;

import com.icesi.dto.UserListFilter;
import com.icesi.model.AccessAccount;
import com.icesi.model.Role;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IRoleRepository;
import com.icesi.security.TestSecurityUsers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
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
}
