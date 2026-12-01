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
| T01 | `a4dc333` | `CorsConfig.java` (nuevo), `application.properties`, `CorsConfigTest.java` (nuevo) | 11 casos unitarios (parseo con espacios y vacíos, nulo/vacío/en blanco, `*` en tres formas y en el bean, configuración del bean, rutas `/rest/**` y fuera de ellas, origen por defecto, varios orígenes, propiedad vacía); `./mvnw clean test`: 1884 pruebas, 0 fallos | Ninguna |
| T02 | `a3bd000` | `WebSecurityConfig.java`, `RestCorsIntegrationTest.java` (nuevo) | 19 casos de integración (preflight permitido, 5 métodos, ruta pública y protegida, método y header ajenos, mezcla de headers, petición real con token, 401, 403, login, 201 con `Location`, origen no permitido en preflight y en petición real, sin `Origin`, `/mvc` y `/v3/api-docs`); `./mvnw clean test`: 1903 pruebas, 0 fallos | **Matiz de CA-04:** Spring responde 403 al preflight que pide solo headers ajenos, pero si lo mezcla con uno permitido (`authorization,x-custom`) responde 200 y simplemente no incluye el ajeno en `Access-Control-Allow-Headers`, así que el navegador lo bloquea igual. Se probó el caso «solo ajeno» (403) y el mezclado (200 sin el ajeno); no se agregó lógica propia |
| T03 | `2c3bd79` | `RestCorsConfiguredOriginsTest.java` (nuevo) | 2 casos de integración con `app.cors.allowed-origins=http://a.test, http://b.test,` (ambos orígenes permitidos; el default de Vite deja de aplicar); `./mvnw clean test`: 1905 pruebas, 0 fallos | Ninguna (agrega un contexto de Spring a la suite, previsto en el plan §11) |
| T04 | `4a3c046` | `architecture.md`, `README.md` | — (solo documentación); `./mvnw clean test`: 1905 pruebas, 0 fallos | Ninguna. Se agregó también en el README el paso de verificación con `curl` del plan §10 |
| T05 | `2438865` | `.claude/tasks/*`, estados de spec, plan y `AGENTS.md` | — | Ninguna |

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | OK |
| Cobertura (JaCoCo) | `CorsConfig` 100 %, `WebSecurityConfig` 100 % de instrucciones |
| Pruebas totales / nuevas | 1905 / 32 (11 unitarias, 19 de integración, 2 de propiedad configurada) |
| Servidor real (`spring-boot:run`, perfil `dev`, curl) | Preflight de `http://localhost:5173` → 200 con `Access-Control-Allow-Origin`, métodos, headers y `Location` expuesto; `GET /rest/accounts` sin token con `Origin` → **401 con `Access-Control-Allow-Origin`** (el riesgo del `sendError` no se materializa); preflight de `http://evil.example` → 403 sin `Access-Control-Allow-Origin`; sin `Origin` → 401 sin cabeceras CORS |
| Carpeta de Postman en el Runner | N/A: no se tocó `src/test/postman` y no se ejecutó Newman |
| Swagger | N/A (`OpenApiDocsIntegrationTest` sigue en verde) |
| MVC sin regresiones | OK por pruebas; `git diff` contra `800ebb7` solo cambia en `config/` la cadena `@Order(1)` y no toca `controller/`, `service/`, `model/`, `data.sql` ni `src/test/postman` |

## 4. Trazabilidad final

| HU / RN | Comportamiento | Prueba(s) |
|---------|----------------|-----------|
| HU-01 / RN-03, RN-04, RN-06 | Preflight permitido (200, sin token) y no autorizado (403) | `RestCorsIntegrationTest` (`allowedPreflightWithoutToken`, `allowedMethods`, `preflightIsTheSameForPublicAndProtectedPaths`, `preflightWith*`), `CorsConfigTest` |
| HU-02 / RN-05, RN-07, RN-10 | Cabeceras en 200, 401, 403, login y 201 (`Location` expuesto); sin credenciales | `RestCorsIntegrationTest` (`realRequestWithToken`, `unauthorizedResponseCarriesCorsHeaders`, `forbiddenResponseCarriesCorsHeaders`, `loginFromAllowedOrigin`, `createdResponseExposesLocation`) |
| HU-03 / RN-06 | Origen no permitido: 403 sin cabecera, y sin `Origin` todo igual | `RestCorsIntegrationTest` (`preflightFromNotAllowedOrigin`, `realRequestFromNotAllowedOrigin`, `requestsWithoutOriginAreUnchanged`) |
| HU-04 / RN-02, RN-11 | Propiedad: defecto, lista, espacios, vacía, `*` | `CorsConfigTest`, `RestCorsConfiguredOriginsTest` |
| HU-05 / RN-01 | Solo `/rest/**` | `CorsConfigTest.noConfigurationOutsideRest`, `RestCorsIntegrationTest.routesOutsideRestAreUnchanged` |
| RN-09 | Documentación | `architecture.md`, README, `prd.md` |

## 5. Hallazgos y pendientes

- **CA-04, header mezclado:** Spring responde 403 al preflight que pide solo headers ajenos, pero si mezcla uno permitido con uno ajeno (`authorization,x-custom`) responde 200 sin incluir el ajeno en `Access-Control-Allow-Headers`; el navegador lo bloquea igual. No se agregó lógica propia. Si se quiere 403 estricto también en ese caso, haría falta un `CorsProcessor` propio.
- **Un contexto de Spring extra** (`RestCorsConfiguredOriginsTest`), previsto en el plan; relevante para `refactor-test-contexts`.
- **Pendiente:** revisión visual del navegador y de Swagger, ejecución de Newman y revisión del PR (hacia `develop`).

## 6. Cambios en la memoria

- `architecture.md`: fila `config` (`CorsConfig`), tabla de cadenas y sección de la cadena de la API con CORS.
- `prd.md`: línea «CORS habilitado en `rest-cors`» y fila del backlog (ya hechos en la clarificación).
