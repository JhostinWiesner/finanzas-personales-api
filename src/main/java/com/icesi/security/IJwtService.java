package com.icesi.security;

public interface IJwtService {

    /** Emite un token HS256 con los claims sub, accountId, name, authorities, iat y exp. */
    String generateToken(SecurityUser user);

    /**
     * Valida la firma y la expiración del token y devuelve su {@code sub} (correo).
     *
     * @throws io.jsonwebtoken.JwtException si el token está alterado, mal formado o vencido
     * @throws IllegalArgumentException     si el token es nulo o está vacío
     */
    String extractUsername(String token);
}
