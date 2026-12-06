package com.icesi.security;

import com.icesi.model.AccessAccount;
import com.icesi.model.Permission;
import com.icesi.model.Role;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("SecurityUser: autoridades, estado y nombre de usuario")
class SecurityUserTest {

    private final Permission userRead = Permission.builder().id(1L).name("USER_READ").build();
    private final Permission userWrite = Permission.builder().id(2L).name("USER_WRITE").build();
    private final Permission financeRead = Permission.builder().id(3L).name("FINANCE_READ").build();
    private final Permission catalogAdmin = Permission.builder().id(9L).name("CATALOG_ADMIN").build();

    private AccessAccount account(Character status) {
        // Como la semilla: el ADMIN no tiene FINANCE_*, solo CATALOG_ADMIN.
        Role admin = Role.builder().id(1L).name("ADMIN").permissions(Set.of(userRead, userWrite, catalogAdmin)).build();
        // USER_READ esta en los dos roles (fixture sintetico): debe aparecer una sola vez.
        Role user = Role.builder().id(2L).name("USER").permissions(Set.of(financeRead, userRead)).build();
        return AccessAccount.builder()
                .id(1L)
                .email("admin.sistema@icesi.edu.co")
                .passwordHash("hash")
                .fullName("Carlos Gomez")
                .status(status)
                .roles(Set.of(admin, user))
                .build();
    }

    @Test
    @DisplayName("getAuthorities() tiene ROLE_ + cada rol y cada permiso, sin duplicados")
    void authoritiesContainRolesAndPermissionsWithoutDuplicates() {
        SecurityUser securityUser = new SecurityUser(account('A'));

        List<String> authorities = securityUser.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        assertEquals(Set.of("ROLE_ADMIN", "ROLE_USER", "USER_READ", "USER_WRITE", "CATALOG_ADMIN", "FINANCE_READ"),
                Set.copyOf(authorities));
        assertEquals(6, authorities.size());
    }

    @Test
    @DisplayName("CA-10 (personal-edition): getCurrencyCode() sale de las preferencias y es nulo sin ellas")
    void currencyCodeComesFromSettings() {
        assertEquals("USD", new SecurityUser(TestAccounts.withCurrency(account('A'), "USD")).getCurrencyCode());
        assertNull(new SecurityUser(account('A')).getCurrencyCode());
    }

    @Test
    @DisplayName("isEnabled() es true con estado 'A'")
    void activeAccountIsEnabled() {
        assertTrue(new SecurityUser(account('A')).isEnabled());
    }

    @Test
    @DisplayName("isEnabled() es false con estado 'I'")
    void inactiveAccountIsDisabled() {
        assertFalse(new SecurityUser(account('I')).isEnabled());
    }

    @Test
    @DisplayName("getUsername() es el email de la cuenta")
    void usernameIsEmail() {
        assertEquals("admin.sistema@icesi.edu.co", new SecurityUser(account('A')).getUsername());
    }
}
