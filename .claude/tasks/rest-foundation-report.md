# Informe de implementación: Base técnica de la API REST

| Campo | Valor |
|-------|-------|
| Slug | `rest-foundation` |
| Rama | `feature/rest-foundation` |
| Fecha de inicio | 2026-11-02 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `ValidationException`, `ConflictException`, `EntityNotFoundException` | `exception/` | Excepciones que `RestExceptionHandler` traduce a 400/409/404 |
| `ExceptionTest` | `src/test/.../exception/` | Referencia de estilo de pruebas del paquete |
| `PasswordEncoder`, cadenas `@Order(2)` y `@Order(3)` | `config/WebSecurityConfig` | Sin cambios |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `WebSecurityConfig` | `config/` | Agregar el bean `securityRestFilterChain` (`@Order(1)`) |
| `GlobalExceptionHandler` | `exception/` | `@ControllerAdvice(basePackages = "com.icesi.controller.mvc")` |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `RestExceptionHandler` | No existe ningún manejador de errores para la API; no hay `controller/rest` todavía |
| `RestExceptionHandlerTest`, `RestSecurityIntegrationTest` | No hay pruebas de la API ni de la cadena `/rest/**` |

### Contradicciones entre el código y la memoria

- Ninguna. `GlobalExceptionHandler` sigue siendo global y `RestExceptionHandler` no existe, tal como marca `architecture.md` como **(objetivo)**.

### Impacto en el plan

- Ninguno.

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | `6f8e0b7` (commit del usuario, junto con T02) | 2 | 10 | Ninguna |
| T02 | `6f8e0b7` (commit del usuario, junto con T01) | 1 | 0 | Ninguna; cubierto por la suite existente y la revisión del cambio (el extremo a extremo se difiere, C-05) |
| T03 | `cc2c9e8` (commit del usuario) | 2 | 5 | Ninguna |
| T04 | pendiente (lo hace el usuario) | 3 (memoria, estados, informe) | 0 | Ninguna |
| T05 | pendiente (lo hace el usuario) | 1 renombrada + 4 de documentación | 0 | Tarea agregada a pedido del responsable: `GlobalExceptionHandler` → `MvcExceptionHandler` (`git mv`, queda en el índice) |

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | OK |
| Cobertura de servicios nuevos (JaCoCo) | N/A (no hay servicios). `RestExceptionHandler`: 100 % instrucciones. `MvcExceptionHandler` (antes `GlobalExceptionHandler`): 3 % / 0 % al cerrar T04; 100 % / 100 % tras `MvcExceptionHandlerTest` y quitar `path == null` |
| Pruebas totales / nuevas | 160 / 15 (10 `RestExceptionHandlerTest` + 5 `RestSecurityIntegrationTest`), según `target/surefire-reports`: 0 fallos, 0 errores, 0 omitidas |
| Carpeta de Postman en el Runner | N/A (la colección la crea `auth-jwt`) |
| Swagger | N/A |
| MVC sin regresiones | OK. Con perfil `dev`: login de `admin.sistema@icesi.edu.co` → 302 a `/mvc`; `/mvc/admin/users` → 200; logout → 302 a login; sin sesión vuelve a pedir login (CA-20) |

Arranque real (perfil `dev`, curl): `GET /rest/x` → 401 sin cuerpo; `POST /rest/x` → 401; `GET /rest/public/x` → 404 (CA-25); `/` → 302 a `/mvc` (redirección de `HomeController`); `/h2-console/` → 200; estático inexistente → 404 (CA-21).

## 4. Trazabilidad final

| HU / RN | Endpoint(s) | Prueba(s) | Request(s) de Postman |
|---------|-------------|-----------|-----------------------|
| HU-01 | cadena `/rest/**` | `RestSecurityIntegrationTest` (CA-01 a CA-04, CA-25) | Diferido a `auth-jwt` |
| HU-02 | — | `RestExceptionHandlerTest.accessDenied`, `authorizationDenied` (CA-05, CA-06) | — |
| HU-03 | — | `RestExceptionHandlerTest` (CA-07 a CA-12) | — |
| HU-04 | — | Revisión del cambio (`basePackages` en ambos handlers); extremo a extremo diferido (C-05) | — |
| HU-07 | `@Order(2)`/`@Order(3)` sin cambios | Suite previa + verificación manual (CA-20, CA-21, CA-22) | — |

## 5. Hallazgos y pendientes

- ~~**Cobertura de `MvcExceptionHandler`: 3 % instrucciones / 0 % ramas.**~~ **Resuelto** (tarea fuera del flujo SDD, autorizada por el responsable): `MvcExceptionHandlerTest` (15 casos, unitaria con `MockHttpServletRequest` y `RedirectAttributesModelMap`) sube la cobertura a 100 % de instrucciones y de ramas. Para el 100 % se quitó la condición `path == null` de `redirectToPreviousPage`, que era código muerto: `getPath()` solo es null en URIs opacas (`mailto:`), que siempre tienen `host == null`, y `!sameHost` ya las descartaba antes. El comportamiento no cambió; se agregó un caso con `mailto:` que lo protege. El query string del Referer se pierde al redirigir; quedó documentado en una prueba.
- ~~El plan y T04 hablan de «145 pruebas previas»; el proyecto tenía 65.~~ Corregido: el conteo de 80 era un error de lectura; `develop` tiene 145 métodos `@Test` y los reportes de Surefire registran 160 ejecutadas (145 + 15).
- `src/test/java/com/icesi/security/SecurityUserTest.java` aparece modificado (una línea borrada) sin que lo haya tocado el agente; revisar antes de commitear.
- CA-05, CA-06, CA-14 y CA-15 de extremo a extremo siguen diferidos (C-05) hasta el primer controlador REST real.
- Despliegue: hasta que entre `auth-jwt` no hay forma de autenticarse en `/rest/**` (C-04).

## 6. Cambios en la memoria

- `.claude/memory/architecture.md`: `RestExceptionHandler` y el límite de `MvcExceptionHandler` sin marca **(objetivo)**; `exception` pasa a «Existente»; la cadena `@Order(1)` pasa a «Parcial (falta el filtro JWT)»; nombre `MvcExceptionHandler`.
