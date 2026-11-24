package com.icesi.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("CorsConfig: orígenes permitidos y configuración de CORS de /rest/**")
class CorsConfigTest {

    private static final String VITE = "http://localhost:5173";

    private final CorsConfig corsConfig = new CorsConfig();

    private CorsConfiguration configurationFor(String origins, String path) {
        CorsConfigurationSource source = corsConfig.restCorsConfigurationSource(origins);
        return source.getCorsConfiguration(new MockHttpServletRequest("GET", path));
    }

    // ---------- parseOrigins ----------

    @Test
    @DisplayName("CA-14 / CA-19: separa por comas y recorta los espacios")
    void parsesCommaSeparatedOriginsTrimmingSpaces() {
        assertEquals(List.of("http://a.com", "http://b.com"), CorsConfig.parseOrigins("http://a.com, http://b.com"));
    }

    @Test
    @DisplayName("CA-19: descarta las entradas vacías")
    void discardsEmptyEntries() {
        assertEquals(List.of("http://a.com"), CorsConfig.parseOrigins("http://a.com,,  ,"));
    }

    @Test
    @DisplayName("CA-20: nulo, vacío o en blanco dejan la lista vacía")
    void nullEmptyOrBlankMeansNoOrigins() {
        assertTrue(CorsConfig.parseOrigins(null).isEmpty());
        assertTrue(CorsConfig.parseOrigins("").isEmpty());
        assertTrue(CorsConfig.parseOrigins("   ").isEmpty());
    }

    @Test
    @DisplayName("CA-21 / RN-02: un «*» solo, junto a otro origen o dentro de un patrón hace fallar el arranque")
    void wildcardIsRejected() {
        for (String raw : List.of("*", "http://a.com,*", "https://*.ejemplo.com")) {
            IllegalStateException error = assertThrows(IllegalStateException.class, () -> CorsConfig.parseOrigins(raw), raw);
            assertTrue(error.getMessage().contains("app.cors.allowed-origins"));
            assertTrue(error.getMessage().contains("'*'"));
        }
    }

    @Test
    @DisplayName("CA-21: el bean no se crea con un «*» en los orígenes")
    void beanFailsWithWildcard() {
        assertThrows(IllegalStateException.class, () -> corsConfig.restCorsConfigurationSource("*"));
    }

    // ---------- configuración del bean ----------

    @Test
    @DisplayName("RN-03 / RN-04 / RN-05 / RN-10 / RN-11 / CA-09: métodos, headers, Location expuesto, sin credenciales y sin max-age")
    void beanConfigurationForRestPaths() {
        CorsConfiguration configuration = configurationFor(VITE, "/rest/accounts");

        assertNotNull(configuration);
        assertEquals(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"), configuration.getAllowedMethods());
        assertEquals(List.of("Authorization", "Content-Type"), configuration.getAllowedHeaders());
        assertEquals(List.of("Location"), configuration.getExposedHeaders());
        assertEquals(Boolean.FALSE, configuration.getAllowCredentials());
        assertNull(configuration.getMaxAge());
    }

    @Test
    @DisplayName("RN-01: la configuración aplica a /rest/** y a /rest/public/**")
    void appliesToAllRestPaths() {
        assertNotNull(configurationFor(VITE, "/rest/public/auth/login"));
        assertNotNull(configurationFor(VITE, "/rest/accounts/5/balance"));
    }

    @Test
    @DisplayName("RN-01 / CA-16: no hay configuración para /mvc/** ni para la documentación")
    void noConfigurationOutsideRest() {
        assertNull(configurationFor(VITE, "/mvc/admin/users"));
        assertNull(configurationFor(VITE, "/v3/api-docs"));
        assertNull(configurationFor(VITE, "/swagger-ui/index.html"));
    }

    @Test
    @DisplayName("CA-13 / CA-22: con el origen por defecto solo se permite http://localhost:5173")
    void defaultOriginOnly() {
        CorsConfiguration configuration = configurationFor(VITE, "/rest/accounts");

        assertEquals(VITE, configuration.checkOrigin(VITE));
        assertNull(configuration.checkOrigin("http://evil.example"));
    }

    @Test
    @DisplayName("CA-14: con varios orígenes se permiten todos los de la lista y ninguno más")
    void multipleOrigins() {
        CorsConfiguration configuration = configurationFor("http://a.test, http://b.test,", "/rest/accounts");

        assertEquals("http://a.test", configuration.checkOrigin("http://a.test"));
        assertEquals("http://b.test", configuration.checkOrigin("http://b.test"));
        assertNull(configuration.checkOrigin(VITE));
    }

    @Test
    @DisplayName("CA-20: con la propiedad vacía ningún origen está permitido")
    void emptyPropertyAllowsNoOrigin() {
        CorsConfiguration configuration = configurationFor("", "/rest/accounts");

        assertNull(configuration.checkOrigin(VITE));
        assertFalse(configuration.getAllowedOrigins() != null && !configuration.getAllowedOrigins().isEmpty());
    }
}
