# Plan: CORS en la API REST

| Campo | Valor |
|-------|-------|
| Slug | `rest-cors` |
| Spec | [`specs/rest-cors.md`](../specs/rest-cors.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-cors` |
| Estado | Implementado |
| Última actualización | 2026-11-24 |

## 1. Resumen y trazabilidad

Una clase de configuración nueva (`CorsConfig`) produce un `CorsConfigurationSource` solo para `/rest/**` a partir de `app.cors.allowed-origins`, y la cadena `@Order(1)` lo activa con `.cors(...)`. Spring Security coloca su `CorsFilter` antes de la autorización y del filtro JWT, así que el preflight se responde sin token y los 401/403 salen con las cabeceras. Las cadenas `@Order(2)` y `@Order(3)` no se tocan. No hay servicios, repositorios, DTOs, mappers ni endpoints nuevos.

| HU | Qué la cubre | Dónde |
|----|--------------|-------|
| HU-01 Preflight permitido | `CorsConfigurationSource` con métodos y headers permitidos; `CorsFilter` de la cadena `@Order(1)` | §2, §6, §7 |
| HU-02 Llamar con token | Mismo filtro: añade cabeceras a las respuestas reales, incluidos 401 y 403; `exposedHeaders = Location` | §2, §7 |
| HU-03 Rechazar orígenes | Lista cerrada de orígenes; sin credenciales | §2, §6 |
| HU-04 Configurar por propiedad | `app.cors.allowed-origins` (`CORS_ALLOWED_ORIGINS`), análisis y fallo al arrancar con `*` | §6, §7 |
| HU-05 No afectar al resto | `.cors(...)` solo en `@Order(1)`; el bean no se llama `corsConfigurationSource` | §7, §8 |

## 2. Contrato HTTP

No hay endpoints nuevos. El contrato es el comportamiento de `/rest/**` ante la cabecera `Origin`, con `O` = origen permitido y `X` = origen no permitido.

| # | Petición | Respuesta esperada | Spec |
|---|----------|--------------------|------|
| P1 | `OPTIONS /rest/**` con `Origin: O`, `Access-Control-Request-Method` ∈ {GET, POST, PUT, PATCH, DELETE} y `Access-Control-Request-Headers: authorization,content-type`, sin token | **200**; `Access-Control-Allow-Origin: O`, `Access-Control-Allow-Methods` con GET, POST, PUT, PATCH, DELETE y OPTIONS, `Access-Control-Allow-Headers` con los headers pedidos; sin `Access-Control-Allow-Credentials` | CA-01, CA-02, CA-03, CA-09 |
| P2 | Igual a P1 sobre una ruta pública (`/rest/public/auth/login`) o protegida | Igual a P1, sin exigir token | CA-03 |
| P3 | Preflight de `O` pidiendo un método (p. ej. `TRACE`) o un header (p. ej. `X-Custom`) fuera de las listas | **403**, sin `Access-Control-Allow-Origin` | CA-04 |
| P4 | Preflight de `X` | **403**, sin `Access-Control-Allow-Origin` | CA-10 |
| P5 | Petición real con `Origin: O` y token válido (`GET /rest/accounts`) | La respuesta normal del endpoint (200 y mismo cuerpo) + `Access-Control-Allow-Origin: O` + `Vary: Origin`; sin `Access-Control-Allow-Credentials` | CA-05, CA-09 |
| P6 | Petición real con `Origin: O` sin token a una ruta protegida | **401** + `Access-Control-Allow-Origin: O` | CA-06 |
| P7 | Petición real con `Origin: O` y token sin permiso | **403** + `Access-Control-Allow-Origin: O` | CA-07 |
| P8 | `POST /rest/public/auth/login` con `Origin: O` | 200 + `Access-Control-Allow-Origin: O` | CA-08 |
| P9 | Creación con éxito con `Origin: O` (201) | 201 + `Access-Control-Expose-Headers` que incluye `Location` | CA-18 |
| P10 | Petición real con `Origin: X` y token | **403** y sin `Access-Control-Allow-Origin` (ver §11, decisión D-1: Spring rechaza las peticiones CORS de orígenes no permitidos, no solo les quita las cabeceras) | CA-11 |
| P11 | Cualquier petición sin `Origin` (Postman, curl, Newman) | Igual que hoy, sin cabeceras CORS | CA-12 |
| P12 | `OPTIONS` con `Origin` a `/mvc/**` o a una ruta de la cadena `@Order(3)` (p. ej. `/v3/api-docs`) | Como hoy; sin cabeceras CORS | CA-16 |

Valores de la configuración (`CorsConfiguration` única, registrada solo para `/rest/**`):

| Aspecto | Valor |
|---------|-------|
| `allowedOrigins` | Los de `app.cors.allowed-origins` (exactos; sin patrones) |
| `allowedMethods` | `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS` |
| `allowedHeaders` | `Authorization`, `Content-Type` |
| `exposedHeaders` | `Location` |
| `allowCredentials` | `false` |
| `maxAge` | sin fijar (RN-11) |

## 3. DTOs

No aplica.

## 4. Mappers

No aplica.

## 5. Repositorios

No aplica.

## 6. Servicios y configuración

No hay servicios de negocio. La lógica vive en una clase de configuración:

```java
@Configuration
public class CorsConfig {

    /** Solo /rest/**; nombre distinto de "corsConfigurationSource" para que ninguna otra cadena lo tome por defecto. */
    @Bean
    CorsConfigurationSource restCorsConfigurationSource(
            @Value("${app.cors.allowed-origins}") String allowedOrigins) { ... }

    /** Recorta espacios, descarta vacíos; lanza IllegalStateException si alguna entrada contiene '*'. */
    static List<String> parseOrigins(String raw) { ... }
}
```

| Método | Reglas | Comportamiento | Fallos |
|--------|--------|----------------|--------|
| `parseOrigins` | RN-02; CA-19, CA-20, CA-21 | Separa por comas, aplica `trim()`, descarta las entradas vacías; `null` o vacío → lista vacía (ningún origen permitido) | Cualquier entrada que contenga `*` → `IllegalStateException("app.cors.allowed-origins no admite '*'; indica los orígenes exactos")`: el contexto no arranca |
| `restCorsConfigurationSource` | RN-01, RN-03 a RN-06, RN-10, RN-11 | Arma la `CorsConfiguration` de la tabla de §2 y la registra con `UrlBasedCorsConfigurationSource` en `/rest/**` | — |

Sin `@Transactional`.

## 7. Seguridad y configuración

**`WebSecurityConfig`** (única modificación de la cadena `@Order(1)`; `@Order(2)` y `@Order(3)` quedan idénticas):

```java
public SecurityFilterChain securityRestFilterChain(HttpSecurity http, IJwtService jwtService,
        CustomUserDetailsService userDetailsService,
        @Qualifier("restCorsConfigurationSource") CorsConfigurationSource corsSource) throws Exception {
    return http
            .securityMatcher("/rest/**")
            .cors(cors -> cors.configurationSource(corsSource))
            .csrf(...)   // sin cambios
```

El `CorsFilter` de Spring Security corre antes de `AuthorizationFilter` y del `JwtAuthenticationFilter`: el preflight no pasa por la autenticación y los 401/403 conservan las cabeceras puestas antes. CSRF y `STATELESS` no cambian (RN-07).

**`application.properties`:**

```properties
# CORS de la API REST (rest-cors): origenes del frontend separados por comas. En el despliegue, definir CORS_ALLOWED_ORIGINS.
app.cors.allowed-origins=${CORS_ALLOWED_ORIGINS:http://localhost:5173}
```

El default vive solo aquí (una sola fuente, mismo valor en `dev` y `prod`: `application-dev/prod.properties` no la redefinen; CA-22). Una variable de entorno definida pero vacía deja la lista vacía (CA-20).

**Documentación que se actualiza al implementar (RN-09):**

| Archivo | Cambio |
|---------|--------|
| `.claude/memory/architecture.md` | Quitar «CORS queda diferido» de la sección de la cadena de la API; en la fila `config` quitar «**(diferido)** CORS» y mencionar `CorsConfig`; en la tabla de cadenas, anotar que `@Order(1)` lleva CORS |
| `README.md` | Sección «Cómo funciona la seguridad de la API»: viñeta de CORS. Sección «Generar el WAR y desplegar en Tomcat»: en `setenv`, `export CORS_ALLOWED_ORIGINS="https://mi-frontend.ejemplo,http://localhost:5173"` con la explicación (lista separada por comas, sin `*`, por defecto solo `http://localhost:5173`; definir el origen real del frontend desplegado) |
| `.claude/memory/prd.md` | Ya cambiado en la clarificación |

`conventions.md` no cambia.

## 8. Estrategia de pruebas

**`CorsConfigTest`** (`src/test/java/com/icesi/config/`, unitaria, sin contexto de Spring)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `parseOrigins("http://a.com, http://b.com")` | CA-14, CA-19 | `[http://a.com, http://b.com]` |
| `parseOrigins("http://a.com,,  ,")` | CA-19 | `[http://a.com]` |
| `parseOrigins("")`, `parseOrigins("   ")` y `parseOrigins(null)` | CA-20 | lista vacía |
| `parseOrigins("*")`, `"http://a.com,*"` y `"https://*.ejemplo.com"` | CA-21 | `IllegalStateException` con mensaje claro |
| Configuración del bean para `/rest/accounts`: métodos, headers, `exposedHeaders = [Location]`, `allowCredentials` falso, `maxAge` nulo | RN-03, RN-04, RN-05, RN-10, RN-11, CA-09 | valores de la tabla de §2 |
| El mismo bean para `/mvc/admin/users` y `/v3/api-docs` | RN-01, CA-16 | sin configuración (`null`) |
| Lista vacía en el bean: `checkOrigin("http://localhost:5173")` | CA-20 | `null` (ningún origen) |
| `checkOrigin` de un origen de la lista y de otro | CA-14 | el origen eco / `null` |

**`RestCorsIntegrationTest`** (`src/test/java/com/icesi/security/`, `@SpringBootTest @AutoConfigureMockMvc`, con la propiedad por defecto; token real: `TestTokens.forEmail(secret, email)` con `@Value("${app.jwt.secret}")`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Preflight de `http://localhost:5173` a `/rest/accounts` (POST, `authorization,content-type`), sin token | CA-01, CA-09, CA-13, CA-22 | 200; `Access-Control-Allow-Origin` = origen; métodos y headers; sin `Access-Control-Allow-Credentials` |
| Preflight para GET, POST, PUT, PATCH y DELETE | CA-02 | 200 en los cinco |
| Preflight a `/rest/public/auth/login` y a `/rest/accounts` | CA-03 | 200 y misma respuesta en ambos |
| Preflight pidiendo `TRACE` y pidiendo el header `X-Custom` | CA-04 | 403, sin `Access-Control-Allow-Origin` |
| Preflight de `http://evil.example` | CA-10 | 403, sin `Access-Control-Allow-Origin` |
| `GET /rest/accounts` con origen permitido y token de `laura.perez` | CA-05, CA-09 | 200 con la lista; `Access-Control-Allow-Origin` = origen; `Vary` contiene `Origin`; sin `Access-Control-Allow-Credentials` |
| `GET /rest/accounts` con origen permitido y sin token | CA-06 | 401 con `Access-Control-Allow-Origin` |
| `POST /rest/currencies` (solo ADMIN) con token de `laura.perez` y origen permitido | CA-07 | 403 con `Access-Control-Allow-Origin` |
| `POST /rest/public/auth/login` con origen permitido y credenciales semilla | CA-08 | 200 con `accessToken` y `Access-Control-Allow-Origin` |
| `POST /rest/currencies` con token de `admin.sistema` y origen permitido (`@Transactional`) | CA-18 | 201; `Access-Control-Expose-Headers` incluye `Location` |
| `GET /rest/accounts` con origen no permitido y token | CA-11 | 403 y sin `Access-Control-Allow-Origin` (D-1) |
| `GET /rest/accounts` sin `Origin` | CA-12 | como antes: 200 con token, 401 sin él; sin cabeceras CORS |
| `OPTIONS` con `Origin` a `/mvc/admin/users` y a `/v3/api-docs` | CA-16 | sin `Access-Control-Allow-Origin` |

**`RestCorsConfiguredOriginsTest`** (`@SpringBootTest(properties = "app.cors.allowed-origins=http://a.test, http://b.test,")` + MockMvc): integra la propiedad de punta a punta.

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Preflight de `http://a.test` y de `http://b.test` | CA-14, CA-19 | 200 con su origen |
| Preflight de `http://localhost:5173` | CA-14 | 403 (el default ya no aplica al definir la propiedad) |

Las pruebas existentes (`RestSecurityIntegrationTest`, controladores REST, MVC, JWT) no se modifican y deben seguir en verde (CA-17). `./mvnw clean test` al cerrar cada tarea.

## 9. Datos falsos

- **Fixtures:** usuarios semilla (`laura.perez@icesi.edu.co` con `FINANCE_READ`, `admin.sistema@icesi.edu.co`) y los tokens de `TestTokens`; constantes de prueba para los orígenes (`http://localhost:5173`, `http://evil.example`). Sin builders nuevos.
- **`data.sql`:** sin cambios.

## 10. Postman

No aplica. Postman, Newman y curl no envían `Origin` (CA-12, comprobado en `RestCorsIntegrationTest`), así que la colección existente sigue igual. Verificación manual opcional tras desplegar:

```bash
curl -i -X OPTIONS "http://<host>:<puerto>/finanzas-personales/rest/accounts" \
  -H "Origin: http://localhost:5173" \
  -H "Access-Control-Request-Method: GET" \
  -H "Access-Control-Request-Headers: authorization"
```

debe responder `200` con `Access-Control-Allow-Origin: http://localhost:5173`.

## 11. Riesgos y decisiones

- **D-1 — Origen no permitido en una petición real (aprobada el 2026-11-24; CA-11 ajustada en la spec):** la spec (CA-11) pide que la respuesta «no incluya `Access-Control-Allow-Origin`». Spring rechaza además esa petición con **403** (`Invalid CORS request`), no solo omite la cabecera; hacer que la petición pase sin cabeceras exigiría un `CorsProcessor` propio. Se propone aceptar el 403 de Spring (más estricto y estándar) y ajustar CA-11 a «responde 403 y no incluye `Access-Control-Allow-Origin`». Efecto lateral: un cliente que mande un `Origin` ajeno al host recibe 403; Postman/curl/Newman no lo envían y el Swagger UI del mismo host es mismo origen. Si prefieres que pase sin cabeceras, avisa antes de aprobar.
- **Mismo origen detrás de un proxy:** Spring decide «mismo origen» comparando `Origin` con el host de la petición; detrás de un proxy sin cabeceras `Forwarded`, Swagger UI podría considerarse cross-origin y recibir 403. En el despliegue directo en Tomcat (`192.168.131.26:8082`) no ocurre; se anota por si se agrega proxy.
- **`Access-Control-Max-Age` (RN-11):** una `CorsConfiguration` sin `maxAge` no envía la cabecera y el navegador usa su valor por defecto; no son los 1800 s que mencionaba la opción de la clarificación (C-06), que corresponden a `applyPermitDefaultValues`. Se respeta la decisión «no se fija».
- **401 con `sendError`:** `HttpStatusEntryPoint` usa `sendError`; en MockMvc las cabeceras previas se conservan, pero en Tomcat real hay que comprobarlo con el `curl` de §10 (petición sin token con `Origin`) al verificar el feature.
- **`*` y patrones:** se rechaza cualquier entrada que contenga `*` (también `https://*.ejemplo.com`), conforme a CA-21; no se usan `allowedOriginPatterns`.
- **Nombre del bean:** `restCorsConfigurationSource` y no `corsConfigurationSource`, porque Spring Security usa ese nombre como configuración por defecto de cualquier cadena que llame a `.cors()`; así queda explícito que solo la cadena `@Order(1)` lo usa.
- **Un contexto de Spring extra:** `RestCorsConfiguredOriginsTest` añade un contexto a la suite (el tema de `refactor-test-contexts`); se acepta porque es la única forma de probar la propiedad de punta a punta, y el resto de casos de la propiedad (vacía, espacios, `*`) se prueban sin contexto.
- **Alternativas descartadas:** `@CrossOrigin` por controlador (repite la regla en 15+ controladores y no cubre el preflight sin token); `WebMvcConfigurer.addCorsMappings` (el preflight llegaría antes al filtro de seguridad sin cabeceras y podría rechazarse con 401); un `CorsFilter` como `@Bean` (se registra para todas las cadenas, incluida la del MVC, igual que el problema del filtro JWT).
- **Cambios de memoria propuestos:** `architecture.md` (ver §7). `conventions.md` no cambia.
