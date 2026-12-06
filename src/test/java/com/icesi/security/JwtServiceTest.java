package com.icesi.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.io.Encoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JwtService: emisión y validación de tokens")
class JwtServiceTest {

    private static final long EXPIRATION_MS = 86_400_000L;

    private String secret;
    private JwtService service;
    private SecurityUser user;

    @BeforeEach
    void setUp() {
        secret = TestTokens.newSecret();
        service = new JwtService(secret, EXPIRATION_MS);
        user = TestAccounts.securityUserOf(TestAccounts.activeUser());
    }

    private Claims parse(String token) {
        return Jwts.parser().verifyWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret)))
                .build().parseSignedClaims(token).getPayload();
    }

    @Test
    @DisplayName("CA-02 / RN-03: el token contiene sub, accountId, name, authorities, iat y exp")
    void tokenContainsExpectedClaims() {
        Claims claims = parse(service.generateToken(user));

        assertEquals("laura.perez@icesi.edu.co", claims.getSubject());
        assertEquals(2L, claims.get("accountId", Long.class));
        assertEquals("Laura Pérez", claims.get("name", String.class));
        @SuppressWarnings("unchecked")
        List<String> authorities = claims.get("authorities", List.class);
        assertTrue(authorities.containsAll(
                List.of("ROLE_USER", "FINANCE_READ", "FINANCE_WRITE", "SAVINGS_MANAGE")));
        assertNotNull(claims.getIssuedAt());
        assertNotNull(claims.getExpiration());
    }

    @Test
    @DisplayName("CA-10 (personal-edition): el token trae el claim currency con la moneda base")
    void tokenContainsCurrency() {
        assertEquals("COP", parse(service.generateToken(user)).get("currency", String.class));
    }

    @Test
    @DisplayName("CA-10 (personal-edition): sin moneda el token no trae el claim currency")
    void tokenWithoutCurrency() {
        SecurityUser pending = TestAccounts.securityUserOf(TestAccounts.userWithoutCurrency());

        assertFalse(parse(service.generateToken(pending)).containsKey("currency"));
    }

    @Test
    @DisplayName("CA-02: exp − iat equivale a la vigencia configurada")
    void expirationMatchesConfiguredLifetime() {
        Claims claims = parse(service.generateToken(user));

        long diffSeconds = (claims.getExpiration().getTime() - claims.getIssuedAt().getTime()) / 1000;
        assertEquals(EXPIRATION_MS / 1000, diffSeconds);
    }

    @Test
    @DisplayName("CA-12: extractUsername de un token válido devuelve el correo")
    void extractUsernameOfValidToken() {
        assertEquals("laura.perez@icesi.edu.co", service.extractUsername(service.generateToken(user)));
    }

    @Test
    @DisplayName("CA-15: rechaza firma alterada, otra clave y texto basura")
    void rejectsInvalidTokens() {
        String token = service.generateToken(user);
        String tampered = token.substring(0, token.length() - 3) + (token.endsWith("AAA") ? "BBB" : "AAA");

        assertThrows(RuntimeException.class, () -> service.extractUsername(tampered));
        assertThrows(RuntimeException.class,
                () -> service.extractUsername(TestTokens.signedWithOtherKey(user)));
        assertThrows(RuntimeException.class, () -> service.extractUsername("esto-no-es-un-jwt"));
        assertThrows(IllegalArgumentException.class, () -> service.extractUsername(""));
    }

    @Test
    @DisplayName("CA-16: rechaza un token vencido")
    void rejectsExpiredToken() {
        assertThrows(ExpiredJwtException.class,
                () -> service.extractUsername(TestTokens.expired(secret, user)));
    }

    @Test
    @DisplayName("CA-28 / RN-04: un secreto que no es Base64 impide construir el servicio")
    void rejectsNonBase64Secret() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> new JwtService("esto no es base64 !!!", EXPIRATION_MS));
        assertTrue(ex.getMessage().contains("Base64"));
    }

    @Test
    @DisplayName("CA-28 / RN-04: un secreto de menos de 256 bits impide construir el servicio")
    void rejectsShortSecret() {
        String shortSecret = Encoders.BASE64.encode(new byte[16]);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> new JwtService(shortSecret, EXPIRATION_MS));
        assertTrue(ex.getMessage().contains("256 bits"));
    }

    @Test
    @DisplayName("CA-29: un secreto Base64 de 256 bits construye el servicio")
    void acceptsValidSecret() {
        String ok = Base64.getEncoder().encodeToString(new byte[32]);

        assertDoesNotThrow(() -> new JwtService(ok, EXPIRATION_MS));
    }
}
