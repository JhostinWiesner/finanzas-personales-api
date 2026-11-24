# Tasks: Gestión de cuentas en el MVC (administración)

| Campo | Valor |
|-------|-------|
| Slug | `mvc-admin-accounts` |
| Plan | [`plan/mvc-admin-accounts.md`](../plan/mvc-admin-accounts.md) |
| Responsable | A — Jhostin |
| Rama | `feature/mvc-admin-accounts` |
| Estado | Implementado |
| Bloqueos externos | Ninguno (`user-profile` y `review-accounts` ya están en `develop`) |

Cada tarea deja el build en verde por sí sola y lleva sus pruebas. Por preferencia de la persona (memoria `feedback_no-commits`), el agente no hace `git commit` ni `git push`: al terminar una tarea la marca `[x]` y deja sugerido el mensaje de commit. La API REST, `WebSecurityConfig`, el modelo y `data.sql` no se tocan. Estas tareas piden explícitamente tocar el módulo MVC (`UserController`, `MvcExceptionHandler` y `templates/usuarios/`); `AuthController`, `RoleController`, `PermissionController` y las demás plantillas no cambian. Los cambios de `architecture.md`, `conventions.md` e índice ya se aplicaron al aprobar el plan.

## Progreso

- [x] T01 — `MvcExceptionHandler` conserva la query string del Referer [P]
- [x] T02 — `search` del servicio y `JpaSpecificationExecutor` en el repositorio [P]
- [x] T03 — `resetPassword` del servicio [P]
- [x] T04 — Listado con búsqueda y filtros (M1)
- [x] T05 — Activar, desactivar y eliminar vuelven con los filtros (M8–M11)
- [x] T06 — Crear cuenta USER o ADMIN (M2, M3)
- [x] T07 — Editar nombre, correo y foto (M4, M5)
- [x] T08 — Restablecer la contraseña de otra cuenta (M6, M7)
- [x] T09 — Verificación final

Orden: T01, T02 y T03 son independientes entre sí (tocan archivos distintos). T04 necesita T02 y T05 necesita T04 (comparten `UserController`, `list.html` y `UserControllerTest`). T06, T07 y T08 se hacen en orden porque modifican los mismos archivos del controlador y de la prueba; T08 necesita T03. T01 debe estar antes de T09, y conviene antes de T05 para probar el regreso con filtros de punta a punta.

---

## T01 — `MvcExceptionHandler` conserva la query string del Referer [P]

**Cubre:** §7 del plan (`MvcExceptionHandler`); HU-06; CA-30, CA-31, CA-32, CA-33; RN-11
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/exception/MvcExceptionHandler.java`
- `[modificar]` `src/test/java/com/icesi/exception/MvcExceptionHandlerTest.java`

**Cambios**

- En `redirectToPreviousPage`, tomar `uri.getRawQuery()` y devolver `"redirect:" + localPath + (rawQuery == null ? "" : "?" + rawQuery)`. Las demás comprobaciones (mismo host, bajo el context path, no empieza por `//`, distinta de `request.getRequestURI()` comparando solo la ruta, `catch IllegalArgumentException`) quedan igual.
- Actualizar el Javadoc del método para decir que conserva la query string.
- En la prueba: reemplazar `queryStringIsDropped` por `queryStringIsKept` (Referer `.../mvc/admin/roles?page=2&q=abc` → `redirect:/mvc/admin/roles?page=2&q=abc`); agregar casos: Referer sin query (sin `?`), query codificada `q=ana%20p%C3%A9rez` intacta, query con otro host / ruta `//` / misma URL / fuera de contexto → ruta por defecto sin query, y query con `{` sin codificar → ruta por defecto.

**Validación**

- `./mvnw clean test` en verde.
- `MvcExceptionHandlerTest` pasa completo, con todos los casos de Referer anteriores intactos.

**Commit:** `fix(mvc): keep the referer query string when redirecting after an error (mvc-admin-accounts T01)`

---

## T02 — `search` del servicio y `JpaSpecificationExecutor` en el repositorio [P]

**Cubre:** §5 y §6 del plan (`search`); HU-02; CA-08, CA-09, CA-10, CA-11, CA-12, CA-34, CA-35, CA-36; RN-08
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/IAccessAccountRepository.java`
- `[modificar]` `src/main/java/com/icesi/service/IAccessAccountService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/AccessAccountServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/AccessAccountServiceImplTest.java`
- `[nuevo]` `src/test/java/com/icesi/repository/AccessAccountSearchIntegrationTest.java`

**Cambios**

- `IAccessAccountRepository` extiende además `JpaSpecificationExecutor<AccessAccount>`; las consultas derivadas existentes no cambian.
- `IAccessAccountService.search(String text, String roleName, String status, Pageable pageable)` devolviendo `Page<AccessAccount>`, con Javadoc que explique los criterios.
- Implementación (`@Transactional(readOnly = true)`): texto recortado y a 100 caracteres máx., vacío → sin criterio, comodines `\`, `%` y `_` escapados, `lower(fullName) LIKE` **OR** `lower(email) LIKE` con `ESCAPE '\'` (`Locale.ROOT`); estado solo `A`/`I` (sin distinguir mayúsculas), otro valor se descarta; rol resuelto con `roleRepository.findByName(trim)` y filtrado por el nombre resuelto, inexistente se descarta; nunca lanza por filtro inválido. Orden fijo `fullName ASC, id ASC` sobre `pageable.getPageNumber()/getPageSize()` (se ignora el `Sort` de entrada); `pageable` nulo → página 0 de 10; página negativa → 0.
- Pruebas unitarias (Mockito, `@Nested` nuevo; captura de `Specification` y `Pageable`) según la tabla del plan: sin criterios, orden fijo, estado inválido, rol inexistente, rol existente, texto recortado a 100, página negativa y `pageable` nulo.
- Prueba de integración sobre H2 (`@Transactional`, `data.sql` de `dev`) según la tabla del plan: texto en nombre y correo sin distinguir mayúsculas ni espacios, `%` y `_` literales (crear una cuenta con `_` en el nombre), rol, estado `I`, combinación, 12 cuentas creadas en dos páginas, sin coincidencias.

**Validación**

- `./mvnw clean test` en verde.
- Pasan los nuevos casos de `search` en `AccessAccountServiceImplTest` y todos los de `AccessAccountSearchIntegrationTest`.
- Las pruebas existentes de `findByStatus`/`findByRoleName` y del resto del servicio siguen en verde.

**Commit:** `feat(accounts): add combinable paginated account search (mvc-admin-accounts T02)`

---

## T03 — `resetPassword` del servicio [P]

**Cubre:** §6 del plan (`resetPassword`); HU-04; CA-22, CA-23, CA-26; RN-05, RN-06 (parte de servicio); C-02
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/IAccessAccountService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/AccessAccountServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/AccessAccountServiceImplTest.java`

**Cambios**

- `void resetPassword(Long id, String newPassword)` en la interfaz, con Javadoc: no pide la anterior, no valida el estado de la cuenta.
- Implementación (`@Transactional` de la clase): `findById(id)` (nulo → `ValidationException`, inexistente → `EntityNotFoundException`), `PasswordPolicy.validatePasswordStrength(newPassword)`, `account.setPasswordHash(passwordEncoder.encode(newPassword))` y `save`. No llama a `passwordEncoder.matches`.
- Pruebas (`@Nested` nuevo): válido (verifica `encode` y `save` con el hash, y `verify(passwordEncoder, never()).matches(...)`), igual a la actual (se guarda), cuenta inactiva (se guarda y el estado no cambia), débil / nula / en blanco (`ValidationException`, nunca `save`), id inexistente (`EntityNotFoundException`) y id nulo (`ValidationException`).

**Validación**

- `./mvnw clean test` en verde.
- Pasan los casos nuevos de `resetPassword`; `changePassword` y el resto del servicio no cambian.

**Commit:** `feat(accounts): add admin password reset to the account service (mvc-admin-accounts T03)`

---

## T04 — Listado con búsqueda y filtros (M1)

**Cubre:** M1 del plan; HU-02; CA-08 a CA-12, CA-14, CA-34, CA-36; RN-01, RN-08
**Depende de:** T02

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/UserListFilter.java`
- `[modificar]` `src/main/java/com/icesi/controller/mvc/UserController.java`
- `[modificar]` `src/main/resources/templates/usuarios/list.html`
- `[nuevo]` `src/test/java/com/icesi/controller/mvc/UserControllerTest.java`

**Cambios**

- `UserListFilter` (`@Data`: `q`, `roleName`, `status`, `page`) según §3 del plan.
- `UserController.list` recibe `@ModelAttribute("filter") UserListFilter`; llama a `accessAccountService.search(q, roleName, status, PageRequest.of(max(0, page), PAGE_SIZE))`; si `page` ≥ `totalPages` y hay resultados, repite la consulta con la última página. Pone en el modelo `usuarios`, `roles` (`roleService.getAll()`) y `filter`. Mantiene `@PreAuthorize("hasAuthority('USER_READ')")`.
- `list.html`: formulario GET (sin CSRF, solo lectura) con campo de búsqueda, selector de rol (opción "Todos"), selector de estado (Todos / Activo `A` / Inactivo `I`), botones Buscar y Limpiar; los enlaces Anterior/Siguiente llevan `page`, `q`, `roleName` y `status`; el mensaje de listado vacío convive con el formulario de filtros visible. Botón "Nueva cuenta" (`sec:authorize="hasAuthority('USER_WRITE')"`) apuntando a `/mvc/admin/users/new` (la ruta se atiende en T06).
- `UserControllerTest` (`@SpringBootTest @AutoConfigureMockMvc @Transactional`, `.with(TestSecurityUsers.asUser(id, "ADMIN", "USER_READ", "USER_WRITE"))`) con los casos de listado del plan: sin filtros, texto + rol + estado, filtros inválidos y página negativa, `page=99` muestra la última página, sin coincidencias conserva `filter`, y sin `USER_READ`/con rol USER acceso denegado.

**Validación**

- `./mvnw clean test` en verde.
- Los casos de listado de `UserControllerTest` pasan.
- Revisión manual (opcional, `./mvnw spring-boot:run`): en `/finanzas-personales/mvc/admin/users` buscar `laura`, filtrar por estado Inactivo y cambiar de página conserva los filtros.

**Commit:** `feat(mvc): add search and role/status filters to the user list (mvc-admin-accounts T04)`

---

## T05 — Activar, desactivar y eliminar vuelven con los filtros (M8–M11)

**Cubre:** M8–M11 del plan; HU-05, HU-06 (parte de éxito); CA-13, CA-28, CA-29; RN-09
**Depende de:** T04 (y T01 para el regreso tras un error)

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/mvc/UserController.java`
- `[modificar]` `src/main/resources/templates/usuarios/list.html`
- `[modificar]` `src/test/java/com/icesi/controller/mvc/UserControllerTest.java`

**Cambios**

- `activate`, `deactivate` y `delete` reciben `@ModelAttribute UserListFilter filter` y, además del redirect actual, agregan con `redirectAttributes.addAttribute` solo los valores no vacíos de `q`, `roleName`, `status` y `page` (mismo helper privado para los tres, incluidas las respuestas de autoprotección). La lógica de autoprotección y los mensajes no cambian; `removeRole` y `assignRole` siguen redirigiendo al detalle.
- `list.html`: los tres formularios POST de cada fila llevan campos ocultos `q`, `roleName`, `status` y `page` con el filtro actual.
- Pruebas: sobre la propia cuenta, `deactivate`, `delete` y `roles/ADMIN/remove` no se ejecutan (cuenta activa, existente y con ADMIN) y muestran `errorMessage`; sobre otra cuenta se ejecutan y redirigen al listado con `q`, `roleName`, `status` y `page` recibidos; el POST sin CSRF y sin `USER_WRITE` es rechazado y no cambia nada.

**Validación**

- `./mvnw clean test` en verde.
- Los casos nuevos de `UserControllerTest` pasan; las demás pruebas MVC no cambian.

**Commit:** `feat(mvc): keep list filters after activating, deactivating or deleting a user (mvc-admin-accounts T05)`

---

## T06 — Crear cuenta USER o ADMIN (M2, M3)

**Cubre:** M2, M3 del plan; HU-01; CA-01 a CA-07; RN-02, RN-03, RN-04, RN-05, RN-10; C-01, C-05
**Depende de:** T05 (mismos archivos de controlador y prueba)

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/AccountCreateForm.java`
- `[modificar]` `src/main/java/com/icesi/controller/mvc/UserController.java`
- `[nuevo]` `src/main/resources/templates/usuarios/create.html`
- `[modificar]` `src/test/java/com/icesi/controller/mvc/UserControllerTest.java`

**Cambios**

- `AccountCreateForm` (`@Data`, `roleName = "USER"` por defecto) según §3 del plan.
- `GET /new` (`USER_WRITE`): modelo con `form`, `academicPrograms` (`IAcademicProgramService.findAll`) y `currencies` (`ICurrencyService.findAll`); vista `usuarios/create`. Declarar esta ruta antes de la de `/{id}` o dejar que Spring prefiera la literal; comprobar que `/new` no se interpreta como id.
- `POST /` (`USER_WRITE`): validar en el controlador (`ValidationException`): contraseñas iguales, `roleName` ∈ {`USER`, `ADMIN`}, nombre no vacío y ≤ 150, correo ≤ 150. `USER` → `registerStudentOrStaff(account, password, academicProgramId, currencyCode)`; `ADMIN` → `createAdminAccount(account, password)` ignorando programa y moneda. Éxito: `successMessage` y `redirect:/mvc/admin/users`. Los errores los atiende `MvcExceptionHandler` (vuelve a `/new`, formulario vacío).
- `create.html`: layout común (`head`, `navbar('users')`, `flash`, `scripts`), `th:action` y `th:object`/`th:field`, campos nombre, correo, contraseña, confirmación, programa, moneda y rol inicial (USER preseleccionado, ADMIN); un `<script>` inline oculta y deshabilita programa y moneda cuando el rol es ADMIN; `maxlength` y `required` como ayuda.
- Pruebas (casos del plan): `GET /new`; `POST /` con rol USER (activa, rol USER y `UserSettings`) y con rol ADMIN con programa y moneda llenos (rol ADMIN, sin `UserSettings`); dominio inválido, correo duplicado, nombre vacío, contraseña débil y confirmación distinta (302 al Referer `/new`, `errorMessage`, sin cuenta nueva); rol `OTRO`; sin permiso, con rol USER y sin token CSRF (rechazados, nada creado). El autorregistro sigue cubierto por `AuthControllerRegisterTest`.

**Validación**

- `./mvnw clean test` en verde (incluye `AuthControllerRegisterTest`).
- Los casos de creación de `UserControllerTest` pasan.

**Commit:** `feat(mvc): add account creation with initial USER or ADMIN role (mvc-admin-accounts T06)`

---

## T07 — Editar nombre, correo y foto (M4, M5)

**Cubre:** M4, M5 del plan; HU-03; CA-15 a CA-21, CA-37, CA-38; RN-04, RN-07; C-03, C-04
**Depende de:** T06

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/AccountEditForm.java`
- `[modificar]` `src/main/java/com/icesi/controller/mvc/UserController.java`
- `[nuevo]` `src/main/resources/templates/usuarios/update.html`
- `[modificar]` `src/main/resources/templates/usuarios/edit.html`
- `[modificar]` `src/test/java/com/icesi/controller/mvc/UserControllerTest.java`

**Cambios**

- `AccountEditForm` (`@Data`: `fullName`, `email`, `photo`).
- `GET /{id}/edit` (`USER_WRITE`): `findById`; modelo con `form` precargado, `usuario` e `isSelf` (id del usuario autenticado igual a `{id}`); vista `usuarios/update`.
- `POST /{id}` (`USER_WRITE`): validar en el controlador nombre no vacío y ≤ 150, correo ≤ 150 y foto ≤ 1024; si es la propia cuenta, pasar `email = null`; foto en blanco → `null`; llamar a `updateAccount(id, details)`. Éxito: `successMessage` y `redirect:/mvc/admin/users/{id}`. Los errores los atiende el manejador (vuelve a `/{id}/edit`).
- `update.html`: layout común, `th:action` y `th:object`; correo `readonly` cuando `isSelf`; `maxlength` y `required`; enlace "Cancelar".
- `edit.html` (detalle): botón "Editar datos" (`sec:authorize="hasAuthority('USER_WRITE')"`) hacia `/{id}/edit`.
- Pruebas (casos del plan): `GET /{id}/edit` de otra cuenta y de la propia (`isSelf`); `POST` válido; correo fuera de dominio o ajeno; mismo correo con otras mayúsculas; nombre en blanco; id inexistente (flash "Recurso no encontrado"); propia cuenta con otro correo (nombre y foto cambian, el correo no); foto vacía (no cambia); sin `USER_WRITE` y sin CSRF.

**Validación**

- `./mvnw clean test` en verde.
- Los casos de edición de `UserControllerTest` pasan; el detalle `GET /{id}` sigue respondiendo 200.

**Commit:** `feat(mvc): add account editing for name, email and photo (mvc-admin-accounts T07)`

---

## T08 — Restablecer la contraseña de otra cuenta (M6, M7)

**Cubre:** M6, M7 del plan; HU-04; CA-22 a CA-27; RN-05, RN-06; C-02
**Depende de:** T03, T07

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/PasswordResetForm.java`
- `[modificar]` `src/main/java/com/icesi/controller/mvc/UserController.java`
- `[nuevo]` `src/main/resources/templates/usuarios/reset-password.html`
- `[modificar]` `src/main/resources/templates/usuarios/edit.html`
- `[modificar]` `src/test/java/com/icesi/controller/mvc/UserControllerTest.java`

**Cambios**

- `PasswordResetForm` (`@Data`: `newPassword`, `confirmPassword`).
- `GET /{id}/password` (`USER_WRITE`): si `{id}` es la cuenta propia → flash `errorMessage` ("Para cambiar tu propia contraseña usa el cambio de contraseña propio.") y `redirect:/mvc/admin/users/{id}`; si no, `findById` y vista `usuarios/reset-password`.
- `POST /{id}/password/reset` (`USER_WRITE`): propia cuenta → mismo error y redirect; contraseñas distintas → `ValidationException("Las contraseñas no coinciden.")`; si todo está bien, `resetPassword(id, newPassword)`. Éxito: `successMessage` sin la contraseña y `redirect:/mvc/admin/users/{id}`. Los errores los atiende el manejador (vuelve a `/{id}/password`). Nunca se registra ni se devuelve la contraseña.
- `reset-password.html`: layout común, `th:action`, dos campos `type="password"` (nueva y confirmación), texto de ayuda de la política, enlace "Cancelar".
- `edit.html` (detalle): botón "Restablecer contraseña" (`sec:authorize="hasAuthority('USER_WRITE')"`) visible solo si `isSelf` es falso (agregar `isSelf` al modelo de `detail`).
- Pruebas (casos del plan): `GET` de otra cuenta (200) y de la propia (302 con `errorMessage`); `POST` válido (flash de éxito sin la contraseña; `passwordEncoder.matches(nueva, hash)` verdadero y falso con la anterior; también en cuenta inactiva); contraseña débil, confirmación distinta, propia cuenta e id inexistente (error y hash intacto); sin `USER_WRITE` y sin CSRF.

**Validación**

- `./mvnw clean test` en verde.
- Los casos de restablecimiento de `UserControllerTest` pasan.

**Commit:** `feat(mvc): add admin password reset for other accounts (mvc-admin-accounts T08)`

---

## T09 — Verificación final

**Cubre:** todo el feature

**Validación**

- [x] `./mvnw clean verify` en verde (suite completa, incluidas las pruebas de roles, permisos y `AuthControllerRegisterTest`).
- [ ] (Pendiente, no hecha) Revisión manual con `./mvnw spring-boot:run` (perfil `dev`) como `admin.sistema@icesi.edu.co`: crear una cuenta USER y una ADMIN; buscar, filtrar y paginar conservando filtros; editar nombre, correo y foto; restablecer la contraseña de `laura.perez@icesi.edu.co` e iniciar sesión con la nueva; comprobar que el admin no puede desactivarse, eliminarse, quitarse ADMIN ni restablecer su propia contraseña; provocar un error desde `?page=2` y verificar que vuelve a esa página.
- [x] Postman y API REST sin cambios: `git diff --stat` no muestra `controller/rest`, `dto/request`, `dto/response`, `src/test/postman`, `WebSecurityConfig` ni `data.sql`.
- [x] El login, el registro y las pantallas de roles y permisos del MVC siguen funcionando.
- [x] Toda HU, CA y RN de la spec está cubierta (tabla de trazabilidad del plan).
- [x] Estados actualizados: spec, plan y tasks → `Implementado`; `AGENTS.md` al día; se escribe `.claude/tasks/mvc-admin-accounts-report.md` si la persona lo pide.

**Commit:** `chore(mvc-admin-accounts): verify feature (mvc-admin-accounts T09)` (solo si hubo cambios)
