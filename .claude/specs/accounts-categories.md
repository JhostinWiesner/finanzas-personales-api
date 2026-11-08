# Spec: Cuentas financieras y categorías

| Campo | Valor |
|-------|-------|
| Slug | `accounts-categories` |
| Módulo | M2 |
| Responsable | A — Jhostin |
| Estado | Implementado |
| Última actualización | 2026-11-07 |
| Fuentes | `docs/modelo_datos.md` §Convenciones generales, §M2 (fórmula del saldo, RF13) y §M6 (aportes activos); `.claude/memory/prd.md`; `.claude/memory/conventions.md`; `.claude/memory/architecture.md`; entidades `FinancialAccountType`, `FinancialAccount` y `Category`; spec de `transactions`; indicaciones de la persona en la petición |

## 1. Contexto y objetivo

Una persona de la comunidad Icesi necesita registrar dónde tiene su dinero (efectivo, cuenta bancaria, billetera digital), ver cuánto tiene en cada lugar y clasificar sus ingresos y gastos con categorías. Este feature le da al frontend en React lo necesario para gestionar los tipos de cuenta (catálogo del administrador), las cuentas financieras de cada persona, el saldo calculado de cada cuenta y las categorías, tanto las predefinidas (globales) como las propias.

Los movimientos (`transactions`) y los aportes a planes de ahorro (`savings-plans`) ya usan cuentas y categorías: validan que la cuenta sea del usuario y que la categoría sea global o propia. Este feature no cambia esa forma de validar; la reutiliza y completa el módulo con su gestión y con el saldo.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| USER | `FINANCE_READ` | Consultar los tipos de cuenta, sus propias cuentas y su saldo, y las categorías globales y las propias. |
| USER | `FINANCE_WRITE` | Crear, actualizar y eliminar sus propias cuentas y sus propias categorías. |
| ADMIN | `FINANCE_READ` | Lo mismo que USER para lectura. Ser ADMIN no da acceso a las cuentas ni a las categorías propias de otras personas. |
| ADMIN | rol `ADMIN` | Crear, actualizar y eliminar tipos de cuenta y categorías globales. |

## 3. Historias de usuario

Todas las rutas van bajo `/rest`.

### HU-01: Consultar los tipos de cuenta
Como USER quiero listar y consultar los tipos de cuenta para elegir de qué tipo es cada una de mis cuentas.

**Criterios de aceptación**

- **CA-01** — Dado un usuario con `FINANCE_READ`, cuando lista los tipos de cuenta, entonces recibe `200` con todos los tipos del catálogo.
- **CA-02** — Dado un tipo existente, cuando lo consulta por id, entonces recibe `200` con su id y su nombre.
- **CA-03** — Dado un id inexistente, cuando lo consulta, entonces recibe `404`. *(recurso inexistente)*
- **CA-04** — Dado una petición sin token válido, cuando consulta tipos de cuenta, entonces recibe `401`. *(sin autenticación)*
- **CA-05** — Dado un usuario sin `FINANCE_READ`, cuando consulta tipos de cuenta, entonces recibe `403`. *(sin permiso)*

### HU-02: Administrar los tipos de cuenta
Como ADMIN quiero crear, actualizar y eliminar tipos de cuenta para mantener el catálogo al día.

**Criterios de aceptación**

- **CA-06** — Dado un ADMIN y un nombre válido y no repetido, cuando crea un tipo de cuenta, entonces recibe `201` con el header `Location` y el tipo creado.
- **CA-07** — Dado un nombre ausente, en blanco o de más de 50 caracteres, cuando crea o actualiza un tipo, entonces recibe `400` con el error del campo. *(validación)*
- **CA-08** — Dado un nombre que ya existe en otro tipo, cuando crea o actualiza un tipo, entonces recibe `409` y el catálogo no cambia. *(duplicado)*
- **CA-09** — Dado un tipo existente y un nombre válido, cuando el ADMIN lo actualiza, entonces recibe `200` con el nombre nuevo, y las cuentas de ese tipo siguen asociadas a él.
- **CA-10** — Dado un tipo sin cuentas asociadas, cuando el ADMIN lo elimina, entonces recibe `204`.
- **CA-11** — Dado un tipo con una o más cuentas asociadas (de cualquier usuario), cuando el ADMIN lo elimina, entonces recibe `409` y el tipo y sus cuentas no cambian. *(con dependientes)*
- **CA-12** — Dado un id inexistente, cuando el ADMIN lo actualiza o lo elimina, entonces recibe `404`.
- **CA-13** — Dado un usuario sin el rol ADMIN, cuando crea, actualiza o elimina un tipo de cuenta, entonces recibe `403`. *(sin permiso)*

### HU-03: Consultar mis cuentas
Como USER quiero listar y consultar mis cuentas financieras para saber dónde tengo mi dinero.

**Criterios de aceptación**

- **CA-14** — Dado un usuario con `FINANCE_READ` y cuentas propias, cuando las lista, entonces recibe `200` con una lista que contiene solo las suyas, incluidas las archivadas.
- **CA-15** — Dado un usuario con cuentas activas y archivadas, cuando lista filtrando por estado, entonces recibe solo las que tienen ese estado.
- **CA-16** — Dado una cuenta propia, cuando la consulta por id, entonces recibe `200` con su nombre, su saldo inicial, su estado y su tipo con id y nombre.
- **CA-17** — Dado una cuenta de otro usuario o inexistente, cuando la consulta por id, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-18** — Dado una petición sin token válido, cuando consulta cuentas, entonces recibe `401`. *(sin autenticación)*
- **CA-19** — Dado un usuario sin `FINANCE_READ`, cuando consulta cuentas, entonces recibe `403`. *(sin permiso)*

### HU-04: Crear una cuenta
Como USER quiero crear una cuenta financiera con su saldo inicial para empezar a registrar mis movimientos en ella.

**Criterios de aceptación**

- **CA-20** — Dado un usuario con `FINANCE_WRITE`, un tipo existente, un nombre y un saldo inicial válidos, cuando crea la cuenta, entonces recibe `201` con el header `Location` y la cuenta creada, que le pertenece y queda activa (`A`).
- **CA-21** — Dado un saldo inicial de `0`, cuando crea la cuenta, entonces se acepta.
- **CA-22** — Dado un saldo inicial ausente, negativo o con más de 2 decimales, o un nombre ausente, en blanco o de más de 100 caracteres, o un tipo ausente, cuando crea la cuenta, entonces recibe `400` con el error de cada campo y no se crea nada. *(validación)*
- **CA-23** — Dado un tipo de cuenta inexistente, cuando crea la cuenta, entonces recibe `404`.
- **CA-24** — Dado un usuario sin `FINANCE_WRITE`, cuando crea una cuenta, entonces recibe `403`. *(sin permiso)*

### HU-05: Actualizar, archivar o eliminar una cuenta
Como USER quiero corregir, archivar o eliminar una cuenta para mantener ordenadas mis cuentas.

**Criterios de aceptación**

- **CA-25** — Dado una cuenta propia, cuando la actualiza con datos válidos, entonces recibe `200` con los datos actualizados. Puede cambiar nombre, tipo y estado (archivar `R` o reactivar `A`), también si la cuenta está archivada.
- **CA-26** — Dado una cuenta con movimientos o aportes, cuando se actualiza, entonces su saldo inicial sigue siendo el que tenía al crearse. *(`initial_balance` nunca cambia)*
- **CA-27** — Dado datos inválidos, cuando actualiza una cuenta, entonces recibe `400` y la cuenta no cambia. *(validación)*
- **CA-28** — Dado un tipo de cuenta inexistente, cuando actualiza la cuenta, entonces recibe `404` y la cuenta no cambia.
- **CA-29** — Dado una cuenta de otro usuario o inexistente, cuando la actualiza o la elimina, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-30** — Dado una cuenta propia sin movimientos, recurrentes ni aportes (activos o retirados), cuando la elimina, entonces recibe `204` y la cuenta deja de existir.
- **CA-61** — Dado una cuenta propia con al menos un movimiento, un recurrente o un aporte, cuando la elimina, entonces recibe `409` con un mensaje que sugiere archivarla, y la cuenta y su historial no cambian. *(con dependientes)*
- **CA-62** — Dado el request de actualización con un `initialBalance`, cuando actualiza la cuenta, entonces el valor se ignora y el saldo inicial no cambia.
- **CA-31** — Dado un usuario sin `FINANCE_WRITE`, cuando actualiza o elimina una cuenta, entonces recibe `403`. *(sin permiso)*

### HU-06: Consultar el saldo de una cuenta
Como USER quiero ver el saldo actual de una cuenta, con cómo se compone, para saber cuánto dinero tengo realmente en ella.

**Criterios de aceptación**

- **CA-32** — Dado una cuenta propia con saldo inicial, movimientos y aportes activos, cuando consulta su saldo, entonces recibe `200` con el saldo inicial, el neto de movimientos, el total de aportes activos y el saldo actual, que es saldo inicial + neto de movimientos − aportes activos.
- **CA-33** — Dado una cuenta sin movimientos ni aportes, cuando consulta su saldo, entonces el neto de movimientos y los aportes activos son `0` y el saldo actual es igual al saldo inicial.
- **CA-34** — Dado más gastos que ingresos y aportes que superan lo disponible, cuando consulta el saldo, entonces el saldo actual puede ser negativo y se devuelve tal cual.
- **CA-35** — Dado un aporte retirado (`R`) o un recurrente sin confirmar, cuando consulta el saldo, entonces no se incluyen.
- **CA-36** — Dado movimientos o aportes en otras cuentas, cuando consulta el saldo de una cuenta, entonces no se incluyen.
- **CA-37** — Dado una cuenta archivada propia, cuando consulta su saldo, entonces recibe `200`.
- **CA-38** — Dado que se registra, edita o elimina un movimiento, o se retira un aporte, cuando se consulta el saldo de nuevo, entonces refleja el cambio sin ninguna otra acción. *(el saldo no se almacena)*
- **CA-39** — Dado una cuenta de otro usuario o inexistente, cuando consulta su saldo, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-40** — Dado un usuario sin `FINANCE_READ`, cuando consulta un saldo, entonces recibe `403`; y sin token válido, `401`. *(sin permiso / sin autenticación)*

### HU-07: Consultar las categorías
Como USER quiero ver las categorías predefinidas y las mías para clasificar mis movimientos.

**Criterios de aceptación**

- **CA-41** — Dado un usuario con `FINANCE_READ`, cuando lista las categorías, entonces recibe `200` con las globales y las propias, y ninguna propia de otro usuario.
- **CA-42** — Dado un filtro por tipo (`I` o `G`), cuando lista las categorías, entonces recibe solo las de ese tipo.
- **CA-43** — Dado una categoría global o propia, cuando la consulta por id, entonces recibe `200` con su nombre, su tipo y si es global o propia.
- **CA-44** — Dado una categoría propia de otro usuario o inexistente, cuando la consulta por id, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-45** — Dado una petición sin token válido, `401`; dado un usuario sin `FINANCE_READ`, `403`. *(sin autenticación / sin permiso)*

### HU-08: Gestionar mis categorías
Como USER quiero crear, actualizar y eliminar mis propias categorías para clasificar mis movimientos a mi manera.

**Criterios de aceptación**

- **CA-46** — Dado un USER con `FINANCE_WRITE`, un nombre y un tipo válidos, cuando crea una categoría, entonces recibe `201` con el header `Location` y la categoría creada, que le pertenece (propia).
- **CA-47** — Dado un nombre ausente, en blanco o de más de 100 caracteres, o un tipo fuera de `I` y `G`, cuando crea o actualiza una categoría, entonces recibe `400` con el error de cada campo. *(validación)*
- **CA-48** — Dado un usuario que ya tiene una categoría propia con ese nombre, cuando crea otra o renombra una con ese nombre, entonces recibe `409` y no cambia nada. *(duplicado; ver también CA-63)*
- **CA-49** — Dado una categoría propia sin movimientos, recurrentes ni presupuestos, cuando la actualiza con datos válidos, entonces recibe `200` con los datos actualizados; puede cambiar su nombre y su tipo (`I` / `G`).
- **CA-50** — Dado una categoría propia sin movimientos, recurrentes ni presupuestos, cuando la elimina, entonces recibe `204`.
- **CA-51** — Dado una categoría propia con al menos un movimiento, un recurrente o un presupuesto, cuando la actualiza o la elimina, entonces recibe `409` con un mensaje claro y la categoría no cambia. *(RF13)*
- **CA-52** — Dado una categoría propia de otro usuario o inexistente, cuando la actualiza o la elimina, entonces recibe `404`. *(recurso de otro usuario)*
- **CA-53** — Dado una categoría global, cuando un USER intenta actualizarla o eliminarla, entonces recibe `403` y la categoría no cambia. *(sin permiso)*
- **CA-63** — Dado un USER que intenta crear o renombrar una categoría propia con el nombre de una global, o con el de otra propia suya, cuando se procesa, entonces recibe `409` y no cambia nada. La comparación ignora mayúsculas y espacios en los extremos (`transporte` equivale a ` Transporte `). *(duplicado)*
- **CA-54** — Dado un usuario sin `FINANCE_WRITE`, cuando crea, actualiza o elimina una categoría, entonces recibe `403`. *(sin permiso)*

### HU-09: Administrar las categorías globales
Como ADMIN quiero crear, actualizar y eliminar las categorías predefinidas para que todas las personas dispongan de un conjunto base.

**Criterios de aceptación**

- **CA-55** — Dado un ADMIN, un nombre y un tipo válidos, cuando crea una categoría con `global: true`, entonces recibe `201` con el header `Location` y una categoría sin propietario, visible para todos los usuarios.
- **CA-65** — Dado un usuario sin el rol ADMIN, cuando crea una categoría con `global: true`, entonces recibe `403` y no se crea nada. *(sin permiso)*
- **CA-66** — Dado una cuenta con los roles ADMIN y USER, cuando crea una categoría sin `global` o con `global: false`, entonces la categoría es propia; y con `global: true`, es global. El rol no decide por sí solo.
- **CA-56** — Dado una categoría global con el mismo nombre (ignorando mayúsculas y espacios en los extremos), cuando el ADMIN crea otra global o renombra una con ese nombre, entonces recibe `409` y no cambia nada. *(duplicado; validado en el servicio porque la restricción única no cubre los `NULL`)*
- **CA-64** — Dado que un USER ya tiene una categoría propia con cierto nombre, cuando el ADMIN crea una global con ese nombre, entonces recibe `201`: la unicidad entre globales no considera las propias de los usuarios (C-05).
- **CA-57** — Dado una categoría global sin movimientos, recurrentes ni presupuestos de ninguna persona, cuando el ADMIN la actualiza, entonces recibe `200`; y cuando la elimina, `204`.
- **CA-58** — Dado una categoría global usada por al menos un movimiento, recurrente o presupuesto de cualquier usuario, cuando el ADMIN la actualiza o la elimina, entonces recibe `409` y la categoría no cambia. *(RF13)*
- **CA-59** — Dado una categoría propia de otro usuario, cuando un ADMIN la actualiza o la elimina, entonces recibe `404`. *(el ADMIN no administra datos propios de otras personas)*
- **CA-60** — Dado datos inválidos, cuando el ADMIN crea o actualiza una global, entonces recibe `400`. *(validación)*

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Toda operación sobre cuentas se limita a las del usuario autenticado, identificado por el token. Una cuenta ajena responde `404`. | `architecture.md` §Pertenencia de datos; `conventions.md` §Errores |
| RN-02 | La API nunca recibe un identificador del usuario ni del propietario; salen del token. | `conventions.md` §JSON |
| RN-03 | Los tipos de cuenta son un catálogo global: cualquier usuario con `FINANCE_READ` lo lee; solo un ADMIN lo escribe. | `prd.md` §Usuarios; `conventions.md` §Autorización |
| RN-04 | El nombre de un tipo de cuenta es único. | Modelo (`financial_account_types.name`) |
| RN-05 | No se elimina un tipo de cuenta que tenga cuentas asociadas, de cualquier usuario: responde `409`. | Petición de la persona; `conventions.md` §Verbos y códigos |
| RN-06 | `initial_balance` es obligatorio, mayor o igual a cero, con máximo 2 decimales, y no cambia nunca después de crear la cuenta. | `docs/modelo_datos.md` §Convenciones generales y §M2 |
| RN-07 | El estado de una cuenta es `A` (activa) o `R` (archivada). | `conventions.md` §Códigos de estado del dominio |
| RN-08 | Una cuenta archivada se sigue consultando, y su saldo también. Los movimientos y recurrentes sobre ella ya están restringidos por `transactions`. | Spec `transactions` (RN-15, RN-21) |
| RN-09 | El saldo actual de una cuenta es `initial_balance + suma con signo de sus movimientos − suma de sus aportes activos`. Nunca se almacena, y se pide siempre a un único servicio de saldo. | `docs/modelo_datos.md` §M2 y obs. 4; `conventions.md` §Código Java |
| RN-10 | El monto de un movimiento suma si su categoría es de ingreso y resta si es de gasto. Los aportes retirados (`R`) y los recurrentes sin confirmar no cuentan. | `docs/modelo_datos.md` §M2, §M3 y §M6 |
| RN-11 | Una categoría es global (sin propietario) o propia (con propietario). El listado devuelve las globales y las propias del usuario, nunca las propias de otros. | `docs/modelo_datos.md` §M2 y obs. 8 |
| RN-12 | El tipo de una categoría es `I` (ingreso) o `G` (gasto). | `conventions.md` §Códigos de estado del dominio |
| RN-13 | Un USER solo crea, actualiza y elimina sus categorías propias. Las globales solo las administra un ADMIN; un USER que intenta cambiar una global recibe `403`. | Petición de la persona; `conventions.md` §Autorización; C-03, C-04 |
| RN-14 | Una categoría (propia o global) con movimientos, recurrentes o presupuestos asociados no se edita ni se elimina: responde `409`. Para una global se cuentan los de cualquier usuario. | RF13; petición de la persona (amplía el modelo, que menciona solo movimientos) |
| RN-15 | El nombre de una categoría propia es único entre las propias del mismo usuario y no puede coincidir con el de una global. | Modelo (`uq_categories_account_name`); C-05 |
| RN-16 | El nombre de una categoría global es único entre las globales. Se valida en el servicio, porque la restricción única no cubre los `NULL`. Una global nueva no se compara con las propias de los usuarios. | Petición de la persona; `docs/modelo_datos.md` §M2; C-05 |
| RN-17 | Una categoría de otro usuario es inexistente para quien la consulta o intenta cambiarla: `404`. Esto incluye al ADMIN. | `architecture.md` §Pertenencia de datos |
| RN-18 | Los nombres tienen máximo 50 caracteres (tipo de cuenta) y 100 (cuenta y categoría). | Modelo (longitudes de columna) |
| RN-19 | Una cuenta puede tener varios roles (relación N:M). Al crear una categoría, el campo opcional `global` (por defecto `false`) decide si es propia o global; `global: true` exige el rol ADMIN. Para actualizar o eliminar, manda el propietario: una global solo la cambia un ADMIN; una propia, solo su dueño. | C-03 (revisada en la ronda 2) |
| RN-20 | Una cuenta nace activa (`A`). Su estado cambia solo al actualizarla, y una archivada se puede editar y reactivar. | C-02 |
| RN-21 | Al actualizar una cuenta se editan nombre, tipo y estado; `initial_balance` no forma parte de lo editable. | C-02; RN-06 |
| RN-22 | `DELETE` de una cuenta es físico y solo si no tiene movimientos, recurrentes ni aportes (activos o retirados); si los tiene, `409` y se archiva por `PUT`. | C-01 |
| RN-23 | La unicidad de nombres de tipos de cuenta y de categorías ignora mayúsculas y espacios al inicio y al final. El nombre de una cuenta no tiene que ser único. | C-06, C-07 |
| RN-24 | El tipo (`I` / `G`) de una categoría se puede cambiar al actualizarla; RN-14 ya impide hacerlo si tiene usos. | C-08 |

## 5. Datos calculados

| Dato | Definición | Dónde se usa |
|------|------------|--------------|
| Saldo inicial | El `initial_balance` guardado al crear la cuenta; no cambia. | HU-06 |
| Neto de movimientos | Suma de los movimientos de la cuenta con categoría de ingreso, menos la suma de los de gasto. Es `0` sin movimientos; puede ser negativo. (Ya lo ofrece `transactions`.) | HU-06 |
| Aportes activos | Suma de los aportes de la cuenta a planes de ahorro con estado `A`. Es `0` sin aportes. (Ya lo ofrece `savings-plans`.) | HU-06 |
| Saldo actual | Saldo inicial + neto de movimientos − aportes activos. | HU-06 |

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| `GET /account-types` | Listar el catálogo de tipos de cuenta. | HU-01 |
| `GET /account-types/{id}` | Consultar un tipo. | HU-01 |
| `POST /account-types` | Crear un tipo (ADMIN). | HU-02 |
| `PUT /account-types/{id}` | Actualizar un tipo (ADMIN). | HU-02 |
| `DELETE /account-types/{id}` | Eliminar un tipo sin cuentas (ADMIN). | HU-02 |
| `GET /accounts` | Listar cuentas propias, con filtro opcional por estado. | HU-03 |
| `GET /accounts/{id}` | Consultar una cuenta propia. | HU-03 |
| `POST /accounts` | Crear una cuenta. | HU-04 |
| `PUT /accounts/{id}` | Actualizar una cuenta (nunca el saldo inicial). | HU-05 |
| `DELETE /accounts/{id}` | Eliminar una cuenta sin historial (`409` si lo tiene; se archiva por `PUT`). | HU-05 |
| `GET /accounts/{id}/balance` | Consultar el saldo y su composición. | HU-06 |
| `GET /categories` | Listar globales y propias, con filtro opcional por tipo. | HU-07 |
| `GET /categories/{id}` | Consultar una categoría visible. | HU-07 |
| `POST /categories` | Crear una categoría propia, o global con `global: true` (solo ADMIN). | HU-08, HU-09 |
| `PUT /categories/{id}` | Actualizar una categoría propia o global. | HU-08, HU-09 |
| `DELETE /categories/{id}` | Eliminar una categoría propia o global. | HU-08, HU-09 |

## 7. Dependencias

- **Necesita de:**
  - `transactions` — la suma con signo por cuenta, ya implementada, y los movimientos y recurrentes que impiden editar o eliminar una categoría.
  - `savings-plans` — la suma de aportes activos por cuenta, ya implementada.
  - `budgets` — solo la entidad y el repositorio de presupuestos, que ya existen: los presupuestos impiden editar o eliminar una categoría (RF13) desde ya, sin esperar al feature (C-09).
  - `rest-foundation` y `auth-jwt` — cadena `/rest/**`, manejo de errores, usuario autenticado, `401` y `403`.
- **Ofrece a:**
  - `transactions` y `savings-plans` — cuentas y categorías con la pertenencia que ya validan (cuenta del usuario; categoría global o propia). Se reutilizan las consultas existentes que ellos usan; no se reemplazan.
  - `budgets` — categorías de tipo gasto para presupuestar.
  - `reports` — el saldo de cada cuenta.

## 8. Fuera de alcance

- Crear, editar o eliminar movimientos y aportes: son de `transactions` y `savings-plans`.
- Transferencias entre cuentas.
- Convertir una categoría propia en global, o mover movimientos de una categoría a otra para poder eliminarla.
- Moneda por cuenta: la moneda es la del usuario (`user_settings`).
- Cambios en las entidades o en las tablas.
- Las anotaciones de Swagger de estos controladores: se difieren al feature `rest-docs`.
- Paginación: los listados devuelven una lista, como dicta `conventions.md`.

## 9. Preguntas abiertas

- Ninguna.

## 10. Clarificaciones

### Ronda 1 — 2026-11-07

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿Qué hace `DELETE /accounts/{id}`? (P1) | A) Físico si no tiene historial, `409` si lo tiene · B) Siempre archiva · C) Borra si está vacía y archiva si tiene historial | A. Archivar se hace por `PUT`. | HU-05, CA-30, CA-61, RN-22 |
| C-02 | ¿Estado inicial y campos editables de la cuenta? (P2) | A) Nace `A`; `PUT` edita nombre, tipo y estado, también archivada · B) El estado lo indica la persona al crear · C) Archivada inmutable salvo reactivar | A. `initialBalance` no es editable y se ignora si llega. | HU-04, HU-05, CA-20, CA-25, CA-62, RN-20, RN-21 |
| C-03 | ¿Cómo se distingue una categoría global de una propia al crear? (P3) | A) Campo `global` del request · B) Todo lo del ADMIN es global · C) Ruta aparte | B en la ronda 1 (el rol decidía). **Revisada en la ronda 2**: queda A, porque una cuenta puede tener varios roles y la API los carga todos. | HU-08, HU-09, CA-55, CA-65, CA-66, RN-19 |
| C-04 | ¿Qué responde si un USER intenta cambiar una categoría global? (P4) | A) `403` · B) `404` | A. `403`. | CA-53, RN-13 |
| C-05 | ¿Una propia puede repetir el nombre de una global? (P5) | A) No, `409` · B) Sí, unicidad por separado | A. Se rechaza al crear o renombrar una propia. Una global nueva no se compara con las propias de los usuarios (consecuencia aceptada). | CA-63, CA-64, RN-15, RN-16 |
| C-06 | ¿La unicidad de nombres distingue mayúsculas y espacios? (P6) | A) Se ignoran · B) Comparación exacta | A. Aplica a tipos de cuenta y categorías. | CA-56, CA-63, RN-23 |
| C-07 | ¿Nombre de cuenta único por usuario? (P6b) | A) No exigir · B) Único por usuario | A. Como el modelo. | RN-23 |
| C-08 | ¿Se puede cambiar el tipo (`I` / `G`) de una categoría sin usos? (P7) | A) Sí · B) No | A. RF13 ya bloquea si tiene usos. | CA-49, RN-24 |
| C-09 | ¿RF13 valida ya contra presupuestos? (P7, primera parte) | A) Ya · B) Esperar a `budgets` | A, sin pregunta: `Budget` y `IBudgetRepository` ya existen. | §7, CA-51, CA-58, RN-14 |

**Cambios aplicados a la spec**

- CA-20, CA-25, CA-30, CA-46, CA-48, CA-49, CA-53, CA-55 y CA-56 ajustados; CA-61 a CA-64 agregados.
- RN-13, RN-15 y RN-16 ajustadas; RN-19 a RN-24 agregadas.
- §6 y §7 actualizadas; P1 a P7 resueltas y estado `Clarificada`.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- Ninguno para `prd.md` (la propuesta de la ronda 1 sobre roles excluyentes queda descartada).
- `docs/modelo_datos.md` §M2, RF13: ampliar la regla a recurrentes y presupuestos, y documentar que la unicidad de categorías globales se valida en el servicio.
