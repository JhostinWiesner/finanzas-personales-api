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
| T09 | `82791b7` y el commit de cierre siguiente | `architecture.md` (M4), este informe, nombres de pruebas, variables de Postman | — | Ver sección 3. La revisión posterior encontró y corrigió: informe incompleto, pruebas sin cita de CA-39, RN-07, RN-08 y RN-18, excepciones genéricas en `BudgetRepositoryTest` y variables de Postman sin declarar. El mensaje del commit fue `docs(budgets): close budgets feature` y no `chore(budgets): verify feature` como decía la tarea. |

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | OK (exit 0) |
| Cobertura de servicios nuevos (JaCoCo) | `BudgetServiceImpl` 100 % de líneas y 99 % de instrucciones; `BudgetRestController` 100 %; DTOs y records 100 %; `BudgetMapperImpl` 86 % de líneas (código generado por MapStruct); total del proyecto 92 % |
| Pruebas totales / nuevas | 651 / 128 (línea base 523) |
| Carpeta de Postman en el Runner | `3 - Presupuestos`: 25 peticiones en verde. Después de unir `develop`, la colección completa (`0 - Login`, `1 - Cuentas y categorías`, `2 - Movimientos` y `3 - Presupuestos`) pasó en el Runner sobre una base recién iniciada (confirmado por el responsable el 2026-11-08) |
| Swagger (solo si `rest-docs` ya está en `develop`) | N/A: `springdoc` no está en ninguna rama |
| MVC sin regresiones | OK. Pruebas automáticas en verde y comprobación contra la app en marcha: el login del admin redirige a `/mvc`; `/mvc/admin/users`, `roles` y `permissions` responden 200; una clave incorrecta vuelve al login con error |

## 4. Trazabilidad final

| HU / RN | Endpoint(s) | Prueba(s) | Request(s) de Postman |
|---------|-------------|-----------|-----------------------|
| HU-01 | E1, E2 | `BudgetServiceImplTest.findAll*`, `findById*`; `BudgetRepositoryTest`, `BudgetFindAllFiltersTest`; `BudgetRestControllerTest` (lista y detalle) | 2, 3, 14, 19, 21 |
| HU-02 | E3 | `BudgetServiceImplTest.create*`; `BudgetMapperTest` (validaciones); `BudgetRestControllerTest.create*` | 1, 10, 11, 12, 13, 22 |
| HU-03 | E4, E5 | `BudgetServiceImplTest.update*`, `delete*`; `BudgetRestControllerTest.update*`, `delete*` | 4, 16, 23, 24, 25, 26 |
| HU-04 | E6 | `BudgetServiceImplTest.getExecution*`; `TransactionBudgetQueriesTest`; `BudgetRestControllerTest.executionById*` | 5, 15 |
| HU-05 | E7 | `BudgetServiceImplTest.getExecutions*`; `BudgetRestControllerTest.executionOfMonth*` | 6 |
| HU-06 | E8 | `BudgetServiceImplTest.getSuggestions*`; `BudgetRestControllerTest.suggestions*` | 7, 9 |
| HU-07 | E9 | `BudgetServiceImplTest.confirmSuggestions*`; `BudgetRestControllerTest.confirm*` | 8, 17, 18 |
| RN-05 | E3, E9 | `BudgetRepositoryTest.uniqueConstraintRejectsDuplicates`; `create` duplicado | 12, 17 |
| RN-07 | E4, E5 | `BudgetServiceImplTest.updateChangesOnlyTheCap`, `deleteRemovesOwnBudget` | 4, 25 |
| RN-08 | E6, E7 | `getExecutionWithExpenses` (no guarda nada); `TransactionBudgetQueriesTest` | 5, 6 |
| RN-11 | E9 | `confirmSuggestionsWithIncomeCategoryThrows`, `...ExistingBudgetThrows` (`saveAll` nunca se invoca) | 17 |
| RN-16 | E8 | `getSuggestionsOfAlreadyBudgetedMonth`, `getSuggestionsOmitsInvisibleCategory` | 9 |
| RN-18 | E9 | `confirmSuggestionsAcceptsCategoryNotInPreviousMonth` (CA-39) | 8 |

Los 39 CA y los 18 RN de la spec tienen al menos una prueba que los cita en su `@DisplayName`.

## 5. Hallazgos y pendientes

- **Resuelto en T05:** `AuthRestControllerIntegrationTest.loginSuccess` fallaba en Windows por codificación (`Laura Pérez`) porque `data.sql` se leía con la codificación del sistema. Se corrigió con `spring.sql.init.encoding=UTF-8` en `application-dev.properties` (`e18c26c`). `transactions-report.md` sigue citando el problema como abierto.
- **Mensaje del 409 por concurrencia:** si dos creaciones del mismo periodo chocan, `RestExceptionHandler` responde 409 con el texto "el registro tiene información asociada", que describe otro caso. El código de estado es correcto. El handler es de `rest-foundation`; avisar a su responsable.
- **RN-06 en el repositorio:** la prueba de tope en cero pasa por la validación `@Positive` de la entidad y no por el `CHECK` de la base. El `CHECK` queda sin prueba directa.
- **Postman:** la colección se generó con script y no se exportó desde el workspace (T08). El Postman en modo local ya no abre JSON v2.1 y propone convertir a YAML v3. El equipo debe acordar formato y quién exporta. La rama `feature/rest-accounts-categories` también modifica el archivo, así que habrá conflicto al unirla.
- **Carpetas sin seguimiento** (`.postman/`, `postman/`, `src/test/postman/Finanzas Personales API/`): no se subieron; no están en `.gitignore`.
- **`AGENTS.md`** no tiene sección para `transactions` ni `budgets`.
- **Orden de la sugerencia:** por nombre de categoría, extendiendo C-08. Confirmado por el responsable el 2026-11-08; sin cambios de código.
- **Fuera de este feature:** feature `reports` (gastos e ingresos) sin empezar, anotaciones de Swagger pendientes de `rest-docs`, PR de `budgets` sin abrir.

## 5.1 Ajustes después de unir `develop` (2026-11-08)

- El merge con `develop` (que trae `accounts-categories`) dejó `IBudgetRepository` con dos declaraciones de interfaz y no compilaba; se corrigió conservando `existsByCategory_Id` (que usa `accounts-categories`) y `JpaSpecificationExecutor`.
- Se habían subido por error 75 archivos YAML de Postman (`postman/`, `.postman/`, generados por la app en modo local). Se quitaron del repositorio y se agregaron a `.gitignore`; la colección oficial sigue siendo el JSON de `src/test/postman/`.
- La carpeta de Postman se adaptó a la convención nueva: se llama `3 - Presupuestos`, ya no hace login (lo hace `0 - Login`), usa variables `seed` para los ids de categoría y rotula los pasos `Limpieza:` y `Verificar:`. Quedan 25 peticiones. La colección completa pasó en el Runner después de estos ajustes.
- `architecture.md` tenía filas duplicadas por el merge; se fusionaron. `AGENTS.md` tiene la sección de M3 y M4.

## 6. Cambios en la memoria

- `conventions.md`: fila `budgets` de la tabla de rutas con los cinco endpoints (documentos, `1ce9c3c`).
- `architecture.md`: M4 en las tablas de repositorios, servicios, resultados y controladores; la fila *Consumido de presupuesto* ya no dice «Pendiente» (`82791b7`).
