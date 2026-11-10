# Spec: Revisión de movimientos y presupuestos

| Campo | Valor |
|-------|-------|
| Slug | `review-transactions-budgets` |
| Módulo | M3, M4 |
| Responsable | B — Daniel |
| Estado | Implementado |
| Última actualización | 2026-11-09 |
| Fuentes | Revisión contra el enunciado del equipo (2026-11-09), con los puntos RF15, RF17 y RF19; `.claude/memory/prd.md` (backlog y decisiones del equipo); `.claude/memory/conventions.md` §Verbos y códigos de éxito (paginación) y §Códigos de estado del dominio; `docs/modelo_datos.md` §M3 y §M4; specs `transactions` y `budgets`; entidades `Transaction` y `RecurringTransaction`; spec `rest-docs` (RN-10, C-01 y C-03) y la sección «Swagger» de `conventions.md` |

## 1. Contexto y objetivo

La revisión contra el enunciado encontró cuatro diferencias en los módulos de movimientos y presupuestos, que ya están implementados. El listado de movimientos debe ser paginado, filtrable y ordenable (RF15). El listado de recurrentes debe poder mostrar solo los de un estado, por ejemplo los vigentes (RF17). La ejecución de un presupuesto debe avisar si el tope está por superarse o ya se superó, y en cuánto (RF19). Y "hoy", al validar la fecha de un movimiento, debe calcularse en la zona horaria del negocio (America/Bogota), como ya lo hacen presupuestos y reportes.

Este feature también deja documentados con Swagger los endpoints de movimientos, recurrentes, presupuestos y reportes, que la spec `rest-docs` (RN-10) asignó a esta feature.

Este feature no crea recursos nuevos: cambia el comportamiento de operaciones que ya existen y deja intacto todo lo demás de las specs `transactions` y `budgets`.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| USER | `FINANCE_READ` | Listar sus movimientos por páginas con filtros y orden, listar sus recurrentes por estado y consultar la ejecución de sus presupuestos con su nivel de alerta. |
| USER | `FINANCE_WRITE` | Crear y actualizar movimientos y confirmar recurrentes, con la fecha validada en la zona del negocio. |
| ADMIN | — | Nada nuevo. Los permisos son los mismos de `transactions` y `budgets`. |
| Cualquier persona, sin token | — | Consultar la documentación (`/swagger-ui.html` y `/v3/api-docs`), que ya es pública por `rest-docs`. |

## 3. Historias de usuario

Todas las rutas van bajo `/rest`.

### HU-01: Consultar mis movimientos por páginas
Como USER quiero listar mis movimientos por páginas, filtrarlos y ordenarlos para encontrar rápido un ingreso o un gasto aunque tenga muchos registrados.

**Criterios de aceptación**

- **CA-01** — Dado un usuario con `FINANCE_READ` y movimientos en sus cuentas, cuando lista los movimientos indicando página y tamaño, entonces recibe `200` con una página que contiene solo movimientos suyos, con la forma `{ "content": [...], "page": { "size", "number", "totalElements", "totalPages" } }`.
- **CA-02** — Dado un usuario con más movimientos que el tamaño de página, cuando pide la página siguiente, entonces recibe los movimientos que siguen, sin repetir los de la página anterior, y `totalElements` y `totalPages` reflejan el total de los que cumplen los filtros.
- **CA-03** — Dado que no indica página, tamaño ni orden, cuando lista los movimientos, entonces recibe la primera página (`number` = 0) con 20 movimientos como máximo, ordenada por fecha de la más reciente a la más antigua.
- **CA-30** — Dado un tamaño mayor que 100, cuando lista, entonces recibe `200` con páginas de 100 (`page.size` = 100). Dado un tamaño menor que 1, se usa 20; dado una página negativa, se usa la 0. No hay error.
- **CA-04** — Dado movimientos en varias fechas, cuando lista con un rango de fechas (`from`, `to`), entonces recibe solo los que tienen la fecha dentro del rango, con ambos extremos incluidos. Cualquiera de los dos extremos puede omitirse.
- **CA-05** — Dado movimientos de ingreso y de gasto, cuando lista con tipo `I` o `G`, entonces recibe solo los movimientos cuya categoría es de ese tipo.
- **CA-06** — Dado movimientos de varias categorías, cuando lista con una categoría, entonces recibe solo los de esa categoría.
- **CA-07** — Dado movimientos en varias cuentas, cuando lista con una cuenta, entonces recibe solo los de esa cuenta.
- **CA-08** — Dado varios filtros a la vez (fechas, tipo, categoría y cuenta), cuando lista, entonces recibe solo los movimientos que cumplen todos.
- **CA-09** — Dado que ordena por fecha o por monto, ascendente o descendente, cuando lista, entonces la página viene en ese orden.
- **CA-10** — Dado que pide ordenar por un campo distinto de fecha o monto, cuando lista, entonces recibe `400`. *(validación)*
- **CA-11** — Dado un tipo distinto de `I` o `G`, cuando lista, entonces recibe `400`. *(validación)*
- **CA-12** — Dado un rango con `from` posterior a `to`, cuando lista, entonces recibe `400`. Si `from` y `to` son el mismo día, se acepta. *(validación)*
- **CA-13** — Dado una cuenta o una categoría de otro usuario en el filtro, cuando lista, entonces no recibe ningún movimiento ajeno: la página viene vacía, como pasa hoy con el filtro de cuenta. *(recurso de otro usuario)*
- **CA-14** — Dado una página posterior a la última, cuando lista, entonces recibe `200` con `content` vacío y los totales correctos.
- **CA-15** — Dado una petición sin token válido, cuando lista, entonces recibe `401`; dado un usuario sin `FINANCE_READ`, recibe `403`. *(sin autenticación / sin permiso)*

### HU-02: Ver solo los recurrentes de un estado
Como USER quiero filtrar mis movimientos recurrentes por estado para ver solo los vigentes, o solo los suspendidos o descontinuados.

**Criterios de aceptación**

- **CA-16** — Dado un usuario con recurrentes activos (`A`), suspendidos (`S`) y descontinuados (`B`), cuando los lista con `status=A`, entonces recibe `200` solo con sus recurrentes activos. Lo mismo con `S` y con `B`.
- **CA-17** — Dado que no envía `status`, cuando lista los recurrentes, entonces recibe todos los suyos, como hasta ahora.
- **CA-18** — Dado un `status` distinto de `A`, `S` o `B`, cuando lista, entonces recibe `400`. *(validación)*
- **CA-19** — Dado recurrentes de otro usuario con el estado pedido, cuando lista, entonces no aparecen. *(recurso de otro usuario)*

### HU-03: Saber si un presupuesto está por superarse o ya se superó
Como USER quiero que la ejecución de mis presupuestos me diga si voy bien, si estoy cerca del tope o si ya lo superé, y en cuánto, para reaccionar a tiempo.

**Criterios de aceptación**

- **CA-20** — Dado un presupuesto propio con un consumido menor al 80 % del tope, cuando consulta su ejecución, entonces recibe, además de lo que ya devuelve, el nivel de alerta `OK` y un exceso de `0`.
- **CA-21** — Dado un consumido de al menos el 80 % del tope sin superarlo, cuando consulta la ejecución, entonces el nivel es `NEAR` y el exceso es `0`. El 80 % se compara con el valor exacto, no con el porcentaje redondeado: un consumido de 79,996 % del tope es `OK`, aunque el porcentaje se muestre como `80.00`.
- **CA-22** — Dado un consumido mayor que el tope, cuando consulta la ejecución, entonces el nivel es `EXCEEDED` y el exceso es el consumido menos el tope, con 2 decimales.
- **CA-23** — Dado un consumido exactamente igual al tope, cuando consulta la ejecución, entonces el nivel es `NEAR` y el exceso es `0`, porque el tope no se ha superado.
- **CA-24** — Dado un presupuesto sin gastos en el periodo, cuando consulta la ejecución, entonces el nivel es `OK` y el exceso es `0`.
- **CA-25** — Dado un mes con varios presupuestos, cuando consulta la ejecución del mes, entonces cada entrada trae su propio nivel de alerta y su exceso.
- **CA-31** — Dado un mes con presupuestos, cuando consulta el resumen del mes de `reports` (`GET /reports/monthly-summary`), entonces cada presupuesto de la lista también trae su nivel de alerta y su exceso, iguales a los de la ejecución.
- **CA-26** — Los casos de error de la ejecución no cambian: presupuesto ajeno o inexistente responde `404` y un usuario sin `FINANCE_READ` recibe `403`. *(recurso de otro usuario / sin permiso)*

### HU-04: Validar la fecha de un movimiento con el "hoy" del negocio
Como USER quiero que la fecha de mis movimientos se valide con la fecha de Colombia para que no me rechacen un movimiento de hoy ni me acepten uno de mañana por la hora del servidor.

**Criterios de aceptación**

- **CA-27** — Dado que en America/Bogota ya es un día *D*, cuando crea o actualiza un movimiento o confirma un recurrente con fecha *D*, entonces se acepta, aunque en la zona del servidor todavía sea el día anterior.
- **CA-28** — Dado que en America/Bogota es el día *D*, cuando usa una fecha *D + 1*, entonces recibe `400` y no se guarda, aunque en la zona del servidor ya sea *D + 1*. *(validación)*
- **CA-29** — Las demás validaciones de la fecha (CA-49 de `transactions`) se mantienen.

### HU-05: Consultar la documentación de los endpoints de movimientos, presupuestos y reportes
Como persona del equipo del frontend en React quiero ver en Swagger cada endpoint de movimientos, recurrentes, presupuestos y reportes, con su resumen, su seguridad y los códigos de respuesta, para integrarlos sin leer el código del backend.

**Criterios de aceptación**

- **CA-32** — Dado el descriptor `GET /v3/api-docs` sin token, cuando se consulta, entonces contiene las 24 operaciones de `/rest/transactions` (5), `/rest/recurring-transactions` (6), `/rest/budgets` (9) y `/rest/reports` (4), cada una con su verbo y su ruta.
- **CA-33** — Dada cualquiera de esas 24 operaciones, cuando se consulta el descriptor, entonces tiene un resumen no vacío, escrito en español.
- **CA-34** — Dada cualquiera de esas 24 operaciones, cuando se consulta el descriptor, entonces declara el esquema de seguridad `bearerAuth`, porque todas exigen un token.
- **CA-35** — Dada cualquiera de esas 24 operaciones, cuando se consulta el descriptor, entonces el conjunto de códigos de respuesta que documenta es exactamente el que la API puede devolver (el de éxito y los de error según los permisos y las reglas de cada operación).
- **CA-36** — Dados los códigos `400`, `403`, `404` y `409` de esas operaciones, cuando se consulta el descriptor, entonces su contenido es `application/problem+json` con el esquema `ProblemDetail`; y el `401` no tiene cuerpo.
- **CA-37** — Dado el descriptor, cuando se consultan sus etiquetas, entonces existen las de los cuatro controladores (movimientos, movimientos recurrentes, presupuestos y reportes), cada una con una descripción en español, y en total hay 12 etiquetas.
- **CA-38** — Dado el listado de movimientos, cuando se consulta su documentación, entonces muestra `page`, `size` y `sort` como parámetros de consulta, y no un objeto `Pageable`.
- **CA-39** — Dado que se documentan los endpoints, cuando se ejecuta toda la suite de pruebas y la colección de Postman, entonces siguen en verde: documentar no cambia ningún comportamiento. *(sin regresiones)*

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Toda consulta se limita a los datos del usuario autenticado. Los filtros nunca permiten ver datos ajenos. | `architecture.md` §Pertenencia de datos; spec `transactions` RN-01 |
| RN-02 | El listado de movimientos es paginado; es el único listado paginado de estos módulos. Los demás siguen devolviendo una lista. | RF15; `conventions.md` §Verbos y códigos de éxito |
| RN-03 | El listado de movimientos se filtra por rango de fechas (extremos incluidos), tipo de la categoría (`I`/`G`), categoría y cuenta. Todos los filtros son opcionales y se combinan con "y". | RF15; `conventions.md` §Verbos y códigos de éxito |
| RN-04 | El listado de movimientos solo se ordena por fecha o por monto, en cualquier dirección. Cualquier otro campo responde `400`. | RF15; `conventions.md` §Verbos y códigos de éxito |
| RN-05 | La página tiene la forma `{ "content", "page": { "size", "number", "totalElements", "totalPages" } }`. | `conventions.md` §Verbos y códigos de éxito |
| RN-06 | El listado de recurrentes acepta un filtro opcional por estado (`A`, `S`, `B`). Sin el filtro devuelve todos. | RF17; `conventions.md` §Códigos de estado del dominio; spec `transactions` RN-12 |
| RN-07 | La ejecución de un presupuesto incluye un nivel de alerta: `EXCEEDED` si el consumido es mayor que el tope; `NEAR` si llega al 80 % del tope o más sin superarlo (igual al tope es `NEAR`); `OK` en otro caso. El 80 % se evalúa con el valor exacto, no con el porcentaje redondeado. | RF19; petición del equipo (2026-11-09); C-04 |
| RN-08 | La ejecución de un presupuesto incluye el exceso: consumido menos tope si lo supera, `0` si no. | RF19; petición del equipo (2026-11-09) |
| RN-09 | El nivel de alerta y el exceso se calculan al consultar; no se guardan. | `docs/modelo_datos.md` §M4 ("no requiere ninguna columna ni tabla adicional"); spec `budgets` RN-08 |
| RN-10 | "Hoy", para validar que la fecha de un movimiento no sea futura, es la fecha actual en America/Bogota, la misma zona que ya usan presupuestos y reportes. | Petición del equipo (2026-11-09); spec `transactions` RN-16 |
| RN-11 | El listado de movimientos usa páginas de 20 por defecto y de 100 como máximo. Un tamaño mayor que 100 se ajusta a 100, uno menor que 1 a 20 y una página negativa a 0, sin error. | C-01; C-05 |
| RN-12 | Un rango de fechas con `from` posterior a `to` responde `400`. | C-02 |
| RN-13 | Un `type` distinto de `I`/`G` en movimientos o un `status` distinto de `A`/`S`/`B` en recurrentes responde `400`. | C-03 |
| RN-14 | Los cuatro controladores (`TransactionRestController`, `RecurringTransactionRestController`, `BudgetRestController` y `ReportRestController`) se documentan con la convención de la sección «Swagger» de `conventions.md`: etiqueta por controlador, requisito de seguridad, resumen por método y una respuesta por cada código posible. | `rest-docs` RN-10; C-07 |
| RN-15 | Un código de respuesta solo se documenta si la API lo devuelve, y todos los que devuelve se documentan. Lo comprueba la tabla de operaciones de `OpenApiDocsIntegrationTest`, a la que se agregan las 24 operaciones. | `rest-docs` (CA-11 y CA-13); C-07 |
| RN-16 | Documentar no cambia el comportamiento de la API: no se modifican rutas, permisos, validaciones ni respuestas. | `rest-docs` (CA-17); C-07 |

## 5. Datos calculados

| Dato | Definición | Dónde se usa |
|------|------------|--------------|
| Nivel de alerta | `EXCEEDED` si consumido > tope; `NEAR` si consumido ≥ 80 % del tope (valor exacto) y consumido ≤ tope; `OK` en otro caso. | HU-03 |
| Exceso | Consumido menos tope si el consumido supera el tope; `0` si no. Con 2 decimales. | HU-03 |
| Totales de la página | Cantidad de movimientos que cumplen los filtros (`totalElements`) y número de páginas con el tamaño pedido (`totalPages`). | HU-01 |

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| `GET /transactions` (cambia) | Listar movimientos propios por páginas, con filtros por fechas, tipo, categoría y cuenta, y orden por fecha o monto. | HU-01 |
| `GET /recurring-transactions` (cambia) | Listar recurrentes propios, con filtro opcional por estado. | HU-02 |
| `GET /budgets/{id}/execution` (cambia) | Ejecución de un presupuesto, ahora con nivel de alerta y exceso. | HU-03 |
| `GET /budgets/execution` (cambia) | Ejecución de los presupuestos de un mes, cada uno con nivel de alerta y exceso. | HU-03 |
| `GET /reports/monthly-summary` (cambia) | Los presupuestos del resumen del mes traen también el nivel de alerta y el exceso. | HU-03 |
| `POST /transactions`, `PUT /transactions/{id}`, `POST /recurring-transactions/{id}/confirm` (cambia la validación) | Validar la fecha contra el "hoy" de America/Bogota. | HU-04 |
| Las 24 operaciones de `/transactions`, `/recurring-transactions`, `/budgets` y `/reports` (se documentan, sin cambiar su comportamiento) | Aparecer en Swagger con resumen, seguridad y códigos de respuesta. No hay endpoints nuevos: la documentación ya la sirve `rest-docs` (`/v3/api-docs`, `/swagger-ui.html`). | HU-05 |

## 7. Dependencias

- **Necesita de:**
  - `transactions` — los endpoints de movimientos y recurrentes que se ajustan.
  - `budgets` — el cálculo de la ejecución que se amplía.
  - `rest-foundation` — las respuestas `400`, `401`, `403` y `404`.
  - `rest-docs` — springdoc, `OpenApiConfig` (`bearerAuth` y `ProblemDetail`), la convención de anotación y la tabla de operaciones de `OpenApiDocsIntegrationTest`, que esta feature amplía.
- **Ofrece a:**
  - Frontend en React — el listado paginado de movimientos, las alertas de presupuesto y la documentación Swagger de estos endpoints.
  - `reports` — el resumen del mes reutiliza la ejecución de presupuestos, así que sus presupuestos traen también el nivel de alerta y el exceso (C-06). Sus consultas no cambian.
- **Impacto en lo existente:** las pruebas y la carpeta `2 - Movimientos` de Postman que hoy esperan una lista en `GET /transactions` se ajustan a la forma de página. La sección §8 de la spec `budgets` ("la alerta es presentación del frontend") queda reemplazada por HU-03 de esta spec.

## 8. Fuera de alcance

- Paginar otros listados (recurrentes, presupuestos, cuentas, etc.): `conventions.md` limita la paginación al de movimientos.
- Guardar el nivel de alerta o enviar notificaciones cuando un presupuesto se supera.
- Cambiar el umbral del 80 % por usuario o hacerlo configurable.
- Cambios en las entidades o en las tablas.
- Otros usos de la fecha actual sin zona fuera de movimientos (por ejemplo, la fecha de registro de cuentas de acceso del MVC).
- La infraestructura de Swagger (springdoc, `OpenApiConfig`, la seguridad de las rutas de documentación): es de `rest-docs`.
- Anotar los controladores de deudas y planes de ahorro: son de `review-debts-savings`.

## 9. Preguntas abiertas

Ninguna.

## 10. Clarificaciones

### Ronda 1 — 2026-11-09

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿Qué tamaño de página por defecto y qué máximo usa `GET /transactions`? | A) 20 y máximo 100 · B) 20 y el máximo de Spring (2000) · C) 10 y máximo 50 | A. 20 es el ejemplo de `conventions.md`, y el máximo de 100 evita pedir miles de movimientos de una vez. El orden por defecto sigue siendo fecha descendente. | HU-01, CA-03, RN-11 |
| C-02 | ¿Qué responde el listado si `from` es posterior a `to`? | A) `400` · B) `200` con página vacía | A. El rango es inválido, y así el frontend se entera del error. | HU-01, CA-12, RN-12 |
| C-03 | ¿Qué pasa con un `type` distinto de `I`/`G` o un `status` distinto de `A`/`S`/`B`? | A) `400` · B) Se ignora el filtro | A. Igual que cualquier dato inválido en la API. | HU-01, HU-02, CA-11, CA-18, RN-13 |
| C-04 | ¿Qué nivel tiene un consumido igual al tope, y el 80 % se evalúa con el valor exacto o con el redondeado? | A) Igual = `NEAR`, exacto · B) Igual = `NEAR`, redondeado · C) Igual = `EXCEEDED`, exacto | A. Superar es pasarse del tope; el umbral se compara con el valor exacto. | HU-03, CA-21, CA-23, RN-07 |
| C-05 | ¿Qué pasa con un tamaño mayor que 100, un tamaño menor que 1 o una página negativa? | A) Se ajustan sin error · B) `400` | A. Es el comportamiento estándar de Spring: 100, 20 y 0, respectivamente. | HU-01, CA-30, RN-11 |

**Cambios aplicados a la spec**

- CA-03 precisado (20 por defecto, fecha descendente) y CA-30 agregado (ajuste de tamaño y página).
- CA-11, CA-12 y CA-18 ahora responden `400` sin depender de preguntas abiertas; CA-12 acepta `from` igual a `to`.
- CA-21 y CA-23 precisados (umbral exacto; igual al tope es `NEAR`).
- RN-07 y el dato calculado "Nivel de alerta" precisados; RN-11 a RN-13 agregadas.
- Preguntas abiertas resueltas; estado `Clarificada`.

**Cambios fuera de la spec** (confirmados y aplicados el 2026-11-09)

- `conventions.md` §Verbos y códigos de éxito: agregar a la paginación el tamaño por defecto (20), el máximo (100) y el ajuste sin error de los valores fuera de rango.
- `docs/modelo_datos.md` §M4: la alerta de RF19 dejaría de ser "pura lógica de presentación" y se calcularía en el backend, aunque sigue sin requerir columnas ni tablas.
- Specs `transactions` y `budgets`: agregar una nota que remita a esta spec (RN-16 de `transactions` y §8 de `budgets`).

### Ronda 2 — 2026-11-09

Surgió al preparar el plan: `GET /reports/monthly-summary` incluye la ejecución de los presupuestos del mes con la misma respuesta.

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-06 | ¿El resumen del mes de `reports` también muestra el nivel de alerta y el exceso? | A) Sí, con la misma respuesta · B) No, el resumen queda igual | A. Sale con la misma respuesta y el mismo mapper, y el resumen queda coherente con el panel de presupuestos. | HU-03, CA-31, §6, §7 |

**Cambios aplicados a la spec**

- CA-31 agregado; §6 incluye el resumen del mes; §7 ya no dice que `reports` no cambia.

### Ronda 3 — 2026-11-09

Surgió al traer la rama `feature/rest-docs`: su spec (RN-10, C-01 y C-03) deja la anotación de estos cuatro controladores en esta feature, y la spec original la había dejado fuera de alcance.

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-07 | ¿Cómo se documentan los controladores de movimientos, recurrentes, presupuestos y reportes? | A) En esta feature, con el mismo patrón de `rest-docs` y sus filas en la tabla de pruebas · B) Solo las anotaciones, sin tocar la tabla de pruebas · C) Esperar a que `rest-docs` lo haga | A. Ya está acordado en `prd.md` y en `rest-docs` RN-10; la infraestructura existe y la prueba de la tabla detecta códigos mal documentados. B incumple la convención y C fue descartada por `rest-docs` (C-01). | HU-05, CA-32 a CA-39, RN-14 a RN-16, §6, §7, §8 |

**Cambios aplicados a la spec**

- HU-05 agregada, con CA-32 a CA-39.
- RN-14 a RN-16 agregadas.
- §2 incluye a quien consulta la documentación; §6 incluye las 24 operaciones; §7 agrega `rest-docs` como dependencia; §8 ya no difiere Swagger a `rest-docs`.
- Estado de la spec: `Clarificada` (reabierta, porque HU-05 no estaba implementada).
