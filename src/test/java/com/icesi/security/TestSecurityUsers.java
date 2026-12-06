package com.icesi.security;

import com.icesi.model.AccessAccount;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.HashSet;
import java.util.Set;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

/** Usuarios autenticados para las pruebas de controlador con MockMvc (no se usa {@code @WithMockUser}). */
public final class TestSecurityUsers {

    private static final Set<String> FINANCE_PERMISSIONS = Set.of("FINANCE_READ", "FINANCE_WRITE", "SAVINGS_MANAGE");

    private TestSecurityUsers() {
    }

    /**
     * Autentica una cuenta activa con un rol y los permisos indicados. Si la cuenta usa las finanzas (rol
     * {@code USER} o un permiso financiero) lleva {@code COP} como moneda base.
     */
    public static RequestPostProcessor asUser(Long accountId, String roleName, String... permissions) {
        AccessAccount account = account(accountId, roleName, permissions);
        if ("USER".equals(roleName) || Set.of(permissions).stream().anyMatch(FINANCE_PERMISSIONS::contains)) {
            TestAccounts.withCurrency(account, "COP");
        }
        return user(new SecurityUser(account));
    }

    /** Igual que {@link #asUser}, pero la cuenta todavía no ha elegido su moneda base. */
    public static RequestPostProcessor asUserWithoutCurrency(Long accountId, String roleName, String... permissions) {
        return user(new SecurityUser(account(accountId, roleName, permissions)));
    }

    // {@code Permission} compara por id: cada permiso lleva uno distinto para que el {@code Set} no los colapse.
    private static AccessAccount account(Long accountId, String roleName, String... permissions) {
        Set<Permission> granted = new HashSet<>();
        for (int i = 0; i < permissions.length; i++) {
            granted.add(Permission.builder().id((long) i + 1).name(permissions[i]).build());
        }
        Role role = Role.builder().name(roleName).permissions(granted).build();
        return AccessAccount.builder()
                .id(accountId).email("ana@example.com").passwordHash("hash").fullName("Ana Prueba")
                .status('A').roles(Set.of(role)).build();
    }
}
