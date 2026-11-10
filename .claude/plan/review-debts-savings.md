# Plan: Pendientes de revisión de M5/M6

| Campo | Valor |
|-------|-------|
| Slug | `review-debts-savings` |
| Spec | [review-debts-savings](../specs/review-debts-savings.md) |
| Responsable | Juan José Aponza |
| Rama | `feature/rest-review-debts-savings`, desde origin/develop6cb9755 |
| Estado | Implementado — validado con Maven y Newman |
| Fecha | 2026-11-09 |

## 1. Enfoque y alternativas

Ampliar los servicios/controladores existentes con contratos aditivos. Es la única opción necesaria: otro módulo de reportes duplicaría M7; cambiar entidades almacenaría datos derivables y extendería el alcance. Reutilizar `findPendingDueUntil`/`UpcomingDebtView`, resultados de progreso, bloqueo de plan, mappers, JWT y fixtures existentes.

Tech: Java17, Boot4.1.1, MapStruct1.6.3, JPA/H2, JUnit/Mockito/MockMvc. Mismos permisos, mensajes españoles, nombres ingleses, BigDecimal escala2. No dependencias nuevas ni cambios MVC.

## 2. Contratos

| Endpoint | Permiso | Éxito y salida | Errores |
|----------|---------|---------------|---------|
| GET `/rest/debts/summary` | FINANCE_READ | 200 DebtSummaryResponse | 401/403 |
| GET `/rest/savings-plans/{planId}/progress` | SAVINGS_MANAGE | 200 PlanProgressResponse ampliada | 400/401/403/404 |
| PATCH `/rest/savings-plans/{planId}/participants/me/withdraw` | SAVINGS_MANAGE | 200 PlanParticipantResponse | 400/401/403/404 |

DebtSummaryResponse: BigDecimal totalOwed,totalReceivable; List<UpcomingDebtResponse> overdueDebts,upcomingDebts. Reutilizar campos mínimos ya existentes en UpcomingDebtResponse sin dependencias de controladorM7. Servicio devuelve DebtSummary con listas de `service/result/UpcomingDebt`, DTO se arma en controlador. Si la reutilización exige depender de una capa superior, crear solo el record interno equivalente, no pasar DTO al servicio.

PlanProgress/PlanProgressResponse agregan BigDecimal remainingAmount,monthlyRequired antes de participants. ParticipantProgress/ParticipantProgressResponse agregan String participantName junto a participantId. Se actualizan constructores y consumidores existentes en pruebas.

## 3. Repositorios y servicios

IDebtRepository.findSummaryTotals(Long actor): proyección DebtSummaryTotals con totalOwed/totalReceivable. JPQL usa SUM de totales por tipo menos SUM de pagos del mismo tipo/cuenta/estadoP mediante subconsultas; COALESCE en cada suma, evita multiplicación de deuda al hacer join con varios pagos.

Reutilizar findPendingDueUntil(actor,hoy+30) para listas; agrupar según dueDate antes de hoy o desde hoy. IDebtService.getSummary(Long actor), validación de actor positivo; lectura transaccional REPEATABLE_READ para que totales/listas no mezclen commits. Totales numéricos agregados en repositorio, no sumas de colecciones Java. Ningún cambio a consumidores existentes de M7.

ISavingsPlanService.getProgress conserva pertenencia y lecturas de miembros. Mantener agregados existentes agrupado y global dentro de una transacción REPEATABLE_READ para una única instantánea, incluidas metas y nombres; no sumar entidades Java. RF25: max(meta-total,0), meses completos ChronoUnit.MONTHS.between(hoy,objetivo), divisor mínimo1 si vigente, cuota con CEILING a2decimales; null si objetivo anterior a hoy. Método interno puro monthlyRequired(remaining,today,targetDate) para probar calendario con fechas fijas. Reloj de hoy America/Bogota; evitar refactor global de Jhostin, pruebas con fechas relativas o reloj fijo local si se necesita sin alterar otras clases.

IPlanParticipantService.withdrawSelf(Long actor,Long planId): lock de plan, resolver membresía del actor; no propietario; planA; accepted→withdrawn, withdrawn→mismafila, otros400. No delegar a withdraw propietario, que exige owner. Conservar aportes y permisos históricos. Usar @Transactional; permisos en controlador.

## 4. Pruebas y foco

- Resumen JPA: dos abonos misma deuda sin duplicar totales, D/A, cerrada, usuario ajeno, cero; límiteayer/hoy/hoy+30/hoy+31. MockMvc con JWT real, 401/403, ruta summary no capturada como id.
- Progreso: sin aportes, parciales, sobre meta, aportesR, individualGoal null y nombres; cambio de mes/diciembre/febrero, fechaobjetivovencida; suma global coincide con individual aunque haya escritura concurrente.
- Retiro: accepted, repeated, propietario, ajeno, invited/rejected, C/R; retiro simultáneo con aporte serializa por mismo lock; acceso después del retiro y reinvitación mismafila.
- Regresión: CRUD M5/M6, reportes M7 y MVC existentes en suite completa.
- Fixture propio, sin INSERT nuevos a data.sql ni ids fijos de semilla en Postman. Reutilizar TestAccounts/TestTokens, repositorios y builders de tests.

## 5. Postman

Usar colección única de develop y workspace compartido: mantener carpetas0/1/2/3/6/7. Agregar4/5 con variables prefijadas debt*/plan*, fechas Bogotá, logins en carpeta0; segundo usuario allí si falta. Verificar saldoM2 antes/aporte/después de retiro. Incluir400/401/403/404/409, resumen, avance y retirada voluntaria; limpieza de deudas tras pagos y planvacío, conservar planes con historial.

Excepción explícita autorizada por Juan José el2026-11-09: generar carpetas4/5 con script reproducible y validarlas con Newman, preservando objetos de carpetas ajenas y logins previos. Añadir solo el login auxiliar de Mateo en carpeta0. No se acredita exportación de workspace; Newman sustituye el requisito local de Runner para esta entrega.

## 6. Verificación y riesgos

Cada tarea: RED real → implementación → pruebas específicas → `./mvnw clean test` → commit Conventional. Final `./mvnw clean verify`, cobertura medida, Runner, smoke WAR/MVC. Estados Implementado solo cuando esos entregables estén verificados. C-01 resuelta; la validación Postman se completó con Newman mediante la excepción autorizada. Respetar cambios concurrentes de Jhostin en clocks/ownership; la rama no importa sus refactors aún no integrados.

## 7. Continuación Swagger — 2026-11-09

Juan José pidió completar la documentación de sus cinco controladores con la infraestructura rest-docs ya integrada. Se adopta la guía existente, sin nuevo diseño funcional ni infraestructura. T06 documenta M5/M6 y amplía comprobaciones de completitud en OpenApiDocsIntegrationTest. Rama feature/rest-docs-debts-savings desde develop1cbf2be. Compilación sin tests y comprobación HTTP del descriptor/UI; no se atribuye ejecución de JUnit al cambio.
