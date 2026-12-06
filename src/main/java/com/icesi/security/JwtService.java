package com.icesi.security;

import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.List;

@Service
public class JwtService implements IJwtService {

    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey key;
    private final long expirationMs;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.expiration-ms}") long expirationMs) {
        this.key = buildKey(secret);
        this.expirationMs = expirationMs;
    }

    private static SecretKey buildKey(String secret) {
        byte[] bytes;
        try {
            bytes = Decoders.BASE64.decode(secret);
        } catch (RuntimeException e) {
            throw invalidSecret("no es una cadena Base64 válida");
        }
        if (bytes.length < MIN_SECRET_BYTES) {
            throw invalidSecret("tiene menos de 256 bits (" + bytes.length * 8 + " bits)");
        }
        return Keys.hmacShaKeyFor(bytes);
    }

    private static IllegalStateException invalidSecret(String reason) {
        return new IllegalStateException("app.jwt.secret debe ser una cadena Base64 de al menos 256 bits (32 bytes): "
                + reason + ".");
    }

    @Override
    public String generateToken(SecurityUser user) {
        Date now = new Date();
        List<String> authorities = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .sorted()
                .toList();
        JwtBuilder builder = Jwts.builder()
                .subject(user.getUsername())
                .claim("accountId", user.getId())
                .claim("name", user.getFullName())
                .claim("authorities", authorities)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expirationMs))
                .signWith(key, Jwts.SIG.HS256);
        if (user.getCurrencyCode() != null) {
            builder.claim("currency", user.getCurrencyCode());
        }
        return builder.compact();
    }

    @Override
    public String extractUsername(String token) {
        return Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
    }
}
