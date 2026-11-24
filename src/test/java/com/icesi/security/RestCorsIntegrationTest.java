package com.icesi.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** CORS de la cadena {@code /rest/**} con el origen por defecto ({@code http://localhost:5173}). */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("CORS en /rest/** (preflight, peticiones reales y rutas fuera de la API)")
class RestCorsIntegrationTest {

    private static final String ALLOWED = "http://localhost:5173";
    private static final String NOT_ALLOWED = "http://evil.example";
    private static final String ACAO = HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN;
    private static final String ACAC = HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS;

    @Autowired
    private MockMvc mockMvc;

    @Value("${app.jwt.secret}")
    private String secret;

    private MockHttpServletRequestBuilder preflight(String path, String origin, String method, String headers) {
        MockHttpServletRequestBuilder request = options(path)
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method);
        return headers == null ? request : request.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, headers);
    }

    private String bearer(String email) {
        return "Bearer " + TestTokens.forEmail(secret, email);
    }

    // ---------- HU-01: preflight desde el origen permitido ----------

    @Test
    @DisplayName("CA-01 / CA-09 / CA-13 / CA-22: el preflight del origen por defecto responde 200 sin token, con origen, métodos y headers")
    void allowedPreflightWithoutToken() throws Exception {
        mockMvc.perform(preflight("/rest/accounts", ALLOWED, "POST", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(ACAO, ALLOWED))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS,
                        containsString("DELETE")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("PATCH")))
                .andExpect(result -> {
                    String allowHeaders = result.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS);
                    assertTrue(allowHeaders != null && allowHeaders.toLowerCase().contains("authorization")
                            && allowHeaders.toLowerCase().contains("content-type"), "headers: " + allowHeaders);
                })
                .andExpect(header().doesNotExist(ACAC));
    }

    @ParameterizedTest(name = "preflight de {0}")
    @ValueSource(strings = {"GET", "POST", "PUT", "PATCH", "DELETE"})
    @DisplayName("CA-02: el preflight se acepta para GET, POST, PUT, PATCH y DELETE")
    void allowedMethods(String method) throws Exception {
        mockMvc.perform(preflight("/rest/accounts", ALLOWED, method, "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(ACAO, ALLOWED));
    }

    @Test
    @DisplayName("CA-03: el preflight de una ruta pública y el de una protegida responden igual, sin token")
    void preflightIsTheSameForPublicAndProtectedPaths() throws Exception {
        for (String path : new String[]{"/rest/public/auth/login", "/rest/accounts"}) {
            mockMvc.perform(preflight(path, ALLOWED, "POST", "authorization,content-type"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(ACAO, ALLOWED));
        }
    }

    @Test
    @DisplayName("CA-04: un preflight con un método fuera de la lista responde 403 y sin Access-Control-Allow-Origin")
    void preflightWithDisallowedMethod() throws Exception {
        mockMvc.perform(preflight("/rest/accounts", ALLOWED, "TRACE", "authorization"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(ACAO));
    }

    @Test
    @DisplayName("CA-04: un preflight que pide solo un header fuera de la lista responde 403 y sin Access-Control-Allow-Origin")
    void preflightWithDisallowedHeader() throws Exception {
        mockMvc.perform(preflight("/rest/accounts", ALLOWED, "GET", "x-custom"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(ACAO));
    }

    @Test
    @DisplayName("CA-04: si mezcla un header permitido con uno ajeno, Spring responde 200 pero no autoriza el ajeno (el navegador lo bloquea)")
    void preflightWithMixedHeadersDoesNotAuthorizeTheForeignOne() throws Exception {
        mockMvc.perform(preflight("/rest/accounts", ALLOWED, "GET", "authorization,x-custom"))
                .andExpect(result -> {
                    String allowHeaders = result.getResponse().getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS);
                    assertTrue(allowHeaders != null && allowHeaders.toLowerCase().contains("authorization"),
                            "headers: " + allowHeaders);
                    assertFalse(allowHeaders.toLowerCase().contains("x-custom"), "headers: " + allowHeaders);
                });
    }

    // ---------- HU-02: peticiones reales desde el origen permitido ----------

    @Test
    @DisplayName("CA-05 / CA-09: una petición real con token trae la respuesta normal y las cabeceras CORS, sin credenciales")
    void realRequestWithToken() throws Exception {
        mockMvc.perform(get("/rest/accounts")
                        .header(HttpHeaders.ORIGIN, ALLOWED)
                        .header(HttpHeaders.AUTHORIZATION, bearer("laura.perez@icesi.edu.co")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(header().string(ACAO, ALLOWED))
                .andExpect(header().stringValues(HttpHeaders.VARY, hasItem(HttpHeaders.ORIGIN)))
                .andExpect(header().doesNotExist(ACAC));
    }

    @Test
    @DisplayName("CA-06: un 401 por falta de token también lleva Access-Control-Allow-Origin")
    void unauthorizedResponseCarriesCorsHeaders() throws Exception {
        mockMvc.perform(get("/rest/accounts").header(HttpHeaders.ORIGIN, ALLOWED))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(ACAO, ALLOWED));
    }

    @Test
    @DisplayName("CA-07: un 403 por falta de permiso también lleva Access-Control-Allow-Origin")
    void forbiddenResponseCarriesCorsHeaders() throws Exception {
        mockMvc.perform(post("/rest/currencies")
                        .header(HttpHeaders.ORIGIN, ALLOWED)
                        .header(HttpHeaders.AUTHORIZATION, bearer("laura.perez@icesi.edu.co"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"qqa\", \"name\": \"Moneda de prueba\", \"symbol\": \"Q\"}"))
                .andExpect(status().isForbidden())
                .andExpect(header().string(ACAO, ALLOWED));
    }

    @Test
    @DisplayName("CA-08: el login desde el origen permitido devuelve el token y Access-Control-Allow-Origin")
    void loginFromAllowedOrigin() throws Exception {
        mockMvc.perform(post("/rest/public/auth/login")
                        .header(HttpHeaders.ORIGIN, ALLOWED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"admin.sistema@icesi.edu.co\", \"password\": \"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(header().string(ACAO, ALLOWED));
    }

    @Test
    @Transactional
    @DisplayName("CA-18 / RN-10: un 201 expone el header Location al origen permitido")
    void createdResponseExposesLocation() throws Exception {
        mockMvc.perform(post("/rest/currencies")
                        .header(HttpHeaders.ORIGIN, ALLOWED)
                        .header(HttpHeaders.AUTHORIZATION, bearer("admin.sistema@icesi.edu.co"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"qqb\", \"name\": \"Moneda de prueba\", \"symbol\": \"Q\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(header().string(ACAO, ALLOWED))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, containsString("Location")));
    }

    // ---------- HU-03: orígenes no permitidos ----------

    @Test
    @DisplayName("CA-10: el preflight de un origen no permitido responde 403 y sin Access-Control-Allow-Origin")
    void preflightFromNotAllowedOrigin() throws Exception {
        mockMvc.perform(preflight("/rest/accounts", NOT_ALLOWED, "GET", "authorization"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(ACAO));
    }

    @Test
    @DisplayName("CA-11: una petición real de un origen no permitido responde 403 y sin Access-Control-Allow-Origin")
    void realRequestFromNotAllowedOrigin() throws Exception {
        mockMvc.perform(get("/rest/accounts")
                        .header(HttpHeaders.ORIGIN, NOT_ALLOWED)
                        .header(HttpHeaders.AUTHORIZATION, bearer("laura.perez@icesi.edu.co")))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(ACAO));
    }

    @Test
    @DisplayName("CA-12: sin cabecera Origin (Postman, curl, Newman) la API funciona como antes y no agrega cabeceras CORS")
    void requestsWithoutOriginAreUnchanged() throws Exception {
        mockMvc.perform(get("/rest/accounts").header(HttpHeaders.AUTHORIZATION, bearer("laura.perez@icesi.edu.co")))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(ACAO));
        mockMvc.perform(get("/rest/accounts"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(ACAO));
    }

    // ---------- HU-05: fuera de /rest/** ----------

    @Test
    @DisplayName("CA-16 / RN-01: /mvc/** y la documentación (@Order(3)) no reciben cabeceras CORS")
    void routesOutsideRestAreUnchanged() throws Exception {
        for (String path : new String[]{"/mvc/admin/users", "/v3/api-docs"}) {
            ResultActions result = mockMvc.perform(preflight(path, ALLOWED, "GET", "authorization"));
            assertFalse(result.andReturn().getResponse().containsHeader(ACAO), path);
        }
    }
}
