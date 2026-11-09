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

    private TestSecurityUsers() {
    }

    /**
     * Autentica una cuenta activa con un rol y los permisos indicados.
     * {@code Permission} compara por id: cada permiso lleva uno distinto para que el {@code Set} no los colapse.
     */
    public static RequestPostProcessor asUser(Long accountId, String roleName, String... permissions) {
        Set<Permission> granted = new HashSet<>();
        for (int i = 0; i < permissions.length; i++) {
            granted.add(Permission.builder().id((long) i + 1).name(permissions[i]).build());
        }
        Role role = Role.builder().name(roleName).permissions(granted).build();
        AccessAccount account = AccessAccount.builder()
                .id(accountId).email("ana@icesi.edu.co").passwordHash("hash").fullName("Ana Prueba")
                .status('A').roles(Set.of(role)).build();
        return user(new SecurityUser(account));
    }
}
