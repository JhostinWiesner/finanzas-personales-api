# Informe de implementación: CORS en la API REST

| Campo | Valor |
|-------|-------|
| Slug | `rest-cors` |
| Rama | `feature/rest-cors` |
| Fecha de inicio | 2026-11-24 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `CorsConfiguration`, `UrlBasedCorsConfigurationSource`, `CorsConfigurationSource` | `spring-web` (`org.springframework.web.cors`) | Configuración y registro por ruta; sin dependencias nuevas |
| `HttpSecurity.cors(...)` y el `CorsFilter` de Spring Security | `spring-security-config` | Activarlo solo en la cadena `@Order(1)`; corre antes de la autorización y del filtro JWT |
| Patrón `app.*` con variable de entorno (`${JWT_SECRET:...}`) | `application.properties` | `app.cors.allowed-origins=${CORS_ALLOWED_ORIGINS:http://localhost:5173}` |
| `TestTokens.forEmail`, `@Value("${app.jwt.secret}")` | `src/test/.../security/`, `ProfileRestControllerTest` | Tokens reales en `RestCorsIntegrationTest` |
| Estilo `@SpringBootTest @AutoConfigureMockMvc` | `RestSecurityIntegrationTest` | Pruebas de integración de la cadena `/rest/**` |
| Usuarios semilla `admin.sistema`, `laura.perez` | `data.sql` | Casos 200, 201 y 403 |
| `OpenApiConfigTest` (prueba unitaria de una clase de `config`) | `src/test/.../config/` | Ubicación de `CorsConfigTest` |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `WebSecurityConfig.securityRestFilterChain` | `config/` | Inyectar el `CorsConfigurationSource` y llamar a `.cors(...)` (T02) |
| `application.properties` | `src/main/resources/` | Agregar la propiedad (T01) |
| `architecture.md`, `README.md` | `.claude/memory/`, raíz | Quitar «CORS diferido» y documentar la propiedad (T04) |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `CorsConfig` | No hay ninguna configuración CORS en el proyecto (búsqueda de `cors` en `src/` sin resultados) |
| `CorsConfigTest`, `RestCorsIntegrationTest`, `RestCorsConfiguredOriginsTest` | Nada prueba CORS hoy |

### Contradicciones entre el código y la memoria

- Ninguna. `architecture.md` todavía dice «CORS queda diferido»; es lo que corrige T04.

### Impacto en el plan

- Ninguno.

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | pendiente (la persona commitea) | `CorsConfig.java` (nuevo), `application.properties`, `CorsConfigTest.java` (nuevo) | 11 casos unitarios (parseo con espacios y vacíos, nulo/vacío/en blanco, `*` en tres formas y en el bean, configuración del bean, rutas `/rest/**` y fuera de ellas, origen por defecto, varios orígenes, propiedad vacía); `./mvnw clean test`: 1884 pruebas, 0 fallos | Ninguna |
