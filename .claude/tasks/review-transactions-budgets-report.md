# Informe de implementación: Revisión de movimientos y presupuestos

| Campo | Valor |
|-------|-------|
| Slug | `review-transactions-budgets` |
| Rama | `feature/rest-review-transactions-budgets` |
| Fecha de inicio | 2026-11-09 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `ValidationException` + `RestExceptionHandler.handleValidation` | `exception/` | 400 de `sort` no permitido, `type`/`status` inválidos y `from` > `to` |
| `RestExceptionHandler.handleTypeMismatch` | `exception/` | 400 de `type=XY` o `status=AB` (no convierten a `Character`) |
| `PeriodPolicy.BUSINESS_ZONE` | `util/` | "Hoy" en America/Bogota (RN-10), como ya hacen `BudgetServiceImpl` y `ReportServiceImpl` |
| Patrón de validación de código de estado | `FinancialAccountServiceImpl.findAll`, `CategoryServiceImpl.findAll` | Mismo esquema para `status` de recurrentes y `type` de movimientos |
| `TransactionMapper.entityToDto` | `mapper/` | `page.map(mapper::entityToDto)` |
| `ReportMapper.toResponse(BudgetExecution)` | `mapper/` | Lleva los campos nuevos al resumen del mes sin cambios de código |
| Fixtures `persistUser`, `persistAccount`, `persistTransaction` | `TransactionFindAllFiltersTest` | Base para los escenarios de H2; el builder de recurrentes sigue el de `TransactionRepositoryTest.persistRecurring` |
| `usuario(...)` y `SecurityUser` en pruebas de controlador | `TransactionRestControllerTest`, `RecurringTransactionRestControllerTest` | Autenticación en MockMvc |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `ITransactionRepository` | `repository/` | `findAll(Specification, Pageable)` con `@EntityGraph`; se quita la versión con `Sort` en T02 |
| `IRecurringTransactionRepository` | `repository/` | consulta derivada por usuario y estado |
| `ITransactionService` / `TransactionServiceImpl` | `service/` | firma paginada de `findAll`, filtros de tipo y categoría, `validateDate` con zona |
| `IRecurringTransactionService` / `RecurringTransactionServiceImpl` | `service/` | `findAll(accessAccountId, status)` |
| `BudgetExecution`, `BudgetExecutionResponse`, `BudgetServiceImpl.buildExecution`, `BudgetRestController.toResponse` | `service/result`, `dto/response`, `service/impl`, `controller/rest` | dos campos nuevos |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `config/SpringDataWebConfig` | No hay paginación en el proyecto; `conventions.md` pide `@EnableSpringDataWebSupport(VIA_DTO)` en una clase de `config`, y `WebSecurityConfig` no es el lugar. |
| `service/result/BudgetAlertLevel` | No existe ningún enum de nivel o estado calculado; los estados del dominio son `Character` porque se guardan, y este no se guarda. |
| `RecurringTransactionStatusFilterTest` | No hay prueba de repositorio propia para recurrentes; sus consultas se prueban dentro de `TransactionRepositoryTest`, que es de movimientos. |

### Contradicciones entre el código y la memoria

- `architecture.md` lista en `config` solo `WebSecurityConfig`. Se actualiza en T02 al crear `SpringDataWebConfig`.

### Impacto en el plan

- Ninguno.

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | `ed81a22` | `ITransactionRepository`, `IRecurringTransactionRepository`, `RecurringTransactionStatusFilterTest` [nuevo] | `RecurringTransactionStatusFilterTest` (5 casos: A, S, B, ajenos, vacío) | Rama renombrada a `feature/rest-review-transactions-budgets` (aprobado), con el plan y las tareas actualizados en este mismo commit. La consulta paginada de `ITransactionRepository` todavía no tiene prueba propia: la cubre T02 desde `TransactionFindAllFiltersTest`. 1039 pruebas en verde. |
| T02 | `8d22726` | `SpringDataWebConfig` [nuevo], `ITransactionService`, `TransactionServiceImpl`, `ITransactionRepository` (se quita `findAll(spec, Sort)`), `TransactionRestController`, `architecture.md` | `TransactionServiceImplTest` (+4: `from` = `to`, `sort` no permitido, tipo inválido, rango invertido; 2 adaptados), `TransactionFindAllFiltersTest` (reescrita: 17 casos con páginas, tipo, categoría, combinados, orden por monto, categoría ajena, página posterior a la última), `TransactionRestControllerTest` (+6: forma de página, `Pageable` por defecto, `size=500`/`size=0`/`page=-1`, `type=XY`, 400 del servicio) | Ninguna. CA-30 confirma que Spring Data aplica el customizer (riesgo del plan §11). Probado también en vivo con la app en `dev`: forma `{content, page}`, `size=500` → 100 y los cinco 400 esperados. 1058 pruebas en verde. |
| T03 | `29f83aa` | `TransactionServiceImpl` (`validateDate` con `PeriodPolicy.BUSINESS_ZONE`) | `TransactionServiceImplTest` (+2: hoy en Bogotá con la JVM en `Etc/GMT+12`; mañana en Bogotá con la JVM en `Pacific/Kiritimati`; la zona se restaura en `@AfterEach`) | Las 29 fechas "de hoy" que ya había en `TransactionServiceImplTest` pasaron de `LocalDate.now()` a un helper `today()` en la zona del negocio, para que no fallen en equipos con otra zona cerca de la medianoche (mismo archivo que lista la tarea). Comprobado que `createRejectsBusinessTomorrowWhenServerZoneIsAhead` falla con el código anterior y pasa con el nuevo. 1060 pruebas en verde. |
| T04 | `fcf4bbb` | `IRecurringTransactionService`, `RecurringTransactionServiceImpl`, `RecurringTransactionRestController` | `RecurringTransactionServiceImplTest` (+2: estado A con la consulta nueva, estado X; 1 adaptado que verifica que sin estado no se usa la consulta nueva), `RecurringTransactionRestControllerTest` (+3: `status=A`, `status=AB`, 400 del servicio; 1 adaptado) | Ninguna. 1065 pruebas en verde. |
| T05 | `bf77cb2` | `BudgetAlertLevel` [nuevo], `BudgetExecution`, `BudgetServiceImpl`, `BudgetExecutionResponse`, `BudgetRestController` | `BudgetServiceImplTest` (+6: OK sin gastos, 79,996 % = OK, 80 % = NEAR, igual al tope = NEAR, EXCEEDED con exceso 2000.00, exceso con 2 decimales; `getExecutions` comprueba un nivel por entrada), `BudgetRestControllerTest` (`alertLevel` y `exceededAmount` en E3, E4 y en el caso sobre el tope), `ReportRestControllerTest` (`budgets[0].alertLevel` y `budgets[0].exceededAmount`, CA-31), `ReportMapperTest` y `ReportServiceImplTest` (constructores) | Se agregó un caso no listado en el plan (exceso con 2 decimales cuando el tope o el consumido no los traen), que cubre el `setScale(2)` de RN-08. `ReportMapperImpl` generado mapea los dos campos (enum → `name()`). 1071 pruebas en verde. Una corrida suelta con `-Dtest` sin `clean` justo antes del commit dio "resolution failed" al cargar la clase; se verificó después con `clean test` (1071 en verde, 51 casos en `BudgetServiceImplTest`): era un problema de clases compiladas desactualizadas, no del código. |
