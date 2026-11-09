# Spec: Revisión de cuentas — saldo consolidado y catálogos de moneda y programa académico

| Campo | Valor |
|-------|-------|
| Slug | `review-accounts` |
| Módulo | M1 (catálogos) y M2 (saldo) |
| Responsable | A — Jhostin |
| Estado | Implementado |
| Última actualización | 2026-11-09 |
| Fuentes | `docs/modelo_datos.md` §M1 (`currencies`, `academic_programs`, `user_settings`) y §M2 (fórmula del saldo); `.claude/memory/prd.md` (revisión contra el enunciado, RF11); `.claude/memory/conventions.md`; entidades `Currency`, `AcademicProgram` y `FinancialAccount`; specs `accounts-categories` y `user-profile`; indicaciones de la persona en la petición |

## 1. Contexto y objetivo

La revisión contra el enunciado (RF11) y contra la consigna del taller (CRUD por entidad) encontró dos huecos en lo que ya está hecho:

1. El enunciado pide un **saldo consolidado**: el total de lo que la persona tiene en todas sus cuentas. Hoy el frontend solo puede pedir el saldo cuenta por cuenta.
2. Las entidades `Currency` y `AcademicProgram` solo tienen lectura de lista (pública, usada por el registro). La consigna pide get by id, create, update y delete por entidad.

Este feature cierra ambos huecos sin duplicar lógica: el consolidado se arma con el servicio de saldos que ya existe, y los catálogos amplían los servicios y el controlador público que ya existen. La lectura de los catálogos sigue siendo pública (el formulario de registro la necesita antes de iniciar sesión); la escritura es solo para ADMIN.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| Cualquier persona (sin token) | ninguno | Consultar los catálogos de monedas y de programas académicos (lista y por id). |
| USER | `FINANCE_READ` | Consultar su saldo consolidado. |
| ADMIN | `FINANCE_READ` | Lo mismo que USER sobre sus propias cuentas. Ser ADMIN no da acceso a cuentas ajenas. |
| ADMIN | rol `ADMIN` | Crear, actualizar y eliminar monedas y programas académicos. |
| USER | — | No puede escribir en los catálogos (`403`). |

No se crean permisos nuevos.

## 3. Historias de usuario

Todas las rutas van bajo `/rest`.

### HU-01: Consultar mi saldo consolidado
Como USER quiero ver el total de lo que tengo en todas mis cuentas activas, con el detalle por cuenta, para saber mi situación general (RF11).

**Criterios de aceptación**

- **CA-01** — Dado un usuario con `FINANCE_READ` y varias cuentas activas, cuando consulta el saldo consolidado, entonces recibe `200` con `totalBalance` igual a la suma de los saldos actuales de esas cuentas y una lista con el saldo de cada una (los mismos campos que el saldo de una cuenta), ordenada por id de cuenta ascendente.
- **CA-02** — Dado un usuario con cuentas activas y archivadas, cuando consulta el consolidado, entonces las archivadas no aparecen en el detalle ni suman al total.
- **CA-03** — Dado un usuario sin cuentas activas, cuando consulta el consolidado, entonces recibe `200` con `totalBalance` en `0.00` y la lista vacía.
- **CA-04** — Dado que el saldo de una cuenta ya incluye movimientos y aportes activos a planes, cuando se consulta el consolidado, entonces el saldo de cada cuenta coincide con el que devuelve la consulta de saldo de esa cuenta.
- **CA-05** — Dado un usuario con cuentas, cuando otra persona consulta su consolidado, entonces solo ve sus propias cuentas. *(aislamiento por propietario)*
- **CA-06** — Dado el literal `balance`, cuando se pide `GET /rest/accounts/balance`, entonces se atiende como consolidado y no como consulta de una cuenta por id; `GET /rest/accounts/{id}` sigue funcionando para ids numéricos. *(no choque de rutas)*
- **CA-07** — Dado una petición sin token válido, cuando consulta el consolidado, entonces recibe `401`. *(sin autenticación)*
- **CA-08** — Dado un usuario sin `FINANCE_READ`, cuando consulta el consolidado, entonces recibe `403`. *(sin permiso)*

### HU-02: Consultar el catálogo de monedas
Como cualquier persona quiero listar las monedas y consultar una por su código para elegirla al registrarme o al editar mis preferencias.

**Criterios de aceptación**

- **CA-09** — Dado cualquier petición, con o sin token, cuando lista las monedas, entonces recibe `200` con todo el catálogo (comportamiento ya existente, no cambia).
- **CA-10** — Dada una moneda existente, cuando la consulta por su código, entonces recibe `200` con `code`, `name` y `symbol`.
- **CA-11** — Dado un código en minúsculas de una moneda existente (`cop`), cuando la consulta, entonces recibe `200` con el código en mayúsculas.
- **CA-12** — Dado un código que no existe, cuando lo consulta, entonces recibe `404`, también cuando el código está mal formado (`PESOS`, `12`). *(recurso inexistente)*

### HU-03: Administrar el catálogo de monedas
Como ADMIN quiero crear, actualizar y eliminar monedas para mantener el catálogo al día.

**Criterios de aceptación**

- **CA-13** — Dado un ADMIN y un `code` de 3 letras que no existe, cuando crea la moneda con `code`, `name` y `symbol`, entonces recibe `201`, el header `Location` de la nueva moneda y el cuerpo con el `code` en mayúsculas.
- **CA-14** — Dado un ADMIN, cuando crea una moneda con `code` en minúsculas (`usd`), entonces se guarda y se devuelve como `USD`.
- **CA-15** — Dado un ADMIN, cuando crea una moneda con un `code` que ya existe (en cualquier combinación de mayúsculas), entonces recibe `409`. *(duplicado)*
- **CA-16** — Dado un ADMIN, cuando crea una moneda con `code` que no son exactamente 3 letras A–Z (sin tildes, ñ, dígitos ni espacios), o con `name` o `symbol` vacíos (o solo espacios) o más largos que su máximo, entonces recibe `400` con el detalle por campo. *(validación)*
- **CA-17** — Dada una moneda existente, cuando un ADMIN la actualiza con un nuevo `name` y `symbol`, entonces recibe `200` con los datos nuevos y el `code` sin cambios.
- **CA-38** — Dado un ADMIN, cuando envía el `PUT` de una moneda con un campo `code` en el cuerpo, entonces ese campo se ignora y se edita la moneda de la ruta, con `code` sin cambios.
- **CA-39** — Dado un ADMIN, cuando crea una moneda o un programa con espacios al inicio o al final de `name` (o de `symbol`), entonces se guardan recortados.
- **CA-18** — Dado un código inexistente, cuando un ADMIN intenta actualizarlo o eliminarlo, entonces recibe `404`. *(recurso inexistente)*
- **CA-19** — Dada una moneda que ninguna cuenta usa en `user_settings` y distinta de `COP`, cuando un ADMIN la elimina, entonces recibe `204` y deja de aparecer en el catálogo.
- **CA-20** — Dada una moneda usada por al menos una fila de `user_settings`, cuando un ADMIN la elimina, entonces recibe `409` y la moneda sigue existiendo. *(con dependientes)*
- **CA-21** — Dado el código `COP`, cuando un ADMIN intenta eliminarlo, entonces recibe `409` aunque nadie lo use. *(moneda por defecto)*
- **CA-22** — Dado un USER (aunque tenga `FINANCE_WRITE`), cuando intenta crear, actualizar o eliminar una moneda, entonces recibe `403`. *(sin permiso)*
- **CA-23** — Dada una petición sin token, cuando intenta crear, actualizar o eliminar una moneda, entonces recibe `401`. *(sin autenticación)*

### HU-04: Consultar el catálogo de programas académicos
Como cualquier persona quiero listar los programas académicos y consultar uno por id para elegirlo al registrarme o al editar mi perfil.

**Criterios de aceptación**

- **CA-24** — Dado cualquier petición, con o sin token, cuando lista los programas, entonces recibe `200` con todo el catálogo (comportamiento ya existente, no cambia).
- **CA-25** — Dado un programa existente, cuando lo consulta por id, entonces recibe `200` con su `id` y su `name`.
- **CA-26** — Dado un id inexistente, cuando lo consulta, entonces recibe `404`. *(recurso inexistente)*

### HU-05: Administrar el catálogo de programas académicos
Como ADMIN quiero crear, actualizar y eliminar programas académicos para mantener el catálogo al día.

**Criterios de aceptación**

- **CA-27** — Dado un ADMIN y un nombre que no existe, cuando crea el programa, entonces recibe `201`, el header `Location` y el cuerpo con el `id` generado y el `name`.
- **CA-28** — Dado un ADMIN, cuando crea un programa cuyo nombre ya existe sin distinguir mayúsculas (`ingeniería de sistemas` frente a `Ingeniería de Sistemas`), entonces recibe `409`. *(duplicado)*
- **CA-29** — Dado un ADMIN, cuando crea o actualiza un programa con `name` vacío o de más de 100 caracteres, entonces recibe `400` con el detalle por campo. *(validación)*
- **CA-30** — Dado un programa existente, cuando un ADMIN lo renombra con un nombre libre, entonces recibe `200` con el nuevo nombre.
- **CA-31** — Dado un programa existente, cuando un ADMIN lo actualiza con su mismo nombre (aunque cambie la capitalización), entonces recibe `200`: el programa no choca consigo mismo.
- **CA-32** — Dado un programa existente, cuando un ADMIN lo renombra con el nombre de otro programa, entonces recibe `409`. *(duplicado)*
- **CA-33** — Dado un id inexistente, cuando un ADMIN intenta actualizarlo o eliminarlo, entonces recibe `404`. *(recurso inexistente)*
- **CA-34** — Dado un programa que ninguna cuenta tiene asignado, cuando un ADMIN lo elimina, entonces recibe `204` y deja de aparecer en el catálogo.
- **CA-35** — Dado un programa asignado a al menos un usuario en `user_settings`, cuando un ADMIN lo elimina, entonces recibe `409` y el programa sigue existiendo. *(con dependientes)*
- **CA-36** — Dado un USER, cuando intenta crear, actualizar o eliminar un programa, entonces recibe `403`. *(sin permiso)*
- **CA-37** — Dada una petición sin token, cuando intenta crear, actualizar o eliminar un programa, entonces recibe `401`. *(sin autenticación)*

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | El saldo consolidado suma únicamente las cuentas financieras del usuario autenticado con estado activo (`A`); las archivadas (`R`) quedan fuera del total y del detalle. | RF11; decisión de la persona |
| RN-02 | El saldo de cada cuenta del consolidado se obtiene del servicio de saldos existente; la fórmula (inicial + neto de movimientos − aportes activos) no se reimplementa. | `docs/modelo_datos.md` §M2; `conventions.md` |
| RN-03 | `totalBalance` es la suma de los saldos actuales del detalle, con escala 2; sin cuentas activas vale `0.00`. | Decisión de la persona |
| RN-04 | La lectura de ambos catálogos es pública (`/rest/public/**`). La escritura exige el rol `ADMIN`. | Decisión de la persona; `conventions.md` §Autorización |
| RN-05 | El `code` de una moneda son exactamente 3 letras ASCII (A–Z) y se normaliza a mayúsculas al crear y al consultar. | ISO 4217; decisión de la persona |
| RN-06 | El `code` de una moneda es único; crear con un código existente es un conflicto (`409`). | `docs/modelo_datos.md` §M1 (PK natural) |
| RN-07 | El `code` de una moneda no cambia: la actualización solo edita `name` y `symbol`; el cuerpo del `PUT` no define `code` y, si llega, se ignora (el código sale de la ruta). Un código mal formado en una consulta o en la ruta es un `404`, no un `400`. | `docs/modelo_datos.md` §M1 (llave inmutable); decisión de la persona |
| RN-08 | `name` de moneda: obligatorio, máximo 50 caracteres. `symbol`: obligatorio, máximo 5. | Entidad `Currency` |
| RN-09 | No se elimina una moneda usada por alguna fila de `user_settings`. | Decisión de la persona; FK `user_settings.currency_code` |
| RN-10 | No se elimina `COP`, por ser la moneda por defecto del registro y de las preferencias. | Decisión de la persona; `user-profile` |
| RN-11 | El nombre de un programa académico es obligatorio, de máximo 100 caracteres y único sin distinguir mayúsculas. Al actualizar, el programa no se compara consigo mismo. | `docs/modelo_datos.md` §M1; decisión de la persona |
| RN-12 | No se elimina un programa asignado a algún usuario (`user_settings.academic_program_id`). | Decisión de la persona; FK |
| RN-14 | `name` y `symbol` de monedas, y `name` de programas, se recortan (espacios al inicio y al final) antes de validar y de comparar unicidad; un valor solo con espacios cuenta como vacío. | Decisión de la persona (C-05) |
| RN-13 | Los mensajes de error van en español; los conflictos y dependientes responden `409`, lo inexistente `404` y la validación `400`, según `RestExceptionHandler`. | `conventions.md` §Errores |

## 5. Datos calculados

| Dato | Definición | Dónde se usa |
|------|------------|--------------|
| Saldo consolidado | Suma de `currentBalance` de cada cuenta activa del usuario; cada `currentBalance` es el del servicio de saldos. | HU-01 |
| Detalle del consolidado | Lista del saldo de cada cuenta activa (inicial, neto de movimientos, aportes activos y saldo actual), ordenada por id de cuenta ascendente; trae `accountId` y montos, sin nombre. | HU-01 |

Ninguno se almacena. El resultado es un valor calculado, no una entidad: lo devuelve el servicio como un record de `service/result` (`ConsolidatedBalance`, con el total y la lista de saldos por cuenta).

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| `GET /rest/accounts/balance` (`FINANCE_READ`) | Saldo consolidado y detalle por cuenta activa. | HU-01 |
| `GET /rest/public/currencies` (existente, público) | Listar monedas. | HU-02 |
| `GET /rest/public/currencies/{code}` (nuevo, público) | Consultar una moneda por código. | HU-02 |
| `POST /rest/currencies` (ADMIN) | Crear moneda. | HU-03 |
| `PUT /rest/currencies/{code}` (ADMIN) | Actualizar `name` y `symbol`. | HU-03 |
| `DELETE /rest/currencies/{code}` (ADMIN) | Eliminar moneda. | HU-03 |
| `GET /rest/public/academic-programs` (existente, público) | Listar programas. | HU-04 |
| `GET /rest/public/academic-programs/{id}` (nuevo, público) | Consultar un programa por id. | HU-04 |
| `POST /rest/academic-programs` (ADMIN) | Crear programa. | HU-05 |
| `PUT /rest/academic-programs/{id}` (ADMIN) | Renombrar programa. | HU-05 |
| `DELETE /rest/academic-programs/{id}` (ADMIN) | Eliminar programa. | HU-05 |

**Entregables que acompañan a las operaciones** (decisión de la persona): DTOs como records y mappers MapStruct (`entityToDto`, `dtoToEntity`); pruebas según `conventions.md`; y casos de Postman: el consolidado en `1 - Cuentas y categorías` y los catálogos en `7 - Perfil` (escritura con `tokenAdmin`, comprobación del `403` con `tokenUser`), con pasos rotulados `Preparar` y `Limpieza` y sin ids escritos a mano en URLs ni bodies.

## 7. Dependencias

- **Necesita de:** `accounts-categories` — cuentas financieras, su estado (`A`/`R`) y el servicio de saldos (`IBalanceService.getBalance`).
- **Necesita de:** `user-profile` — los servicios y el controlador público de catálogos (`ICurrencyService`, `IAcademicProgramService`, `PublicCatalogRestController`), `user_settings` como dependiente de ambos catálogos y la moneda por defecto `COP`.
- **Necesita de:** `rest-foundation` / `auth-jwt` — cadena `/rest/**` con `/rest/public/**` público y manejo de errores.
- **Ofrece a:** el frontend en React — el consolidado para el panel principal y la gestión de catálogos para el administrador.
- **Ofrece a:** `rest-docs` — tres rutas de lectura públicas y cuatro grupos de escritura ADMIN por anotar.

## 8. Fuera de alcance

- Conversión entre monedas: el consolidado es una suma simple de saldos, sin considerar la moneda de preferencia de la persona.
- Cambiar el código de una moneda (es llave natural e inmutable).
- Reasignar usuarios al eliminar un programa o una moneda en uso: se rechaza con `409`, no se reasigna.
- Borrado lógico de catálogos.
- Administración de usuarios, roles y permisos (se queda en el MVC).
- Anotaciones de Swagger (feature `rest-docs`).
- Cambios al modelo de datos.

## 9. Preguntas abiertas

Ninguna. Resueltas en la ronda 1 de §10.

## 10. Clarificaciones

### Ronda 1 — 2026-11-09

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿Qué trae el detalle del consolidado y en qué orden? | A) `AccountBalance` por id · B) record nuevo con nombre, por nombre · C) `AccountBalance` sin orden | A) Se reutiliza `AccountBalance` tal cual, ordenado por id de cuenta; el frontend cruza con `GET /rest/accounts` para el nombre. | HU-01, CA-01, §5 |
| C-02 | ¿Qué responde `GET /rest/public/currencies/{code}` con un código mal formado? | A) `404` · B) `400` | A) `404`: es una consulta; el `400` queda para el cuerpo del `POST`. | HU-02, CA-12, RN-07 |
| C-03 | ¿Qué pasa si el cuerpo del `PUT` de moneda trae `code`? | A) El request no tiene `code` y un extra se ignora · B) Se rechaza con `400` si difiere de la ruta | A) El `code` sale solo de la ruta; no hay contradicción posible. | HU-03, CA-38, RN-07 |
| C-04 | ¿Alfabeto del `code` de moneda? | A) Solo A–Z (ISO 4217) · B) Letras Unicode | A) Solo letras ASCII A–Z. | HU-03, CA-16, RN-05 |
| C-05 | ¿Se recortan los espacios de `name` y `symbol`? | A) Sí · B) No | A) Sí, antes de validar y de comparar unicidad. | HU-03, HU-05, CA-39, RN-14 |

**Cambios aplicados a la spec**

- Estado `Clarificada`; §9 sin preguntas abiertas.
- CA-01 (orden por id), CA-12 (`404` también para código mal formado), CA-16 (A–Z, solo espacios cuenta como vacío); nuevos CA-38 (`code` extra en el `PUT` se ignora) y CA-39 (recorte de espacios).
- RN-05 y RN-07 ampliadas; nueva RN-14 (recorte). §5 con el orden y el contenido del detalle.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- `conventions.md`: agregar las rutas del feature a la tabla de rutas base y la autorización de los catálogos (lectura pública, escritura `hasRole('ADMIN')`) a la tabla de Autorización.
