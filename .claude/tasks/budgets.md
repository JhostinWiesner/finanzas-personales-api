# Tasks: Presupuestos

| Campo | Valor |
|-------|-------|
| Slug | `budgets` |
| Plan | [`plan/budgets.md`](../plan/budgets.md) |
| Responsable | B — Daniel |
| Rama | `feature/rest-budgets` |
| Estado | Implementado |
| Bloqueos externos | Ninguno (`transactions`, `auth-jwt` y `rest-foundation` ya están en `develop`). T01 agrega dos consultas a `ITransactionRepository`, que es de `transactions`: no cambia ninguna existente. |

## Progreso

- [x] T01 — Consultas de repositorio
- [x] T02 — `BudgetService`: consultar, crear, actualizar y eliminar
- [x] T03 — `BudgetService`: ejecución [P con T04 y T05]
- [x] T04 — `BudgetService`: sugerencia y confirmación [P con T03 y T05]
- [x] T05 — DTOs y mapper [P con T02 a T04]
- [x] T06 — `BudgetRestController`: CRUD (E1 a E5)
- [x] T07 — `BudgetRestController`: ejecución y sugerencia (E6 a E9)
- [x] T08 — Carpeta `Budgets` de Postman
- [x] T09 — Verificación final

Orden: T01 va primero. T02 requiere T01; T03 y T04 requieren T02 (extienden `IBudgetService` y `BudgetServiceImpl`); T06 requiere T02 y T05; T07 requiere T03, T04, T05 y T06; T08 requiere T06 y T07. `data.sql` no cambia: el plan §9 confirma que la semilla ya cubre los escenarios. No se tocan `controller/mvc`, `templates/` ni `WebSecurityConfig`, y las entidades no cambian. Sin anotaciones de Swagger, porque `rest-docs` aún no está en `develop`. Pruebas con `@DisplayName` en español citando CA/RN. Sin comentarios ni Javadoc en las clases.

---

## T01 — Consultas de repositorio

**Cubre:** plan §5; RN-01, RN-05, RN-06, RN-08, RN-09; CA-04, CA-18, CA-20
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/IBudgetRepository.java`
- `[modificar]` `src/main/java/com/icesi/repository/ITransactionRepository.java`
- `[nuevo]` `src/main/java/com/icesi/repository/projection/CategoryAmountTotal.java`
- `[nuevo]` `src/test/java/com/icesi/repository/BudgetRepositoryTest.java`
- `[nuevo]` `src/test/java/com/icesi/repository/TransactionBudgetQueriesTest.java`

**Cambios**

- `IBudgetRepository` extiende también `JpaSpecificationExecutor<Budget>` y agrega: `findByIdAndAccessAccount_Id` y `findByAccessAccount_IdAndMonthAndYear` (ambos con `@EntityGraph(attributePaths = "category")`), `findAll(Specification, Sort)` con el mismo `@EntityGraph`, `existsByAccessAccount_IdAndMonthAndYear` y `existsByAccessAccount_IdAndCategory_IdAndMonthAndYear`.
- `ITransactionRepository` agrega `sumAmountByCategoryAndPeriod` (`COALESCE(SUM(t.amount), 0)`, filtro por propietario vía la cuenta financiera, categoría y `BETWEEN :from AND :to`) y `sumAmountByCategoriesAndPeriod` (`GROUP BY t.category.id`, `IN :categoryIds`).
- `CategoryAmountTotal` con `getCategoryId()` y `getTotal()`.
- `BudgetRepositoryTest` (`@DataJpaTest`, datos propios con `TestEntityManager`): consulta por id de otro usuario vacía; `findAll` con `Specification` por mes y año; los dos `existsBy...` con y sin coincidencia; la restricción única `uq_budgets_account_category_period` falla al duplicar; `ck_budgets_cap_amount_positive` falla con tope 0.
- `TransactionBudgetQueriesTest` (`@DataJpaTest`): cuenta solo la categoría, el usuario y el mes; excluye otro mes, otra categoría y otro usuario; incluye el día 1 y el último día del mes; devuelve `0` sin movimientos; la consulta agrupada devuelve una fila por categoría con las mismas exclusiones.

**Validación**

- `./mvnw clean test` en verde.
- Pasan `BudgetRepositoryTest` y `TransactionBudgetQueriesTest`; las pruebas existentes de `TransactionRepositoryTest` y `TransactionFindAllFiltersTest` siguen pasando.

**Commit:** `feat(budgets): add budget and consumed-amount queries (budgets T01)`

---

## T02 — `BudgetService`: consultar, crear, actualizar y eliminar

**Cubre:** E1 a E5; HU-01, HU-02, HU-03; RN-01 a RN-07, RN-12 a RN-14; CA-01 a CA-04, CA-07 a CA-11, CA-13 a CA-16, CA-38
**Depende de:** T01

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/IBudgetService.java`
- `[nuevo]` `src/main/java/com/icesi/service/impl/BudgetServiceImpl.java`
- `[nuevo]` `src/test/java/com/icesi/mocks/BudgetServiceImplTest.java`
- `[nuevo]` `src/test/java/com/icesi/repository/BudgetFindAllFiltersTest.java` (agregado a pedido del responsable)

**Cambios**

- `IBudgetService` con `findAll(Long accessAccountId, Integer month, Integer year)`, `findById`, `create(Long accessAccountId, Budget budget, Long categoryId)`, `update(Long accessAccountId, Long id, Budget changes)` y `delete`. Las demás firmas del plan §6 se agregan en T03 y T04.
- `BudgetServiceImpl` (`@Service`, `@RequiredArgsConstructor`, `@Transactional(readOnly = true)`) con `IBudgetRepository`, `ITransactionRepository`, `ICategoryRepository` e `IAccessAccountRepository`; constante `EXPENSE = 'G'`.
- `findAll`: valida `month` en 1–12 y `year` en 1000–9999 si vienen (`ValidationException`); arma la `Specification` con propietario y filtros opcionales; orden por año, mes y nombre de categoría.
- `findById`: ajeno o inexistente → `EntityNotFoundException("Presupuesto con ID X no encontrado.")`.
- `create` (`@Transactional`): categoría con `findVisibleById` (no visible → `EntityNotFoundException`); categoría `I` → `ValidationException("Solo se pueden presupuestar categorías de gasto.")`; periodo existente → `ConflictException`; asigna propietario y categoría; guarda.
- `update` (`@Transactional`): `findById` y copia solo `capAmount`.
- `delete` (`@Transactional`): `findById` y borra.
- `BudgetFindAllFiltersTest` (`@DataJpaTest` con `@Import(BudgetServiceImpl.class)`): ejecuta la `Specification` de `findAll` contra H2 (sin filtros, por mes y año, solo por año, solo por mes, otro usuario, periodo vacío, mes inválido) y comprueba el orden por año, mes y nombre de categoría.
- Pruebas (`@ExtendWith(MockitoExtension.class)`) de los casos de `findAll`, `findById`, `create`, `update` y `delete` del plan §8, incluido el 404 por recurso ajeno, el rechazo de ingreso, el duplicado y la creación en años pasado y futuro.

**Validación**

- `./mvnw clean test` en verde.
- `BudgetServiceImplTest` pasa y cubre cada RN de la columna «Cubre» con al menos un caso válido y uno inválido.

**Commit:** `feat(budgets): add budget service CRUD (budgets T02)`

---

## T03 — `BudgetService`: ejecución [P]

**Cubre:** E6, E7; HU-04, HU-05; RN-08, RN-09, RN-15, RN-17; CA-17 a CA-21, CA-23 a CA-25
**Depende de:** T02

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/result/BudgetExecution.java`
- `[modificar]` `src/main/java/com/icesi/service/IBudgetService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/BudgetServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/BudgetServiceImplTest.java`

**Cambios**

- Record `BudgetExecution(budgetId, categoryId, categoryName, month, year, capAmount, consumedAmount, availableAmount, percentage)`.
- `getExecution(accessAccountId, id)`: `findById`; consumido con `sumAmountByCategoryAndPeriod` del mes y año del presupuesto (`YearMonth`: día 1 y último día); `available = cap − consumed`; `percentage = consumed × 100 / cap` con `setScale(2, RoundingMode.HALF_UP)`.
- `getExecutions(accessAccountId, month, year)`: nulos → mes en curso con `America/Bogota`; valida el rango; sin presupuestos devuelve lista vacía sin consultar movimientos; con ellos, una sola `sumAmountByCategoriesAndPeriod` y `0` para las categorías sin gastos.
- Pruebas de los casos de `getExecution` y `getExecutions` del plan §8: con gastos, sin gastos, sobre el tope, rangos de mes de 28, 29, 30 y 31 días (incluido febrero bisiesto), ajeno, consulta agrupada, mes vacío y mes en curso por defecto.

**Validación**

- `./mvnw clean test` en verde.
- Pasan las pruebas nuevas de `getExecution` y `getExecutions`.

**Commit:** `feat(budgets): add budget execution calculation (budgets T03)`

---

## T04 — `BudgetService`: sugerencia y confirmación [P]

**Cubre:** E8, E9; HU-06, HU-07; RN-03 a RN-06, RN-10, RN-11, RN-14, RN-16; CA-26 a CA-29, CA-31 a CA-35
**Depende de:** T02

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/result/BudgetSuggestion.java`
- `[nuevo]` `src/main/java/com/icesi/service/result/BudgetProposal.java`
- `[modificar]` `src/main/java/com/icesi/service/IBudgetService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/BudgetServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/BudgetServiceImplTest.java`

**Cambios**

- Records `BudgetSuggestion(categoryId, categoryName, capAmount)` y `BudgetProposal(categoryId, capAmount)`.
- `getSuggestions(accessAccountId, month, year)`: nulos → mes en curso; valida el rango; si el mes ya tiene algún presupuesto, lista vacía; si no, toma los de `YearMonth.minusMonths(1)`, omite las categorías que el usuario no puede ver y mapea a `BudgetSuggestion`. No guarda nada.
- `confirmSuggestions(accessAccountId, month, year, proposals)` (`@Transactional`): valida todas las propuestas antes de guardar (categoría repetida en la lista → `ConflictException`; no visible → `EntityNotFoundException`; categoría `I` → `ValidationException`; presupuesto existente → `ConflictException`) y recién entonces `saveAll`.
- Pruebas del plan §8: sugerencia del mes sin presupuestos, mes ya presupuestado, mes anterior vacío, enero (diciembre del año previo), categoría no visible omitida, confirmación válida, con tope editado y propuesta quitada, con ingreso, ajena, duplicada y repetida (verificando que `saveAll` nunca se invoca).

**Validación**

- `./mvnw clean test` en verde.
- Pasan las pruebas nuevas de `getSuggestions` y `confirmSuggestions`.

**Commit:** `feat(budgets): add budget suggestions and confirmation (budgets T04)`

---

## T05 — DTOs y mapper [P]

**Cubre:** plan §3 y §4; RN-02, RN-06, RN-13, RN-14, RN-15; CA-09, CA-37
**Depende de:** —

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/request/BudgetRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/request/BudgetUpdateRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/request/BudgetSuggestionItemRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/request/ConfirmBudgetSuggestionRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/BudgetResponse.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/BudgetExecutionResponse.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/BudgetSuggestionResponse.java`
- `[nuevo]` `src/main/java/com/icesi/mapper/BudgetMapper.java`
- `[nuevo]` `src/test/java/com/icesi/mapper/BudgetMapperTest.java`
- `[modificar]` `src/main/resources/application-dev.properties` (agregado a pedido del responsable: `spring.sql.init.encoding=UTF-8`, porque `data.sql` se leía con la codificación del sistema y `AuthRestControllerIntegrationTest.loginSuccess` fallaba en Windows)

**Cambios**

- Records del plan §3 con las validaciones y los mensajes en español (`@NotNull`, `@Min`/`@Max` de mes y año, `@Positive`, `@Digits(integer = 12, fraction = 2)`, `@NotEmpty` y `@Valid` en la lista).
- `BudgetMapper` (`@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)`): `entityToDto` con `category.id → categoryId` y `category.name → categoryName`; `dtoToEntity(BudgetRequest)` ignora `id`, `accessAccount` y `category`; `dtoToEntity(BudgetUpdateRequest)` ignora además `month` y `year`.
- `BudgetMapperTest`: aplanado de la categoría, campos ignorados en ambos `dtoToEntity` y que el de actualización solo copia el tope.

**Validación**

- `./mvnw clean test` en verde (el procesador de MapStruct compila el mapper sin advertencias de campos sin mapear).
- `BudgetMapperTest` pasa.

**Commit:** `feat(budgets): add budget DTOs and mapper (budgets T05)`

---

## T06 — `BudgetRestController`: CRUD (E1 a E5)

**Cubre:** E1 a E5; HU-01, HU-02, HU-03; CA-01 a CA-16, CA-37, CA-38
**Depende de:** T02, T05

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/controller/rest/BudgetRestController.java`
- `[nuevo]` `src/test/java/com/icesi/controller/rest/BudgetRestControllerTest.java`

**Cambios**

- `@RestController @RequestMapping("/rest/budgets") @RequiredArgsConstructor` con `IBudgetService` y `BudgetMapper`.
- `GET` (filtros opcionales `month` y `year`) y `GET /{id}` con `hasAuthority('FINANCE_READ')`; `POST` (`201` + `Location`), `PUT /{id}` con `BudgetUpdateRequest` (`200`) y `DELETE /{id}` (`204`) con `hasAuthority('FINANCE_WRITE')`. El usuario sale de `@AuthenticationPrincipal SecurityUser`.
- `BudgetRestControllerTest` (`@SpringBootTest @AutoConfigureMockMvc`, `@MockitoBean IBudgetService`, `.with(user(...))`): `200` de la lista y del detalle; `201` con `Location`; `400` por tope 0, negativo, 3 decimales, mes 13, año de 2 dígitos y campos faltantes, sin invocar el servicio; `400`, `404` y `409` desde el servicio; `PUT` con `categoryId`, `month` y `year` extra que responde `200` y entrega al servicio solo el tope (CA-37); `204`; `401` sin token; `403` sin `FINANCE_READ` o sin `FINANCE_WRITE`.

**Validación**

- `./mvnw clean test` en verde.
- `BudgetRestControllerTest` pasa. Si CA-37 falla porque Jackson rechaza propiedades desconocidas, agregar `@JsonIgnoreProperties(ignoreUnknown = true)` a `BudgetUpdateRequest` (plan §11).

**Commit:** `feat(budgets): add budget REST controller (budgets T06)`

---

## T07 — `BudgetRestController`: ejecución y sugerencia (E6 a E9)

**Cubre:** E6 a E9; HU-04 a HU-07; CA-17 a CA-36
**Depende de:** T03, T04, T05, T06

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/BudgetRestController.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/BudgetRestControllerTest.java`

**Cambios**

- `GET /{id}/execution` y `GET /execution` (`month` y `year` opcionales) → `BudgetExecutionResponse`, armado en el controlador desde `BudgetExecution`.
- `GET /suggestions` (`month` y `year` opcionales) → `List<BudgetSuggestionResponse>`, todos con `hasAuthority('FINANCE_READ')`.
- `POST /suggestions/confirm` con `ConfirmBudgetSuggestionRequest`, `hasAuthority('FINANCE_WRITE')`: convierte los ítems a `BudgetProposal`, llama a `confirmSuggestions` y responde `201` con `List<BudgetResponse>` y `Location` hacia `/rest/budgets?month=&year=`.
- Pruebas: `200` con `percentage` de 2 decimales; lista vacía (CA-24, CA-27, CA-28); `201` con `Location`; `400` por lista vacía (CA-35); `404` y `409` desde el servicio; `400` por `month=abc`; `401` sin token; `403` sin permiso en E6 a E9.

**Validación**

- `./mvnw clean test` en verde.
- Las pruebas nuevas de `BudgetRestControllerTest` pasan.

**Commit:** `feat(budgets): expose budget execution and suggestion endpoints (budgets T07)`

---

## T08 — Carpeta `Budgets` de Postman

**Cubre:** plan §10; flujo completo con token real
**Depende de:** T06, T07
**Bloqueada por:** — (`auth-jwt` ya integrado; la carpeta `0 - Login` existe)

**Archivos**

- `[modificar]` `src/test/postman/finanzas-personales.postman_collection.json` (exportado desde el workspace compartido; no se edita a mano)

**Cambios**

- Crear la carpeta `Budgets` con `Casos felices` (peticiones 1 a 9) y `Casos de error` (peticiones 10 a 26), en el orden del plan §10.
- Cada petición lleva su script post-response con `pm.test` del código HTTP y del cuerpo; los ids se guardan con `pm.collectionVariables.set`.
- Variables de colección: `budgetId`, `budgetNovId1`, `budgetNovId2` y `tokenNoPermissions` (si la carpeta `Transactions` no la dejó ya).
- Las últimas peticiones limpian lo creado (noviembre y septiembre) y la 26 comprueba el `404` del presupuesto eliminado.

**Validación**

- `0 - Login`, `Transactions` y `Budgets` pasan sin fallos en el Collection Runner sobre una base `dev` recién iniciada.
- Los recursos creados quedan eliminados al final de la carpeta.

**Commit:** `test(budgets): add Postman folder for budgets (budgets T08)`

---

## T09 — Verificación final

**Cubre:** todo el feature
**Depende de:** T01 a T08

**Validación**

- [x] `./mvnw clean verify` en verde (651 pruebas, `BudgetServiceImpl` 100 % de líneas), revisando en el informe de JaCoCo la cobertura de `BudgetServiceImpl`.
- [x] Carpeta de Postman del feature ejecutada en el Collection Runner sobre una base recién iniciada, sin fallos. (`Budgets` 26/26 en verde; corrida completa de la colección confirmada por el responsable.)
- [x] (N/A: `rest-docs` no está en `develop`) Todos los endpoints aparecen documentados en `/finanzas-personales/swagger-ui.html`.
- [x] El login y las pantallas del MVC siguen funcionando. (Pruebas automáticas en verde y comprobación contra la app en marcha: login del admin redirige a `/mvc`, `/mvc/admin/users`, `roles` y `permissions` responden 200, y una clave incorrecta se rechaza.)
- [x] Toda HU y RN de la spec está cubierta (tabla de trazabilidad del plan).
- [x] `architecture.md` actualizado: M4 en las tablas de capas y quitado «Pendiente» de la fila *Consumido de presupuesto*; `AGENTS.md` sin cambios si no se agregaron archivos a `.claude/` distintos de spec, plan y tasks.
- [x] Informe `tasks/budgets-report.md` escrito.
- [x] Estados actualizados: spec, plan y tasks → `Implementado`.

**Commit:** `chore(budgets): verify feature (budgets T09)` (solo si hubo cambios)
