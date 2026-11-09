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
| T12 | (este commit) | `architecture.md`, `AGENTS.md`, estados de spec, plan y tasks, este informe | 0 | Ninguna en el código. Ver §3. |
| T13 | `678376a` | `util/PeriodPolicy` (nuevo), `PeriodPolicyTest` (nuevo), `BudgetServiceImpl` y `ReportServiceImpl` (sin constantes ni métodos de periodo propios), `architecture.md` (fila `util`) | 16 | Tarea agregada a pedido de la persona después de T12. Sin cambios de comportamiento: las pruebas existentes de `budgets` y `reports` no se tocaron y siguen en verde. `clean verify`: 969 pruebas, 0 fallos; `PeriodPolicy`, `ReportServiceImpl` y `BudgetServiceImpl` con 100 % de líneas y ramas. |

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | OK: 953 pruebas, 0 fallos, 0 omitidas (sin `JAVA_TOOL_OPTIONS`, porque la corrección de codificación llegó con `budgets`). |
| Cobertura de servicios nuevos (JaCoCo) | `ReportServiceImpl`: 100 % de líneas (77/77) y 100 % de ramas (28/28). `ReportRestController`: 100 % de líneas. `ReportMapperImpl` (generado): 91 % de líneas; solo quedan sin cubrir las ramas `null` que genera MapStruct. |
| Pruebas totales / nuevas | 953 / 75 (10 + 6 + 6 de repositorio, 25 de servicio, 6 de mapper, 22 de controlador). |
| Carpeta de Postman en el Runner | 17 requests nuevos. Colección completa (`0 - Login` a `6 - Reportes`) con `npx newman@6.2.1` sobre una base `dev` recién iniciada: 154 requests, 301 aserciones, 0 fallos. |
| Swagger (solo si `rest-docs` ya está en `develop`) | N/A: `rest-docs` aún no existe. |
| MVC sin regresiones | OK: con la aplicación levantada, `GET /mvc/auth/login` responde 200, el login del admin con CSRF redirige a `/mvc`, `/mvc`, `/mvc/admin/users`, `/mvc/admin/roles` y `/mvc/admin/permissions` responden 200, y un login inválido vuelve a `/mvc/auth/login`. No se tocaron `controller/mvc`, `templates/` ni `WebSecurityConfig`. |

## 4. Trazabilidad final

| HU / RN | Endpoint(s) | Prueba(s) | Request(s) de Postman |
|---------|-------------|-----------|-----------------------|
| HU-01 (resumen del mes) | R1 `GET /rest/reports/monthly-summary` | `ReportServiceImplTest.summary*`, `DebtReportQueriesTest`, `ReportMapperTest.mapsMonthlySummary`, `ReportRestControllerTest.summary*` | 5, 6, 7, 8, 13 |
| HU-02 (distribución de gastos) | R2 `GET /rest/reports/expenses-by-category` | `TransactionReportQueriesTest.expensesByCategory*`, `ReportServiceImplTest.distribution*`, `ReportRestControllerTest.distribution*` | 1, 2, 9, 10, 14, 16 |
| HU-03 (ingresos vs. gastos) | R3 `GET /rest/reports/income-vs-expenses` | `TransactionReportQueriesTest` (`sumAmountByMonthAndType`), `ReportServiceImplTest.comparison*`, `ReportRestControllerTest.comparison*` | 3, 11, 17 |
| HU-04 (evolución del ahorro) | R4 `GET /rest/reports/savings-evolution` | `PlanContributionReportQueriesTest`, `ReportServiceImplTest.savingsEvolution*`, `ReportRestControllerTest.evolution*` | 4, 12, 15 |
| RN-01 (solo datos propios) | R1–R4 | Consultas: excluye otro usuario u otro participante; controlador: id del token | 5, 16, 17 |
| RN-02 (nada se guarda) | R1–R4 | Cumplida por diseño: M7 no tiene entidades ni tablas; todo sale de consultas agregadas | 7 (el resumen se recalcula tras el ingreso nuevo) |
| RN-03 (tipo por categoría del movimiento) | R1, R3 | `TransactionReportQueriesTest.sumByType*`, `ReportServiceImplTest.summaryComputesTotals...` | 3, 5 |
| RN-04 (distribución solo gastos, %) | R2 | `TransactionReportQueriesTest.expensesByCategoryGroupsOnlyExpenses`, `ReportServiceImplTest.distribution*` | 1 |
| RN-05 (comparación por mes) | R3 | `ReportServiceImplTest.comparisonBuildsTwelveMonths` | 3 |
| RN-06 (aportes activos propios) | R4 | `PlanContributionReportQueriesTest`, `ReportServiceImplTest.savingsEvolutionAccumulates...` | 4 |
| RN-07 (presupuestos con la fórmula de `budgets`) | R1 | `ReportServiceImplTest.summaryDelegatesBudgets` | 5 |
| RN-08 (deudas próximas a vencer) | R1 | `DebtReportQueriesTest`, `ReportServiceImplTest.summaryRequestsDebtsUntilThirtyDays` | 5 |
| RN-09 (zona `America/Bogota`) | R1–R4 | `ReportServiceImplTest.*DefaultsToCurrent*`, `summaryComputesTotals...` | 5 |
| RN-10 (2 decimales) | R1–R4 | `ReportServiceImplTest.distributionRoundsHalfUp`, `summaryWithoutData`; `ReportRestControllerTest` (cuerpo crudo) | 1 |
| RN-11 (12 meses con 0) | R3, R4 | `ReportServiceImplTest.comparisonBuildsTwelveMonths`, `savingsEvolution*` | 3, 4, 17 |
| RN-12 (cuentas archivadas cuentan) | R2, R3 | `TransactionReportQueriesTest` (cuenta archivada) | 2 |
| RN-13 (parámetros opcionales y validación) | R2–R4 | `ReportServiceImplTest.distributionWith*`, `*RejectsInvalid*`; `ReportRestControllerTest.*PassesNull*`, `*Returns400` | 9, 10, 11, 12 |

Los 28 criterios de aceptación (CA-01 a CA-28) se citan en al menos un `@DisplayName`.

## 5. Hallazgos y pendientes

- **`budgets` llegó por merge de su rama (`e2b7e0a`)**, no por `develop`, porque el PR #23 sigue abierto. El PR de `reports` mostrará los commits de `budgets` hasta que el #23 tenga merge. Si la revisión cambia `budgets`, hay que volver a hacer merge de esa rama (o de `develop`) antes de unir `reports`.
- **Validación de periodo duplicada: resuelta en T13.** La validación y la resolución de mes y año viven ahora en `util/PeriodPolicy`, que usan `budgets` y `reports`. Como esto modifica `BudgetServiceImpl` en esta rama, el PR #23 de `budgets` y este PR tocan el mismo archivo: si el #23 tiene cambios después de la revisión, el merge de `develop` en esta rama puede dar conflicto en `BudgetServiceImpl` (se resuelve conservando el uso de `PeriodPolicy`).
- **Zona horaria repetida en otros features:** `DebtPaymentServiceImpl`, `PlanContributionServiceImpl` y `SavingsPlanServiceImpl` (de `debts` y `savings-plans`) declaran `ZoneId.of("America/Bogota")` por su cuenta. Podrían usar `PeriodPolicy.BUSINESS_ZONE`, pero son features de otro responsable y no se tocaron.
- **Postman:** la corrida se hizo con newman; si se necesita la evidencia en la interfaz del Collection Runner (por ejemplo, para el video), basta con importar el JSON y ejecutarlo con la aplicación recién iniciada.
- **Swagger:** los cuatro endpoints quedan pendientes de anotar cuando exista `rest-docs`.
- **Entorno:** `./mvnw clean` falló dos veces al no poder borrar `target` (lo bloqueaban OneDrive, el IDE o la app recién detenida); al reintentar pasó. No afecta al código.

## 6. Cambios en la memoria

- `architecture.md`: M7 en las filas de `repository`, `service`, `service/result`, `controller/rest` y `mapper`; cuatro filas nuevas en "Datos calculados" (resumen, distribución, comparación y evolución).
- `conventions.md`: sin cambios; las rutas y permisos de `reports` ya estaban.
- `AGENTS.md`: fila de `reports` en la sección de Daniel (ahora "M3, M4 y M7") y enlace al informe.
