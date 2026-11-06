# Tasks: Autenticación JWT de la API REST

| Campo | Valor |
|-------|-------|
| Slug | `auth-jwt` |
| Plan | [`plan/auth-jwt.md`](../plan/auth-jwt.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-auth-jwt` |
| Estado | Implementado |
| Bloqueos externos | Ninguno (`rest-foundation` ya está implementado). |

## Progreso

- [x] T01 — `IJwtService`/`JwtService`, configuración `app.jwt.*` y fixtures de prueba
- [x] T02 — `IAuthService`/`AuthServiceImpl` [P con T03, T04 y T06]
- [x] T03 — Handler de `AuthenticationException` en `RestExceptionHandler` [P con T02, T04 y T06]
- [x] T04 — Cuenta `USER` inactiva en `data.sql` [P con T02, T03 y T06]
- [x] T05 — DTOs y `AuthRestController` (`POST /rest/public/auth/login`)
- [x] T06 — `JwtAuthenticationFilter` [P con T02, T03 y T04]
- [x] T07 — Registrar el filtro en la cadena `@Order(1)` y pruebas de integración
- [x] T08 — Colección de Postman con la carpeta `0 - Login`
- [x] T09 — Verificación final

Orden: T01 primero (T02 y T06 la usan). T02, T03, T04 y T06 son independientes entre sí. T05 requiere T02, T03 y T04. T07 requiere T05 y T06. T08 requiere T07. No se tocan `controller/mvc`, `templates/` ni las cadenas `@Order(2)` y `@Order(3)`. Pruebas con `@DisplayName` en español citando CA/RN. CA-13 queda para el primer feature con `@PreAuthorize`.

---

## T01 — `IJwtService`/`JwtService`, configuración `app.jwt.*` y fixtures de prueba

**Cubre:** RN-03, RN-04, RN-06, CA-02, CA-15, CA-16, CA-28, CA-29 (plan §6.1, §7, §9)
**Depende de:** —

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/security/IJwtService.java`
- `[nuevo]` `src/main/java/com/icesi/security/JwtService.java`
- `[modificar]` `src/main/resources/application.properties`
- `[nuevo]` `src/test/java/com/icesi/security/JwtServiceTest.java`
- `[nuevo]` `src/test/java/com/icesi/security/TestAccounts.java`
- `[nuevo]` `src/test/java/com/icesi/security/TestTokens.java`

**Cambios**

- `IJwtService`: `String generateToken(SecurityUser user)` y `String extractUsername(String token)`.
- `JwtService` (`@Service`): constructor con `@Value("${app.jwt.secret}")` y `@Value("${app.jwt.expiration-ms}")`; decodifica con `Decoders.BASE64`, y si no es Base64 o tiene menos de 32 bytes lanza `IllegalStateException` con mensaje en español. `generateToken` con claims `sub`, `accountId`, `name`, `authorities`, `iat`, `exp` firmado HS256; `extractUsername` con `Jwts.parser().verifyWith(key)`.
- `application.properties`: `app.jwt.secret=${JWT_SECRET:<Base64 de 32+ bytes de desarrollo>}` (generado con `openssl rand -base64 32`) y `app.jwt.expiration-ms=${JWT_EXPIRATION_MS:86400000}`.
- Fixtures: `TestAccounts` (`activeUser()`, `inactiveUser()`, `securityUserOf`) y `TestTokens` (`valid`, `expired`, `signedWithOtherKey`) como en el plan §9.
- **Verificar la compatibilidad de `jjwt-jackson` con Jackson 3**: si `JwtServiceTest` falla por Jackson, cambiar `jjwt-jackson` por `jjwt-gson` en `pom.xml` y anotarlo en el informe.

**Validación**

- `./mvnw clean test` en verde.
- `JwtServiceTest` cubre los 8 casos del plan §8 (claims, vigencia, firma alterada, otra clave, vencido, secreto no Base64, secreto de 16 bytes, secreto de 32 bytes).
- La aplicación arranca (`FinanzasPersonalesApplicationTests`) sin definir `JWT_SECRET`.

**Commit:** `feat(auth-jwt): add JWT service and configuration (auth-jwt T01)`

---

## T02 — `IAuthService`/`AuthServiceImpl` [P]

**Cubre:** RN-01, RN-02, RN-10, RN-11, CA-01, CA-03, CA-04, CA-05, CA-06 (plan §6.2)
**Depende de:** T01

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/IAuthService.java`
- `[nuevo]` `src/main/java/com/icesi/service/impl/AuthServiceImpl.java`
- `[nuevo]` `src/test/java/com/icesi/mocks/AuthServiceImplTest.java`

**Cambios**

- `IAuthService#login(String email, String password)` devuelve el `accessToken`.
- `AuthServiceImpl` (`@Service`, `@RequiredArgsConstructor`, `@Transactional(readOnly = true)`): usa `CustomUserDetailsService`, `PasswordEncoder` e `IJwtService`. Correo inexistente (`UsernameNotFoundException`), contraseña incorrecta o `!isEnabled()` → `BadCredentialsException("Credenciales inválidas.")` con el mismo mensaje en los tres casos. Sin `AuthenticationManager`.
- Pruebas con Mockito para los 5 casos del plan §8.

**Validación**

- `./mvnw clean test` en verde.
- `AuthServiceImplTest` pasa, incluida la verificación de que con cuenta inactiva no se llama a `generateToken`.

**Commit:** `feat(auth-jwt): add login service (auth-jwt T02)`

---

## T03 — Handler de `AuthenticationException` en `RestExceptionHandler` [P]

**Cubre:** RN-02, CA-04 (plan §6.4)
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/exception/RestExceptionHandler.java`
- `[modificar]` `src/test/java/com/icesi/exception/RestExceptionHandlerTest.java`

**Cambios**

- Agregar `@ExceptionHandler(AuthenticationException.class)` que responde 401 con `detail` fijo "Credenciales inválidas." (no `ex.getMessage()`).
- Prueba: `BadCredentialsException` y otra subclase (`UsernameNotFoundException`) → 401 con el mismo `detail`. Las pruebas existentes del handler siguen sin cambios.

**Validación**

- `./mvnw clean test` en verde.
- Los casos nuevos de `RestExceptionHandlerTest` pasan.

**Commit:** `feat(auth-jwt): map authentication errors to 401 problem detail (auth-jwt T03)`

---

## T04 — Cuenta `USER` inactiva en `data.sql` [P]

**Cubre:** RN-14, CA-30 (plan §9)
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/resources/data.sql`

**Cambios**

- Agregar al final los dos `INSERT` del plan §9: cuenta `camilo.inactivo@icesi.edu.co` (estado 'I', hash de `password123`) y su rol `USER`.
- Sin `user_settings`. Si `/mvc/admin/users` falla al listarla por `userSettings` nulo, agregar su `user_settings` copiando los valores de Mateo y anotarlo en el informe.

**Validación**

- `./mvnw clean test` en verde (el contexto carga la semilla).
- Arrancar en `dev`, iniciar sesión en el MVC como admin y abrir `/mvc/admin/users`: lista la cuenta nueva sin error.
- Intentar el login MVC con `camilo.inactivo@icesi.edu.co` / `password123`: rechazado.

**Commit:** `feat(auth-jwt): seed an inactive user account (auth-jwt T04)`

---

## T05 — DTOs y `AuthRestController`

**Cubre:** E1, HU-01, RN-08, RN-09, RN-11, CA-01, CA-03 a CA-08, CA-10 (plan §2, §3, §6.3)
**Depende de:** T02, T03, T04

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/request/LoginRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/TokenResponse.java`
- `[nuevo]` `src/main/java/com/icesi/controller/rest/AuthRestController.java`
- `[nuevo]` `src/test/java/com/icesi/security/AuthRestControllerIntegrationTest.java`

**Cambios**

- `LoginRequest` con `@NotBlank` y los mensajes en español del plan §3 (sin `@Size` ni `@Email`); `TokenResponse(String accessToken)`.
- `AuthRestController`: `@RequestMapping("/rest/public/auth")`, `POST /login` con `@Valid`, responde `200` con `TokenResponse`. Sin `@PreAuthorize` (es público). Sin mapper (plan §4).
- Prueba de integración (`@SpringBootTest @AutoConfigureMockMvc`, semilla `dev`) con los casos de login del plan §8: éxito de `laura.perez` con claims y sin `password`/hash, correo con mayúsculas y espacios, contraseña incorrecta, correo inexistente, cuenta inactiva (cuerpos 401 idénticos), `email`/`password` ausentes, vacíos o en blanco, JSON mal formado, y ausencia de `JSESSIONID`/sesión.

**Validación**

- `./mvnw clean test` en verde.
- Los casos de login de `AuthRestControllerIntegrationTest` pasan.

**Commit:** `feat(auth-jwt): add login endpoint (auth-jwt T05)`

---

## T06 — `JwtAuthenticationFilter` [P]

**Cubre:** RN-05, RN-06, RN-07, CA-12, CA-14 a CA-18 (plan §6.5)
**Depende de:** T01

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/security/JwtAuthenticationFilter.java`
- `[nuevo]` `src/test/java/com/icesi/security/JwtAuthenticationFilterTest.java`

**Cambios**

- `JwtAuthenticationFilter extends OncePerRequestFilter`, sin anotaciones de Spring (no es bean); constructor `(IJwtService, CustomUserDetailsService)`.
- Lógica según el plan §6.5: sin `Bearer ` deja pasar; con token válido y usuario habilitado autentica con el `SecurityUser` recargado (autoridades de la BD); `catch (RuntimeException)` limpia el contexto y registra en `debug`; `chain.doFilter` fuera del `try`.
- Pruebas con `MockHttpServletRequest` y mocks para los 8 casos del plan §8 (sin cabecera, `Basic`, token válido, autoridades distintas en el token, token inválido, usuario inexistente, usuario inactivo, excepción de la cadena que se propaga).

**Validación**

- `./mvnw clean test` en verde.
- `JwtAuthenticationFilterTest` pasa; el contexto de seguridad se limpia entre pruebas.

**Commit:** `feat(auth-jwt): add JWT authentication filter (auth-jwt T06)`

---

## T07 — Registrar el filtro en la cadena `@Order(1)` y pruebas de integración

**Cubre:** HU-02, HU-04, RN-07, CA-09, CA-11, CA-14 a CA-20, CA-25, CA-26 (plan §6.5, §7, §8)
**Depende de:** T05, T06

**Archivos**

- `[modificar]` `src/main/java/com/icesi/config/WebSecurityConfig.java`
- `[modificar]` `src/test/java/com/icesi/security/AuthRestControllerIntegrationTest.java`

**Cambios**

- `securityRestFilterChain` recibe `IJwtService` y `CustomUserDetailsService` y agrega `.addFilterBefore(new JwtAuthenticationFilter(...), UsernamePasswordAuthenticationFilter.class)`. No se crea ningún `@Bean` de filtro; `@Order(2)` y `@Order(3)` quedan intactas.
- Agregar a `AuthRestControllerIntegrationTest` los casos de token del plan §8: login con `Authorization: Bearer basura` (CA-09), token válido hacia `/rest/no-existe` → 404 (CA-11), hacia `/rest/public/no-existe` → 404 (CA-19), sin cabecera o `Basic` → 401 sin cuerpo, firma alterada y otra clave → 401, vencido → 401, cuenta desactivada después de emitir el token (`@Transactional`) → 401 (CA-17), `sub` de cuenta inexistente → 401 (CA-18).
- Sin pruebas de regresión del MVC (decisión de la persona): CA-20, CA-25 y CA-26 se verifican a mano en T09.

**Validación**

- `./mvnw clean test` en verde, incluidos `RestSecurityIntegrationTest` y las pruebas MVC existentes (CA-27).
- Verificar con un request manual (o MockMvc) que una ruta `/mvc/**` no ejecuta el filtro JWT.

**Commit:** `feat(auth-jwt): register JWT filter in the REST security chain (auth-jwt T07)`

---

## T08 — Colección de Postman con la carpeta `0 - Login`

**Cubre:** HU-03, CA-21 a CA-24 (plan §10)
**Depende de:** T07

**Archivos**

- `[nuevo]` `src/test/postman/finanzas-personales.postman_collection.json`

**Cambios**

- Colección `Finanzas Personales API` con las variables de colección del plan §10 (`baseUrl`, `adminEmail`, `adminPassword`, `userEmail`, `userPassword`, `inactiveEmail`, `inactivePassword`, `tokenAdmin`, `tokenUser`).
- Carpeta `0 - Login` con los 9 requests del plan §10, en ese orden; los dos primeros guardan `tokenAdmin` y `tokenUser` con `pm.collectionVariables.set`. Cada request con su `pm.test` (código y cuerpo).

**Validación**

- Importar en Postman, levantar la app en `dev` (base recién iniciada) y ejecutar la colección en el Collection Runner: los 9 requests pasan.
- `./mvnw clean test` en verde (no cambia código).

**Commit:** `test(auth-jwt): add Postman collection with login folder (auth-jwt T08)`

---

## T09 — Verificación final

**Cubre:** todo el feature

**Validación**

- [x] `./mvnw clean verify` en verde (211 pruebas, WAR generado).
- [x] Carpeta `0 - Login` ejecutada en el Collection Runner sobre una base recién iniciada: todos los tests pasaron (confirmado por la persona).
- [x] La aplicación no arranca con `JWT_SECRET` inválido (no Base64 y de 128 bits) y arranca sin definirla (CA-28, CA-29).
- [x] Login MVC de admin OK, de la cuenta inactiva rechazado, login y lista de usuarios responden (CA-25). Logout y acceso denegado no se probaron a mano.
- [x] A mano (curl): un token JWT de admin enviado a `/mvc/admin/users` redirige al login (CA-20); `/h2-console/` sigue accesible y una ruta desconocida da 403 (CA-26); `/mvc/admin/users` lista `camilo.inactivo@icesi.edu.co` sin error (CA-30).
- [x] Toda HU y RN de la spec está cubierta (trazabilidad del plan §1); CA-13 queda pendiente del primer controlador con `@PreAuthorize`.
- [x] `architecture.md`: quitar las marcas «(objetivo)» de lo que ya existe (cadena de la API, `security`, `AuthRestController`, `IAuthService`, DTOs de login, colección de Postman).
- [x] Estados actualizados: spec, plan y tasks → `Implementado`.

**Commit:** `chore(auth-jwt): verify feature (auth-jwt T09)` (solo si hubo cambios)
