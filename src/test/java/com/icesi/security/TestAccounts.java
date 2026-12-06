package com.icesi.security;

import com.icesi.model.AccessAccount;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.model.UserSettings;

import java.time.LocalDate;
import java.util.Set;

/** Fixtures de cuentas para las pruebas de seguridad. */
public final class TestAccounts {

    private TestAccounts() {
    }

    public static AccessAccount activeUser() {
        return account(2L, "laura.perez@icesi.edu.co", "Laura Pérez", 'A');
    }

    public static AccessAccount inactiveUser() {
        return account(4L, "camilo.inactivo@icesi.edu.co", "Camilo Inactivo", 'I');
    }

    public static SecurityUser securityUserOf(AccessAccount account) {
        return new SecurityUser(account);
    }

    /** Deja la cuenta con su moneda base, como queda tras registrarse. */
    public static AccessAccount withCurrency(AccessAccount account, String currencyCode) {
        account.setUserSettings(UserSettings.builder().accessAccount(account).currencyCode(currencyCode).build());
        return account;
    }

    /** Usuario activo que todavía no ha elegido su moneda base. */
    public static AccessAccount userWithoutCurrency() {
        AccessAccount account = activeUser();
        account.setUserSettings(null);
        return account;
    }

    private static AccessAccount account(Long id, String email, String fullName, char status) {
        Role role = Role.builder()
                .id(2L)
                .name("USER")
                .permissions(Set.of(
                        Permission.builder().id(3L).name("FINANCE_READ").build(),
                        Permission.builder().id(4L).name("FINANCE_WRITE").build(),
                        Permission.builder().id(5L).name("SAVINGS_MANAGE").build()))
                .build();
        return withCurrency(AccessAccount.builder()
                .id(id)
                .email(email)
                .passwordHash("$2a$12$hash")
                .fullName(fullName)
                .status(status)
                .registrationDate(LocalDate.of(2026, 2, 1))
                .roles(Set.of(role))
                .build(), "COP");
    }
}
