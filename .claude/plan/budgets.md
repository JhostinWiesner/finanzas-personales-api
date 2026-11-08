# Plan: Presupuestos

| Campo | Valor |
|-------|-------|
| Slug | `budgets` |
| Spec | [`specs/budgets.md`](../specs/budgets.md) |
| Responsable | B — Daniel |
| Rama | `feature/rest-budgets` |
| Estado | Implementado |
| Última actualización | 2026-11-07 |

## 1. Resumen y trazabilidad

Un controlador `BudgetRestController` con un servicio `IBudgetService`. El CRUD sigue el patrón de `transactions`: el servicio recibe el `accessAccountId`, resuelve la categoría con `ICategoryRepository.findVisibleById` y responde `404` ante lo ajeno. El consumido se calcula con consultas agregadas nuevas en `ITransactionRepository`; el servicio devuelve records de `service/result` (`BudgetExecution`, `BudgetSuggestion`) y el controlador arma los responses. La sugerencia nunca inserta; la confirmación crea en bloque dentro de una sola transacción (todo o nada).

| HU | Endpoints | Métodos de servicio |
|----|-----------|---------------------|
| HU-01 | E1, E2 | `findAll`, `findById` |
| HU-02 | E3 | `create` |
| HU-03 | E4, E5 | `update`, `delete` |
| HU-04 | E6 | `getExecution` |
| HU-05 | E7 | `getExecutions` |
| HU-06 | E8 | `getSuggestions` |
| HU-07 | E9 | `confirmSuggestions` |

## 2. Contrato de la API

Base: `/finanzas-personales/rest`. Los segmentos literales (`execution`, `suggestions`) tienen prioridad sobre `/{id}` en Spring MVC, así que no chocan.

| # | Verbo y ruta | Permiso | Request | Response | Éxito | Errores |
|---|--------------|---------|---------|----------|-------|---------|
| E1 | `GET /budgets?month=&year=` (ambos opcionales) | `hasAuthority('FINANCE_READ')` | — | `List<BudgetResponse>` | 200 | 400, 401, 403 |
| E2 | `GET /budgets/{id}` | `hasAuthority('FINANCE_READ')` | — | `BudgetResponse` | 200 | 401, 403, 404 |
| E3 | `POST /budgets` | `hasAuthority('FINANCE_WRITE')` | `BudgetRequest` | `BudgetResponse` | 201 + `Location` | 400, 401, 403, 404, 409 |
| E4 | `PUT /budgets/{id}` | `hasAuthority('FINANCE_WRITE')` | `BudgetUpdateRequest` | `BudgetResponse` | 200 | 400, 401, 403, 404 |
| E5 | `DELETE /budgets/{id}` | `hasAuthority('FINANCE_WRITE')` | — | — | 204 | 401, 403, 404 |
| E6 | `GET /budgets/{id}/execution` | `hasAuthority('FINANCE_READ')` | — | `BudgetExecutionResponse` | 200 | 401, 403, 404 |
| E7 | `GET /budgets/execution?month=&year=` (por defecto, mes en curso) | `hasAuthority('FINANCE_READ')` | — | `List<BudgetExecutionResponse>` | 200 | 400, 401, 403 |
| E8 | `GET /budgets/suggestions?month=&year=` (por defecto, mes en curso) | `hasAuthority('FINANCE_READ')` | — | `List<BudgetSuggestionResponse>` | 200 | 400, 401, 403 |
| E9 | `POST /budgets/suggestions/confirm` | `hasAuthority('FINANCE_WRITE')` | `ConfirmBudgetSuggestionRequest` | `List<BudgetResponse>` | 201 + `Location` (`/rest/budgets?month=&year=`) | 400, 401, 403, 404, 409 |

Códigos de error:

- `400`: Bean Validation, categoría de ingreso (RF18), mes fuera de 1–12 o año fuera de 4 dígitos en los query params.
- `404`: presupuesto o categoría ajena o inexistente.
- `409`: presupuesto duplicado para usuario, categoría, mes y año; también al confirmar si una propuesta duplica uno existente o se repite una categoría en la lista.
- `200` con lista vacía: mes sin presupuestos (E7), o sin sugerencia (E8).

Ejemplo de E3:

```json
// request
{ "categoryId": 1, "month": 11, "year": 2026, "capAmount": 450000.00 }
// response 201, Location: .../rest/budgets/3
{ "id": 3, "categoryId": 1, "categoryName": "Alimentación", "month": 11, "year": 2026, "capAmount": 450000.00 }
```

Ejemplo de E6 (octubre de la semilla, categoría Gimnasio):

```json
{ "budgetId": 2, "categoryId": 4, "categoryName": "Gimnasio y Deporte", "month": 10, "year": 2026,
  "capAmount": 120000.00, "consumedAmount": 99000.00, "availableAmount": 21000.00, "percentage": 82.50 }
```

Ejemplo de E9:

```json
// request
{ "month": 11, "year": 2026,
  "items": [ { "categoryId": 1, "capAmount": 450000.00 }, { "categoryId": 4, "capAmount": 130000.00 } ] }
```

## 3. DTOs (`dto/request`, `dto/response`)

```java
public record BudgetRequest(
        @NotNull(message = "La categoría es obligatoria.") Long categoryId,
        @NotNull(message = "El mes es obligatorio.")
        @Min(value = 1, message = "El mes debe estar entre 1 y 12.")
        @Max(value = 12, message = "El mes debe estar entre 1 y 12.") Integer month,
        @NotNull(message = "El año es obligatorio.")
        @Min(value = 1000, message = "El año debe tener 4 dígitos.")
        @Max(value = 9999, message = "El año debe tener 4 dígitos.") Integer year,
        @NotNull(message = "El tope es obligatorio.")
        @Positive(message = "El tope debe ser mayor que cero.")
        @Digits(integer = 12, fraction = 2, message = "El tope admite máximo 2 decimales.") BigDecimal capAmount
) {}

public record BudgetUpdateRequest(
        @NotNull(message = "El tope es obligatorio.")
        @Positive(message = "El tope debe ser mayor que cero.")
        @Digits(integer = 12, fraction = 2, message = "El tope admite máximo 2 decimales.") BigDecimal capAmount
) {}

public record BudgetSuggestionItemRequest(
        @NotNull(message = "La categoría es obligatoria.") Long categoryId,
        @NotNull(message = "El tope es obligatorio.")
        @Positive(message = "El tope debe ser mayor que cero.")
        @Digits(integer = 12, fraction = 2, message = "El tope admite máximo 2 decimales.") BigDecimal capAmount
) {}

public record ConfirmBudgetSuggestionRequest(
        @NotNull @Min(1) @Max(12) Integer month,          // mismos mensajes que BudgetRequest
        @NotNull @Min(1000) @Max(9999) Integer year,
        @NotEmpty(message = "Debe enviar al menos un presupuesto.") @Valid List<BudgetSuggestionItemRequest> items
) {}

public record BudgetResponse(Long id, Long categoryId, String categoryName,
                             Integer month, Integer year, BigDecimal capAmount) {}

public record BudgetExecutionResponse(Long budgetId, Long categoryId, String categoryName,
                                      Integer month, Integer year, BigDecimal capAmount,
                                      BigDecimal consumedAmount, BigDecimal availableAmount,
                                      BigDecimal percentage) {}

public record BudgetSuggestionResponse(Long categoryId, String categoryName, BigDecimal capAmount) {}
```

`BudgetUpdateRequest` solo trae el tope (RN-13). Si el cliente envía `categoryId`, `month` o `year` en el `PUT`, Jackson los ignora y no cambian (CA-37); se verifica en la prueba del controlador (ver riesgos).

## 4. Mappers (`mapper`)

| Mapper | Método | Notas de `@Mapping` |
|--------|--------|---------------------|
| `BudgetMapper` (`unmappedTargetPolicy = ERROR`, como `TransactionMapper`) | `entityToDto(Budget)` | `category.id → categoryId`, `category.name → categoryName` |
| | `dtoToEntity(BudgetRequest)` | ignora `id`, `accessAccount`, `category` |
| | `dtoToEntity(BudgetUpdateRequest)` | ignora `id`, `accessAccount`, `category`, `month`, `year` |

Los datos calculados (`BudgetExecutionResponse`, `BudgetSuggestionResponse`) no pasan por MapStruct: el controlador los arma desde los records de `service/result`, como `DebtBalanceResponse`.

## 5. Repositorios

`IBudgetRepository` agrega `JpaSpecificationExecutor<Budget>` (mismo enfoque que `ITransactionRepository` para filtros opcionales, sin parámetros nulos en JPQL):

```java
public interface IBudgetRepository extends JpaRepository<Budget, Long>, JpaSpecificationExecutor<Budget> {

    @EntityGraph(attributePaths = "category")
    Optional<Budget> findByIdAndAccessAccount_Id(Long id, Long accessAccountId);

    @Override
    @EntityGraph(attributePaths = "category")
    List<Budget> findAll(Specification<Budget> spec, Sort sort);

    @EntityGraph(attributePaths = "category")
    List<Budget> findByAccessAccount_IdAndMonthAndYear(Long accessAccountId, Integer month, Integer year);

    boolean existsByAccessAccount_IdAndMonthAndYear(Long accessAccountId, Integer month, Integer year);

    boolean existsByAccessAccount_IdAndCategory_IdAndMonthAndYear(
            Long accessAccountId, Long categoryId, Integer month, Integer year);
}
```

`ITransactionRepository` agrega dos consultas de consumido (RN-08, RN-09). Los límites son inclusivos: `from` es el día 1 y `to` el último día del mes.

```java
@Query("""
        SELECT COALESCE(SUM(t.amount), 0) FROM Transaction t
        WHERE t.financialAccount.accessAccount.id = :accessAccountId
          AND t.category.id = :categoryId
          AND t.date BETWEEN :from AND :to
        """)
BigDecimal sumAmountByCategoryAndPeriod(@Param("accessAccountId") Long accessAccountId,
                                        @Param("categoryId") Long categoryId,
                                        @Param("from") LocalDate from, @Param("to") LocalDate to);

@Query("""
        SELECT t.category.id AS categoryId, SUM(t.amount) AS total FROM Transaction t
        WHERE t.financialAccount.accessAccount.id = :accessAccountId
          AND t.category.id IN :categoryIds
          AND t.date BETWEEN :from AND :to
        GROUP BY t.category.id
        """)
List<CategoryAmountTotal> sumAmountByCategoriesAndPeriod(@Param("accessAccountId") Long accessAccountId,
                                                         @Param("categoryIds") Collection<Long> categoryIds,
                                                         @Param("from") LocalDate from, @Param("to") LocalDate to);
```

Proyección en `repository/projection`:

```java
public interface CategoryAmountTotal {
    Long getCategoryId();
    BigDecimal getTotal();
}
```

La segunda consulta evita una consulta por presupuesto en E7. Las categorías sin gastos no aparecen en el resultado y el servicio les asigna `0`.

## 6. Servicios

Records en `service/result`:

```java
public record BudgetExecution(Long budgetId, Long categoryId, String categoryName, Integer month, Integer year,
                              BigDecimal capAmount, BigDecimal consumedAmount, BigDecimal availableAmount,
                              BigDecimal percentage) {}

public record BudgetSuggestion(Long categoryId, String categoryName, BigDecimal capAmount) {}

public record BudgetProposal(Long categoryId, BigDecimal capAmount) {}   // entrada de confirmSuggestions
```

```java
public interface IBudgetService {
    List<Budget> findAll(Long accessAccountId, Integer month, Integer year);
    Budget findById(Long accessAccountId, Long id);
    Budget create(Long accessAccountId, Budget budget, Long categoryId);
    Budget update(Long accessAccountId, Long id, Budget changes);
    void delete(Long accessAccountId, Long id);
    BudgetExecution getExecution(Long accessAccountId, Long id);
    List<BudgetExecution> getExecutions(Long accessAccountId, Integer month, Integer year);
    List<BudgetSuggestion> getSuggestions(Long accessAccountId, Integer month, Integer year);
    List<Budget> confirmSuggestions(Long accessAccountId, Integer month, Integer year, List<BudgetProposal> proposals);
}
```

`BudgetServiceImpl` (`@Service`, `@RequiredArgsConstructor`, `@Transactional(readOnly = true)`) usa `IBudgetRepository`, `ITransactionRepository`, `ICategoryRepository` e `IAccessAccountRepository`. Constantes: `EXPENSE = 'G'`, `ZoneId` `America/Bogota` (como indica `architecture.md`).

| Método | Reglas | Validaciones y excepciones | Tx |
|--------|--------|----------------------------|----|
| `findAll` | RN-01 | `month` fuera de 1–12 o `year` fuera de 1000–9999 → `ValidationException`. Filtros opcionales con `Specification`; orden por año, mes y nombre de categoría. | readOnly |
| `findById` | RN-01 | Ajeno o inexistente → `EntityNotFoundException("Presupuesto con ID X no encontrado.")` | readOnly |
| `create` | RN-01, RN-03 a RN-06, RN-14 | Categoría no visible → `EntityNotFoundException`; categoría `I` → `ValidationException("Solo se pueden presupuestar categorías de gasto.")`; ya existe el periodo → `ConflictException`. Asigna propietario y categoría. | `@Transactional` |
| `update` | RN-07, RN-13 | `findById`; copia solo `capAmount`. | `@Transactional` |
| `delete` | RN-12 | `findById`; borra el presupuesto. | `@Transactional` |
| `getExecution` | RN-08, RN-09, RN-15 | `findById`; consumido con `sumAmountByCategoryAndPeriod` del mes y año del presupuesto; arma `BudgetExecution`. | readOnly |
| `getExecutions` | RN-08, RN-15, RN-17 | Cada `month` o `year` nulo se completa con el valor en curso (C-09); validación de rango. Carga los presupuestos del periodo; ordena por nombre de categoría (C-08); sin ninguno devuelve lista vacía sin consultar movimientos; con ellos, una sola consulta agrupada. | readOnly |
| `getSuggestions` | RN-10, RN-16 | `month` o `year` nulos → mes en curso. Si el mes ya tiene algún presupuesto → lista vacía. Si no, toma los de `YearMonth.minusMonths(1)` (diciembre del año previo para enero), omite categorías que el usuario no puede ver y ordena por nombre de categoría (C-08) y mapea a `BudgetSuggestion`. No inserta. | readOnly |
| `confirmSuggestions` | RN-03 a RN-06, RN-11, RN-14 | Valida cada propuesta antes de guardar: categoría repetida en la lista → `ConflictException`; categoría no visible → `EntityNotFoundException`; categoría `I` → `ValidationException`; presupuesto ya existente → `ConflictException`. Cualquier excepción revierte toda la transacción; `saveAll` al final. Se acepta cualquier categoría de gasto visible, aunque no estuviera en el mes anterior (C-10, RN-18). | `@Transactional` |

Fórmulas (RN-15):

- `available = cap − consumed`.
- `percentage = consumed × 100 / cap`, `setScale(2, RoundingMode.HALF_UP)`. El tope es siempre mayor que cero, así que no hay división por cero.

## 7. Seguridad y configuración

Ninguno. La cadena `@Order(1)` ya exige autenticación en `/rest/**` y el permiso se aplica con `@PreAuthorize`. No hay permisos nuevos ni dependencias nuevas.

**Cambios propuestos en la memoria** (se aplican con la confirmación de la persona):

- `conventions.md` §Rutas: fila `budgets` → `/rest/budgets`, `/rest/budgets/{id}/execution`, `/rest/budgets/execution`, `/rest/budgets/suggestions`, `/rest/budgets/suggestions/confirm`.
- `architecture.md`: al implementar, quitar «Pendiente» en la fila *Consumido de presupuesto* y registrar M4 en las tablas de capas.

## 8. Estrategia de pruebas

**`BudgetServiceImplTest`** (`src/test/java/com/icesi/mocks/`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `findAll` solo del usuario y con filtro de mes y año | CA-01, CA-02 | lista filtrada |
| `findAll` con mes 13 | CA-09 | `ValidationException` |
| `findById` propio devuelve el presupuesto | CA-03 | presupuesto con categoría |
| `findById` ajeno o inexistente | CA-04, RN-01 | `EntityNotFoundException` |
| `create` válido asigna propietario y guarda | CA-07 | presupuesto guardado |
| `create` con categoría de ingreso | CA-08, RN-04 | `ValidationException`, sin guardar |
| `create` con categoría ajena o inexistente | CA-11, RN-03 | `EntityNotFoundException` |
| `create` duplicado | CA-10, RN-05 | `ConflictException` |
| `create` con año pasado y futuro | CA-38, RN-14 | guarda sin restricción |
| `update` cambia solo el tope | CA-13, CA-37, RN-13 | categoría, mes y año intactos |
| `update` ajeno | CA-15 | `EntityNotFoundException` |
| `delete` propio borra solo el presupuesto | CA-14, RN-12 | `delete` invocado; sin tocar movimientos |
| `delete` ajeno | CA-15 | `EntityNotFoundException`, sin `delete` |
| `getExecution` con gastos | CA-17, RN-09 | consumido, disponible y porcentaje correctos |
| `getExecution` sin gastos | CA-18 | consumido 0, disponible = tope, porcentaje 0.00 |
| `getExecution` por encima del tope | CA-19, RN-15 | disponible negativo, porcentaje > 100 |
| `getExecution` consulta con el rango del mes (28/29/30/31 días) | CA-20, RN-09 | `from` y `to` correctos, incluido febrero bisiesto |
| `getExecution` ajeno | CA-21 | `EntityNotFoundException` |
| `getExecutions` con presupuestos, usa la consulta agrupada | CA-23, RN-17 | una entrada por presupuesto; categoría sin gastos con 0 |
| `getExecutions` sin presupuestos | CA-24 | lista vacía y sin consultar movimientos |
| `getExecutions` sin mes ni año, o con solo uno | CA-25, C-09 | completa lo que falta con el mes y el año en curso |
| `getSuggestions` del mes sin presupuestos | CA-26, RN-10 | propuestas del mes anterior; no guarda |
| `getSuggestions` con el mes ya presupuestado | CA-27, RN-16 | lista vacía |
| `getSuggestions` con mes anterior vacío | CA-28 | lista vacía |
| `getSuggestions` en enero | CA-29 | consulta diciembre del año previo |
| `getSuggestions` omite categoría no visible | RN-16 | no aparece |
| `confirmSuggestions` válido | CA-31 | `saveAll` con las propuestas enviadas |
| `confirmSuggestions` con tope editado y propuesta quitada | CA-32 | solo las enviadas, con sus topes |
| `confirmSuggestions` con ingreso, categoría ajena o duplicado | CA-33, CA-34, RN-11 | excepción correspondiente y `saveAll` nunca invocado |
| `confirmSuggestions` con categoría repetida en la lista | CA-34 | `ConflictException` |
| `confirmSuggestions` con una categoría de gasto que no estaba en el mes anterior | CA-39, RN-18 | se crea sin consultar el mes anterior |

**`BudgetMapperTest`** (`src/test/java/com/icesi/mapper/`): aplanado de la categoría; `dtoToEntity` ignora `id`, propietario y categoría; `BudgetUpdateRequest` ignora mes y año (CA-37).

**`BudgetRepositoryTest`** (`@DataJpaTest`, `src/test/java/com/icesi/repository/`): `findByIdAndAccessAccount_Id` de otro usuario vacío (RN-01); filtro por mes y año con `Specification`; `existsBy...` con y sin coincidencia; la restricción única `uq_budgets_account_category_period` falla al duplicar (RN-05); `ck_budgets_cap_amount_positive` falla con tope 0 (RN-06).

**`TransactionBudgetQueriesTest`** (`@DataJpaTest`): `sumAmountByCategoryAndPeriod` cuenta solo la categoría, el usuario y el mes; no cuenta otro mes, otra categoría ni otro usuario; incluye los días 1 y último del mes; devuelve 0 sin movimientos (CA-18, CA-20). `sumAmountByCategoriesAndPeriod` agrupa por categoría con las mismas exclusiones.

**`BudgetRestControllerTest`** (`src/test/java/com/icesi/controller/rest/`, estilo de `TransactionRestControllerTest`: `@SpringBootTest @AutoConfigureMockMvc`, `@MockitoBean IBudgetService`, usuario con `.with(user(...))`):

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| E1 a E9 con permiso | CA-01, CA-03, CA-17, CA-23, CA-26 | 200 y campos del JSON, incluido `percentage` con 2 decimales |
| E3 válido | CA-07 | 201 y `Location` terminado en `/rest/budgets/{id}` |
| E3 con tope 0, negativo, 3 decimales, mes 13, año de 2 dígitos o sin campos | CA-09 | 400 con `errors` por campo; el servicio no se invoca |
| E3 con `ValidationException`, `EntityNotFoundException`, `ConflictException` | CA-08, CA-10, CA-11 | 400, 404, 409 |
| E4 con campos extra (`categoryId`, `month`, `year`) | CA-37 | 200; el servicio recibe solo el tope |
| E4 con tope inválido | CA-16 | 400 |
| E5 | CA-14 | 204 sin cuerpo |
| E9 con lista vacía | CA-35 | 400 |
| E9 válido | CA-31 | 201 y `Location` |
| Sin token | CA-05 | 401 |
| Sin `FINANCE_READ` (E1, E2, E6 a E8) y sin `FINANCE_WRITE` (E3, E4, E5, E9) | CA-06, CA-12, CA-22, CA-30, CA-36 | 403; el servicio no se invoca |
| `month=abc` en E7 | — | 400 por tipo incorrecto |

## 9. Datos falsos

**Fixtures de prueba:** métodos `buildAccessAccount()`, `buildCategory(type)`, `buildBudget(category, month, year, cap)` y `buildSecurityUser(id, permisos)`. Las pruebas `@DataJpaTest` crean sus datos con `TestEntityManager` y no dependen de los ids de `data.sql`.

**`data.sql` (dev):** no hace falta agregar nada. La semilla ya cubre los escenarios de Postman:

- Laura (cuenta 2) tiene presupuestos de octubre de 2026: Alimentación (categoría 1, tope 400 000) y Gimnasio y Deporte (categoría 4, tope 120 000).
- Sus movimientos de octubre dan consumido de 35 000 en Alimentación y de 99 000 en Gimnasio (82,50 %).
- Tiene un movimiento de septiembre de 10 000 en Transporte (categoría 2); con un presupuesto de Transporte de septiembre con tope 5 000 da consumido 10 000, disponible −5 000 y porcentaje 200,00.
- Noviembre de 2026 está sin presupuestos, así que octubre se ofrece como sugerencia.
- La categoría 3 es de ingreso (RF18) y la 5 pertenece a Mateo (404). El administrador no tiene presupuestos (404 sobre uno de Laura).

## 10. Postman (carpeta `3 - Presupuestos` con `Casos felices` y `Casos de error`)

Colección: `src/test/postman/finanzas-personales.postman_collection.json`. Las rutas son completas (`{{baseUrl}}/rest/budgets`) y cada request lleva `Authorization: Bearer {{tokenUser}}`, salvo donde se indica. Las fechas son fijas.

Variables de colección de este feature: `budgetId` (presupuesto de septiembre), `budgetNovId1`, `budgetNovId2` (confirmación de noviembre). Los ids de categoría de `data.sql` son variables: `seedGlobalCategoryId` (1), `seedTransportCategoryId` (2), `seedIncomeCategoryId` (3), `seedGymCategoryId` (4) y `categoryIdOtroUsuario` (5). `tokenNoPermissions` lo guarda `0 - Login`, según la convención de Postman actualizada en `accounts-categories`.

**`Casos felices`**

| Orden | Request | Variables | Tests |
|-------|---------|-----------|-------|
| 1 | `POST /rest/budgets` Transporte (cat. 2), 9/2026, tope 5000 | guarda `budgetId` | 201, `Location`, `categoryName` |
| 2 | `GET /rest/budgets?month=10&year=2026` | — | 200, solo propios, 2 presupuestos |
| 3 | `GET /rest/budgets/{{budgetId}}` | — | 200, campos iguales |
| 4 | `PUT /rest/budgets/{{budgetId}}` tope 8000 con `month: 1` en el cuerpo | — | 200, tope 8000, mes sigue en 9 |
| 5 | `GET /rest/budgets/{{budgetId}}/execution` | — | 200, consumido 10000, disponible −2000, porcentaje 125.00 |
| 6 | `GET /rest/budgets/execution?month=10&year=2026` | — | 200, 2 entradas; Gimnasio consumido 99000 y 82.50 |
| 7 | `GET /rest/budgets/suggestions?month=11&year=2026` | — | 200, 2 propuestas de octubre |
| 8 | `POST /rest/budgets/suggestions/confirm` noviembre con topes editados | guarda `budgetNovId1`, `budgetNovId2` | 201, 2 presupuestos de 11/2026 |
| 9 | `GET /rest/budgets/suggestions?month=11&year=2026` | — | 200, lista vacía |

**`Casos de error`** (las últimas peticiones limpian lo creado y necesitan que corran los errores antes)

| Orden | Request | Variables | Tests |
|-------|---------|-----------|-------|
| 10 | `POST /rest/budgets` categoría de ingreso (3) | — | 400 |
| 11 | `POST /rest/budgets` con tope 0 y mes 13 | — | 400, `errors.capAmount` y `errors.month` |
| 12 | `POST /rest/budgets` duplicado (cat. 1, 10/2026) | — | 409 |
| 13 | `POST /rest/budgets` con categoría de otro usuario (5) | — | 404 |
| 14 | `GET /rest/budgets/{{budgetId}}` con `tokenAdmin` | — | 404 |
| 15 | `GET /rest/budgets/{{budgetId}}/execution` con `tokenAdmin` | — | 404 |
| 16 | `PUT /rest/budgets/{{budgetId}}` con `tokenAdmin` | — | 404 |
| 17 | `POST /rest/budgets/suggestions/confirm` con noviembre ya presupuestado | — | 409 |
| 18 | `POST /rest/budgets/suggestions/confirm` con lista vacía | — | 400 |
| 19 | `GET /rest/budgets` sin token | — | 401 |
| 20 | `GET /rest/budgets` con `tokenNoPermissions` | — | 403 |
| 21 | `POST /rest/budgets` con `tokenNoPermissions` | — | 403 |
| 22 | Limpieza: `DELETE /rest/budgets/{{budgetNovId1}}` | — | 204 |
| 23 | Limpieza: `DELETE /rest/budgets/{{budgetNovId2}}` | — | 204 |
| 24 | Limpieza: `DELETE /rest/budgets/{{budgetId}}` | — | 204 |
| 25 | Verificar: `GET /rest/budgets/{{budgetId}}` | — | 404 (ya eliminado) |

## 11. Riesgos y decisiones

- **Mes y año opcionales en E8** — la spec no dice qué pasa si faltan. `RestExceptionHandler` convierte `MissingServletRequestParameterException` en `500` (cae en el `Exception` genérico), así que un parámetro `required` daría un error feo. Se aplica el mismo valor por defecto de E7 (mes en curso) y se valida el rango en el servicio. Si la persona prefiere exigirlos, hay que agregar un handler para ese caso.
- **`Specification` en `findAll`** — alternativa descartada: JPQL con `:month IS NULL OR ...`, que da problemas de tipo con parámetros nulos en PostgreSQL. Se reutiliza el enfoque ya probado en `transactions`.
- **Consulta agrupada en E7** — alternativa descartada: llamar `sumAmountByCategoryAndPeriod` por presupuesto (N+1). Se mantiene la individual solo para E6.
- **No se filtra el consumido por tipo `I`/`G`** — RN-04 garantiza que el presupuesto es de una categoría de gasto, así que la suma ya es solo de gastos. Se asume que el tipo de una categoría no cambia; si cambiara, el presupuesto histórico seguiría contando sus movimientos.
- **Filtro de visibilidad en la sugerencia (RN-16)** — hoy una categoría con presupuesto no puede dejar de ser visible (la FK impide borrarla), así que el filtro es defensivo. Se mantiene por la decisión C-05.
- **Campos extra en el `PUT` (CA-37)** — depende de que Jackson 3 no falle ante propiedades desconocidas. Boot lo desactiva por defecto; la prueba del controlador lo verifica y, si fallara, se agrega `@JsonIgnoreProperties(ignoreUnknown = true)` al record.
- **Se modifica `ITransactionRepository`** — es de `transactions` (ya integrado). Solo se agregan dos consultas; ninguna existente cambia. Las dos pruebas de repositorio están en una clase nueva para no tocar las pruebas de `transactions`.
- **Concurrencia en la creación** — dos creaciones simultáneas del mismo periodo pasan la comprobación previa; la restricción única de la base falla y `DataIntegrityViolationException` responde `409` por `RestExceptionHandler`.
- **Sin cambios al modelo** — `Budget` ya trae la restricción única y el `CHECK` del tope; no se toca.
