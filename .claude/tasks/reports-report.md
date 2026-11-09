# Informe de implementación: Reportes

| Campo | Valor |
|-------|-------|
| Slug | `reports` |
| Rama | `feature/rest-reports` |
| Fecha de inicio | 2026-11-08 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `ValidationException` | `exception/` | 400 por mes o año fuera de rango |
| `RestExceptionHandler.handleTypeMismatch` | `exception/` | 400 cuando `month` o `year` no es número ("El valor del parámetro 'month' no es válido."), sin código nuevo |
| `SecurityUser` + `@AuthenticationPrincipal` | `security/` | Id del usuario autenticado en el controlador |
| Cadena `@Order(1)` y `@PreAuthorize("hasAuthority('FINANCE_READ')")` | `config/WebSecurityConfig` | 401 y 403 sin configuración nueva |
| Patrón de saldo de deuda con `LEFT JOIN d.payments` y `COALESCE(SUM(...), 0)` | `IDebtRepository.findBalanceByIdAndAccessAccountId` | Base de `findPendingDueUntil` (mismo cálculo de saldo, para varias deudas) |
| Patrón de suma de aportes activos (`status = 'A'`) | `IPlanContributionRepository.sumActive*` | Base de las consultas de aportes propios |
| Fixtures `persistUser`, `persistAccount`, `persistCategory`, `persistTransaction` | `TransactionRepositoryTest` (privados) | Mismo estilo en las pruebas `@DataJpaTest` nuevas; se copian porque son privados |
| `IBudgetService.getExecutions`, `BudgetExecution`, `BudgetExecutionResponse` | rama `feature/rest-budgets` (PR #23) | Estado de los presupuestos en el resumen (T08 y T09) |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `ITransactionRepository` | `repository/` | Agregar `sumAmountByTypeAndPeriod`, `sumExpensesByCategory` y `sumAmountByMonthAndType` (T01) |
| `IDebtRepository` | `repository/` | Agregar `findPendingDueUntil` (T02) |
| `IPlanContributionRepository` | `repository/` | Agregar `sumActiveOwnByMonth` y `sumActiveOwnBefore` (T03) |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| Proyecciones `CategoryExpenseTotal`, `MonthTypeAmountTotal`, `MonthAmountTotal`, `UpcomingDebtView` | Ninguna existente trae nombre de categoría, mes o los campos de deuda que necesita el resumen. `CategoryAmountTotal` (de `budgets`) no trae el nombre y no está en `develop`. |
| `IReportService` / `ReportServiceImpl` | No hay servicio de reportes; el módulo 7 no tiene entidades. |
| Records de `service/result` y responses de reportes | Datos calculados nuevos. |
| `ReportMapper` | No hay mapper para records de reportes. |
| `ReportRestController` | Primer controlador de `/rest/reports`. |

### Contradicciones entre el código y la memoria

- En esta rama, `architecture.md` todavía dice "Consumido de presupuesto: **Pendiente** (`budgets`)", porque el PR #23 no está unido. No es un error del código; se resuelve al traer `develop` antes de T08.
- La validación de periodo (mes 1–12, año 1000–9999) y sus mensajes existen en `BudgetServiceImpl`, que no está en `develop`. `ReportServiceImpl` la repite con los mismos mensajes, como dice el plan §6. Extraerla a una utilidad común cambiaría `budgets`; no se hace en este feature.

### Impacto en el plan

- Ninguno que cambie el diseño.
- Riesgo de conflicto al traer `develop` en T08: `budgets` y este feature agregan consultas al final de `ITransactionRepository` y filas en `architecture.md`. Se resuelve conservando ambas partes. Se anota para no repetir el problema de `IBudgetRepository` (dos declaraciones de interfaz).

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | `27ec0be` | `ITransactionRepository` (3 consultas), `CategoryExpenseTotal`, `MonthTypeAmountTotal`, `TransactionReportQueriesTest` | 10 | Ninguna en el código. El build sin variables de entorno falla en `AuthRestControllerIntegrationTest.loginSuccess` por codificación: la corrección `spring.sql.init.encoding=UTF-8` está en `budgets` (PR #23) y aún no en `develop`. Con `JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8`: 680 pruebas, 0 fallos. |
| T02 | `e389677` | `IDebtRepository` (`findPendingDueUntil`), `UpcomingDebtView`, `DebtReportQueriesTest` | 6 | Ninguna. Los parámetros llevan `@Param`, como el resto de `IDebtRepository` (el plan los omite). Con `JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8`: 686 pruebas, 0 fallos. |
| T03 | `b8aa39c` | `IPlanContributionRepository` (`sumActiveOwnByMonth`, `sumActiveOwnBefore`), `MonthAmountTotal`, `PlanContributionReportQueriesTest` | 6 | Ninguna. Parámetros con `@Param`, como en T02. Además de lo listado, se prueba que `sumActiveOwnByMonth` excluye aportes fuera del año (CA-24). Con `JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8`: 692 pruebas, 0 fallos. |
| T04 | `bf87e23` | Records `ExpenseDistribution`, `CategoryExpense`, `IncomeExpenseComparison`, `MonthlyIncomeExpense`; `IReportService`; `ReportServiceImpl`; `ReportServiceImplTest` | 15 | Ninguna. `ReportServiceImpl` solo inyecta `ITransactionRepository` por ahora; `IPlanContributionRepository`, `IDebtRepository` e `IBudgetService` se agregan en T05 y T08. Los ceros se devuelven con escala 2 (`0.00`) por RN-10. Con `JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8`: 707 pruebas, 0 fallos. |
| T05 | `4455cdf` | Records `SavingsEvolution`, `MonthlySavings`; `IReportService` y `ReportServiceImpl` (`getSavingsEvolution`, inyecta `IPlanContributionRepository`); `ReportServiceImplTest` | 6 | Ninguna. Con `JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8`: 713 pruebas, 0 fallos. |
| T06 | `8859e42` | 6 responses de R2, R3 y R4; `ReportMapper`; `ReportMapperTest` | 4 | Ninguna. `ReportMapper` aún no tiene `toResponse(MonthlySummary)`, `toResponse(UpcomingDebt)` ni `toResponse(BudgetExecution)`: se agregan en T09 con sus records. MapStruct compila sin advertencias. Con `JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8`: 717 pruebas, 0 fallos. |
| T07 | `2c028cc` | `ReportRestController` (R2, R3, R4), `ReportRestControllerTest` | 18 | Ninguna. Los 2 decimales del JSON se verifican sobre el cuerpo crudo (`"totalExpense":134000.00`), porque `jsonPath` convierte el valor a double. Con `JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8`: 735 pruebas, 0 fallos. |
| T08 | `b4de710` | Records `MonthlySummary`, `UpcomingDebt`; `IReportService` y `ReportServiceImpl` (`getMonthlySummary`, inyecta `IDebtRepository` e `IBudgetService`); `ReportServiceImplTest` | 4 | **Desviación aprobada por la persona:** el PR #23 seguía abierto, así que en vez de traer `develop` se hizo merge de `origin/feature/rest-budgets` en esta rama (`e2b7e0a`). Hubo conflicto en `ITransactionRepository`, resuelto conservando las consultas de ambas ramas. Si la revisión cambia `budgets`, hay que volver a hacer merge. Los totales del resumen se normalizan a escala 2 porque `COALESCE(SUM, 0)` puede devolver `0` sin decimales. Con `budgets` ya no hace falta `JAVA_TOOL_OPTIONS`: 867 pruebas, 0 fallos. |
| T09 | `3e3ee65` | `MonthlySummaryResponse`, `UpcomingDebtResponse`; `ReportMapper` (`toResponse` de `MonthlySummary`, `UpcomingDebt` y `BudgetExecution`); `ReportMapperTest` | 2 | Ninguna. `BudgetExecutionResponse` se reutiliza de `budgets` sin cambios (mismos campos que `BudgetExecution`). MapStruct compila sin advertencias. 869 pruebas, 0 fallos. |
| T10 | `af5b57c` | `ReportRestController` (R1 `GET /monthly-summary`), `ReportRestControllerTest` | 4 | Ninguna. Los casos de 401 y 403 parametrizados de T07 ahora incluyen la ruta del resumen; se agregó además el caso de resumen vacío (CA-05). 873 pruebas, 0 fallos. |
| T11 | `b7f0e02` | `finanzas-personales.postman_collection.json` (carpeta `6 - Reportes`: 8 casos felices y 9 de error, con pre-request de fechas; variables `repIngresoAntes` y `repTransactionId`) | 17 requests | Ninguna en el contenido. Validación: la colección completa (`0 - Login` a `6 - Reportes`) se corrió con `npx newman@6.2.1` en lugar del Collection Runner de la interfaz, por decisión de la persona, sobre una base `dev` recién iniciada: 154 requests, 301 aserciones, 0 fallos. El ingreso de prueba se elimina en la petición 8 (204). Antes, smoke test con curl de las 17 peticiones. Las carpetas `4 - Deudas` y `5 - Ahorro` aún no existen en el JSON, así que la de reportes queda después de `3 - Presupuestos`. |
