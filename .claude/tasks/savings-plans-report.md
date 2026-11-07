# Informe de implementación: Planes de ahorro

Estado: en curso. Rama: `feature/rest-savings-plans`. Fecha: 2026-11-06.

## Análisis de reutilización

- Se reutilizan las entidades SavingsPlan, PlanParticipant y PlanContribution sin cambios; SecurityUser, las excepciones y RestExceptionHandler; el patrón REST/MapStruct y las pruebas HTTP de M5.
- Se extienden exclusivamente los tres repositorios M6 con las consultas del plan. Las cuentas financieras se resuelven con findById y se comprueba su propietario en el servicio, sin modificar M2.
- Se crean los tres servicios, records de resultados, DTOs, mappers y controladores previstos: no existen implementaciones M6 reutilizables.
- La spec está Clarificada y el plan Aprobado; C-01..C-09 ya están resueltas. El texto de T00 que dice «Resolver C-09» quedó desactualizado frente a la ronda 3. Se aplica la decisión existente, sin volver a pedirla.
- Se recuperaron los commits hasta abecc24 desde Documentos/PROYECTO; esa copia se conserva intacta.
- Postman CLI está instalado pero no tiene sesión autenticada ni herramientas MCP de Postman disponibles. No se puede acreditar edición/exportación del workspace compartido con acceso local solamente. Swagger sigue diferido, JWT no está integrado en esta rama.

## Bitácora

La evidencia se añadirá después de cada validación real. No se declara Implementado mientras queden entregables pendientes.

- T01: consultas de planes/membresías y pruebas JPA. `bash mvnw clean test`: 324 pruebas, 0 fallos/errores/omitidas, BUILD SUCCESS (2026-11-06).
- T02: agregados activos/proyección e historial propio. RED real: faltaban métodos de repositorio; GREEN `bash mvnw clean test`: 325 pruebas, 0 fallos/errores/omitidas.

## Decisiones de implementación y evidencia RED/GREEN

- RN-07 es vinculante para retiro de **membresías**: solo propietario; incluso un miembro accepted no se retira a sí mismo mediante estos endpoints. El texto ambiguo de T04 se interpreta frente a la spec. El retiro de **aportes propios** sigue permitido tras retiro/reinvitación y planes C/R.
- El contrato existente de `invite` conserva firma: en alta persiste el candidato recibido (asignándole id); en reinvitación devuelve la fila existente sin persistir el candidato. El controlador usa el id del candidato para responder 201 o 200 sin consultas de repositorio.
- RED real T02: métodos de repositorio ausentes (`/tmp/m6-t02-red.log`). RED de ensamblado de servicios/DTOs: símbolos aún ausentes (`/tmp/m6-t03-dto-red.log`, `/tmp/m6-services-red.log`); esos logs demuestran ausencia de contrato, no un fallo de negocio ejecutado.
- RED de regresión de CA-17: 1 fallo por 404 en vez de 400 (`/tmp/m6-ca17-red.log`). RED de privacidad: 3 fallos por 400 en vez de 404 (`/tmp/m6-privacy-red.log`). Se corrigieron estado de membresía y orden de autorización; suite posterior 430 pruebas sin fallos/errores/omitidas (`/tmp/m6-all-green2.log`).
- Concurrencia/atomicidad: cuatro pruebas H2 reales verifican espera del bloqueo al cerrar/crear, retiros concurrentes idempotentes, rollback de creación si falla membresía automática y rollback de retiro tras flush. No se presenta H2 como prueba PostgreSQL.
- T03: implement plan creation and progress. `bash mvnw clean test`: Tests run: 329, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS. Log local `/tmp/m6-task-03-clean-test.log`.
- Interpretación técnica C-07: sin aportes, cambiar S→N se bloquea por otras membresías invited/accepted, no por filas rejected/withdrawn históricas. No se añade una restricción que la spec no exige; se conserva historial y se añade regresión.
- T04: implement participant lifecycle. `bash mvnw clean test`: Tests run: 341, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS. Log local `/tmp/m6-task-04-clean-test.log`.
- T05: enforce plan lifecycle rules. `bash mvnw clean test`: Tests run: 348, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS. Log local `/tmp/m6-task-05-clean-test.log`.
- T06: implement private contributions and withdrawals. `bash mvnw clean test`: Tests run: 361, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS. Log local `/tmp/m6-task-06-clean-test.log`.
- T07: add plan DTOs and mapper. `bash mvnw clean test`: Tests run: 376, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS. Log local `/tmp/m6-task-07-clean-test.log`.
- T08: add participant DTOs and mapper. `bash mvnw clean test`: Tests run: 387, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS. Log local `/tmp/m6-task-08-clean-test.log`.
- T09: add contribution DTOs and mapper. `bash mvnw clean test`: Tests run: 396, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS. Log local `/tmp/m6-task-09-clean-test.log`.
- T10: define progress and invitation responses. `bash mvnw clean test`: Tests run: 396, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS. Log local `/tmp/m6-task-10-clean-test.log`.
- T11: expose plan REST endpoints. `bash mvnw clean test`: Tests run: 409, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS. Log local `/tmp/m6-task-11-clean-test.log`.
- T12: expose participation REST endpoints. `bash mvnw clean test`: Tests run: 421, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS. Log local `/tmp/m6-task-12-clean-test.log`.
- T13: expose contribution REST endpoints. `bash mvnw clean test`: Tests run: 431, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS. Log local `/tmp/m6-task-13-clean-test.log`.
