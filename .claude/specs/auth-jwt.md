# Spec: Autenticación JWT de la API REST

| Campo | Valor |
|-------|-------|
| Slug | `auth-jwt` |
| Módulo | Transversal (seguridad de la API; usa las cuentas del M1) |
| Responsable | A — Jhostin |
| Estado | Implementado |
| Última actualización | 2026-11-05 |
| Fuentes | `.claude/memory/prd.md`, `.claude/memory/architecture.md` (§Cadena de la API), `.claude/memory/conventions.md` (Errores, Postman), `.claude/specs/rest-foundation.md`, `docs/modelo_datos.md` §M1; proyecto de ejemplo del curso (`compunet2-20262`) |

## 1. Contexto y objetivo

La cadena `/rest/**` ya exige autenticación, pero hoy no existe forma de obtenerla: todo responde `401`. Este feature agrega el inicio de sesión de la API: una persona con cuenta activa envía su correo y contraseña y recibe un token firmado, que presenta en cada petición posterior. El servidor lo valida en cada request y vuelve a consultar la cuenta, de modo que una cuenta desactivada deja de funcionar aunque su token siga vigente. Con esto los demás features REST solo agregan controladores. Incluye la colección de Postman con su carpeta `0 - Login`. El MVC no cambia.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| Cliente de la API sin token (Postman, React a futuro) | Ninguno | Llamar a `POST /rest/public/auth/login`. |
| USER (cuenta activa) | Ninguno para el login | Obtener un token y usar las rutas `/rest/**` según sus permisos (`FINANCE_*`, `SAVINGS_MANAGE`). |
| ADMIN (cuenta activa) | Ninguno para el login | Obtener un token; el rol `ADMIN` y todos sus permisos viajan en él. |
| Cuenta inactiva | — | No puede iniciar sesión ni usar un token emitido antes de ser desactivada. |
| Persona del MVC | Los actuales | Seguir usando `/mvc/**` igual que antes. |

## 3. Historias de usuario

### HU-01: Iniciar sesión en la API
Como persona con cuenta activa quiero enviar mi correo y contraseña para recibir un token de acceso con el que usar la API.

**Criterios de aceptación**

- **CA-01** — Dada una cuenta activa con credenciales correctas, cuando se envía `POST /rest/public/auth/login` con `email` y `password`, entonces responde `200` con un cuerpo que contiene únicamente `accessToken` (texto no vacío).
- **CA-02** — Dado el token del CA-01, cuando se decodifica, entonces contiene `sub` = correo de la cuenta, `accountId`, `name` (nombre completo), `authorities` (roles con prefijo `ROLE_` y permisos), `iat` y `exp`, y `exp − iat` equivale a la vigencia configurada (24 h por defecto).
- **CA-03** — Dado un correo escrito con mayúsculas o espacios alrededor, cuando se inicia sesión con la contraseña correcta, entonces el login funciona igual que con el correo normalizado (mismo comportamiento que el login del MVC).
- **CA-04** — Dada una contraseña incorrecta, cuando se intenta iniciar sesión, entonces responde `401` con `ProblemDetail` y `detail` = "Credenciales inválidas.". *(caso de error)*
- **CA-05** — Dado un correo que no existe, cuando se intenta iniciar sesión, entonces responde `401` con exactamente la misma respuesta que el CA-04, sin revelar que el correo no existe. *(caso de error)*
- **CA-06** — Dada una cuenta inactiva con la contraseña correcta, cuando se intenta iniciar sesión, entonces responde `401` con la misma respuesta que el CA-04. *(caso de error)*
- **CA-07** — Dado un body con `email` o `password` vacío, en blanco o ausente, cuando se envía, entonces responde `400` con `ProblemDetail` y `errors` con un mensaje en español por cada campo inválido. *(caso de error)*
- **CA-08** — Dado un JSON mal formado, cuando se envía, entonces responde `400` con `ProblemDetail`. *(caso de error)*
- **CA-09** — Dada una petición de login que además trae un `Authorization: Bearer` inválido, vencido o alterado, cuando se procesa, entonces el login se evalúa solo por sus credenciales (el token inválido no lo bloquea). *(caso de error)*
- **CA-10** — Dado el login, cuando responde (éxito o error), entonces no se crea sesión HTTP ni se emite `JSESSIONID`, y el cuerpo nunca incluye contraseña ni hash.

### HU-02: Usar el token en las rutas protegidas
Como cliente de la API quiero que mi token válido me autentique en cualquier ruta `/rest/**` para consumir los módulos financieros sin volver a iniciar sesión.

**Criterios de aceptación**

- **CA-11** — Dado un token válido y vigente de una cuenta activa, cuando se llama con `Authorization: Bearer <token>` a una ruta protegida que no existe, entonces responde `404` y no `401` (prueba de que la petición quedó autenticada).
- **CA-12** — Dado un token válido, cuando un controlador recibe la petición, entonces el usuario autenticado (id de cuenta, correo, nombre y autoridades) está disponible para el controlador y para `@PreAuthorize`.
- **CA-13** — Dado un token válido de `USER`, cuando se invoca un método que exige un permiso que `USER` no tiene (p. ej. `hasRole('ADMIN')`), entonces responde `403` con `ProblemDetail` (no `401`). *(se verifica de extremo a extremo con el primer controlador real; ver §7)*
- **CA-14** — Dada una petición sin cabecera `Authorization`, o con un esquema distinto de `Bearer`, cuando se llama a una ruta protegida, entonces responde `401` sin cuerpo. *(caso de error)*
- **CA-15** — Dado un token con la firma alterada, mal formado o firmado con otra clave, cuando se llama a una ruta protegida, entonces responde `401` sin cuerpo y sin lanzar una excepción hacia afuera del filtro. *(caso de error)*
- **CA-16** — Dado un token vencido, cuando se llama a una ruta protegida, entonces responde `401` sin cuerpo. *(caso de error)*
- **CA-17** — Dado un token válido de una cuenta que fue desactivada después de emitirlo, cuando se llama a una ruta protegida, entonces responde `401`. *(caso de error)*
- **CA-18** — Dado un token válido de una cuenta que ya no existe, cuando se llama a una ruta protegida, entonces responde `401`. *(caso de error)*
- **CA-19** — Dado un token válido, cuando se llama a una ruta de `/rest/public/**`, entonces la petición no se rechaza por la seguridad.
- **CA-20** — Dado un token válido de `ADMIN` o `USER`, cuando se llama a cualquier ruta fuera de `/rest/**` (p. ej. `/mvc/**`), entonces el token no autentica nada: el MVC sigue pidiendo su login por formulario.

### HU-03: Colección de Postman con la carpeta `0 - Login`
Como integrante del equipo quiero una colección de Postman con las variables de colección y el login de admin y de usuario para que cada feature pruebe sus endpoints con un token ya guardado.

**Criterios de aceptación**

- **CA-21** — Dada la colección `Finanzas Personales API` en `src/test/postman/finanzas-personales.postman_collection.json`, cuando se importa, entonces define las variables de colección `baseUrl`, `adminEmail`, `adminPassword`, `userEmail`, `userPassword`, `inactiveEmail`, `inactivePassword`, `tokenAdmin` y `tokenUser`, y contiene la carpeta `0 - Login`.
- **CA-22** — Dada una base recién iniciada en `dev`, cuando se ejecutan en el Collection Runner los requests de login de admin y de usuario, entonces cada uno verifica `200` y la presencia de `accessToken`, y guarda su token en `tokenAdmin` / `tokenUser` con un script.
- **CA-23** — Dada la carpeta `0 - Login`, cuando se ejecuta completa, entonces incluye y pasa estos casos de error: contraseña incorrecta (`401`), campos vacíos (`400`), correo inexistente (`401`), cuenta inactiva de la semilla con la contraseña correcta (`401`, mismo cuerpo que la contraseña incorrecta), petición a una ruta `/rest/...` sin token (`401`) y con token alterado (`401`).
- **CA-24** — Dada la colección completa, cuando se ejecuta de principio a fin, entonces todos los tests pasan.

### HU-04: Sin regresiones
Como equipo quiero que lo construido siga funcionando para no romper el Taller 3 ni `rest-foundation`.

**Criterios de aceptación**

- **CA-25** — Dado el módulo MVC, cuando se usan login por formulario, logout, `/mvc/admin/**` y acceso denegado, entonces se comportan igual que antes; el filtro JWT no actúa fuera de `/rest/**`.
- **CA-26** — Dadas las cadenas `@Order(2)` y `@Order(3)`, cuando se piden sus rutas, entonces responden igual que hoy.
- **CA-27** — Dado el conjunto de pruebas existente, cuando se ejecuta `./mvnw clean test`, entonces todas pasan junto con las pruebas nuevas.

### HU-05: Configuración segura del secreto

**Criterios de aceptación**

- **CA-28** — Dado `app.jwt.secret` que no es Base64 válido o decodifica a menos de 256 bits, cuando arranca la aplicación, entonces el arranque falla con un mensaje claro en español que indica el problema. *(caso de error)*
- **CA-29** — Dado `app.jwt.secret` Base64 de al menos 256 bits, cuando arranca la aplicación, entonces arranca con normalidad; sin la variable `JWT_SECRET`, usa el valor de desarrollo por defecto.
- **CA-30** — Dada la semilla de `dev`, cuando se carga, entonces incluye una cuenta de `USER` inactiva (estado 'I'), con la contraseña de las demás cuentas semilla, que no puede iniciar sesión por la API ni por el MVC.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | El login solo lo concede una cuenta que existe, cuya contraseña coincide con el hash guardado y cuyo estado es activo ('A'). | Decisión de la persona; `architecture.md` |
| RN-02 | Cualquier fallo de login (correo inexistente, contraseña incorrecta, cuenta inactiva) produce la misma respuesta `401` con el mensaje "Credenciales inválidas.", para no revelar si el correo existe ni el estado de la cuenta. | Decisión de la persona; `architecture.md` |
| RN-03 | El token es HS256 y lleva `sub` (correo), `accountId`, `name`, `authorities`, `iat` y `exp`. Vigencia por defecto: 24 h. | `architecture.md` |
| RN-04 | La clave de firma es un secreto en Base64 de al menos 256 bits, configurable por la variable de entorno `JWT_SECRET` con un valor de desarrollo por defecto; la vigencia es configurable. Un secreto menor a 256 bits o que no sea Base64 impide el arranque de la aplicación. | `architecture.md`; Preguntas abiertas P-02 |
| RN-05 | En cada petición con token, el usuario se recarga desde la base de datos: lo que vale para la autorización (cuenta activa, roles y permisos) es el estado actual de la cuenta, no lo que dice el token. El claim `authorities` es solo informativo; un cambio de rol o permisos, o una desactivación, aplica de inmediato. | `architecture.md`; C-04 |
| RN-06 | El filtro nunca rechaza ni lanza excepciones: si el token falta, está alterado o vencido, o si el usuario no existe o está inactivo, deja la petición sin autenticar y el `401` lo emite la cadena. | `architecture.md` |
| RN-07 | El filtro solo participa en la cadena de `/rest/**`; no se registra para el resto de rutas. | `architecture.md` |
| RN-08 | `POST /rest/public/auth/login` es público (bajo `/rest/public/**`); toda otra ruta de `/rest/**` exige token. | `rest-foundation` RN-01 |
| RN-09 | `email` y `password` del login son obligatorios y no pueden estar en blanco (solo `@NotBlank`, sin largo máximo); los errores de validación salen en español con `ProblemDetail` y `errors`. | `conventions.md` §Errores, §DTOs |
| RN-10 | El correo del login se normaliza (sin espacios laterales, en minúsculas) igual que en el MVC. | Comportamiento existente del MVC |
| RN-11 | La respuesta de login solo contiene el token; nunca datos de la cuenta, contraseñas ni hashes. | Decisión de la persona; `conventions.md` §DTOs |
| RN-12 | El usuario autenticado de una petición sale únicamente del token; ningún request de la API recibe `accessAccountId` ni identificadores del usuario. | `conventions.md` §JSON |
| RN-13 | No se agregan permisos, tablas ni cambios al modelo de datos. | Alcance |
| RN-14 | La semilla de `dev` (`data.sql`) incluye una cuenta de `USER` inactiva para probar los casos de cuenta inactiva en Postman. Es la única cuenta inactiva y no cambia el comportamiento del MVC para las demás. CA-17 (token de una cuenta desactivada después de emitirlo) no se puede probar en Postman y se cubre con pruebas Java. | C-03 |

## 5. Datos calculados

No aplica.

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| Iniciar sesión (`POST /rest/public/auth/login`) | Intercambiar correo y contraseña por un token de acceso. | HU-01 |
| Autenticación por token (transversal en `/rest/**`) | Identificar al usuario en cada petición protegida y recargar su estado. | HU-02 |
| Colección de Postman, carpeta `0 - Login` | Guardar `tokenAdmin` y `tokenUser` y verificar los casos de error de autenticación. | HU-03 |

## 7. Dependencias

- **Necesita de:** `rest-foundation` — cadena `@Order(1)` stateless con `/rest/public/**` público, `HttpStatusEntryPoint` 401 y `RestExceptionHandler`. M1 — cuentas, roles y permisos existentes y usuarios semilla de `dev`.
- **Restricción de verificación:** CA-12 y CA-13 de extremo a extremo requieren un controlador protegido real; mientras no exista, se verifican con pruebas de integración usando el controlador de login y rutas inexistentes (CA-11), y con pruebas unitarias. CA-13 queda para el primer feature con controlador y `@PreAuthorize`.
- **Despliegue:** se integra junto con `rest-foundation` (ya implementado): ahora `/rest/**` deja de responder solo `401`.
- **Ofrece a:** todos los features REST — usuario autenticado (`SecurityUser`) en los controladores, token para las pruebas de integración con MockMvc y las variables `tokenAdmin` / `tokenUser` de la colección de Postman. A `rest-docs` — el esquema `bearerAuth` de Swagger.

## 8. Fuera de alcance

- Registro de cuentas por la API (`/rest/public/auth/register`), perfil propio (`/rest/me`: nombre, contraseña, moneda, programa académico) y preferencias (`/rest/me/settings`): van en el feature aparte `user-profile` (ver C-01, C-02). El MVC conserva su propio login y registro.
- Refresh tokens y revocación de tokens (cierre de sesión en el servidor).
- CORS y todo lo relacionado con React.
- Swagger/springdoc (`rest-docs`).
- Bloqueo por intentos fallidos o límite de peticiones.
- Cambios en el MVC, el modelo de datos y las cadenas `@Order(2)` y `@Order(3)`.

## 9. Preguntas abiertas

Ninguna. Todas se resolvieron en la ronda 1 (ver §10).

## 10. Clarificaciones

### Ronda 1 — 2026-11-05

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿El perfil propio (nombre, contraseña, moneda, programa académico) y las preferencias se quedan en el MVC o van en la API? | A) MVC · B) Feature aparte · C) Dentro de `auth-jwt` | La persona indicó que el MVC no cubre la edición de perfil (solo roles y permisos) y que lo quiere en la API. Va en el feature aparte `user-profile` (`/rest/me`, `/rest/me/settings`, cambio de contraseña), no en `auth-jwt`. | §8, `prd.md` |
| C-02 | ¿Cómo se resuelve el autorregistro? | A) Reusar el registro del MVC · B) Registro en la API · C) Redirigir desde el MVC | Habrá dos logins y dos registros: los del MVC (sin cambios) y los de la API. El `POST /rest/public/auth/register` de la API va en `user-profile`, no en `auth-jwt`. | §8, `prd.md` |
| C-03 | ¿Cómo se prueban las cuentas inactivas (CA-06, CA-17) si `data.sql` no trae ninguna? | A) Solo pruebas Java · B) Agregar cuenta inactiva a la semilla | B) Se agrega una cuenta de `USER` inactiva a la semilla de `dev`. CA-17 igual solo se cubre con pruebas Java (necesita desactivar después de emitir el token). | CA-21, CA-23, CA-30, RN-14 |
| C-04 | ¿`authorities` del token es informativo o fuente de autorización? | A) Informativo, manda la BD · B) Manda el token hasta vencer | A) Informativo; la BD manda en cada petición. | RN-05 |
| C-05 | Si `app.jwt.secret` es inválido (no Base64 o < 256 bits), ¿cuándo falla? | A) Al arrancar · B) En el primer login | A) Falla al arrancar con un mensaje claro. | RN-04, CA-28, CA-29 |
| C-06 | ¿Largo máximo para `email` y `password` del login? | A) Solo `@NotBlank` · B) Máximo en email · C) En ambos | A) Solo `@NotBlank`. | RN-09 |

**Cambios aplicados a la spec**

- Estado `Clarificada`; sección 9 sin preguntas abiertas.
- §8: el registro por API, el perfil propio y las preferencias pasan al feature `user-profile`.
- CA-21: agrega las variables `inactiveEmail` e `inactivePassword`. CA-23: agrega el caso de cuenta inactiva (`401`).
- Nueva HU-05 con CA-28 y CA-29 (secreto inválido falla al arrancar) y CA-30 (cuenta inactiva en la semilla).
- RN-05 (authorities informativo), RN-09 (sin largo máximo) y nueva RN-14 (cuenta inactiva en la semilla; CA-17 solo con pruebas Java).

**Cambios pendientes fuera de la spec** (requieren confirmación)

- `prd.md`: agregar el slug `user-profile` al backlog (registro por API, `/rest/me`, `/rest/me/settings`, cambio de contraseña; depende de `auth-jwt`), resolver el «Por decidir» y ajustar «Fuera del alcance», que hoy dice que la gestión de usuarios no se expone por la API.
- `prd.md`: documentar la cuenta semilla inactiva en la lista de usuarios semilla de `dev`.
- Revisar que la nueva cuenta inactiva no rompa pruebas existentes del MVC que cuenten o listen cuentas (CA-25, CA-27).
