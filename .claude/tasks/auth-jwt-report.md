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
