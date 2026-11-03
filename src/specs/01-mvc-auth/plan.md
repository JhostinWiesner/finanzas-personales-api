# Plan: Persona B — Usuarios y Estructura Común

**Responsable:** Daniel  
**Rama:** feature/security/user  
**Stack:** Spring Boot + Thymeleaf + Spring Security + JUnit

---

## Entidades Existentes (NO tocar)

- `AccessAccount` — cuenta de acceso: `email`, `fullName`, `status` (`'A'` activo, `'I'` inactivo) y `roles`
- `UserProfile` — perfil 1:1 con `AccessAccount` (`academicProgram`, `currency`)
- `Role` — rol con `name` único y `permissions`
- `Permission` — permiso con `name` único

---

## Servicios que usamos (ya existen, no se creó ninguno nuevo)

### IAccessAccountService
- `findAll(Pageable)` → `Page<AccessAccount>` (lista paginada)
- `findById(Long)` → `AccessAccount`
- `assignRole(Long accountId, String roleName)` → asigna rol (si ya lo tiene, no cambia nada)
- `removeRole(Long accountId, String roleName)` → quita rol (lanza `ValidationException` si es el último)
- `activateAccount(Long)`, `deactivateAccount(Long)`, `deleteAccount(Long)`

### IRoleService
- `getAll()` → lista de roles para el formulario de asignación

---

## Seguridad (la define Persona A)

- `WebSecurityConfig`: `/mvc/**` exige autenticación y `/mvc/admin/**` exige `ROLE_ADMIN`. Login en `/mvc/auth/login`. Todo lo demás se deniega.
- `SecurityUser` entrega como autoridades `ROLE_<nombre del rol>` y el nombre de cada permiso (`USER_READ`, `USER_WRITE`, ...).
- Cada ruta de `UserController` lleva además `@PreAuthorize` con `USER_READ` o `USER_WRITE`.
- Resultado: solo un ADMIN con el permiso correspondiente entra a la gestión de usuarios. Un usuario con rol USER recibe 403.

---

## Lo que se construyó

### 1. Layout Thymeleaf
**Archivos:** `src/main/resources/templates/fragments/layout.html` (fragmentos del equipo, con Bootstrap) y `static/css/app.css`.

- `head(title)`, `navbar(active)`, `flash`, `scripts`.
- El navbar usa `sec:authorize` para mostrar cada opción solo a quien tiene el rol y el permiso.
- `flash` muestra `successMessage`, `errorMessage` e `infoMessage`.

### 2. UserController
**Archivo:** `src/main/java/com/icesi/controller/mvc/UserController.java`

- `@RequestMapping("/mvc/admin/users")`, inyecta `IAccessAccountService` e `IRoleService`.
- GET devuelven el nombre de la plantilla (`usuarios/list`, `usuarios/edit`). Modelo: `usuarios` (`Page<AccessAccount>`), y `usuario` + `roles`.
- Cada POST llama al servicio, agrega un flash `successMessage` y redirige.

### 3. GlobalExceptionHandler
**Archivo:** `src/main/java/com/icesi/exception/GlobalExceptionHandler.java`

- `@ControllerAdvice` global para `ValidationException`, `ConflictException` y `EntityNotFoundException`.
- Flash `errorMessage`: el mensaje de la excepción, o el texto fijo "Recurso no encontrado" para `EntityNotFoundException`.
- Destino: la página anterior (cabecera `Referer`) si es del mismo host y no es la URL que falló. Si no, `/mvc/admin/users`.

### 4. Vistas
**Archivos:** `src/main/resources/templates/usuarios/list.html` y `usuarios/edit.html`

- Usan `fragments/layout` y Bootstrap. Los botones de escritura llevan `sec:authorize="hasAuthority('USER_WRITE')"`.
- Eliminar pide confirmación con `confirm()`.

### 5. Pruebas
**Archivo:** `src/test/java/com/icesi/controller/mvc/UserControllerTest.java`

- MockMvc con un `SecurityUser` real como usuario autenticado. 26 casos: permisos, rol, vistas, redirecciones, flash de éxito y de error, y las reglas del `Referer`.
- Cobertura JaCoCo: 100% de líneas en `UserController` y en `GlobalExceptionHandler`.

---

## Rutas

```
GET  /mvc/admin/users                              → listar paginado (USER_READ)
GET  /mvc/admin/users/{id}                         → detalles + formulario asignar roles (USER_READ)
POST /mvc/admin/users/{id}/roles                   → asignar rol, parámetro roleName (USER_WRITE)
POST /mvc/admin/users/{id}/roles/{roleName}/remove → quitar rol (USER_WRITE)
POST /mvc/admin/users/{id}/activate                → activar usuario (USER_WRITE)
POST /mvc/admin/users/{id}/deactivate              → desactivar usuario (USER_WRITE)
POST /mvc/admin/users/{id}/delete                  → eliminar usuario (USER_WRITE)
```

Los POST de rol redirigen a `/mvc/admin/users/{id}`. Los de activar, desactivar y eliminar redirigen a `/mvc/admin/users`.

---

## Decisiones tomadas

- El rol se envía por **nombre** (`roleName`), no por id, porque `IAccessAccountService` ya trabaja con nombres.
- Asignar un rol que el usuario ya tiene **no hace nada** (el servicio no lanza `ConflictException`). Queda como diferencia conocida respecto al spec original.
- El rol USER no gestiona usuarios: `/mvc/admin/**` exige `ROLE_ADMIN`.

---

## Pendientes fuera de esta parte

- Mover `RoleController` y `PermissionController` a `/mvc/admin/roles` y `/mvc/admin/permissions` (Jhostin). Hoy siguen en `/roles` y `/permissions`, que la configuración de seguridad deniega.
- Unificar los nombres de permisos de esos dos controladores (`ROLE_READ`, `PERMISSION_READ`, ...) con los del seed y el navbar (`ROLES_READ`, `ROLES_WRITE`, `PERMISSIONS_WRITE`).
- La página `/mvc/auth/access-denied` solo acepta GET (`AuthController`), por lo que un POST denegado (por ejemplo sin token CSRF) responde 405 en lugar de la página de acceso denegado.
