package com.icesi.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.Encoders;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.List;

/** Fábrica de tokens para las pruebas, independiente de {@link JwtService}. */
public final class TestTokens {

    private TestTokens() {
    }

    /** Secreto Base64 de 256 bits recién generado. */
    public static String newSecret() {
        return Encoders.BASE64.encode(Jwts.SIG.HS256.key().build().getEncoded());
    }

    public static String valid(String secret, SecurityUser user) {
        long now = System.currentTimeMillis();
        return build(secret, user.getUsername(), now, now + 3_600_000L);
    }

    public static String expired(String secret, SecurityUser user) {
        long now = System.currentTimeMillis();
        return build(secret, user.getUsername(), now - 7_200_000L, now - 3_600_000L);
    }

    public static String forEmail(String secret, String email) {
        long now = System.currentTimeMillis();
        return build(secret, email, now, now + 3_600_000L);
    }

    public static String signedWithOtherKey(SecurityUser user) {
        return valid(newSecret(), user);
    }

    private static String build(String secret, String email, long issuedAt, long expiresAt) {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        return Jwts.builder()
                .subject(email)
                .claim("accountId", 2L)
                .claim("name", "Test")
                .claim("authorities", List.of("ROLE_USER"))
                .issuedAt(new Date(issuedAt))
                .expiration(new Date(expiresAt))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }
}
