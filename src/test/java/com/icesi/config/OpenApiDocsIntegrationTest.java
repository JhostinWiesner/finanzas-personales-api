package com.icesi.config;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas del descriptor OpenAPI y de la interfaz de documentación.
 *
 * <p>La tabla {@link #expected()} lista las operaciones anotadas: las 93 de diecisiete controladores (las 33 de A,
 * las 24 de movimientos, recurrentes, presupuestos y reportes de B y las 36 de deudas, abonos, planes,
 * participantes y aportes de C).
 * Si se incorpora otro controlador REST, debe anotarse y añadir sus operaciones a esta tabla, sus etiquetas
 * y los totales de {@link #documentedOperationsAreAllThoseOfTheAnnotatedControllers}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Documentación Swagger: descriptor, interfaz y acceso público")
class OpenApiDocsIntegrationTest {

    private static final String API_DOCS = "/v3/api-docs";

    @Autowired
    private MockMvc mockMvc;

    private Set<String> documentedPaths() throws Exception {
        String body = mockMvc.perform(get(API_DOCS)).andReturn().getResponse().getContentAsString();
        Map<String, Object> paths = JsonPath.read(body, "$.paths");
        return paths.keySet();
    }

    @Test
    @DisplayName("CA-01: GET /v3/api-docs sin token responde 200 con el descriptor")
    void apiDocsIsPublic() throws Exception {
        mockMvc.perform(get(API_DOCS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.paths").isMap());
    }

    @Test
    @DisplayName("CA-02: /swagger-ui.html sin token redirige a la interfaz y esta carga")
    void swaggerUiIsPublic() throws Exception {
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/swagger-ui/index.html*"));
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("CA-03 / RN-02: el descriptor solo publica rutas /rest/** (ninguna del MVC ni de la consola H2)")
    void onlyRestPathsAreDocumented() throws Exception {
        Set<String> paths = documentedPaths();

        assertFalse(paths.isEmpty(), "el descriptor debe tener rutas");
        assertTrue(paths.stream().allMatch(path -> path.startsWith("/rest/")),
                "todas las rutas deben empezar con /rest/: " + paths);
        assertTrue(paths.stream().noneMatch(path -> path.startsWith("/mvc") || path.startsWith("/h2-console")),
                "no debe aparecer el MVC ni la consola H2: " + paths);
    }

    @Test
    @DisplayName("CA-06 / RN-05: el descriptor declara el esquema bearerAuth (HTTP bearer, JWT)")
    void declaresBearerAuthScheme() throws Exception {
        mockMvc.perform(get(API_DOCS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"));
    }

    @Test
    @DisplayName("RN-08: el descriptor trae título, versión y descripción de la API en español")
    void declaresApiInfo() throws Exception {
        mockMvc.perform(get(API_DOCS))
                .andExpect(jsonPath("$.info.title").value("Finanzas Personales API"))
                .andExpect(jsonPath("$.info.version").value("1.0.0"))
                .andExpect(jsonPath("$.info.description").value(org.hamcrest.Matchers.containsString("token JWT")));
    }

    @Test
    @DisplayName("RN-07: el esquema ProblemDetail está disponible en el descriptor")
    void problemDetailSchemaIsPublished() throws Exception {
        mockMvc.perform(get(API_DOCS))
                .andExpect(jsonPath("$.components.schemas.ProblemDetail").exists());
    }

    @Test
    @DisplayName("CA-08 / RN-06: la configuración de la interfaz conserva la autorización al recargar")
    void authorizationIsPersisted() throws Exception {
        mockMvc.perform(get(API_DOCS + "/swagger-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persistAuthorization").value(true));
    }

    // ------------------------------------------------------------------ operaciones anotadas
    // Cada tarea de anotación agrega las filas de su controlador: verbo, ruta, si es protegida y el
    // conjunto exacto de códigos de respuesta que debe documentar (CA-13).

    /** Operación que debe estar documentada. */
    record Op(String method, String path, boolean secured, Set<String> codes) {
        @Override
        public String toString() {
            return method + " " + path;
        }
    }

    /** El 401 de estos endpoints lo responde RestExceptionHandler con cuerpo; el resto, el punto de entrada sin cuerpo. */
    private static final Set<String> UNAUTHORIZED_WITH_BODY = Set.of("POST /rest/public/auth/login");

    private static final List<String> PROBLEM_CODES = List.of("400", "403", "404", "409");

    private static Op op(String method, String path, boolean secured, String... codes) {
        return new Op(method, path, secured, new LinkedHashSet<>(List.of(codes)));
    }

    static List<Op> expected() {
        List<Op> ops = new ArrayList<>();
        // <expected-rows>
        ops.add(op("POST", "/rest/public/auth/login", false, "200", "400", "401"));
        ops.add(op("POST", "/rest/public/auth/register", false, "201", "400", "404", "409"));
        ops.add(op("GET", "/rest/public/currencies", false, "200"));
        ops.add(op("GET", "/rest/public/currencies/{code}", false, "200", "404"));
        ops.add(op("GET", "/rest/public/academic-programs", false, "200"));
        ops.add(op("GET", "/rest/public/academic-programs/{id}", false, "200", "400", "404"));
        ops.add(op("GET", "/rest/me", true, "200", "401"));
        ops.add(op("PUT", "/rest/me", true, "200", "400", "401"));
        ops.add(op("PUT", "/rest/me/settings", true, "200", "400", "401", "404"));
        ops.add(op("PUT", "/rest/me/password", true, "204", "400", "401"));
        ops.add(op("GET", "/rest/account-types", true, "200", "401", "403"));
        ops.add(op("GET", "/rest/account-types/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("POST", "/rest/account-types", true, "201", "400", "401", "403", "409"));
        ops.add(op("PUT", "/rest/account-types/{id}", true, "200", "400", "401", "403", "404", "409"));
        ops.add(op("DELETE", "/rest/account-types/{id}", true, "204", "400", "401", "403", "404", "409"));
        ops.add(op("GET", "/rest/categories", true, "200", "400", "401", "403"));
        ops.add(op("GET", "/rest/categories/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("POST", "/rest/categories", true, "201", "400", "401", "403", "409"));
        ops.add(op("PUT", "/rest/categories/{id}", true, "200", "400", "401", "403", "404", "409"));
        ops.add(op("DELETE", "/rest/categories/{id}", true, "204", "400", "401", "403", "404", "409"));
        ops.add(op("GET", "/rest/accounts", true, "200", "400", "401", "403"));
        ops.add(op("GET", "/rest/accounts/balance", true, "200", "401", "403"));
        ops.add(op("GET", "/rest/accounts/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("POST", "/rest/accounts", true, "201", "400", "401", "403", "404"));
        ops.add(op("PUT", "/rest/accounts/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("DELETE", "/rest/accounts/{id}", true, "204", "400", "401", "403", "404", "409"));
        ops.add(op("GET", "/rest/accounts/{id}/balance", true, "200", "400", "401", "403", "404"));
        ops.add(op("POST", "/rest/currencies", true, "201", "400", "401", "403", "409"));
        ops.add(op("PUT", "/rest/currencies/{code}", true, "200", "400", "401", "403", "404"));
        ops.add(op("DELETE", "/rest/currencies/{code}", true, "204", "401", "403", "404", "409"));
        ops.add(op("POST", "/rest/academic-programs", true, "201", "400", "401", "403", "409"));
        ops.add(op("PUT", "/rest/academic-programs/{id}", true, "200", "400", "401", "403", "404", "409"));
        ops.add(op("DELETE", "/rest/academic-programs/{id}", true, "204", "400", "401", "403", "404", "409"));
        ops.add(op("GET", "/rest/transactions", true, "200", "400", "401", "403"));
        ops.add(op("GET", "/rest/transactions/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("POST", "/rest/transactions", true, "201", "400", "401", "403", "404"));
        ops.add(op("PUT", "/rest/transactions/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("DELETE", "/rest/transactions/{id}", true, "204", "400", "401", "403", "404"));
        ops.add(op("GET", "/rest/recurring-transactions", true, "200", "400", "401", "403"));
        ops.add(op("GET", "/rest/recurring-transactions/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("POST", "/rest/recurring-transactions", true, "201", "400", "401", "403", "404"));
        ops.add(op("PUT", "/rest/recurring-transactions/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("DELETE", "/rest/recurring-transactions/{id}", true, "204", "400", "401", "403", "404", "409"));
        ops.add(op("POST", "/rest/recurring-transactions/{id}/confirm", true, "201", "400", "401", "403", "404", "409"));
        ops.add(op("GET", "/rest/budgets", true, "200", "400", "401", "403"));
        ops.add(op("GET", "/rest/budgets/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("POST", "/rest/budgets", true, "201", "400", "401", "403", "404", "409"));
        ops.add(op("PUT", "/rest/budgets/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("DELETE", "/rest/budgets/{id}", true, "204", "400", "401", "403", "404"));
        ops.add(op("GET", "/rest/budgets/{id}/execution", true, "200", "400", "401", "403", "404"));
        ops.add(op("GET", "/rest/budgets/execution", true, "200", "400", "401", "403"));
        ops.add(op("GET", "/rest/budgets/suggestions", true, "200", "400", "401", "403"));
        ops.add(op("POST", "/rest/budgets/suggestions/confirm", true, "201", "400", "401", "403", "404", "409"));
        ops.add(op("GET", "/rest/reports/monthly-summary", true, "200", "401", "403"));
        ops.add(op("GET", "/rest/reports/expenses-by-category", true, "200", "400", "401", "403"));
        ops.add(op("GET", "/rest/reports/income-vs-expenses", true, "200", "400", "401", "403"));
        ops.add(op("GET", "/rest/reports/savings-evolution", true, "200", "400", "401", "403"));
        // M5: deudas y abonos de deudas
        ops.add(op("GET", "/rest/debts/summary", true, "200", "401", "403", "404"));
        ops.add(op("GET", "/rest/debts", true, "200", "401", "403"));
        ops.add(op("GET", "/rest/debts/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("POST", "/rest/debts", true, "201", "400", "401", "403", "404"));
        ops.add(op("PUT", "/rest/debts/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("DELETE", "/rest/debts/{id}", true, "204", "400", "401", "403", "404", "409"));
        ops.add(op("GET", "/rest/debts/{id}/balance", true, "200", "400", "401", "403", "404"));
        ops.add(op("GET", "/rest/debts/{debtId}/payments", true, "200", "400", "401", "403", "404"));
        ops.add(op("GET", "/rest/debts/{debtId}/payments/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("POST", "/rest/debts/{debtId}/payments", true, "201", "400", "401", "403", "404"));
        ops.add(op("PUT", "/rest/debts/{debtId}/payments/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("DELETE", "/rest/debts/{debtId}/payments/{id}", true, "204", "400", "401", "403", "404"));
        // M6: planes de ahorro, participantes y aportes
        ops.add(op("GET", "/rest/savings-plans", true, "200", "401", "403"));
        ops.add(op("GET", "/rest/savings-plans/{planId}", true, "200", "400", "401", "403", "404"));
        ops.add(op("POST", "/rest/savings-plans", true, "201", "400", "401", "403", "404"));
        ops.add(op("PUT", "/rest/savings-plans/{planId}", true, "200", "400", "401", "403", "404"));
        ops.add(op("DELETE", "/rest/savings-plans/{planId}", true, "204", "400", "401", "403", "404", "409"));
        ops.add(op("GET", "/rest/savings-plans/{planId}/progress", true, "200", "400", "401", "403", "404"));
        ops.add(op("PATCH", "/rest/savings-plans/{planId}/close", true, "200", "400", "401", "403", "404"));
        ops.add(op("PATCH", "/rest/savings-plans/{planId}/archive", true, "200", "400", "401", "403", "404"));
        ops.add(op("GET", "/rest/savings-plans/invitations", true, "200", "401", "403"));
        ops.add(op("GET", "/rest/savings-plans/{planId}/participants", true, "200", "400", "401", "403", "404"));
        ops.add(op("GET", "/rest/savings-plans/{planId}/participants/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("POST", "/rest/savings-plans/{planId}/participants", true, "200", "201", "400", "401", "403", "404", "409"));
        ops.add(op("PUT", "/rest/savings-plans/{planId}/participants/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("PATCH", "/rest/savings-plans/{planId}/participants/me/accept", true, "200", "400", "401", "403", "404"));
        ops.add(op("PATCH", "/rest/savings-plans/{planId}/participants/me/reject", true, "200", "400", "401", "403", "404"));
        ops.add(op("PATCH", "/rest/savings-plans/{planId}/participants/me/withdraw", true, "200", "400", "401", "403", "404"));
        ops.add(op("PATCH", "/rest/savings-plans/{planId}/participants/{id}/withdraw", true, "200", "400", "401", "403", "404"));
        ops.add(op("DELETE", "/rest/savings-plans/{planId}/participants/{id}", true, "204", "400", "401", "403", "404"));
        ops.add(op("GET", "/rest/savings-plans/{planId}/contributions", true, "200", "400", "401", "403", "404"));
        ops.add(op("GET", "/rest/savings-plans/{planId}/contributions/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("POST", "/rest/savings-plans/{planId}/contributions", true, "201", "400", "401", "403", "404"));
        ops.add(op("PUT", "/rest/savings-plans/{planId}/contributions/{id}", true, "200", "400", "401", "403", "404"));
        ops.add(op("PATCH", "/rest/savings-plans/{planId}/contributions/{id}/withdraw", true, "200", "400", "401", "403", "404"));
        ops.add(op("DELETE", "/rest/savings-plans/{planId}/contributions/{id}", true, "204", "400", "401", "403", "404"));
        // </expected-rows>
        return ops;
    }

    static Stream<Op> expectedOperations() {
        return expected().stream();
    }

    private Map<String, Object> descriptor() throws Exception {
        String body = mockMvc.perform(get(API_DOCS)).andReturn().getResponse().getContentAsString();
        return JsonPath.parse(body).read("$");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> operationOf(Op op) throws Exception {
        Map<String, Object> paths = (Map<String, Object>) descriptor().get("paths");
        Map<String, Object> item = (Map<String, Object>) paths.get(op.path());
        assertNotNull(item, "falta la ruta " + op.path());
        Map<String, Object> operation = (Map<String, Object>) item.get(op.method().toLowerCase(Locale.ROOT));
        assertNotNull(operation, "falta la operación " + op);
        return operation;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> responsesOf(Op op) throws Exception {
        return (Map<String, Object>) operationOf(op).get("responses");
    }

    /** Etiquetas (una por controlador anotado: doce de A y B, cinco de C) con las que debe aparecer cada grupo en la interfaz. */
    private static final Set<String> EXPECTED_TAGS = Set.of(
            "Autenticación", "Catálogos públicos", "Perfil propio", "Tipos de cuenta",
            "Cuentas financieras", "Categorías", "Monedas", "Programas académicos",
            "Movimientos", "Movimientos recurrentes", "Presupuestos", "Reportes",
            "Deudas", "Abonos de deudas", "Planes de ahorro", "Participantes de planes", "Aportes de planes");

    @Test
    @DisplayName("CA-01 / CA-03 / CA-32: las 93 operaciones de los diecisiete controladores anotados están en el descriptor (87 protegidas y 6 públicas)")
    void documentedOperationsAreAllThoseOfTheAnnotatedControllers() throws Exception {
        List<Op> operations = expected();
        assertEquals(93, operations.size(), "operaciones esperadas");
        assertEquals(87, operations.stream().filter(Op::secured).count(), "operaciones protegidas");
        assertEquals(6, operations.stream().filter(op -> !op.secured()).count(), "operaciones públicas");
        assertEquals(93, operations.stream().map(Op::toString).distinct().count(), "no debe haber filas repetidas");
        for (Op operation : operations) {
            operationOf(operation);
        }
    }

    @Test
    @DisplayName("CA-04 / CA-37: el descriptor declara las diecisiete etiquetas, cada una con descripción en español")
    @SuppressWarnings("unchecked")
    void describesTheSeventeenControllerGroups() throws Exception {
        List<Map<String, Object>> tags = (List<Map<String, Object>>) descriptor().get("tags");

        assertEquals(EXPECTED_TAGS, tags.stream().map(tag -> (String) tag.get("name")).collect(java.util.stream.Collectors.toSet()));
        for (Map<String, Object> tag : tags) {
            assertTrue(tag.get("description") instanceof String text && !text.isBlank(),
                    "la etiqueta " + tag.get("name") + " debe tener descripción");
        }
        Set<String> usedTags = new java.util.HashSet<>();
        for (Op operation : expected()) {
            usedTags.addAll((List<String>) operationOf(operation).get("tags"));
        }
        assertEquals(EXPECTED_TAGS, usedTags, "cada etiqueta debe estar en uso y no sobrar ninguna");
    }

    @Test
    @DisplayName("CA-07: son públicas exactamente las operaciones que cuelgan de /rest/public/**")
    void publicOperationsAreExactlyThoseUnderRestPublic() {
        for (Op operation : expected()) {
            assertEquals(!operation.path().startsWith("/rest/public/"), operation.secured(),
                    operation + " debe ser " + (operation.path().startsWith("/rest/public/") ? "pública" : "protegida"));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("expectedOperations")
    @DisplayName("CA-10: cada operación anotada tiene un resumen en español")
    void everyOperationHasASummary(Op op) throws Exception {
        Object summary = operationOf(op).get("summary");
        assertTrue(summary instanceof String text && !text.isBlank(), "falta el resumen de " + op);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("expectedOperations")
    @DisplayName("CA-11 / CA-13: cada operación documenta exactamente los códigos de respuesta que la API devuelve")
    void everyOperationDocumentsExactlyItsCodes(Op op) throws Exception {
        assertEquals(op.codes(), responsesOf(op).keySet(), "códigos documentados de " + op);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("expectedOperations")
    @DisplayName("CA-07: las operaciones protegidas exigen bearerAuth y las públicas no declaran seguridad")
    void securityRequirementMatchesAccess(Op op) throws Exception {
        Object security = operationOf(op).get("security");
        if (op.secured()) {
            assertTrue(security instanceof List<?> list && list.stream()
                            .anyMatch(entry -> entry instanceof Map<?, ?> map && map.containsKey("bearerAuth")),
                    op + " debe exigir bearerAuth");
        } else {
            assertTrue(security == null || (security instanceof List<?> list && list.isEmpty()),
                    op + " es público y no debe declarar seguridad");
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("expectedOperations")
    @DisplayName("CA-12: los errores con cuerpo usan ProblemDetail y el 401 de un endpoint protegido no tiene cuerpo")
    @SuppressWarnings("unchecked")
    void errorResponsesUseProblemDetail(Op op) throws Exception {
        Map<String, Object> responses = responsesOf(op);
        for (String code : PROBLEM_CODES) {
            if (responses.containsKey(code)) {
                Map<String, Object> content = (Map<String, Object>) ((Map<String, Object>) responses.get(code)).get("content");
                assertNotNull(content, op + " " + code + " debe tener cuerpo ProblemDetail");
                Map<String, Object> media = (Map<String, Object>) content.get("application/problem+json");
                assertNotNull(media, op + " " + code + " debe responder application/problem+json");
                assertTrue(String.valueOf(((Map<String, Object>) media.get("schema")).get("$ref")).endsWith("/ProblemDetail"),
                        op + " " + code + " debe referir el esquema ProblemDetail");
            }
        }
        if (responses.containsKey("401")) {
            Object content = ((Map<String, Object>) responses.get("401")).get("content");
            if (UNAUTHORIZED_WITH_BODY.contains(op.toString())) {
                assertNotNull(content, op + " 401 debe tener cuerpo ProblemDetail");
            } else {
                assertTrue(content == null, op + " 401 no debe tener cuerpo");
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("expectedOperations")
    @DisplayName("CA-11: las respuestas de éxito con cuerpo declaran su esquema (el 204 no tiene cuerpo)")
    @SuppressWarnings("unchecked")
    void successResponsesDescribeTheirBody(Op op) throws Exception {
        Map<String, Object> responses = responsesOf(op);
        for (String code : op.codes()) {
            if (code.startsWith("2")) {
                Object content = ((Map<String, Object>) responses.get(code)).get("content");
                if ("204".equals(code)) {
                    assertTrue(content == null, op + " 204 no debe tener cuerpo");
                } else {
                    assertTrue(content instanceof Map<?, ?> map && !map.isEmpty(), op + " " + code + " debe declarar su cuerpo");
                }
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("expectedOperations")
    @DisplayName("El usuario autenticado es un dato interno: ninguna operación lo muestra como parámetro")
    @SuppressWarnings("unchecked")
    void authenticatedPrincipalIsNotAParameter(Op op) throws Exception {
        List<Map<String, Object>> parameters = (List<Map<String, Object>>) operationOf(op).get("parameters");
        if (parameters != null) {
            for (Map<String, Object> parameter : parameters) {
                String name = String.valueOf(parameter.get("name")).toLowerCase(Locale.ROOT);
                assertFalse(name.equals("user") || name.contains("securityuser") || name.equals("principal"),
                        op + " no debe exponer el usuario autenticado: " + parameter);
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("expectedOperations")
    @DisplayName("CA-04: cada operación pertenece a un grupo con nombre y descripción en español")
    @SuppressWarnings("unchecked")
    void everyOperationHasADescribedTag(Op op) throws Exception {
        List<String> tags = (List<String>) operationOf(op).get("tags");
        assertTrue(tags != null && !tags.isEmpty(), op + " debe tener etiqueta");
        List<Map<String, Object>> declared = (List<Map<String, Object>>) descriptor().get("tags");
        for (String tag : tags) {
            Object description = declared.stream().filter(t -> tag.equals(t.get("name"))).findFirst()
                    .map(t -> t.get("description")).orElse(null);
            assertTrue(description instanceof String text && !text.isBlank(), "la etiqueta " + tag + " debe tener descripción");
        }
    }

    @Test
    @DisplayName("CA-38: el listado de movimientos muestra page, size y sort como parámetros de consulta y no un objeto Pageable")
    @SuppressWarnings("unchecked")
    void transactionListShowsPaginationParameters() throws Exception {
        List<Map<String, Object>> parameters =
                (List<Map<String, Object>>) operationOf(op("GET", "/rest/transactions", true)).get("parameters");

        assertNotNull(parameters, "el listado debe documentar sus parámetros");
        Set<String> names = parameters.stream().map(parameter -> String.valueOf(parameter.get("name")))
                .collect(java.util.stream.Collectors.toSet());
        assertTrue(names.containsAll(Set.of("page", "size", "sort")), "faltan parámetros de paginación: " + names);
        assertFalse(names.contains("pageable"), "no debe mostrarse un objeto pageable: " + names);
        for (Map<String, Object> parameter : parameters) {
            if (Set.of("page", "size", "sort").contains(String.valueOf(parameter.get("name")))) {
                assertEquals("query", parameter.get("in"), "el parámetro " + parameter.get("name") + " va en la consulta");
            }
        }
    }
}
