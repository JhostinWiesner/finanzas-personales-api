# Finanzas Personales — Universidad Icesi
## Documentación del modelo de datos relacional

Este documento explica las decisiones de diseño detrás del modelo, además de las reglas de negocio que **no quedan reforzadas por la base de datos** y que deben implementarse en la capa de servicio de Spring Boot. Los nombres de tablas y columnas son los reales del código (en inglés); las explicaciones están en español.

> **Nota sobre el motor de base de datos:** el esquema lo genera Hibernate a partir de las entidades JPA (H2 en el perfil `dev`, PostgreSQL en `prod`). El diagrama de `docs/modelo_relacional.pdf` se genera aparte desde Oracle Data Modeler. Por eso el modelo evita triggers: cualquier regla que en un entorno "puro SQL" resolveríamos con un trigger, aquí queda explícitamente marcada como responsabilidad del código Java.

---

## Convenciones generales

- Todos los campos de estado usan códigos cortos (`CHAR(1)` o similar) en vez de texto libre, para mantener consistencia e integridad.
- **Ningún dato derivable se almacena.** Saldos, montos consumidos, porcentajes de avance, etc. siempre se calculan con consultas (`SUM`, `JOIN`) sobre las tablas base. Esto evita que un valor "se desincronice" si alguien olvida actualizarlo tras un INSERT/UPDATE/DELETE. La contrapartida es que algunas consultas de reporte son un poco más elaboradas — se considera un costo aceptable frente al riesgo de inconsistencia, dado el volumen de datos esperado (uso de un estudiante, no un sistema masivo).
- Las tablas con nombres que podían confundirse (cuenta de acceso vs. cuenta financiera) se nombran explícitamente: **`access_accounts`** (login) y **`financial_accounts`** (dinero).
- **Los montos siempre son positivos y con 2 decimales** (`DECIMAL(14,2)`). El signo de un movimiento lo da `categories.type` (`'I'` ingreso suma, `'G'` gasto resta), nunca el número. Se refuerza en dos niveles:
  - Bean Validation en la entidad (`@Positive`, o `@PositiveOrZero` para `initial_balance`).
  - Un `CHECK` en la base de datos, con nombre `ck_<tabla>_<columna>_positive`:

    | Tabla | Columna | Restricción |
    |---|---|---|
    | `transactions` | `amount` | `ck_transactions_amount_positive` (`amount > 0`) |
    | `recurring_transactions` | `amount` | `ck_recurring_transactions_amount_positive` |
    | `budgets` | `cap_amount` | `ck_budgets_cap_amount_positive` |
    | `debts` | `total_amount` | `ck_debts_total_amount_positive` |
    | `debt_payments` | `amount` | `ck_debt_payments_amount_positive` |
    | `plan_contributions` | `amount` | `ck_plan_contributions_amount_positive` |
    | `savings_plans` | `target_amount` | `ck_savings_plans_target_amount_positive` |
    | `plan_participants` | `individual_goal` | `ck_plan_participants_individual_goal_positive` (nullable: el `CHECK` ignora `NULL`) |
    | `financial_accounts` | `initial_balance` | `ck_financial_accounts_initial_balance_positive` (`initial_balance >= 0`) |

---

## Módulo 1 — Cuentas de acceso, roles y permisos

**Tablas:** `access_accounts`, `user_settings`, `academic_programs`, `currencies`, `roles`, `permissions`, `role_permissions`, `access_account_roles`

- `access_accounts` es la **superclase**: guarda lo que toda cuenta necesita para autenticarse (correo, contraseña, nombre, foto), sin importar si es administrador o usuario. La URL de la foto (`photo`) admite hasta 1024 caracteres.
- `user_settings` es la **subclase** (relación 1:1 vía `access_account_id` como PK y FK a la vez, con `@MapsId`): solo existe una fila aquí para cuentas con rol "USER" (estudiante/colaborador), y guarda la configuración que un administrador no necesita (`academic_program_id`, `currency_code`). Una cuenta de administrador simplemente no tiene fila en esta tabla. Se llama `user_settings` (y no "perfil") porque guarda preferencias de configuración.
- `academic_programs` es un **catálogo** (`id`, `name` único). Normaliza lo que antes era un texto libre repetido en cada perfil: ahora `user_settings.academic_program_id` es una FK **nullable** (no todo usuario es estudiante) hacia este catálogo.
- `currencies` es un **catálogo con llave natural**: la PK es el código ISO 4217 (`code`, p. ej. `COP`, `USD`, `EUR`), más `name` y `symbol`. Se usa el código como llave en lugar de un id autogenerado porque ya es corto (3 caracteres), único, estable e inmutable por estándar internacional, y hace legibles las filas de `user_settings` (`currency_code = 'COP'`) sin necesidad de `JOIN`. `user_settings.currency_code` es una FK obligatoria; por defecto `COP`.
- `roles` y `permissions` son catálogos administrables (no `ENUM` fijo), porque el enunciado permite crearlos/editarlos/eliminarlos dinámicamente (RF2–RF4).
- `role_permissions` y `access_account_roles` son tablas de relación N:M.
- Semilla de permisos por rol: `USER` tiene `FINANCE_READ`, `FINANCE_WRITE` y `SAVINGS_MANAGE`. `ADMIN` tiene `USER_READ`, `USER_WRITE`, `ROLES_READ`, `ROLES_WRITE`, `PERMISSIONS_WRITE` y `CATALOG_ADMIN` (categorías globales y lectura de tipos de cuenta); no tiene los de finanzas ni ahorro. Un ADMIN que conserva el rol `USER` los hereda. Decidido en `.claude/specs/backend-admin-permissions.md`; sin cambios de tablas ni columnas.

**Validaciones que quedan para la aplicación:**
- El dominio del correo debe ser `u.icesi.edu.co` o `icesi.edu.co` (RF9) — no se puede forzar con `CHECK` de forma robusta (habría que validar formato de correo completo), se valida en el backend.
- Las cuentas de administrador solo las puede crear otro administrador (RF6) — es una regla de autorización, no de estructura.
- Restringir el acceso a los módulos de administración solo al rol Administrador (RF8) — se resuelve con el sistema de permisos ya modelado, verificado en cada endpoint.
- Un programa académico o una moneda inexistentes se rechazan en el servicio con un `EntityNotFoundException` (mensaje en español). Los catálogos `academic_programs` y `currencies` son de solo lectura desde la aplicación (se cargan con `data.sql`).

---

## Módulo 2 — Cuentas financieras y categorías

**Tablas:** `financial_account_types`, `financial_accounts`, `categories`

- `financial_account_types` es catálogo administrable (efectivo, cuenta bancaria, billetera digital, y lo que el admin agregue después).
- La unicidad del nombre entre las categorías globales (`access_account_id = NULL`) **no** la cubre la restricción única (los `NULL` no se comparan), así que la valida el servicio, sin distinguir mayúsculas ni espacios en los extremos. Una propia tampoco puede llamarse como una global; una global nueva no se compara con las propias de los usuarios.
- `categories` usa **un solo esquema con dueño opcional**: `access_account_id = NULL` significa categoría predefinida por el admin (**compartida** por todos los usuarios); con valor, es una categoría propia del usuario. Esto evita tener dos tablas separadas (predefinidas / de usuario) que complicarían las FKs desde `transactions` y `budgets`. Restricción única `uq_categories_account_name (access_account_id, name)`: un usuario no puede repetir el nombre de una categoría propia.
- **El saldo de una cuenta financiera no se almacena.** Se calcula como:
  ```
  saldo_actual = initial_balance
               + SUM(transactions.amount, con signo según categories.type)
               - SUM(plan_contributions.amount hechos desde esa cuenta, status = 'A')
  ```
  Como es una fórmula, cualquier INSERT/UPDATE/DELETE sobre `transactions` o `plan_contributions` queda reflejado automáticamente la próxima vez que se consulta — no requiere lógica adicional para mantenerlo sincronizado. `initial_balance` no cambia nunca.

**Validaciones que quedan para la aplicación:**
- Una categoría (propia o global) solo se puede editar/eliminar si no tiene **movimientos, recurrentes ni presupuestos** asociados (RF13). Para una global cuentan los usos de cualquier usuario. La FK `transactions.category_id` no tiene `ON DELETE CASCADE`, así que la base de datos ya impide el borrado si hay movimientos — pero conviene validar en la aplicación para dar un mensaje de error claro en vez de dejar que falle el `DELETE`.

---

## Módulo 3 — Movimientos y movimientos recurrentes

**Tablas:** `recurring_transactions`, `transactions`

- Son dos entidades **conceptualmente distintas** (no superclase/subclase): `recurring_transactions` es una plantilla/previsión, `transactions` es un registro real ya ocurrido. Comparten nombres de columna (`amount`, `description`) pero no representan el mismo hecho — por eso no se fusionan.
- **Categoría obligatoria en cada movimiento.** `transactions.category_id` es `NOT NULL`: cada movimiento es un registro inmutable de lo que pasó y **siempre guarda su propia categoría**. Cuando un movimiento nace de confirmar un recurrente, la categoría se **copia** de la plantilla en ese momento, y `transactions.recurring_transaction_id` queda solo como referencia opcional de origen.
  - Motivo: si el movimiento "heredara" la categoría del recurrente por `JOIN`, cambiar después la categoría del recurrente modificaría retroactivamente todos los movimientos pasados y los reportes históricos.
  - Ya no existe ningún `CHECK` de "exactamente una de dos rutas": las dos rutas (manual y generado desde un recurrente) tienen categoría.
- **Un movimiento recurrente no afecta el saldo por sí solo.** Solo cuando se confirma (se inserta una fila real en `transactions`) se refleja en el cálculo de saldo.
- `transactions.receipt_image` admite hasta 1024 caracteres (URL o ruta de la imagen de soporte).
- Índice `idx_transactions_account_date (financial_account_id, date)`: acelera el cálculo del saldo y los reportes por rango de fechas.

**Validaciones que quedan para la aplicación:**
- La imagen de soporte (`receipt_image`) solo debería diligenciarse cuando el movimiento es un gasto (RF14). No se puede expresar con `CHECK` porque requeriría consultar el tipo de la categoría en otra tabla. Esta validación es una **regla pendiente para el futuro `TransactionService`**: hoy no existe ese servicio, por lo que todavía no está implementada.
- Al confirmar una ocurrencia de un recurrente, copiar la categoría de la plantilla a la nueva fila y actualizar `next_date` según la periodicidad (`frequency`) — es lógica de aplicación, no de la base de datos.

---

## Módulo 4 — Presupuestos

**Tabla:** `budgets`

- **Diseño con histórico:** un presupuesto por combinación `(access_account_id, category_id, budget_month, budget_year)`, garantizado por la restricción única `uq_budgets_account_category_period`. Cada mes es independiente, así que cambiar el tope en un mes no afecta el registro de meses anteriores ni futuros.
- El "consumido", "disponible" y "% de avance" (RF19) se calculan siempre contra el presupuesto del **mes en curso**, filtrando `transactions` por fecha:
```
  consumido = SUM(transactions.amount de esa categoría, del usuario, en el mes/año del presupuesto)
  disponible = cap_amount - consumido
```
  Como `transactions.date` guarda la fecha real de cada registro, y `budgets` también guarda su propio mes/año, se puede reconstruir el estado de cualquier mes pasado sin ambigüedad.

**Validaciones que quedan para la aplicación:**
- Un presupuesto solo debe poder crearse sobre una categoría de tipo gasto ('G'), nunca ingreso (RF18). No se puede forzar con `CHECK` (requeriría subconsulta a `categories`); se valida en el backend.
- La alerta de "tope superado o por superarse" (RF19) se calcula en el backend al consultar la ejecución (nivel `OK`, `NEAR` desde el 80 % del tope o `EXCEEDED` si lo supera, y el exceso sobre el tope), sin guardarse: no requiere ninguna columna ni tabla adicional. Detalle en la spec `review-transactions-budgets`.
- Si se quiere que el presupuesto de un mes se sugiera o copie automáticamente a partir del mes anterior, esa copia es una operación de la aplicación. Comportamiento sugerido: al detectar que el mes/año consultado no tiene ninguna fila en `budgets` para ese usuario, el backend consulta los presupuestos del mes anterior y se los presenta como **sugerencia editable** (no los inserta todavía); solo si el usuario confirma se hace el `INSERT` real con el mes/año actual. Así se evita crear presupuestos que el usuario no pidió explícitamente.

---

## Módulo 5 — Deudas

**Tablas:** `debts`, `debt_payments`

- `counterparty` es **texto libre**, no una FK a `access_accounts`. El enunciado aclara explícitamente que la plataforma "no es un sistema de cobro entre compañeros" y no gestiona ni reclama las deudas — es un registro unilateral de quien la crea, no una relación bidireccional entre dos cuentas.
- El saldo pendiente de una deuda tampoco se almacena:
  ```
  saldo_pendiente = debts.total_amount - SUM(debt_payments.amount de esa deuda)
  ```

**Validaciones que quedan para la aplicación:**
- Cerrar automáticamente la deuda (`status = 'C'`) cuando el saldo pendiente llegue a 0 (RF21) — se ejecuta en el servicio de Spring Boot cada vez que se registra un abono.
- Impedir que la suma de abonos supere `total_amount` — no se puede expresar con `CHECK` simple (requeriría subconsulta); se valida en el backend.

---

## Módulo 6 — Planes de ahorro (individuales y compartidos)

**Tablas:** `savings_plans`, `plan_participants`, `plan_contributions`

- `savings_plans.owner_id` es la FK hacia `access_accounts` que identifica a la **cuenta propietaria** del plan (quien lo crea y lo administra: RF30). Se nombra `owner_id` (y no `access_account_id`) para que quede claro que no es "una cuenta cualquiera" sino la dueña del plan; los demás miembros están en `plan_participants`.
- `is_shared` es solo una bandera informativa — **todo plan**, compartido o no, tiene siempre al menos una fila en `plan_participants` (el propietario, creada automáticamente al crear el plan con estado `'accepted'`). Esto unifica el modelo: no hay dos caminos distintos para aportar según si el plan es compartido.
- Restricción única `uq_plan_participants_plan_account (plan_id, access_account_id)`: una cuenta no puede estar dos veces en el mismo plan.
- `plan_contributions` apunta a `plan_participants`, **no directamente a `savings_plans`**. Esto hace estructuralmente imposible que alguien aporte a un plan sin antes haber sido invitado y haber aceptado (RF27) — la integridad referencial refuerza la regla de negocio, no depende solo de la validación en código.
- `individual_goal` es nullable (RF31: la meta individual es opcional, la asigna el propietario).
- Índice `idx_plan_contributions_account (financial_account_id)`: acelera el descuento de aportes en el saldo de cada cuenta financiera.
- El saldo de una cuenta financiera (Módulo 2) descuenta los aportes hechos desde ella — ver fórmula en el Módulo 2.
- `plan_contributions.status` ('A' activo / 'R' retirado): retirar un aporte (RF24) **no borra la fila**, la marca como retirado. Esto conserva el historial para auditoría y transparencia entre participantes de un plan compartido. Todos los cálculos de avance y de saldo de cuenta financiera deben filtrar `WHERE status = 'A'`:
```
  monto_acumulado_plan = SUM(amount) FROM plan_contributions WHERE ... AND status = 'A'
  saldo_actual (cuenta financiera) = initial_balance + SUM(transactions con signo) - SUM(plan_contributions.amount WHERE status = 'A')
```

**Validaciones que quedan para la aplicación:**
- Retirar un aporte es un `UPDATE ... SET status = 'R'`, no un `DELETE` — la aplicación debe usar siempre esta operación en vez de eliminar la fila.
- Un participante solo puede editar/eliminar sus **propios** aportes (RF29) — se valida comparando el usuario autenticado contra el dueño de la fila en `plan_participants`, no hay forma de expresarlo en la estructura relacional (la BD no sabe "quién pregunta").
- Solo el propietario (`owner_id`) puede retirar a otros participantes, cerrar o archivar el plan (RF30). Un participante aceptado puede retirarse voluntariamente de un plan activo por la ruta propia `participants/me/withdraw`; el propietario no puede retirarse. Se conservan sus aportes e historial (revisión solicitada por Juan José, 2026-11-09).
- Visibilidad: quien no sea participante no debe poder ver el plan ni sus aportes (RF32) — se resuelve filtrando siempre por `plan_participants` en las consultas del backend; la base de datos no impone esto por sí sola.
- El propietario cierra el plan manualmente cuando el acumulado de aportes activos alcanza la meta (RF30). Registrar un aporte no lo cierra automáticamente. Decisión aclarada por Juan José el 2026-11-05; ver `.claude/specs/savings-plans.md`, C-01.

---

## Módulo 7 — Reportes (RF33)

No agrega tablas nuevas. Cada elemento del panel de reportes se resuelve con consultas sobre las tablas anteriores:

| Elemento del reporte | Fuente de datos |
|---|---|
| Resumen del mes en curso | `transactions` (ingresos/gastos del mes) + `budgets` (estado) + `debts` (próximas a vencer) |
| Distribución de gastos por categoría | `transactions` agrupado por `category_id` (cada movimiento guarda su propia categoría) |
| Comparación ingresos vs. gastos por mes | `transactions` agrupado por mes y por `categories.type` |
| Evolución del ahorro acumulado | `plan_contributions` agrupado por fecha, vía `plan_participants` (se interpretó como aportes a planes de ahorro, no como balance general de ingresos−gastos) |

---

## Resumen de restricciones únicas e índices

| Tipo | Nombre | Tabla | Columnas |
|---|---|---|---|
| Única | `uq_budgets_account_category_period` | `budgets` | `access_account_id, category_id, budget_month, budget_year` |
| Única | `uq_plan_participants_plan_account` | `plan_participants` | `plan_id, access_account_id` |
| Única | `uq_categories_account_name` | `categories` | `access_account_id, name` |
| Única | (columna) | `academic_programs` | `name` |
| Única | (columna) | `access_accounts` | `email` |
| Índice | `idx_transactions_account_date` | `transactions` | `financial_account_id, date` |
| Índice | `idx_plan_contributions_account` | `plan_contributions` | `financial_account_id` |

---

## Resumen de reglas de negocio a implementar en Spring Boot (no reforzadas por la BD)

1. Validar que el correo de registro pertenezca al dominio institucional (`u.icesi.edu.co` o `icesi.edu.co`).
2. Solo un administrador puede crear otra cuenta de administrador.
3. Restringir endpoints de administración al rol Administrador.
4. No permitir editar/eliminar una categoría propia con movimientos asociados (mensaje amigable antes de que falle la FK).
5. La imagen de soporte en movimientos solo aplica a gastos (pendiente para el futuro `TransactionService`).
6. Al confirmar un recurrente: copiar su categoría al movimiento y actualizar `next_date`.
7. Un presupuesto solo se puede crear sobre categorías de tipo gasto.
8. Cerrar automáticamente una deuda cuando su saldo pendiente llegue a 0.
9. No permitir abonos que superen el saldo pendiente de una deuda.
10. Un participante solo puede editar/eliminar sus propios aportes a un plan.
11. Solo el propietario de un plan compartido puede retirar participantes, cerrarlo o archivarlo.
12. Filtrar siempre por participación al consultar planes de ahorro y sus aportes (control de visibilidad).

---

## Respuesta a las observaciones del profesor

Una entrada por cada viñeta de la sección "Consideraciones del profe" del `README.md`.

### 1. Mantener escritura del modelo e implementación en inglés
Todas las tablas, columnas, entidades, clases y código están en inglés (`access_accounts`, `financial_accounts`, `transactions`, `savings_plans`, `user_settings`, `owner_id`, etc.). Los mensajes que ve el usuario siguen en español, y esta documentación explica en español el modelo con los nombres reales en inglés.

### 2. La URL de la foto con `varchar(255)` puede quedarse corta
`access_accounts.photo` y `transactions.receipt_image` pasaron a `length = 1024`, suficiente para URLs largas (por ejemplo, URLs firmadas de almacenamiento en la nube).

### 3. `perfil_usuario` repite el mismo programa académico: normalizar y renombrar a configuración de usuario
- La tabla se renombró a **`user_settings`** (entidad `UserSettings`).
- El programa académico se normalizó en el catálogo **`academic_programs`**; `user_settings.academic_program_id` es una FK nullable (no todo usuario es estudiante).
- Aprovechando el mismo criterio, la moneda se normalizó en el catálogo **`currencies`**, con el código ISO 4217 como llave natural (`user_settings.currency_code`).
- Sobre ambos catálogos solo hay lectura desde la aplicación (`findAll` y `findById`/`findByCode`); no se hizo CRUD de administración.

### 4. Saldo en `financial_accounts`: actualizar 2 tablas por cada transacción
**Decisión: el saldo no se almacena.** `initial_balance` no cambia nunca y el saldo se calcula como:

```
saldo = initial_balance + SUM(movimientos con signo) - SUM(aportes activos)
```

Registrar un movimiento escribe en **una sola tabla** (`transactions`), así que no hay sobrecarga de escritura ni riesgo de que el saldo guardado y los movimientos queden desincronizados.

*Volumen esperado:* un estudiante muy activo registraría unos 10 movimientos diarios, es decir ≈ 3.600 movimientos al año por cuenta. Con el índice `idx_transactions_account_date (financial_account_id, date)` la suma recorre solo las filas de esa cuenta y toma milisegundos, incluso con varios años de historia.

*Alternativas si algún día crece:* (a) **cierres mensuales**: guardar un saldo de cierre por mes y sumar solo desde el último cierre; (b) **caché** del saldo en la aplicación, invalidada al registrar un movimiento; (c) **vista materializada** que precalcule los saldos y se refresque periódicamente. Ninguna es necesaria con el volumen actual.

### 5. ¿El monto puede ser negativo? ¿Puede tener decimales?
**Decisión: los montos siempre son positivos y con 2 decimales** (`DECIMAL(14,2)`). El signo de un movimiento lo da el tipo de su categoría (`'I'` suma, `'G'` resta), nunca el número. Se garantiza con `@Positive`/`@PositiveOrZero` (Bean Validation) y con `CHECK` en la base de datos (ver tabla en "Convenciones generales"). Solo `initial_balance` admite 0.

### 6. ¿Cada movimiento tendría una imagen de soporte?
No. La imagen de soporte (`transactions.receipt_image`) es **opcional**, **una por movimiento** y **solo aplica a gastos**. Como depende del tipo de la categoría, no se puede expresar con un `CHECK`; queda como regla de validación en el backend, **pendiente para el futuro `TransactionService`** (todavía no existe ese servicio).

### 7. Un movimiento recurrente también es un movimiento: riesgo de inconsistencias en el saldo
- `recurring_transactions` es solo una **plantilla/previsión** y **nunca** entra en el cálculo del saldo.
- Al confirmar una ocurrencia se crea una fila real en `transactions` con su propio monto, fecha y **su propia categoría (copiada del recurrente)**; `recurring_transaction_id` queda como referencia opcional de origen.
- Así el saldo solo depende de `transactions` y de `plan_contributions`; modificar después la plantilla (monto o categoría) no altera los movimientos ya registrados ni los reportes históricos.

### 8. Nomenclatura "UF" en el diagrama
En Oracle Data Modeler, "UF" indica una **llave foránea que además forma parte de una restricción única**. En `budgets.category_id` corresponde a la única compuesta `(access_account_id, category_id, budget_month, budget_year)` (`uq_budgets_account_category_period`): significa que no puede haber dos presupuestos para el mismo usuario, categoría y mes/año — **no** que la categoría sea única.

Las categorías sí pueden compartirse entre usuarios: las categorías predefinidas, como "Transporte", son las que tienen `categories.access_account_id = NULL` y las usan todos. Las categorías propias de cada usuario tienen su `access_account_id`, y la restricción `uq_categories_account_name` evita nombres repetidos dentro de un mismo usuario.

### 9. ¿Por qué `savings_plans` necesita el id de la cuenta de acceso? Usar un nombre más claro
Es la **cuenta propietaria del plan** (quien lo crea, lo administra, puede cerrarlo/archivarlo y retirar participantes). La columna se renombró a **`owner_id`** (campo `owner` en la entidad `SavingsPlan`) y es `NOT NULL`. Los demás miembros del plan, incluido el propio propietario, se representan en `plan_participants`.
