# Informe de implementación: Presupuestos

| Campo | Valor |
|-------|-------|
| Slug | `budgets` |
| Rama | `feature/rest-budgets` |
| Fecha de inicio | 2026-11-07 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `EntityNotFoundException`, `ValidationException`, `ConflictException` | `exception/` | 404, 400 y 409 de los servicios |
| `RestExceptionHandler` | `exception/` | Traduce esas excepciones, `DataIntegrityViolationException` (carrera en la restricción única) y la validación a `ProblemDetail` |
| Cadena `@Order(1)` y `@EnableMethodSecurity` | `config/WebSecurityConfig` | 401 y `@PreAuthorize` sin cambios de configuración |
| `SecurityUser` | `security/` | `getId()` da el `accessAccountId` del usuario autenticado |
| `ICategoryRepository.findVisibleById` | `repository/` | Resolver la categoría global o propia del usuario (RN-03) |
| `IAccessAccountRepository` | `repository/` | Resolver el propietario al crear, como `DebtServiceImpl` |
| `TransactionServiceImpl` (`Specification` para filtros opcionales) | `service/impl/` | Patrón de `findAll` con filtros opcionales |
| `TransactionMapper` (`unmappedTargetPolicy = ERROR`) | `mapper/` | Patrón del mapper con aplanado de la categoría |
| `DebtBalance`, `DebtBalanceResponse`, `DebtRestController.getBalance` | `service/result/`, `dto/response/`, `controller/rest/` | Patrón de dato calculado: record de servicio y response armado en el controlador |
| `TransactionRepositoryTest`, `TransactionFindAllFiltersTest` | `src/test/.../repository/` | Patrón de `@DataJpaTest` con `TestEntityManager` |
| `TransactionServiceImplTest`, `TransactionRestControllerTest` | `src/test/.../mocks/`, `.../controller/rest/` | Patrón de pruebas de servicio con Mockito y de controlador con `@MockitoBean` y `.with(user(...))` |
| `data.sql` | `src/main/resources/` | Ya trae los presupuestos de octubre de Laura y los movimientos que dan el consumido; no se modifica |
| MapStruct, `spring-boot-starter-data-jpa-test`, `spring-security-test`, JaCoCo | `pom.xml` | Ya están; no hacen falta dependencias nuevas |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `IBudgetRepository` | `repository/` | Hoy vacío: `JpaSpecificationExecutor`, `findByIdAndAccessAccount_Id`, `findByAccessAccount_IdAndMonthAndYear`, `findAll(Specification, Sort)` y los dos `existsBy...` (T01) |
| `ITransactionRepository` | `repository/` | Dos consultas de consumido por categoría y periodo (T01); no cambia ninguna existente |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `IBudgetService`, `BudgetServiceImpl` | M4 no tenía servicio |
| `BudgetExecution`, `BudgetSuggestion`, `BudgetProposal` | Datos calculados que no son entidades; no hay un record equivalente |
| `CategoryAmountTotal` | Proyección de la consulta agrupada por categoría; las existentes son de deudas y aportes |
| `BudgetRequest`, `BudgetUpdateRequest`, `BudgetSuggestionItemRequest`, `ConfirmBudgetSuggestionRequest`, `BudgetResponse`, `BudgetExecutionResponse`, `BudgetSuggestionResponse`, `BudgetMapper`, `BudgetRestController` | M4 no tenía API |
| Pruebas de repositorio, servicio, mapper y controlador de presupuestos | No existían |

### Contradicciones entre el código y la memoria

- Ninguna. `architecture.md` ya marca M4 y el consumido de presupuesto como pendientes; se actualiza en T09.

### Impacto en el plan

- Ninguno.

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|

## 3. Hallazgos fuera del alcance

- En Windows, `AuthRestControllerIntegrationTest.loginSuccess` (de `auth-jwt`) falla por codificación (`Laura Pérez`) si el JDK 17 usa cp1252; pasa con `JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8`. Ya reportado en el informe de `transactions`.
