package com.icesi.service;

public interface IAuthService {

    /**
     * Valida las credenciales y devuelve el token de acceso.
     *
     * @throws org.springframework.security.authentication.BadCredentialsException
     *         si el correo no existe, la contraseña no coincide o la cuenta está inactiva
     */
    String login(String email, String password);
}
