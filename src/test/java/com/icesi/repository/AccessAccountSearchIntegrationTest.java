package com.icesi.repository;

import com.icesi.model.AccessAccount;
import com.icesi.model.Role;
import com.icesi.service.IAccessAccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El predicado real de {@code IAccessAccountService.search} contra H2 y los usuarios semilla de {@code dev}. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Búsqueda de cuentas: texto, rol y estado combinados y paginados")
class AccessAccountSearchIntegrationTest {

    private static final PageRequest FIRST_PAGE = PageRequest.of(0, 50);

    @Autowired
    private IAccessAccountService service;
    @Autowired
    private IAccessAccountRepository accountRepository;
    @Autowired
    private IRoleRepository roleRepository;

    private Role userRole;

    @BeforeEach
    void setUp() {
        userRole = roleRepository.findByName("USER").orElseThrow();
    }

    private AccessAccount save(String email, String fullName, char status) {
        return accountRepository.save(AccessAccount.builder()
                .email(email).passwordHash("hash").fullName(fullName).status(status)
                .registrationDate(LocalDate.of(2026, 1, 1)).roles(new HashSet<>(Set.of(userRole))).build());
    }

    private List<String> emails(Page<AccessAccount> page) {
        return page.getContent().stream().map(AccessAccount::getEmail).toList();
    }

    @Test
    @DisplayName("CA-08: el texto coincide con el nombre o con el correo, sin distinguir mayúsculas")
    void textMatchesNameOrEmailIgnoringCase() {
        List<String> byName = emails(service.search("LAURA", null, null, FIRST_PAGE));
        List<String> byEmail = emails(service.search("Mateo.Rios@", null, null, FIRST_PAGE));

        assertEquals(List.of("laura.perez@icesi.edu.co"), byName);
        assertEquals(List.of("mateo.rios@icesi.edu.co"), byEmail);
    }

    @Test
    @DisplayName("CA-08: los espacios en los extremos del texto no cuentan")
    void surroundingSpacesAreIgnored() {
        assertEquals(List.of("laura.perez@icesi.edu.co"), emails(service.search("   laura  ", null, null, FIRST_PAGE)));
    }

    @Test
    @DisplayName("CA-35: % y _ se buscan como caracteres literales")
    void wildcardsAreLiteral() {
        save("lit.guion@icesi.edu.co", "Ana_Literal", 'A');
        save("lit.porcentaje@icesi.edu.co", "Ana 100% Literal", 'A');
        save("lit.otra@icesi.edu.co", "AnaXLiteral", 'A');

        assertEquals(List.of("lit.guion@icesi.edu.co"), emails(service.search("a_l", null, null, FIRST_PAGE)));
        assertEquals(List.of("lit.porcentaje@icesi.edu.co"), emails(service.search("%", null, null, FIRST_PAGE)));
        assertTrue(service.search("_", null, null, FIRST_PAGE).getContent().stream()
                .allMatch(a -> a.getFullName().contains("_") || a.getEmail().contains("_")));
    }

    @Test
    @DisplayName("CA-09: el rol ADMIN y el rol USER filtran por su nombre")
    void roleFilter() {
        List<String> admins = emails(service.search(null, "ADMIN", null, FIRST_PAGE));
        Page<AccessAccount> users = service.search(null, "USER", null, FIRST_PAGE);

        assertEquals(List.of("admin.sistema@icesi.edu.co"), admins);
        assertTrue(emails(users).contains("laura.perez@icesi.edu.co"));
        assertFalse(emails(users).contains("admin.sistema@icesi.edu.co"));
    }

    @Test
    @DisplayName("CA-09: el estado I trae solo cuentas inactivas, incluida la semilla")
    void statusFilter() {
        Page<AccessAccount> inactive = service.search(null, null, "I", FIRST_PAGE);
        Page<AccessAccount> active = service.search(null, null, "a", FIRST_PAGE);

        assertTrue(emails(inactive).contains("camilo.inactivo@icesi.edu.co"));
        assertTrue(inactive.getContent().stream().allMatch(a -> a.getStatus() == 'I'));
        assertFalse(emails(active).contains("camilo.inactivo@icesi.edu.co"));
        assertTrue(active.getContent().stream().allMatch(a -> a.getStatus() == 'A'));
    }

    @Test
    @DisplayName("CA-09: texto, rol y estado combinados dan la intersección")
    void combinedFilters() {
        save("comb.activo@icesi.edu.co", "Combinada Activa", 'A');
        save("comb.inactivo@icesi.edu.co", "Combinada Inactiva", 'I');

        assertEquals(List.of("comb.inactivo@icesi.edu.co"),
                emails(service.search("combinada", "USER", "I", FIRST_PAGE)));
        assertEquals(List.of("comb.activo@icesi.edu.co", "comb.inactivo@icesi.edu.co"),
                emails(service.search("combinada", "USER", null, FIRST_PAGE)));
        assertTrue(service.search("combinada", "ADMIN", null, FIRST_PAGE).isEmpty());
    }

    @Test
    @DisplayName("CA-34: un filtro de estado o de rol inválido se descarta sin error")
    void invalidFiltersAreIgnored() {
        Page<AccessAccount> all = service.search(null, null, null, FIRST_PAGE);
        Page<AccessAccount> invalid = service.search(null, "NOEXISTE", "X", FIRST_PAGE);

        assertEquals(all.getTotalElements(), invalid.getTotalElements());
    }

    @Test
    @DisplayName("CA-10 / CA-36: 12 cuentas en dos páginas de 10, ordenadas por nombre, con el total correcto")
    void paginationAndOrder() {
        for (int i = 12; i >= 1; i--) {
            save(String.format("pag.%02d@icesi.edu.co", i), String.format("Paginada %02d", i), 'A');
        }

        Page<AccessAccount> first = service.search("paginada", null, null, PageRequest.of(0, 10));
        Page<AccessAccount> second = service.search("paginada", null, null, PageRequest.of(1, 10));

        assertEquals(12, first.getTotalElements());
        assertEquals(2, first.getTotalPages());
        assertEquals(10, first.getContent().size());
        assertEquals(2, second.getContent().size());
        assertEquals("Paginada 01", first.getContent().get(0).getFullName());
        assertEquals("Paginada 10", first.getContent().get(9).getFullName());
        assertEquals("Paginada 11", second.getContent().get(0).getFullName());
        assertEquals("Paginada 12", second.getContent().get(1).getFullName());
    }

    @Test
    @DisplayName("CA-36: sin criterios, todas las cuentas salen ordenadas por nombre completo")
    void defaultOrderIsByName() {
        List<String> names = service.search(null, null, null, FIRST_PAGE).getContent().stream()
                .map(AccessAccount::getFullName).toList();

        assertEquals(names.stream().sorted().toList(), names);
    }

    @Test
    @DisplayName("CA-12: sin coincidencias devuelve una página vacía")
    void noMatches() {
        Page<AccessAccount> none = service.search("zzzz-no-existe", null, null, FIRST_PAGE);

        assertTrue(none.isEmpty());
        assertEquals(0, none.getTotalElements());
    }
}
