# Plan: Panel MVC solo para administradores y marca Squared²

| Campo | Valor |
|-------|-------|
| Slug | `mvc-admin-only` |
| Spec | [`specs/mvc-admin-only.md`](../specs/mvc-admin-only.md) |
| Responsable | Jhostin |
| Rama | `feature/mvc-admin-only` |
| Estado | Implementado |
| Última actualización | 2026-12-07 |

## 1. Resumen y trazabilidad

Todo el cambio de seguridad vive en la cadena `@Order(2)`: el login usa un proveedor propio que rechaza a quien no es `ADMIN` después de comprobar la contraseña, y un filtro nuevo revisa la cuenta en cada petición. Se borra el registro del MVC y se cambian textos. La API, el modelo y `data.sql` no cambian.

| HU | Rutas / elementos | Piezas |
|----|-------------------|--------|
| HU-01 | `POST /mvc/auth/login`, `/mvc/**` | proveedor de la cadena 2, `NotAdminAccountException`, `hasRole("ADMIN")` |
| HU-02 | `/mvc/auth/register` (se elimina), `GET /mvc/auth/login` | `AuthController`, `login.html`, `app.web.url` |
| HU-03 | `layout.html`, `login.html`, `/v3/api-docs` | plantillas, `OpenApiConfig` |
| HU-04 | `README.md` | textos |
| HU-05 | `/mvc/**` salvo el login | `AdminSessionFilter`, `CustomUserDetailsService.loadById` |

## 2. Contrato (rutas del MVC; la API REST no cambia)

| Ruta | Acceso | Resultado |
|------|--------|-----------|
| `GET /mvc/auth/login` | público | `200`. Con `?error`, `?logout`, `?notAdmin` o `?expired` muestra su mensaje. Siempre muestra el enlace a la app web. |
| `POST /mvc/auth/login` | público, CSRF | `ADMIN` activo → `302 /mvc`. Credenciales correctas sin `ADMIN` → `302 /mvc/auth/login?notAdmin=true`. Credenciales erróneas o cuenta inactiva → `302 /mvc/auth/login?error=true`. |
| Resto de `/mvc/**` | rol `ADMIN` | Sin sesión → `302 /mvc/auth/login`. Sesión que ya no vale → se invalida y `302 /mvc/auth/login?expired=true`. Sin el permiso de la pantalla → `403` con «Acceso denegado», como hoy. |
| `/mvc/auth/register` | — | Sin controlador: sin sesión `302` al login; con sesión `ADMIN`, `404`. |

**Textos**

| Dónde | Texto |
|-------|-------|
| `?notAdmin` (`errorMessage`) | «El panel es solo para administradores.» |
| `?expired` (`infoMessage`) | «Tu sesión se cerró porque tu cuenta cambió. Inicia sesión de nuevo.» |
| `?error`, `?logout` | Sin cambios |
| Bajo la marca en el login | «Panel de administración» |
| Enlace donde estaba «Regístrate» | «Ir a la aplicación web» |

## 3. DTOs

Se elimina `dto/RegisterForm` (solo lo usa el registro del MVC). No hay DTOs nuevos.

## 4. Mappers

Ninguno.

## 5. Repositorios

```java
// IAccessAccountRepository: la cuenta con todo lo que necesita SecurityUser, en una sola consulta.
@EntityGraph(attributePaths = {"userSettings", "roles", "roles.permissions"})
Optional<AccessAccount> findWithAuthoritiesById(Long id);
```

`findByEmail` no cambia.

## 6. Servicios y seguridad

| Pieza | Firma o forma | Comportamiento | Reglas |
|-------|---------------|----------------|--------|
| `CustomUserDetailsService` | `@Transactional(readOnly = true) Optional<SecurityUser> loadById(Long id)` | Usa `findWithAuthoritiesById`. Busca por **id** para que un cambio de correo no cierre la sesión. | RN-06 |
| `SecurityUser` | `boolean isAdmin()` | `true` si tiene `ROLE_ADMIN`. Única definición del criterio. | RN-01 |
| `NotAdminAccountException` (nueva, `security`) | `extends AccountStatusException` | Credenciales correctas sin rol `ADMIN`. | RN-01 |
| `AdminSessionFilter` (nuevo, `security`) | `extends OncePerRequestFilter`; recibe `CustomUserDetailsService` | Ver abajo. | RN-06, RN-07, RN-08 |

**`AdminSessionFilter`**

1. No se aplica a `/mvc/auth/login`, para no tragarse un intento de volver a entrar.
2. Si no hay un `SecurityUser` autenticado, deja seguir.
3. Recarga la cuenta con `loadById`.
4. La sesión **no vale** si la cuenta no existe, está inactiva, no es `ADMIN` o su hash de contraseña difiere del que guardó la sesión al entrar. Entonces invalida la sesión, limpia el contexto, redirige a `?expired=true` y **no** continúa la cadena (la acción pedida no se ejecuta).
5. Si vale, pone en el contexto de esa petición una autenticación con el `SecurityUser` recién cargado (permisos y nombre vigentes). No reescribe la sesión: el hash de referencia sigue siendo el del login.

Se instancia con `new` dentro de la cadena, no como bean (igual que `JwtAuthenticationFilter`: un bean `Filter` se registraría para todas las rutas).

## 7. Seguridad y configuración

**Cadena `@Order(2)` de `WebSecurityConfig`**

| Hoy | Queda |
|-----|-------|
| `permitAll` en login y register; `/mvc/admin/**` → `ADMIN`; resto `authenticated()` | `permitAll` solo en login; `anyRequest().hasRole("ADMIN")` |
| Autenticación global implícita | `.authenticationManager(new ProviderManager(provider))`, con un `DaoAuthenticationProvider` cuyo `postAuthenticationChecks` lanza `NotAdminAccountException` si `!isAdmin()` |
| `failureUrl("/mvc/auth/login?error=true")` | `failureHandler(DelegatingAuthenticationFailureHandler)`: `NotAdminAccountException` → `?notAdmin=true`; lo demás → `?error=true` |
| — | `addFilterBefore(new AdminSessionFilter(...), LogoutFilter.class)` (después del CSRF) |

Dos detalles que sostienen el diseño:

- `postAuthenticationChecks` corre **después** de validar la contraseña y de rechazar cuentas inactivas, así que el mensaje de «solo administradores» solo sale con credenciales correctas (C-06).
- El `ProviderManager` se crea **sin padre**. Con `http.authenticationProvider(...)`, un rechazo podría reintentarse con el gestor global, que sí autenticaría a la cuenta. El proveedor tampoco es un bean.

**Propiedad nueva** (`application.properties`):

```properties
app.web.url=${APP_WEB_URL:http://localhost:5173/finanzas-personales-front/}
```

`AuthController` la recibe por constructor (`@Value`) y la pone en el modelo como `webAppUrl`.

**Otros archivos**

| Archivo | Cambio |
|---------|--------|
| `AuthController` | Quita los dos métodos de registro y la dependencia de `IAccessAccountService`; agrega `notAdmin`, `expired` y `webAppUrl`. |
| `templates/auth/register.html`, `dto/RegisterForm.java` | Se borran. |
| `templates/auth/login.html` | Marca, «Panel de administración» y enlace a la app web. |
| `templates/fragments/layout.html` | `<title>` «… · Squared²» y marca de la barra. |
| `OpenApiConfig` | `title("Squared² API")`; la descripción nombra Squared². |
| `README.md` | Título «Squared² — API», línea de registro en «Features», fila de la cadena 2 y URL del panel «administrators only». «Deployment» no se toca. |

En HTML la marca es `Squared<sup>²</sup>` con `aria-label="Squared²"`, igual que `BrandLogo` en la app web.

## 8. Estrategia de pruebas

**`security/MvcAdminLoginIntegrationTest`** (nueva; `@SpringBootTest` + `@AutoConfigureMockMvc`, login real)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `admin@example.com` entra | CA-01 | `302 /mvc`; la sesión abre `/mvc` con 200 |
| Cuenta `ADMIN` + `USER` entra | CA-02 | `302 /mvc` |
| `laura.perez` y `sin.permisos` con clave correcta | CA-03, CA-04 | `?notAdmin=true`; con esa misma sesión, `/mvc` y `/mvc/admin/users` redirigen al login |
| Clave errónea (con y sin `ADMIN`) y cuenta inactiva | CA-05 | `?error=true` |
| La misma cuenta rechazada inicia sesión por la API | CA-07 | `200` con token |

**`security/MvcSessionRevalidationIntegrationTest`** (nueva; `@Transactional`; entra por el login real y cambia la cuenta con los servicios)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Cuenta desactivada, eliminada o sin `ADMIN` | CA-06, CA-23 | siguiente `GET` → `?expired=true` |
| `POST` de una acción con la sesión revocada | CA-23 | `?expired=true` y el dato no cambió |
| Contraseña restablecida por otro y cambiada por `PUT /rest/me/password` o `changePassword` | CA-24 | `?expired=true` |
| Segunda petición tras el cierre | CA-25 | `302 /mvc/auth/login` |
| Se quita un permiso al rol `ADMIN` | CA-26 | `403` en la acción que lo exige, sin efecto; las demás pantallas siguen en 200 |
| Se asigna un permiso nuevo | CA-26 | rige sin volver a entrar |
| Cambian nombre, correo y foto | CA-27 | sigue en 200 |
| Cuenta intacta, varias peticiones | RN-06 | sigue en 200 (el hash sigue guardado en la sesión) |

**`controller/mvc/AuthControllerTest`** (reemplaza a `AuthControllerRegisterTest`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Login sin enlace de registro y con enlace a la URL por defecto | CA-08, CA-28 | contenido de la página |
| Controlador construido con otra URL | CA-28 | `webAppUrl` en el modelo |
| Mensajes de `?notAdmin` y `?expired` | CA-03, CA-23 | textos de §2 |
| `GET` y `POST /mvc/auth/register` anónimo | CA-09, CA-11 | `302` al login; no crece el número de cuentas |
| `GET` y `POST /mvc/auth/register` como `ADMIN` | CA-10, CA-11 | `404`; sin cuentas nuevas |
| Marca en título, login y barra | CA-14, CA-15 | «Squared», «Panel de administración», sin «Finanzas Personales» |

**Repositorio y servicio**

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `findWithAuthoritiesById` tras limpiar el contexto de persistencia | RN-06 | preferencias, roles y permisos ya inicializados |
| `loadById` con id existente e inexistente | RN-06 | `SecurityUser` / vacío |

**Pruebas existentes que cambian**

| Clase | Cambio | Por qué |
|-------|--------|---------|
| `UserControllerTest` | El `admin` ficticio pasa a ser la cuenta semilla persistida; las variantes sin `USER_READ` o `USER_WRITE` quitan el permiso al rol `ADMIN` dentro de la transacción de la prueba; «una cuenta `USER` no entra» espera `?expired=true`. | El filtro compara contra la base: un usuario que no existe en ella ya no sirve. |
| `DocsSecurityRegressionTest` | El login válido usa `admin@example.com`. | CA-14 de `rest-docs` queda reemplazado para cuentas sin `ADMIN`. |
| `OpenApiConfigTest`, `OpenApiDocsIntegrationTest` | Título «Squared² API». | CA-16 |
| `AuthControllerRegisterTest` | Se borra. | Prueba una función eliminada; la cubren CA-09 a CA-11 y las pruebas de la API (CA-12). |

CA-12 y CA-13 ya los cubren las pruebas actuales de la API y de `UserControllerTest`. CA-17 a CA-22 se revisan sobre el diff.

## 9. Datos falsos

Se usan las cuentas semilla (`admin@`, `laura.perez@`, `sin.permisos@`, `camilo.inactivo@example.com`). Las pruebas que necesitan un segundo administrador lo crean con `createAdminAccount`. `data.sql` no cambia.

## 10. Postman

Sin cambios: no hay endpoints nuevos ni cambia el contrato. La colección completa se corre al final como regresión.

**Comprobación manual** con la app arrancada: login con `admin` y con `laura.perez`; desactivar un segundo administrador con sesión abierta en otro navegador; arrancar con `APP_WEB_URL` definida; y revisar en el log (`show-sql`) que el filtro hace **una** consulta por petición.

## 11. Riesgos y decisiones

- **Filtro propio** en vez de `SessionRegistry`: decidido en C-01.
- **Rechazo en el proveedor** en vez de un `successHandler` que cierre la sesión: así nunca llega a existir una sesión autenticada.
- **Comparar el hash** en vez de una columna de versión: no cambia el modelo. Depende de que `SecurityUser` conserve el hash en la sesión (no implementa `CredentialsContainer`); lo protegen las pruebas de CA-24 y «cuenta intacta».
- **`findByEmail` no se optimiza.** El login de la API y su filtro seguirían con varias consultas; usar la misma carga ahí es una mejora aparte, fuera de esta spec.
- **Quitar permisos al rol `ADMIN`** ahora tiene efecto al instante, también para quien los quita. Antes ocurría en el siguiente login, así que el riesgo de dejar el panel sin quien administre roles ya existía; no se agrega protección porque la spec no la pide.
- **Cambios a la memoria al implementar:** `architecture.md` (cadena 2 deja de ser «No tocar»; filtro y excepción en `security`; desaparece `RegisterForm`; `AuthController` ya no registra) y `conventions.md` §MVC (las pruebas del panel usan cuentas persistidas, no usuarios ficticios).
