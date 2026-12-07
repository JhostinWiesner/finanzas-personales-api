package com.icesi.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("OpenApiConfig: información, esquema bearerAuth y ProblemDetail en los errores")
class OpenApiConfigTest {

    private final OpenApiConfig config = new OpenApiConfig();

    private OpenAPI apiWithOperation(ApiResponses responses) {
        Operation operation = new Operation().responses(responses);
        return new OpenAPI().paths(new Paths().addPathItem("/rest/ejemplo", new PathItem().post(operation)));
    }

    private ApiResponses responses(String... codes) {
        ApiResponses responses = new ApiResponses();
        for (String code : codes) {
            responses.addApiResponse(code, new ApiResponse().description("Respuesta " + code));
        }
        return responses;
    }

    private ApiResponse response(OpenAPI api, String code) {
        return api.getPaths().get("/rest/ejemplo").getPost().getResponses().get(code);
    }

    @Test
    @DisplayName("CA-06: define el esquema bearerAuth como HTTP bearer con formato JWT")
    void definesBearerAuthScheme() {
        SecurityScheme scheme = config.openApi().getComponents().getSecuritySchemes().get("bearerAuth");

        assertNotNull(scheme);
        assertEquals(SecurityScheme.Type.HTTP, scheme.getType());
        assertEquals("bearer", scheme.getScheme());
        assertEquals("JWT", scheme.getBearerFormat());
    }

    @Test
    @DisplayName("RN-08: la información de la API trae título, descripción en español y versión")
    void definesApiInfo() {
        var info = config.openApi().getInfo();

        assertEquals("Squared² API", info.getTitle());
        assertTrue(info.getDescription().contains("Squared²"));
        assertEquals("1.0.0", info.getVersion());
        assertTrue(info.getDescription().contains("token JWT"));
        assertTrue(info.getDescription().contains("/rest/public/auth/login"));
    }

    @Test
    @DisplayName("CA-12 / RN-07: 400, 403, 404, 409 y 500 sin contenido reciben el esquema ProblemDetail")
    void addsProblemDetailToErrorResponses() {
        OpenAPI api = apiWithOperation(responses("201", "400", "401", "403", "404", "409", "500"));

        config.problemDetailCustomizer().customise(api);

        for (String code : new String[]{"400", "403", "404", "409", "500"}) {
            MediaType media = response(api, code).getContent().get("application/problem+json");
            assertNotNull(media, "falta ProblemDetail en " + code);
            assertEquals("#/components/schemas/ProblemDetail", media.getSchema().get$ref());
        }
        assertNotNull(api.getComponents().getSchemas().get("ProblemDetail"), "el esquema debe estar en components");
    }

    @Test
    @DisplayName("CA-12: no toca las respuestas de éxito ni el 401 (que no tiene cuerpo)")
    void leavesSuccessAndUnauthorizedAlone() {
        OpenAPI api = apiWithOperation(responses("200", "201", "204", "401"));

        config.problemDetailCustomizer().customise(api);

        for (String code : new String[]{"200", "201", "204", "401"}) {
            assertNull(response(api, code).getContent(), "no debe tener contenido el " + code);
        }
    }

    @Test
    @DisplayName("CA-12: reemplaza el contenido que springdoc genera en los errores (el esquema del éxito) por ProblemDetail")
    void replacesGeneratedContentInErrors() {
        ApiResponses responses = responses("201", "404");
        Content generated = new Content().addMediaType("*/*", new MediaType().schema(new StringSchema()));
        responses.get("201").setContent(generated);
        responses.get("404").setContent(generated);
        OpenAPI api = apiWithOperation(responses);

        config.problemDetailCustomizer().customise(api);

        Content notFound = response(api, "404").getContent();
        assertEquals(1, notFound.size());
        assertNotNull(notFound.get("application/problem+json"));
        assertNull(notFound.get("*/*"));
        assertNotNull(response(api, "201").getContent().get("*/*"), "el éxito conserva su contenido");
    }

    @Test
    @DisplayName("CA-12: quita el contenido generado del 401, salvo el que declara application/problem+json (el del login)")
    void removesGeneratedContentFromUnauthorizedExceptExplicitProblemDetail() {
        ApiResponses protectedEndpoint = responses("401");
        protectedEndpoint.get("401").setContent(new Content().addMediaType("*/*", new MediaType().schema(new StringSchema())));
        OpenAPI protectedApi = apiWithOperation(protectedEndpoint);

        ApiResponses login = responses("401");
        login.get("401").setContent(new Content().addMediaType("application/problem+json", new MediaType().schema(new StringSchema())));
        OpenAPI loginApi = apiWithOperation(login);

        config.problemDetailCustomizer().customise(protectedApi);
        config.problemDetailCustomizer().customise(loginApi);

        assertNull(response(protectedApi, "401").getContent());
        assertNotNull(response(loginApi, "401").getContent().get("application/problem+json"));
    }

    @Test
    @DisplayName("El personalizador tolera un descriptor sin rutas ni respuestas")
    void toleratesEmptyDescriptor() {
        OpenAPI withoutPaths = new OpenAPI();
        config.problemDetailCustomizer().customise(withoutPaths);
        assertNotNull(withoutPaths.getComponents());

        OpenAPI operationWithoutResponses = new OpenAPI()
                .paths(new Paths().addPathItem("/rest/ejemplo", new PathItem().get(new Operation())));
        config.problemDetailCustomizer().customise(operationWithoutResponses);
    }
}
