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
| T01 | `eac2d5c` | `IBudgetRepository`, `ITransactionRepository`, `CategoryAmountTotal`, `Budget` (repositorios) | 14 (`BudgetRepositoryTest` 7, `TransactionBudgetQueriesTest` 7) | Ninguna. Subido al remoto junto con los documentos (`1ce9c3c`). |
| T02 | `17c5769`, `751fbbf`, `be48ab4` | `IBudgetService`, `BudgetServiceImpl` (CRUD), `BudgetServiceImplTest` | 15 + 7 (`BudgetFindAllFiltersTest`, agregado a pedido del responsable) | `BudgetServiceImpl` no tenía `ITransactionRepository` hasta T03. Se agregó el `BudgetFindAllFiltersTest` extra; su trazado quedó en `be48ab4`. Import sin usar retirado en T04. |
| T03 | `4a40106` | `BudgetExecution`, `getExecution`, `getExecutions` | 14 | Ninguna. |
| T04 | `3950543` | `BudgetSuggestion`, `BudgetProposal`, `getSuggestions`, `confirmSuggestions` | 16 | Se extrajeron `findBudgetableCategory`, `validateNotDuplicated` y `findOwner` para compartir con `create`. La ordenación de sugerencias por nombre extiende C-08, decisión marcada para revisión. Se agregó C-10 (confirmar acepta cualquier categoría de gasto visible). |
| T05 | `e18c26c` | 4 requests, 3 responses, `BudgetMapper`, `BudgetMapperTest` | 10 | Se agregó `spring.sql.init.encoding=UTF-8` en `application-dev.properties` (no estaba en la tarea; trazado en T05). Investigado `project.build.sourceEncoding`: no era necesario, ya lo hereda de `spring-boot-starter-parent`. Commit corregido con `--amend` antes de subir. |
| T06 | `dbe63a3`, `9436ef7` | `BudgetRestController` (E1 a E5), `BudgetRestControllerTest` | 29 | Ninguna. CA-37 cumple sin `@JsonIgnoreProperties`; Jackson ignora campos desconocidos. Commit de documentos separado en `9436ef7`. |
| T07 | `9e18d40` | `BudgetRestController` (E6 a E9), `BudgetRestControllerTest` | 23 | Ninguna. El `Location` de E9 apunta a la lista del mes `/rest/budgets?month=&year=`. |
| T08 | `9915a8d` | `finanzas-personales.postman_collection.json` (carpeta `Budgets`, 26 peticiones) | Postman (26 peticiones con tests; no es JUnit) | **Desvío:** la colección se generó con script y no se exportó desde el workspace de Postman (la exportación no estaba disponible en la app/web). Validada con el Runner. Petición 17 corregida (mes 11, categoría 1). Otras carpetas no cambiaron (verificado con `git`: solo se agregaron líneas). Pendiente: el equipo debe decidir si exporta desde el workspace compartido antes de la entrega. |
| T09 | — | `architecture.md` (M4), este informe | — | `./mvnw clean verify` en verde: 651 pruebas, 0 fallos, cobertura JaCoCo 92 % total; clases de presupuestos entre 86 % y 100 % (la de 86 % es código generado por MapStruct). |

## 3. Hallazgos fuera del alcance

- En Windows, `AuthRestControllerIntegrationTest.loginSuccess` (de `auth-jwt`) falla por codificación (`Laura Pérez`) si el JDK 17 usa cp1252; pasa con `JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8`. Ya reportado en el informe de `transactions`.
