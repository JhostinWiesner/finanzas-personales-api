# Spec: Registro y perfil propio por la API

| Campo | Valor |
|-------|-------|
| Slug | `user-profile` |
| Módulo | Transversal (autoservicio sobre el M1: cuentas de acceso, preferencias y catálogos) |
| Responsable | A — Jhostin |
| Estado | Implementado |
| Última actualización | 2026-11-08 |
| Fuentes | `docs/modelo_datos.md` §M1, `.claude/memory/prd.md` (decisión de `auth-jwt`), `.claude/memory/conventions.md`, `.claude/specs/auth-jwt.md`, servicios `IAccessAccountService`, `IUserSettingsService`, `IAcademicProgramService`, `ICurrencyService` |

## 1. Contexto y objetivo

El frontend en React necesita que una persona de la comunidad Icesi se registre, consulte y edite su propio perfil y cambie su contraseña, todo por la API. Hoy eso solo existe en el MVC (registro) o no existe (perfil propio). Este feature agrega el autorregistro público, los catálogos que el formulario de registro necesita antes de iniciar sesión, y el autoservicio del usuario autenticado. Todo opera sobre el usuario del token, nunca sobre otros: la gestión de usuarios, roles y permisos sigue siendo del admin en el MVC. La lógica de negocio ya existe en los servicios del M1 y se reutiliza sin duplicarla.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| Cliente sin token | Ninguno (`/rest/public/**`) | Registrarse y leer los catálogos de monedas y programas académicos. |
| USER (cuenta activa) | Solo estar autenticado (`isAuthenticated()`) | Ver y editar su propio perfil, sus preferencias y su contraseña. |
| ADMIN (cuenta activa) | Solo estar autenticado (`isAuthenticated()`) | Ver y editar su propio perfil y contraseña. Sus preferencias solo existen si conserva el rol `USER` (p. ej. se autorregistró y luego fue promovido). |

## 3. Historias de usuario

### HU-01: Registrarme por la API
Como persona de la comunidad Icesi quiero crear mi cuenta desde la aplicación para empezar a usar la plataforma.

**Criterios de aceptación**

- **CA-01** — Dado un body válido (correo institucional, nombre, contraseña que cumple la política y `confirmPassword` igual), cuando se envía `POST /rest/public/auth/register` sin token, entonces responde `201` con el perfil creado (mismo cuerpo que `GET /rest/me`), la cuenta queda activa con rol `USER`, fecha de registro de hoy y sus preferencias creadas.
- **CA-02** — Dada una respuesta `201`, cuando se examina, entonces no contiene token ni contraseña ni hash, y no se crea sesión HTTP: el registro no inicia sesión.
- **CA-03** — Dado un registro sin `currencyCode`, cuando se crea la cuenta, entonces su moneda es `COP`.
- **CA-04** — Dado un registro con `academicProgramId` y `currencyCode` existentes, cuando se crea la cuenta, entonces el perfil devuelve ese programa y esa moneda.
- **CA-05** — Dado un registro sin `academicProgramId`, cuando se crea la cuenta, entonces el programa académico queda vacío.
- **CA-06** — Dada la cuenta recién registrada, cuando inicia sesión en `POST /rest/public/auth/login` con su correo y contraseña, entonces recibe `200` y su token.
- **CA-07** — Dado un correo fuera de `@u.icesi.edu.co` y `@icesi.edu.co`, cuando se registra, entonces responde `400` con `ProblemDetail` cuyo `detail` es el mensaje que da el servicio. *(caso de error)*
- **CA-08** — Dado un correo ya registrado (sin importar mayúsculas), cuando se registra, entonces responde `409` con `ProblemDetail` cuyo `detail` es el mensaje del servicio ("El correo ya se encuentra registrado: ..."), y no se crea ninguna cuenta. *(caso de error)*
- **CA-09** — Dado un `confirmPassword` distinto de `password`, cuando se registra, entonces responde `400` con `ProblemDetail` y no se crea la cuenta. *(caso de error)*
- **CA-10** — Dada una contraseña que incumple la política, cuando se registra, entonces responde `400` con el mensaje del servicio. *(caso de error)*
- **CA-11** — Dado un `academicProgramId` o un `currencyCode` inexistente, cuando se registra, entonces responde `404` y no se crea la cuenta. *(caso de error)*
- **CA-12** — Dado un body con `email`, `fullName`, `password` o `confirmPassword` vacío, en blanco o ausente, o un JSON mal formado, cuando se envía, entonces responde `400` con `ProblemDetail` y, para campos inválidos, `errors` con un mensaje en español por campo. *(caso de error)*
- **CA-13** — Dado un correo con mayúsculas o espacios laterales, cuando se registra, entonces se guarda normalizado (minúsculas, sin espacios), igual que en el MVC.

### HU-02: Consultar los catálogos antes de iniciar sesión
Como persona que se está registrando quiero ver las monedas y los programas académicos disponibles para llenar el formulario.

**Criterios de aceptación**

- **CA-14** — Dado un cliente sin token, cuando llama a `GET /rest/public/currencies`, entonces responde `200` con la lista de monedas (`code`, `name`, `symbol`); en `dev` son `COP`, `USD` y `EUR`.
- **CA-15** — Dado un cliente sin token, cuando llama a `GET /rest/public/academic-programs`, entonces responde `200` con la lista de programas (`id`, `name`).
- **CA-16** — Dado cualquiera de los dos catálogos, cuando se pide con `POST`, `PUT` o `DELETE`, entonces no se puede modificar (solo lectura): responde `405`. *(caso de error)*

### HU-03: Ver mi perfil
Como usuario autenticado quiero consultar mis datos para mostrarlos en la aplicación.

**Criterios de aceptación**

- **CA-17** — Dado un token válido, cuando llama a `GET /rest/me`, entonces responde `200` con `id`, `email`, `fullName`, `photo`, `registrationDate`, `roles`, el programa académico (`id` y nombre, o vacío) y la moneda (`code`, `name`, `symbol`).
- **CA-45** — Dada una cuenta sin preferencias (p. ej. el ADMIN semilla `admin.sistema@icesi.edu.co`), cuando llama a `GET /rest/me`, entonces responde `200` con los datos de la cuenta y el programa académico y la moneda en `null`.
- **CA-18** — Dado el usuario semilla `laura.perez@icesi.edu.co`, cuando consulta su perfil, entonces los datos corresponden a esa cuenta y no a otra.
- **CA-19** — Dado que `GET /rest/me` no recibe ningún identificador, cuando se llama, entonces la cuenta sale únicamente del token.
- **CA-20** — Dada la respuesta, cuando se examina, entonces nunca incluye contraseña ni hash.
- **CA-21** — Dada una petición sin token, con token alterado o vencido, o de una cuenta desactivada, cuando se llama a cualquiera de las rutas de `/rest/me`, entonces responde `401` sin cuerpo. *(caso de error)*

### HU-04: Editar mi nombre y mi foto
Como usuario autenticado quiero actualizar mi nombre y mi foto para mantener mi perfil al día.

**Criterios de aceptación**

- **CA-22** — Dado un body válido con `fullName` y `photo` (URL `http` o `https`), cuando llama a `PUT /rest/me`, entonces responde `200` con el perfil actualizado y un `GET /rest/me` posterior refleja el cambio.
- **CA-46** — Dada una cuenta con foto, cuando llama a `PUT /rest/me` con `photo` nula, ausente o vacía, entonces responde `200` y la foto queda vacía (`null`); un `GET /rest/me` posterior lo confirma. `PUT` reemplaza los campos editables: `fullName` es obligatorio y `photo` opcional.
- **CA-23** — Dado un body que además trae `email`, cuando llama a `PUT /rest/me`, entonces el correo no cambia (no es editable) y el token sigue siendo válido.
- **CA-24** — Dado un `fullName` vacío o en blanco, cuando se envía, entonces responde `400` con `errors` por campo. *(caso de error)*
- **CA-25** — Dado un `fullName` de más de 150 caracteres o una `photo` de más de 1024, cuando se envía, entonces responde `400` con `errors` por campo. *(caso de error)*
- **CA-47** — Dada una `photo` que no es una URL `http` o `https` (p. ej. `ftp://x` o texto suelto), cuando se envía, entonces responde `400` con `errors.photo` en español. *(caso de error)*
- **CA-26** — Dado un `PUT /rest/me`, cuando se ejecuta, entonces solo cambia la cuenta del token, sin importar el contenido del body.

### HU-05: Cambiar mi programa académico y mi moneda
Como usuario autenticado quiero cambiar mis preferencias para que la aplicación use mi moneda y refleje mi carrera.

**Criterios de aceptación**

- **CA-27** — Dado un `currencyCode` existente y un `academicProgramId` existente, cuando llama a `PUT /rest/me/settings`, entonces responde `200` con el perfil actualizado con ambos valores.
- **CA-28** — Dado `academicProgramId` nulo o ausente, cuando llama a `PUT /rest/me/settings`, entonces el programa académico queda vacío (se quita) y la moneda se actualiza.
- **CA-29** — Dado un `academicProgramId` o un `currencyCode` inexistente, cuando se envía, entonces responde `404` y las preferencias no cambian. *(caso de error)*
- **CA-30** — Dado un `currencyCode` vacío o en blanco, cuando se envía, entonces responde `400` con `errors` por campo. *(caso de error)*
- **CA-48** — Dada una cuenta sin rol `USER` (y por tanto sin preferencias, p. ej. el ADMIN semilla), cuando llama a `PUT /rest/me/settings`, entonces responde `400` con el mensaje del servicio y no se crea ninguna fila de preferencias. *(caso de error)*
- **CA-49** — Dada una cuenta con roles `ADMIN` y `USER` y preferencias, cuando llama a `PUT /rest/me/settings`, entonces funciona igual que para un `USER`.

### HU-06: Cambiar mi contraseña
Como usuario autenticado quiero cambiar mi contraseña para mantener mi cuenta segura.

**Criterios de aceptación**

- **CA-31** — Dados `currentPassword` correcta, `newPassword` que cumple la política y distinta de la actual, y `confirmPassword` igual, cuando llama a `PUT /rest/me/password`, entonces responde `204` sin cuerpo.
- **CA-32** — Dado el `204` del CA-31, cuando la persona inicia sesión después, entonces la contraseña nueva funciona y la anterior responde `401`.
- **CA-33** — Dada una `currentPassword` incorrecta, cuando se envía, entonces responde `400` con el mensaje del servicio y la contraseña no cambia. *(caso de error)*
- **CA-34** — Dada una `newPassword` que incumple la política o es igual a la actual, cuando se envía, entonces responde `400` con el mensaje del servicio. *(caso de error)*
- **CA-35** — Dado un `confirmPassword` distinto de `newPassword`, cuando se envía, entonces responde `400` y la contraseña no cambia. *(caso de error)*
- **CA-36** — Dado un body con algún campo vacío, en blanco o ausente, cuando se envía, entonces responde `400` con `errors` por campo. *(caso de error)*

### HU-07: Colección de Postman, carpeta `7 - Perfil`
Como integrante del equipo quiero la carpeta `7 - Perfil` en la colección para probar el feature de punta a punta.

**Criterios de aceptación**

- **CA-37** — Dada la carpeta `7 - Perfil`, cuando se ejecuta en el Collection Runner sobre una base recién iniciada, entonces contiene `Casos felices` y `Casos de error` y todos sus tests pasan.
- **CA-38** — Dada la carpeta, cuando se revisa, entonces usa `tokenUser` de `0 - Login` para los usuarios semilla; su única excepción a «los logins van en `0 - Login`» es el login de la cuenta de prueba que ella misma registra (guarda `tokenProfile`). No escribe ids a mano en URLs ni bodies y rotula los pasos auxiliares como `Preparar:`, `Verificar:` y `Limpieza:`.
- **CA-39** — Dado el cambio de contraseña, cuando se prueba, entonces se hace con un usuario recién registrado en la propia carpeta y nunca con los usuarios semilla.
- **CA-40** — Dado el final de la carpeta, cuando termina, entonces los usuarios semilla (`laura.perez`, `mateo.rios`, `admin.sistema`) quedan exactamente como estaban: mismo nombre, foto, preferencias y contraseña . La cuenta de prueba registrada por la carpeta se queda en la base (la API no borra cuentas) con un correo único por corrida (con marca de tiempo, dentro de `@u.icesi.edu.co`), de modo que la carpeta se puede ejecutar varias veces; sus datos de prueba terminan con la contraseña original, y el paso final lo rotula como `Limpieza:`.
- **CA-41** — Dados los casos de error mínimos, cuando se ejecuta la carpeta, entonces incluye `400` (validación, correo fuera de dominio, contraseñas distintas), `401` (sin token en `/rest/me`), `404` (programa o moneda inexistente) y la verificación de que el correo no cambia con `PUT /rest/me`.

### HU-08: Sin regresiones
Como equipo quiero que lo construido siga funcionando.

**Criterios de aceptación**

- **CA-42** — Dado el MVC (login, registro, `/mvc/admin/**`), cuando se usa, entonces se comporta igual que antes.
- **CA-43** — Dado `POST /rest/public/auth/login`, cuando se usa, entonces se comporta igual que antes.
- **CA-44** — Dado el conjunto de pruebas existente, cuando se ejecuta `./mvnw clean test`, entonces pasa junto con las pruebas nuevas.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Todo lo de `/rest/me` opera sobre la cuenta del token; ningún request recibe `accessAccountId` ni un identificador de usuario. | `conventions.md` §JSON; decisión de la persona |
| RN-02 | `/rest/public/auth/register`, `/rest/public/currencies` y `/rest/public/academic-programs` son públicos; `/rest/me/**` exige solo estar autenticado, sin permisos específicos. | Decisión de la persona; `rest-foundation` RN-01 |
| RN-03 | El correo debe pertenecer a `@u.icesi.edu.co` o `@icesi.edu.co`, no estar registrado y se guarda normalizado. | RF9; `registerStudentOrStaff` |
| RN-04 | La cuenta registrada queda activa con rol `USER`, fecha de registro de hoy y sus preferencias creadas; el registro no inicia sesión ni devuelve token. | Decisión de la persona; `registerStudentOrStaff` |
| RN-05 | La moneda por defecto es `COP`; el programa académico es opcional. | `modelo_datos.md` §M1 |
| RN-06 | `password` y `confirmPassword` (registro), y `newPassword` y `confirmPassword` (cambio) deben coincidir; la comprobación es del DTO/controlador, el servicio no la hace. | Decisión de la persona |
| RN-07 | La contraseña debe cumplir `PasswordPolicy` (mínimo 8 caracteres, mayúscula, minúscula y número) al registrar y al cambiar. | `PasswordPolicy`; servicio |
| RN-08 | El cambio de contraseña exige la contraseña actual correcta y que la nueva sea distinta de la actual. | `changePassword` |
| RN-09 | El correo no se puede editar por la API: es el `sub` del JWT y la identidad institucional. Editar el perfil solo cambia `fullName` y `photo`. | Decisión de la persona |
| RN-10 | Un programa académico o una moneda inexistentes se rechazan con `404`. Los catálogos son de solo lectura desde la aplicación. | `modelo_datos.md` §M1 |
| RN-11 | `PUT /rest/me/settings` reemplaza ambos campos: `currencyCode` es obligatoria y `academicProgramId` nulo quita el programa. | C-04 |
| RN-12 | `photo` es opcional, URL `http`/`https` de hasta 1024 caracteres; no se suben archivos. `fullName` es obligatorio (hasta 150). Un `photo` nulo o vacío quita la foto. | `modelo_datos.md` §M1; C-03, C-06 |
| RN-17 | Solo las cuentas con rol `USER` tienen preferencias. Un ADMIN las conserva si conserva el rol `USER`; sin ellas, `GET /rest/me` devuelve programa y moneda `null` y `PUT /rest/me/settings` responde `400`. | `modelo_datos.md` §M1; C-01 |
| RN-18 | Un correo ya registrado en el registro responde `409`. | C-02 |
| RN-13 | Las respuestas nunca incluyen contraseñas ni hashes, y no exponen entidades anidadas completas. | `conventions.md` §DTOs |
| RN-14 | La lógica vive en los servicios existentes; el controlador no la duplica. Los fallos de negocio salen con el mensaje del servicio. | Decisión de la persona |
| RN-15 | Cambiar la contraseña no invalida los tokens ya emitidos. | Decisión de la persona (fuera de alcance) |
| RN-16 | No se agregan permisos, tablas ni cambios al modelo de datos. | Alcance |

## 5. Datos calculados

No aplica. `roles` en el perfil se lee de la cuenta; no se calcula ni se almacena aparte.

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| Registrarse (`POST /rest/public/auth/register`) | Crear una cuenta `USER` y devolver su perfil, sin login. | HU-01 |
| Listar monedas (`GET /rest/public/currencies`) | Llenar el formulario de registro. | HU-02 |
| Listar programas académicos (`GET /rest/public/academic-programs`) | Llenar el formulario de registro. | HU-02 |
| Consultar mi perfil (`GET /rest/me`) | Datos de la cuenta del token con programa y moneda. | HU-03 |
| Actualizar mi perfil (`PUT /rest/me`) | Cambiar `fullName` y `photo`. | HU-04 |
| Actualizar mis preferencias (`PUT /rest/me/settings`) | Cambiar programa académico y moneda. | HU-05 |
| Cambiar mi contraseña (`PUT /rest/me/password`) | Reemplazar la contraseña tras verificar la actual. | HU-06 |
| Carpeta de Postman `7 - Perfil` | Probar todo lo anterior. | HU-07 |

## 7. Dependencias

- **Necesita de:** `auth-jwt` — cadena `/rest/**`, filtro JWT, `SecurityUser`, login y colección de Postman. M1 — servicios `IAccessAccountService`, `IUserSettingsService`, `IAcademicProgramService`, `ICurrencyService` y usuarios semilla.
- **Ofrece a:** el frontend en React — registro y perfil. A los demás features — nada nuevo; `/rest/me` es la referencia para leer los datos del usuario del token.

## 8. Fuera de alcance

- Cambiar el correo.
- Eliminar la propia cuenta.
- Recuperar la contraseña olvidada.
- Subir archivos: `photo` es solo una URL.
- Invalidar los tokens al cambiar la contraseña.
- Gestionar a otros usuarios, roles y permisos (sigue en el MVC).
- Login automático tras el registro.
- Cambios al MVC, al modelo de datos y a las cadenas `@Order(2)` y `@Order(3)`.
- Swagger (`rest-docs`) y CORS.

## 9. Preguntas abiertas

Ninguna. Todas se resolvieron en la ronda 1 (ver §10).

## 10. Clarificaciones

### Ronda 1 — 2026-11-08

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿Qué hacen `GET /rest/me` y `PUT /rest/me/settings` para un ADMIN? | A) GET con nulls y PUT 400 · B) GET con nulls y PUT crea preferencias · C) 403 | Aclaración de la persona: hoy un admin nace por autorregistro (con preferencias) y luego otro admin le asigna el rol, así que lo normal es que las conserve y actúe como USER. Para quien no las tiene (el ADMIN semilla): A) GET con nulls y PUT 400. | CA-45, CA-48, CA-49, RN-17 |
| C-02 | ¿Código del registro con correo duplicado? | A) 400 con el mensaje del servicio · B) 409 | B) `409`, siguiendo `conventions.md`. Obliga a cambiar el servicio a `ConflictException` (ver cambios pendientes). | CA-08, RN-18 |
| C-03 | ¿Se puede quitar la foto con `PUT /rest/me`? | A) No · B) `photo` nula o vacía la quita | B) Se permite quitarla; `PUT` reemplaza `fullName` (obligatorio) y `photo` (opcional). Obliga a ajustar `updateAccount` (ver cambios pendientes). | CA-46, RN-12 |
| C-04 | ¿Contrato de `PUT /rest/me/settings`? | A) Reemplazo de ambos, moneda obligatoria, vía `createOrUpdateSettings` · B) Dos operaciones | A) Reemplazo de ambos; `academicProgramId` nulo quita el programa. | CA-27, CA-28, CA-30, RN-11 |
| C-05 | ¿Dónde va el login de la cuenta registrada en Postman y qué pasa con ella? | A) Login dentro de `7 - Perfil` · B) Registro y login en `0 - Login` | A) Excepción documentada; la cuenta queda en la base con correo único por corrida (marca de tiempo). | CA-38, CA-40 |
| C-06 | ¿Validación de `photo` y largos? | A) Solo largos · B) Largos y URL `http`/`https` | B) `photo` debe ser URL `http`/`https` (≤ 1024); `fullName` ≤ 150. | CA-25, CA-47, RN-12 |
| C-07 | ¿Se actualiza `conventions.md` con las rutas y la autorización de este feature? | A) Sí · B) Después | A) Sí, se actualiza en este paso. | `conventions.md` |

**Cambios aplicados a la spec**

- Estado `Clarificada`; §9 sin preguntas abiertas.
- CA-08 pasa a `409`; CA-17/CA-45 cubre cuentas sin preferencias; CA-22 y nuevo CA-46 (quitar la foto); CA-25 con largos concretos y nuevo CA-47 (`photo` como URL); CA-30 sin referencia a P-04 y nuevos CA-48 y CA-49 (settings para ADMIN sin y con rol `USER`); CA-38 y CA-40 con la excepción de login y la cuenta de prueba.
- RN-11 y RN-12 reescritas; nuevas RN-17 (preferencias solo con rol `USER`) y RN-18 (`409` por duplicado).

**Cambios pendientes fuera de la spec** (requieren confirmación)

- Servicio, a resolver en el plan: `registerStudentOrStaff` debe lanzar `ConflictException` por correo duplicado (C-02); revisar `MvcExceptionHandler`, el controlador de registro del MVC y `AccessAccountServiceImplTest`, para que el MVC se comporte igual que antes.
- Servicio, a resolver en el plan: `updateAccount` debe poder quitar la foto sin cambiar el comportamiento que hoy usa el MVC (C-03).
- `conventions.md`: agregar las rutas del feature y la excepción de `isAuthenticated()` (C-07, ver abajo).
