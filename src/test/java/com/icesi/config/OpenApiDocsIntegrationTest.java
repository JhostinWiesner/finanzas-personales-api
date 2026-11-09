package com.icesi.config;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
}
