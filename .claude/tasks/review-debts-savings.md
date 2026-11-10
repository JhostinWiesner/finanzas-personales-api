# Tasks: Pendientes de revisión de M5/M6

| Campo | Valor |
|-------|-------|
| Slug | review-debts-savings |
| Plan | [review-debts-savings](../plan/review-debts-savings.md) |
| Spec | [review-debts-savings](../specs/review-debts-savings.md) |
| Rama | feature/rest-review-debts-savings |
| Estado | Implementado — T01–T06 completos, Swagger M5/M6 verificado |
| Fecha | 2026-11-09 |

## Progreso

- [x] T01 — Resumen de deudas RF22
- [x] T02 — Avance RF25/RF28
- [x] T03 — Retiro voluntario RF30
- [x] T04 — Postman M5/M6
- [x] T05 — Verificación y entrega
- [x] T06 — Swagger de controladores M5/M6

## T01 — Resumen (HU-01, CA-01..04)

Modificar repository/IDebtRepository.java, service/IDebtService.java, service/impl/DebtServiceImpl.java y controller/rest/DebtRestController.java. Crear repository/projection/DebtSummaryTotals.java, service/result/DebtSummary.java y dto/response/DebtSummaryResponse.java. Reutilizar UpcomingDebt existente. Extender tests repository/DebtRepositoryTest.java, mocks/DebtServiceImplTest.java y controller/rest/DebtRestControllerTest.java; nuevo controller/rest/DebtSummaryRestControllerTest.java y extender repository/DebtPaymentConcurrencyTest.java para aislamiento/instantánea reutilizando su fixture.

Escribir pruebas de campos/ruta ausentes y observar RED; implementar agregados/filtro actor/ventanas/instantánea; comprobar tiposD/A, cero, abonosmúltiples, cerradas, ajenos, JWT401/403. Ejecutar `.\mvnw.cmd clean test`.

Commit: `feat(review-debts-savings): add private debt summary (review-debts-savings T01)`.

## T02 — Avance (HU-02, CA-05..09; depende C-01)

Modificar service/result/PlanProgress.java, ParticipantProgress.java, dto/response/PlanProgressResponse.java, ParticipantProgressResponse.java, service/impl/SavingsPlanServiceImpl.java, controller/rest/SavingsPlanRestController.java y sus tests en mocks/ y controller/rest/. Crear service/impl/SavingsMonthlyRequirementTest.java para calendario puro y controller/rest/ReviewSavingsRestControllerTest.java para regresiones aisladas y extender repository/PlanContributionConcurrencyTest.java para instantánea si procede. Actualizar consumidores de constructores localizados por rg, sin cambiar contratos de otros endpoints.

RED por campos/cálculo ausentes; implementar fórmula aprobada y participantName. Probar cero/sobre-meta/null/meses-límite/nombres/privacidad/concurrencia. `.\mvnw.cmd clean test`.

Commit: `feat(review-debts-savings): complete savings progress (review-debts-savings T02)`.

## T03 — Retiro propio (HU-03, CA-10..13)

Modificar service/IPlanParticipantService.java, service/impl/PlanParticipantServiceImpl.java y controller/rest/PlanParticipantRestController.java. Extender mocks/PlanParticipantServiceImplTest.java, controller/rest/PlanParticipantRestControllerTest.java y repository/PlanContributionConcurrencyTest.java. Actualizar RN-07/CA de spec savings-plans y texto RF30 en docs/modelo_datos.md para reflejar nueva excepción propia, sin ampliar la administración de terceros.

RED por ruta/método ausentes; implementar bajo lock compartido y sin tocar aportes. Comprobar actor desde JWT, accepted/repetido/propietario/invitado/ajeno/C/R y conservación de suma/lectura propia. `.\mvnw.cmd clean test`.

Commit: `feat(review-debts-savings): allow voluntary participation withdrawal (review-debts-savings T03)`.

## T04 — Postman (HU-04, CA-14..15; depende T01..03)

Excepción autorizada por Juan José: generar src/test/postman/finanzas-personales.postman_collection.json mediante nuevo src/test/postman/generate-debts-savings.cjs y pruebas src/test/postman/generate-debts-savings.test.cjs (fechas persistidas, escenario R aislado, idempotencia y preservación); actualizar guías .claude/tasks/debts-postman.md y savings-plans-postman.md si existen. Completar carpetas4/5 con script y ejecutar Newman de principio a fin sobre devnuevo, con variables por recurso y errores esperados. Probar efectos sobre BalanceService integrado. Preservar carpetas ajenas; registrar Newman como Newman, sin afirmar exportación/Runner de workspace. `.\mvnw.cmd clean test`.

Commit: `test(review-debts-savings): add debt and savings Postman folders (review-debts-savings T04)`.

## T05 — Verificación (toda la spec)

Crear .claude/tasks/review-debts-savings-report.md con reutilización, bitácora y evidencia. Actualizar spec/plan/tasks, AGENTS.md y memory/architecture.md, y estado real de tareas anteriores M5T08/M6T14 solo si Newman verifica la colección completa (excepción autorizada). Agregar comandos de ejecución a README.md.

`.\mvnw.cmd clean verify`; revisión independiente de cambios; cobertura de clases propias sin alterar exclusiones; WAR/MVC/JWT; Runner. Swagger diferido mientras rest-docs esté ausente. Nunca marcar trabajo externo sin evidencia ni hacer push/PR/merge.

Commit: `docs(review-debts-savings): record verification (review-debts-savings T05)`.

## T06 — Swagger M5/M6 (autorizado por Juan José el 2026-11-09)

Dependencia rest-docs integrada en develop1cbf2be, springdoc3.2.0 y OpenApiConfig existentes. Rama de continuación: feature/rest-docs-debts-savings. Aplicar guía Swagger actual de conventions.md sin modificar contratos, DTOs, servicios, seguridad ni dependencias.

Archivos: controller/rest/DebtRestController.java, DebtPaymentRestController.java, SavingsPlanRestController.java, PlanParticipantRestController.java y PlanContributionRestController.java; src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java; memory/architecture.md, AGENTS.md y este informe/plan/tareas. Cinco tags: Deudas, Abonos de deudas, Planes de ahorro, Participantes de planes, Aportes de planes.

Añadir @Tag, @SecurityRequirement(bearerAuth), @Operation con resumen/semántica española, @ApiResponse de éxito/errores reales,201 con esquema y204/401 sin contenido. Ocultar cada SecurityUser con @Parameter(hidden=true); describir mine y la autoría/privacidad de aportes. Extender tabla de completitud existente a todas las operaciones M5/M6 y cinco tags. No excluir pruebas ni cambiar sus garantías.

Validación por preferencia de rapidez de Juan José: compilar/empaquetar con -DskipTests sin ejecutar JUnit/Newman; comprobar directamente Swagger UI/JSON, etiquetas, resúmenes, bearer, esquemas, errores y ausencia del principal. Actualizar reporte distinguiendo esa verificación de una suite ejecutada. El usuario ejecutará los tests.

Commit: docs(rest-docs): document debt and savings endpoints (review-debts-savings T06). Sin push/PR/merge en esta tarea salvo petición explícita.
