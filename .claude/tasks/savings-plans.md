# Tasks: Planes de ahorro, participantes y aportes

| Campo | Valor |
|-------|-------|
| Slug | `savings-plans` |
| Plan | [Planes de ahorro, participantes y aportes](../plan/savings-plans.md) |
| Spec | [Planes de ahorro, participantes y aportes](../specs/savings-plans.md) |
| Responsable | C — Juan José Aponza |
| Estado | Implementado — Swagger M5/M6 completado en revisión T06 |
| Última actualización | 2026-11-09 |
| Rama | `feature/rest-savings-plans` |

## Condición de ejecución

Políticas C-01..C-09 y petición de terminar registradas el 2026-11-05: spec Clarificada y plan aprobado. Ejecutar las tareas con pruebas sin marcar trabajo futuro como implementado.

Orden: repositorios → servicios y pruebas → DTOs/mappers → controladores → Postman → verificación.
Una tarea autorizada por iteración, pruebas en el mismo commit. Antes de cada commit de implementación: `./mvnw clean test` (PowerShell: `.\mvnw.cmd clean test`); al cerrar: `./mvnw clean verify`. No tocar MVC, módulos ajenos ni archivos generados a mano.

Para cada tarea de código: escribir primero pruebas con los casos nombrados, comprobar el fallo por comportamiento ausente, implementar lo mínimo, ejecutar pruebas específicas y suite completa. No inventar fallos para comportamientos existentes. Registrar evidencia real en el informe final.

Los comandos de git push, PR y merge los ejecuta la persona, según las convenciones del equipo.

## Progreso

- [x] T00 — Aclarar la spec y aprobar el plan
- [x] T01 — Consultas de planes y membresías
- [x] T02 — Agregados y consulta de aportes para saldo
- [x] T03 — Creación y consulta de planes con progreso
- [x] T04 — Servicio de participantes e invitaciones
- [x] T05 — Actualización, borrado, cierre y archivo de planes
- [x] T06 — Servicio CRUD y retiro lógico de aportes
- [x] T07 — DTOs y mapper de planes
- [x] T08 — DTOs y mapper de participantes
- [x] T09 — DTOs y mapper de aportes
- [x] T10 — Respuestas de progreso e invitaciones
- [x] T11 — Controlador de planes
- [x] T12 — Controlador de participantes e invitaciones
- [x] T13 — Controlador de aportes
- [x] T14 — Postman de planes y coordinación de saldo
- [x] T15 — Verificación, JaCoCo e informe

---

## T00 — Aclarar la spec y aprobar el plan

**Cubre:** C-01/C-02b/C-03..09

**Depende de:** —

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `.claude/specs/savings-plans.md`
- `.claude/plan/savings-plans.md`
- `.claude/tasks/savings-plans.md`

**Cambios**

Conservar C-02 aprobada y la ronda 2: cierre manual al alcanzar meta, exceso permitido, cuentas activas sin validar fondos por ahora, privacidad por accepted, reinvitación con misma fila, propietario no retirado, bloqueo C/R con retiros propios, retiro idempotente, aporte R no editable, borrado seguro y modalidad protegida tras aportar. Resolver C-09 y revisar el diseño actualizado. Confirmar con M2 la suma ofrecida; BalanceService no bloquea este feature con la política aprobada.

**Validación**

Spec Clarificada y plan Aprobado por la persona; ningún bloqueo de negocio omitido.
No ejecutar código hasta aprobar los documentos.


**Commit previsto:** `docs(savings-plans): clarify savings lifecycle (savings-plans T00)`

---

## T01 — Consultas de planes y membresías

**Cubre:** E1/E2/E7..13/E22; RN-01/02/03/07/09

**Depende de:** T00

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/repository/ISavingsPlanRepository.java`
- `src/main/java/com/icesi/repository/IPlanParticipantRepository.java`
- `src/test/java/com/icesi/repository/SavingsPlanRepositoryTest.java`
- `src/test/java/com/icesi/repository/PlanParticipantRepositoryTest.java`

**Cambios**

Consultas del §5, visibilidad aprobada y lock de plan. Probar miembros según estado, ids de padre incorrectos, invitaciones propias y restricción única. Los aportes propios históricos no se restringen mediante el join de membresía aceptada.

**Validación**

Consultas aíslan usuarios; duplicación de membresía viola única; lock usable dentro de transacción.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(savings-plans): add owned plan and membership queries (savings-plans T01)`

---

## T02 — Agregados y consulta de aportes para saldo

**Cubre:** E6/E14/E15; CA-07/08/20/21/23

**Depende de:** T01

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/repository/IPlanContributionRepository.java`
- `src/main/java/com/icesi/repository/projection/ParticipantContributionTotal.java`
- `src/test/java/com/icesi/repository/PlanContributionRepositoryTest.java`

**Cambios**

Agregar consultas del §5 y proyección con Long getParticipantId() y BigDecimal getTotal(). Agrupar por participante para progreso. sumActiveContributionsByAccount(Long financialAccountId) filtra solo aporte A, sin excluir plan cerrado o membresía withdrawn.

**Validación**

Con A 30000/20000 y R 10000, suma 50000; cero sin filas; cuentas separadas; retirada de membresía no cambia suma.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(savings-plans): add active contribution aggregates (savings-plans T02)`

---

## T03 — Creación y consulta de planes con progreso

**Cubre:** E1/E2/E3/E6; CA-01/02/06..09

**Depende de:** T02

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/service/ISavingsPlanService.java`
- `src/main/java/com/icesi/service/impl/SavingsPlanServiceImpl.java`
- `src/main/java/com/icesi/service/result/PlanProgress.java`
- `src/main/java/com/icesi/service/result/ParticipantProgress.java`
- `src/test/java/com/icesi/mocks/SavingsPlanServiceImplTest.java`

**Cambios**

Crear plan y dueño accepted atómicamente. Consultar solo visibles y calcular progreso con agregados. Implementar firmas restantes en T05, sin stubs que devuelvan null: introducir métodos al implementar cada capacidad. Probar meta individual null y acumulado sin filas.

**Validación**

Creación tiene una única membresía accepted, rollback sin plan parcial; objetivo100000/acumulado50000 = 50.00; ajeno404.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(savings-plans): implement plan creation and progress (savings-plans T03)`

---

## T04 — Servicio de participantes e invitaciones

**Cubre:** E7..13/E22; CA-10..14/23; RN-09

**Depende de:** T03

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/service/IPlanParticipantService.java`
- `src/main/java/com/icesi/service/impl/PlanParticipantServiceImpl.java`
- `src/test/java/com/icesi/mocks/PlanParticipantServiceImplTest.java`

**Cambios**

Implementar firmas del §6 con dueño, correo destinatario y transiciones aprobadas. Invitación ajena no se responde; meta opcional valida. Retirar cambia membresía a withdrawn y conserva cada aporte A; no tocar importes ni estado del aporte.

**Validación**

Happy/error por método; participante retirado no crea aportes; id bajo otro plan404; permisos del owner para retirar membresías según RN-07/RF30; el autor conserva retiro de sus aportes propios según C-02b.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(savings-plans): implement participant lifecycle (savings-plans T04)`

---

## T05 — Actualización, borrado, cierre y archivo de planes

**Cubre:** E4/E5/E20/E21; CA-04/05/24..26

**Depende de:** T04

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/service/ISavingsPlanService.java`
- `src/main/java/com/icesi/service/impl/SavingsPlanServiceImpl.java`
- `src/test/java/com/icesi/mocks/SavingsPlanServiceImplTest.java`

**Cambios**

Implementar las firmas pendientes con la política aprobada. Aplicar bloqueo consistente con aportes. Borrado/dependientes y membresía automática según C-06. No asignar status directamente desde CRUD general.

**Validación**

Pruebas de cada transición válida/inválida, owner/ajeno, meta editada y plan individual según decisiones registradas.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(savings-plans): enforce plan lifecycle rules (savings-plans T05)`

---

## T06 — Servicio CRUD y retiro lógico de aportes

**Cubre:** E14..19; CA-14..23

**Depende de:** T05; sin dependencia actual de BalanceService

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/service/IPlanContributionService.java`
- `src/main/java/com/icesi/service/impl/PlanContributionServiceImpl.java`
- `src/test/java/com/icesi/mocks/PlanContributionServiceImplTest.java`
- `src/test/java/com/icesi/repository/PlanContributionConcurrencyTest.java`

**Cambios**

Implementar firmas del §6 y políticas aprobadas de estado/fechas. Cuenta propia y membresía accepted para crear; solo autor modifica/retira. Permitir lectura/retirada de aportes propios a withdrawn sin exponer el resto del plan. Probar PUT de aporte R según C-08 y que nunca lo reactive implícitamente. Lock del plan compartido con cierre; probar transacciones reales.

**Validación**

Aporte R sigue existiendo y no suma; retirado conserva A hasta retirarlo; no aporta nuevo; ajeno404; cierre concurrente coherente.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(savings-plans): implement private contributions and withdrawals (savings-plans T06)`

---

## T07 — DTOs y mapper de planes

**Cubre:** E1..5; CA-01/03

**Depende de:** T03

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/dto/request/SavingsPlanRequest.java`
- `src/main/java/com/icesi/dto/response/SavingsPlanResponse.java`
- `src/main/java/com/icesi/mapper/SavingsPlanMapper.java`
- `src/test/java/com/icesi/mapper/SavingsPlanMapperTest.java`

**Cambios**

Records del §3 y mapper de dos métodos; ignorar id/owner/status/participants. Pruebas de validación monto, shared, nombre y fecha; convertir códigos Character/String.

**Validación**

Campos de control no son manipulables; mapper no expone entidades ni credenciales.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(savings-plans): add plan DTOs and mapper (savings-plans T07)`

---

## T08 — DTOs y mapper de participantes

**Cubre:** E8..13/E22; CA-10/13

**Depende de:** T04

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/dto/request/PlanParticipantRequest.java`
- `src/main/java/com/icesi/dto/request/ParticipantGoalRequest.java`
- `src/main/java/com/icesi/dto/response/PlanParticipantResponse.java`
- `src/main/java/com/icesi/mapper/PlanParticipantMapper.java`
- `src/test/java/com/icesi/mapper/PlanParticipantMapperTest.java`

**Cambios**

Correo del destinatario + meta opcional; mapper ignora plan/cuenta/id/status/colecciones. Response mínimo con nombre participante/planId; no correo ni cuenta completa.

**Validación**

Email inválido400; meta null permitida, cero/negativa rechazada; relaciones no se inventan en mapper.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(savings-plans): add participant DTOs and mapper (savings-plans T08)`

---

## T09 — DTOs y mapper de aportes

**Cubre:** E14..19; CA-15..19

**Depende de:** T06

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/dto/request/PlanContributionRequest.java`
- `src/main/java/com/icesi/dto/response/PlanContributionResponse.java`
- `src/main/java/com/icesi/mapper/PlanContributionMapper.java`
- `src/test/java/com/icesi/mapper/PlanContributionMapperTest.java`

**Cambios**

Request cuenta/monto/fecha; response sin datos privados de la cuenta financiera. Mapper aplana plan/participante, ignora autor/estado/id en entrada.

**Validación**

Precisión de entrada validada, ids de relaciones solo escalares; no se filtra financialAccount de otros por response.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(savings-plans): add contribution DTOs and mapper (savings-plans T09)`

---

## T10 — Respuestas de progreso e invitaciones

**Cubre:** E6/E7; CA-07/08/12

**Depende de:** T03/T04

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/dto/response/PlanProgressResponse.java`
- `src/main/java/com/icesi/dto/response/ParticipantProgressResponse.java`
- `src/main/java/com/icesi/dto/response/PlanInvitationResponse.java`

**Cambios**

Definir los tres records del §3. No introducir cálculo de negocio en records ni publicar ids de cuentas de otros. Los controladores construirán desde resultados de servicio/entidades autorizadas; sus pruebas van en T11/T12.

**Validación**

Compila; campos coinciden con plan y respuestas cubiertas por pruebas de controlador en T11/T12.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(savings-plans): define progress and invitation responses (savings-plans T10)`

---

## T11 — Controlador de planes

**Cubre:** E1..6/E20/E21; HU-01/02/06/07

**Depende de:** T05/T07/T10

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/controller/rest/SavingsPlanRestController.java`
- `src/test/java/com/icesi/controller/rest/SavingsPlanRestControllerTest.java`

**Cambios**

Exponer contrato con principal SecurityUser, @Valid y permiso por método. Servicios calculan progreso; controlador transforma resultado a response. Swagger solo cuando rest-docs esté integrado.

**Validación**

MockMvc: 200/201+Location/204 y 400/401/403/404/409; ninguna inyección de repositorio en controlador.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(savings-plans): expose plan REST endpoints (savings-plans T11)`

---

## T12 — Controlador de participantes e invitaciones

**Cubre:** E7..13/E22; HU-03/06/07

**Depende de:** T08/T10/T11

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/controller/rest/PlanParticipantRestController.java`
- `src/test/java/com/icesi/controller/rest/PlanParticipantRestControllerTest.java`

**Cambios**

Mapear /rest/savings-plans/invitations y subrutas /{planId}/participants, con accept/reject del actor. E22 y E13 comparten servicio de retiro, sin duplicación.

**Validación**

Pruebas de invitación, aceptación/rechazo por tercero, duplicado409, padre incorrecto404 y datos mínimos para invitado.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(savings-plans): expose participation REST endpoints (savings-plans T12)`

---

## T13 — Controlador de aportes

**Cubre:** E14..19; HU-04/05/07

**Depende de:** T09/T11

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/controller/rest/PlanContributionRestController.java`
- `src/test/java/com/icesi/controller/rest/PlanContributionRestControllerTest.java`

**Cambios**

Exponer CRUD y acción withdraw; DELETE reutiliza retiro lógico con 204. Filtro mine para lectura propia histórica; principal nunca elegido desde body.

**Validación**

Pruebas 201/200/204 y 400/401/403/404; withdrawn retira solo lo propio; el plan no concede permiso para editar aportes de otro.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(savings-plans): expose contribution REST endpoints (savings-plans T13)`

---

## T14 — Postman de planes y coordinación de saldo

**Cubre:** Todas las HU; contrato M2

**Depende de:** T12/T13 + auth-jwt y cuentas operativos

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/test/postman/finanzas-personales.postman_collection.json`

**Cambios**

Crear carpeta Planes de ahorro en workspace compartido. Variables por recurso/tokens de dos usuarios y aislamiento. Comprobar retiro de membresía conserva suma y retirar aporte la reduce; validar saldo con endpoint M2 si existe. Exportar desde Postman sin editar JSON manualmente.

**Validación**

Runner cubre 400/401/403/404/409, accepted/invited/withdrawn, avance, cierre/archivo y retiro; no declara saldo M2 validado si ese endpoint no existe.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `test(savings-plans): add savings Postman scenarios (savings-plans T14)`

---

## T15 — Verificación, JaCoCo e informe

**Cubre:** Toda la spec

**Depende de:** T14; Swagger diferido si falta rest-docs

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `.claude/tasks/savings-plans-report.md`
- `.claude/specs/savings-plans.md`
- `.claude/plan/savings-plans.md`
- `.claude/tasks/savings-plans.md`

**Cambios**

Revisar trazabilidad, ejecutar clean verify y medir cobertura de las clases propias. Registrar Runner, concurrencia, contratos y regresión MVC. Agregar documentación de nuestros métodos cuando rest-docs exista; no implementar su infraestructura.

**Validación**

Todas las reglas aceptadas con prueba válida/inválida, build verde y Runner exitoso. Actualizar Implementado solo si lo declarado se verificó; pendientes externos explícitos.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.
Ejecutar además `./mvnw clean verify` y registrar la cobertura medida, sin excluir clases para subir el porcentaje.

**Commit previsto:** `docs(savings-plans): record verification results (savings-plans T15)`

## Entrega y seguimiento

- Dependencias de auth-jwt/Swagger/Postman se verifican en el momento de ejecutar; las secciones objetivo de memory no prueban que existan.
- Si aparece un caso no especificado, volver a clarify; no ampliar el alcance por cuenta propia.
- Estados finales y reporte solo reflejan trabajo realizado. Este primer commit no completa ninguna tarea de implementación.

## Seguimiento de ejecución — 2026-11-06

T00–T13 completados y verificados con commits por tarea; `bash mvnw clean test` y `bash mvnw clean verify`: 431 pruebas sin fallos/errores/omitidas. T15 tiene verificación técnica/JaCoCo/MVC registrada. T14 (Postman compartido, exportación y Runner autenticado) y cierre integral de T15 permanecen pendientes; el estado global no se cambia a Implementado. Véase [informe](../tasks/savings-plans-report.md).

## Cierre de implementación y verificación — 2026-11-09

- **Estado de entrega:** Implementado (código base M6 en develop; revisión feature agrega RF25/RF28/RF30).
- **Reglas de negocio consolidadas:**
  - Meta mensual calculada con meses COMPLETOS entre hoy y targetDate (`ChronoUnit.MONTHS.between(today, targetDate)`). Si la meta está vigente pero tiene menos de 1 mes restante, el divisor es mínimo 1. Si la meta ya venció (`targetDate < today`), el valor retornado es `null`. Redondeo con `CEILING` a 2 decimales.
  - Cada participante incluye `participantName` en las respuestas de progreso y miembros.
  - El retiro voluntario de participante aceptado (pasa de `accepted` a `withdrawn` en un plan A) conserva intactos sus aportes en el acumulado/avance del plan y el usuario conserva el acceso a consultar y retirar sus propios aportes.
  - En M2, archivar una cuenta financiera usa `PUT /rest/accounts/{id}` enviando `status: "R"` (no `PATCH /rest/accounts/{id}/archive`).
- **Verificación técnica:** `./mvnw clean verify` ejecuta 1061 pruebas con 0 fallos y 0 errores.
- **Colección de Postman:** Script `node src/test/postman/generate-debts-savings.cjs` verificado con `node --test src/test/postman/generate-debts-savings.test.cjs` (4/4 pruebas verdes). Colección completa verificada con `npx --yes newman@6.2.3 run src/test/postman/finanzas-personales.postman_collection.json` (310 requests, 807 assertions, 0 fallos; carpeta `5 - Planes de ahorro` con 78 requests + login de Mateo).
- **Alcance y dependencias:** Autenticación JWT integrada operando; Swagger/OpenAPI fuera de alcance y diferido a `rest-docs`; PostgreSQL y despliegue fuera de alcance. No se afirma exportación directa desde el workspace de Postman.
