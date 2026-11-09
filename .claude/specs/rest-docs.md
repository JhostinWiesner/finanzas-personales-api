# Spec: Documentación Swagger de la API REST

| Campo | Valor |
|-------|-------|
| Slug | `rest-docs` |
| Módulo | Transversal (configuración base y controladores de A) |
| Responsable | A — Jhostin (los controladores de B y C los anotan ellos en sus features `review-*`) |
| Estado | Implementado |
| Última actualización | 2026-11-09 |
| Fuentes | `.claude/memory/prd.md` (alcance del Taller 4 y backlog); `.claude/memory/conventions.md` (§Swagger, §Errores, §Autorización, §Códigos de estado); `.claude/memory/architecture.md` (§Stack y §Cadenas de seguridad); `WebSecurityConfig`; controladores de `controller/rest`; indicaciones de la persona en la petición |

## 1. Contexto y objetivo

El Taller 4 asigna un 5 % a la «documentación con Swagger para todos los métodos de cada controlador REST». Hoy la API tiene 91 operaciones en 17 controladores y ninguna está documentada: springdoc no está en el proyecto y solo las specs y la colección de Postman describen el contrato. `conventions.md` y varios informes dejan la anotación «pendiente de `rest-docs`».

Este feature entrega **la base y los controladores de A**:

1. La documentación funcionando: dependencia, configuración, esquema de seguridad `bearerAuth` y acceso público a la interfaz y al descriptor.
2. La anotación de los ocho controladores de A (33 operaciones): `AuthRestController`, `PublicCatalogRestController`, `ProfileRestController`, `AccountTypeRestController`, `FinancialAccountRestController`, `CategoryRestController`, `CurrencyRestController` y `AcademicProgramRestController`.
3. La guía de anotación en `conventions.md` para que B y C anoten los suyos en sus features `review-*`.

Los otros nueve controladores (58 operaciones) los anotan Daniel y Juan José. Mientras tanto aparecen en la interfaz (springdoc los descubre) pero bajo grupos con el nombre automático de springdoc (por ejemplo `budget-rest-controller`), sin descripción ni resumen. La documentación no cambia el comportamiento de la API ni sus permisos.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| Cualquier persona (sin token) | ninguno | Abrir la interfaz de documentación y consultar el descriptor JSON. |
| USER / ADMIN | los de cada endpoint | Probar los endpoints desde la interfaz con su token; los permisos de cada endpoint no cambian. |

No se crean permisos ni roles nuevos.

## 3. Historias de usuario

### HU-01: Ver la documentación de la API sin iniciar sesión
Como persona del frontend (o el profesor) quiero abrir la documentación sin token para conocer los endpoints sin tener una cuenta.

**Criterios de aceptación**

- **CA-01** — Dada la aplicación en ejecución, cuando se llama a `GET /v3/api-docs` sin token, entonces responde `200` con el descriptor JSON.
- **CA-02** — Dada la aplicación en ejecución, cuando se abre `/swagger-ui.html` sin token, entonces la interfaz carga.
- **CA-03** — Dado el descriptor, cuando se revisan sus rutas, entonces contiene las rutas `/rest/**` de los ocho controladores anotados (33 operaciones) y ninguna ruta `/mvc/**`.
- **CA-04** — Dada la interfaz, cuando se despliega, entonces muestra cada uno de los ocho controladores anotados como un grupo con nombre y descripción en español.
- **CA-05** — Dada la dependencia agregada, cuando arranca la aplicación (`./mvnw spring-boot:run` y `./mvnw clean verify`), entonces arranca sin errores con la versión elegida. *(verificación de compatibilidad con Spring Boot 4.1)*

### HU-02: Autenticarme en la documentación y probar los endpoints
Como persona del frontend quiero iniciar sesión con mi token JWT en la interfaz para probar los endpoints protegidos.

**Criterios de aceptación**

- **CA-06** — Dado el descriptor, cuando se consulta, entonces declara el esquema de seguridad `bearerAuth` (HTTP bearer, formato JWT).
- **CA-07** — Dados los endpoints protegidos de los ocho controladores, cuando se ven en la interfaz, entonces exigen `bearerAuth`; dados los públicos (todo lo que cuelga de `/rest/public/**`: login, registro y catálogos), entonces no lo exigen.
- **CA-08** — Dada una autorización con token hecha en la interfaz, cuando se recarga la página, entonces la autorización se conserva.
- **CA-09** — Dado un token de USER, cuando se prueba desde la interfaz un endpoint de ADMIN (por ejemplo `POST /rest/currencies`), entonces responde `403`, igual que fuera de la documentación.

### HU-03: Entender cada operación y sus respuestas
Como persona del frontend quiero que cada operación diga qué hace y qué respuestas puede dar para manejar todos los casos sin leer el código.

**Criterios de aceptación**

- **CA-10** — Dado cualquier método de los ocho controladores, cuando se despliega, entonces tiene un resumen en español.
- **CA-11** — Dado cualquier método de los ocho controladores, cuando se despliega, entonces lista una respuesta por cada código que puede devolver: el de éxito y los de error que correspondan a su permiso, validación, recurso y conflictos (`400`, `401`, `403`, `404`, `409`).
- **CA-12** — Dada una respuesta de error con cuerpo, cuando se despliega, entonces su esquema es `ProblemDetail`; dada la respuesta `401`, entonces se indica que no trae cuerpo.
- **CA-13** — Dado cada método, cuando se compara su lista de códigos documentados con la que su spec y su controlador realmente devuelven, entonces coinciden (no se documentan códigos que no existen ni se omiten los que sí).

### HU-04: Que la seguridad y el MVC sigan igual
Como equipo quiero que abrir la documentación no cambie el comportamiento de la aplicación.

**Criterios de aceptación**

- **CA-14** — Dado el MVC, cuando se usa el login de `/mvc/auth/login` con credenciales válidas, entonces sigue funcionando como hoy.
- **CA-15** — Dadas las cadenas de seguridad de `/rest/**` y de `/mvc/**`, entonces no cambian: un endpoint protegido de la API sin token sigue respondiendo `401` y `/mvc/admin/**` sigue exigiendo ADMIN.
- **CA-16** — Dadas las rutas que no son `/rest/**`, `/mvc/**` ni la documentación, cuando se llaman sin sesión, entonces responden como hoy (la cadena genérica las deniega salvo estáticos, `/`, `/error` y la consola H2).
- **CA-17** — Dado `./mvnw clean verify`, cuando termina, entonces todas las pruebas previas siguen en verde y la colección de Postman completa pasa sin cambios ni fallos (mismos códigos y cuerpos).

### HU-05: Una guía de anotación para quienes anotan después
Como Daniel y Juan José quiero una convención clara y un ejemplo para anotar mis controladores en mis features `review-*` de la misma forma.

**Criterios de aceptación**

- **CA-18** — Dada la sección «Swagger» de `conventions.md`, cuando se lee, entonces ya no dice «diferido», conserva las reglas de anotación (etiqueta por controlador, requisito de seguridad en los protegidos, resumen por método, una respuesta por código) e incluye un ejemplo.
- **CA-19** — Dada la misma sección, cuando se lee, entonces explica que los parámetros de paginación (`Pageable`) se anotan con `@ParameterObject`, porque Daniel lo necesita para el listado de movimientos (RF15).
- **CA-20** — Dado el ejemplo de `conventions.md`, entonces es el mismo patrón que se aplicó en los ocho controladores de A.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | La dependencia es springdoc 3.2.0 (la línea compatible con Spring Boot 4.1). Si no arranca, se prueba 3.1.1. La 3.0.x es para Boot 4.0. | Decisión de la persona; `architecture.md` §Stack |
| RN-02 | Solo se documentan los controladores de `com.icesi.controller.rest` y las rutas `/rest/**`; el MVC no aparece. | Decisión de la persona; `prd.md` (el MVC no se expone por la API) |
| RN-03 | La interfaz está en `/swagger-ui.html` y el descriptor en `/v3/api-docs` (con el prefijo de contexto `/finanzas-personales`). | `conventions.md` §Swagger; decisión de la persona |
| RN-04 | La documentación (interfaz, recursos y descriptor) es pública en la cadena genérica, sin distinguir perfil. No se tocan las cadenas de `/rest/**` ni de `/mvc/**`. | Decisión de la persona; `architecture.md` §Cadenas de seguridad |
| RN-05 | La autenticación documentada es el esquema `bearerAuth` (JWT en `Authorization: Bearer`); lo que cuelga de `/rest/public/**` se documenta como público. | `architecture.md` §Cadena de la API |
| RN-06 | La autorización de la interfaz se conserva al recargar. | Decisión de la persona |
| RN-07 | Cada operación documenta un código de éxito y cada código de error posible, según la tabla de errores y la matriz de autorización; los errores con cuerpo usan `ProblemDetail`. | `conventions.md` §Errores y §Autorización |
| RN-08 | La documentación está en español con tildes; rutas, campos y códigos se dejan como están. | `conventions.md` §Idioma |
| RN-09 | La documentación es solo metadato: no cambia rutas, permisos, códigos HTTP ni cuerpos. No se crean permisos nuevos. | `conventions.md` §Autorización |
| RN-10 | Los controladores de B y C los anota cada responsable en sus features `review-*` (`review-transactions-budgets`: `TransactionRestController`, `RecurringTransactionRestController`, `BudgetRestController` y `ReportRestController`; `review-debts-savings`: los cinco de deudas y planes); este feature no los toca. | Decisión de la persona (C-01, C-03) |
| RN-11 | `conventions.md` se actualiza en este feature, porque deja de ser «diferido». | Decisión de la persona |

## 5. Datos calculados

Ninguno.

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| Ver la interfaz (`/finanzas-personales/swagger-ui.html`) | Explorar y probar la API | HU-01, HU-02 |
| Obtener el descriptor JSON (`/finanzas-personales/v3/api-docs`) | Consumo por herramientas y por las pruebas de integración | HU-01, HU-02 |

No se agregan ni cambian endpoints de negocio.

Controladores anotados en este feature (todos de A):

| Controlador | Operaciones | Protegido |
|-------------|-------------|-----------|
| `AuthRestController` | 2 | público (`/rest/public/auth/**`) |
| `PublicCatalogRestController` | 4 | público (`/rest/public/**`) |
| `ProfileRestController` | 4 | sí |
| `AccountTypeRestController` | 5 | sí |
| `FinancialAccountRestController` | 7 | sí |
| `CategoryRestController` | 5 | sí |
| `CurrencyRestController` | 3 | sí (ADMIN) |
| `AcademicProgramRestController` | 3 | sí (ADMIN) |
| **Total** | **33** | |

## 7. Dependencias

- **Necesita de:** `rest-foundation`, `auth-jwt`, `user-profile`, `accounts-categories` y `review-accounts` (los controladores que se anotan) y la cadena genérica de seguridad (`@Order(3)`).
- **Ofrece a:** `review-transactions-budgets` (B) y `review-debts-savings` (C): la base, la convención y el ejemplo para anotar sus controladores. Ambos features incluyen esa anotación en el backlog (C-03).
- **Estado intermedio (aceptado, C-02):** hasta que B y C anoten los suyos, sus nueve controladores (58 operaciones) aparecen en la interfaz bajo grupos con el nombre automático de springdoc (por ejemplo `budget-rest-controller`), sin resumen y sin requisito de seguridad, y la interfaz no envía el token en sus endpoints protegidos.

## 8. Fuera de alcance

- Anotar los controladores de B y C (`Transaction`, `RecurringTransaction`, `Budget`, `Report`, `Debt`, `DebtPayment`, `SavingsPlan`, `PlanParticipant`, `PlanContribution`).
- Descripciones por campo, ejemplos o valores permitidos en los DTOs (la petición pide anotar controladores, no esquemas).
- Documentar el MVC o la consola H2.
- Cambiar rutas, permisos, códigos HTTP, DTOs o reglas de negocio, o tocar las cadenas `@Order(1)` y `@Order(2)`.
- Generar clientes a partir del descriptor, versionar la API o exportar el descriptor al repositorio.
- Cambiar la colección de Postman.

## 9. Preguntas abiertas

Ninguna. Resueltas en la ronda 1 de §10.

## 10. Clarificaciones

### Ronda 1 — 2026-11-09

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿Quién anota `ReportRestController` (4 operaciones), que no aparece en ninguna fila `review-*`? | A) Se suma a `review-transactions-budgets` · B) Tarea suelta de Daniel · C) Lo anota A en `rest-docs` | A) Se suma a `review-transactions-budgets`; Daniel lo anota con sus otros controladores. `rest-docs` se queda en 33 operaciones. | RN-10, §6, §7, §8 |
| C-02 | Sin el requisito de seguridad, la interfaz no envía el token en los endpoints de B y C. ¿Cómo se maneja? | A) Se acepta y se avisa a B y C · B) Requisito `bearerAuth` global | A) Se acepta: el requisito se anota solo en los controladores protegidos, como pidió la persona. La guía de `conventions.md` lo recuerda a quien anote. | HU-02, CA-07, CA-18, §7 |
| C-03 | ¿Se agrega la anotación con Swagger a las filas `review-transactions-budgets` y `review-debts-savings`? | A) Sí, en el backlog y en sus specs · B) Solo en el backlog · C) No | A) Sí. Se actualizaron las dos filas del backlog; las specs de esos features aún no existen, así que cada responsable debe incluirlo al redactarlas. | RN-10, §7, §8 |

**Cambios aplicados a la spec**

- Estado `Clarificada`; §9 sin preguntas abiertas.
- RN-10 con la lista de controladores que anota cada responsable; §7 con el estado intermedio aceptado y el compromiso en el backlog de B y C.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- Ninguno. Ya se actualizó `prd.md` (confirmado por la persona): las filas `review-transactions-budgets` y `review-debts-savings` incluyen la anotación de sus controladores, y la fila `rest-docs` refleja el alcance acordado (springdoc 3.2.0, los ocho controladores de A y la guía de `conventions.md`).
- Recordatorio para los responsables de B y C: al redactar las specs de sus `review-*`, incluir la anotación con Swagger y el requisito `bearerAuth` en sus controladores protegidos.
