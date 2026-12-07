# Tasks: Panel MVC solo para administradores y marca Squared²

| Campo | Valor |
|-------|-------|
| Slug | `mvc-admin-only` |
| Plan | [`plan/mvc-admin-only.md`](../plan/mvc-admin-only.md) |
| Responsable | Jhostin |
| Rama | `feature/mvc-admin-only` |
| Estado | Implementado |
| Bloqueos externos | Ninguno |

## Progreso

- [x] T01 — Cargar una cuenta con sus permisos por id
- [x] T02 — Eliminar el registro del MVC y enlazar la app web
- [x] T03 — Login del panel solo para `ADMIN`
- [x] T04 — Revisar la cuenta en cada petición
- [x] T05 — Marca Squared² en el MVC [P]
- [x] T06 — Marca Squared² en Swagger [P]
- [x] T07 — README y memoria
- [x] T08 — Verificación final

Orden: T01 y T02 son independientes entre sí; T03 va después de T02; T04 necesita T01 y T03. T05 (después de T02) y T06 no dependen del resto.

---

## T01 — Cargar una cuenta con sus permisos por id

**Cubre:** RN-06 (plan §5 y §6)
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/IAccessAccountRepository.java`
- `[modificar]` `src/main/java/com/icesi/security/CustomUserDetailsService.java`
- `[modificar]` `src/test/java/com/icesi/mocks/CustomUserDetailsServiceTest.java`
- `[nuevo]` `src/test/java/com/icesi/repository/AccessAccountAuthoritiesRepositoryTest.java`

**Cambios**

- `findWithAuthoritiesById(Long id)` con `@EntityGraph(attributePaths = {"userSettings", "roles", "roles.permissions"})`.
- `loadById(Long id)`: `@Transactional(readOnly = true)`, devuelve `Optional<SecurityUser>`.
- `findByEmail` y `loadUserByUsername` no cambian.

**Validación**

- `./mvnw clean test` en verde.
- La prueba de repositorio limpia el contexto de persistencia y comprueba que preferencias, roles y permisos quedan inicializados; el SQL del log muestra una sola consulta.
- `loadById` devuelve el usuario para un id existente y vacío para uno inexistente.

**Commit:** `feat(mvc-admin-only): load account authorities by id in one query (mvc-admin-only T01)`

---

## T02 — Eliminar el registro del MVC y enlazar la app web

**Cubre:** HU-02: CA-08 a CA-12, CA-28, RN-03, RN-09
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/mvc/AuthController.java`
- `[modificar]` `src/main/java/com/icesi/config/WebSecurityConfig.java`
- `[modificar]` `src/main/resources/templates/auth/login.html`
- `[modificar]` `src/main/resources/application.properties`
- `[borrar]` `src/main/resources/templates/auth/register.html`
- `[borrar]` `src/main/java/com/icesi/dto/RegisterForm.java`
- `[nuevo]` `src/test/java/com/icesi/controller/mvc/AuthControllerTest.java`
- `[borrar]` `src/test/java/com/icesi/controller/mvc/AuthControllerRegisterTest.java` (prueba la función eliminada)

**Cambios**

- Quitar `GET` y `POST /register` de `AuthController` y su dependencia de `IAccessAccountService`.
- Quitar `/mvc/auth/register` del `permitAll`.
- `app.web.url=${APP_WEB_URL:http://localhost:5173/finanzas-personales-front/}`; `AuthController` la recibe por constructor y la pone en el modelo como `webAppUrl`.
- En `login.html`, reemplazar «Regístrate» por el enlace «Ir a la aplicación web».

**Validación**

- `./mvnw clean test` en verde.
- `AuthControllerTest`: sin enlace de registro y con la URL por defecto; otra URL llega al modelo; anónimo en `/mvc/auth/register` (GET y POST) → `302` al login; `ADMIN` → `404`; el número de cuentas no cambia.

**Commit:** `feat(mvc-admin-only): remove MVC registration and link the web app (mvc-admin-only T02)`

---

## T03 — Login del panel solo para `ADMIN`

**Cubre:** HU-01: CA-01 a CA-05, CA-07, RN-01, RN-02, RN-04
**Depende de:** T02

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/security/NotAdminAccountException.java`
- `[modificar]` `src/main/java/com/icesi/security/SecurityUser.java`
- `[modificar]` `src/main/java/com/icesi/config/WebSecurityConfig.java`
- `[modificar]` `src/main/java/com/icesi/controller/mvc/AuthController.java`
- `[nuevo]` `src/test/java/com/icesi/security/MvcAdminLoginIntegrationTest.java`
- `[modificar]` `src/test/java/com/icesi/security/DocsSecurityRegressionTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/mvc/AuthControllerTest.java`

**Cambios**

- `SecurityUser.isAdmin()`; `NotAdminAccountException extends AccountStatusException`.
- Cadena `@Order(2)`: `DaoAuthenticationProvider` con `postAuthenticationChecks` dentro de un `ProviderManager` sin padre (ninguno es bean); `anyRequest().hasRole("ADMIN")` salvo el login.
- `DelegatingAuthenticationFailureHandler`: `NotAdminAccountException` → `?notAdmin=true`; lo demás → `?error=true`.
- `AuthController`: `?notAdmin` muestra «El panel es solo para administradores.».
- `DocsSecurityRegressionTest`: el login válido usa `admin@example.com`.

**Validación**

- `./mvnw clean test` en verde.
- `MvcAdminLoginIntegrationTest`: entran `admin` y una cuenta `ADMIN` + `USER`; `laura.perez` y `sin.permisos` van a `?notAdmin=true` y con esa sesión `/mvc` redirige al login; clave errónea y cuenta inactiva van a `?error=true`; la cuenta rechazada obtiene token por la API.

**Commit:** `feat(mvc-admin-only): restrict panel login to administrators (mvc-admin-only T03)`

---

## T04 — Revisar la cuenta en cada petición

**Cubre:** HU-05: CA-23 a CA-27; CA-06, RN-06, RN-07, RN-08
**Depende de:** T01, T03

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/security/AdminSessionFilter.java`
- `[modificar]` `src/main/java/com/icesi/config/WebSecurityConfig.java`
- `[modificar]` `src/main/java/com/icesi/controller/mvc/AuthController.java`
- `[nuevo]` `src/test/java/com/icesi/security/MvcSessionRevalidationIntegrationTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/mvc/UserControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/mvc/AuthControllerTest.java`

**Cambios**

- `AdminSessionFilter` según el plan §6; no se aplica a `/mvc/auth/login`; se instancia con `new` y va antes de `LogoutFilter`.
- `AuthController`: `?expired` muestra «Tu sesión se cerró porque tu cuenta cambió. Inicia sesión de nuevo.».
- `UserControllerTest`: usar la cuenta semilla persistida; las variantes sin permiso quitan el permiso al rol `ADMIN` dentro de la transacción; «una cuenta `USER` no entra» espera `?expired=true`.
- `AuthControllerTest`: el `ADMIN` de las pruebas de registro pasa a ser la cuenta persistida.

**Validación**

- `./mvnw clean test` en verde.
- `MvcSessionRevalidationIntegrationTest` cubre todos los casos de la tabla del plan §8, incluido que un `POST` revocado no cambia datos y que una cuenta intacta no se cierra.

**Commit:** `feat(mvc-admin-only): revalidate the account on every panel request (mvc-admin-only T04)`

---

## T05 — Marca Squared² en el MVC [P]

**Cubre:** CA-14, CA-15, CA-17, RN-05
**Depende de:** T02

**Archivos**

- `[modificar]` `src/main/resources/templates/fragments/layout.html`
- `[modificar]` `src/main/resources/templates/auth/login.html`
- `[modificar]` `src/test/java/com/icesi/controller/mvc/AuthControllerTest.java`

**Cambios**

- `<title>` «<pantalla> · Squared²».
- Barra y login: `Squared<sup>²</sup>` con `aria-label="Squared²"`; en el login, «Panel de administración» debajo. Colores, fuente e ícono sin cambios.

**Validación**

- `./mvnw clean test` en verde.
- Las pruebas comprueban título, marca y subtítulo, y que el login y la barra ya no dicen «Finanzas Personales».

**Commit:** `style(mvc-admin-only): apply Squared² brand to the panel (mvc-admin-only T05)`

---

## T06 — Marca Squared² en Swagger [P]

**Cubre:** CA-16, CA-17, RN-05
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/config/OpenApiConfig.java`
- `[modificar]` `src/test/java/com/icesi/config/OpenApiConfigTest.java`
- `[modificar]` `src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java`

**Cambios**

- Título «Squared² API»; la descripción nombra Squared².

**Validación**

- `./mvnw clean test` en verde, con las dos pruebas esperando el título nuevo.

**Commit:** `docs(mvc-admin-only): rename API docs to Squared² (mvc-admin-only T06)`

---

## T07 — README y memoria

**Cubre:** HU-04: CA-18 a CA-22; plan §11 (memoria)
**Depende de:** T04, T05, T06

**Archivos**

- `[modificar]` `README.md`
- `[modificar]` `.claude/memory/architecture.md`
- `[modificar]` `.claude/memory/conventions.md`

**Cambios**

- README: título «Squared² — API»; línea de registro en «Features» (solo por la API); fila de la cadena 2 (todo `/mvc/**` salvo el login exige `ADMIN`, comprobado en cada petición); URL del panel «administrators only».
- `architecture.md`: cadena 2, `AdminSessionFilter` y `NotAdminAccountException`, sin `RegisterForm`, `AuthController` ya no registra.
- `conventions.md` §MVC: las pruebas del panel usan cuentas persistidas.

**Validación**

- El diff de `README.md` no toca la sección «Deployment» (CA-22).
- Revisión de CA-18 a CA-21 sobre el diff.

**Commit:** `docs(mvc-admin-only): update README and project memory (mvc-admin-only T07)`

---

## T08 — Verificación final

**Cubre:** todo el feature
**Depende de:** T01 a T07

**Validación**

- [x] `./mvnw clean verify` en verde.
- [x] Colección completa de Postman con Newman sobre una base recién iniciada, sin fallos.
- [x] Swagger UI muestra «Squared² API».
- [x] Con la app arrancada: `admin` entra y `laura.perez` es rechazada; desactivar un segundo administrador cierra su sesión abierta; `APP_WEB_URL` cambia el enlace.
- [x] El log muestra una sola consulta del filtro por petición al panel.
- [x] Toda HU y RN de la spec está cubierta.
- [x] Informe en `.claude/tasks/mvc-admin-only-report.md`; estados de spec, plan y tasks → `Implementado`; fila de `AGENTS.md` actualizada.

**Commit:** `chore(mvc-admin-only): verify feature (mvc-admin-only T08)`
