# Spec: Base técnica de la API REST

| Campo | Valor |
|-------|-------|
| Slug | `rest-foundation` |
| Módulo | Transversal (infraestructura de la API) |
| Responsable | A — Jhostin |
| Estado | Clarificada |
| Última actualización | 2026-11-01 |
| Fuentes | `.claude/memory/prd.md`, `.claude/memory/architecture.md`, `.claude/memory/conventions.md` (Errores, Autorización); proyecto de ejemplo del curso (`compunet2-20262`) |

## 1. Contexto y objetivo

La API REST de los módulos financieros todavía no tiene dónde apoyarse: el manejador de errores del MVC es global (capturaría también las excepciones de la API y respondería con redirecciones) y no existe una cadena de seguridad para `/rest/**`. Este feature deja lista esa base mínima, siguiendo el proyecto de ejemplo del curso, para que los demás features solo agreguen controladores. No expone endpoints de negocio ni autenticación JWT (eso es `auth-jwt`), ni documentación Swagger (`rest-docs`).

Las dependencias (MapStruct, jjwt) y el `finalName` del WAR ya están en el `pom.xml` y quedan fuera de este feature.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| Cliente de la API (Postman) | Ninguno por ahora | Recibir errores uniformes. Todo `/rest/**` exige autenticación salvo `/rest/public/**`. |
| Persona del MVC (USER / ADMIN) | Los actuales | Seguir usando `/mvc/**` exactamente igual. |
| Desarrolladora/or de features REST | — | Escribir controladores en `controller/rest` y obtener el manejo de errores sin configuración adicional. |

## 3. Historias de usuario

### HU-01: Rechazo de peticiones sin autenticar
Como cliente de la API quiero recibir un `401` cuando llamo a `/rest/**` sin una autenticación válida para saber que debo iniciar sesión, sin que me redirijan a una pantalla HTML.

**Criterios de aceptación**

- **CA-01** — Dado un request sin cabecera `Authorization`, cuando se llama a una ruta bajo `/rest/**` que no esté en `/rest/public/**`, entonces responde `401` (sin cuerpo).
- **CA-02** — Dado un request sin autenticar a una ruta de `/rest/**` que no existe, cuando se procesa, entonces responde `401` (la autenticación se evalúa antes que la existencia de la ruta).
- **CA-03** — Dado un request sin autenticar a `/rest/**`, cuando se procesa, entonces no hay redirección (`3xx`), no se crea sesión HTTP ni se emite cookie `JSESSIONID`.
- **CA-04** — Dado un request `POST` sin token y sin cabecera CSRF a `/rest/**`, cuando se procesa, entonces la respuesta es `401` y no `403` por CSRF. *(caso de error)*
- **CA-25** — Dado un request sin autenticar a una ruta bajo `/rest/public/**`, cuando se procesa, entonces la seguridad no lo rechaza (sin controladores todavía, la respuesta es `404` y no `401`).

### HU-02: Rechazo por falta de permiso
Como cliente de la API quiero recibir un `403` en JSON cuando estoy autenticado pero no tengo el permiso requerido para saber que la acción no me corresponde.

**Criterios de aceptación**

- **CA-05** — Dado un usuario autenticado sin el permiso que exige un método (`@PreAuthorize`), cuando lo invoca, entonces responde `403` con `ProblemDetail`.
- **CA-06** — Dado un `AccessDeniedException` lanzado dentro de un controlador REST, cuando se procesa, entonces el cliente recibe el `403` y no un `500`. *(caso de error)*

### HU-03: Errores de negocio y validación uniformes
Como cliente de la API quiero que los errores de los controladores tengan el mismo formato y el código HTTP correcto para poder mostrar los mensajes sin lógica especial por endpoint.

**Criterios de aceptación**

- **CA-07** — Dado un body que no pasa Bean Validation, cuando se envía a un controlador REST, entonces responde `400` con `ProblemDetail` y la propiedad `errors` con un mapa `campo → mensaje`.
- **CA-08** — Dado un JSON mal formado o un parámetro con tipo incorrecto (`MethodArgumentTypeMismatchException`), cuando se envía, entonces responde `400` con `ProblemDetail`.
- **CA-09** — Dado un servicio que lanza `ValidationException`, cuando la ejecuta un controlador REST, entonces responde `400` con el mensaje de la excepción en `detail`.
- **CA-10** — Dado un servicio que lanza `EntityNotFoundException` (no existe o no es del usuario), cuando se procesa, entonces responde `404` con `ProblemDetail`, sin revelar si el recurso existe para otra persona.
- **CA-11** — Dado un servicio que lanza `ConflictException` o `DataIntegrityViolationException`, cuando se procesa, entonces responde `409` con `ProblemDetail`.
- **CA-12** — Dada una excepción no controlada en un controlador REST, cuando se procesa, entonces responde `500` con un `detail` genérico y sin stack trace, nombres de clase ni mensajes internos, y el error queda en el log del servidor.

### HU-04: Aislamiento del manejo de errores del MVC
Como persona que usa las pantallas del MVC quiero que sus errores sigan redirigiendo con mensaje flash para que la interfaz web funcione igual que antes.

**Criterios de aceptación**

- **CA-14** — Dado un error de negocio lanzado desde un controlador de `com.icesi.controller.mvc`, cuando se procesa, entonces se redirige al Referer (o a la página por defecto) con `errorMessage` en flash, igual que hoy.
- **CA-15** — Dada la misma excepción lanzada desde un controlador de `com.icesi.controller.rest`, cuando se procesa, entonces la atiende solo `RestExceptionHandler` (JSON) y nunca `GlobalExceptionHandler` (redirección). *(caso de error)*

### HU-07: Sin regresiones
Como equipo quiero que lo ya construido siga funcionando para no romper el Taller 3.

**Criterios de aceptación**

- **CA-20** — Dado el módulo MVC, cuando se ejecutan login por formulario, logout, rutas `/mvc/admin/**` (solo `ADMIN`) y acceso denegado, entonces se comportan igual que antes de este feature.
- **CA-21** — Dada la cadena de respaldo `@Order(3)`, cuando se piden estáticos, `/`, `/error` y `/h2-console/**`, entonces responden igual que hoy; cualquier otra ruta fuera de `/rest/**` y `/mvc/**` sigue en `denyAll`.
- **CA-22** — Dado el conjunto de pruebas existente (145), cuando se ejecuta `./mvnw clean test`, entonces todas pasan.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Toda ruta bajo `/rest/**` exige autenticación, salvo `/rest/public/**` (un solo `permitAll`, donde `auth-jwt` pondrá el login). | Decisión de la persona; proyecto de ejemplo |
| RN-02 | La cadena de `/rest/**` es `@Order(1)`, stateless (sin sesión), con CSRF deshabilitado. Las cadenas `@Order(2)` y `@Order(3)` no se modifican. | `architecture.md` |
| RN-03 | El `401` lo responde `HttpStatusEntryPoint` de Spring, sin cuerpo; el `403` de `@PreAuthorize` y los demás errores de controladores salen de `RestExceptionHandler` como `ProblemDetail`. No se crean clases propias de entry point ni de access denied handler. | C-08 |
| RN-04 | Mapeo de errores: Bean Validation / JSON o tipo inválido / `ValidationException` → 400; sin autenticar → 401; sin permiso → 403; no existe o ajeno → 404; duplicado o con dependientes → 409; no controlado → 500 genérico. | `conventions.md` §Errores |
| RN-05 | Los mensajes al usuario (`detail`, valores de `errors`) van en español con tildes; el error 500 nunca expone detalles internos. | `conventions.md` §Idioma |
| RN-06 | `GlobalExceptionHandler` solo atiende `com.icesi.controller.mvc`; `RestExceptionHandler` solo atiende `com.icesi.controller.rest`. | `architecture.md` |
| RN-09 | No se agregan permisos, endpoints de negocio, Swagger, CORS, paginación ni cambios al modelo de datos. Las rutas inexistentes (404), el método no soportado (405) y el content-type no soportado (415) quedan con la respuesta por defecto de Spring. | Alcance; C-08 |

## 5. Datos calculados

No aplica.

## 6. Operaciones expuestas

Este feature no expone endpoints de negocio. Entrega comportamiento transversal sobre `/rest/**`:

| Capacidad | Propósito | HU |
|-----------|-----------|----|
| Cadena de seguridad de la API | Exigir autenticación (salvo `/rest/public/**`), stateless, sin CSRF, 401 | HU-01 |
| Manejador de errores REST | Mapeo excepción → HTTP con `ProblemDetail`, incluido el 403 | HU-02, HU-03 |
| Limitación del manejador MVC | Evitar que capture errores de la API | HU-04 |

## 7. Dependencias

- **Necesita de:** ninguno. Las dependencias de Maven ya existen.
- **Restricción de despliegue:** hasta que exista `auth-jwt` no hay forma de autenticarse en `/rest/**`. Este feature se integra y despliega junto con `auth-jwt` (C-04).
- **Verificación:** no hay controladores en `controller.rest`. En este feature se verifican con pruebas de integración CA-01 a CA-04, CA-25 y CA-20 a CA-22, y con pruebas unitarias del handler CA-05 a CA-12. CA-05, CA-06, CA-14 y CA-15 de extremo a extremo se verifican en el primer feature con controlador real (C-05).
- **Ofrece a:** `auth-jwt` (cadena `@Order(1)` a la que agrega el filtro JWT; `/rest/public/**` para el login) y a todos los features REST (`RestExceptionHandler`).

## 8. Fuera de alcance

- JWT, login y el filtro de autenticación (`auth-jwt`).
- Swagger/springdoc (`rest-docs`).
- Mappers, DTOs y controladores de negocio.
- CORS y todo lo relacionado con el frontend React (C-07).
- Paginación (`VIA_DTO`) y respuestas personalizadas para 404 de rutas, 405 y 415 (C-08).
- Cambios en las dependencias del `pom.xml`, en el modelo de datos o en el MVC.

## 9. Preguntas abiertas

Ninguna.

## 10. Clarificaciones

### Ronda 3 — 2026-11-01

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-08 | ¿Qué partes del diseño sobran comparadas con el proyecto de ejemplo del curso? | A) mantener el diseño completo · B) simplificar como el ejemplo | B, por decisión de la persona: sin `/v1` en las rutas; `/rest/public/**` público; 401 con `HttpStatusEntryPoint` sin cuerpo; 403 vía `RestExceptionHandler`; sin clases propias de entry point/access denied handler, sin `ProblemDetailWriter`, sin resolvedor para 404/405/415 de enrutamiento y sin paginación `VIA_DTO`. Se mantiene `ProblemDetail` como formato de los errores de controladores. | HU-01, HU-02, HU-03; se eliminan HU-06, CA-13, CA-19, CA-23, CA-24, RN-08 y RN-10 (los ids no se reutilizan); se agregan CA-25 y RN-09 actualizada; C-01 y C-06 quedan sin efecto |

**Cambios aplicados a la spec (ronda 3)**

- HU-01: 401 sin cuerpo; CA-25 para `/rest/public/**`.
- HU-02: el 403 sale del handler REST.
- HU-03: sin CA-13, CA-23 ni CA-24.
- Eliminada HU-06 (paginación).
- RN-01, RN-03 y RN-09 reescritas; eliminadas RN-08 y RN-10.

**Cambios aplicados fuera de la spec**

- `prd.md`, `architecture.md` y `conventions.md` actualizados con las mismas simplificaciones (rutas `/rest/<recurso>`, Postman con variables de colección, mappers con dos métodos, sin cobertura mínima).

### Ronda 1 — 2026-11-01

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | Respuesta ante ruta inexistente, método no soportado y content-type no soportado (autenticado) | A) 404/405/415 con `ProblemDetail` · B) comportamiento por defecto de Spring | A: contrato uniforme de errores | HU-03, CA-23, CA-24, RN-10 |
| C-02 | Headers permitidos en CORS | A) `Authorization` y `Content-Type` · B) solo `Authorization` | A (sin efecto desde C-07) | HU-05, CA-16, RN-07 |
| C-03 | Formato de `app.cors.allowed-origins` | A) lista separada por comas · B) un solo origen | A (sin efecto desde C-07) | HU-05, CA-17, RN-07 |
| C-04 | Login `401` hasta que exista `auth-jwt` | A) aceptar y desplegar juntos · B) `permitAll` al login ya | A: se mantiene el alcance; integración conjunta | RN-01, §7 |
| C-05 | Verificación sin controladores REST | A) controlador de prueba en `src/test` · B) diferir al primer feature real | B: se difieren CA-05 a CA-15, CA-19, CA-23 y CA-24 | §7 |

### Ronda 2 — 2026-11-01

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-06 | Verificación de CA-23 (404 por ruta inexistente) sin controladores | A) mover a este feature · B) mantener diferido | A: se puede verificar con MockMvc autenticado, sin controlador | §7, CA-23 |
| C-07 | CORS y consumo desde React | A) diferir a otro feature · B) eliminar de la spec | B, por decisión de la persona («no hagamos nada que tenga que ver con React por ahora»): se eliminan HU-05, CA-16 a CA-18 y RN-07. Los ids no se reutilizan. C-02 y C-03 quedan sin efecto | HU-05, RN-07, §1, §2, §6, §7, §8 |

**Cambios aplicados a la spec (ronda 2)**

- Eliminadas HU-05, CA-16 a CA-18, RN-07 y la fila de CORS en §6; textos de §1, §2, HU-03 y HU-06 sin referencias a React.
- §7: CA-23 pasa a verificarse en este feature.
- §8: CORS agregado a fuera de alcance.

**Cambios aplicados a la spec (ronda 1)**

- CA-23 y CA-24 (404, 405, 415) en HU-03; RN-10.
- CA-16 y CA-17: header `Content-Type` y lista de orígenes separada por comas; RN-07 actualizada (eliminadas en la ronda 2).
- §7: restricción de despliegue conjunto con `auth-jwt` y criterios diferidos de verificación.
- Preguntas abiertas resueltas y eliminadas.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- `conventions.md` §Errores: agregar las filas 404 (ruta inexistente), 405 y 415 a la tabla de errores.
