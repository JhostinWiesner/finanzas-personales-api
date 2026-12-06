package com.icesi.controller.rest;

import com.icesi.model.AccessAccount;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.security.IJwtService;
import com.icesi.security.SecurityUser;
import com.icesi.security.TestTokens;
import com.icesi.service.IAccessAccountService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("/rest/me: perfil propio, preferencias y contraseña")
class ProfileRestControllerTest {

    private static final String ME = "/rest/me";
    private static final String PASSWORD = "Clave12345";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private IAccessAccountRepository accountRepository;
    @Autowired
    private IAccessAccountService accountService;
    @Autowired
    private IJwtService jwtService;

    @Value("${app.jwt.secret}")
    private String secret;

    // ---------- Fixtures ----------

    private AccessAccount newUser() {
        String email = "perfil." + UUID.randomUUID().toString().substring(0, 8) + "@u.icesi.edu.co";
        return accountService.registerStudentOrStaff(
                AccessAccount.builder().email(email).fullName("Persona Perfil").build(), PASSWORD, "COP");
    }

    /** Cuenta que recibió el rol USER desde la administración: todavía no tiene moneda. */
    private AccessAccount pendingUser() {
        String email = "pendiente." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        AccessAccount admin = accountService.createAdminAccount(
                AccessAccount.builder().email(email).fullName("Persona Pendiente").build(), PASSWORD);
        return accountService.assignRole(admin.getId(), "USER");
    }

    private String token(AccessAccount account) {
        return jwtService.generateToken(new SecurityUser(account));
    }

    private AccessAccount seeded(String email) {
        return accountRepository.findByEmail(email).orElseThrow();
    }

    private MockHttpServletRequestBuilder authed(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private MockHttpServletRequestBuilder putJson(String path, String token, String body) {
        return authed(put(path), token).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String q(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    private static String profileBody(String fullName, String photo) {
        return "{\"fullName\":" + q(fullName) + ",\"photo\":" + q(photo) + "}";
    }

    private static String settingsBody(String currency) {
        return "{\"currencyCode\":" + q(currency) + "}";
    }

    private static String passwordBody(String current, String next, String confirm) {
        return "{\"currentPassword\":" + q(current) + ",\"newPassword\":" + q(next)
                + ",\"confirmPassword\":" + q(confirm) + "}";
    }

    private MockHttpServletRequestBuilder login(String email, String password) {
        return post("/rest/public/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    // ---------- GET /rest/me (HU-03) ----------

    @Test
    @DisplayName("CA-17 / CA-18 / CA-19 / CA-20: laura.perez consulta su propio perfil, sin contraseña ni hash")
    void getOwnProfile() throws Exception {
        AccessAccount laura = seeded("laura.perez@icesi.edu.co");

        MvcResult result = mockMvc.perform(authed(get(ME), token(laura)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(laura.getId()))
                .andExpect(jsonPath("$.email").value("laura.perez@icesi.edu.co"))
                .andExpect(jsonPath("$.fullName").value("Laura Pérez"))
                .andExpect(jsonPath("$.registrationDate").value("2026-02-01"))
                .andExpect(jsonPath("$.roles[0]").value("USER"))
                .andExpect(jsonPath("$.academicProgramName").doesNotExist())
                .andExpect(jsonPath("$.currencyCode").value("COP"))
                .andReturn();

        String content = result.getResponse().getContentAsString();
        assertFalse(content.toLowerCase().contains("password"));
        assertFalse(content.contains("$2a$"));
    }

    @Test
    @DisplayName("CA-47 / CA-18: la foto de la semilla es una URL https y se puede reenviar tal cual en PUT /rest/me")
    void seedPhotoRoundTrips() throws Exception {
        AccessAccount laura = seeded("laura.perez@icesi.edu.co");
        String token = token(laura);

        MvcResult result = mockMvc.perform(authed(get(ME), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photo").value("https://example.com/avatars/laura.png"))
                .andReturn();
        String photo = com.jayway.jsonpath.JsonPath.read(result.getResponse().getContentAsString(), "$.photo");

        mockMvc.perform(putJson(ME, token, profileBody(laura.getFullName(), photo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photo").value(photo));
    }

    @Test
    @DisplayName("CA-19: cada persona ve su propia cuenta según su token")
    void getProfileDependsOnlyOnToken() throws Exception {
        AccessAccount laura = seeded("laura.perez@icesi.edu.co");
        AccessAccount mateo = seeded("mateo.rios@icesi.edu.co");

        mockMvc.perform(authed(get(ME), token(mateo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("mateo.rios@icesi.edu.co"))
                .andExpect(jsonPath("$.id").value(mateo.getId()));
        mockMvc.perform(authed(get(ME), token(laura)))
                .andExpect(jsonPath("$.email").value("laura.perez@icesi.edu.co"));
    }

    @Test
    @DisplayName("CA-45 / RN-17: el ADMIN semilla sin preferencias recibe 200 con la moneda nula")
    void getProfileWithoutSettings() throws Exception {
        AccessAccount admin = seeded("admin.sistema@icesi.edu.co");

        mockMvc.perform(authed(get(ME), token(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin.sistema@icesi.edu.co"))
                .andExpect(jsonPath("$.roles[0]").value("ADMIN"))
                .andExpect(jsonPath("$.academicProgramId").doesNotExist())
                .andExpect(jsonPath("$.currencyCode").value(nullValue()));
    }

    @Test
    @DisplayName("CA-21: sin token, con token alterado, vencido o de una cuenta desactivada, todas las rutas /rest/me responden 401 sin cuerpo")
    void unauthenticatedRequestsAreRejected() throws Exception {
        AccessAccount user = newUser();
        String valid = token(user);
        String tampered = valid.substring(0, valid.length() - 3) + (valid.endsWith("AAA") ? "BBB" : "AAA");
        String expired = TestTokens.expired(secret, new SecurityUser(user));

        accountService.deactivateAccount(user.getId());
        accountRepository.flush();
        AccessAccount inactiveSnapshot = accountRepository.findById(user.getId()).orElseThrow();
        assertEquals('I', inactiveSnapshot.getStatus());

        String[] tokens = {null, tampered, expired, valid};
        for (String token : tokens) {
            for (MockHttpServletRequestBuilder request : new MockHttpServletRequestBuilder[]{
                    get(ME),
                    put(ME).contentType(MediaType.APPLICATION_JSON).content(profileBody("Ana", null)),
                    put(ME + "/settings").contentType(MediaType.APPLICATION_JSON).content(settingsBody("COP")),
                    put(ME + "/password").contentType(MediaType.APPLICATION_JSON)
                            .content(passwordBody(PASSWORD, "Nueva12345", "Nueva12345"))}) {
                MockHttpServletRequestBuilder withToken = token == null ? request : authed(request, token);
                MvcResult result = mockMvc.perform(withToken).andExpect(status().isUnauthorized()).andReturn();
                assertEquals("", result.getResponse().getContentAsString());
            }
        }
    }

    // ---------- PUT /rest/me (HU-04) ----------

    @Test
    @DisplayName("CA-22: PUT /rest/me cambia nombre y foto y el GET posterior lo refleja")
    void updateProfile() throws Exception {
        AccessAccount user = newUser();
        String token = token(user);

        mockMvc.perform(putJson(ME, token, profileBody("  Nombre Nuevo ", "https://example.com/yo.png")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Nombre Nuevo"))
                .andExpect(jsonPath("$.photo").value("https://example.com/yo.png"))
                .andExpect(jsonPath("$.email").value(user.getEmail()));

        mockMvc.perform(authed(get(ME), token))
                .andExpect(jsonPath("$.fullName").value("Nombre Nuevo"))
                .andExpect(jsonPath("$.photo").value("https://example.com/yo.png"));
    }

    @Test
    @DisplayName("CA-23 / RN-09: un email extra en el body se ignora; el correo y el token siguen igual")
    void emailIsNotEditable() throws Exception {
        AccessAccount user = newUser();
        String originalEmail = user.getEmail();
        String token = token(user);

        mockMvc.perform(putJson(ME, token,
                        "{\"fullName\":\"Ana\",\"photo\":null,\"email\":\"otro.correo@u.icesi.edu.co\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(originalEmail));

        assertFalse(accountRepository.existsByEmail("otro.correo@u.icesi.edu.co"));
        mockMvc.perform(authed(get(ME), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(originalEmail));
    }

    @Test
    @DisplayName("CA-46 / RN-12: una foto nula o vacía quita la foto")
    void clearPhoto() throws Exception {
        AccessAccount user = newUser();
        String token = token(user);
        mockMvc.perform(putJson(ME, token, profileBody("Ana", "https://example.com/yo.png")))
                .andExpect(jsonPath("$.photo").value("https://example.com/yo.png"));

        mockMvc.perform(putJson(ME, token, profileBody("Ana", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photo").value(nullValue()));

        mockMvc.perform(putJson(ME, token, profileBody("Ana", "https://example.com/otra.png")))
                .andExpect(jsonPath("$.photo").value("https://example.com/otra.png"));
        mockMvc.perform(putJson(ME, token, profileBody("Ana", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photo").value(nullValue()));
    }

    @Test
    @DisplayName("CA-24 / CA-25 / CA-47: nombre en blanco, largos excedidos y foto que no es URL responden 400 con errors por campo")
    void updateProfileValidation() throws Exception {
        String token = token(newUser());

        mockMvc.perform(putJson(ME, token, profileBody("   ", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").value("El nombre completo es obligatorio."));
        mockMvc.perform(putJson(ME, token, "{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").exists());
        mockMvc.perform(putJson(ME, token, profileBody("a".repeat(151), "https://e.co/" + "a".repeat(1024))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.photo").exists());
        mockMvc.perform(putJson(ME, token, profileBody("Ana", "laura.png")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.photo").value("La foto debe ser una URL http o https."));
        mockMvc.perform(putJson(ME, token, profileBody("Ana", "ftp://example.com/a.png")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.photo").exists());
    }

    @Test
    @DisplayName("CA-26 / RN-01: PUT /rest/me solo cambia la cuenta del token")
    void updateAffectsOnlyThePrincipal() throws Exception {
        AccessAccount ana = newUser();
        AccessAccount beto = newUser();

        mockMvc.perform(putJson(ME, token(ana), profileBody("Ana Cambiada", null)))
                .andExpect(status().isOk());

        assertEquals("Ana Cambiada", accountRepository.findById(ana.getId()).orElseThrow().getFullName());
        assertEquals("Persona Perfil", accountRepository.findById(beto.getId()).orElseThrow().getFullName());
    }

    // ---------- PUT /rest/me/settings (HU-05) ----------

    @Test
    @DisplayName("CA-24 / CA-31: una cuenta sin moneda la elige con PUT /rest/me/settings y queda fijada")
    void chooseCurrency() throws Exception {
        String token = token(pendingUser());
        mockMvc.perform(authed(get(ME), token))
                .andExpect(jsonPath("$.currencyCode").value(nullValue()));

        mockMvc.perform(putJson(ME + "/settings", token, settingsBody("usd")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currencyCode").value("USD"))
                .andExpect(jsonPath("$.currencySymbol").value("US$"));

        mockMvc.perform(authed(get(ME), token))
                .andExpect(jsonPath("$.currencyCode").value("USD"));
    }

    @Test
    @DisplayName("CA-11 / RN-08: con la moneda ya definida responde 409, sea la misma u otra, y no cambia")
    void currencyCannotChange() throws Exception {
        String token = token(newUser());

        for (String code : new String[]{"COP", "USD"}) {
            mockMvc.perform(putJson(ME + "/settings", token, settingsBody(code)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("La moneda base ya está definida y no se puede cambiar."));
        }

        mockMvc.perform(authed(get(ME), token))
                .andExpect(jsonPath("$.currencyCode").value("COP"));
    }

    @Test
    @DisplayName("CA-12 / CA-13 (personal-edition): un academicProgramId en el cuerpo se ignora y el perfil no lo trae")
    void academicProgramIsIgnored() throws Exception {
        String token = token(pendingUser());

        mockMvc.perform(putJson(ME + "/settings", token, "{\"academicProgramId\":1,\"currencyCode\":\"EUR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currencyCode").value("EUR"))
                .andExpect(jsonPath("$.academicProgramId").doesNotExist())
                .andExpect(jsonPath("$.academicProgramName").doesNotExist());
    }

    @Test
    @DisplayName("CA-25: una moneda que no está en la lista responde 400 y la cuenta sigue sin moneda")
    void unsupportedCurrency() throws Exception {
        String token = token(pendingUser());

        mockMvc.perform(putJson(ME + "/settings", token, settingsBody("DEM")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.currencyCode").value("La moneda no es válida."));

        mockMvc.perform(authed(get(ME), token))
                .andExpect(jsonPath("$.currencyCode").value(nullValue()));
    }

    @Test
    @DisplayName("CA-30: una moneda ausente o en blanco responde 400 con errors.currencyCode")
    void blankCurrency() throws Exception {
        String token = token(newUser());

        mockMvc.perform(putJson(ME + "/settings", token, "{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.currencyCode").value("La moneda es obligatoria."));
        mockMvc.perform(putJson(ME + "/settings", token, settingsBody("   ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.currencyCode").exists());
    }

    @Test
    @DisplayName("CA-26: el ADMIN sin rol USER recibe 400 y no se crea ninguna fila de preferencias")
    void adminWithoutUserRoleCannotUpdateSettings() throws Exception {
        AccessAccount admin = seeded("admin.sistema@icesi.edu.co");

        mockMvc.perform(putJson(ME + "/settings", token(admin), settingsBody("USD")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("funciones financieras")));

        mockMvc.perform(authed(get(ME), token(admin)))
                .andExpect(jsonPath("$.currencyCode").value(nullValue()));
    }

    @Test
    @DisplayName("CA-30 / RN-10: quitar el rol USER y volver a asignarlo conserva la moneda")
    void roleRoundTripKeepsCurrency() throws Exception {
        AccessAccount user = newUser();
        accountService.assignRole(user.getId(), "ADMIN");
        accountService.removeRole(user.getId(), "USER");
        accountRepository.flush();
        AccessAccount restored = accountService.assignRole(user.getId(), "USER");
        String token = token(restored);

        mockMvc.perform(authed(get(ME), token))
                .andExpect(jsonPath("$.currencyCode").value("COP"));
        mockMvc.perform(putJson(ME + "/settings", token, settingsBody("USD")))
                .andExpect(status().isConflict());
    }

    // ---------- PUT /rest/me/password (HU-06) ----------

    @Test
    @DisplayName("CA-31 / CA-32: cambia la contraseña con 204; la nueva inicia sesión y la anterior responde 401")
    void changePassword() throws Exception {
        AccessAccount user = newUser();

        MvcResult result = mockMvc.perform(putJson(ME + "/password", token(user),
                        passwordBody(PASSWORD, "Nueva12345", "Nueva12345")))
                .andExpect(status().isNoContent())
                .andReturn();
        assertEquals("", result.getResponse().getContentAsString());

        mockMvc.perform(login(user.getEmail(), "Nueva12345"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
        mockMvc.perform(login(user.getEmail(), PASSWORD)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CA-33: una contraseña actual incorrecta responde 400 y no cambia nada")
    void wrongCurrentPassword() throws Exception {
        AccessAccount user = newUser();

        mockMvc.perform(putJson(ME + "/password", token(user), passwordBody("Incorrecta1", "Nueva12345", "Nueva12345")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("contrasena actual es incorrecta")));

        mockMvc.perform(login(user.getEmail(), PASSWORD)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("CA-34 / RN-07 / RN-08: una contraseña débil o igual a la actual responde 400")
    void weakOrSamePassword() throws Exception {
        AccessAccount user = newUser();
        String token = token(user);

        mockMvc.perform(putJson(ME + "/password", token, passwordBody(PASSWORD, "abc", "abc")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("al menos 8 caracteres")));
        mockMvc.perform(putJson(ME + "/password", token, passwordBody(PASSWORD, PASSWORD, PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("diferente a la anterior")));

        mockMvc.perform(login(user.getEmail(), PASSWORD)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("CA-35 / RN-06: una confirmación distinta responde 400 y la contraseña no cambia")
    void confirmationMismatch() throws Exception {
        AccessAccount user = newUser();

        mockMvc.perform(putJson(ME + "/password", token(user), passwordBody(PASSWORD, "Nueva12345", "Distinta123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Las contraseñas no coinciden."));

        mockMvc.perform(login(user.getEmail(), PASSWORD)).andExpect(status().isOk());
        mockMvc.perform(login(user.getEmail(), "Nueva12345")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CA-36: campos ausentes o en blanco, o más de 72 caracteres, responden 400 con errors por campo")
    void passwordValidation() throws Exception {
        String token = token(newUser());

        mockMvc.perform(putJson(ME + "/password", token, "{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.currentPassword").value("La contraseña actual es obligatoria."))
                .andExpect(jsonPath("$.errors.newPassword").value("La nueva contraseña es obligatoria."))
                .andExpect(jsonPath("$.errors.confirmPassword").exists());
        mockMvc.perform(putJson(ME + "/password", token, passwordBody("  ", "", " ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.currentPassword").exists());
        mockMvc.perform(putJson(ME + "/password", token,
                        passwordBody(PASSWORD, "A1a" + "x".repeat(70), "A1a" + "x".repeat(70))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.newPassword").exists());
    }
}
