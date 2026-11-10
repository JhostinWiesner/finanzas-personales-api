# Spec: Deudas y abonos

| Campo | Valor |
|-------|-------|
| Slug | `debts` |
| Módulo | M5 |
| Responsable | C — Juan José Aponza |
| Estado | Implementado — Swagger M5/M6 completado en revisión T06 |
| Última actualización | 2026-11-09 |
| Fuentes | `docs/modelo_datos.md` §M5; `.claude/memory/{prd,architecture,conventions}.md`; reparto del equipo del 2026-10-31 |

## 1. Contexto y objetivo

Permitir a cada persona registrar lo que debe o le deben y sus abonos. Es un registro unilateral: la contraparte es texto libre y no necesita una cuenta en la plataforma. El saldo pendiente se calcula y una deuda saldada se cierra automáticamente.

El primer commit fue documental. El 2026-11-04 Juan José autorizó empezar en esta rama con tres o cuatro commits y respondió C-02/C-03. Queda autorizado el lote T00–T03 de deudas; no se adelantan DTOs, controladores ni planes de ahorro.

## 2. Actores y permisos

| Actor | Permiso | Alcance |
|-------|---------|---------|
| USER / ADMIN | `FINANCE_READ` | Consultar únicamente sus deudas, abonos y saldos. |
| USER / ADMIN | `FINANCE_WRITE` | Crear, modificar y eliminar únicamente sus registros, respetando sus dependencias. |

Ser ADMIN no permite consultar información financiera ajena. El propietario se obtiene de la autenticación y no del cuerpo de la petición.

## 3. Historias de usuario

### HU-01: Consultar mis deudas
Como usuario quiero consultar mis deudas para conocer los importes pendientes.

- **CA-01** — Dadas deudas de dos usuarios, cuando uno las lista, entonces recibe `200` y solo las suyas; sin registros recibe `[]`.
- **CA-02** — Dada una deuda propia, cuando la consulta, entonces recibe `200` con tipo, contraparte, importe, fechas, descripción y estado.
- **CA-03** — Dada una deuda propia de 100000.00 con abonos de 30000.00 y 20000.00, cuando consulta su saldo, entonces recibe `200`, abonado 50000.00 y pendiente 50000.00; sin abonos, el abonado es cero.
- **CA-04** — Dada una deuda ajena o inexistente, cuando la consulta o intenta consultar sus pagos/saldo, entonces recibe `404` con el mismo mensaje público.

### HU-02: Gestionar mis deudas
Como usuario quiero crear y corregir mis deudas para mantener un registro propio.

- **CA-05** — Dados contraparte, tipo `D` o `A`, monto positivo de hasta 12 enteros y 2 decimales y fechas válidas, cuando crea una deuda, entonces recibe `201`, `Location` y el recurso con estado inicial `P`.
- **CA-06** — Dados monto cero/negativo, precisión excesiva, campos obligatorios ausentes o tipo distinto de `D`/`A`, cuando crea o actualiza, entonces recibe `400` y no cambia ningún registro.
- **CA-07** — Dada una deuda propia con abonos de 60000.00, cuando cambia su total a 60000.00, entonces queda `C`; si lo aumenta a 80000.00 queda `P`; si intenta reducirlo a 59999.99 recibe `400` y la deuda no cambia. Actualizar no modifica propietario ni id.
- **CA-08** — Dada una deuda propia sin abonos, cuando la elimina, entonces recibe `204`; con abonos recibe `409`, sin borrar el historial.
- **CA-09** — Dada una deuda ajena, cuando intenta modificarla o eliminarla, entonces recibe `404` y la deuda no cambia.

### HU-03: Registrar abonos y cerrar una deuda saldada
Como usuario quiero abonar una deuda para reducir su saldo y cerrarla al pagarla completamente.

- **CA-10** — Dada una deuda propia de 100000.00 sin abonos, cuando registra un abono de 40000.00, entonces recibe `201` con `Location`; el pendiente pasa a 60000.00 y la deuda continúa `P`.
- **CA-11** — Dado pendiente 60000.00, cuando registra 60000.00, entonces recibe `201`, pendiente cero y deuda `C`, en una sola transacción. *(RF21)*
- **CA-12** — Dado pendiente 60000.00, cuando intenta abonar 60000.01, entonces recibe `400` sin guardar el abono ni cambiar la deuda.
- **CA-13** — Dado un abono con monto no positivo o fecha ausente, cuando lo registra, entonces recibe `400` y el saldo no cambia.
- **CA-14** — Dado un pago de otra deuda, cuando se consulta mediante un id de deuda distinto, entonces recibe `404`; la relación padre-hijo se valida además del propietario.
- **CA-15** — Dados dos abonos concurrentes de 40000.00 sobre un pendiente de 60000.00, cuando ambos intentan registrarse, entonces como máximo uno se guarda y la suma nunca supera el total.

### HU-04: Consultar y corregir abonos
Como usuario quiero consultar y corregir mis abonos para subsanar errores de registro.

- **CA-16** — Dada una deuda propia, cuando lista sus abonos o consulta uno suyo, entonces recibe `200` con id, deuda, monto y fecha; sin abonos recibe `[]`.
- **CA-17** — Dada una deuda cerrada de 100000.00 con un abono de 100000.00, cuando el propietario reduce el abono a 80000.00, entonces recibe `200`, pendiente 20000.00 y estado `P`; si lo elimina, recibe `204`, pendiente 100000.00 y estado `P`. Una corrección nunca permite un total abonado mayor al monto de la deuda.

### HU-05: Acceso protegido y errores uniformes
Como usuario quiero que mis datos financieros sean privados y los errores sean claros.

- **CA-18** — Dada una petición sin autenticación válida, cuando llama cualquier operación, entonces recibe `401` sin redirección HTML.
- **CA-19** — Dado un usuario autenticado sin el permiso de lectura/escritura correspondiente, cuando llama la operación, entonces recibe `403`.
- **CA-20** — Dada una petición inválida autenticada, cuando falla validación, entonces recibe `ProblemDetail` y, para errores de campos, la propiedad `errors`.

### Fechas — criterios transversales de HU-02/HU-03/HU-04

- **CA-21** — Dado vencimiento anterior al origen, cuando crea/actualiza deuda, entonces recibe `400`; fechas iguales son válidas.
- **CA-22** — Dado un pago con fecha anterior al origen o posterior a hoy, cuando lo crea/actualiza, entonces recibe `400`; origen y hoy son límites incluidos. Hoy se interpreta en `America/Bogota`, propuesta técnica para el entorno del curso.
- **CA-23** — Dada una deuda con un pago del 2026-11-02, cuando se intenta mover su origen al 2026-11-03, entonces recibe `400` sin cambios, porque invalidaría un pago existente.
- **CA-24** — Dado un pago que se confirma mientras se consulta el saldo, cuando se responde, entonces total, abonado, pendiente y estado corresponden a una misma instantánea; no se devuelve pendiente cero con estado previo `P` ni pendiente negativo por mezclar consultas.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Filtrar toda operación por el usuario autenticado; recurso ajeno = `404`. | Arquitectura: pertenencia |
| RN-02 | Contraparte en texto libre; tipo `D` (debo) / `A` (me deben). | Modelo M5 |
| RN-03 | Montos `BigDecimal`, positivos, máximo `DECIMAL(14,2)`; no persistir el saldo. | Modelo y convenciones |
| RN-04 | Pendiente = total menos suma de abonos. No permitir sobrepagos. | Modelo M5 |
| RN-05 | Cerrar automáticamente al llegar a saldo cero. | RF21, modelo M5 |
| RN-06 | No borrar físicamente deudas que tengan pagos. | Convenciones: borrado y dependencias |
| RN-07 | Cambios que alteren el saldo deben ser atómicos y conservar RN-04 bajo concurrencia. | Consecuencia de RN-04/RN-05; solución técnica propuesta en plan |
| RN-08 | Editar/eliminar abonos recalcula el estado: `C` si pendiente cero; `P` si vuelve a existir saldo. | Decisión de Juan José, C-01, 2026-11-04 |
| RN-09 | El total editable debe ser >= abonado; recalcular estado tras cambiarlo. | Decisión de Juan José, C-02, 2026-11-04 |
| RN-10 | Vencimiento >= origen; abonos entre origen y hoy, inclusive. Editar origen no invalida pagos existentes. | Decisión de Juan José, C-03, 2026-11-04; consecuencia de conservar las fechas válidas |

## 5. Datos calculados

| Dato | Definición | Uso |
|------|------------|-----|
| Abonado | Suma de todos los pagos de la deuda, cero si no hay pagos. | HU-01, HU-03, HU-04 |
| Pendiente | Total de la deuda menos abonado. | HU-01, HU-03, HU-04 |

Los abonos no tienen cuenta financiera asociada en el modelo; no se convierten en movimientos ni afectan por sí solos el saldo de M2.

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| Listar / consultar deudas | Registros propios. | HU-01 |
| Crear / actualizar / eliminar deuda | CRUD con pertenencia y dependencias. | HU-02 |
| Consultar saldo de deuda | Total, abonado y pendiente. | HU-01 |
| Listar / consultar abonos de deuda | Registros propios anidados. | HU-04 |
| Crear / actualizar / eliminar abono | Registrar pagos, corregirlos y recalcular estado según RN-08. | HU-03, HU-04 |

## 7. Dependencias

- **Necesita de:** `rest-foundation` (implementado), `auth-jwt` para validación HTTP con tokens reales.
- **Ofrece a:** `reports`, futuras consultas de deudas próximas a vencer; contrato de reportes fuera de este feature.
- No depende de los servicios de cuentas financieras, movimientos ni planes.

## 8. Fuera de alcance

- Cobros, notificaciones a la contraparte, intereses y pasarela de pagos.
- Cambiar las entidades existentes, MVC, JWT, permisos globales o dependencias Maven.
- Implementar reportes, React o despliegue; Swagger se añade cuando `rest-docs` esté integrado.

## 9. Preguntas abiertas

Ninguna para el lote de deudas T00–T03. Las preguntas de `savings-plans` continúan en su propia spec.

## 10. Clarificaciones

### Ronda 1 — 2026-11-04

| Id | Pregunta | Opciones | Decisión | Afecta a |
|----|----------|----------|----------|----------|
| C-01 | ¿Reabrir al corregir/eliminar un abono y volver a quedar pendiente? | Recalcular y reabrir / prohibir cambios sobre cerradas | Juan José: «Sí, recalcular y reabrir». | CA-17, RN-08; actualización y eliminación de abonos |

### Ronda 2 — 2026-11-04

| Id | Pregunta | Opciones | Decisión | Afecta a |
|----|----------|----------|----------|----------|
| C-02 | ¿Se permite modificar total si no baja de lo abonado? | Permitir y recalcular / impedir con abonos | Juan José: «Sí, permitirlo y recalcular». | CA-07, RN-09 |
| C-03 | ¿Qué fechas de deuda y pagos son válidas? | Vencimiento >= origen, abono entre origen y hoy / permitir futuros | Juan José: «Vencimiento ≥ origen; abono entre origen y hoy». | CA-21..23, RN-10 |

Las decisiones actualizan el plan y las tareas. La petición de empezar autoriza ejecución del primer lote de deudas; no equivale a declarar implementados todos los endpoints.
