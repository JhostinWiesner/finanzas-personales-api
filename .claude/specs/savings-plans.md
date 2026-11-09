# Spec: Planes de ahorro, participantes y aportes

| Campo | Valor |
|-------|-------|
| Slug | `savings-plans` |
| Módulo | M6 |
| Responsable | C — Juan José Aponza |
| Estado | Implementado — Swagger M5/M6 completado en revisión T06 |
| Última actualización | 2026-11-09 |
| Fuentes | `docs/modelo_datos.md` §M2/M6; `.claude/memory/{prd,architecture,conventions}.md`; reparto del equipo del 2026-10-31 |

## 1. Contexto y objetivo

Gestionar metas individuales y compartidas, invitaciones y aportes desde cuentas financieras propias. El avance se calcula con aportes activos y debe integrarse con el saldo de cuentas sin duplicar su fórmula. Cada plan tiene al propietario como participante aceptado.

El 2026-11-05 Juan José respondió las políticas y pidió terminar lo asignado. Queda autorizada la implementación del diseño actualizado. Interpretación anunciada de C-09 («hoy»): aportes hasta hoy; meta hoy o futura al crear. No se declara implementado M6 por anticipado.

## 2. Actores y permisos

| Actor | Permiso | Alcance |
|-------|---------|---------|
| Propietario | `SAVINGS_MANAGE` | Gestionar su plan, invitaciones, metas individuales y acciones de cierre/archivo. |
| Participante | `SAVINGS_MANAGE` | Consultar planes a los que tiene acceso; gestionar únicamente sus propios aportes. |
| Invitado | `SAVINGS_MANAGE` | Consultar y responder sus propias invitaciones, sin acceso al detalle completo del plan. |

ADMIN tiene las mismas restricciones de propiedad y participación; no es un observador global de finanzas ajenas.

## 3. Historias de usuario

### HU-01: Crear y administrar mis planes
Como usuario quiero crear una meta individual o compartida para organizar mi ahorro.

- **CA-01** — Dados nombre, monto objetivo positivo, fecha objetivo y bandera `S`/`N` válidos, cuando crea un plan, entonces recibe `201` con `Location`, estado `A` y propietario tomado del usuario autenticado.
- **CA-02** — Dado un plan recién creado, cuando consulta sus participantes, entonces existe exactamente una membresía del propietario con estado `accepted`, también si el plan es individual.
- **CA-03** — Dados campos obligatorios ausentes, monto cero/negativo o bandera inválida, cuando crea/actualiza, entonces recibe `400` sin persistir cambios.
- **CA-04** — Dado un plan propio activo, cuando actualiza campos editables válidos, entonces recibe `200` sin cambiar propietario ni estado por CRUD. Si ya existe historial de aportes, no puede cambiar modalidad; tampoco reducir la meta por debajo del acumulado activo. Estos intentos reciben `400` sin cambios.
- **CA-05** — Dado un plan consultable por un participante no propietario, cuando intenta administrarlo, entonces se rechaza sin modificarlo; se propone `403` para el participante visible y `404` para quien es ajeno.

### HU-02: Consultar planes y avances
Como participante quiero consultar las metas y su avance para conocer el ahorro acumulado.

- **CA-06** — Dados planes propios, membresías aceptadas e invitaciones/retiros, cuando lista/consulta detalle, entonces recibe `200` solo para membresías `accepted`. `invited` accede solo a su invitación; `rejected`/`withdrawn` no acceden al plan completo. El autor de aportes conserva lectura y retiro de los propios, sin acceder a los ajenos.
- **CA-07** — Dado objetivo 100000.00, aportes activos de 30000.00 y 20000.00 y un retirado de 10000.00, cuando consulta progreso, entonces recibe acumulado 50000.00 y avance 50.00 %.
- **CA-08** — Dado un plan sin aportes, cuando consulta progreso, entonces recibe acumulado cero y avance cero; no se divide por una meta individual nula.
- **CA-09** — Dado un usuario ajeno, cuando consulta participantes, aportes o progreso mediante un plan ajeno, entonces recibe `404`.

### HU-03: Invitar participantes y responder invitaciones
Como propietario quiero invitar a personas y asignar metas individuales opcionales; como invitado quiero aceptar o rechazar.

- **CA-10** — Dado un plan compartido propio activo y una persona registrada identificada por su correo, cuando la invita por primera vez, entonces recibe `201` y una membresía `invited`. Un plan individual o no activo rechaza nuevas invitaciones con `400`.
- **CA-11** — Dada una membresía `invited`/`accepted`, al invitar de nuevo recibe `409`. Dada una membresía `rejected`/`withdrawn`, al reinvitar en un plan compartido activo se reutiliza la fila, pasa a `invited` y recibe `200` con el mismo id, sin borrar sus aportes anteriores.
- **CA-12** — Dada mi invitación pendiente, cuando la acepto/rechazo, entonces recibo `200` con estado `accepted`/`rejected`. Otra persona no puede responder por mí.
- **CA-13** — Dada una meta individual opcional positiva, cuando el propietario la asigna/actualiza, entonces se conserva; cero/negativo recibe `400` y no cambia la membresía.
- **CA-14** — Dado un invitado que aún no ha aceptado, cuando intenta aportar, entonces se rechaza sin guardar el aporte. Una FK a la membresía no sustituye la validación de `accepted`.

### HU-04: Crear y corregir mis aportes
Como participante aceptado quiero aportar desde mis cuentas financieras para avanzar hacia la meta.

- **CA-15** — Dado un plan activo accesible, mi membresía aceptada y una cuenta financiera propia activa, cuando registro un aporte positivo, entonces recibe `201` con `Location` y estado `A`; el actor no puede elegir propietario o membresía ajena. No se valida disponibilidad de fondos en esta entrega porque no está integrado BalanceService; no se crea una comprobación parcial que simule esa garantía.
- **CA-16** — Dada una cuenta financiera ajena/inexistente, cuando intenta aportar, entonces recibe `404` y no se guarda el aporte.
- **CA-17** — Dado un aporte propio activo en un plan activo y una membresía aceptada, cuando lo modifica con datos válidos y cuenta propia activa, entonces recibe `200` sin cambiar su participante propietario. Aporte `R`, membresía no aceptada o plan cerrado/archivado rechazan la edición con `400`, sin reactivar el aporte.
- **CA-18** — Dado un aporte ajeno dentro de un plan visible, cuando intenta editarlo o retirarlo, entonces se rechaza sin cambios. Se propone `404` para acceso de escritura ajeno, por la regla de pertenencia.
- **CA-19** — Dado un monto con más de 2 decimales o más de 12 enteros, cuando registra/actualiza un aporte, entonces recibe `400`, sin redondeo silencioso.

### HU-05: Retirar aportes conservando el historial
Como participante quiero retirar un aporte propio para corregir o recuperar mi ahorro sin perder trazabilidad.

- **CA-20** — Dado un aporte propio activo, cuando lo retira, entonces el estado pasa a `R`, la fila se conserva y deja de contar en el avance y en la suma de aportes activos por cuenta.
- **CA-21** — Dado un aporte de 10000.00 retirado, cuando se consulta la suma activa de su cuenta, entonces el valor es 10000.00 menor que antes; el saldo financiero se obtiene desde M2, no se persiste ni actualiza aquí.
- **CA-22** — Dado un aporte propio ya retirado, cuando vuelve a retirarlo, entonces responde `200` con estado `R` (o `204` por DELETE), sin modificar el monto ni descontarlo otra vez. El retiro propio se permite también con membresía retirada y plan cerrado/archivado.

### HU-06: Retirar participantes, cerrar y archivar
Como propietario quiero administrar la composición y el ciclo de vida del plan.

- **CA-23** — Dado un participante con un aporte activo de 20000.00, cuando es retirado del plan, entonces la membresía pasa a `withdrawn`, el aporte continúa `A` y cuenta en el acumulado/saldo; el antiguo participante conserva acceso a sus propios aportes para retirarlos. No puede crear nuevos aportes por estar retirado. No se le concede por eso acceso a aportes ajenos ni administración del plan.
- **CA-24** — Dado acumulado activo >= meta, registrar el aporte no cierra automáticamente el plan. Cuando el propietario solicita cerrar, entonces recibe `200` y estado `C`. Si aún no alcanza la meta, recibe `400`; un participante no propietario no puede cerrarlo.
- **CA-25** — Dado un plan propio que puede archivarse, cuando lo archiva, entonces recibe `200` y estado `R`, sin cambiar el estado ni monto de sus aportes. Cerrado/archivado bloquea invitaciones, nuevos aportes y ediciones, pero permite retiros propios.
- **CA-26** — Dado un plan sin dependientes distintos de la membresía automática del propietario, cuando lo elimina, entonces borra esa membresía y el plan y responde `204`; con otras membresías o cualquier historial de aportes responde `409`. DELETE de participante equivale a retiro lógico; no elimina fila ni historial.

### HU-07: Protección y errores uniformes
Como usuario quiero proteger mis ahorros y comprender los errores de cada acción.

- **CA-27** — Dada una petición sin token válido, cuando accede al módulo, entonces recibe `401` sin HTML.
- **CA-28** — Dado un usuario autenticado sin `SAVINGS_MANAGE`, cuando accede, entonces recibe `403`.
- **CA-29** — Dado un error de negocio/validación, cuando falla la operación, entonces recibe `400` con `ProblemDetail`; duplicados/dependencias reciben `409`, sin exponer datos financieros ajenos.

- **CA-30** — Dado objetivo 100000.00, cuando el acumulado activo llega a 120000.00, entonces se conserva todo el aporte y el progreso muestra 120.00 %, sin limitarse a 100 ni cerrar automáticamente.
- **CA-31** — Dada la membresía del propietario, cuando se intenta retirarla incluso por el propio propietario, entonces recibe `400` y no cambia la administración del plan.
- **CA-32** — Dado un aporte propio `R`, cuando se intenta editarlo mediante PUT, entonces recibe `400`, conserva sus campos y no se reactiva.
- **CA-33** — Un aporte futuro o sin fecha recibe `400`; hoy es válido. La meta debe ser hoy o futura al crear. Al actualizar un plan vencido se permite conservar su fecha, pero no cambiarla a otra pasada. Hoy usa America/Bogota.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Visibilidad limitada por participación; recursos ajenos = `404`. | RF32, arquitectura |
| RN-02 | Crear al propietario como participante `accepted`, también en planes individuales. | Modelo M6 |
| RN-03 | Una sola membresía por cuenta y plan; meta individual opcional positiva. | Restricción única, RF31 |
| RN-04 | Para aportar se requiere membresía `accepted` y cuenta financiera propia. | RF27, entidad PlanContribution |
| RN-05 | Solo el autor puede editar/retirar sus aportes. | RF29 |
| RN-06 | Retirar un aporte significa estado `R`, nunca DELETE físico. Solo `A` cuenta en agregados. | RF24, modelo M6 |
| RN-07 | Solo el propietario retira a terceros, cierra o archiva el plan. El participante accepted puede retirarse de un plan activo por la ruta propia; el propietario no puede retirarse (revisión RF30 del 2026-11-09). | RF30 |
| RN-08 | Montos positivos `BigDecimal(14,2)`; avances y sumas no se almacenan. | Modelo y convenciones |
| RN-09 | Retirar una membresía no retira sus aportes: el autor conserva la posibilidad de retirar los propios; no puede aportar de nuevo mientras siga `withdrawn`. | Decisión de Juan José, C-02, 2026-11-04; RF27/RF29 |
| RN-10 | Cierre manual por el propietario al alcanzar la meta, sin cierre automático por aportar. | Decisión de Juan José, C-01, 2026-11-05 |
| RN-11 | Permitir superar la meta, mostrar porcentaje real y usar solo cuentas activas para crear/editar aportes; no validar fondos por ahora. | Decisión de Juan José, C-03, 2026-11-05 |
| RN-12 | Solo accepted ve el detalle; invitado ve invitación y el retirado conserva solo acceso a aportes propios. Reinvitar reutiliza membresía. El propietario no se retira. | Decisión de Juan José, C-02b/C-04, 2026-11-05 |
| RN-13 | Plan C/R bloquea altas y ediciones, permite retiro propio; retiro repetido es idempotente. Aporte R no se edita ni reactiva por PUT. | Decisión de Juan José, C-05/C-08, 2026-11-05 |
| RN-14 | Borrado físico de plan solo sin historial ni miembros adicionales; retiro de participante es lógico. Plan individual no admite invitados; con historial de aportes no cambia modalidad ni reduce meta por debajo del acumulado. | Decisión de Juan José, C-06/C-07, 2026-11-05 |
| RN-15 | Aportes <= hoy; meta >= hoy al crear; fechas obligatorias. Conservar al editar la fecha de un plan vencido no invalida otros cambios. | C-09 («hoy»), 2026-11-05; detalle técnico de actualización |

## 5. Datos calculados

| Dato | Definición | Uso |
|------|------------|-----|
| Acumulado del plan | Suma de aportes con estado `A` de todos sus participantes. | HU-02 |
| Acumulado individual | Suma de aportes `A` de esa membresía. | HU-02, HU-03 |
| Porcentaje del plan | Acumulado / objetivo por 100, 2 decimales, sin limitar a 100. | HU-02 |
| Suma activa por cuenta financiera | Suma de aportes `A` hechos desde esa cuenta, cero sin aportes. | Saldo de M2 |

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| Listar / consultar / crear / actualizar / eliminar planes | CRUD y pertenencia. | HU-01, HU-02, HU-06 |
| Consultar progreso | Objetivo, acumulado y avance. | HU-02 |
| Listar invitaciones propias; invitar; aceptar/rechazar | Ciclo de participación. | HU-03 |
| Listar / consultar / actualizar / retirar participante | Miembros y metas individuales. | HU-03, HU-06 |
| Listar / consultar / crear / actualizar / retirar aportes | CRUD; DELETE y acción de retiro son lógicos. | HU-04, HU-05 |
| Cerrar / archivar plan | Ciclo de vida administrado por el propietario. | HU-06 |

## 7. Dependencias

- **Necesita de:** `rest-foundation`; entidades y repositorios de M2 ya existentes; `auth-jwt` para pruebas HTTP reales. No depende de `IBalanceService` en esta entrega: se aprobó no validar fondos hasta su integración.
- **Ofrece a:** `accounts-categories`, suma de aportes activos por cuenta; `reports`, futuro agregado temporal de ahorro (otro feature, no este commit).
- El cierre/archivo del plan no altera por sí solo la fórmula de saldo: la consulta comprometida filtra por estado del aporte. Cualquier cambio requiere acuerdo con M2.

## 8. Fuera de alcance

- Transferencias bancarias, notificaciones, conversiones de moneda, frontend y reportes completos.
- Implementar JWT, BalanceService o Swagger global; modificar MVC o modelos sin aprobación.

## 9. Preguntas abiertas

Ninguna para el alcance definido. JWT, Swagger y Postman se verifican como dependencias externas; no se declaran implementados por esta spec.

## 10. Clarificaciones

### Ronda 1 — 2026-11-04

| Id | Pregunta | Opciones | Decisión | Afecta a |
|----|----------|----------|----------|----------|
| C-02 | ¿Qué ocurre con los aportes al retirar a un participante? | Conservar y permitir retiros propios / retirarlos automáticamente / bloquear salida con aportes | Juan José: «Conservarlos y permitirle retirar sus propios aportes». | CA-23, RN-09; permisos de retiro y agregados |

Se incorporó RN-09 y se concretó CA-23.

### Ronda 2 — 2026-11-05

| Id | Decisión explícita de Juan José | Afecta a |
|----|--------------------------------|----------|
| C-01 | Manual del propietario al alcanzar la meta. | CA-24/30, RN-10 |
| C-03 | Permitir superar meta, porcentaje real, cuentas activas y sin validación de fondos por ahora. | CA-15/17/30, RN-11 |
| C-02b/C-04 | Solo accepted ve detalle; invitado ve invitación; retirado accede a aportes propios. Propietario no se retira y se reutiliza membresía al reinvitar. | CA-06/11/31, RN-12 |
| C-05/C-08 | C/R bloquea altas/ediciones y permite retiros propios; retiro idempotente; aporte R no editable ni reactivable por PUT. | CA-17/22/25/32, RN-13 |
| C-06/C-07 | Borrar solo plan sin historial ni miembros extra; retiro lógico de participante; individual sin invitados; con aportes no cambia modalidad ni meta bajo acumulado. | CA-04/10/26, RN-14 |

### Ronda 3 — 2026-11-05

C-09: Juan José respondió «hoy y terminar con lo que se nos asignó». Se anunció la interpretación: aportes hasta hoy; meta hoy o futura al crear. La petición autoriza ejecutar las tareas del diseño actualizado, con pruebas, sin declarar completados servicios del equipo ni publicar automáticamente.

## Seguimiento de ejecución — 2026-11-06

T00–T13 completados y verificados con commits por tarea; `bash mvnw clean test` y `bash mvnw clean verify`: 431 pruebas sin fallos/errores/omitidas. T15 tiene verificación técnica/JaCoCo/MVC registrada. T14 (Postman compartido, exportación y Runner autenticado) y cierre integral de T15 permanecen pendientes; el estado global no se cambia a Implementado. Véase [informe](../tasks/savings-plans-report.md).
