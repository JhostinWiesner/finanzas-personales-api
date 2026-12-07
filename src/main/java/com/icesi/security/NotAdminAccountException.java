package com.icesi.security;

import org.springframework.security.authentication.AccountStatusException;

/**
 * Credenciales correctas de una cuenta sin rol {@code ADMIN} intentando entrar al panel MVC. Es una
 * {@link AccountStatusException} para que ningún otro proveedor vuelva a intentar la autenticación.
 */
public class NotAdminAccountException extends AccountStatusException {

    public NotAdminAccountException() {
        super("El panel es solo para administradores.");
    }
}
