# Spec: Movimientos y movimientos recurrentes

| Campo | Valor |
|-------|-------|
| Slug | `transactions` |
| Módulo | M3 |
| Responsable | B — Daniel |
| Estado | Implementado |
| Última actualización | 2026-11-04 |
| Fuentes | `docs/modelo_datos.md` §Convenciones generales, §M2 (fórmula del saldo) y §M3; `.claude/memory/prd.md`; `.claude/memory/conventions.md`; `.claude/memory/architecture.md`; entidades `Transaction` y `RecurringTransaction`; asignación del equipo a la persona B |

## 1. Contexto y objetivo

Una persona de la comunidad Icesi necesita registrar sus ingresos y gastos reales, y llevar plantillas de los que se repiten, como el arriendo o una suscripción. Este feature le da al frontend en React lo necesario para consultar y gestionar esos dos tipos de registro, y para convertir una plantilla en un movimiento real al confirmarla.

También alimenta el saldo de las cuentas financieras. Un movimiento afecta el saldo; una plantilla, no.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| USER | `FINANCE_READ` | Consultar sus propios movimientos y recurrentes. |
| USER | `FINANCE_WRITE` | Crear, actualizar y eliminar sus propios movimientos y recurrentes, y confirmar sus recurrentes. |
| ADMIN | `FINANCE_READ` / `FINANCE_WRITE` | Lo mismo que USER, solo sobre sus propios datos. Ser ADMIN no da acceso a los datos financieros de otras personas. |

## 3. Historias de usuario

Todas las rutas van bajo `/rest`.

### HU-01: Consultar mis movimientos
Como USER quiero listar y consultar mis movimientos para saber en qué se ha ido y de dónde ha venido mi dinero.

**Criterios de aceptación**

- **CA-01** — Dado un usuario con `FINANCE_READ` y movimientos en sus cuentas, cuando lista los movimientos, entonces recibe `200` con una lista que contiene solo los suyos.
- **CA-02** — Dado un usuario con movimientos en varias cuentas y fechas, cuando lista filtrando por cuenta y rango de fechas, entonces recibe solo los que cumplen esos filtros.
- **CA-03** — Dado un movimiento propio, cuando lo consulta por id, entonces recibe `200` con su monto, fecha, descripción, soporte, cuenta, categoría con su nombre y tipo, y la referencia al recurrente de origen si la tiene.
- **CA-04** — Dado un movimiento de otro usuario o inexistente, cuando lo consulta por id, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-05** — Dado una petición sin token válido, cuando consulta movimientos, entonces recibe `401`. *(sin autenticación)*
- **CA-06** — Dado un usuario sin `FINANCE_READ`, cuando consulta movimientos, entonces recibe `403`. *(sin permiso)*

### HU-02: Registrar un movimiento
Como USER quiero registrar un ingreso o un gasto para que quede reflejado en el saldo de mi cuenta.

**Criterios de aceptación**

- **CA-07** — Dado un usuario con `FINANCE_WRITE`, una cuenta propia y una categoría global o propia, cuando crea un movimiento válido, entonces recibe `201` con el header `Location` y el movimiento creado.
- **CA-08** — Dado un movimiento recién creado, cuando se consulta la suma con signo de su cuenta, entonces el monto suma si la categoría es de ingreso (`I`) y resta si es de gasto (`G`).
- **CA-09** — Dado un monto en cero, negativo o con más de 2 decimales, o sin los campos obligatorios, cuando crea el movimiento, entonces recibe `400` con el error de cada campo. *(validación)*
- **CA-10** — Dado una categoría de ingreso y un soporte, cuando crea el movimiento, entonces recibe `400` y el movimiento no se guarda. *(RF14)*
- **CA-11** — Dado una categoría de gasto y un soporte, cuando crea el movimiento, entonces recibe `201` con el soporte guardado.
- **CA-12** — Dado una cuenta de otro usuario, cuando crea el movimiento, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-13** — Dado una categoría propia de otro usuario, cuando crea el movimiento, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-14** — Dado un usuario sin `FINANCE_WRITE`, cuando crea un movimiento, entonces recibe `403`. *(sin permiso)*

### HU-03: Corregir o eliminar un movimiento
Como USER quiero corregir o eliminar un movimiento para que mis registros y mi saldo sean correctos.

**Criterios de aceptación**

- **CA-15** — Dado un movimiento propio, cuando lo actualiza con datos válidos, entonces recibe `200` con los datos actualizados.
- **CA-16** — Dado un movimiento con soporte, cuando lo actualiza a una categoría de ingreso y conserva el soporte, entonces recibe `400`. *(RF14)*
- **CA-17** — Dado un movimiento propio, cuando lo elimina, entonces recibe `204` y deja de contar en la suma con signo de su cuenta.
- **CA-18** — Dado un movimiento de otro usuario o inexistente, cuando lo actualiza o lo elimina, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-19** — Dado datos inválidos, cuando actualiza un movimiento, entonces recibe `400` y el movimiento no cambia. *(validación)*

### HU-04: Consultar mis recurrentes
Como USER quiero listar y consultar mis movimientos recurrentes para saber qué pagos o ingresos tengo previstos.

**Criterios de aceptación**

- **CA-20** — Dado un usuario con `FINANCE_READ` y recurrentes en sus cuentas, cuando los lista, entonces recibe `200` solo con los suyos.
- **CA-21** — Dado un recurrente propio, cuando lo consulta por id, entonces recibe `200` con su nombre, descripción, monto, frecuencia, fechas, estado, cuenta y categoría con su nombre y tipo.
- **CA-22** — Dado un recurrente de otro usuario o inexistente, cuando lo consulta por id, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-23** — Dado un usuario sin `FINANCE_READ`, cuando consulta recurrentes, entonces recibe `403`. *(sin permiso)*

### HU-05: Gestionar mis recurrentes
Como USER quiero crear, actualizar y eliminar plantillas de movimientos recurrentes para mantener al día lo que tengo previsto.

**Criterios de aceptación**

- **CA-24** — Dado una cuenta propia y una categoría global o propia, cuando crea un recurrente válido, entonces recibe `201` con el header `Location` y el recurrente creado.
- **CA-25** — Dado un recurrente recién creado, cuando se consulta la suma con signo de su cuenta, entonces no cambia. *(un recurrente no afecta el saldo)*
- **CA-26** — Dado una frecuencia fuera de `S`, `Q`, `M`, `T`, `SM`, `A`, un monto no positivo o un campo obligatorio ausente, cuando crea o actualiza un recurrente, entonces recibe `400`. Dado un estado fuera de `A`, `S`, `B`, cuando lo actualiza, entonces también recibe `400`. *(validación)*
- **CA-27** — Dado una cuenta de otro usuario o una categoría propia de otro usuario, cuando crea o actualiza un recurrente, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-28** — Dado un recurrente con movimientos ya confirmados, cuando cambia su categoría o su monto, entonces recibe `200` y esos movimientos conservan los valores que ya tenían.
- **CA-29** — Dado un recurrente sin movimientos asociados, cuando lo elimina, entonces recibe `204`.
- **CA-30** — Dado un recurrente con movimientos asociados, cuando lo elimina, entonces recibe `409`, y el recurrente y sus movimientos no cambian. *(con dependientes)*
- **CA-31** — Dado un recurrente de otro usuario o inexistente, cuando lo actualiza o lo elimina, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-32** — Dado un usuario sin `FINANCE_WRITE`, cuando crea, actualiza o elimina un recurrente, entonces recibe `403`. *(sin permiso)*

### HU-06: Confirmar un recurrente
Como USER quiero confirmar una ocurrencia de un recurrente para registrar que ese pago o ingreso ocurrió, sin tener que digitarlo de nuevo.

**Criterios de aceptación**

- **CA-33** — Dado un recurrente propio en estado activo (`A`), incluso si su próxima fecha es posterior a hoy, cuando lo confirma indicando monto, fecha y la ocurrencia igual a su próxima fecha actual, entonces recibe `201` con el movimiento creado, con ese monto y esa fecha, que guarda la referencia al recurrente de origen.
- **CA-34** — Dado un recurrente confirmado, cuando se consulta el movimiento creado, entonces su categoría es una copia de la que tenía la plantilla en ese momento.
- **CA-35** — Dado un recurrente mensual con próxima fecha 2026-10-01, cuando lo confirma con fecha real 2026-10-05, entonces su próxima fecha pasa a 2026-11-01.
- **CA-36** — Dado un recurrente confirmado, cuando se consulta la suma con signo de su cuenta, entonces incluye el monto del movimiento creado.
- **CA-43** — Dado una confirmación sin monto, sin fecha o sin ocurrencia, o con un monto no positivo, cuando se procesa, entonces recibe `400`, no se crea el movimiento y la próxima fecha no cambia. *(validación)*
- **CA-44** — Dado un recurrente suspendido (`S`) o descontinuado (`B`), cuando lo confirma, entonces recibe `400`, no se crea el movimiento y la próxima fecha no cambia. *(estado)*
- **CA-45** — Dado un recurrente quincenal con próxima fecha 2026-11-01, cuando lo confirma, entonces su próxima fecha pasa a 2026-11-16.
- **CA-46** — Dado un recurrente mensual con próxima fecha 2027-01-31, cuando lo confirma, entonces su próxima fecha pasa a 2027-02-28, el último día de ese mes.
- **CA-47** — Dado una confirmación sin descripción, cuando se procesa, entonces el movimiento copia la descripción de la plantilla. Dado una con descripción, entonces usa la indicada.
- **CA-48** — Dado una cuenta archivada (`R`), cuando crea un movimiento, crea un recurrente o confirma sobre ella, entonces recibe `400` y no se crea nada. *(estado)*
- **CA-49** — Dado una fecha posterior a hoy, cuando crea o actualiza un movimiento o confirma un recurrente, entonces recibe `400` y no se guarda. Dado la fecha de hoy o una anterior, entonces se acepta. *(validación)*
- **CA-50** — Dado un movimiento propio, una cuenta propia activa y una categoría global o propia, cuando actualiza su cuenta y su categoría, entonces recibe `200` con los valores nuevos, y la referencia al recurrente de origen no cambia.
- **CA-51** — Dado un recurrente recién creado, cuando se consulta, entonces su estado es activo (`A`).
- **CA-52** — Dado un movimiento nacido de confirmar un recurrente, cuando lo elimina, entonces recibe `204` y la próxima fecha del recurrente no cambia.
- **CA-53** — Dado una ocurrencia distinta de la próxima fecha actual, como en un doble clic o desde una pestaña desactualizada, cuando confirma, entonces recibe `409`, no se crea el movimiento y la próxima fecha no cambia. *(duplicado)*
- **CA-55** — Dado dos confirmaciones simultáneas con la misma ocurrencia, cuando se procesan, entonces solo una responde `201` y la otra `409`, y se crea un solo movimiento. *(concurrencia)*
- **CA-56** — Dado un recurrente recién confirmado por adelantado, cuando lo confirma de nuevo indicando su nueva próxima fecha como ocurrencia, entonces recibe `201` y se crea otro movimiento. *(adelantar varios periodos)*
- **CA-54** — Dado un movimiento que está en una cuenta archivada, cuando lo actualiza o lo elimina, entonces recibe `400` y el movimiento no cambia. Dado un movimiento en una cuenta activa, cuando intenta moverlo a una cuenta archivada, entonces también recibe `400`. *(estado)*
- **CA-37** — Dado un recurrente de ingreso y un soporte en la confirmación, cuando lo confirma, entonces recibe `400`, no se crea el movimiento y la próxima fecha no cambia. *(RF14)*
- **CA-38** — Dado un recurrente de otro usuario o inexistente, cuando lo confirma, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-39** — Dado un usuario sin `FINANCE_WRITE`, cuando confirma un recurrente, entonces recibe `403`. *(sin permiso)*

### HU-07: Aportar al cálculo del saldo
Como responsable del saldo de cuentas (feature `accounts-categories`) quiero obtener la suma con signo de los movimientos de una cuenta para calcular su saldo sin repetir la fórmula.

**Criterios de aceptación**

- **CA-40** — Dado una cuenta con ingresos y gastos, cuando se pide su suma con signo, entonces el resultado es la suma de los ingresos menos la suma de los gastos, y puede ser negativo.
- **CA-41** — Dado una cuenta sin movimientos, cuando se pide su suma con signo, entonces el resultado es `0`.
- **CA-42** — Dado movimientos en otras cuentas, cuando se pide la suma con signo de una cuenta, entonces no se incluyen.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Toda operación se limita a los datos del usuario autenticado, identificado por el token. Un movimiento o recurrente pertenece a quien es dueño de su cuenta financiera. Un recurso ajeno responde `404`. | `architecture.md` §Pertenencia de datos; `conventions.md` §Errores |
| RN-02 | La API nunca recibe un identificador del usuario en la petición. | `conventions.md` §JSON |
| RN-03 | La cuenta financiera de un movimiento o recurrente debe ser del usuario. La categoría debe ser global o propia del usuario. | `architecture.md` §Pertenencia de datos; `docs/modelo_datos.md` §M2 |
| RN-04 | Los montos son positivos, con máximo 2 decimales. El signo lo da el tipo de la categoría: `I` suma y `G` resta. | `docs/modelo_datos.md` §Convenciones generales |
| RN-05 | Todo movimiento tiene categoría propia y obligatoria. | `docs/modelo_datos.md` §M3 |
| RN-06 | El soporte es opcional, admite una sola imagen por movimiento y solo aplica a gastos. La regla se evalúa sobre el estado final del movimiento, también al actualizar y al confirmar. | RF14; `docs/modelo_datos.md` §M3 y observación 6 |
| RN-07 | Un recurrente nunca afecta el saldo. Solo cuenta el movimiento creado al confirmarlo. | `docs/modelo_datos.md` §M3 y observación 7 |
| RN-08 | Confirmar crea un movimiento con la categoría copiada de la plantilla y conserva la referencia al recurrente. La persona debe indicar monto, fecha y ocurrencia; la descripción y el soporte son opcionales. | `docs/modelo_datos.md` §M3 y regla 6 del resumen; asignación del equipo; C-01; C-11 |
| RN-09 | Cambiar un recurrente no modifica los movimientos ya confirmados. | `docs/modelo_datos.md` §M3 y observación 7 |
| RN-10 | La suma con signo por cuenta se calcula siempre sobre los movimientos y nunca se almacena. | `docs/modelo_datos.md` §Convenciones generales y §M2; `conventions.md` §Código Java |
| RN-11 | Eliminar un movimiento es un borrado físico. Eliminar un recurrente con movimientos asociados responde `409`. | `conventions.md` §Verbos y códigos de éxito |
| RN-12 | La frecuencia acepta `S`, `Q`, `M`, `T`, `SM` y `A`. El estado del recurrente acepta `A`, `S` y `B`. | `conventions.md` §Códigos de estado del dominio |
| RN-13 | Solo se puede confirmar un recurrente activo (`A`). | C-02 |
| RN-14 | La próxima fecha avanza desde su valor anterior, no desde la fecha real del movimiento: `S` 7 días, `Q` 15 días, `M` 1 mes, `T` 3 meses, `SM` 6 meses y `A` 12 meses. Si el día no existe en el mes de destino, se usa el último día de ese mes. | `conventions.md` §Códigos de estado del dominio; C-03; C-04 |
| RN-15 | No se pueden crear movimientos ni recurrentes, ni confirmar, sobre una cuenta archivada (`R`). Lo ya registrado se puede seguir consultando. | C-06 |
| RN-16 | La fecha de un movimiento no puede ser posterior a hoy. "Hoy" se calcula en America/Bogota; el listado paginado (RF15) y el filtro de recurrentes por estado (RF17) también se definen allí (spec `review-transactions-budgets`). | `docs/modelo_datos.md` §M3; C-07; spec `review-transactions-budgets` RN-10 |
| RN-17 | Al actualizar un movimiento se pueden cambiar monto, fecha, descripción, soporte, cuenta y categoría. La referencia al recurrente de origen no se puede cambiar. | Taller 4 §3; C-08 |
| RN-18 | Un recurrente siempre nace activo (`A`). Su estado solo cambia al actualizarlo. | C-09 |
| RN-19 | Eliminar un movimiento no cambia la próxima fecha de su recurrente de origen. | C-10 |
| RN-20 | Se puede confirmar antes de la próxima fecha, pero la ocurrencia indicada debe coincidir con la próxima fecha actual; si no, responde `409`. La fecha real del movimiento sigue sujeta a RN-16. | C-11 |
| RN-21 | Un movimiento en una cuenta archivada no se puede actualizar ni eliminar, y ningún movimiento se puede mover hacia una cuenta archivada. | C-12 |
| RN-22 | `cutoffDate` es obligatorio y se devuelve en las respuestas, pero no tiene ninguna regla ni cambia al confirmar. | C-05 |

## 5. Datos calculados

| Dato | Definición | Dónde se usa |
|------|------------|--------------|
| Suma con signo por cuenta | Suma de los movimientos de la cuenta con categoría de ingreso, menos la suma de los que tienen categoría de gasto. Es `0` si la cuenta no tiene movimientos. | HU-07; saldo de `accounts-categories` |

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| `GET /transactions` | Listar movimientos propios, con filtros por cuenta y fechas. | HU-01 |
| `GET /transactions/{id}` | Consultar un movimiento. | HU-01 |
| `POST /transactions` | Crear un movimiento. | HU-02 |
| `PUT /transactions/{id}` | Actualizar un movimiento. | HU-03 |
| `DELETE /transactions/{id}` | Eliminar un movimiento. | HU-03 |
| `GET /recurring-transactions` | Listar recurrentes propios. | HU-04 |
| `GET /recurring-transactions/{id}` | Consultar un recurrente. | HU-04 |
| `POST /recurring-transactions` | Crear un recurrente. | HU-05 |
| `PUT /recurring-transactions/{id}` | Actualizar un recurrente. | HU-05 |
| `DELETE /recurring-transactions/{id}` | Eliminar un recurrente. | HU-05 |
| `POST /recurring-transactions/{id}/confirm` | Confirmar una ocurrencia y crear su movimiento. | HU-06 |
| Suma con signo por cuenta (consulta interna, sin ruta propia) | Aportar al cálculo del saldo. | HU-07 |

## 7. Dependencias

- **Necesita de:**
  - `accounts-categories` — solo las entidades de cuentas y categorías, que ya existen, y la forma de validar su pertenencia.
  - `rest-foundation` — manejo de errores de la API, cadena `/rest/**` y MapStruct.
  - `auth-jwt` — el usuario autenticado y las respuestas `401` y `403`.
- **Ofrece a:**
  - `accounts-categories` — la suma con signo por cuenta para calcular el saldo.
  - `budgets` — los movimientos sobre los que se calcula el consumido.
  - `reports` — los movimientos para los reportes de gastos e ingresos.

## 8. Fuera de alcance

- El cálculo del saldo y su endpoint: son de `accounts-categories`.
- La gestión de cuentas y categorías: es de `accounts-categories`.
- Subir o almacenar archivos: el soporte es solo una URL o ruta, de máximo 1024 caracteres.
- La confirmación automática de recurrentes: todas las fuentes la describen como una acción de la persona.
- Cambios en las entidades o en las tablas.
- Las anotaciones de Swagger de estos controladores: se difieren al feature `rest-docs`.

## 9. Preguntas abiertas

- Ninguna.

## 10. Clarificaciones

### Ronda 1 — 2026-11-01

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿Qué datos indica la persona al confirmar? | A) Todos opcionales · B) Todo de la plantilla · C) Monto y fecha obligatorios | C. Monto y fecha obligatorios; descripción y soporte opcionales. | HU-06, CA-33, CA-43, CA-47, RN-08 |
| C-02 | ¿En qué estados se puede confirmar un recurrente? | A) Solo activo · B) Activo y suspendido · C) Cualquiera | A. Solo activo; los demás responden `400`. | HU-06, CA-44, RN-13 |
| C-03 | ¿Cuánto avanza la frecuencia quincenal? | A) 15 días · B) 14 días · C) Medio mes | A. 15 días. | HU-06, CA-45, RN-14 |
| C-04 | ¿Desde qué fecha avanza la próxima fecha? | A) Desde su valor anterior · B) Desde la fecha real | A. Desde su valor anterior; en fin de mes se usa el último día del mes. | HU-06, CA-35, CA-46, RN-14 |
| C-05 | ¿Qué representa `cutoffDate`? | A) Solo un dato guardado · B) Fecha de inicio · C) Preguntar al equipo | **Provisional:** A, solo informativa, para poder avanzar. Se confirmó en C-13. | HU-05, RN-22 |

**Cambios aplicados a la spec**

- CA-33 y CA-35 reescritos; CA-43 a CA-47 agregados.
- RN-08 actualizada; RN-13 y RN-14 agregadas.
- CA-47: la descripción omitida se copia de la plantilla, aceptado por la persona.
- RN-22 agregada como provisional, a la espera de confirmar C-05.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- Ninguno.

### Ronda 2 — 2026-11-01

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-06 | ¿Se puede operar sobre una cuenta archivada? | A) No, `400` · B) Sin restricción | A. Crear y confirmar sobre ella responde `400`. | HU-02, HU-05, HU-06, CA-48, RN-15 |
| C-07 | ¿Se acepta una fecha futura en un movimiento? | A) No, `400` · B) Sin restricción | A. Lo previsto va en los recurrentes. | HU-02, HU-03, HU-06, CA-49, RN-16 |
| C-08 | ¿Qué campos de un movimiento se editan? | A) También cuenta y categoría · B) También categoría · C) Solo monto, fecha, descripción y soporte | A. La referencia al recurrente no se edita. | HU-03, CA-50, RN-17 |
| C-09 | ¿Quién define el estado inicial de un recurrente? | A) Siempre nace activo · B) Lo indica la persona | A. Siempre nace activo. | HU-05, CA-26, CA-51, RN-18 |
| C-10 | ¿Eliminar un movimiento confirmado cambia la próxima fecha? | A) No cambia · B) Retrocede un periodo | A. No cambia. | HU-03, CA-52, RN-19 |

**Cambios aplicados a la spec**

- CA-26 y CA-35 ajustados; CA-48 a CA-52 agregados.
- RN-15 a RN-19 agregadas.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- Ninguno.

### Ronda 3 — 2026-11-01

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-11 | ¿Se puede confirmar antes de la próxima fecha o varias veces seguidas? | A) Permitir sin control · B) Bloquear con `400` · C) Ventana de tiempo o token de idempotencia (propuesta de la persona) · D) Permitir, con control de la ocurrencia | D. Se permite pagar por adelantado, y la ocurrencia evita duplicados sin cambiar el modelo. Reemplaza la elección inicial de B. | HU-06, CA-33, CA-43, CA-46, CA-53, CA-55, CA-56, RN-08, RN-20 |
| C-12 | ¿Qué pasa con movimientos en una cuenta archivada o hacia ella? | A) Bloquear todo con `400` · B) Solo bloquear mover hacia ella | A. No se actualizan ni eliminan, y no se mueven hacia ella. | HU-03, CA-54, RN-21 |

**Cambios aplicados a la spec**

- CA-33, CA-43 y RN-08 ajustados para incluir la ocurrencia.
- CA-53 a CA-56 agregados.
- RN-20 y RN-21 agregadas.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- Ninguno.

### Ronda 4 — 2026-11-04

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-13 | ¿Se mantiene `cutoffDate` como dato informativo? (cierra P5) | A) Sí, por el momento · B) Definir una regla | A. Por el momento, es obligatorio y no tiene ninguna regla. Si el equipo define otra cosa, se actualiza esta spec. | HU-05, RN-22 |
| C-14 | ¿Las rutas y el listado siguen `conventions.md`? | A) Alinear la spec con las convenciones · B) Cambiar las convenciones | A. Rutas bajo `/rest`, sin versión, y listado sin paginación. | HU-01, CA-01, §3, §6, §7 |

**Cambios aplicados a la spec**

- §3, CA-01, §6 y §7 ajustados: sin `/v1` y sin paginación.
- RN-22 deja de ser provisional y P5 se cierra.
- §8: `rest-foundation` ya está integrado; Swagger sigue diferido a `rest-docs`.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- Ninguno.
