# Tasks: Persona B — Daniel

**Rama:** feature/security/user  
**Responsable:** Daniel  
**Entrega:** domingo 25 de octubre de 2026

---

## Instrucciones

- Una tarea por sesión de trabajo.
- Marca con `[x]` cuando esté completa.
- Pruebas deben pasar: `mvn test`
- Al terminar cada tarea, marca y resume qué hiciste.

---

## T01: Layout Thymeleaf Base (PRIORIDAD DÍAS 1-2)

**QUÉ:** Crear el layout base que todos los templates hereden.

**INCLUIR:**
- Head con meta, title, CSS
- Navbar con `sec:authorize` (menú dinámico según permisos)
- Flash messages (éxito y error)
- Fragmento reutilizable para otros templates

**ARCHIVOS:**
- `src/main/resources/templates/fragments/layout.html` (fragmentos del equipo: `head`, `navbar`, `flash`, `scripts`)
- `src/main/resources/static/css/app.css` (Bootstrap + estilos propios)

**REVISIÓN:**
- Navega a `http://localhost:8080/finanzas-personales/mvc/admin/users` → debe usar layout
- Navega a `/mvc/admin/roles` y `/mvc/admin/permissions` (cuando existan) → deben usar layout
- Verifica que el navbar muestra/oculta opciones según `sec:authorize`

**MARCA [x] CUANDO:**
```
✓ fragments/layout.html creado y funcional
✓ CSS mínimo (Bootstrap o Tailwind opcional)
✓ Otros templates pueden heredar sin errores
```

- [x] **T01** Layout Thymeleaf Base

---

## T02: UserController — GET /mvc/admin/users (Listar Paginado)

**QUÉ:** Implementar ruta para listar usuarios de forma paginada.

**IMPLEMENTAR:**
```java
@GetMapping
@PreAuthorize("hasAuthority('USER_READ')")
public String list(@RequestParam(defaultValue = "0") int page, Model model)
```

**REQUISITOS:**
- Usa `accessAccountService.findAll(PageRequest.of(page, 10))` (`IAccessAccountService`; `AccessAccount` tiene email, fullName, status y roles)
- Pasa `usuarios` (Page) al modelo
- Redirige a `usuarios/list`

**ARCHIVOS:**
- `src/main/java/com/icesi/controller/mvc/UserController.java` (crear)

**REVISIÓN:**
- `mvn test` pasa
- GET `/mvc/admin/users` con user que tenga `USER_READ` → OK
- GET `/mvc/admin/users` sin permiso → 403
- GET `/mvc/admin/users?page=0` → página 1

**MARCA [x] CUANDO:**
```
✓ UserController creado
✓ GET /mvc/admin/users implementado
✓ MockMvc test pasa (con y sin permiso)
```

- [x] **T02** UserController — GET /mvc/admin/users

---

## T03: UserController — GET /mvc/admin/users/{id} (Detalles)

**QUÉ:** Implementar ruta para ver detalles de un usuario y formulario para asignar roles.

**IMPLEMENTAR:**
```java
@GetMapping("/{id}")
@PreAuthorize("hasAuthority('USER_READ')")
public String detail(@PathVariable Long id, Model model)
```

**REQUISITOS:**
- Carga usuario con `accessAccountService.findById(id)` (modelo: `usuario`)
- Carga todos los roles: `roleService.getAll()` (modelo: `roles`)
- Pasa ambos al modelo
- Redirige a `usuarios/edit`

**ARCHIVOS:**
- Extiende `UserController.java`

**REVISIÓN:**
- GET `/mvc/admin/users/1` con USER_READ → muestra detalles y roles
- GET `/mvc/admin/users/999` (no existe) → será manejado por @ControllerAdvice (T07)
- GET `/mvc/admin/users/1` sin permiso → 403

**MARCA [x] CUANDO:**
```
✓ GET /mvc/admin/users/{id} implementado
✓ Carga usuario y roles correctamente
✓ Test pasa
```

- [x] **T03** UserController — GET /mvc/admin/users/{id}

---

## T04: UserController — POST /mvc/admin/users/{id}/roles (Asignar/Quitar)

**QUÉ:** Implementar rutas para asignar y quitar roles.

**IMPLEMENTAR:**
```java
@PostMapping("/{id}/roles")
@PreAuthorize("hasAuthority('USER_WRITE')")
public String assignRole(@PathVariable Long id, @RequestParam String roleName)

@PostMapping("/{id}/roles/{roleName}/remove")
@PreAuthorize("hasAuthority('USER_WRITE')")
public String removeRole(@PathVariable Long id, @PathVariable String roleName)
```

**REQUISITOS:**
- Llama a `accessAccountService.assignRole(id, roleName)`
- Llama a `accessAccountService.removeRole(id, roleName)`
- Ambas redirigen a `/mvc/admin/users/{id}`
- Los métodos ya existen en `IAccessAccountService`; no hace falta crear ninguno
- Cada POST agrega un flash `successMessage` antes de redirigir

**ARCHIVOS:**
- Extiende `UserController.java`
- No se modifica ningún servicio

**REVISIÓN:**
- POST `/mvc/admin/users/1/roles?roleName=ADMIN` con USER_WRITE → redirige a `/mvc/admin/users/1`
- POST sin permiso → 403
- POST con rol que usuario ya tiene → ConflictException (T07 lo maneja)

**MARCA [x] CUANDO:**
```
✓ POST /mvc/admin/users/{id}/roles implementado
✓ POST /mvc/admin/users/{id}/roles/{roleName}/remove implementado
✓ Métodos en IAccessAccountService existen (assignRole y removeRole)
✓ Tests pasan
```

- [x] **T04** UserController — POST asignar/quitar roles

---

## T05: UserController — POST Activar/Desactivar/Eliminar

**QUÉ:** Implementar rutas para activar, desactivar y eliminar usuarios.

**IMPLEMENTAR:**
```java
@PostMapping("/{id}/activate")
@PreAuthorize("hasAuthority('USER_WRITE')")
public String activate(@PathVariable Long id)

@PostMapping("/{id}/deactivate")
@PreAuthorize("hasAuthority('USER_WRITE')")
public String deactivate(@PathVariable Long id)

@PostMapping("/{id}/delete")
@PreAuthorize("hasAuthority('USER_WRITE')")
public String delete(@PathVariable Long id)
```

**REQUISITOS:**
- Llaman a `accessAccountService.activateAccount(id)`, `deactivateAccount(id)` y `deleteAccount(id)` (ya existen en `IAccessAccountService`)
- Redirigen a `/mvc/admin/users` (no a `/mvc/admin/users/{id}` porque después se elimina/desactiva)

**ARCHIVOS:**
- Extiende `UserController.java`

**REVISIÓN:**
- POST `/mvc/admin/users/1/activate` → usuario se activa
- POST `/mvc/admin/users/1/deactivate` → usuario se desactiva
- POST `/mvc/admin/users/1/delete` → usuario se elimina
- Todos sin permiso → 403

**MARCA [x] CUANDO:**
```
✓ POST /mvc/admin/users/{id}/activate implementado
✓ POST /mvc/admin/users/{id}/deactivate implementado
✓ POST /mvc/admin/users/{id}/delete implementado
✓ Métodos en IAccessAccountService existen (activateAccount, deactivateAccount, deleteAccount)
✓ Tests pasan
```

- [x] **T05** UserController — Activar/Desactivar/Eliminar

---

## T06: Vistas usuarios/list.html y usuarios/edit.html

**QUÉ:** Crear vistas para listar y editar usuarios.

**IMPLEMENTAR:**
- `src/main/resources/templates/usuarios/list.html` — tabla paginada
- `src/main/resources/templates/usuarios/edit.html` — detalles + asignar roles

**REQUISITOS (ambas vistas):**
- Heredan de `fragments/layout.html` (Bootstrap)
- Usan `th:replace` o fragmentos
- Incluyen CSS básico (tabla con striped/hover, formularios)

**list.html:**
- Tabla con: email, nombre, roles, estado, acciones
- Paginación (Anterior/Siguiente)
- Botones de acción (Editar, Activar, Desactivar, Eliminar)
- El botón Eliminar pide confirmación con `confirm()` (`onsubmit` en el formulario)
- Botones de escritura con `sec:authorize="hasAuthority('USER_WRITE')"`

**edit.html:**
- Detalles del usuario (email, nombre)
- Lista de roles actuales con botón "Quitar"
- Formulario para asignar nuevo rol (select + submit)

**ARCHIVOS:**
- `src/main/resources/templates/usuarios/list.html`
- `src/main/resources/templates/usuarios/edit.html`

**REVISIÓN:**
- GET `/mvc/admin/users` → muestra list.html correctamente
- GET `/mvc/admin/users/1` → muestra edit.html con detalles y formulario
- Todos los botones POST funcionan (redirigen correctamente)

**MARCA [x] CUANDO:**
```
✓ usuarios/list.html creado
✓ usuarios/edit.html creado
✓ Ambas heredan fragments/layout.html
✓ Todos los formularios usan th:action
✓ Paginación funciona
✓ Acciones (Editar, Asignar rol, Quitar rol, etc.) funcionan
```

- [x] **T06** Vistas usuarios/list.html y usuarios/edit.html

---

## T07: @ControllerAdvice para Excepciones

**QUÉ:** Crear manejador global de excepciones.

**IMPLEMENTAR:**
```java
@ControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ValidationException.class)
    @ExceptionHandler(ConflictException.class)
    @ExceptionHandler(EntityNotFoundException.class)
    // ...
}
```

**REQUISITOS:**
- Captura las 3 excepciones personalizadas
- Convierte en mensajes flash
- Redirige a la página anterior (cabecera `Referer`, solo si es del mismo host y distinta de la URL que falló); si no, a `/mvc/admin/users`
- `EntityNotFoundException` muestra el texto fijo "Recurso no encontrado"; las otras dos muestran el mensaje de la excepción
- NO devuelve página de error (es amigable)

**ARCHIVOS:**
- `src/main/java/com/icesi/exception/GlobalExceptionHandler.java` (junto a las excepciones)

**REVISIÓN:**
- POST con datos inválidos → flash error aparece
- POST con rol duplicado → flash error aparece
- GET con ID no existe → flash error aparece
- Sin @ControllerAdvice, veríamos stack trace (lo queremos evitar)

**MARCA [x] CUANDO:**
```
✓ GlobalExceptionHandler creado
✓ Las 3 excepciones manejadas
✓ Flash messages aparecen correctamente
✓ Sin stack trace en la interfaz
```

- [x] **T07** @ControllerAdvice

---

## T08: Pruebas MockMvc

**QUÉ:** Escribir pruebas unitarias para UserController.

**IMPLEMENTAR:**
- `src/test/java/com/icesi/controller/mvc/UserControllerTest.java`

**MÍNIMO:**
- GET `/mvc/admin/users` con `USER_READ` → 200 OK
- GET `/mvc/admin/users` sin permiso → 403
- POST `/mvc/admin/users/{id}/roles` con `USER_WRITE` → 302 (redirect)
- POST `/mvc/admin/users/{id}/roles` sin permiso → 403
- GET `/mvc/admin/users/{id}` cuando no existe → EntityNotFoundException

**ARCHIVOS:**
- Crea `UserControllerTest.java`
- No hizo falta extender `UserProfileServiceImplTest`

**REVISIÓN:**
- `mvn test` pasa todas las pruebas
- Cobertura mínima: 80% en UserController

**MARCA [x] CUANDO:**
```
✓ UserControllerTest creado
✓ Mínimo 4 tests pasan
✓ mvn test: BUILD SUCCESS
✓ Cobertura adecuada
```

- [x] **T08** Pruebas MockMvc

> Nota: `UserControllerTest` tiene 26 tests en verde (usa un `SecurityUser` real, `ROLE_ADMIN` y autoridades) y cubre el 100% de las líneas de `UserController` y `GlobalExceptionHandler`. `mvn verify` completo: 137 tests, 0 fallos.

---

## T09: README.md

**QUÉ:** Documentar cómo ejecutar el proyecto, usuarios de prueba, y qué probar.

**INCLUIR:**
1. Cómo ejecutar: `mvn spring-boot:run`
2. Usuarios de prueba (email, password, rol, permisos)
3. Qué probar con cada rol:
   - ADMIN: acceso a `/mvc/admin/users`, `/mvc/admin/roles`, `/mvc/admin/permissions`
   - USER: sin acceso a `/mvc/admin/**` (recibe 403), porque esa ruta exige `ROLE_ADMIN`
   - Usuarios semilla: contraseña `password123` (ver comentario de `data.sql`)
4. Stack: Spring Boot, Thymeleaf, Spring Security, JUnit

**ARCHIVOS:**
- `README.md` en raíz del repo

**REVISIÓN:**
- README claro y conciso
- Instrucciones funcionan cuando alguien las sigue
- Usuarios de prueba son correctos (coordina con Persona A sobre datos semilla)

**MARCA [x] CUANDO:**
```
✓ README.md creado
✓ Instrucciones claras
✓ Usuarios de prueba listados
✓ Qué probar con cada rol documentado
```

- [ ] **T09** README.md

---

## Checklist Final

Antes de marcar como entrega:

- [ ] Todos los commits en `feature/security/user`
- [ ] `mvn test` pasa 100%
- [ ] Navega `/mvc/admin/users` → OK
- [ ] Navega `/mvc/admin/users/{id}` → OK
- [ ] Intenta acción sin permiso → 403
- [ ] Intenta acción con permiso → funciona
- [ ] Flash messages aparecen (éxito y error)
- [ ] fragments/layout.html heredado en todas las vistas
- [ ] README.md claro y completo
- [ ] Participación homogénea (commits parejos si hay equipo en esta rama)