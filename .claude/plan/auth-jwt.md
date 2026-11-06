# Plan: Autenticación JWT de la API REST

| Campo | Valor |
|-------|-------|
| Slug | `auth-jwt` |
| Spec | [`specs/auth-jwt.md`](../specs/auth-jwt.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-auth-jwt` |
| Estado | Aprobado |
| Última actualización | 2026-11-05 |

## 1. Resumen y trazabilidad

Se agrega, sobre la cadena `@Order(1)` existente: (a) `IJwtService`/`JwtService` (emite y valida HS256 con jjwt), (b) `JwtAuthenticationFilter` (instanciado con `new` dentro de la cadena, no como bean), (c) `IAuthService`/`AuthServiceImpl` y `AuthRestController` con `POST /rest/public/auth/login`, (d) un handler de `AuthenticationException` → 401 en `RestExceptionHandler`, (e) la configuración `app.jwt.*`, (f) una cuenta `USER` inactiva en `data.sql` y (g) la colección de Postman con `0 - Login`. No hay entidades, repositorios, mappers ni permisos nuevos (RN-13); el MVC y las cadenas `@Order(2)`/`@Order(3)` no cambian.

| HU | Endpoints / componentes | Métodos |
|----|-------------------------|---------|
| HU-01 | `POST /rest/public/auth/login` (E1) | `AuthRestController#login`, `IAuthService#login`, `IJwtService#generateToken`, `RestExceptionHandler#handleAuthentication` |
| HU-02 | Transversal en `/rest/**` | `JwtAuthenticationFilter#doFilterInternal`, `IJwtService#extractUsername`, `CustomUserDetailsService#loadUserByUsername` (existente) |
| HU-03 | Colección Postman | carpeta `0 - Login` (§10) |
| HU-04 | Sin cambios en MVC | pruebas de regresión (§8) y `./mvnw clean test` |
| HU-05 | `JwtService` (constructor), `application.properties`, `data.sql` | validación del secreto al construir el bean; cuenta inactiva en la semilla |

## 2. Contrato de la API

Base: `/finanzas-personales/rest`

| # | Verbo y ruta | Permiso | Request | Response | Éxito | Errores |
|---|--------------|---------|---------|----------|-------|---------|
| E1 | `POST /public/auth/login` | Público (`permitAll` de `/rest/public/**`) | `LoginRequest` | `TokenResponse` | 200 | 400 (campos vacíos o JSON mal formado), 401 (`Credenciales inválidas.`) |

No lleva `@PreAuthorize` (es público). No devuelve `Location` ni crea recurso, por eso es `200` y no `201`.

Request:

```json
{ "email": "laura.perez@icesi.edu.co", "password": "password123" }
```

Response 200:

```json
{ "accessToken": "eyJhbGciOiJIUzI1NiJ9..." }
```

Claims del token (RN-03): `sub`, `accountId` (número), `name`, `authorities` (arreglo de textos: `ROLE_USER`, `FINANCE_READ`, ...), `iat`, `exp`.

Response 401 (CA-04/05/06, idéntica en los tres casos):

```json
{ "type": "about:blank", "title": "Unauthorized", "status": 401,
  "detail": "Credenciales inválidas.", "instance": "/finanzas-personales/rest/public/auth/login" }
```

Response 400 (CA-07):

```json
{ "type": "about:blank", "title": "Bad Request", "status": 400,
  "detail": "La solicitud tiene campos inválidos.",
  "errors": { "email": "El correo es obligatorio.", "password": "La contraseña es obligatoria." } }
```

Rutas protegidas sin token, con token alterado o vencido, o de cuenta inactiva/inexistente: `401` sin cuerpo (lo emite `HttpStatusEntryPoint`, no cambia).

## 3. DTOs (`dto/request`, `dto/response`)

```java
public record LoginRequest(
        @NotBlank(message = "El correo es obligatorio.") String email,
        @NotBlank(message = "La contraseña es obligatoria.") String password
) {}

public record TokenResponse(String accessToken) {}
```

Sin `@Size` ni `@Email` (RN-09, C-06). Un correo con formato raro simplemente no existe → 401.

## 4. Mappers

Ninguno: no hay conversión entidad ↔ DTO (el servicio devuelve el token; `TokenResponse` se arma en el controlador). Se desvía de la convención de «un mapper por entidad» porque el login no expone ninguna entidad.

## 5. Repositorios

Ninguno nuevo. Se reutiliza `IAccessAccountRepository#findByEmail` a través de `CustomUserDetailsService` (ya normaliza con `trim().toLowerCase()`, cubre RN-10 y CA-03).

## 6. Servicios

### 6.1 `security/IJwtService` y `JwtService`

```java
public interface IJwtService {
    String generateToken(SecurityUser user);
    /** Valida firma y expiración y devuelve el `sub`. Lanza JwtException/IllegalArgumentException si no es válido. */
    String extractUsername(String token);
}
```

| Método | Reglas | Detalle | Tx |
|--------|--------|---------|----|
| Constructor `JwtService(@Value("${app.jwt.secret}") String secret, @Value("${app.jwt.expiration-ms}") long expirationMs)` | RN-04, CA-28/29 | Decodifica con `Decoders.BASE64`; si falla o `bytes.length < 32` lanza `IllegalStateException("app.jwt.secret debe ser una cadena Base64 de al menos 256 bits (32 bytes).")` → el contexto no arranca. Construye la `SecretKey` con `Keys.hmacShaKeyFor`. | — |
| `generateToken` | RN-03 | `Jwts.builder().subject(user.getUsername()).claim("accountId", user.getId()).claim("name", user.getFullName()).claim("authorities", <lista de textos de getAuthorities()>).issuedAt(now).expiration(now + expirationMs).signWith(key)` (HS256 por el tamaño de clave; se fija con `Jwts.SIG.HS256`). | — |
| `extractUsername` | RN-06 | `Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload().getSubject()`. No lee `authorities` (RN-05). | — |

`JwtService` es un `@Service` normal (sí puede ser bean; el que no puede serlo es el filtro).

### 6.2 `service/IAuthService` y `AuthServiceImpl`

```java
public interface IAuthService {
    String login(String email, String password);   // devuelve el accessToken
}
```

| Método | Reglas | Validaciones y excepciones | Tx |
|--------|--------|----------------------------|----|
| `login` | RN-01, RN-02, RN-10, RN-11 | `CustomUserDetailsService.loadUserByUsername(email)`; si lanza `UsernameNotFoundException`, si `!passwordEncoder.matches(password, user.getPassword())` o si `!user.isEnabled()` → `BadCredentialsException("Credenciales inválidas.")` (mismo mensaje en los tres casos). Éxito: `jwtService.generateToken((SecurityUser) user)`. | `@Transactional(readOnly = true)` a nivel de clase, como el patrón de la convención |

No se usa `AuthenticationManager` (decisión de `architecture.md`). Se evalúan los tres fallos con un único `throw` para no diferenciar tiempos de respuesta más de lo necesario; el cálculo de BCrypt de un correo inexistente (timing) queda fuera de alcance (ver §11).

### 6.3 `controller/rest/AuthRestController`

`@RestController @RequestMapping("/rest/public/auth")`, `@RequiredArgsConstructor`. `login(@Valid @RequestBody LoginRequest)` → `ResponseEntity.ok(new TokenResponse(authService.login(r.email(), r.password())))`. Debe estar en `com.icesi.controller.rest` para que lo cubra `RestExceptionHandler`.

### 6.4 `RestExceptionHandler` (cambio)

Agregar:

```java
@ExceptionHandler(AuthenticationException.class)
public ProblemDetail handleAuthentication(AuthenticationException ex) {
    return problem(HttpStatus.UNAUTHORIZED, "Credenciales inválidas.");
}
```

Mensaje fijo (no `ex.getMessage()`), así ninguna subclase filtra información. `AuthenticationException` y `AccessDeniedException` son jerarquías distintas; no hay conflicto con el handler de 403.

### 6.5 `security/JwtAuthenticationFilter extends OncePerRequestFilter`

Constructor `(IJwtService, CustomUserDetailsService)`; sin anotaciones de Spring.

`doFilterInternal`:

1. Lee `Authorization`; si es `null` o no empieza con `"Bearer "` → `chain.doFilter` y retorna (CA-14).
2. Dentro de un `try` que solo envuelve la autenticación: `email = jwtService.extractUsername(token)`; `user = userDetailsService.loadUserByUsername(email)`; si `user.isEnabled()` → `SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()))` (RN-05: las autoridades salen de la BD, no del token).
3. `catch (RuntimeException e)` (cubre `JwtException`, `IllegalArgumentException`, `UsernameNotFoundException`, errores de BD): `SecurityContextHolder.clearContext()` y log a nivel `debug` (RN-06, CA-15 a CA-18).
4. `chain.doFilter(request, response)` **fuera** del `try`, para no tragar excepciones de la cadena.

Registro en `WebSecurityConfig.securityRestFilterChain`: el método recibe `IJwtService` y `CustomUserDetailsService` como parámetros y agrega `.addFilterBefore(new JwtAuthenticationFilter(jwtService, userDetailsService), UsernamePasswordAuthenticationFilter.class)`. El filtro corre también en `/rest/public/**`: un token inválido ahí se ignora (CA-09) y uno válido autentica sin efecto negativo (CA-19).

## 7. Seguridad y configuración

| Archivo | Cambio |
|---------|--------|
| `WebSecurityConfig` | Solo la cadena `@Order(1)`: parámetros y `addFilterBefore` de §6.5. `@Order(2)`/`@Order(3)` intactas (CA-25/26). |
| `application.properties` | `app.jwt.secret=${JWT_SECRET:<Base64 de 32+ bytes de desarrollo>}` y `app.jwt.expiration-ms=${JWT_EXPIRATION_MS:86400000}`. La clave de desarrollo se genera una vez (p. ej. `openssl rand -base64 32`) y se commitea solo como valor de dev; en producción se define `JWT_SECRET`. |
| `pom.xml` | Sin dependencias nuevas (jjwt 0.12.6 ya está). Ver el riesgo de Jackson en §11. |
| `RestExceptionHandler` | Handler de §6.4. |

## 8. Estrategia de pruebas

Fixtures y convención en §9.

**`JwtServiceTest`** (`src/test/java/com/icesi/security/`, unitaria sin Spring)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Token generado contiene `sub`, `accountId`, `name`, `authorities`, `iat`, `exp` | CA-02, RN-03 | claims iguales a los del `SecurityUser` |
| `exp − iat` = `expirationMs` | CA-02 | diferencia en segundos coincide |
| `extractUsername` de un token válido | CA-12 | devuelve el correo |
| Firma alterada / otra clave / texto basura | CA-15 | `JwtException` o `IllegalArgumentException` |
| Token vencido | CA-16 | `ExpiredJwtException` |
| Secreto no Base64 | CA-28 | `IllegalStateException` con mensaje en español |
| Secreto Base64 de 16 bytes | CA-28, RN-04 | `IllegalStateException` |
| Secreto Base64 de 32 bytes | CA-29 | construye sin error |

**`AuthServiceImplTest`** (`src/test/java/com/icesi/mocks/`, Mockito)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Credenciales correctas de cuenta activa | CA-01, RN-01 | devuelve el token del `IJwtService` |
| Correo inexistente (`UsernameNotFoundException`) | CA-05, RN-02 | `BadCredentialsException("Credenciales inválidas.")` |
| Contraseña incorrecta | CA-04, RN-02 | misma excepción y mensaje |
| Cuenta inactiva con contraseña correcta | CA-06, RN-01/02 | misma excepción; no se llama a `generateToken` |
| Correo con mayúsculas y espacios | CA-03, RN-10 | se pasa a `loadUserByUsername` y funciona (la normalización vive allí; se verifica además en integración) |

**`JwtAuthenticationFilterTest`** (`src/test/java/com/icesi/security/`, `MockHttpServletRequest` + mocks)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Sin `Authorization` | CA-14 | contexto sin autenticación; `doFilter` invocado |
| Esquema `Basic` | CA-14 | igual |
| Token válido, usuario activo | CA-12, RN-05 | principal es `SecurityUser` con id, correo, nombre y autoridades **de la BD** |
| Token con `authorities` distintas a las de la BD | RN-05 | manda la BD |
| Token inválido (lanza `JwtException`) | CA-15, RN-06 | sin autenticación, no propaga la excepción, la cadena continúa |
| `UsernameNotFoundException` | CA-18 | sin autenticación |
| Usuario inactivo | CA-17 | sin autenticación |
| Excepción de la cadena posterior | RN-06 | se propaga (no se traga) |

**`RestExceptionHandlerTest`** (existente): agregar caso `AuthenticationException` → 401, `detail` = "Credenciales inválidas." (CA-04).

**`AuthRestControllerIntegrationTest`** (`src/test/java/com/icesi/security/`, `@SpringBootTest @AutoConfigureMockMvc`, semilla `dev`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Login de `laura.perez` con `password123` | CA-01, CA-02 | 200; cuerpo solo con `accessToken` no vacío; sin `password`/`hash` (CA-10, RN-11) |
| Login con `"  LAURA.PEREZ@icesi.edu.co "` | CA-03 | 200 |
| Contraseña incorrecta | CA-04 | 401 `ProblemDetail`, `detail` "Credenciales inválidas." |
| Correo inexistente | CA-05 | 401, cuerpo idéntico al anterior |
| Cuenta inactiva de la semilla | CA-06, CA-30 | 401, cuerpo idéntico |
| `email` ausente / vacío / en blanco; `password` igual | CA-07 | 400 con `errors.email` / `errors.password` en español |
| JSON mal formado | CA-08 | 400 `ProblemDetail` |
| Login con `Authorization: Bearer basura` | CA-09 | 200 con credenciales correctas |
| Respuesta de éxito y de error | CA-10 | sin sesión ni `Set-Cookie: JSESSIONID` |
| Token válido hacia `/rest/no-existe` | CA-11 | 404 |
| Token válido hacia `/rest/public/no-existe` | CA-19 | 404 |
| Sin cabecera / esquema `Basic` hacia `/rest/no-existe` | CA-14 | 401 sin cuerpo |
| Token con firma alterada / firmado con otra clave | CA-15 | 401 sin cuerpo |
| Token vencido (armado con `TestTokens`) | CA-16 | 401 |
| Cuenta desactivada **después** de emitir el token (`@Transactional`: crea una cuenta, emite el token, la pasa a 'I', `flush`) | CA-17 | 401 |
| Token de una cuenta inexistente (`sub` que no está en la BD, firmado con la clave correcta) | CA-18 | 401 |
| Cambio de rol aplicado de inmediato | RN-05 | la autoridad efectiva sigue a la BD (cubierto por la prueba del filtro) |

**Regresión MVC** (en `MvcRegressionTest`, mismo paquete)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `GET /mvc/admin/users` con `Authorization: Bearer <token de admin>` | CA-20 | redirige (302) a `/mvc/auth/login` |
| `GET /mvc/auth/login` sin token | CA-25 | 200 |
| `GET /mvc/admin/users` sin sesión | CA-25 | redirige al login |
| `GET /h2-console/` y ruta desconocida fuera de `/rest` y `/mvc` | CA-26 | igual que antes (`permitAll` / `denyAll`) |
| `RestSecurityIntegrationTest` existente | CA-27 | sin cambios, sigue verde |

CA-13 (403 de extremo a extremo con `@PreAuthorize`) queda para el primer feature con controlador (spec §7); aquí solo lo cubre `RestExceptionHandlerTest`. CA-21 a CA-24 se validan con el Collection Runner (§10); CA-27 con `./mvnw clean test`.

## 9. Datos falsos

**Fixtures de prueba**

- `TestAccounts` (`src/test/java/com/icesi/security/`): `activeUser()` y `inactiveUser()` construyen `AccessAccount` con `AccessAccount.builder()` y roles/permisos con los builders de `Role`/`Permission` (`ROLE_USER` + `FINANCE_READ`, `FINANCE_WRITE`, `SAVINGS_MANAGE`); `securityUserOf(account)` devuelve `new SecurityUser(account)`.
- `TestTokens`: `valid(secret, SecurityUser)`, `expired(secret, SecurityUser)` y `signedWithOtherKey(SecurityUser)` con `Jwts.builder()` directo, sin pasar por `JwtService`; la clave de las pruebas de integración se lee con `@Value("${app.jwt.secret}")`.
- Secretos de las pruebas unitarias: Base64 de 32 bytes generado en la prueba (`Encoders.BASE64.encode(Jwts.SIG.HS256.key().build().getEncoded())`).

**`data.sql` (dev), agregado al final** (la cuenta nueva recibe el siguiente id identity, sin chocar con los inserts previos, que usan ids explícitos). El hash es el mismo de Laura (`password123`):

```sql
-- auth-jwt: cuenta USER inactiva para probar el rechazo de login (CA-06, CA-30)
INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('camilo.inactivo@icesi.edu.co', '$2a$12$j5CWOgDyvqBG9uGeo8IYVOLSvJ7cHkpdLlLmX3yPTVEaO5d4hSBdK', 'Camilo Inactivo', NULL, 'I', '2026-03-01');

INSERT INTO access_account_roles (access_account_id, role_id)
SELECT a.id, r.id FROM access_accounts a, roles r
WHERE a.email = 'camilo.inactivo@icesi.edu.co' AND r.name = 'USER';
```

Sin `user_settings`: no hace falta para autenticarse y evita inventar programa/moneda. Verificar en la tarea que `/mvc/admin/users` lista la cuenta sin error (ver §11).

## 10. Postman

Archivo: `src/test/postman/finanzas-personales.postman_collection.json` (colección nueva `Finanzas Personales API`; la crea este feature).

Variables de colección (CA-21): `baseUrl` = `http://localhost:8080/finanzas-personales`, `adminEmail` = `admin.sistema@icesi.edu.co`, `adminPassword` = `password123`, `userEmail` = `laura.perez@icesi.edu.co`, `userPassword` = `password123`, `inactiveEmail` = `camilo.inactivo@icesi.edu.co`, `inactivePassword` = `password123`, `tokenAdmin` y `tokenUser` vacías.

Carpeta `0 - Login` (sin subcarpetas `Casos felices`/`Casos de error`: la convención las pide por feature, pero aquí el orden importa porque los dos primeros guardan los tokens; se dejan primero los felices y luego los de error en la misma carpeta, con prefijo en el nombre). Si la persona prefiere subcarpetas, es un cambio de forma sin efecto en las pruebas.

| Orden | Request | Variables que usa / guarda | Tests |
|-------|---------|----------------------------|-------|
| 1 | `POST {{baseUrl}}/rest/public/auth/login` — Login admin | usa `adminEmail`, `adminPassword`; guarda `tokenAdmin` | 200; `accessToken` presente y no vacío; el cuerpo no contiene `password`; guarda token con `pm.collectionVariables.set` |
| 2 | `POST …/login` — Login usuario | usa `userEmail`, `userPassword`; guarda `tokenUser` | ídem |
| 3 | `POST …/login` — Contraseña incorrecta | usa `userEmail` | 401; `detail` = "Credenciales inválidas." |
| 4 | `POST …/login` — Campos vacíos (`{"email":"","password":""}`) | — | 400; `errors.email` y `errors.password` presentes |
| 5 | `POST …/login` — Correo inexistente | — | 401; mismo `detail` que el 3 |
| 6 | `POST …/login` — Cuenta inactiva con contraseña correcta | usa `inactiveEmail`, `inactivePassword` | 401; mismo `detail` que el 3 |
| 7 | `GET {{baseUrl}}/rest/no-existe` — Sin token | — | 401 |
| 8 | `GET {{baseUrl}}/rest/no-existe` — Token alterado (`Bearer {{tokenUser}}x`) | usa `tokenUser` | 401 |
| 9 | `GET {{baseUrl}}/rest/no-existe` — Token válido | usa `tokenUser` | 404 (CA-11: autenticado) |

Cada request tiene su script post-response con `pm.test`. El 403 y el 404 por recurso ajeno no aplican a este feature (no hay recursos); los aportarán los demás. CA-17 no se prueba en Postman (RN-14).

## 11. Riesgos y decisiones

- **jjwt-jackson vs Jackson 3** — `architecture.md` pide verificarlo. Boot 4 usa `tools.jackson.*`; `jjwt-jackson` 0.12.6 usa `com.fasterxml.jackson.databind` (Jackson 2), que llega como dependencia transitiva y está en el repositorio local (2.21.5). Se espera que funcione aislado de Jackson 3. La primera tarea corre `JwtServiceTest` para confirmarlo; si falla, se cambia `jjwt-jackson` por `jjwt-gson` (única modificación de `pom.xml` permitida).
- **Filtro con `new`, no `@Component`** — un bean `Filter` se registra para todas las rutas y rompería el aislamiento del MVC (RN-07, CA-25). Se pasa por parámetros de la cadena.
- **`catch (RuntimeException)` en el filtro** — más amplio que `JwtException`, a propósito: RN-06 prohíbe propagar. Una caída de la BD también termina en 401; se registra en `debug`.
- **`AuthenticationException` → 401 con mensaje fijo** — descartado usar `ex.getMessage()` para no filtrar texto de excepciones internas (p. ej. «Usuario no encontrado: …»).
- **Sin `AuthenticationManager`** — descartado por `architecture.md` (más piezas y no lo necesitamos); el costo es repetir `matches` y `isEnabled` en `AuthServiceImpl`.
- **Timing de correo inexistente** — no se ejecuta un `matches` ficticio para igualar tiempos; no está en la spec (enumeración por tiempo queda en «bloqueo/límite de peticiones», fuera de alcance). Se puede abrir como pregunta para `sdd-clarify` si se quiere.
- **Cuenta inactiva en la semilla sin `user_settings`** — si alguna vista MVC (`usuarios/list.html`, `usuarios/edit.html`) asume `userSettings` no nulo, fallaría al listar. La tarea de la semilla incluye abrir esa vista; si falla, se agrega el `user_settings` copiando los valores de Mateo (cambia solo `data.sql`).
- **Carpeta `0 - Login` sin `Casos felices`/`Casos de error`** — desviación menor de `conventions.md` justificada en §10.
- **Contradicciones con la memoria** — ninguna bloqueante. Propuestas de actualización al cerrar el feature (a confirmar por la persona): en `architecture.md`, quitar la marca «(objetivo)» de la cadena de la API y del filtro/`JwtService`, y registrar `IJwtService`/`JwtService` en `security`, `IAuthService`/`AuthServiceImpl` en `service`, `AuthRestController` en `controller/rest`, y `LoginRequest`/`TokenResponse` en `dto`; en `prd.md`, listar `camilo.inactivo@icesi.edu.co` como usuario semilla inactivo.
- **Nota de slug** — se invocó el plan como `jwt-auth`, pero el slug válido (spec y backlog de `prd.md`) es `auth-jwt`; se usó ese.
