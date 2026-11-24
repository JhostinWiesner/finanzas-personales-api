package com.icesi.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * CORS de la API REST (feature {@code rest-cors}): solo {@code /rest/**}, con los origenes de
 * {@code app.cors.allowed-origins}, sin credenciales (el JWT viaja en el header {@code Authorization}).
 * Lo activa unicamente la cadena {@code @Order(1)} de {@link WebSecurityConfig}.
 */
@Configuration
public class CorsConfig {

    static final String REST_PATTERN = "/rest/**";

    /**
     * El nombre del bean no es {@code corsConfigurationSource}: Spring Security usa ese nombre como configuracion por
     * defecto de cualquier cadena que llame a {@code .cors()}, y aqui solo la cadena de la API debe usarlo.
     */
    @Bean
    CorsConfigurationSource restCorsConfigurationSource(@Value("${app.cors.allowed-origins}") String allowedOrigins) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(parseOrigins(allowedOrigins));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setExposedHeaders(List.of("Location"));
        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration(REST_PATTERN, configuration);
        return source;
    }

    /**
     * Separa por comas, recorta espacios y descarta las entradas vacias. Un valor nulo o vacio deja la lista vacia
     * (ningun origen permitido). Cualquier entrada con {@code *} hace fallar el arranque.
     */
    static List<String> parseOrigins(String raw) {
        if (raw == null) {
            return List.of();
        }
        List<String> origins = Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
        if (origins.stream().anyMatch(origin -> origin.contains("*"))) {
            throw new IllegalStateException("app.cors.allowed-origins no admite '*'; indica los origenes exactos");
        }
        return origins;
    }
}
