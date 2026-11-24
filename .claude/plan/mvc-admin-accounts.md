# Plan: Gestión de cuentas en el MVC (administración)

| Campo | Valor |
|-------|-------|
| Slug | `mvc-admin-accounts` |
| Spec | [`specs/mvc-admin-accounts.md`](../specs/mvc-admin-accounts.md) |
| Responsable | A — Jhostin |
| Rama | `feature/mvc-admin-accounts` |
| Estado | Implementado |
| Última actualización | 2026-11-24 |

## 1. Resumen y trazabilidad

Se amplía `UserController` (MVC, `/mvc/admin/users`) con crear, editar y restablecer contraseña, y el listado gana búsqueda y filtros. Todo POST redirige con flash; los errores de negocio los sigue atendiendo `MvcExceptionHandler`, que además conserva la query string del Referer. El servicio `IAccessAccountService` gana **dos** métodos nuevos (`search` y `resetPassword`); crear y editar reutilizan `registerStudentOrStaff`, `createAdminAccount` y `updateAccount` sin cambios. `findByStatus` y `findByRoleName` devuelven listas sin paginar ni combinar, por eso no sirven para el listado y quedan intactos. No se toca la API REST, la seguridad ni el modelo.

| HU | Rutas MVC | Métodos de servicio / clases |
|----|-----------|------------------------------|
| HU-01 Crear | `GET /new`, `POST /` | `registerStudentOrStaff`, `createAdminAccount`; `AccountCreateForm` |
| HU-02 Buscar y filtrar | `GET /` (ya existe, se amplía) | `search` (nuevo); `UserListFilter` |
| HU-03 Editar | `GET /{id}/edit`, `POST /{id}` | `findById`, `updateAccount`; `AccountEditForm` |
| HU-04 Restablecer | `GET /{id}/password`, `POST /{id}/password/reset` | `findById`, `resetPassword` (nuevo); `PasswordResetForm` |
| HU-05 Autoprotecciones | `POST /{id}/deactivate`, `/{id}/delete`, `/{id}/roles/{roleName}/remove` (existentes) | sin cambios de lógica |
| HU-06 Query string del Referer | — (todos los handlers) | `MvcExceptionHandler.redirectToPreviousPage` |

Rutas relativas a `/mvc/admin/users`. Siguen la convención de `RoleController` (`GET /new` + `POST /`, `GET /{id}/edit` + `POST /{id}`): el GET del formulario y su POST son URLs distintas. El restablecimiento usa `GET /{id}/password` + `POST /{id}/password/reset` (no la misma ruta): con la misma URL el manejador tomaría el Referer como la petición que falló y no volvería al formulario (ver RN-11 y §7).

## 2. Contrato MVC

Base: `/finanzas-personales/mvc/admin/users`. La cadena `@Order(2)` ya exige rol `ADMIN` en `/mvc/admin/**` y el CSRF está activo; cada método lleva además su `@PreAuthorize`. Los errores de servicio (`ValidationException`, `ConflictException`, `EntityNotFoundException`, `DataIntegrityViolationException`) los atiende `MvcExceptionHandler`: flash `errorMessage` y redirección al Referer.

| # | Verbo y ruta | Permiso | Entrada | Salida (vista o redirección) | Éxito | Fallos |
|---|--------------|---------|---------|------------------------------|-------|--------|
| M1 | `GET /` | `USER_READ` | query `q`, `roleName`, `status`, `page` (`UserListFilter`) | vista `usuarios/list` con `usuarios` (Page), `roles`, `filter` | 200 | sin permiso → acceso denegado |
| M2 | `GET /new` | `USER_WRITE` | — | vista `usuarios/create` con `form`, `academicPrograms`, `currencies` | 200 | acceso denegado |
| M3 | `POST /` | `USER_WRITE` | `AccountCreateForm` | `redirect:/mvc/admin/users` + `successMessage` | 302 | error → handler → Referer (`/new`) + `errorMessage` |
| M4 | `GET /{id}/edit` | `USER_WRITE` | — | vista `usuarios/update` con `form`, `usuario`, `isSelf` | 200 | id inexistente → handler: "Recurso no encontrado" |
| M5 | `POST /{id}` | `USER_WRITE` | `AccountEditForm` | `redirect:/mvc/admin/users/{id}` + `successMessage` | 302 | error → handler → Referer (`/{id}/edit`) |
| M6 | `GET /{id}/password` | `USER_WRITE` | — | vista `usuarios/reset-password` con `usuario`; si `{id}` es la cuenta propia: `redirect:/mvc/admin/users/{id}` + `errorMessage` | 200 / 302 | id inexistente → handler |
| M7 | `POST /{id}/password/reset` | `USER_WRITE` | `PasswordResetForm` | `redirect:/mvc/admin/users/{id}` + `successMessage` | 302 | propia cuenta, contraseñas distintas, política → error → handler → Referer (`/{id}/password`) |
| M8–M11 | `GET /{id}`, `POST /{id}/activate`, `/{id}/deactivate`, `/{id}/delete`, `/{id}/roles...` | los actuales | los actuales + (en activate/deactivate/delete) los campos ocultos del filtro | los actuales; activate/deactivate/delete redirigen a `/mvc/admin/users` con `q`, `roleName`, `status`, `page` | 302 | sin cambios |

Decisiones de contrato:

- **M1:** `page` negativo → 0; si `page` ≥ total de páginas y hay resultados, se muestra la última página (evita la página vacía tras eliminar el último registro de la última página).
- **M3 — rol inicial:** parámetro `roleName` ∈ {`USER`, `ADMIN`}; otro valor → `ValidationException`. Con `USER` → `registerStudentOrStaff(account, password, academicProgramId, currencyCode)`; con `ADMIN` → `createAdminAccount(account, password)` y `academicProgramId`/`currencyCode` se ignoran (C-01).
- **M5 — propia cuenta (C-03):** si `{id}` es el del usuario autenticado el controlador envía `email = null` a `updateAccount` (que conserva el correo). Foto en blanco → `null` (`updateAccount` no la cambia, C-04). El nombre en blanco lo rechaza el controlador porque `updateAccount` lo ignoraría en silencio (CA-19).
- **M7:** igual al id del usuario autenticado → `errorMessage` "Para cambiar tu propia contraseña usa el cambio de contraseña propio." (CA-25). Confirmación distinta → `ValidationException("Las contraseñas no coinciden.")`. Nunca se devuelve ni se registra la contraseña.
- **Listado, enlaces y formularios del listado:** la paginación y los botones activar/desactivar/eliminar llevan `q`, `roleName` y `status` (estos últimos como campos ocultos en los POST) para volver a la misma página y filtros (CA-10, CA-13). Los redirects de éxito y de autoprotección usan `redirectAttributes.addAttribute` solo con los valores no vacíos.
- Las vistas existentes (`usuarios/list`, `usuarios/edit`) se amplían; `usuarios/edit` (detalle) agrega los botones "Editar datos" y, si no es la propia cuenta, "Restablecer contraseña". Las nuevas vistas usan `fragments/layout` (`head`, `navbar('users')`, `flash`, `scripts`) y `th:action` con `th:object`/`th:field`.

## 3. Formularios (`dto`, `@Data`, como `RegisterForm`)

```java
public class AccountCreateForm {            // M3
    private String fullName; private String email;
    private String password; private String confirmPassword;
    private Long academicProgramId; private String currencyCode;   // ignorados con ADMIN
    private String roleName = "USER";
}
public class AccountEditForm {              // M5
    private String fullName; private String email; private String photo;
}
public class PasswordResetForm {            // M7
    private String newPassword; private String confirmPassword;
}
public class UserListFilter {               // M1 y redirects del listado
    private String q; private String roleName; private String status; private int page;
}
```

Validación en el controlador (lanza `ValidationException`, mismo estilo de `AuthController`): contraseñas iguales; `roleName` permitido; nombre no vacío y ≤ 150, correo ≤ 150 y foto ≤ 1024 (los largos de las columnas, para no llegar a un `DataIntegrityViolationException` con mensaje engañoso). La política de contraseña, el dominio y el duplicado del correo los valida el servicio. Las vistas ponen `maxlength` y `required` como ayuda, no como única barrera.

## 4. Mappers

No aplica: el MVC trabaja con entidades y formularios (como `AuthController`).

## 5. Repositorios

`IAccessAccountRepository` pasa a extender también `JpaSpecificationExecutor<AccessAccount>` (mismo patrón que `IBudgetRepository`), más el `findAll(Specification, Pageable)` ya heredado:

```java
public interface IAccessAccountRepository
        extends JpaRepository<AccessAccount, Long>, JpaSpecificationExecutor<AccessAccount> { ... }
```

La `Specification` se arma en el servicio (como en `BudgetServiceImpl`): `AND` de los criterios presentes.

| Criterio | Predicado |
|----------|-----------|
| texto | `lower(fullName) LIKE :p ESCAPE '\'` **OR** `lower(email) LIKE :p ESCAPE '\'`, con `p = '%' + escape(texto.toLowerCase(Locale.ROOT)) + '%'` |
| rol | `join roles` con `role.name = :nombreResuelto` (un rol por cuenta que coincide; el nombre es único, sin duplicados) |
| estado | `status = :estado` (`'A'` o `'I'`) |

`escape` antepone `\` a `\`, `%` y `_`. Las consultas derivadas existentes no cambian.

## 6. Servicios

```java
// IAccessAccountService — se agregan:
Page<AccessAccount> search(String text, String roleName, String status, Pageable pageable);
void resetPassword(Long id, String newPassword);
```

| Método | Reglas | Validaciones y excepciones | Tx |
|--------|--------|----------------------------|----|
| `search` | RN-08, C-06 a C-08 | Texto: recorta espacios, a 100 caracteres máx.; vacío → sin criterio. Estado: solo `"A"`/`"I"` (sin distinguir mayúsculas); otro valor → se descarta. Rol: se resuelve con `IRoleRepository.findByName(trim)`; si no existe → se descarta. Nunca lanza por filtro inválido. Orden fijo `fullName ASC, id ASC` aplicado sobre `pageable.getPageNumber()/getPageSize()` (el `Sort` de entrada se ignora); `pageable` nulo → página 0 de 10; página negativa → 0. | `@Transactional(readOnly = true)` |
| `resetPassword` | RN-05, RN-06, C-02 | `findById` → `EntityNotFoundException`/`ValidationException` (id nulo); `PasswordPolicy.validatePasswordStrength` → `ValidationException`; no llama a `passwordEncoder.matches` (se acepta igual a la actual); no revisa el estado de la cuenta; guarda `passwordEncoder.encode(newPassword)`. No pide la anterior. | `@Transactional` (clase) |

La regla "no restablecer la propia" y la confirmación viven en el controlador porque dependen del usuario autenticado y del formulario (igual que `passwordsMatch` en `user-profile`).

## 7. Seguridad y configuración

- `WebSecurityConfig`: **ninguno**. `/mvc/admin/**` ya exige `ADMIN`; se añade `@PreAuthorize` por método (`USER_READ` en M1; `USER_WRITE` en M2–M7).
- `MvcExceptionHandler.redirectToPreviousPage` (HU-06): se conserva la query cruda (`uri.getRawQuery()`) y se agrega a la ruta local: `localPath + (rawQuery == null ? "" : "?" + rawQuery)`. Se mantienen sin cambio las comprobaciones de mismo host, ruta bajo el context path, ruta que no empieza por `//` y distinta de `request.getRequestURI()` (se compara solo la ruta), y el `catch IllegalArgumentException`. La query se toma del Referer ya validado como `URI` (los caracteres ilegales como `{` o saltos de línea hacen fallar `URI.create` y caen al valor por defecto), así `RedirectView` no recibe llaves sin escapar. Efecto indirecto en `RoleController` y `PermissionController` (comparten el manejador).
- Sin cambios en `application*.properties` ni `data.sql`.

## 8. Estrategia de pruebas

**`AccessAccountServiceImplTest`** (`src/test/java/com/icesi/mocks/`, nuevo `@Nested`, Mockito; captura de `Specification` y `Pageable` con `ArgumentCaptor`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `search` sin criterios | CA-11 | `findAll(spec, pageable)` con página ordenada por `fullName` asc, `id` asc |
| `search` ignora el `Sort` recibido | CA-36 | el `Pageable` enviado al repositorio trae el orden fijo |
| `search` con estado `X` o vacío | CA-34, RN-08 | no lanza; sin criterio de estado (verificado con la integración de abajo) |
| `search` con rol inexistente | CA-34 | `roleRepository.findByName` vacío; no lanza; sin criterio de rol |
| `search` con rol existente | CA-09 | usa el nombre resuelto |
| `search` con texto de 150 caracteres | CA-35 | se recorta a 100 |
| `search` con página negativa / `pageable` nulo | CA-34 | página 0 |
| `resetPassword` válido | CA-22 | `encode` llamado con la nueva, `save` con el hash; `matches` nunca se llama |
| `resetPassword` igual a la actual | C-02 | se guarda sin error |
| `resetPassword` sobre cuenta inactiva | C-02 | se guarda sin error; el estado no cambia |
| `resetPassword` débil / nula / en blanco | CA-23, RN-05 | `ValidationException`; no se guarda |
| `resetPassword` con id inexistente o nulo | CA-26 | `EntityNotFoundException` / `ValidationException` |

**`AccessAccountSearchIntegrationTest`** (`src/test/java/com/icesi/repository/`, H2 con el `data.sql` de `dev`, `@Transactional`): el predicado real contra la base.

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| texto en nombre y en correo, mayúsculas y minúsculas | CA-08 | coincide por cualquiera de los dos, sin distinguir mayúsculas; espacios en los extremos no cuentan |
| texto `%` y texto `_` | CA-35 | solo cuentas que contienen el carácter literal (se crea una con `_` en el nombre) |
| rol `ADMIN` / rol `USER` | CA-09 | solo las cuentas de ese rol |
| estado `I` | CA-09 | solo `camilo.inactivo@icesi.edu.co` |
| texto + rol + estado a la vez | CA-09 | intersección |
| 12 cuentas creadas, página 0 y 1 de tamaño 10 | CA-10 | 10 y el resto, `totalElements` correcto, orden por nombre |
| sin coincidencias | CA-12 | página vacía |

**`UserControllerTest`** (`src/test/java/com/icesi/controller/mvc/`, `@SpringBootTest @AutoConfigureMockMvc @Transactional`, `.with(TestSecurityUsers.asUser(id, "ADMIN", "USER_READ", "USER_WRITE"))`, es decir `user(new SecurityUser(...))`; POST con `csrf()`; no `@WithMockUser`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `GET /new` | CA-01 | 200, vista `usuarios/create`, atributos `form`, `academicPrograms`, `currencies` |
| `POST /` rol USER válido | CA-02 | 302 a `/mvc/admin/users`, flash `successMessage`; cuenta activa con rol USER y su `UserSettings` |
| `POST /` rol ADMIN con programa y moneda llenos | CA-03, C-01 | cuenta con rol ADMIN y sin `UserSettings` |
| `POST /` dominio inválido, correo duplicado, nombre vacío, contraseña débil, confirmación distinta | CA-04 | 302 al Referer (`/new`), flash `errorMessage`, ninguna cuenta nueva |
| `POST /` rol `OTRO` | CA-05 | error; sin cuenta nueva |
| `GET /new` y `POST /` con USER_READ solo, y con rol USER | CA-06, CA-14, CA-21, CA-27 | acceso denegado; nada creado |
| `POST /` sin token CSRF | RN-10 | rechazado (acceso denegado); nada creado |
| `GET /` sin filtros | CA-11 | 200, `usuarios` con todas, `filter` vacío |
| `GET /?q=...&roleName=USER&status=A` | CA-08, CA-09 | `usuarios` con la intersección y `filter` con los valores |
| `GET /?status=X&roleName=NOEXISTE&page=-3` | CA-34 | 200 sin error y sin esos criterios |
| `GET /?page=99` con resultados | M1 | muestra la última página |
| `GET /?q=zzzz` | CA-12 | 200, página vacía, `filter` conservado |
| `GET /{id}/edit` de otra cuenta y de la propia | CA-15, CA-37 | `form` con los valores; `isSelf` falso/verdadero |
| `POST /{id}` válido | CA-16 | 302 a `/{id}`, nombre, correo y foto guardados |
| `POST /{id}` correo fuera de dominio o ajeno | CA-17 | error; sin cambios |
| `POST /{id}` mismo correo con otras mayúsculas | CA-18 | guarda sin error de duplicado |
| `POST /{id}` nombre en blanco | CA-19 | error; sin cambios |
| `POST /{id}` id inexistente | CA-20 | flash "Recurso no encontrado" |
| `POST /{id}` sobre la propia cuenta con otro correo | CA-37 | nombre/foto cambian, el correo no |
| `POST /{id}` con foto vacía | CA-38 | la foto no cambia |
| `GET /{id}/password` de otra cuenta; de la propia | CA-25 | 200 vista; 302 con `errorMessage` |
| `POST /{id}/password/reset` válido | CA-22 | 302, flash éxito sin la contraseña; `passwordEncoder.matches(nueva, hash)` verdadero y falso con la anterior; también en cuenta inactiva |
| `POST /{id}/password/reset` débil, confirmación distinta, propia cuenta, id inexistente | CA-23, CA-24, CA-25, CA-26 | error; hash intacto |
| `POST /{id}/deactivate`, `/delete`, `/roles/ADMIN/remove` sobre la propia cuenta | CA-28, RN-09 | error; la cuenta sigue activa, existente y con ADMIN |
| las mismas sobre otra cuenta | CA-29 | se ejecutan; redirigen al listado con `q`, `roleName`, `status`, `page` recibidos |
| autorregistro `POST /mvc/auth/register` | CA-07 | la cuenta tiene solo USER (`AuthControllerRegisterTest` existente cubre la regresión) |

**`MvcExceptionHandlerTest`** (`src/test/java/com/icesi/exception/`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Reemplaza `queryStringIsDropped` por `queryStringIsKept` | CA-30, CA-33 | Referer `.../mvc/admin/roles?page=2&q=abc` → `redirect:/mvc/admin/roles?page=2&q=abc` |
| Referer sin query | CA-31 | sin `?` |
| Query codificada (`q=ana%20p%C3%A9rez`) | CA-30 | se conserva tal cual (cruda) |
| Query con otro host, `//`, misma URL o fuera de contexto | CA-32 | ruta por defecto sin query |
| Query con `{` sin codificar | CA-32 | ruta por defecto (URI inválida) |
| Los casos actuales de Referer | CA-33 | siguen pasando |

Todas las pruebas existentes de MVC (`AuthControllerRegisterTest`, roles, permisos) deben seguir verdes; no se agregan pruebas de la API REST porque no cambia. Al cerrar cada tarea: `./mvnw clean test`.

## 9. Datos falsos

- **Fixtures:** helper de prueba `TestAccounts` (ya existe en `src/test/java/com/icesi/security/`) para cuentas con rol; para el listado, un método `createAccounts(n, prefix)` que guarda `n` cuentas USER con correos `listado.NN@icesi.edu.co` y nombres ordenables (`Persona 01` …). Usuarios autenticados con `TestSecurityUsers.asUser`.
- **`data.sql`:** sin cambios; los usuarios semilla (`admin.sistema`, `laura.perez`, `mateo.rios`, `camilo.inactivo`) bastan para las pruebas de integración.

## 10. Postman

No aplica: el feature es MVC (HTML con sesión y CSRF) y no agrega ni cambia endpoints de `/rest/**` (RN-12). La colección de Postman no se toca.

## 11. Riesgos y decisiones

- **Servicio nuevo `search` en vez de reutilizar `findByStatus`/`findByRoleName`:** esas devuelven `List` sin paginar ni combinar con texto; combinarlas en memoria rompería la paginación. Se dejan intactas (hay otros consumidores). `registerStudentOrStaff`, `createAdminAccount`, `updateAccount` y `PasswordPolicy` sí se reutilizan sin cambios.
- **`Specification` en vez de una `@Query` con parámetros opcionales:** la unión con roles y el conteo de la página son más seguros con criterios dinámicos, y ya es el patrón de `IBudgetRepository`.
- **Orden por `fullName` sin distinguir mayúsculas:** el orden depende de la colación de la base (H2 y PostgreSQL difieren en acentos y mayúsculas). Se acepta orden simple por la columna; no se usa `lower()` en el `Sort`. Si molesta en producción, se ajusta en otra iteración.
- **Validación de largos en el controlador** (150, 150 y 1024): viene de las columnas de `AccessAccount`, no es una regla nueva de negocio; evita el mensaje engañoso de integridad de datos.
- **Resolver el rol en `search`:** un rol inexistente se descarta (C-07) y no lanza; implica una consulta extra a `roles` por búsqueda con rol. Costo despreciable (tabla de pocos registros).
- **Nombre de la ruta `POST /{id}`:** igual que `RoleController` (`POST /{id}` actualiza). Un `{id}` no numérico produce un error de conversión de tipo ajeno al manejador (400 por defecto), como ya ocurre hoy en `GET /{id}`; no se cambia.
- **Efecto sobre roles y permisos:** al conservar la query, un error en `/mvc/admin/roles?...` vuelve con su query; es el comportamiento buscado y no cambia nada más de esos controladores.
- **Cambios de documentación propuestos (requieren confirmación):** `architecture.md` marca `controller/mvc` como "Terminado (Taller 3). No tocar"; debería pasar a "Ampliado por `mvc-admin-accounts` (crear, editar, restablecer contraseña y listado con filtros en `UserController`)" y registrar los dos métodos nuevos de `IAccessAccountService` en la fila `service`. `conventions.md`: agregar una nota breve de MVC (rutas `GET /new` + `POST /`, flash `successMessage`/`errorMessage`, redirect conservando filtros). La regla de `AGENTS.md` "no modifiques el módulo MVC salvo que la tarea lo pida" se cumple: las tareas de este feature lo piden explícitamente.
