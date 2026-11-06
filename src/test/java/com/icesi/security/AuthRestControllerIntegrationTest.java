package com.icesi.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import com.icesi.model.AccessAccount;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IRoleRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("POST /rest/public/auth/login")
class AuthRestControllerIntegrationTest {

    private static final String LOGIN = "/rest/public/auth/login";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IAccessAccountRepository accountRepository;

    @Autowired
    private IRoleRepository roleRepository;

    @Autowired
    private IJwtService jwtService;

    @Value("${app.jwt.secret}")
    private String secret;

    private SecurityUser seeded(String email) {
        return new SecurityUser(accountRepository.findByEmail(email).orElseThrow());
    }

    private MockHttpServletRequestBuilder login(String json) {
        return post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private String body(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    @DisplayName("CA-01 / CA-02 / CA-10 / RN-11: login correcto devuelve solo accessToken con los claims esperados")
    void loginSuccess() throws Exception {
        MvcResult result = mockMvc.perform(login(body("laura.perez@icesi.edu.co", "password123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.length()").value(1))
                .andReturn();

        String content = result.getResponse().getContentAsString();
        assertFalse(content.toLowerCase().contains("password"));
        assertFalse(content.contains("$2a$"));

        String token = content.replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");
        Claims claims = Jwts.parser().verifyWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret)))
                .build().parseSignedClaims(token).getPayload();
        assertEquals("laura.perez@icesi.edu.co", claims.getSubject());
        assertEquals("Laura Pérez", claims.get("name"));
        assertNotNull(claims.get("accountId"));
        assertNotNull(claims.get("authorities"));
        assertNull(result.getRequest().getSession(false));
        assertNull(result.getResponse().getHeader(HttpHeaders.SET_COOKIE));
    }

    @Test
    @DisplayName("CA-03 / RN-10: el correo con mayúsculas y espacios inicia sesión igual")
    void loginNormalizesEmail() throws Exception {
        mockMvc.perform(login(body("  LAURA.PEREZ@icesi.edu.co ", "password123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    @DisplayName("CA-04 / CA-05 / CA-06 / RN-02: contraseña incorrecta, correo inexistente y cuenta inactiva dan la misma respuesta 401")
    void invalidCredentialsSameResponse() throws Exception {
        String wrongPassword = mockMvc.perform(login(body("laura.perez@icesi.edu.co", "incorrecta")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Credenciales inválidas."))
                .andReturn().getResponse().getContentAsString();
        String unknownEmail = mockMvc.perform(login(body("nadie@icesi.edu.co", "password123")))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String inactive = mockMvc.perform(login(body("camilo.inactivo@icesi.edu.co", "password123")))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertEquals(wrongPassword, unknownEmail);
        assertEquals(wrongPassword, inactive);
    }

    @Test
    @DisplayName("CA-07 / RN-09: campos ausentes, vacíos o en blanco responden 400 con errors en español")
    void blankFields() throws Exception {
        mockMvc.perform(login("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("El correo es obligatorio."))
                .andExpect(jsonPath("$.errors.password").value("La contraseña es obligatoria."));
        mockMvc.perform(login(body("", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
        mockMvc.perform(login(body("   ", "   ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    @DisplayName("CA-08: JSON mal formado responde 400 con ProblemDetail")
    void malformedJson() throws Exception {
        mockMvc.perform(login("{\"email\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("CA-10: el 401 tampoco crea sesión ni cookie JSESSIONID")
    void errorCreatesNoSession() throws Exception {
        MvcResult result = mockMvc.perform(login(body("laura.perez@icesi.edu.co", "incorrecta")))
                .andExpect(status().isUnauthorized())
                .andReturn();

        assertNull(result.getRequest().getSession(false));
        assertNull(result.getResponse().getHeader(HttpHeaders.SET_COOKIE));
    }

    // ---------- Uso del token (HU-02) ----------

    @Test
    @DisplayName("CA-09: un Bearer inválido en el login no lo bloquea")
    void loginIgnoresInvalidBearer() throws Exception {
        mockMvc.perform(login(body("laura.perez@icesi.edu.co", "password123"))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer basura"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    @DisplayName("CA-11: token válido hacia una ruta protegida inexistente responde 404 y no 401")
    @Transactional
    void validTokenReachesDispatcher() throws Exception {
        String token = jwtService.generateToken(seeded("laura.perez@icesi.edu.co"));

        mockMvc.perform(get("/rest/no-existe").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-19: token válido hacia /rest/public/** no se rechaza por seguridad")
    @Transactional
    void validTokenOnPublicPath() throws Exception {
        String token = jwtService.generateToken(seeded("laura.perez@icesi.edu.co"));

        mockMvc.perform(get("/rest/public/no-existe").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-14: sin cabecera o con esquema Basic responde 401 sin cuerpo")
    void missingOrWrongScheme() throws Exception {
        mockMvc.perform(get("/rest/no-existe"))
                .andExpect(status().isUnauthorized());
        MvcResult result = mockMvc.perform(get("/rest/no-existe")
                        .header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertEquals("", result.getResponse().getContentAsString());
    }

    @Test
    @DisplayName("CA-15: firma alterada, otra clave o texto basura responden 401 sin cuerpo")
    @Transactional
    void invalidTokensAreRejected() throws Exception {
        SecurityUser laura = seeded("laura.perez@icesi.edu.co");
        String valid = jwtService.generateToken(laura);
        String tampered = valid.substring(0, valid.length() - 3) + (valid.endsWith("AAA") ? "BBB" : "AAA");

        for (String token : new String[]{tampered, TestTokens.signedWithOtherKey(laura), "basura"}) {
            MvcResult result = mockMvc.perform(get("/rest/no-existe")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized())
                    .andReturn();
            assertEquals("", result.getResponse().getContentAsString());
        }
    }

    @Test
    @DisplayName("CA-16: un token vencido responde 401")
    @Transactional
    void expiredTokenIsRejected() throws Exception {
        String token = TestTokens.expired(secret, seeded("laura.perez@icesi.edu.co"));

        mockMvc.perform(get("/rest/no-existe").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CA-17 / RN-05: un token emitido antes de desactivar la cuenta responde 401")
    @Transactional
    void tokenOfDeactivatedAccountIsRejected() throws Exception {
        AccessAccount account = accountRepository.saveAndFlush(AccessAccount.builder()
                .email("temporal.jwt@icesi.edu.co")
                .passwordHash("$2a$12$hash")
                .fullName("Temporal Jwt")
                .status('A')
                .registrationDate(LocalDate.of(2026, 11, 5))
                .roles(Set.of(roleRepository.findByName("USER").orElseThrow()))
                .build());
        String token = jwtService.generateToken(new SecurityUser(account));

        mockMvc.perform(get("/rest/no-existe").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound());

        account.setStatus('I');
        accountRepository.saveAndFlush(account);

        mockMvc.perform(get("/rest/no-existe").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CA-18: un token firmado correctamente de una cuenta inexistente responde 401")
    void tokenOfUnknownAccountIsRejected() throws Exception {
        String token = TestTokens.forEmail(secret, "fantasma@icesi.edu.co");

        mockMvc.perform(get("/rest/no-existe").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }
}
