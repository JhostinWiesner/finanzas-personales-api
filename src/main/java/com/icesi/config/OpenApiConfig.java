package com.icesi.config;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.converter.ResolvedSchema;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ProblemDetail;

import java.util.List;

/** Configuración de la documentación Swagger de la API REST (springdoc). */
@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";

    private static final String PROBLEM_JSON = "application/problem+json";
    private static final String PROBLEM_SCHEMA = "ProblemDetail";
    /** Errores que la API responde con cuerpo {@code ProblemDetail}; el 401 no se toca (ver {@link #problemDetailCustomizer}). */
    private static final List<String> PROBLEM_CODES = List.of("400", "403", "404", "409", "500");

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Finanzas Personales API")
                        .description("API REST de Finanzas Personales (Universidad Icesi). "
                                + "Los endpoints protegidos exigen un token JWT: se obtiene en "
                                + "`POST /rest/public/auth/login` y se envía en el encabezado "
                                + "`Authorization: Bearer <token>`. Los errores usan el formato `ProblemDetail` (RFC 9457).")
                        .version("1.0.0"))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }

    /**
     * Agrega el esquema {@code ProblemDetail} a las respuestas de error (400, 403, 404, 409 y 500) que no declaren
     * contenido, para no repetirlo en cada {@code @ApiResponse}. El 401 queda sin contenido: lo responde el punto de
     * entrada de seguridad sin cuerpo; el del login declara su {@code ProblemDetail} de forma explícita.
     */
    @Bean
    public OpenApiCustomizer problemDetailCustomizer() {
        return openApi -> {
            ResolvedSchema resolved = ModelConverters.getInstance().readAllAsResolvedSchema(ProblemDetail.class);
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            if (resolved.referencedSchemas != null && !resolved.referencedSchemas.isEmpty()) {
                resolved.referencedSchemas.forEach(openApi.getComponents()::addSchemas);
            }
            if (openApi.getComponents().getSchemas() == null
                    || !openApi.getComponents().getSchemas().containsKey(PROBLEM_SCHEMA)) {
                openApi.getComponents().addSchemas(PROBLEM_SCHEMA, resolved.schema);
            }
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().values().forEach(pathItem -> pathItem.readOperations().forEach(operation -> {
                if (operation.getResponses() == null) {
                    return;
                }
                for (String code : PROBLEM_CODES) {
                    ApiResponse response = operation.getResponses().get(code);
                    if (response != null && (response.getContent() == null || response.getContent().isEmpty())) {
                        response.setContent(new Content().addMediaType(PROBLEM_JSON,
                                new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM_SCHEMA))));
                    }
                }
            }));
        };
    }
}
