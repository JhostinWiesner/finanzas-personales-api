# Spec: Edición personal (registro abierto, moneda base y datos de demo)

| Campo | Valor |
|-------|-------|
| Slug | `personal-edition` |
| Módulo | M1 (cuentas de acceso, perfil, catálogos), bloqueo en M2–M7, invitaciones de M6 y datos semilla |
| Responsable | Jhostin |
| Estado | Implementado |
| Última actualización | 2026-12-05 |
| Fuentes | `.claude/memory/prd.md`, `.claude/memory/architecture.md`, `.claude/memory/conventions.md`, specs `user-profile`, `review-accounts`, `auth-jwt`, `mvc-admin-accounts`; decisiones de Jhostin en la conversación del 2026-12-05 |

## 1. Contexto y objetivo

El proyecto deja de ser una entrega del curso y pasa a ser un proyecto personal de portafolio. Sobran tres cosas que solo existían por requisitos académicos: el registro limitado a correos de Icesi, el catálogo de programas académicos y el catálogo administrable de monedas. Además, quien visite el portafolio no va a crear datos: la app debe abrir con datos recientes.

Este feature:

1. Abre el registro a cualquier correo válido.
2. Elimina los programas académicos.
3. Reemplaza el catálogo de monedas por los códigos ISO 4217 del JDK y fija una **moneda base** por usuario, elegida una sola vez.
4. Reescribe `data.sql` con fechas relativas a hoy y correos neutros.
5. Quita los textos visibles de la universidad.

El frontend consume estos cambios en un feature propio (registro, elección de moneda pendiente, perfil, menú de administración y formato de montos con la moneda del usuario).

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| Visitante | — | Registrarse con cualquier correo válido eligiendo su moneda base; consultar la lista de monedas. |
| Cuenta con finanzas y con moneda | los de hoy; `isAuthenticated()` en `/rest/me` | Usar sus finanzas como hoy; ver su perfil con su moneda base; editar nombre, foto y contraseña. No puede cambiar la moneda. |
| Cuenta con finanzas y sin moneda | los de hoy | Ver y editar su perfil y elegir la moneda una sola vez. Las funciones financieras responden `409` hasta que la elija. |
| ADMIN | `ROLE_ADMIN` | Ya no administra monedas ni programas (los catálogos desaparecen). Sigue administrando tipos de cuenta y categorías globales. |

«Cuenta con finanzas» es la que tiene el rol `USER` o alguno de los permisos `FINANCE_READ`, `FINANCE_WRITE` o `SAVINGS_MANAGE`, venga del rol que venga. Queda sin moneda cuando recibe ese rol o permiso y nunca tuvo preferencias (por ejemplo, un ADMIN al que se le asigna `USER`, o un rol creado en el MVC, desde el MVC).

## 3. Historias de usuario

### HU-01: Registrarse con cualquier correo
Como visitante quiero registrarme con mi correo personal para usar la app sin pertenecer a Icesi.

**Criterios de aceptación**

- **CA-01** — Dado un correo con formato válido de cualquier dominio (por ejemplo `ana@gmail.com`), cuando se registra por `POST /rest/public/auth/register` con una moneda válida, entonces recibe `201` y la cuenta queda activa con rol `USER`.
- **CA-02** — Dado un correo sin formato válido (`ana@`, `ana.gmail.com`), cuando se registra, entonces recibe `400` con el error en el campo `email`. *(error)*
- **CA-03** — Dado un correo ya registrado (sin distinguir mayúsculas), cuando se registra, entonces recibe `409`, igual que hoy. *(error)*
- **CA-04** — Dado el registro del MVC (`/mvc/auth/register`) y la creación de cuentas del administrador (`/mvc/admin/users/new`), cuando se usa un correo de cualquier dominio, entonces se acepta con las mismas reglas de formato.

### HU-02: Elegir mi moneda base al registrarme
Como visitante quiero elegir en qué moneda llevo mis finanzas para ver todos los montos en ella.

**Criterios de aceptación**

- **CA-05** — Dado `GET /rest/public/currencies`, cuando se consulta sin token, entonces recibe `200` con la lista de monedas vigentes (RN-03) como `{ code, name, symbol }`, con el nombre en español y ordenada por nombre. La lista incluye `COP`, `USD` y `EUR` y no incluye `DEM` ni códigos que empiecen por `X`. No sale de ninguna tabla.
- **CA-06** — Dado un registro con un `currencyCode` de la lista (`USD`), cuando se crea la cuenta, entonces sus preferencias guardan esa moneda.
- **CA-07** — Dado un registro sin `currencyCode` o con él vacío, cuando se envía, entonces recibe `400` con el error en `currencyCode` y no se crea la cuenta. *(error)*
- **CA-08** — Dado un `currencyCode` que no está en la lista (`XYZ`, `DEM`, `co`), cuando se registra, entonces recibe `400` con el error en `currencyCode`. El código se acepta sin distinguir mayúsculas y se guarda en mayúsculas, como hoy. *(error)*
- **CA-09** — Dado un USER autenticado con moneda, cuando consulta `GET /rest/me`, entonces la respuesta trae `currencyCode`, `currencyName` y `currencySymbol` calculados desde el código. Sin moneda, los tres llegan en `null`.
- **CA-10** — Dada una cuenta con preferencias, cuando inicia sesión, entonces el JWT trae el claim `currency` con su código. Una cuenta sin preferencias no trae el claim.
- **CA-11** — Dada una cuenta que ya tiene moneda, cuando llama `PUT /rest/me/settings` (con la misma moneda o con otra), entonces recibe `409` y la moneda no cambia. *(error)*
- **CA-23** — Dado el registro del MVC y la creación de una cuenta `USER` por el administrador, cuando se envía sin moneda, entonces el formulario muestra el error y no crea la cuenta. El selector ofrece la misma lista de CA-05. *(error)*

### HU-05: Elegir la moneda que quedó pendiente
Como persona que recibió acceso a las finanzas sin tener moneda quiero elegirla para empezar a usarlas.

**Criterios de aceptación**

- **CA-24** — Dada una cuenta con finanzas y sin moneda, cuando llama `PUT /rest/me/settings` con un `currencyCode` de la lista, entonces recibe `200` con el perfil y la moneda queda fijada.
- **CA-25** — Dada una cuenta con finanzas y sin moneda, cuando llama `PUT /rest/me/settings` sin `currencyCode` o con uno que no está en la lista, entonces recibe `400` con el error en `currencyCode`. *(error)*
- **CA-26** — Dada una cuenta sin rol `USER`, sin permisos financieros y sin preferencias, cuando llama `PUT /rest/me/settings`, entonces recibe `400`, como hoy. *(error)*
- **CA-27** — Dada una cuenta sin moneda y con el permiso que exige la operación, cuando llama una operación de `/rest/accounts/**` (incluido el saldo), `/rest/transactions/**`, `/rest/recurring-transactions/**`, `/rest/budgets/**`, `/rest/debts/**`, `/rest/savings-plans/**` o `/rest/reports/**`, entonces recibe `409` con un mensaje que pide elegir la moneda, y no se lee ni se modifica ningún dato. *(error)*
- **CA-28** — Dada una cuenta sin moneda, cuando usa `/rest/me/**`, `/rest/categories/**`, `/rest/account-types/**` o `/rest/public/**`, entonces responden como hoy.
- **CA-29** — Dada una cuenta que acaba de elegir su moneda, cuando repite con el mismo token una operación de CA-27, entonces responde como para cualquier cuenta con moneda.
- **CA-30** — Dada una cuenta con preferencias, cuando el administrador le quita el rol `USER` y se lo vuelve a asignar, entonces conserva la misma moneda.
- **CA-31** — Dada una cuenta sin preferencias, cuando el administrador le asigna el rol `USER`, entonces la asignación funciona y la cuenta queda sin moneda.
- **CA-36** — Dada una cuenta sin rol `USER` y sin moneda a la que se le asigna un rol propio con permisos financieros, cuando usa una operación de CA-27, entonces recibe `409`; y cuando elige su moneda con `PUT /rest/me/settings`, recibe `200` y la operación responde. *(error y salida)*

### HU-06: Compartir planes solo en la misma moneda
Como dueño de un plan compartido quiero que quienes participan lleven sus finanzas en mi misma moneda para que las sumas del plan sean correctas.

**Criterios de aceptación**

- **CA-32** — Dado el dueño de un plan compartido, cuando invita a una persona con su misma moneda, entonces la invitación funciona como hoy.
- **CA-33** — Dado el dueño de un plan compartido, cuando invita a una persona con otra moneda base, entonces recibe `409` con un mensaje que lo explica y no se crea ni se reactiva la participación. *(error)*
- **CA-34** — Dado el dueño de un plan compartido, cuando invita a una persona sin moneda, entonces recibe `409` y no se crea la participación. *(error)*

### HU-03: Sin programas académicos ni catálogo de monedas
Como persona usuaria no quiero que la app me pida un programa académico, porque no aplica fuera de la universidad.

**Criterios de aceptación**

- **CA-12** — Dado el registro (API y MVC), cuando se envía, entonces no existe el campo `academicProgramId`; si llega, se ignora.
- **CA-13** — Dado `GET /rest/me`, cuando se consulta, entonces la respuesta ya no trae `academicProgramId` ni `academicProgramName`. `PUT /rest/me/settings` solo recibe `currencyCode`.
- **CA-14** — Dadas las rutas `/rest/public/academic-programs[/{id}]` y `/rest/academic-programs/**`, cuando se llaman, entonces ya no existen (respuesta por defecto de Spring; en el prefijo protegido, sin token sigue siendo `401`).
- **CA-15** — Dadas las rutas `/rest/public/currencies/{code}` y `/rest/currencies/**`, cuando se llaman, entonces ya no existen (misma respuesta que en CA-14).
- **CA-35** — Dadas las pantallas del MVC, los mensajes de la API, Swagger y los datos semilla, cuando se revisan, entonces ningún texto visible menciona Icesi ni la vida académica.

### HU-04: Abrir la app y encontrar datos recientes
Como visitante del portafolio quiero iniciar sesión con una cuenta de demo y ver la app llena, para entender qué hace sin crear datos.

**Criterios de aceptación**

- **CA-16** — Dado el perfil `dev` recién iniciado en cualquier fecha (incluido el día 1 de un mes), cuando la cuenta de demo principal consulta `GET /rest/reports/monthly-summary`, entonces ingresos, gastos y balance del mes en curso son distintos de cero.
- **CA-17** — Dado el mismo arranque, cuando consulta la ejecución de presupuestos del mes en curso, entonces hay al menos un presupuesto en estado `OK`, uno `NEAR` y uno `EXCEEDED`.
- **CA-18** — Dado el mismo arranque, cuando consulta ingresos contra gastos y evolución del ahorro del año en curso y del anterior (`?year=`), entonces el mes en curso y los 11 anteriores tienen ingresos y gastos, y hay aportes a planes en varios de ellos.
- **CA-19** — Dado el mismo arranque, cuando consulta deudas y recurrentes, entonces hay una deuda pendiente vencida, una pendiente que vence entre hoy y hoy + 30 días, un recurrente activo atrasado (`next_date` anterior a hoy) y uno activo con `next_date` entre hoy y hoy + 7 días.
- **CA-20** — Dado el mismo arranque, cuando la segunda cuenta de demo consulta sus invitaciones, entonces tiene una pendiente.
- **CA-21** — Dadas las cuentas semilla, cuando se listan, entonces son `admin@example.com` (ADMIN), `laura.perez@example.com` y `mateo.rios@example.com` (USER, con moneda), `sin.permisos@example.com` y `camilo.inactivo@example.com` (inactiva), todas con la contraseña `password123`.
- **CA-22** — Dado `./mvnw clean verify`, cuando se ejecuta, entonces todas las pruebas pasan; y la colección de Postman corre completa con Newman sobre una base recién iniciada.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | El correo de registro solo se valida por formato (`@Email` y longitud), sin restricción de dominio. Reemplaza RF9 y la decisión de dominios del curso. | Decisión de Jhostin, 2026-12-05 |
| RN-02 | La moneda base se guarda como texto (3 letras mayúsculas) en `user_settings.currency_code`. No hay tabla `currencies`. | Decisión de Jhostin, 2026-12-05 |
| RN-03 | Una moneda es válida si el JDK (`java.util.Currency`) la asigna hoy a algún país ISO y su código no empieza por `X`. La lista se calcula, con nombre y símbolo en `es-CO`; es la misma para listar y validar. | C-03 |
| RN-04 | No se convierten montos entre monedas: todos los montos de un usuario están en su moneda base. La conversión queda fuera de alcance (ver §8). | Decisión de Jhostin, 2026-12-05 |
| RN-05 | Se eliminan la entidad, la tabla, el repositorio, el servicio, el mapper, los DTOs y los controladores de programas académicos, y la relación desde `UserSettings`. Igual con el catálogo de monedas y su CRUD. | Decisión de Jhostin, 2026-12-05; C-10 |
| RN-06 | El seed calcula sus fechas a partir de `CURRENT_DATE`, nunca con fechas fijas; cubre el mes en curso y los 11 anteriores; y respeta las reglas de negocio vigentes (sin movimientos futuros, presupuestos solo de gasto, abonos ≤ saldo, aportes desde cuentas activas, planes compartidos entre cuentas de la misma moneda, etc.). | Decisión de Jhostin, 2026-12-05; C-02, C-04 |
| RN-07 | Los correos semilla usan el dominio reservado `example.com` (RFC 2606). | C-07 |
| RN-08 | La moneda base se elige una sola vez (al registrarse, o con `PUT /rest/me/settings` si quedó pendiente) y no se puede cambiar. | C-01, C-05 |
| RN-09 | El registro (API y MVC) y la creación de cuentas `USER` desde el MVC exigen la moneda; no hay valor por defecto. | C-06 |
| RN-10 | Quitar el rol `USER` no borra las preferencias; asignarlo no crea preferencias. | C-05 |
| RN-11 | Ninguna cuenta sin moneda puede usar las funciones financieras (CA-27): `409`, tenga el rol que tenga. Los controles de autenticación y permisos (`401`, `403`) se aplican primero. Puede elegir moneda la cuenta con finanzas (rol `USER` o alguno de `FINANCE_READ`, `FINANCE_WRITE`, `SAVINGS_MANAGE`) que no la tenga. | C-09, C-13 |
| RN-12 | Solo se puede invitar a un plan compartido a quien tenga la misma moneda base que el dueño. La comprobación de compatibilidad vive en un único punto, para que la futura conversión de monedas pueda reemplazarla. | C-02 |
| RN-13 | Se quitan los textos visibles de la universidad. El paquete `com.icesi` y los documentos históricos de `.claude/` se conservan. | C-11 |

## 5. Datos calculados

| Dato | Definición | Dónde se usa |
|------|------------|--------------|
| Lista de monedas vigentes | Monedas que el JDK asigna a los países ISO, sin códigos `X` | HU-02, HU-05 |
| Nombre y símbolo de la moneda | `Currency.getDisplayName(es-CO)` y `Currency.getSymbol(es-CO)` a partir del código | HU-02 (lista pública y perfil) |
| Moneda pendiente | Cuenta con finanzas (rol `USER` o permiso financiero) sin preferencias | HU-05, HU-06 |
| Fechas del seed | `CURRENT_DATE` desplazada en días o meses | HU-04 |

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| Registrarse (`POST /rest/public/auth/register`, cambiado) | Correo de cualquier dominio, sin programa, moneda obligatoria | HU-01, HU-02, HU-03 |
| Listar monedas (`GET /rest/public/currencies`, cambiado) | Lista vigente generada en memoria | HU-02 |
| Consultar perfil (`GET /rest/me`, cambiado) | Sin programa; moneda calculada o `null` | HU-02, HU-03 |
| Elegir moneda (`PUT /rest/me/settings`, cambiado) | Fija la moneda pendiente una sola vez; `409` si ya existe | HU-02, HU-05 |
| Login (`POST /rest/public/auth/login`, cambiado) | El JWT agrega el claim `currency` | HU-02 |
| Funciones financieras (cambiadas) | `409` a una cuenta sin moneda | HU-05 |
| Invitar a un plan (`POST /rest/savings-plans/{planId}/participants`, cambiado) | `409` si la otra persona no tiene la moneda del dueño | HU-06 |
| Consultar una moneda y escribir catálogos; programas académicos | Se eliminan | HU-03 |

## 7. Dependencias

- **Necesita de:** nada pendiente; modifica código de `user-profile`, `review-accounts`, `auth-jwt`, `mvc-admin-accounts` y `savings-plans`.
- **Ofrece a:** el frontend (feature `personal-edition` del repo web): lista de monedas, claim `currency` en el JWT, perfil sin programa, `409` por moneda pendiente. Tras elegir la moneda no se emite un token nuevo: el frontend la toma del perfil, y el claim aparece en el siguiente inicio de sesión.
- **Afecta:** pruebas de servicios, controladores y repositorios que usan programas, monedas, dominios de correo o fechas fijas del seed; la colección de Postman (correos, ids semilla, fechas y carpetas de catálogos); `README.md` (cuentas de demo y recreación de la base).

## 8. Fuera de alcance

- **Conversión de monedas** con tasas de cambio (feature futura `currency-conversion`), incluidos los planes compartidos entre monedas distintas. Requeriría guardar en cada movimiento monto original, moneda original y tasa, y consultar una API de tasas. Este feature deja la moneda base y el punto único de compatibilidad (RN-12).
- Cuentas financieras en monedas distintas a la base.
- Decimales según la moneda: los montos siguen con escala 2, aunque la moneda use 0 o 3.
- Migración de datos en PostgreSQL: todavía no existe una base; el esquema se crea desde cero.
- Renombrar el paquete `com.icesi`.
- Cambios al resto de reglas de los módulos financieros.

## 9. Preguntas abiertas

Ninguna.

## 10. Clarificaciones

### Ronda 1 — 2026-12-05

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿La moneda base se puede cambiar después del registro? | A) Fija · B) Solo sin datos · C) Siempre, como formato | Fija: sin conversión, cambiarla cambiaría el significado de los montos. | HU-02, CA-11, RN-08 |
| C-02 | ¿Qué pasa en un plan compartido entre monedas distintas? | A) Solo misma moneda · B) Mezclar sin convertir | Por ahora solo la misma moneda, dejando una puerta abierta a la conversión. | HU-06, CA-32 a CA-34, RN-12, §8 |
| C-03 | ¿Qué monedas se listan y aceptan? | A) Vigentes por país · B) Lista curada · C) Las 212 sin `X` | Vigentes por país: excluye las retiradas sin mantener una lista. | CA-05, CA-08, RN-03 |
| C-04 | ¿Cuánta historia genera el seed, si los reportes anuales son por año calendario? | A) 12 meses móviles · B) 6 meses · C) Solo dentro del año | 12 meses móviles. | CA-18, RN-06 |

### Ronda 2 — 2026-12-05

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-05 | ¿Qué pasa con la moneda al asignar o quitar el rol `USER`? | A) COP y conservar · B) La elige el admin · C) La elige el usuario | Sin preferencias, el usuario las elige después (una vez); quitar el rol no las borra. | HU-05, CA-24 a CA-26, CA-30, CA-31, RN-08, RN-10 |
| C-06 | ¿El registro exige la moneda? | A) Obligatoria · B) `COP` por defecto | Obligatoria, porque no se puede cambiar después. | CA-07, CA-23, RN-09 |
| C-07 | ¿Qué correos usan las cuentas semilla? | A) Nombres actuales en `example.com` · B) Correos demo por rol | Nombres actuales en `example.com`. | CA-21, RN-07 |
| C-08 | ¿Qué se hace con una base `prod`? | A) Script SQL · B) Recrear | No existe base en PostgreSQL; se puede recrear, sin script. | §8 |

### Ronda 3 — 2026-12-05

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-09 | ¿Qué puede hacer un USER que aún no elige moneda? | A) Todo salvo compartir · B) Bloquear finanzas | Bloquear las finanzas con `409`. | HU-05, CA-27 a CA-29, CA-34, RN-11 |
| C-10 | ¿Se conserva `GET /rest/public/currencies/{code}`? | A) Conservarlo · B) Eliminarlo | Se elimina: el catálogo de monedas ya no tiene CRUD. | CA-15, RN-05 |
| C-11 | ¿Hasta dónde se quita la marca Icesi? | A) Texto visible · B) Solo lo funcional · C) También el paquete | Texto visible; el paquete se queda. | CA-35, RN-13 |
| C-12 | ¿Cómo se mide «vence esta semana»? | A) Próximos 7 días · B) Semana calendario | Entre hoy y hoy + 7 días. | CA-19 |

### Ronda 4 — 2026-12-05

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-13 | ¿Qué pasa con un rol creado en el MVC que da permisos financieros sin ser `USER`? | A) Bloqueo y elección solo para `USER` · B) Decidir por permisos | Por permisos: se bloquea a toda cuenta sin moneda y puede elegirla quien tenga `USER` o un permiso financiero. | HU-05, CA-24 a CA-29, CA-36, RN-11 |

**Cambios aplicados a la spec**

- Ronda 4: actores, HU-05, CA-24 a CA-29 y RN-11 pasan de «USER sin moneda» a «cuenta con finanzas sin moneda»; CA-36 agregado.
- HU-05 (moneda pendiente) y HU-06 (planes en la misma moneda) agregadas, con CA-24 a CA-34.
- CA-07, CA-08, CA-11, CA-15, CA-18, CA-19 y CA-21 reescritos; CA-23 y CA-35 agregados.
- RN-03, RN-05, RN-06 y RN-07 ajustadas; RN-08 a RN-13 agregadas.
- Actores, datos calculados, operaciones, dependencias y fuera de alcance actualizados.

**Cambios fuera de la spec:** `prd.md`, `conventions.md`, `docs/modelo_datos.md` y `AGENTS.md`, actualizados el 2026-12-05 con confirmación de Jhostin.
