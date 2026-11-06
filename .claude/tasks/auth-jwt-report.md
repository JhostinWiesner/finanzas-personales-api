# Informe de implementación: Autenticación JWT de la API REST

| Campo | Valor |
|-------|-------|
| Slug | `auth-jwt` |
| Rama | `feature/rest-auth-jwt` |
| Fecha de inicio | 2026-11-05 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `CustomUserDetailsService` | `security/` | Carga la cuenta por correo (ya normaliza con `trim().toLowerCase()`); lo usan el login y el filtro. |
| `SecurityUser` | `security/` | Principal de la petición; ya expone `id`, `username`, `fullName`, `enabled` y autoridades `ROLE_*` + permisos. |
| `IAccessAccountRepository#findByEmail` | `repository/` | Consulta ya usada por `CustomUserDetailsService`; no se agrega ninguna. |
| `PasswordEncoder` (BCrypt) | `WebSecurityConfig` | `matches` en el login. |
| `RestExceptionHandler` | `exception/` | Se le agrega un handler; los de 400 ya cubren validación y JSON mal formado. |
| `HttpStatusEntryPoint` y cadena `@Order(1)` | `WebSecurityConfig` | 401 sin cuerpo; solo se agrega el filtro. |
| `RestSecurityIntegrationTest` | `src/test/.../security/` | Patrón (`@SpringBootTest @AutoConfigureMockMvc`) para las pruebas de integración. |
| Builders de `AccessAccount`, `Role`, `Permission` | `model/` | Base de los fixtures `TestAccounts`. |
| Hash de `password123` de Laura | `data.sql` | Hash de la cuenta inactiva. |
| `jjwt-api` / `jjwt-impl` / `jjwt-jackson` 0.12.6 | `pom.xml` | Ya declaradas; sin dependencias nuevas. |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `RestExceptionHandler` | `exception/` | handler de `AuthenticationException` → 401 (T03). |
| `RestExceptionHandlerTest` | `src/test/.../exception/` | casos del handler nuevo (T03). |
| `WebSecurityConfig#securityRestFilterChain` | `config/` | parámetros y `addFilterBefore` (T07). |
| `application.properties` | `resources/` | `app.jwt.secret` y `app.jwt.expiration-ms` (T01). |
| `data.sql` | `resources/` | cuenta inactiva al final (T04). |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `IJwtService` / `JwtService` | No hay emisión ni validación de tokens. |
| `JwtAuthenticationFilter` | No hay autenticación por token. |
| `IAuthService` / `AuthServiceImpl`, `AuthRestController`, `LoginRequest`, `TokenResponse` | No hay login por API (el login del MVC es por formulario). |
| `TestAccounts`, `TestTokens` | No hay fixtures de cuentas ni de tokens. |
| Colección de Postman | No existe `src/test/postman/`. |

### Contradicciones entre el código y la memoria

- Ninguna. El código coincide con `architecture.md`: la cadena `@Order(1)` existe sin filtro, `MvcExceptionHandler` ya está limitado al MVC y `jjwt` ya está en el `pom.xml`.
- Pendiente de comprobar en T01: que `jjwt-jackson` conviva con Jackson 3 (`architecture.md` lo pide).

### Impacto en el plan

- Ninguno.

### Nota de proceso

- El skill indica hacer commit por tarea, pero la memoria del usuario ordena **no ejecutar `git commit`**. Se deja cada tarea sin commitear y con su mensaje sugerido; la columna «Commit» de la bitácora dice «pendiente».

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | pendiente | `IJwtService`, `JwtService`, `application.properties`, `TestAccounts`, `TestTokens`, `JwtServiceTest` | 8 (`JwtServiceTest`) | `jjwt-jackson` convive con Jackson 3: no hizo falta cambiar a `jjwt-gson`. Sin commit (preferencia del usuario). |
| T02 | pendiente | `IAuthService`, `AuthServiceImpl`, `AuthServiceImplTest` | 5 | Ninguna. |
| T03 | pendiente | `RestExceptionHandler`, `RestExceptionHandlerTest` | 1 (`authenticationException`) | Ninguna. |
| T04 | pendiente | `data.sql` | — (el rechazo de login lo verifica `AuthRestControllerIntegrationTest`; el listado MVC queda para verificación manual en T09) | Sin `user_settings`; falta confirmar a mano que `/mvc/admin/users` la lista sin error. |
| T05 | pendiente | `LoginRequest`, `TokenResponse`, `AuthRestController`, `AuthRestControllerIntegrationTest` | 6 | Ninguna. |
| T06 | pendiente | `JwtAuthenticationFilter`, `JwtAuthenticationFilterTest` | 8 | La prueba de RN-05 del filtro es débil: el filtro nunca lee `authorities` del token, así que solo comprueba que el principal usa las del `SecurityUser` cargado de la BD. |
| T07 | pendiente | `WebSecurityConfig`, `AuthRestControllerIntegrationTest` | 8 | Se eliminó `MvcRegressionTest` por decisión de la persona; CA-20, CA-25, CA-26 y el listado MVC con la cuenta inactiva se verifican a mano en T09. |
| T08 | pendiente | `src/test/postman/finanzas-personales.postman_collection.json` | 9 requests con `pm.test` | La colección se generó con un script temporal (no versionado). No se ejecutó en el Collection Runner: queda para T09. |
| T09 | pendiente | `architecture.md`, documentos del feature | — | `clean verify` en verde; CA-28 verificado arrancando con secretos inválidos; smoke con curl de los 9 requests de Postman y de CA-20, CA-25, CA-26, CA-30. Corrida en el Collection Runner confirmada por la persona; estados en `Implementado`.
