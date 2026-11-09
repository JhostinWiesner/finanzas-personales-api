# Spec: Presupuestos

| Campo | Valor |
|-------|-------|
| Slug | `budgets` |
| Módulo | M4 |
| Responsable | B — Daniel |
| Estado | Implementado |
| Última actualización | 2026-11-07 |
| Fuentes | `docs/modelo_datos.md` §Convenciones generales, §M4 y regla 7 del resumen; `.claude/memory/prd.md`; `.claude/memory/conventions.md`; entidad `Budget`; spec `transactions` |

## 1. Contexto y objetivo

Una persona de la comunidad Icesi quiere ponerle un tope mensual a cada categoría de gasto y saber cuánto ha consumido, cuánto le queda y qué porcentaje del tope lleva. Este feature le da al frontend en React lo necesario para gestionar esos presupuestos, consultar su ejecución y, al empezar un mes sin presupuestos, ofrecer los del mes anterior como sugerencia que la persona confirma o descarta.

El consumido no se guarda: se calcula siempre sumando los gastos del mes de la categoría.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| USER | `FINANCE_READ` | Consultar sus presupuestos, su ejecución y la sugerencia del mes anterior. |
| USER | `FINANCE_WRITE` | Crear, actualizar y eliminar sus presupuestos, y confirmar la sugerencia. |
| ADMIN | `FINANCE_READ` / `FINANCE_WRITE` | Lo mismo que USER, solo sobre sus propios datos. Ser ADMIN no da acceso a los presupuestos de otras personas. |

## 3. Historias de usuario

Todas las rutas van bajo `/rest/budgets`.

### HU-01: Consultar mis presupuestos
Como USER quiero listar y consultar mis presupuestos para ver los topes que me puse.

**Criterios de aceptación**

- **CA-01** — Dado un usuario con `FINANCE_READ` y presupuestos propios, cuando los lista, entonces recibe `200` con una lista que contiene solo los suyos.
- **CA-02** — Dado un usuario con presupuestos de varios meses, cuando lista filtrando por mes y año, entonces recibe solo los de ese periodo.
- **CA-03** — Dado un presupuesto propio, cuando lo consulta por id, entonces recibe `200` con su mes, año, tope y la categoría con su id y nombre.
- **CA-04** — Dado un presupuesto de otro usuario o inexistente, cuando lo consulta por id, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-05** — Dado una petición sin token válido, cuando consulta presupuestos, entonces recibe `401`. *(sin autenticación)*
- **CA-06** — Dado un usuario sin `FINANCE_READ`, cuando consulta presupuestos, entonces recibe `403`. *(sin permiso)*

### HU-02: Crear un presupuesto
Como USER quiero fijar un tope mensual para una categoría de gasto para controlar cuánto gasto en ella.

**Criterios de aceptación**

- **CA-07** — Dado un usuario con `FINANCE_WRITE`, una categoría de gasto global o propia, un mes, un año y un tope válidos, cuando crea el presupuesto, entonces recibe `201` con el header `Location` y el presupuesto creado.
- **CA-08** — Dado una categoría de ingreso, cuando crea el presupuesto, entonces recibe `400` y no se guarda. *(RF18)*
- **CA-09** — Dado un tope en cero, negativo o con más de 2 decimales, un mes fuera de 1–12, un año que no sea de 4 dígitos, o sin los campos obligatorios, cuando crea el presupuesto, entonces recibe `400` con el error de cada campo. *(validación)*
- **CA-10** — Dado que ya existe un presupuesto propio para la misma categoría, mes y año, cuando crea otro igual, entonces recibe `409`. *(duplicado)*
- **CA-11** — Dado una categoría propia de otro usuario o inexistente, cuando crea el presupuesto, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-12** — Dado un usuario sin `FINANCE_WRITE`, cuando crea un presupuesto, entonces recibe `403`. *(sin permiso)*

### HU-03: Corregir o eliminar un presupuesto
Como USER quiero cambiar el tope de un presupuesto o eliminarlo para ajustarlo a mi situación.

**Criterios de aceptación**

- **CA-13** — Dado un presupuesto propio, cuando actualiza el tope con un valor válido, entonces recibe `200` con el presupuesto actualizado y los presupuestos de otros meses no cambian.
- **CA-37** — Dado un `PUT` que envía categoría, mes o año distintos, cuando actualiza, entonces esos campos se ignoran y quedan como estaban; solo cambia el tope.
- **CA-38** — Dado un mes y un año pasados o futuros válidos, cuando crea el presupuesto, entonces recibe `201` sin restricción de fecha.
- **CA-14** — Dado un presupuesto propio, cuando lo elimina, entonces recibe `204` y no se elimina ningún movimiento.
- **CA-15** — Dado un presupuesto de otro usuario o inexistente, cuando lo actualiza o lo elimina, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-16** — Dado un tope inválido, cuando actualiza el presupuesto, entonces recibe `400` y el presupuesto no cambia. *(validación)*

### HU-04: Ver la ejecución de un presupuesto
Como USER quiero ver cuánto he consumido de un presupuesto para saber si me estoy pasando del tope.

**Criterios de aceptación**

- **CA-17** — Dado un presupuesto propio y gastos de su categoría en su mes y año, cuando consulta su ejecución, entonces recibe `200` con el tope, el consumido, el disponible y el porcentaje de avance, este último con 2 decimales.
- **CA-18** — Dado un presupuesto sin gastos en el periodo, cuando consulta su ejecución, entonces el consumido es `0`, el disponible es el tope completo y el porcentaje es `0`.
- **CA-19** — Dado que el consumido supera el tope, cuando consulta la ejecución, entonces el disponible es negativo y el porcentaje es mayor que 100.
- **CA-20** — Dado movimientos de ingreso, de otra categoría, de otro mes o de otro usuario, cuando consulta la ejecución, entonces no cuentan en el consumido.
- **CA-21** — Dado un presupuesto de otro usuario o inexistente, cuando consulta su ejecución, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-22** — Dado un usuario sin `FINANCE_READ`, cuando consulta la ejecución, entonces recibe `403`. *(sin permiso)*

### HU-05: Ver la ejecución de todos mis presupuestos de un mes
Como USER quiero ver la ejecución de todos mis presupuestos de un mes para tener el panel completo en una sola consulta.

**Criterios de aceptación**

- **CA-23** — Dado un usuario con presupuestos en un mes, cuando consulta la ejecución de ese mes y año, entonces recibe `200` con una entrada por presupuesto, cada una con tope, consumido, disponible y porcentaje.
- **CA-24** — Dado un mes sin presupuestos, cuando consulta su ejecución, entonces recibe `200` con una lista vacía.
- **CA-25** — Dado que no indica mes ni año, o indica solo uno de los dos, cuando consulta la ejecución, entonces lo que falta se completa con el valor en curso (el mes dado con el año en curso, o el año dado con el mes en curso).

### HU-06: Recibir una sugerencia desde el mes anterior
Como USER quiero que al empezar un mes sin presupuestos se me sugieran los del mes anterior para no tener que escribirlos de nuevo.

**Criterios de aceptación**

- **CA-26** — Dado un mes y un año sin ningún presupuesto propio y con presupuestos en el mes anterior, cuando pide la sugerencia, entonces recibe `200` con una lista editable de propuestas (categoría y tope) del mes anterior, y no se crea ningún presupuesto.
- **CA-27** — Dado que el mes consultado ya tiene al menos un presupuesto propio, cuando pide la sugerencia, entonces recibe `200` con una lista vacía.
- **CA-28** — Dado que el mes anterior no tiene presupuestos, cuando pide la sugerencia, entonces recibe `200` con una lista vacía.
- **CA-29** — Dado enero, cuando pide la sugerencia, entonces el mes anterior es diciembre del año previo.
- **CA-30** — Dado un usuario sin `FINANCE_READ`, cuando pide la sugerencia, entonces recibe `403`. *(sin permiso)*

### HU-07: Confirmar la sugerencia
Como USER quiero confirmar la sugerencia, con los cambios que le haga, para crear los presupuestos del mes.

**Criterios de aceptación**

- **CA-31** — Dado un mes sin presupuestos y una lista de propuestas válidas, cuando las confirma, entonces recibe `201` con los presupuestos creados para ese mes y año.
- **CA-32** — Dado que cambia el tope de una propuesta o quita otra de la lista, cuando confirma, entonces solo se crean las que envió y con los topes que envió.
- **CA-33** — Dado una propuesta con categoría de ingreso, tope inválido o categoría ajena, cuando confirma, entonces recibe `400` o `404` según el caso y no se crea ningún presupuesto de la lista. *(todo o nada)*
- **CA-34** — Dado que alguna propuesta duplica un presupuesto propio ya existente del mes, cuando confirma, entonces recibe `409` y no se crea ninguno. *(todo o nada)*
- **CA-35** — Dado una lista vacía, cuando confirma, entonces recibe `400`. *(validación)*
- **CA-36** — Dado un usuario sin `FINANCE_WRITE`, cuando confirma, entonces recibe `403`. *(sin permiso)*
- **CA-39** — Dado una categoría de gasto visible que no estaba en el mes anterior, cuando la incluye al confirmar, entonces recibe `201` y el presupuesto se crea.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Toda operación se limita a los datos del usuario autenticado, identificado por el token. Un presupuesto ajeno o inexistente responde `404`. | `architecture.md` §Pertenencia de datos; `conventions.md` §Errores |
| RN-02 | La API nunca recibe un identificador del usuario en la petición. | `conventions.md` §JSON |
| RN-03 | La categoría de un presupuesto debe ser global o propia del usuario. | `architecture.md` §Pertenencia de datos; `docs/modelo_datos.md` §M2 |
| RN-04 | Un presupuesto solo puede crearse sobre una categoría de tipo gasto (`G`). | RF18; `docs/modelo_datos.md` §M4 y regla 7 del resumen |
| RN-05 | Hay un solo presupuesto por usuario, categoría, mes y año. Repetirlo responde `409`. | `docs/modelo_datos.md` §M4 (`uq_budgets_account_category_period`) |
| RN-06 | El tope es positivo, con máximo 2 decimales. | `docs/modelo_datos.md` §Convenciones generales (`ck_budgets_cap_amount_positive`) |
| RN-07 | Cada mes es independiente: cambiar o eliminar el presupuesto de un mes no afecta los de otros meses. | `docs/modelo_datos.md` §M4 |
| RN-08 | El consumido, el disponible y el porcentaje no se guardan: se calculan siempre con una consulta agregada sobre los movimientos. | `docs/modelo_datos.md` §M4; `conventions.md` §Código Java |
| RN-09 | El consumido es la suma de los movimientos del usuario, de la categoría del presupuesto, con fecha dentro del mes y el año del presupuesto. Como la categoría es de gasto, solo hay gastos. | `docs/modelo_datos.md` §M4 |
| RN-10 | La sugerencia solo se ofrece si el mes consultado no tiene ningún presupuesto propio. Se arma con los del mes anterior y no inserta nada; solo la confirmación crea filas. | `docs/modelo_datos.md` §M4 |
| RN-11 | Confirmar la sugerencia es atómico: si una propuesta falla, no se crea ninguna. | C-04 |
| RN-12 | Eliminar un presupuesto es un borrado físico; no tiene dependientes. | `conventions.md` §Verbos |
| RN-13 | Al actualizar solo cambia el tope; categoría, mes y año no se editan. | C-01 |
| RN-14 | El periodo no tiene restricción de fecha: mes de 1 a 12 y año de 4 dígitos. | C-02 |
| RN-15 | El porcentaje de avance se devuelve con 2 decimales y sin tope en 100. | C-07 |
| RN-16 | Si el mes consultado tiene al menos un presupuesto propio, no hay sugerencia, aunque falten categorías. En la sugerencia se omiten las categorías que el usuario ya no puede ver. | C-03, C-05 |
| RN-17 | La ejecución de un mes es una lista simple, una entrada por presupuesto, sin totales del mes y ordenada por nombre de categoría. | C-06, C-08 |
| RN-18 | Confirmar la sugerencia equivale a crear en bloque: cada propuesta se valida como un presupuesto nuevo (RN-03 a RN-06) y no se compara con el mes anterior, así que se acepta cualquier categoría de gasto visible. | C-10 |

## 5. Datos calculados

| Dato | Definición | Dónde se usa |
|------|------------|--------------|
| Consumido | Suma de los montos de los movimientos del usuario, de la categoría del presupuesto, en el mes y año del presupuesto; `0` si no hay. | HU-04, HU-05 |
| Disponible | Tope menos consumido. Puede ser negativo. | HU-04, HU-05 |
| Porcentaje de avance | Consumido entre tope, por 100, con 2 decimales. Puede superar 100. | HU-04, HU-05 |
| Sugerencia | Presupuestos del mes anterior (categoría y tope) cuando el mes consultado no tiene ninguno. No se guarda. | HU-06 |

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| Listar presupuestos (filtro opcional por mes y año) | Ver mis topes | HU-01 |
| Consultar presupuesto por id | Ver un tope | HU-01 |
| Crear presupuesto | Fijar un tope para una categoría y un mes | HU-02 |
| Actualizar presupuesto | Cambiar el tope | HU-03 |
| Eliminar presupuesto | Quitar un tope | HU-03 |
| Consultar ejecución de un presupuesto | Ver consumido, disponible y porcentaje | HU-04 |
| Consultar ejecución de un mes | Panel de todos los presupuestos del mes | HU-05 |
| Consultar sugerencia del mes anterior | Proponer presupuestos sin crearlos | HU-06 |
| Confirmar sugerencia | Crear los presupuestos del mes en bloque | HU-07 |

## 7. Dependencias

- **Necesita de:** `transactions` — consulta agregada del consumido por categoría, usuario y mes. `accounts-categories` — entidad `Category` y su visibilidad (global o propia).
- **Ofrece a:** `reports` — estado de los presupuestos para el resumen del mes (RF33).

## 8. Fuera de alcance

- ~~La alerta de "tope superado o por superarse": es presentación del frontend.~~ Reemplazado: la ejecución devuelve el nivel de alerta y el exceso, según la spec `review-transactions-budgets` (HU-03, RN-07 y RN-08).
- Cambios al modelo de datos.
- Presupuestos sobre categorías de ingreso.
- Copiar presupuestos automáticamente sin confirmación.
- Anotaciones de Swagger (feature `rest-docs`).

## 9. Preguntas abiertas

Ninguna.

## 10. Clarificaciones

### Ronda 1 — 2026-11-07

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿Qué campos cambia el `PUT`? | A) Solo el tope · B) Tope y categoría · C) Todo | A. Solo el tope; para otro periodo se crea otro presupuesto. | HU-03, CA-13, CA-37, RN-13 |
| C-02 | ¿Se permiten meses pasados o muy futuros? | A) Sin restricción · B) Mes en curso y futuros · C) Mes en curso y siguiente | A. Sin restricción; solo mes 1–12 y año de 4 dígitos. | HU-02, CA-09, CA-38, RN-14 |
| C-03 | ¿Se sugiere si el mes tiene presupuestos de solo algunas categorías? | A) No, lista vacía · B) Sí, las faltantes | A. Se sugiere solo si el mes no tiene ninguna fila. | HU-06, CA-27, RN-16 |
| C-04 | ¿La confirmación es todo o nada? | A) Todo o nada · B) Crear las válidas | A. Todo o nada. | HU-07, CA-33, CA-34, RN-11 |
| C-05 | ¿Qué se hace con una categoría ya no visible en la sugerencia? | A) Se omite · B) Se incluye | A. Se omite. | HU-06, RN-16 |
| C-06 | ¿Cómo responde la ejecución de un mes? | A) Lista simple · B) Objeto con totales | A. Lista simple; los totales los aporta `reports`. | HU-05, RN-17 |
| C-07 | ¿Cómo se devuelve el porcentaje? | A) 2 decimales sin tope · B) Entero · C) Tope en 100 | A. 2 decimales, sin tope. | HU-04, CA-17, CA-19, RN-15 |

**Cambios aplicados a la spec**

- CA-37 y CA-38 agregados; CA-09 y CA-17 precisados.
- RN-13 a RN-17 agregadas; RN-11 ahora cita C-04.
- Preguntas abiertas resueltas; estado `Clarificada`.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- `prd.md` y `conventions.md`: listar también la ruta de ejecución mensual y la de sugerencia bajo `/rest/budgets` (hoy solo figura `/rest/budgets/{id}/execution`).

### Ronda 2 — 2026-11-07

Surgieron durante `budgets T03`, al implementar la ejecución mensual.

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-08 | ¿En qué orden se devuelve la ejecución de un mes? | A) Por nombre de categoría · B) Por porcentaje de avance · C) Por id | A. Por nombre de categoría, igual que el listado dentro de un mes; la sugerencia sigue el mismo orden. | HU-05, HU-06, CA-23, RN-17 |
| C-09 | Si solo llega uno de `month` y `year`, ¿qué se hace? | A) Completar lo que falta con el valor en curso · B) Ignorar ambos y usar el mes en curso · C) Responder `400` | A. Cada parámetro ausente toma el valor actual. | HU-05, HU-06, CA-25, RN-17 |
| C-10 | Al confirmar la sugerencia, ¿se aceptan categorías que no estaban en el mes anterior? | A) Cualquier categoría de gasto visible · B) Solo las de la sugerencia | A. La confirmación es una creación en bloque; no se compara con el mes anterior. | HU-07, CA-39, RN-18 |

**Cambios aplicados a la spec**

- CA-25 reescrito para cubrir el caso de un solo parámetro.
- RN-17 precisa el orden por nombre de categoría.
- CA-39 y RN-18 agregados (C-10).
- C-08 se extiende a la sugerencia: también va ordenada por nombre de categoría. Confirmado por el responsable el 2026-11-08.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- Ninguno.
