# Spec: Persona B — Usuarios y Estructura Común

**Responsable:** Daniel (Persona B)  
**Rama:** feature/security/user  
**Dependencia:** Persona A debe crear permisos iniciales (USER_READ, USER_WRITE) y el login (hecho)

---

## Capacidad 1: Layout Thymeleaf Base

### Requisitos
- El sistema DEBE proporcionar un layout base reutilizable (`templates/fragments/layout.html`).
- El layout DEBE incluir head (meta, title, CSS), navbar, flash messages.
- El navbar DEBE mostrar opciones de menú según los permisos del usuario (`sec:authorize`).
- El layout DEBE permitir que otros templates lo hereden.
- Los mensajes flash usan los atributos `successMessage`, `errorMessage` e `infoMessage`.

### Escenarios
- **CUANDO** un usuario accede a cualquier página autenticada
  **ENTONCES** ve el navbar con opciones según su rol/permisos.

- **CUANDO** se ejecuta un POST exitoso (crear, editar, eliminar)
  **ENTONCES** aparece un mensaje flash de éxito (`successMessage`).

- **CUANDO** ocurre un error (validación, conflicto, no encontrado)
  **ENTONCES** aparece un mensaje flash de error (`errorMessage`).

---

## Capacidad 2: UserController - Listar Usuarios

### Requisitos
- El sistema DEBE listar todos los usuarios en `/mvc/admin/users`.
- La lista DEBE estar paginada (10 usuarios por página).
- Solo usuarios con rol `ADMIN` (`/mvc/admin/**`) y autoridad `USER_READ` pueden acceder.
- Cada fila DEBE mostrar: email, nombre, roles asignados, estado (activo/inactivo), acciones.

### Escenarios
- **CUANDO** un administrador con autoridad USER_READ accede a GET /mvc/admin/users
  **ENTONCES** ve una tabla paginada de usuarios.

- **CUANDO** intenta acceder sin autoridad USER_READ, o sin el rol ADMIN
  **ENTONCES** recibe 403 (Forbidden).

- **CUANDO** no ha iniciado sesión
  **ENTONCES** es redirigido al login (`/mvc/auth/login`).

- **CUANDO** no hay usuarios registrados
  **ENTONCES** muestra mensaje "Sin usuarios".

---

## Capacidad 3: UserController - Ver Detalles

### Requisitos
- El sistema DEBE mostrar detalles de un usuario en GET `/mvc/admin/users/{id}`.
- La página DEBE listar los roles actuales del usuario.
- La página DEBE ofrecer un formulario para asignar nuevos roles (solo con USER_WRITE).

### Escenarios
- **CUANDO** un administrador con USER_READ accede a GET /mvc/admin/users/1
  **ENTONCES** ve detalles y roles del usuario.

- **CUANDO** el ID no existe
  **ENTONCES** el servicio lanza EntityNotFoundException, y el @ControllerAdvice redirige con el flash "Recurso no encontrado".

---

## Capacidad 4: Asignar Roles

### Requisitos
- El sistema DEBE permitir asignar un rol a un usuario en POST `/mvc/admin/users/{id}/roles` (parámetro `roleName`).
- Solo usuarios con autoridad `USER_WRITE` pueden asignar roles.
- POST DEBE redirigir a GET `/mvc/admin/users/{id}` con un flash de éxito.

### Escenarios
- **CUANDO** un usuario con USER_WRITE asigna el rol X al usuario Y
  **ENTONCES** Y queda con el rol X y se redirige a detalles de Y.

- **CUANDO** intenta asignar un rol que el usuario ya tiene
  **ENTONCES** no cambia nada. *(Diferencia conocida: el servicio no lanza ConflictException.)*

- **CUANDO** el rol no existe
  **ENTONCES** recibe EntityNotFoundException (manejada por @ControllerAdvice).

- **CUANDO** intenta sin autoridad USER_WRITE
  **ENTONCES** recibe 403.

---

## Capacidad 5: Quitar Roles

### Requisitos
- El sistema DEBE permitir quitar un rol a un usuario en POST `/mvc/admin/users/{id}/roles/{roleName}/remove`.
- Solo usuarios con autoridad `USER_WRITE` pueden quitar roles.

### Escenarios
- **CUANDO** un usuario con USER_WRITE quita rol X del usuario Y
  **ENTONCES** Y pierde el rol X y se redirige a detalles de Y con un flash de éxito.

- **CUANDO** intenta quitar el último rol de un usuario
  **ENTONCES** recibe ValidationException ("Evite usuarios sin Rol"), mostrada como flash de error.

---

## Capacidad 6: Activar, Desactivar, Eliminar

### Requisitos
- El sistema DEBE permitir activar (`POST /mvc/admin/users/{id}/activate`), desactivar (`POST /mvc/admin/users/{id}/deactivate`) y eliminar (`POST /mvc/admin/users/{id}/delete`) un usuario.
- Todos requieren autoridad `USER_WRITE`.
- POST siempre redirige a `/mvc/admin/users`, con un flash de éxito.
- El botón Eliminar DEBE pedir confirmación en el navegador (`confirm()`) antes de enviar el formulario.

### Escenarios
- **CUANDO** un USER_WRITE desactiva un usuario
  **ENTONCES** el usuario ya no puede iniciar sesión.

- **CUANDO** un USER_WRITE elimina un usuario
  **ENTONCES** el usuario desaparece de la BD.

- **CUANDO** un USER_WRITE pulsa Eliminar y cancela el diálogo de confirmación
  **ENTONCES** no se envía el POST y el usuario no se elimina.

---

## Capacidad 7: @ControllerAdvice (Manejo Global)

### Requisitos
- El sistema DEBE convertir excepciones personalizadas en mensajes flash amigables.
- Las excepciones soportadas: `ValidationException`, `ConflictException`, `EntityNotFoundException`.
- Los mensajes DEBEN aparecer en flash (`errorMessage`) en la próxima página (redirect).
- El destino DEBE ser la página anterior (cabecera `Referer`) si es del mismo host y distinta de la URL que falló. Si no, `/mvc/admin/users`.

### Escenarios
- **CUANDO** ocurre `ValidationException`
  **ENTONCES** aparece un flash error con el mensaje de la excepción.

- **CUANDO** ocurre `ConflictException` (ej: email duplicado)
  **ENTONCES** aparece un flash error.

- **CUANDO** ocurre `EntityNotFoundException`
  **ENTONCES** aparece "Recurso no encontrado" en flash error.

- **CUANDO** el `Referer` apunta a otro host, o es la misma URL que falló
  **ENTONCES** se redirige a `/mvc/admin/users`.

---

## Decisiones Cerradas

1. ¿`assignRole`, `removeRole`, `activate`, `deactivate` existen? **Sí**, en `IAccessAccountService` (`activateAccount`, `deactivateAccount`). No se creó ningún método.
2. ¿Los datos semilla incluyen `USER_READ` y `USER_WRITE`? **Sí**, y el rol ADMIN los tiene.
3. ¿Un usuario puede tener 0 roles? **No**: el servicio exige al menos un rol.
4. ¿El rol USER puede ver `/mvc/admin/users`? **No**: `/mvc/admin/**` exige `ROLE_ADMIN`.
5. ¿El rol se envía por id o por nombre? **Por nombre** (`roleName`).
