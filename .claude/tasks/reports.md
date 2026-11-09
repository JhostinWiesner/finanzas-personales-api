# Tasks: Reportes

| Campo | Valor |
|-------|-------|
| Slug | `reports` |
| Plan | [`plan/reports.md`](../plan/reports.md) |
| Spec | [`specs/reports.md`](../specs/reports.md) |
| Responsable | B — Daniel |
| Rama | `feature/rest-reports` (desde `develop`) |
| Estado | Implementado |
| Bloqueos externos | T08 a T11 necesitan `budgets` (PR #23) unido a `develop` y traído a esta rama: el resumen usa `IBudgetService.getExecutions`, `BudgetExecution` y `BudgetExecutionResponse`, y Postman usa `seedIncomeCategoryId`. T01 a T07 no dependen de él. |

## Progreso

- [x] T01 — Consultas de movimientos para reportes
- [x] T02 — Consulta de deudas próximas a vencer [P]
- [x] T03 — Consultas de aportes propios [P]
- [x] T04 — `ReportService`: distribución de gastos y comparación de ingresos y gastos
- [x] T05 — `ReportService`: evolución del ahorro
- [x] T06 — DTOs y mapper de distribución, comparación y evolución
- [x] T07 — `ReportRestController`: R2, R3 y R4
- [x] T08 — `ReportService`: resumen del mes
- [x] T09 — DTOs y mapper del resumen
- [x] T10 — `ReportRestController`: R1
- [x] T11 — Carpeta `6 - Reportes` de Postman
- [x] T12 — Verificación final
- [x] T13 — Extraer la validación de periodo a `util/PeriodPolicy`

Orden: T01 va primero; T02 y T03 son independientes entre sí y de T01. T04 requiere T01; T05 requiere T03 y T04 (extiende `IReportService`); T06 requiere T04 y T05; T07 requiere T06. T08 requiere T02, T04 y `budgets` en esta rama; T09 requiere T06 y T08; T10 requiere T07 y T09; T11 requiere T07 y T10. `data.sql` no cambia (plan §9). No se tocan `controller/mvc`, `templates/` ni `WebSecurityConfig`, y las entidades no cambian. Sin anotaciones de Swagger, porque `rest-docs` aún no está en `develop`. Pruebas con `@DisplayName` en español citando CA/RN. Sin comentarios ni Javadoc en las clases.

---

## T01 — Consultas de movimientos para reportes

**Cubre:** plan §5; RN-03, RN-04, RN-05, RN-12; CA-11, CA-12, CA-16, CA-19, CA-20
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/ITransactionRepository.java`
- `[nuevo]` `src/main/java/com/icesi/repository/projection/CategoryExpenseTotal.java`
- `[nuevo]` `src/main/java/com/icesi/repository/projection/MonthTypeAmountTotal.java`
- `[nuevo]` `src/test/java/com/icesi/repository/TransactionReportQueriesTest.java`

**Cambios**

- Agregar `sumAmountByTypeAndPeriod`, `sumExpensesByCategory` y `sumAmountByMonthAndType` con el JPQL del plan §5 (filtran por `financialAccount.accessAccount.id`, no por el estado de la cuenta; `EXTRACT(MONTH FROM t.date)` para el mes).
- Proyecciones `CategoryExpenseTotal` (`getCategoryId`, `getCategoryName`, `getTotal`) y `MonthTypeAmountTotal` (`getMonth`, `getType`, `getTotal`).
- `TransactionReportQueriesTest` (`@DataJpaTest`, datos con `TestEntityManager`): ingresos y gastos separados; días 1 y último del periodo incluidos; solo gastos en la distribución; excluye otro usuario y otro mes; agrupa por mes y tipo; un movimiento del 31 cae en su mes; una cuenta archivada cuenta; sin movimientos la suma es 0.

**Validación**

- `./mvnw clean test` en verde.
- `TransactionReportQueriesTest` pasa en H2.

**Commit:** `feat(reports): add transaction report queries (reports T01)`

---

## T02 — Consulta de deudas próximas a vencer [P]

**Cubre:** plan §5; RN-08; CA-03, CA-04, CA-06
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/IDebtRepository.java`
- `[nuevo]` `src/main/java/com/icesi/repository/projection/UpcomingDebtView.java`
- `[nuevo]` `src/test/java/com/icesi/repository/DebtReportQueriesTest.java`

**Cambios**

- Agregar `findPendingDueUntil(accessAccountId, limit)` con el JPQL del plan §5 (pendientes `P`, `dueDate <= limit`, sin límite inferior, saldo con `LEFT JOIN` a los abonos, orden por vencimiento e id).
- Proyección `UpcomingDebtView` (`getDebtId`, `getCounterparty`, `getType`, `getDueDate`, `getPendingAmount`).
- `DebtReportQueriesTest`: incluye una vencida y una que vence en el límite; excluye cerrada, posterior al límite y de otro usuario; saldo pendiente descuenta los abonos; deuda sin abonos devuelve el total; ambos tipos (`D` y `A`).

**Validación**

- `./mvnw clean test` en verde.
- `DebtReportQueriesTest` pasa.

**Commit:** `feat(reports): add upcoming debts query (reports T02)`

---

## T03 — Consultas de aportes propios [P]

**Cubre:** plan §5; RN-06; CA-24, CA-25, CA-26
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/IPlanContributionRepository.java`
- `[nuevo]` `src/main/java/com/icesi/repository/projection/MonthAmountTotal.java`
- `[nuevo]` `src/test/java/com/icesi/repository/PlanContributionReportQueriesTest.java`

**Cambios**

- Agregar `sumActiveOwnByMonth(accessAccountId, from, to)` y `sumActiveOwnBefore(accessAccountId, before)` con el JPQL del plan §5 (dueño por `planParticipant.accessAccount`, solo `status = 'A'`).
- Proyección `MonthAmountTotal` (`getMonth`, `getTotal`).
- `PlanContributionReportQueriesTest`: agrupa por mes; excluye aportes retirados y de otros participantes del mismo plan; `sumActiveOwnBefore` suma solo antes de la fecha y devuelve 0 sin aportes.

**Validación**

- `./mvnw clean test` en verde.
- `PlanContributionReportQueriesTest` pasa.

**Commit:** `feat(reports): add own contribution queries (reports T03)`

---

## T04 — `ReportService`: distribución de gastos y comparación de ingresos y gastos

**Cubre:** plan §6 (`getExpenseDistribution`, `getIncomeExpenseComparison`); HU-02, HU-03; RN-01, RN-03 a RN-05, RN-09 a RN-13; CA-09, CA-10, CA-13 a CA-15, CA-17, CA-18, CA-21, CA-22
**Depende de:** T01

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/result/ExpenseDistribution.java`
- `[nuevo]` `src/main/java/com/icesi/service/result/CategoryExpense.java`
- `[nuevo]` `src/main/java/com/icesi/service/result/IncomeExpenseComparison.java`
- `[nuevo]` `src/main/java/com/icesi/service/result/MonthlyIncomeExpense.java`
- `[nuevo]` `src/main/java/com/icesi/service/IReportService.java`
- `[nuevo]` `src/main/java/com/icesi/service/impl/ReportServiceImpl.java`
- `[nuevo]` `src/test/java/com/icesi/mocks/ReportServiceImplTest.java`

**Cambios**

- Records del plan §6 para estos dos reportes.
- `IReportService` con `getExpenseDistribution` y `getIncomeExpenseComparison`.
- `ReportServiceImpl` con `ITransactionRepository`: validación de `month` (1–12) y `year` (1000–9999) con `ValidationException`; completa lo que falte con el mes o el año en curso (`America/Bogota`); porcentaje `amount × 100 / total` con `setScale(2, HALF_UP)`; orden por total descendente y nombre; 12 meses con 0 donde no hay filas; `balance = ingresos − gastos`.
- `ReportServiceImplTest` con los casos de distribución y comparación del plan §8.

**Validación**

- `./mvnw clean test` en verde.
- `ReportServiceImplTest` pasa, incluido el empate por nombre y el mes sin gastos sin dividir.

**Commit:** `feat(reports): add expense distribution and income vs expenses (reports T04)`

---

## T05 — `ReportService`: evolución del ahorro

**Cubre:** plan §6 (`getSavingsEvolution`); HU-04; RN-06, RN-11, RN-13; CA-23, CA-24, CA-27, CA-28
**Depende de:** T03, T04

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/result/SavingsEvolution.java`
- `[nuevo]` `src/main/java/com/icesi/service/result/MonthlySavings.java`
- `[modificar]` `src/main/java/com/icesi/service/IReportService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/ReportServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/ReportServiceImplTest.java`

**Cambios**

- Records `SavingsEvolution` y `MonthlySavings`.
- `getSavingsEvolution`: valida `year` (por defecto el en curso); acumulado inicial con `sumActiveOwnBefore(id, 1 de enero)`; aporte por mes con `sumActiveOwnByMonth`; 12 entradas acumulando mes a mes.
- Pruebas de evolución del plan §8.

**Validación**

- `./mvnw clean test` en verde.
- Las pruebas nuevas de `ReportServiceImplTest` pasan.

**Commit:** `feat(reports): add savings evolution (reports T05)`

---

## T06 — DTOs y mapper de distribución, comparación y evolución

**Cubre:** plan §3 y §4; RN-10
**Depende de:** T04, T05

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/response/ExpenseDistributionResponse.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/CategoryExpenseResponse.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/IncomeExpenseComparisonResponse.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/MonthlyIncomeExpenseResponse.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/SavingsEvolutionResponse.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/MonthlySavingsResponse.java`
- `[nuevo]` `src/main/java/com/icesi/mapper/ReportMapper.java`
- `[nuevo]` `src/test/java/com/icesi/mapper/ReportMapperTest.java`

**Cambios**

- Responses del plan §3 para R2, R3 y R4.
- `ReportMapper` (`componentModel = "spring"`, `unmappedTargetPolicy = ERROR`) con `toResponse` para cada record y sus elementos.
- `ReportMapperTest`: cada record se convierte con todas sus listas y valores.

**Validación**

- `./mvnw clean test` en verde (MapStruct compila sin advertencias de campos sin mapear).
- `ReportMapperTest` pasa.

**Commit:** `feat(reports): add report DTOs and mapper (reports T06)`

---

## T07 — `ReportRestController`: R2, R3 y R4

**Cubre:** R2, R3, R4; HU-02 a HU-04; CA-07, CA-08, CA-09, CA-14, CA-15, CA-17, CA-21 a CA-23, CA-28
**Depende de:** T06

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/controller/rest/ReportRestController.java`
- `[nuevo]` `src/test/java/com/icesi/controller/rest/ReportRestControllerTest.java`

**Cambios**

- `@RestController @RequestMapping("/rest/reports") @RequiredArgsConstructor` con `IReportService` y `ReportMapper`.
- `GET /expenses-by-category` (`month` y `year` opcionales), `GET /income-vs-expenses` y `GET /savings-evolution` (`year` opcional), todos con `hasAuthority('FINANCE_READ')`. El usuario sale de `@AuthenticationPrincipal SecurityUser`.
- `ReportRestControllerTest` con los casos del plan §8 para R2 a R4: 200 con campos; parámetros (o nulos) al servicio con el id del usuario; 400 por `abc` sin llamar al servicio; 400 por `ValidationException`; 401 sin token; 403 sin `FINANCE_READ`.

**Validación**

- `./mvnw clean test` en verde.
- `ReportRestControllerTest` pasa.

**Commit:** `feat(reports): expose distribution, comparison and savings endpoints (reports T07)`

---

## T08 — `ReportService`: resumen del mes

**Cubre:** plan §6 (`getMonthlySummary`); HU-01; RN-01, RN-03, RN-07, RN-08, RN-09; CA-01 a CA-05
**Depende de:** T02, T04
**Bloqueada por:** `budgets` (PR #23) unido a `develop`

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/result/MonthlySummary.java`
- `[nuevo]` `src/main/java/com/icesi/service/result/UpcomingDebt.java`
- `[modificar]` `src/main/java/com/icesi/service/IReportService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/ReportServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/ReportServiceImplTest.java`

**Cambios**

- Antes de empezar: traer `origin/develop` a esta rama (ya con `budgets`) y comprobar que el build sigue en verde.
- Records `MonthlySummary` y `UpcomingDebt`.
- `getMonthlySummary`: mes en curso (`America/Bogota`); ingresos y gastos con `sumAmountByTypeAndPeriod`; `balance`; presupuestos con `IBudgetService.getExecutions(id, mes, año)`; deudas con `findPendingDueUntil(id, hoy + 30 días)`.
- Pruebas del resumen del plan §8.

**Validación**

- `./mvnw clean test` en verde.
- Las pruebas nuevas de `ReportServiceImplTest` pasan, incluida la del límite de 30 días.

**Commit:** `feat(reports): add monthly summary (reports T08)`

---

## T09 — DTOs y mapper del resumen

**Cubre:** plan §3 y §4 (resumen); RN-10
**Depende de:** T06, T08

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/response/MonthlySummaryResponse.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/UpcomingDebtResponse.java`
- `[modificar]` `src/main/java/com/icesi/mapper/ReportMapper.java`
- `[modificar]` `src/test/java/com/icesi/mapper/ReportMapperTest.java`

**Cambios**

- Responses del resumen; `budgets` usa `BudgetExecutionResponse` de `budgets`.
- `ReportMapper`: `toResponse(MonthlySummary)`, `toResponse(UpcomingDebt)` y `toResponse(BudgetExecution)`.
- Prueba del mapeo del resumen con presupuestos y deudas.

**Validación**

- `./mvnw clean test` en verde.
- `ReportMapperTest` pasa.

**Commit:** `feat(reports): add monthly summary DTOs and mapping (reports T09)`

---

## T10 — `ReportRestController`: R1

**Cubre:** R1; HU-01; CA-01, CA-07, CA-08
**Depende de:** T07, T09

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/ReportRestController.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/ReportRestControllerTest.java`

**Cambios**

- `GET /monthly-summary` con `hasAuthority('FINANCE_READ')`.
- Pruebas: 200 con totales, presupuestos y deudas; 401 sin token; 403 sin `FINANCE_READ`.

**Validación**

- `./mvnw clean test` en verde.
- Las pruebas nuevas de `ReportRestControllerTest` pasan.

**Commit:** `feat(reports): expose monthly summary endpoint (reports T10)`

---

## T11 — Carpeta `6 - Reportes` de Postman

**Cubre:** plan §10; flujo completo con token real
**Depende de:** T07, T10

**Archivos**

- `[modificar]` `src/test/postman/finanzas-personales.postman_collection.json`

**Cambios**

- Crear la carpeta `6 - Reportes` con `Casos felices` (peticiones 1 a 8) y `Casos de error` (9 a 17), en el orden del plan §10, con su pre-request de fechas (`repMesActual`, `repAnioActual`, `repFechaHoy`).
- Cada petición con su script de `pm.test` del código y del cuerpo; sin login propio; sin ids escritos a mano; `Preparar:`, `Verificar:` y `Limpieza:` según la convención.
- Declarar en el bloque de variables `repIngresoAntes` y `repTransactionId`.

**Validación**

- Las carpetas `0 - Login` a `6 - Reportes` pasan en el Collection Runner sobre una base `dev` recién iniciada.
- Lo creado queda eliminado al final de la carpeta.

**Commit:** `test(reports): add Postman folder for reports (reports T11)`

---

## T12 — Verificación final

**Cubre:** todo el feature
**Depende de:** T01 a T11

**Validación**

- [x] `./mvnw clean verify` en verde, revisando en JaCoCo la cobertura de `ReportServiceImpl`.
- [x] Colección de Postman ejecutada en el Collection Runner sobre una base recién iniciada, sin fallos.
- [ ] (Solo si `rest-docs` ya está en `develop`) Los cuatro endpoints aparecen documentados en `/finanzas-personales/swagger-ui.html`.
- [x] El login y las pantallas del MVC siguen funcionando.
- [x] Toda HU y RN de la spec está cubierta (tabla de trazabilidad del plan).
- [x] `architecture.md` actualizado: M7 en las tablas de capas y filas de datos calculados de reportes; `AGENTS.md` con la fila de `reports` en la sección de M3 y M4.
- [x] Informe `tasks/reports-report.md` escrito con la plantilla completa.
- [x] Estados actualizados: spec, plan y tasks → `Implementado`.

**Commit:** `chore(reports): verify feature (reports T12)` (solo si hubo cambios)

---

## T13 — Extraer la validación de periodo a `util/PeriodPolicy`

**Cubre:** hallazgo de deuda técnica de T12 (validación duplicada entre `budgets` y `reports`); RN-09 y RN-13 de `reports`; reglas de periodo de `budgets` (C-02, C-09)
**Depende de:** T12
**Origen:** pedido explícito de la persona el 2026-11-08, después de cerrar T12.

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/util/PeriodPolicy.java`
- `[nuevo]` `src/test/java/com/icesi/util/PeriodPolicyTest.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/BudgetServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/ReportServiceImpl.java`

**Cambios**

- `PeriodPolicy` (clase final con constructor privado, como `PasswordPolicy`): `BUSINESS_ZONE` (`America/Bogota`), `validate(month, year)` con los mismos rangos y mensajes ("El mes debe estar entre 1 y 12.", "El año debe tener 4 dígitos.") y `resolve(month, year)`, que completa con el mes o el año en curso lo que llegue nulo.
- `BudgetServiceImpl` y `ReportServiceImpl` usan `PeriodPolicy` y eliminan sus constantes y métodos privados duplicados. Sin cambios de comportamiento.
- `PeriodPolicyTest` con los límites de mes y año, los nulos y los valores por defecto.

**Validación**

- `./mvnw clean verify` en verde, sin modificar las pruebas existentes de `budgets` ni de `reports` (siguen validando los mismos mensajes).

**Commit:** `refactor(reports): extract period validation to PeriodPolicy (reports T13)`

