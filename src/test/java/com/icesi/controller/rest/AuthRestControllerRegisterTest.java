package com.icesi.controller.rest;

import com.icesi.model.AccessAccount;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.util.BusinessClock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("POST /rest/public/auth/register")
class AuthRestControllerRegisterTest {

    private static final String REGISTER = "/rest/public/auth/register";
    private static final String PASSWORD = "Clave12345";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IAccessAccountRepository accountRepository;

    @Autowired
    private BusinessClock businessClock;

    private static String uniqueEmail() {
        return "registro." + UUID.randomUUID().toString().substring(0, 8) + "@u.icesi.edu.co";
    }

    private static String json(String email, String fullName, String password, String confirm,
                               String currency) {
        return "{\"email\":" + quote(email) + ",\"fullName\":" + quote(fullName)
                + ",\"password\":" + quote(password) + ",\"confirmPassword\":" + quote(confirm)
                + ",\"currencyCode\":" + quote(currency) + "}";
    }

    private static String quote(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    private static String valid(String email) {
        return json(email, "Ana Nueva", PASSWORD, PASSWORD, "COP");
    }

    private MockHttpServletRequestBuilder register(String body) {
        return post(REGISTER).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private MockHttpServletRequestBuilder login(String email, String password) {
        return post("/rest/public/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    @Test
    @DisplayName("CA-01 / CA-02 / CA-06: registro válido responde 201 con el perfil, sin token, sin hash y sin sesión; luego inicia sesión")
    void validRegistration() throws Exception {
        String email = uniqueEmail();

        MvcResult result = mockMvc.perform(register(valid(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Ana Nueva"))
                .andExpect(jsonPath("$.photo").value(nullValue()))
                .andExpect(jsonPath("$.registrationDate").value(businessClock.today().toString()))
                .andExpect(jsonPath("$.roles[0]").value("USER"))
                .andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.accessToken").doesNotExist())
                .andReturn();

        String content = result.getResponse().getContentAsString();
        assertFalse(content.toLowerCase().contains("password"));
        assertFalse(content.contains("$2a$"));
        assertNull(result.getRequest().getSession(false));
        assertNull(result.getResponse().getHeader(HttpHeaders.SET_COOKIE));

        AccessAccount saved = accountRepository.findByEmail(email).orElseThrow();
        assertEquals('A', saved.getStatus());

        String token = com.jayway.jsonpath.JsonPath.read(mockMvc.perform(login(email, PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.accessToken");
        String claims = new String(java.util.Base64.getUrlDecoder().decode(token.split("\\.")[1]),
                java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(claims.contains("\"currency\":\"COP\""), claims);
    }

    @Test
    @DisplayName("CA-07 / RN-09: sin moneda o con ella vacía responde 400 en currencyCode y no crea la cuenta")
    void currencyIsRequired() throws Exception {
        String email = uniqueEmail();

        for (String currency : new String[]{null, "", "   "}) {
            mockMvc.perform(register(json(email, "Ana Nueva", PASSWORD, PASSWORD, currency)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.currencyCode").value("La moneda es obligatoria."));
        }
        assertFalse(accountRepository.existsByEmail(email));
    }

    @Test
    @DisplayName("CA-06 / CA-12 (personal-edition): guarda la moneda enviada e ignora un academicProgramId")
    void currencyAndIgnoredProgram() throws Exception {
        String body = valid(uniqueEmail()).replace("\"currencyCode\":\"COP\"", "\"academicProgramId\":1,\"currencyCode\":\"usd\"");

        mockMvc.perform(register(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.academicProgramId").doesNotExist())
                .andExpect(jsonPath("$.currencyCode").value("USD"))
                .andExpect(jsonPath("$.currencySymbol").value("US$"));
    }

    @Test
    @DisplayName("CA-01 / RN-01: un correo de cualquier dominio se registra")
    void anyDomain() throws Exception {
        mockMvc.perform(register(valid("alguien@gmail.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("alguien@gmail.com"));
        assertTrue(accountRepository.existsByEmail("alguien@gmail.com"));
    }

    @Test
    @DisplayName("CA-02: un correo sin formato válido responde 400 con el error en el campo email")
    void invalidEmailFormat() throws Exception {
        long before = accountRepository.count();

        for (String email : new String[]{"ana@", "ana.gmail.com"}) {
            mockMvc.perform(register(valid(email)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.email").value("El correo no tiene un formato válido."));
        }
        assertEquals(before, accountRepository.count());
    }

    @Test
    @DisplayName("CA-08 / RN-18: un correo ya registrado (también en mayúsculas) responde 409 con el mensaje del servicio")
    void duplicateEmail() throws Exception {
        long before = accountRepository.count();

        mockMvc.perform(register(valid("LAURA.PEREZ@icesi.edu.co")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("ya se encuentra registrado")));
        mockMvc.perform(register(valid("laura.perez@icesi.edu.co")))
                .andExpect(status().isConflict());

        assertEquals(before, accountRepository.count());
    }

    @Test
    @DisplayName("CA-09 / RN-06: contraseñas distintas responden 400 y no crean la cuenta")
    void passwordMismatch() throws Exception {
        String email = uniqueEmail();

        mockMvc.perform(register(json(email, "Ana Nueva", PASSWORD, "Otra12345", "COP")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Las contraseñas no coinciden."));
        assertFalse(accountRepository.existsByEmail(email));
    }

    @Test
    @DisplayName("CA-10 / RN-07: una contraseña que incumple la política responde 400 con el mensaje del servicio")
    void weakPassword() throws Exception {
        String email = uniqueEmail();

        mockMvc.perform(register(json(email, "Ana Nueva", "abc", "abc", "COP")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("al menos 8 caracteres")));
        assertFalse(accountRepository.existsByEmail(email));
    }

    @Test
    @DisplayName("CA-08: una moneda que no está en la lista responde 400 en currencyCode y no crea la cuenta")
    void unsupportedCurrency() throws Exception {
        String email = uniqueEmail();

        for (String currency : new String[]{"XYZ", "DEM", "co", "COPX"}) {
            mockMvc.perform(register(json(email, "Ana Nueva", PASSWORD, PASSWORD, currency)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.currencyCode").value("La moneda no es válida."));
        }
        assertFalse(accountRepository.existsByEmail(email));
    }

    @Test
    @DisplayName("CA-12: campos ausentes, vacíos o en blanco responden 400 con un mensaje en español por campo")
    void blankFields() throws Exception {
        mockMvc.perform(register("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").value("El correo es obligatorio."))
                .andExpect(jsonPath("$.errors.fullName").value("El nombre completo es obligatorio."))
                .andExpect(jsonPath("$.errors.password").value("La contraseña es obligatoria."))
                .andExpect(jsonPath("$.errors.currencyCode").value("La moneda es obligatoria."))
                .andExpect(jsonPath("$.errors.confirmPassword")
                        .value("La confirmación de la contraseña es obligatoria."));
        mockMvc.perform(register(json("   ", "  ", "", "", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.fullName").exists());
    }

    @Test
    @DisplayName("CA-12: un JSON mal formado responde 400 con ProblemDetail")
    void malformedJson() throws Exception {
        mockMvc.perform(register("{\"email\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("CA-13: el correo con mayúsculas y espacios se guarda normalizado")
    void emailIsNormalized() throws Exception {
        String raw = uniqueEmail();

        mockMvc.perform(register(valid("  " + raw.toUpperCase().replace("@U.ICESI.EDU.CO", "@u.icesi.edu.co") + " ")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(raw));
        assertTrue(accountRepository.existsByEmail(raw));
    }

    @Test
    @DisplayName("RN-01: el registro es público; un Bearer inválido no lo bloquea")
    void invalidBearerDoesNotBlockRegistration() throws Exception {
        mockMvc.perform(register(valid(uniqueEmail())).header(HttpHeaders.AUTHORIZATION, "Bearer basura"))
                .andExpect(status().isCreated());
    }
}
