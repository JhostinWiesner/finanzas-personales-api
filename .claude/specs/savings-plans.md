# Spec: Planes de ahorro, participantes y aportes

| Campo | Valor |
|-------|-------|
| Slug | `savings-plans` |
| Módulo | M6 |
| Responsable | C — Juan José Aponza |
| Estado | Borrador |
| Última actualización | 2026-11-04 |
| Fuentes | `docs/modelo_datos.md` §M2/M6; `.claude/memory/{prd,architecture,conventions}.md`; reparto del equipo del 2026-10-31 |

## 1. Contexto y objetivo

Gestionar metas individuales y compartidas, invitaciones y aportes desde cuentas financieras propias. El avance se calcula con aportes activos y debe integrarse con el saldo de cuentas sin duplicar su fórmula. Cada plan tiene al propietario como participante aceptado.

Este documento, el plan y las tareas se preparan juntos como primer commit SDD solicitado por la persona. Son borradores para revisión: no se consideran resueltas las preguntas ni se autoriza implementación hasta aprobarlos.

## 2. Actores y permisos

| Actor | Permiso | Alcance |
|-------|---------|---------|
| Propietario | `SAVINGS_MANAGE` | Gestionar su plan, invitaciones, metas individuales y acciones de cierre/archivo. |
| Participante | `SAVINGS_MANAGE` | Consultar planes a los que tiene acceso; gestionar únicamente sus propios aportes. |
| Invitado | `SAVINGS_MANAGE` | Consultar y responder sus propias invitaciones; visibilidad detallada pendiente en C-04. |

ADMIN tiene las mismas restricciones de propiedad y participación; no es un observador global de finanzas ajenas.

## 3. Historias de usuario

### HU-01: Crear y administrar mis planes
Como usuario quiero crear una meta individual o compartida para organizar mi ahorro.

- **CA-01** — Dados nombre, monto objetivo positivo, fecha objetivo y bandera `S`/`N` válidos, cuando crea un plan, entonces recibe `201` con `Location`, estado `A` y propietario tomado del usuario autenticado.
- **CA-02** — Dado un plan recién creado, cuando consulta sus participantes, entonces existe exactamente una membresía del propietario con estado `accepted`, también si el plan es individual.
- **CA-03** — Dados campos obligatorios ausentes, monto cero/negativo o bandera inválida, cuando crea/actualiza, entonces recibe `400` sin persistir cambios.
- **CA-04** — Dado un plan propio, cuando actualiza campos editables, entonces recibe `200` sin cambiar el propietario ni manipular el estado por el CRUD general. Las restricciones después de aportar o cerrar se definen en C-05/C-07.
- **CA-05** — Dado un plan consultable por un participante no propietario, cuando intenta administrarlo, entonces se rechaza sin modificarlo; se propone `403` para el participante visible y `404` para quien es ajeno.

### HU-02: Consultar planes y avances
Como participante quiero consultar las metas y su avance para conocer el ahorro acumulado.

- **CA-06** — Dados planes propios, compartidos aceptados y planes ajenos, cuando lista/consulta, entonces recibe `200` solo para los accesibles; los ajenos responden `404`. El detalle de estados de membresía se resuelve en C-04.
- **CA-07** — Dado objetivo 100000.00, aportes activos de 30000.00 y 20000.00 y un retirado de 10000.00, cuando consulta progreso, entonces recibe acumulado 50000.00 y avance 50.00 %.
- **CA-08** — Dado un plan sin aportes, cuando consulta progreso, entonces recibe acumulado cero y avance cero; no se divide por una meta individual nula.
- **CA-09** — Dado un usuario ajeno, cuando consulta participantes, aportes o progreso mediante un plan ajeno, entonces recibe `404`.

### HU-03: Invitar participantes y responder invitaciones
Como propietario quiero invitar a personas y asignar metas individuales opcionales; como invitado quiero aceptar o rechazar.

- **CA-10** — Dado un plan compartido propio y una persona registrada identificada por su correo, cuando la invita, entonces recibe `201` y una membresía `invited`.
- **CA-11** — Dada una membresía ya existente para la misma persona y plan, cuando intenta invitarla otra vez, entonces recibe `409`; las reinvitaciones se resuelven en C-04.
- **CA-12** — Dada mi invitación pendiente, cuando la acepto/rechazo, entonces recibo `200` con estado `accepted`/`rejected`. Otra persona no puede responder por mí.
- **CA-13** — Dada una meta individual opcional positiva, cuando el propietario la asigna/actualiza, entonces se conserva; cero/negativo recibe `400` y no cambia la membresía.
- **CA-14** — Dado un invitado que aún no ha aceptado, cuando intenta aportar, entonces se rechaza sin guardar el aporte. Una FK a la membresía no sustituye la validación de `accepted`.

### HU-04: Crear y corregir mis aportes
Como participante aceptado quiero aportar desde mis cuentas financieras para avanzar hacia la meta.

- **CA-15** — Dado un plan accesible, mi membresía aceptada y una cuenta financiera propia válida, cuando registro un aporte positivo, entonces recibe `201` con `Location` y estado `A`; el actor no puede elegir el propietario o la membresía de otra persona en el body.
- **CA-16** — Dada una cuenta financiera ajena/inexistente, cuando intenta aportar, entonces recibe `404` y no se guarda el aporte.
- **CA-17** — Dado un aporte propio activo, cuando lo modifica con datos válidos, entonces recibe `200` sin cambiar su participante propietario; el comportamiento en planes no activos depende de C-05.
- **CA-18** — Dado un aporte ajeno dentro de un plan visible, cuando intenta editarlo o retirarlo, entonces se rechaza sin cambios. Se propone `404` para acceso de escritura ajeno, por la regla de pertenencia.
- **CA-19** — Dado un monto con más de 2 decimales o más de 12 enteros, cuando registra/actualiza un aporte, entonces recibe `400`, sin redondeo silencioso.

### HU-05: Retirar aportes conservando el historial
Como participante quiero retirar un aporte propio para corregir o recuperar mi ahorro sin perder trazabilidad.

- **CA-20** — Dado un aporte propio activo, cuando lo retira, entonces el estado pasa a `R`, la fila se conserva y deja de contar en el avance y en la suma de aportes activos por cuenta.
- **CA-21** — Dado un aporte de 10000.00 retirado, cuando se consulta la suma activa de su cuenta, entonces el valor es 10000.00 menor que antes; el saldo financiero se obtiene desde M2, no se persiste ni actualiza aquí.
- **CA-22** — Dado un aporte retirado, cuando se vuelve a retirar, el resultado se definirá en C-05; nunca se resta dos veces ni se borra físicamente.

### HU-06: Retirar participantes, cerrar y archivar
Como propietario quiero administrar la composición y el ciclo de vida del plan.

- **CA-23** — Dado un participante con un aporte activo de 20000.00, cuando es retirado del plan, entonces la membresía pasa a `withdrawn`, el aporte continúa `A` y cuenta en el acumulado/saldo; el antiguo participante conserva acceso a sus propios aportes para retirarlos. No puede crear nuevos aportes por estar retirado. No se le concede por eso acceso a aportes ajenos ni administración del plan.
- **CA-24** — Dado un plan cuyo objetivo se alcanza, cuando se procesa el aporte o el propietario solicita cerrar, entonces se aplica el cierre definido en C-01. **Bloqueado por C-01.**
- **CA-25** — Dado un plan propio, cuando lo archiva, entonces recibe `200` y estado `R`; la situación de sus aportes se define en C-05, no se asume que se devuelven.
- **CA-26** — Dado un plan sin dependientes distintos de la membresía automática del propietario, cuando se elimina, se propone borrar primero esa membresía y responder `204`; con otras membresías o cualquier historial de aportes se propone `409`. **Bloqueado por C-06.**

### HU-07: Protección y errores uniformes
Como usuario quiero proteger mis ahorros y comprender los errores de cada acción.

- **CA-27** — Dada una petición sin token válido, cuando accede al módulo, entonces recibe `401` sin HTML.
- **CA-28** — Dado un usuario autenticado sin `SAVINGS_MANAGE`, cuando accede, entonces recibe `403`.
- **CA-29** — Dado un error de negocio/validación, cuando falla la operación, entonces recibe `400` con `ProblemDetail`; duplicados/dependencias reciben `409`, sin exponer datos financieros ajenos.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Visibilidad limitada por participación; recursos ajenos = `404`. | RF32, arquitectura |
| RN-02 | Crear al propietario como participante `accepted`, también en planes individuales. | Modelo M6 |
| RN-03 | Una sola membresía por cuenta y plan; meta individual opcional positiva. | Restricción única, RF31 |
| RN-04 | Para aportar se requiere membresía `accepted` y cuenta financiera propia. | RF27, entidad PlanContribution |
| RN-05 | Solo el autor puede editar/retirar sus aportes. | RF29 |
| RN-06 | Retirar un aporte significa estado `R`, nunca DELETE físico. Solo `A` cuenta en agregados. | RF24, modelo M6 |
| RN-07 | Solo el propietario retira participantes, cierra o archiva el plan. | RF30 |
| RN-08 | Montos positivos `BigDecimal(14,2)`; avances y sumas no se almacenan. | Modelo y convenciones |
| RN-09 | Retirar una membresía no retira sus aportes: el autor conserva la posibilidad de retirar los propios; no puede aportar de nuevo mientras siga `withdrawn`. | Decisión de Juan José, C-02, 2026-11-04; RF27/RF29 |

## 5. Datos calculados

| Dato | Definición | Uso |
|------|------------|-----|
| Acumulado del plan | Suma de aportes con estado `A` de todos sus participantes. | HU-02 |
| Acumulado individual | Suma de aportes `A` de esa membresía. | HU-02, HU-03 |
| Porcentaje del plan | Acumulado / objetivo por 100; propuesta: 2 decimales, sin limitar a 100. Confirmar C-03. | HU-02 |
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

- **Necesita de:** `rest-foundation`; entidades y repositorios de M2 ya existentes; `auth-jwt` para pruebas HTTP reales. `IBalanceService` solo si C-03 exige validar fondos.
- **Ofrece a:** `accounts-categories`, suma de aportes activos por cuenta; `reports`, futuro agregado temporal de ahorro (otro feature, no este commit).
- El cierre/archivo del plan no altera por sí solo la fórmula de saldo: la consulta comprometida filtra por estado del aporte. Cualquier cambio requiere acuerdo con M2.

## 8. Fuera de alcance

- Transferencias bancarias, notificaciones, conversiones de moneda, frontend y reportes completos.
- Implementar JWT, BalanceService o Swagger global; modificar MVC o modelos sin aprobación.

## 9. Preguntas abiertas

- **C-01 [NECESITA ACLARACIÓN]** ¿Cierre manual del propietario o automático al alcanzar la meta? El modelo contiene ambas descripciones; propuesta: manual y solo cuando se alcance la meta.
- **C-02b [NECESITA ACLARACIÓN]** ¿El propietario puede retirar su propia membresía? Propuesta: no, porque debe seguir administrando el plan; no se implementa una transferencia de propiedad implícita.
- **C-03 [NECESITA ACLARACIÓN]** ¿Se permite superar la meta, aportar sin fondos suficientes o desde cuenta archivada? Propuesta a confirmar: permitir superar la meta, mostrar porcentaje real y usar solo cuentas activas; no introducir validación de fondos sin contrato de BalanceService.
- **C-04 [NECESITA ACLARACIÓN]** ¿Solo `accepted` ve el detalle completo? ¿`invited` ve solo su invitación y `rejected`/`withdrawn` dejan de ver el plan? ¿Se puede reinvitar reutilizando la membresía?
- **C-05 [NECESITA ACLARACIÓN]** En planes `C`/`R`, ¿se permiten ediciones o retiros? ¿Retirar dos veces es idempotente? ¿Qué fechas se admiten? Propuesta: retiro idempotente; confirmar las demás transiciones.
- **C-06 [NECESITA ACLARACIÓN]** ¿DELETE de plan sin historial elimina su membresía automática y el plan; con otros dependientes responde `409`? ¿DELETE de participante equivale a retiro lógico? Propuesta: sí para no perder trazabilidad.
- **C-07 [NECESITA ACLARACIÓN]** ¿Un plan individual puede recibir invitados o convertirse en compartido? ¿Puede reducirse la meta por debajo de lo acumulado? Estas acciones no quedan autorizadas por el CRUD genérico.
- **C-08 [NECESITA ACLARACIÓN]** ¿Se permite editar monto/fecha/cuenta de un aporte que ya está `R`, o debe rechazarse con `400` para conservar el historial? Propuesta: rechazar su edición y nunca reactivarlo por PUT. Esta pregunta trata el estado del aporte, independientemente del estado del plan.

## 10. Clarificaciones

### Ronda 1 — 2026-11-04

| Id | Pregunta | Opciones | Decisión | Afecta a |
|----|----------|----------|----------|----------|
| C-02 | ¿Qué ocurre con los aportes al retirar a un participante? | Conservar y permitir retiros propios / retirarlos automáticamente / bloquear salida con aportes | Juan José: «Conservarlos y permitirle retirar sus propios aportes». | CA-23, RN-09; permisos de retiro y agregados |

Se incorporó RN-09 y se concretó CA-23. La pregunta enviada sobre cierre (C-01) todavía no tiene respuesta. Las demás propuestas siguen pendientes: este documento no está Clarificado ni aprobado para implementación.
