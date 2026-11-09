# Plan: Reportes

| Campo | Valor |
|-------|-------|
| Slug | `reports` |
| Spec | [`specs/reports.md`](../specs/reports.md) |
| Responsable | B — Daniel |
| Rama | `feature/rest-reports` |
| Estado | Implementado |
| Última actualización | 2026-11-08 |

## 1. Resumen y trazabilidad

Un controlador `ReportRestController` de solo lectura con un servicio `IReportService`. Cada reporte se calcula con consultas agregadas nuevas (`COALESCE(SUM(...), 0)` o `GROUP BY` con proyecciones) sobre movimientos, deudas y aportes; ninguna carga colecciones en Java. El servicio devuelve records de `service/result` y un `ReportMapper` (MapStruct) los convierte en responses. El resumen reutiliza `IBudgetService.getExecutions` de `budgets` para el estado de los presupuestos, así la fórmula de ejecución vive en un solo lugar.

| HU | Endpoints | Métodos de servicio |
|----|-----------|---------------------|
| HU-01 | R1 | `getMonthlySummary` |
| HU-02 | R2 | `getExpenseDistribution` |
| HU-03 | R3 | `getIncomeExpenseComparison` |
| HU-04 | R4 | `getSavingsEvolution` |

## 2. Contrato de la API

Base: `/finanzas-personales/rest`. Todos son `GET`, sin cuerpo y sin ids en la ruta, así que no hay `404` por recurso ajeno: los datos de otros usuarios simplemente no se suman (RN-01).

| # | Verbo y ruta | Permiso | Request | Response | Éxito | Errores |
|---|--------------|---------|---------|----------|-------|---------|
| R1 | `GET /reports/monthly-summary` | `hasAuthority('FINANCE_READ')` | — | `MonthlySummaryResponse` | 200 | 401, 403 |
| R2 | `GET /reports/expenses-by-category?month=&year=` (ambos opcionales) | `hasAuthority('FINANCE_READ')` | — | `ExpenseDistributionResponse` | 200 | 400, 401, 403 |
| R3 | `GET /reports/income-vs-expenses?year=` (opcional) | `hasAuthority('FINANCE_READ')` | — | `IncomeExpenseComparisonResponse` | 200 | 400, 401, 403 |
| R4 | `GET /reports/savings-evolution?year=` (opcional) | `hasAuthority('FINANCE_READ')` | — | `SavingsEvolutionResponse` | 200 | 400, 401, 403 |

Códigos de error:

- `400`: `month` fuera de 1–12 o `year` fuera de 1000–9999 (`ValidationException` del servicio, mismos mensajes que `budgets`); valor que no es número (`MethodArgumentTypeMismatchException`, ya manejado por `RestExceptionHandler`: "El valor del parámetro 'month' no es válido.").
- `401` sin token o token inválido; `403` sin `FINANCE_READ`.

Ejemplo de R2 (octubre de 2026 con la semilla de Laura):

```json
{ "month": 10, "year": 2026, "totalExpense": 134000.00,
  "categories": [
    { "categoryId": 4, "categoryName": "Gimnasio y Deporte", "amount": 99000.00, "percentage": 73.88 },
    { "categoryId": 1, "categoryName": "Alimentación", "amount": 35000.00, "percentage": 26.12 } ] }
```

Ejemplo de R1 (en noviembre de 2026, sin movimientos ni presupuestos ese mes):

```json
{ "month": 11, "year": 2026, "totalIncome": 0.00, "totalExpense": 0.00, "balance": 0.00,
  "budgets": [],
  "upcomingDebts": [ { "debtId": 1, "counterparty": "Carlos Ruiz", "type": "D",
                       "dueDate": "2026-10-15", "pendingAmount": 50000.00 } ] }
```

Ejemplo de R4 (2026; las entradas de enero a septiembre van en 0):

```json
{ "year": 2026, "months": [ { "month": 1, "contributed": 0.00, "accumulated": 0.00 }, "...",
  { "month": 10, "contributed": 200000.00, "accumulated": 200000.00 }, "...",
  { "month": 12, "contributed": 0.00, "accumulated": 200000.00 } ] }
```

## 3. DTOs (`dto/response`)

No hay requests: los parámetros llegan por query string.

```java
public record MonthlySummaryResponse(Integer month, Integer year, BigDecimal totalIncome, BigDecimal totalExpense,
                                     BigDecimal balance, List<BudgetExecutionResponse> budgets,
                                     List<UpcomingDebtResponse> upcomingDebts) {}

public record UpcomingDebtResponse(Long debtId, String counterparty, Character type, LocalDate dueDate,
                                   BigDecimal pendingAmount) {}

public record ExpenseDistributionResponse(Integer month, Integer year, BigDecimal totalExpense,
                                          List<CategoryExpenseResponse> categories) {}

public record CategoryExpenseResponse(Long categoryId, String categoryName, BigDecimal amount, BigDecimal percentage) {}

public record IncomeExpenseComparisonResponse(Integer year, List<MonthlyIncomeExpenseResponse> months) {}

public record MonthlyIncomeExpenseResponse(Integer month, BigDecimal totalIncome, BigDecimal totalExpense,
                                           BigDecimal balance) {}

public record SavingsEvolutionResponse(Integer year, List<MonthlySavingsResponse> months) {}

public record MonthlySavingsResponse(Integer month, BigDecimal contributed, BigDecimal accumulated) {}
```

`BudgetExecutionResponse` se reutiliza de `budgets` (mismos campos que E6/E7).

## 4. Mappers (`mapper`)

| Mapper | Método | Notas |
|--------|--------|-------|
| `ReportMapper` (`componentModel = "spring"`, `unmappedTargetPolicy = ERROR`) | `toResponse(MonthlySummary)` | Mapea las listas con los métodos de abajo |
| | `toResponse(ExpenseDistribution)`, `toResponse(CategoryExpense)` | Campos con el mismo nombre; sin `@Mapping` |
| | `toResponse(IncomeExpenseComparison)`, `toResponse(MonthlyIncomeExpense)` | Ídem |
| | `toResponse(SavingsEvolution)`, `toResponse(MonthlySavings)` | Ídem |
| | `toResponse(UpcomingDebt)`, `toResponse(BudgetExecution)` | Ídem |

A diferencia de `budgets` (que arma los responses a mano en el controlador), aquí hay listas anidadas en todos los reportes y MapStruct evita ocho constructores manuales. Los nombres de campo de cada record y su response son idénticos, así que no hace falta `@Mapping`.

## 5. Repositorios

Todas las consultas filtran por el dueño y no por el estado de la cuenta financiera: las cuentas archivadas cuentan (RN-12). Los límites de fecha son inclusivos.

`ITransactionRepository` (de `transactions`; solo se agregan consultas):

```java
@Query("""
        SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t
        WHERE t.financialAccount.accessAccount.id = :accessAccountId
          AND t.category.type = :type AND t.date BETWEEN :from AND :to
        """)
BigDecimal sumAmountByTypeAndPeriod(Long accessAccountId, Character type, LocalDate from, LocalDate to);

@Query("""
        SELECT t.category.id AS categoryId, t.category.name AS categoryName, SUM(t.amount) AS total
        FROM Transaction t
        WHERE t.financialAccount.accessAccount.id = :accessAccountId
          AND t.category.type = 'G' AND t.date BETWEEN :from AND :to
        GROUP BY t.category.id, t.category.name
        """)
List<CategoryExpenseTotal> sumExpensesByCategory(Long accessAccountId, LocalDate from, LocalDate to);

@Query("""
        SELECT EXTRACT(MONTH FROM t.date) AS month, t.category.type AS type, SUM(t.amount) AS total
        FROM Transaction t
        WHERE t.financialAccount.accessAccount.id = :accessAccountId AND t.date BETWEEN :from AND :to
        GROUP BY EXTRACT(MONTH FROM t.date), t.category.type
        """)
List<MonthTypeAmountTotal> sumAmountByMonthAndType(Long accessAccountId, LocalDate from, LocalDate to);
```

`IDebtRepository` (de `debts`; solo se agrega):

```java
@Query("""
        SELECT d.id AS debtId, d.counterparty AS counterparty, d.type AS type, d.dueDate AS dueDate,
               d.totalAmount - COALESCE(SUM(p.amount), 0) AS pendingAmount
        FROM Debt d LEFT JOIN d.payments p
        WHERE d.accessAccount.id = :accessAccountId AND d.status = 'P' AND d.dueDate <= :limit
        GROUP BY d.id, d.counterparty, d.type, d.dueDate, d.totalAmount
        ORDER BY d.dueDate, d.id
        """)
List<UpcomingDebtView> findPendingDueUntil(Long accessAccountId, LocalDate limit);
```

Sin límite inferior a propósito: así entran las deudas ya vencidas y pendientes (C-06).

`IPlanContributionRepository` (de `savings-plans`; solo se agregan):

```java
@Query("""
        SELECT EXTRACT(MONTH FROM c.date) AS month, SUM(c.amount) AS total FROM PlanContribution c
        WHERE c.planParticipant.accessAccount.id = :accessAccountId AND c.status = 'A'
          AND c.date BETWEEN :from AND :to
        GROUP BY EXTRACT(MONTH FROM c.date)
        """)
List<MonthAmountTotal> sumActiveOwnByMonth(Long accessAccountId, LocalDate from, LocalDate to);

@Query("""
        SELECT COALESCE(SUM(c.amount), 0) FROM PlanContribution c
        WHERE c.planParticipant.accessAccount.id = :accessAccountId AND c.status = 'A' AND c.date < :before
        """)
BigDecimal sumActiveOwnBefore(Long accessAccountId, LocalDate before);
```

"Propios" se resuelve por la membresía (`planParticipant.accessAccount`), no por la cuenta financiera del aporte (C-07).

Proyecciones nuevas en `repository/projection`: `CategoryExpenseTotal` (`getCategoryId`, `getCategoryName`, `getTotal`), `MonthTypeAmountTotal` (`getMonth`, `getType`, `getTotal`), `MonthAmountTotal` (`getMonth`, `getTotal`) y `UpcomingDebtView` (`getDebtId`, `getCounterparty`, `getType`, `getDueDate`, `getPendingAmount`).

## 6. Servicios

Records en `service/result`:

```java
public record MonthlySummary(Integer month, Integer year, BigDecimal totalIncome, BigDecimal totalExpense,
                             BigDecimal balance, List<BudgetExecution> budgets, List<UpcomingDebt> upcomingDebts) {}
public record UpcomingDebt(Long debtId, String counterparty, Character type, LocalDate dueDate, BigDecimal pendingAmount) {}
public record ExpenseDistribution(Integer month, Integer year, BigDecimal totalExpense, List<CategoryExpense> categories) {}
public record CategoryExpense(Long categoryId, String categoryName, BigDecimal amount, BigDecimal percentage) {}
public record IncomeExpenseComparison(Integer year, List<MonthlyIncomeExpense> months) {}
public record MonthlyIncomeExpense(Integer month, BigDecimal totalIncome, BigDecimal totalExpense, BigDecimal balance) {}
public record SavingsEvolution(Integer year, List<MonthlySavings> months) {}
public record MonthlySavings(Integer month, BigDecimal contributed, BigDecimal accumulated) {}
```

```java
public interface IReportService {
    MonthlySummary getMonthlySummary(Long accessAccountId);
    ExpenseDistribution getExpenseDistribution(Long accessAccountId, Integer month, Integer year);
    IncomeExpenseComparison getIncomeExpenseComparison(Long accessAccountId, Integer year);
    SavingsEvolution getSavingsEvolution(Long accessAccountId, Integer year);
}
```

`ReportServiceImpl` (`@Service`, `@RequiredArgsConstructor`, `@Transactional(readOnly = true)`) usa `ITransactionRepository`, `IDebtRepository`, `IPlanContributionRepository` e `IBudgetService`. Constantes: `INCOME = 'I'`, `EXPENSE = 'G'`, `UPCOMING_DEBT_DAYS = 30`, `ZoneId` `America/Bogota`, rango de mes 1–12 y de año 1000–9999.

| Método | Reglas | Validaciones y cálculo | Tx |
|--------|--------|------------------------|----|
| `getMonthlySummary` | RN-01, RN-03, RN-07, RN-08, RN-09 | Mes en curso con `YearMonth.now(BUSINESS_ZONE)`. Ingresos y gastos con dos llamadas a `sumAmountByTypeAndPeriod`; `balance = ingresos − gastos`. Presupuestos con `budgetService.getExecutions(id, mes, año)`. Deudas con `findPendingDueUntil(id, hoy + 30 días)`. | readOnly |
| `getExpenseDistribution` | RN-01, RN-04, RN-09, RN-12, RN-13 | Valida `month` y `year`; completa lo que falte con el mes en curso. `sumExpensesByCategory` del día 1 al último del mes; total = suma de las filas; porcentaje = `amount × 100 / total` con `setScale(2, HALF_UP)`. Orden: total descendente y nombre ascendente. Sin gastos: total 0 y lista vacía, sin dividir. | readOnly |
| `getIncomeExpenseComparison` | RN-01, RN-03, RN-05, RN-11, RN-12, RN-13 | Valida `year`; por defecto el año en curso. Una sola consulta `sumAmountByMonthAndType` del 1 de enero al 31 de diciembre; arma 12 entradas (mes 1 a 12) con 0 donde no hay filas; `balance = ingresos − gastos`. | readOnly |
| `getSavingsEvolution` | RN-01, RN-06, RN-11, RN-13 | Valida `year`; por defecto el año en curso. `sumActiveOwnBefore(id, 1 de enero)` da el acumulado inicial; `sumActiveOwnByMonth` da el aporte por mes; arma 12 entradas sumando el acumulado mes a mes. | readOnly |

Los mensajes de validación son los de `budgets`: "El mes debe estar entre 1 y 12." y "El año debe tener 4 dígitos.".

## 7. Seguridad y configuración

Ninguno. La cadena `@Order(1)` ya exige autenticación en `/rest/**` y el permiso se aplica con `@PreAuthorize`. No hay permisos ni dependencias nuevas.

**Cambios propuestos en la memoria** (se aplican con la confirmación de la persona):

- `conventions.md` §Rutas: fila `reports` → `/rest/reports/monthly-summary`, `/rest/reports/expenses-by-category`, `/rest/reports/income-vs-expenses`, `/rest/reports/savings-evolution`.
- `architecture.md`: al implementar, registrar M7 en las tablas de capas y agregar las filas de datos calculados de reportes.

## 8. Estrategia de pruebas

**`ReportServiceImplTest`** (`src/test/java/com/icesi/mocks/`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Resumen con ingresos y gastos del mes | CA-01, RN-03 | totales y `balance` correctos; consultas con el día 1 y el último del mes en curso |
| Resumen delega presupuestos en `IBudgetService` | CA-02, RN-07 | lista igual a la de `getExecutions` del mes en curso |
| Resumen pide deudas hasta hoy + 30 días | CA-03, CA-04, RN-08 | `findPendingDueUntil` con ese límite; lista mapeada en orden |
| Resumen sin datos | CA-05 | totales 0 y listas vacías |
| Distribución con varias categorías | CA-09, CA-10, RN-04 | total, porcentajes con 2 decimales, orden por total y empate por nombre |
| Distribución sin gastos | CA-13 | total 0, lista vacía, sin división |
| Distribución sin mes ni año, o con solo uno | CA-14, RN-09, RN-13 | completa con el mes y el año en curso |
| Distribución con mes 13 o año de 2 dígitos | CA-15 | `ValidationException`, sin consultar |
| Comparación con datos en algunos meses | CA-17, CA-18, RN-05, RN-11 | 12 entradas; meses vacíos en 0; `balance` negativo cuando gasta más |
| Comparación sin año / año inválido | CA-21, CA-22 | año en curso / `ValidationException` |
| Evolución con acumulado previo y aportes en el año | CA-23, CA-24, RN-06 | acumulado inicial más aportes, mes a mes; 12 entradas |
| Evolución sin aportes | CA-27 | 12 entradas en 0 |
| Evolución sin año / año inválido | CA-28 | año en curso / `ValidationException` |

**Pruebas de repositorio** (`@DataJpaTest`, `src/test/java/com/icesi/repository/`, datos con `TestEntityManager`):

- `TransactionReportQueriesTest`: `sumAmountByTypeAndPeriod` separa ingresos y gastos y respeta el periodo (días 1 y último incluidos); `sumExpensesByCategory` agrupa solo gastos y excluye otro usuario y otro mes (CA-11, CA-12); `sumAmountByMonthAndType` agrupa por mes y tipo, y un movimiento del 31 cae en su mes (CA-19, CA-20); los movimientos de una cuenta archivada cuentan (CA-16, RN-12).
- `DebtReportQueriesTest`: `findPendingDueUntil` incluye vencidas y las que vencen hasta el límite, excluye cerradas, posteriores al límite y de otro usuario, y calcula el saldo pendiente con abonos (CA-03, CA-04, CA-06).
- `PlanContributionReportQueriesTest`: `sumActiveOwnByMonth` y `sumActiveOwnBefore` excluyen aportes retirados y de otros participantes del mismo plan (CA-25, CA-26).

**`ReportMapperTest`** (`src/test/java/com/icesi/mapper/`): cada record se convierte en su response con todas sus listas.

**`ReportRestControllerTest`** (`@SpringBootTest @AutoConfigureMockMvc`, `@MockitoBean IReportService`, usuario con `.with(user(...))`):

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| R1 a R4 con `FINANCE_READ` | CA-01, CA-09, CA-17, CA-23 | 200 y campos del JSON con 2 decimales |
| R2 pasa `month` y `year` (o nulos) al servicio con el id del usuario | CA-14, RN-01 | parámetros correctos |
| R3 y R4 pasan `year` (o nulo) | CA-21, CA-28 | parámetros correctos |
| `month=abc` en R2, `year=abc` en R3 y R4 | CA-15, CA-22, CA-28 | 400 sin llamar al servicio |
| `ValidationException` del servicio | CA-15, CA-22 | 400 con el mensaje |
| Sin token | CA-07 | 401 |
| Sin `FINANCE_READ` en R1 a R4 | CA-08 | 403 sin llamar al servicio |

## 9. Datos falsos

**Fixtures de prueba:** builders privados por clase (`buildCategory(type)`, `persistTransaction(...)`, `persistDebt(...)`, `persistContribution(...)`); las pruebas `@DataJpaTest` crean sus datos y no dependen de `data.sql`.

**`data.sql` (dev):** no hace falta agregar nada. La semilla de Laura (cuenta de acceso 2) ya da:

- Octubre de 2026: gastos de 35 000 en Alimentación (categoría 1) y 99 000 en Gimnasio y Deporte (categoría 4); total 134 000 (73,88 % y 26,12 %). Sin ingresos.
- Septiembre de 2026: gasto de 10 000 en Transporte (categoría 2) en la **cuenta archivada** (sirve para RN-12).
- Deuda con Carlos Ruiz (tipo `D`, total 80 000, abono de 30 000, pendiente 50 000, vence 2026-10-15): vencida y pendiente, aparece en el resumen.
- Aporte activo propio de 200 000 el 2026-10-03; el aporte de 150 000 de Mateo en el mismo plan no cuenta (C-07).
- El administrador no tiene movimientos ni aportes: sus reportes salen en 0 y vacíos.

## 10. Postman (carpeta `6 - Reportes` con `Casos felices` y `Casos de error`)

Sigue la convención actual: la carpeta no hace login (usa `tokenUser`, `tokenAdmin` y `tokenNoPermissions` de `0 - Login`), calcula sus fechas en su propio pre-request (`repMesActual`, `repAnioActual`, `repFechaHoy`), no usa ids escritos a mano (usa `seedUserAccountId`, `seedIncomeCategoryId`) y borra lo que crea. Las variables que crea llevan el prefijo `rep`.

**`Casos felices`**

| Orden | Request | Variables | Tests |
|-------|---------|-----------|-------|
| 1 | `GET /rest/reports/expenses-by-category?month=10&year=2026` | — | 200; total 134000; 2 categorías; primero Gimnasio y Deporte con 99000 y 73.88; luego Alimentación con 26.12 |
| 2 | `GET /rest/reports/expenses-by-category?month=9&year=2026` | — | 200; Transporte 10000 y 100.00 (cuenta archivada) |
| 3 | `GET /rest/reports/income-vs-expenses?year=2026` | — | 200; 12 meses; octubre gastos 134000, ingresos 0, `balance` −134000; enero en 0 |
| 4 | `GET /rest/reports/savings-evolution?year=2026` | — | 200; 12 meses; octubre aportado 200000 y acumulado 200000; septiembre acumulado 0; diciembre acumulado 200000 |
| 5 | `GET /rest/reports/monthly-summary` | guarda `repIngresoAntes` | 200; mes y año en curso; `upcomingDebts` contiene a Carlos Ruiz con 50000 y no a Andrés López |
| 6 | Preparar: `POST /rest/transactions` ingreso de 300000 hoy en `seedUserAccountId` con `seedIncomeCategoryId` | guarda `repTransactionId` | 201 |
| 7 | Verificar: `GET /rest/reports/monthly-summary` | — | 200; `totalIncome` = `repIngresoAntes` + 300000 |
| 8 | Limpieza: `DELETE /rest/transactions/{{repTransactionId}}` | — | 204 |

**`Casos de error`**

| Orden | Request | Variables | Tests |
|-------|---------|-----------|-------|
| 9 | `GET .../expenses-by-category?month=13&year=2026` | — | 400 |
| 10 | `GET .../expenses-by-category?month=abc` | — | 400 |
| 11 | `GET .../income-vs-expenses?year=99` | — | 400 |
| 12 | `GET .../savings-evolution?year=abc` | — | 400 |
| 13 | `GET .../monthly-summary` sin token | — | 401 |
| 14 | `GET .../expenses-by-category` con `tokenNoPermissions` | — | 403 |
| 15 | `GET .../savings-evolution` con `tokenNoPermissions` | — | 403 |
| 16 | `GET .../expenses-by-category?month=10&year=2026` con `tokenAdmin` | — | 200; total 0 y lista vacía (los gastos de Laura no se mezclan) |
| 17 | `GET .../income-vs-expenses?year=2026` con `tokenAdmin` | — | 200; 12 meses en 0 |

## 11. Riesgos y decisiones

- **Depende de `budgets` (PR #23), que no está en `develop`.** El resumen usa `IBudgetService.getExecutions`, `BudgetExecution` y `BudgetExecutionResponse`, y Postman usa `seedIncomeCategoryId`, que llegó con ese PR. Las tareas dejan el resumen y Postman para el final; antes de empezarlas hay que traer `develop` a esta rama con `budgets` ya unido. Si el PR se demora, el resto (R2 a R4) avanza sin bloquearse.
- **`EXTRACT(MONTH FROM ...)` en JPQL** — es la función estándar de JPA 3.1 y funciona en H2 y PostgreSQL. Alternativa descartada: `FUNCTION('MONTH', ...)`, que depende del motor.
- **Se agregan consultas a repositorios de otros features** (`ITransactionRepository`, `IDebtRepository`, `IPlanContributionRepository`). Solo se agregan; ninguna existente cambia. Sus pruebas van en clases nuevas para no tocar las de los demás.
- **Los porcentajes de la distribución pueden no sumar exactamente 100,00** por el redondeo de cada categoría. No se ajusta el último valor; el frontend no debe asumir la suma exacta.
- **Mes en curso en Postman** — el pre-request usa la hora de la máquina y el servidor usa `America/Bogota`. Si se corre justo al cambiar de mes en otra zona, las peticiones 5 a 7 podrían ver meses distintos. La verificación 7 compara contra el valor de la 5 y no contra un número fijo, para no depender de los datos del mes.
- **Sin `Clock` inyectable** — se sigue la convención del proyecto (`YearMonth.now(zona)`); las pruebas de los valores por defecto comparan contra el mes en curso calculado en la misma prueba.
- **Resumen sin parámetros** — la spec lo fija en el mes en curso; no se agregan `month` ni `year` a R1.
