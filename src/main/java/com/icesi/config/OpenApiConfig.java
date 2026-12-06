package com.icesi.config;

import com.icesi.security.RequiresBaseCurrency;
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
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.ProblemDetail;

import java.util.List;

/** Configuración de la documentación Swagger de la API REST (springdoc). */
@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";

    private static final String PENDING_CURRENCY = "La cuenta todavía no ha elegido su moneda base";
    private static final String PROBLEM_JSON = "application/problem+json";
    private static final String PROBLEM_SCHEMA = "ProblemDetail";
    /** Errores que la API responde con cuerpo {@code ProblemDetail}; el 401 no se toca (ver {@link #problemDetailCustomizer}). */
    private static final List<String> PROBLEM_CODES = List.of("400", "403", "404", "409", "500");

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Finanzas Personales API")
                        .description("API REST de Finanzas Personales. "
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
     * Las operaciones financieras ({@link RequiresBaseCurrency}) responden 409 mientras la cuenta no tenga moneda
     * base. Se documenta aquí para no repetirlo en cada método; si ya tenían un 409, se completa su descripción.
     */
    @Bean
    public OperationCustomizer pendingCurrencyCustomizer() {
        return (operation, handlerMethod) -> {
            if (!handlerMethod.getBeanType().isAnnotationPresent(RequiresBaseCurrency.class)) {
                return operation;
            }
            ApiResponse conflict = operation.getResponses().get("409");
            if (conflict == null) {
                operation.getResponses().addApiResponse("409", new ApiResponse().description(PENDING_CURRENCY));
            } else {
                conflict.setDescription(conflict.getDescription() + ". " + PENDING_CURRENCY);
            }
            return operation;
        };
    }

    /**
     * Springdoc rellena toda {@code @ApiResponse} sin contenido con el esquema de retorno del método, incluso en los
     * errores (un 404 aparecería con el esquema del éxito). Este personalizador lo corrige para no repetir el contenido
     * en cada anotación: las respuestas 400, 403, 404, 409 y 500 pasan a {@code ProblemDetail}, y el 401 queda sin
     * contenido porque lo responde el punto de entrada de seguridad sin cuerpo. Solo se conserva el 401 que declara
     * {@code application/problem+json} de forma explícita (el del login).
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
                    if (response != null) {
                        response.setContent(new Content().addMediaType(PROBLEM_JSON,
                                new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + PROBLEM_SCHEMA))));
                    }
                }
                ApiResponse unauthorized = operation.getResponses().get("401");
                if (unauthorized != null && unauthorized.getContent() != null
                        && !unauthorized.getContent().containsKey(PROBLEM_JSON)) {
                    unauthorized.setContent(null);
                }
            }));
        };
    }
}
