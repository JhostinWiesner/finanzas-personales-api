# Tasks: Revisión de movimientos y presupuestos

| Campo | Valor |
|-------|-------|
| Slug | `review-transactions-budgets` |
| Plan | [`plan/review-transactions-budgets.md`](../plan/review-transactions-budgets.md) |
| Responsable | B — Daniel |
| Rama | `feature/rest-review-transactions-budgets` |
| Estado | Implementado |
| Bloqueos externos | Ninguno para el código. T08 a T11 usan springdoc, `OpenApiConfig` y la tabla de `OpenApiDocsIntegrationTest` de la rama `feature/rest-docs`, que ya está unida a esta rama (merge `7338856`) hasta que Jhostin la una a `develop`. |

## Progreso

- [x] T01 — Consultas de repositorio (página de movimientos y recurrentes por estado)
- [x] T02 — Movimientos paginados: configuración, servicio y controlador
- [x] T03 — "Hoy" en America/Bogota para la fecha de los movimientos [P]
- [x] T04 — Recurrentes filtrados por estado
- [x] T05 — Nivel de alerta y exceso en la ejecución de presupuestos [P]
- [x] T06 — Postman: carpetas `2 - Movimientos` y `3 - Presupuestos`
- [x] T07 — Verificación final (primera entrega, T01 a T06)
- [x] T08 — Documentar con Swagger los movimientos y los recurrentes (11 operaciones)
- [x] T09 — Documentar con Swagger los presupuestos (9 operaciones)
- [x] T10 — Documentar con Swagger los reportes (4 operaciones)
- [x] T11 — Verificación final de la documentación (HU-05)

**Orden.** T01 va primero. T02 y T04 requieren T01. T03 y T05 no dependen de ninguna otra tarea; para evitar conflictos en `TransactionServiceImpl`, T03 conviene hacerla después de T02. T06 requiere T02, T04 y T05.

**Por qué servicio y controlador van juntos en T02 y T04.** Cambia la firma de `findAll` en la interfaz del servicio y el controlador la llama, así que por separado no compilarían. Son capas de la misma entidad.

**Reapertura (HU-05, ronda 3).** T01 a T07 se hicieron antes de que se sumara la documentación con Swagger; T08 a T11 la agregan. T08, T09 y T10 se hacen en ese orden, porque las tres editan la misma tabla de `OpenApiDocsIntegrationTest` y cada una ajusta los totales que esa clase comprueba. T11 va al final.

**Qué no se toca.** `data.sql` no cambia (plan §9). Tampoco las entidades, `WebSecurityConfig`, `controller/mvc` ni `templates/`.

**Estilo.** T01 a T07 no llevan anotaciones de Swagger; T08 a T10 las agregan con la convención de `conventions.md` (sección «Swagger»), que ya existe. Pruebas con `@DisplayName` en español que citan CA/RN. Sin comentarios ni Javadoc en las clases.

---

## T01 — Consultas de repositorio (página de movimientos y recurrentes por estado)

**Cubre:** plan §5; RN-01, RN-02, RN-06; CA-16, CA-19
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/ITransactionRepository.java`
- `[modificar]` `src/main/java/com/icesi/repository/IRecurringTransactionRepository.java`
- `[nuevo]` `src/test/java/com/icesi/repository/RecurringTransactionStatusFilterTest.java`

**Cambios**

- `ITransactionRepository`: sobrescribir `Page<Transaction> findAll(Specification<Transaction> spec, Pageable pageable)` con `@EntityGraph(attributePaths = {"financialAccount", "category"})`. La versión con `Sort` se queda hasta T02, porque el servicio todavía la usa.
- `IRecurringTransactionRepository`: agregar `findByFinancialAccount_AccessAccount_IdAndStatusOrderByNextDateAsc(Long accessAccountId, Character status)` con el mismo `@EntityGraph` de la consulta actual.
- `RecurringTransactionStatusFilterTest` (H2, `@DataJpaTest`). Escenario: dos usuarios con recurrentes en `A`, `S` y `B`. Casos:
  - filtrar por cada estado devuelve solo los propios de ese estado, ordenados por `nextDate`;
  - un estado sin recurrentes devuelve una lista vacía;
  - los recurrentes del otro usuario nunca aparecen.

**Validación**

- `./mvnw clean test` en verde.
- `RecurringTransactionStatusFilterTest` pasa completo.

**Commit:** `feat(transactions): add paged and status-filtered repository queries (review-transactions-budgets T01)`

---

## T02 — Movimientos paginados: configuración, servicio y controlador

**Cubre:** E1; plan §6 (`TransactionServiceImpl.findAll`), §7 y §11; RN-01 a RN-05, RN-11 a RN-13; CA-01 a CA-15, CA-30
**Depende de:** T01

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/config/SpringDataWebConfig.java`
- `[modificar]` `src/main/java/com/icesi/service/ITransactionService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/TransactionServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/repository/ITransactionRepository.java`
- `[modificar]` `src/main/java/com/icesi/controller/rest/TransactionRestController.java`
- `[modificar]` `src/test/java/com/icesi/mocks/TransactionServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/repository/TransactionFindAllFiltersTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/TransactionRestControllerTest.java`
- `[modificar]` `.claude/memory/architecture.md`

**Cambios**

- `SpringDataWebConfig`:
  - `@Configuration` con `@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)`;
  - un `@Bean PageableHandlerMethodArgumentResolverCustomizer` con `setMaxPageSize(100)` y `setFallbackPageable(PageRequest.of(0, 20))`.
- `ITransactionService.findAll(Long accessAccountId, Long financialAccountId, Long categoryId, Character type, LocalDate from, LocalDate to, Pageable pageable)` devuelve `Page<Transaction>`.
- `TransactionServiceImpl.findAll`, en este orden:
  1. Valida `type` (`I`/`G`), luego `from` ≤ `to`, luego que el orden sea solo por `date` o `amount`. Cada falla lanza `ValidationException` con los mensajes del plan §6.
  2. Agrega a la `Specification` los predicados de `category.type` y `category.id`.
  3. Suma al orden un desempate por `id` descendente y consulta `findAll(spec, PageRequest.of(page, size, sort))`.
- `ITransactionRepository`: eliminar la sobrescritura con `Sort`, que queda sin uso.
- `TransactionRestController.findAll`:
  - recibe `categoryId` y `type` como `@RequestParam` opcionales, y `@PageableDefault(size = 20, sort = "date", direction = Sort.Direction.DESC) Pageable pageable`;
  - devuelve `Page<TransactionResponse>` con `page.map(mapper::entityToDto)`.
- `architecture.md`: en la fila `config` de la tabla de paquetes, agregar `SpringDataWebConfig` (paginación con `VIA_DTO`, máximo 100).
- Pruebas (casos del plan §8):
  - **`TransactionServiceImplTest`:** `PageRequest` con desempate, `sort` no permitido, `type` inválido, `from` > `to`, `from` = `to`. Los dos `findAll` existentes se adaptan a la nueva firma.
  - **`TransactionFindAllFiltersTest`:**
    - páginas sin repetir y totales;
    - filtros de tipo, de categoría y combinados;
    - orden por monto;
    - categoría ajena y página posterior a la última;
    - `fromAfterTo` pasa a esperar `ValidationException`.
  - **`TransactionRestControllerTest`:**
    - forma de página en el JSON;
    - `Pageable` por defecto (0, 20, `date` DESC);
    - `size=500` → 100, `size=0` → 20, `page=-1` → 0;
    - `type=XY` → 400;
    - `ValidationException` → 400 con `detail`.

    El caso existente que espera `$[0]` pasa a `$.content[0]`.

**Validación**

- `./mvnw clean test` en verde.
- `TransactionRestControllerTest` prueba que el máximo de 100 se aplica con `size=500`, es decir, que Spring Data usa el customizer (riesgo del plan §11).
- `GET /rest/transactions` con la app en `dev` responde `{ "content": [...], "page": {...} }`.

**Commit:** `feat(transactions): paginate and filter transaction list (review-transactions-budgets T02)`

---

## T03 — "Hoy" en America/Bogota para la fecha de los movimientos [P]

**Cubre:** E6; plan §6 (`validateDate`) y §11; RN-10; CA-27, CA-28, CA-29
**Depende de:** — (hacerla después de T02 para no chocar en `TransactionServiceImpl`)

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/impl/TransactionServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/TransactionServiceImplTest.java`

**Cambios**

- `validateDate`: `LocalDate.now()` pasa a `LocalDate.now(PeriodPolicy.BUSINESS_ZONE)`. El mensaje no cambia.
- `TransactionServiceImplTest`:
  - `create` con la fecha de hoy en Bogotá y la zona por defecto de la JVM en `Etc/GMT+12` se guarda;
  - `create` con mañana en Bogotá y la zona en `Pacific/Kiritimati` lanza `ValidationException`;
  - la zona original se restaura en `@AfterEach`.

  Las pruebas existentes de fecha futura siguen pasando (CA-29).

**Validación**

- `./mvnw clean test` en verde.
- Las dos pruebas nuevas pasan; ninguna prueba deja cambiada la zona por defecto de la JVM.

**Commit:** `fix(transactions): validate transaction date against business zone (review-transactions-budgets T03)`

---

## T04 — Recurrentes filtrados por estado

**Cubre:** E2; plan §6 (`RecurringTransactionServiceImpl.findAll`); RN-06, RN-13; CA-16, CA-17, CA-18
**Depende de:** T01

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/IRecurringTransactionService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/RecurringTransactionServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/controller/rest/RecurringTransactionRestController.java`
- `[modificar]` `src/test/java/com/icesi/mocks/RecurringTransactionServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/RecurringTransactionRestControllerTest.java`

**Cambios**

- `IRecurringTransactionService.findAll(Long accessAccountId, Character status)`.
- `RecurringTransactionServiceImpl.findAll`:
  - con `status == null`, usa la consulta actual;
  - con un estado distinto de `A`/`S`/`B`, lanza `ValidationException("El estado debe ser A, S o B.")`;
  - con un estado válido, usa la consulta de T01.
- `RecurringTransactionRestController.findAll`: `@RequestParam(required = false) Character status`.
- Pruebas:
  - **Servicio:** con `A` usa la consulta nueva; sin estado, la actual; con `X`, `ValidationException`. El caso existente se adapta a la nueva firma.
  - **Controlador:** `?status=A` pasa el estado y responde 200; `?status=AB` responde 400.

**Validación**

- `./mvnw clean test` en verde.

**Commit:** `feat(transactions): filter recurring transactions by status (review-transactions-budgets T04)`

---

## T05 — Nivel de alerta y exceso en la ejecución de presupuestos [P]

**Cubre:** E3, E4, E5; plan §3, §4 y §6 (`buildExecution`); RN-07, RN-08, RN-09; CA-20 a CA-26, CA-31
**Depende de:** —

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/result/BudgetAlertLevel.java`
- `[modificar]` `src/main/java/com/icesi/service/result/BudgetExecution.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/BudgetServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/dto/response/BudgetExecutionResponse.java`
- `[modificar]` `src/main/java/com/icesi/controller/rest/BudgetRestController.java`
- `[modificar]` `src/test/java/com/icesi/mocks/BudgetServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/BudgetRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/mapper/ReportMapperTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/ReportRestControllerTest.java`
- `[modificar]` `src/test/java/com/icesi/mocks/ReportServiceImplTest.java`

**Cambios**

- `BudgetAlertLevel`: enum `OK`, `NEAR`, `EXCEEDED`.
- `BudgetExecution`: agrega `BudgetAlertLevel alertLevel` y `BigDecimal exceededAmount` al final.
- `BudgetServiceImpl.buildExecution`, con la constante `NEAR_THRESHOLD_PERCENT = 80`:
  - **exceso:** `consumed − cap` con escala 2 si el consumido supera el tope; si no, `0.00`;
  - **nivel:** `EXCEEDED` si `consumed > cap`; `NEAR` si `consumed × 100 ≥ cap × 80`; si no, `OK`.

  Todo con `BigDecimal` y sin redondear antes de comparar.
- `BudgetExecutionResponse`: agrega `String alertLevel` y `BigDecimal exceededAmount` al final.
- `BudgetRestController.toResponse`: pasa `execution.alertLevel().name()` y `execution.exceededAmount()`.
- `ReportMapper` no cambia: MapStruct mapea los dos campos por nombre (enum → `String`). Se verifica en `ReportMapperTest`.
- Pruebas:
  - **`BudgetServiceImplTest`:** consumido 0 → `OK`; 79996 de 100000 → `OK`; 80000 → `NEAR`; 100000 → `NEAR` con exceso 0; 10000 de 8000 → `EXCEEDED` con exceso 2000.00; `getExecutions` con niveles distintos.
  - **`BudgetRestControllerTest`:** `$.alertLevel` y `$.exceededAmount` en E3 y E4.
  - **`ReportMapperTest` y `ReportRestControllerTest`:** `budgets[0].alertLevel` y `budgets[0].exceededAmount` llegan a la respuesta.
  - **Las cinco clases de prueba:** se actualizan los constructores de `BudgetExecution`.

**Validación**

- `./mvnw clean test` en verde.
- La clase generada `ReportMapperImpl` (en `target/generated-sources`) mapea `alertLevel` y `exceededAmount`.

**Commit:** `feat(budgets): add alert level and exceeded amount to budget execution (review-transactions-budgets T05)`

---

## T06 — Postman: carpetas `2 - Movimientos` y `3 - Presupuestos`

**Cubre:** plan §10; CA-01, CA-05, CA-06, CA-09 a CA-12, CA-16, CA-18, CA-20 a CA-22
**Depende de:** T02, T04, T05

**Archivos**

- `[modificar]` `src/test/postman/finanzas-personales.postman_collection.json`

**Cambios**

- Requests existentes:
  - `2 - Movimientos / 2 - Listar con filtros`: agregar `&type=G&categoryId={{seedExpenseCategoryId}}` y exigir la forma de página (`content` es arreglo y `page.size` es 20), con todos los elementos `G` y de esa categoría.
  - `2 - Movimientos / 6 - Listar recurrentes`: quitar la tolerancia `lista.content`.
  - `3 - Presupuestos / 5 - Ejecución del presupuesto (sobrepasado)`: agregar `alertLevel` `EXCEEDED` y `exceededAmount` `2000`.
  - `3 - Presupuestos / 6 - Ejecución de octubre 2026`: agregar, para Gimnasio, `alertLevel` `NEAR` y `exceededAmount` `0`.
- Requests nuevos (plan §10):
  - en `Casos felices`, después del 10: **30** (página por monto) y **31** (recurrentes `status=A`);
  - en `Casos de error`, después del 29: **30** (`sort` no permitido), **31** (`type=X`), **32** (rango invertido) y **33** (`status=X`).

  Todos usan `{{tokenUser}}` y llevan `pm.test` del código HTTP y del cuerpo.
- Mismo procedimiento que en `budgets` y `reports`.

**Validación**

- La colección completa pasa en newman (o en el Runner) contra la app en `dev` recién iniciada, sin fallos.
- `./mvnw clean test` en verde.

**Commit:** `test(postman): cover paginated transactions, recurring status filter and budget alerts (review-transactions-budgets T06)`

---

## T07 — Verificación final

**Cubre:** todo el feature

**Validación**

- [x] `./mvnw clean verify` en verde.
- [x] Colección de Postman completa ejecutada en el Collection Runner (o newman) sobre una base recién iniciada, sin fallos.
- [x] (No aplica: `rest-docs` aún no está en `develop`) Swagger.
- [x] El login y las pantallas del MVC siguen funcionando.
- [x] Toda HU, RN y CA de la spec está cubierta (tabla de trazabilidad del plan §1 y las tareas T01 a T06).
- [x] Informe `.claude/tasks/review-transactions-budgets-report.md` escrito.
- [x] Estados actualizados: spec, plan y tasks → `Implementado`; fila de `AGENTS.md` al día.

**Commit:** `chore(review-transactions-budgets): verify feature (review-transactions-budgets T07)` (solo si hubo cambios)

---

## T08 — Documentar con Swagger los movimientos y los recurrentes (11 operaciones)

**Cubre:** HU-05; plan §2 «Documentación Swagger (HU-05)», filas 1 a 11; RN-14, RN-15, RN-16; CA-32 a CA-38 (movimientos y recurrentes)
**Depende de:** T02 y T04 (los endpoints ya quedaron con su contrato final) y de `rest-docs` (ya unida a la rama)

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/TransactionRestController.java`
- `[modificar]` `src/main/java/com/icesi/controller/rest/RecurringTransactionRestController.java`
- `[modificar]` `src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java`

**Cambios**

- Ambos controladores: `@Tag` («Movimientos» y «Movimientos recurrentes», con la descripción del plan) y `@SecurityRequirement(name = "bearerAuth")` a nivel de clase.
- Cada método: `@Operation(summary = ...)` con el resumen del plan y un `@ApiResponses` con el conjunto exacto de códigos de las filas 1 a 11. Los `201` de las filas 3, 8 y 11 declaran `content = @Content(schema = @Schema(implementation = ...Response.class))`; el `204` de las filas 5 y 10 no lleva cuerpo; los errores no declaran `content`.
- `GET /rest/transactions`: el parámetro `Pageable` lleva `@ParameterObject` junto a `@PageableDefault`.
- `OpenApiDocsIntegrationTest`:
  - agregar las 11 filas de `expected()` entre los marcadores `<expected-rows>`;
  - agregar «Movimientos» y «Movimientos recurrentes» a `EXPECTED_TAGS` (10 etiquetas);
  - ajustar los totales de `documentedOperationsAreAllThoseOfTheAnnotatedControllers` a 44 operaciones, 38 protegidas y 6 públicas, y el número que aparece en su `@DisplayName`;
  - caso nuevo (CA-38): los parámetros de `GET /rest/transactions` incluyen `page`, `size` y `sort`, y ninguno se llama `pageable`.

**Validación**

- `./mvnw clean test` en verde.
- Las 11 filas nuevas pasan las pruebas parametrizadas de resumen, códigos, seguridad y `ProblemDetail`.
- El caso nuevo de CA-38 pasa.
- Con la aplicación en `dev`, `GET /v3/api-docs` contiene las 11 operaciones con su etiqueta.

**Commit:** `feat(transactions): document transaction and recurring endpoints with swagger (review-transactions-budgets T08)`

---

## T09 — Documentar con Swagger los presupuestos (9 operaciones)

**Cubre:** HU-05; plan §2 «Documentación Swagger (HU-05)», filas 12 a 20; RN-14, RN-15, RN-16; CA-32 a CA-37 (presupuestos)
**Depende de:** T08 (misma tabla de pruebas) y T05 (la ejecución ya trae el nivel de alerta y el exceso)

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/BudgetRestController.java`
- `[modificar]` `src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java`

**Cambios**

- `@Tag` «Presupuestos» (descripción del plan) y `@SecurityRequirement(name = "bearerAuth")` a nivel de clase.
- Cada método: `@Operation(summary = ...)` y `@ApiResponses` con el conjunto exacto de códigos de las filas 12 a 20. El `201` de la fila 14 declara `@Content(schema = @Schema(implementation = BudgetResponse.class))`; el de la fila 20 devuelve una lista, así que declara `@Content(array = @ArraySchema(schema = @Schema(implementation = BudgetResponse.class)))`. El `204` de la fila 16 no lleva cuerpo.
- `OpenApiDocsIntegrationTest`:
  - agregar las 9 filas de `expected()`;
  - agregar «Presupuestos» a `EXPECTED_TAGS` (11 etiquetas);
  - ajustar los totales a 53 operaciones, 47 protegidas y 6 públicas, y el `@DisplayName`.

**Validación**

- `./mvnw clean test` en verde.
- Las 9 filas nuevas pasan las pruebas parametrizadas.
- Con la aplicación en `dev`, el descriptor muestra `alertLevel` y `exceededAmount` en el esquema de la ejecución.

**Commit:** `feat(budgets): document budget endpoints with swagger (review-transactions-budgets T09)`

---

## T10 — Documentar con Swagger los reportes (4 operaciones)

**Cubre:** HU-05; plan §2 «Documentación Swagger (HU-05)», filas 21 a 24; RN-14, RN-15, RN-16; CA-32 a CA-37 (reportes)
**Depende de:** T09 (misma tabla de pruebas)

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/ReportRestController.java`
- `[modificar]` `src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java`

**Cambios**

- `@Tag` «Reportes» (descripción del plan) y `@SecurityRequirement(name = "bearerAuth")` a nivel de clase.
- Cada método: `@Operation(summary = ...)` y `@ApiResponses` con el conjunto exacto de códigos de las filas 21 a 24. `GET /rest/reports/monthly-summary` solo documenta `200`, `401` y `403`, porque no recibe parámetros; los otros tres agregan `400`.
- `OpenApiDocsIntegrationTest`:
  - agregar las 4 filas de `expected()`;
  - agregar «Reportes» a `EXPECTED_TAGS` (12 etiquetas);
  - ajustar los totales a **57 operaciones, 51 protegidas y 6 públicas**, y el `@DisplayName`.

**Validación**

- `./mvnw clean test` en verde.
- Las 4 filas nuevas pasan las pruebas parametrizadas.
- Los totales finales de la clase (57, 51, 6 y 12 etiquetas) coinciden con la spec (CA-32 y CA-37).

**Commit:** `feat(reports): document report endpoints with swagger (review-transactions-budgets T10)`

---

## T11 — Verificación final de la documentación (HU-05)

**Cubre:** HU-05 completa; CA-32 a CA-39; RN-14 a RN-16
**Depende de:** T08, T09 y T10

**Validación**

- [x] `./mvnw clean verify` en verde, con los totales finales de `OpenApiDocsIntegrationTest` (57, 51, 6 y 12 etiquetas).
- [x] Colección de Postman completa ejecutada con newman sobre una base recién iniciada, sin cambios y sin fallos (CA-39, RN-16).
- [x] Arranque real: `./mvnw spring-boot:run`, abrir `/finanzas-personales/swagger-ui.html`, autorizarse con un token de `POST /rest/public/auth/login` y probar `GET /rest/transactions?type=G&size=2` y `GET /rest/budgets/execution`. En el listado de movimientos se ven `page`, `size` y `sort`.
- [x] El login y las pantallas del MVC siguen funcionando.
- [x] README: agregar la línea de Swagger (`/finanzas-personales/swagger-ui.html`) a la sección «Taller 4». Queda **sin commit**: el README lo sube la persona.
- [x] `AGENTS.md`: corregir las filas de `transactions`, `budgets` y `reports` (ya no están «pendientes de `rest-docs`» ni dependen del PR #23) y dejar al día la de `review-transactions-budgets`.
- [x] Informe `.claude/tasks/review-transactions-budgets-report.md`: bitácora de T08 a T11, resultado, trazabilidad de HU-05 y hallazgos.
- [x] Estados actualizados: spec, plan y tasks → `Implementado`.

**Commit:** `docs(review-transactions-budgets): close swagger documentation (review-transactions-budgets T11)`
