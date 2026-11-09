# Spec: Reportes

| Campo | Valor |
|-------|-------|
| Slug | `reports` |
| Módulo | M7 |
| Responsable | B — Daniel (los cuatro reportes, C-01) |
| Estado | Implementado |
| Última actualización | 2026-11-08 |
| Fuentes | `docs/modelo_datos.md` §Módulo 7 (RF33), `.claude/memory/prd.md`, `.claude/memory/conventions.md`, specs de `transactions`, `budgets`, `debts` y `savings-plans` |

## 1. Contexto y objetivo

El frontend necesita un panel de reportes que le muestre a la persona cómo van sus finanzas sin tener que sumar movimientos a mano: cuánto entró y salió en el mes, en qué categorías gasta, cómo se comparan ingresos y gastos mes a mes y cómo crece lo que ha ahorrado en sus planes. El módulo 7 no tiene tablas: todo se calcula en cada consulta sobre los datos de los módulos 3 a 6. Esta spec fija el contrato de los cuatro reportes.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| USER | `FINANCE_READ` | Consultar todos sus reportes. |
| Cuenta sin `FINANCE_READ` | — | Nada: recibe `403`. |
| ADMIN | `FINANCE_READ` si su rol lo tiene | Lo mismo que un USER, solo sobre sus propios datos. No ve datos de otros usuarios. |

Permiso tomado de `conventions.md` (fila `reports`: `FINANCE_READ`, sin escritura).

## 3. Historias de usuario

### HU-01: Resumen del mes en curso
Como usuario quiero ver un resumen de mi mes para saber de un vistazo cómo voy.

**Criterios de aceptación**

- **CA-01** — Dado un usuario con movimientos en el mes en curso (zona `America/Bogota`), cuando consulta el resumen, entonces recibe `200` con el mes y el año del resumen, el total de ingresos, el total de gastos y la diferencia (ingresos − gastos) del mes.
- **CA-02** — Dado un usuario con presupuestos en el mes en curso, cuando consulta el resumen, entonces recibe el estado de cada presupuesto del mes (tope, consumido, disponible y porcentaje), calculado igual que la ejecución de `budgets`.
- **CA-03** — Dado un usuario con deudas pendientes que vencen dentro de los próximos 30 días o que ya vencieron, de cualquier tipo, cuando consulta el resumen, entonces recibe esas deudas con su contraparte, tipo, fecha de vencimiento y saldo pendiente, ordenadas por fecha de vencimiento.
- **CA-04** — Dado una deuda cerrada, o una pendiente que vence después de los próximos 30 días, cuando consulta el resumen, entonces no aparece.
- **CA-05** — Dado un usuario sin movimientos, presupuestos ni deudas en la ventana, cuando consulta el resumen, entonces recibe `200` con totales en `0` y listas vacías.
- **CA-06** — Dado movimientos, presupuestos o deudas de otro usuario, cuando consulta el resumen, entonces no aparecen ni cuentan en los totales. *(recurso de otro usuario)*
- **CA-07** — Dado una petición sin token válido, cuando consulta cualquier reporte, entonces recibe `401`. *(sin autenticación)*
- **CA-08** — Dado un usuario sin `FINANCE_READ`, cuando consulta cualquier reporte, entonces recibe `403`. *(sin permiso)*

### HU-02: Distribución de gastos por categoría
Como usuario quiero ver cuánto gasté en cada categoría en un mes para saber en qué se va mi dinero.

**Criterios de aceptación**

- **CA-09** — Dado gastos en varias categorías en un mes y año, cuando consulta la distribución de ese mes, entonces recibe `200` con el mes, el año, el total de gastos y una entrada por categoría de gasto con su id, nombre, total gastado y porcentaje sobre el total (2 decimales).
- **CA-10** — Dado varias categorías con gasto, cuando consulta la distribución, entonces la lista va de mayor a menor total; si dos categorías empatan, van por nombre.
- **CA-11** — Dado movimientos de ingreso en el mes, cuando consulta la distribución, entonces no aparecen: solo cuentan categorías de gasto.
- **CA-12** — Dado movimientos de otro mes o de otro usuario, cuando consulta la distribución, entonces no cuentan. *(recurso de otro usuario)*
- **CA-13** — Dado un mes sin gastos, cuando consulta la distribución, entonces recibe `200` con total `0` y una lista vacía.
- **CA-14** — Dado que no indica mes ni año, o solo uno de los dos, cuando consulta la distribución, entonces lo que falta se completa con el valor en curso.
- **CA-15** — Dado un mes fuera de 1–12, un año que no sea de 4 dígitos o un valor que no es número, cuando consulta la distribución, entonces recibe `400` con el motivo. *(validación)*
- **CA-16** — Dado gastos de una cuenta financiera archivada en el mes, cuando consulta la distribución, entonces cuentan igual que los de una cuenta activa.

### HU-03: Ingresos vs. gastos por mes
Como usuario quiero comparar mis ingresos y gastos mes a mes en un año para ver si estoy gastando más de lo que gano.

**Criterios de aceptación**

- **CA-17** — Dado movimientos en varios meses de un año, cuando consulta la comparación de ese año, entonces recibe `200` con el año y exactamente 12 entradas (enero a diciembre), cada una con el total de ingresos, el total de gastos y la diferencia.
- **CA-18** — Dado un mes del año sin movimientos, cuando consulta la comparación, entonces ese mes aparece con ingresos, gastos y diferencia en `0`.
- **CA-19** — Dado un movimiento del último día de un mes, cuando consulta la comparación, entonces cuenta en ese mes y no en el siguiente.
- **CA-20** — Dado movimientos de otro usuario o de otro año, cuando consulta la comparación, entonces no cuentan. *(recurso de otro usuario)*
- **CA-21** — Dado que no indica el año, cuando consulta la comparación, entonces se usa el año en curso.
- **CA-22** — Dado un año que no sea de 4 dígitos o que no es número, cuando consulta la comparación, entonces recibe `400` con el motivo. *(validación)*

### HU-04: Evolución del ahorro acumulado
Como usuario quiero ver cómo ha crecido lo que he aportado a mis planes de ahorro durante un año para seguir mi progreso.

**Criterios de aceptación**

- **CA-23** — Dado aportes activos propios en varios meses, cuando consulta la evolución de un año, entonces recibe `200` con el año y exactamente 12 entradas (enero a diciembre), cada una con lo aportado en el mes y el acumulado hasta el final de ese mes.
- **CA-24** — Dado aportes activos propios de años anteriores, cuando consulta la evolución, entonces forman parte del acumulado desde enero, pero no del aporte de ningún mes del año consultado.
- **CA-25** — Dado un aporte retirado, cuando consulta la evolución, entonces no cuenta ni en el mes ni en el acumulado.
- **CA-26** — Dado aportes de otros participantes de los mismos planes, o de planes en los que el usuario no participa, cuando consulta la evolución, entonces no cuentan. *(recurso de otro usuario)*
- **CA-27** — Dado un usuario sin aportes, cuando consulta la evolución, entonces recibe `200` con las 12 entradas en `0`.
- **CA-28** — Dado que no indica el año, cuando consulta la evolución, entonces se usa el año en curso; dado un año inválido, recibe `400`. *(validación)*

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Cada reporte se limita a los datos del usuario autenticado: sus movimientos (vía sus cuentas financieras), sus presupuestos, sus deudas y sus propios aportes. Nunca se mezclan datos de otros usuarios. | `architecture.md` §Pertenencia; C-07 |
| RN-02 | Ningún valor de los reportes se guarda; todo se calcula en cada consulta con sumas agregadas. | `docs/modelo_datos.md` (principio de datos derivables) y §Módulo 7 |
| RN-03 | Un movimiento es ingreso si su categoría es de tipo `I` y gasto si es de tipo `G`. Se usa la categoría guardada en el propio movimiento, no la del recurrente que lo originó. | `docs/modelo_datos.md` §M3 y §Módulo 7 |
| RN-04 | La distribución de gastos agrupa por la categoría de cada movimiento, solo incluye categorías de gasto con gasto en el mes, trae el porcentaje de cada una sobre el total de gastos del mes (2 decimales) y se ordena de mayor a menor total, con empate por nombre. | `docs/modelo_datos.md` §Módulo 7; C-05 |
| RN-05 | La comparación de ingresos y gastos agrupa por mes del movimiento y por tipo de categoría, para los 12 meses de un año. | `docs/modelo_datos.md` §Módulo 7; C-03 |
| RN-06 | La evolución del ahorro se calcula con los aportes a planes de ahorro (no con ingresos − gastos), solo con los aportes del propio usuario y solo con los activos (`A`); un aporte retirado (`R`) no suma. El acumulado incluye los aportes de años anteriores. | `docs/modelo_datos.md` §Módulo 7 y §M6 (RF24); C-07 |
| RN-07 | El estado de los presupuestos del resumen usa el mismo cálculo que la ejecución de `budgets` (consumido = suma de gastos de la categoría en el mes; disponible = tope − consumido; porcentaje con 2 decimales y sin tope en 100). | `budgets` RN-08, RN-09, RN-15 |
| RN-08 | Las deudas del resumen son las pendientes (`P`) de ambos tipos (`D` y `A`) con vencimiento en los próximos 30 días o ya vencidas, ordenadas por vencimiento. Una deuda cerrada (`C`) no aparece. Su saldo pendiente es el total menos la suma de sus abonos. | `docs/modelo_datos.md` §M5 (RF21); C-06 |
| RN-09 | El "mes en curso" y el "año en curso" se determinan con la zona horaria `America/Bogota`. | `architecture.md` |
| RN-10 | Los montos y porcentajes se devuelven como número con 2 decimales. | `conventions.md` §JSON |
| RN-11 | Las series mensuales (comparación y evolución) siempre traen los 12 meses del año; un mes sin datos va con `0`. | C-04 |
| RN-12 | Los movimientos de cuentas financieras archivadas cuentan en los reportes: archivar una cuenta no cambia el histórico. | C-08 |
| RN-13 | Los parámetros de periodo son opcionales; los que faltan se completan con el mes o el año en curso. El mes va de 1 a 12 y el año tiene 4 dígitos. | C-02, C-03; mismo criterio que `budgets` (C-02, C-09) |

## 5. Datos calculados

| Dato | Definición | Dónde se usa |
|------|------------|--------------|
| Total de ingresos de un periodo | Suma de los montos de los movimientos del usuario con categoría `I` cuya fecha cae en el periodo | HU-01, HU-03 |
| Total de gastos de un periodo | Suma de los montos de los movimientos del usuario con categoría `G` cuya fecha cae en el periodo | HU-01, HU-02, HU-03 |
| Diferencia del periodo | Ingresos − gastos (puede ser negativa) | HU-01, HU-03 |
| Gasto por categoría | Suma de los gastos del mes agrupados por la categoría del movimiento | HU-02 |
| Porcentaje de una categoría | Gasto de la categoría × 100 / total de gastos del mes, con 2 decimales | HU-02 |
| Ejecución de presupuesto | La de `budgets` (tope, consumido, disponible, porcentaje) | HU-01 |
| Saldo pendiente de una deuda | Total de la deuda − suma de sus abonos | HU-01 |
| Aporte del mes | Suma de los aportes activos propios con fecha en ese mes | HU-04 |
| Ahorro acumulado | Suma de los aportes activos propios con fecha hasta el último día de ese mes, de cualquier año | HU-04 |

## 6. Operaciones expuestas

Todas son de solo lectura y van bajo la ruta común de reportes de `conventions.md` (`/rest/reports/...`); las rutas exactas se definen en el plan.

| Operación | Propósito | HU |
|-----------|-----------|----|
| Consultar el resumen del mes en curso | Totales del mes, estado de presupuestos y deudas próximas a vencer | HU-01 |
| Consultar la distribución de gastos por categoría (mes y año opcionales) | Total y porcentaje gastado por categoría en un mes | HU-02 |
| Consultar la comparación de ingresos y gastos por mes (año opcional) | Serie de 12 meses de ingresos, gastos y diferencia | HU-03 |
| Consultar la evolución del ahorro acumulado (año opcional) | Serie de 12 meses de aportes y acumulado | HU-04 |

## 7. Dependencias

- **Necesita de:** `transactions` — movimientos con su categoría y su cuenta (ya en `develop`).
- **Necesita de:** `budgets` — el cálculo de ejecución de presupuestos para el resumen (PR #23, aún sin unir a `develop`).
- **Necesita de:** `debts` — deudas pendientes y su saldo (ya en `develop`).
- **Necesita de:** `savings-plans` — aportes y membresías (ya en `develop`).
- **Ofrece a:** el frontend — el panel de reportes.

## 8. Fuera de alcance

- Exportar reportes a PDF, Excel u otros formatos.
- Gráficas: la API entrega los datos; dibujarlos es del frontend.
- Reportes de otros usuarios o globales para el administrador.
- Conversión entre monedas.
- Guardar reportes o programar su envío.
- Rangos de fechas libres o series de más de un año (C-02, C-03).

## 9. Preguntas abiertas

Ninguna.

## 10. Clarificaciones

### Ronda 1 — 2026-11-08

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿Quién implementa cada reporte? | A) Cada quien su parte (PRD) · B) Daniel todo · C) Daniel HU-01 a HU-03 | B. Daniel implementa los cuatro reportes; los demás revisan. | Encabezado, todas las HU |
| C-02 | ¿Cómo se elige el periodo de la distribución de gastos? | A) Mes y año · B) Rango de fechas · C) Ambos | A. `month` y `year` opcionales, completados con el mes en curso, como en `budgets`. | HU-02, CA-14, CA-15, RN-13 |
| C-03 | ¿Qué rango cubren las series mensuales y con qué valor por defecto? | A) Un año completo · B) Últimos N meses · C) Rango desde–hasta | A. Un año (12 meses), `year` opcional, por defecto el año en curso. | HU-03, HU-04, CA-17, CA-21, CA-23, CA-28, RN-05, RN-13 |
| C-04 | ¿Qué pasa con los meses sin datos en las series? | A) Aparecen con 0 · B) Se omiten | A. Siempre vienen los 12 meses; los vacíos en `0`. | CA-18, CA-27, RN-11 |

### Ronda 2 — 2026-11-08

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-05 | ¿La distribución trae porcentaje y en qué orden va? | A) Con %, mayor gasto primero · B) Con %, por nombre · C) Sin % | A. Porcentaje con 2 decimales; de mayor a menor total, empate por nombre. | CA-09, CA-10, RN-04 |
| C-06 | ¿Qué deudas son "próximas a vencer"? | A) 30 días + vencidas · B) Próximos 7 días · C) Hasta fin de mes | A. Pendientes de ambos tipos que vencen en los próximos 30 días o ya vencidas, ordenadas por vencimiento. | CA-03, CA-04, RN-08 |
| C-07 | ¿Qué aportes cuentan en la evolución del ahorro? | A) Solo los propios · B) Todo el plan | A. Solo los aportes activos del propio usuario. | HU-04, CA-26, RN-01, RN-06 |
| C-08 | ¿Cuentan los movimientos de cuentas archivadas? | A) Sí · B) No | A. Sí: archivar una cuenta no cambia el histórico. | CA-16, RN-12 |

**Cambios aplicados a la spec**

- Responsable: Daniel para los cuatro reportes (C-01); se quitan los responsables por historia.
- HU-01: CA-01 precisa mes, año y zona horaria; CA-03 y CA-04 definen la ventana de deudas (C-06).
- HU-02: el periodo es mes y año (C-02); CA-09 y CA-10 agregan porcentaje y orden (C-05); CA-14 y CA-15 cubren valores por defecto y validación; CA-16 cubre cuentas archivadas (C-08).
- HU-03 y HU-04: serie de 12 meses de un año con meses vacíos en `0` (C-03, C-04); CA-24 aclara que el acumulado incluye años anteriores; CA-26 limita a aportes propios (C-07).
- RN-04, RN-05, RN-06 y RN-08 precisadas; RN-11, RN-12 y RN-13 agregadas. RN-09 y RN-10 ahora tienen criterio que las prueba (CA-01, CA-09, CA-21).
- Criterios renumerados (CA-01 a CA-28).

**Cambios pendientes fuera de la spec** (requieren confirmación)

- `prd.md`, backlog: la fila `reports` pasó a "B — Daniel" (C-01). Aplicado con confirmación del responsable el 2026-11-08.
