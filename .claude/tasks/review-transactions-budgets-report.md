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
| T06 | `291f23d` | `finanzas-personales.postman_collection.json` (`2 - Movimientos`: 2 requests ajustados y 6 nuevos; `3 - Presupuestos`: 2 requests con 4 aserciones nuevas) | Postman: `2 - Listar con filtros` (forma de página, tipo, categoría, incluye el creado), `6 - Listar recurrentes` (sin tolerancia a página), felices 30 (página por monto) y 31 (`status=A`), errores 30 a 33 (400 con `detail` exacto), presupuestos 5 (`EXCEEDED`, 2000) y 6 (Gimnasio `NEAR`, 0) | Igual que en `budgets` y `reports`, el JSON se editó con script y no se exportó desde el workspace. Validación: colección completa con `npx newman` sobre una base `dev` recién iniciada (191 requests, 394 aserciones, 0 fallos) y luego `0 - Login`, `2` y `3` (70 requests, 136 aserciones, 0 fallos). Se reemplazó también el id fijo `2` de la cuenta en `2 - Listar con filtros` por `seedUserAccountId`. 1071 pruebas en verde. |
| T07 | `f514aa0` | `TransactionRestControllerTest` (+1), este informe, estados de spec, plan y tareas, `AGENTS.md` | `TransactionRestControllerTest.listWithoutReadPermissionReturns403` (CA-15) | El plan §8 daba por existente el 403 del listado sin `FINANCE_READ`, pero solo había 401; se agregó. Mensaje de commit `docs(review-transactions-budgets): close feature` en vez de `chore(...)`, porque además de verificar agrega una prueba y cierra los documentos. |
| T08 | `f44cf26` | `TransactionRestController`, `RecurringTransactionRestController`, `OpenApiDocsIntegrationTest` | +78 casos: 11 operaciones × 7 verificaciones parametrizadas de `rest-docs` y `transactionListShowsPaginationParameters` (CA-38) | Los totales de `OpenApiDocsIntegrationTest` pasaron de 33/27/8 a 44/38/10 (operaciones, protegidas y etiquetas); `describesTheEightControllerGroups` se renombró a `describesTheTenControllerGroups` y se actualizó el comentario de la clase. Verificado con la app en `dev`: el descriptor trae las 11 operaciones con su etiqueta, `bearerAuth` y los códigos exactos, y el listado muestra `page`, `size` y `sort` como parámetros de consulta. 1474 pruebas en verde. |
| T09 | `1cf2d20` | `BudgetRestController`, `OpenApiDocsIntegrationTest`, plan (una frase) | +63 casos: 9 operaciones × 7 verificaciones parametrizadas de `rest-docs` | Totales de `OpenApiDocsIntegrationTest` de 44/38/10 a 53/47/11; `describesTheTenControllerGroups` pasó a `describesTheElevenControllerGroups`. El `409` de confirmar la sugerencia salta si una categoría está repetida en la lista o ya tiene presupuesto en ese mes y año (no si el mes ya tiene presupuestos en general, como decía el plan §2); se corrigió esa frase del plan. El `201` de la fila 20 declara una lista (`@ArraySchema`). Verificado con la app en `dev`: 9 operaciones con su etiqueta, `bearerAuth` y códigos exactos; `BudgetExecutionResponse` trae `alertLevel` y `exceededAmount`. 1537 pruebas en verde. |
| T10 | `00846ec` | `ReportRestController`, `OpenApiDocsIntegrationTest` | +28 casos: 4 operaciones × 7 verificaciones parametrizadas de `rest-docs` | Totales finales de `OpenApiDocsIntegrationTest`: 57 operaciones, 51 protegidas, 6 públicas y 12 etiquetas (coinciden con CA-32 y CA-37); `describesTheElevenControllerGroups` pasó a `describesTheTwelveControllerGroups` y el comentario de la clase dice ahora que las 34 operaciones restantes son de C. `monthly-summary` documenta solo `200`, `401` y `403` porque no recibe parámetros. 1565 pruebas en verde. |
| T11 | (commit de cierre) | `README.md` (sección de Swagger, **sin commit**), `AGENTS.md`, informe, estados de spec, plan y tareas | — | Verificación final de HU-05. Mensaje de commit `docs(review-transactions-budgets): close swagger documentation`. El README no entra en el commit: lo sube la persona. |

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | OK: 1565 pruebas, 0 fallos, 0 omitidas (con `rest-docs` unida a la rama). |
| Cobertura de las clases tocadas (JaCoCo) | `BudgetServiceImpl`: 100 % de líneas (109/109) y de ramas (26/26). `TransactionServiceImpl`: 100 % de líneas (81/81) y 98 % de ramas (41/42). `RecurringTransactionServiceImpl`: 98 % de líneas (59/60) y 96 % de ramas (22/23). `SpringDataWebConfig`, `RecurringTransactionRestController`, `BudgetRestController` y `ReportRestController`: 100 % de líneas. `TransactionRestController`: 93 % (14/15). Todo el código nuevo tiene 100 % de líneas y ramas; lo que falta es anterior (ver §5). Las anotaciones de Swagger no agregan líneas ejecutables. |
| Pruebas totales / nuevas | 1565 / 207 nuevas de esta feature (38 de T01 a T07, 78 de T08, 63 de T09 y 28 de T10). Sobre las 1034 de antes de T01, las otras 324 llegaron con los merges de `develop` (`review-accounts`, +70) y de `rest-docs` (+254). |
| Colección de Postman | Colección completa con `npx newman` sobre una base `dev` recién iniciada, después de T10 y sin cambios de producción posteriores: 246 requests, 509 aserciones, 0 fallos. |
| Swagger | OK con la app levantada: `/swagger-ui.html` redirige a la interfaz (200) y `/v3/api-docs` responde 200 sin token. El descriptor tiene 91 operaciones, 51 con `bearerAuth` y 12 etiquetas. Las 24 de esta feature traen etiqueta, resumen, seguridad y los códigos exactos; las 34 sin resumen son las de deudas y planes de ahorro (`review-debts-savings`). `GET /rest/transactions?type=G&size=2` y `GET /rest/budgets/execution` responden 200 con token y el primero 401 sin token. |
| MVC sin regresiones | OK, con la app levantada: `GET /mvc/auth/login` responde 200; el login del admin con CSRF redirige a `/mvc`; `/mvc`, `/mvc/admin/users`, `/mvc/admin/roles` y `/mvc/admin/permissions` responden 200; un login inválido vuelve a `/mvc/auth/login?error=true`. No se tocaron `controller/mvc`, `templates/` ni `WebSecurityConfig`. |

## 4. Trazabilidad final

| HU / RN | Endpoint(s) | Prueba(s) | Request(s) de Postman |
|---------|-------------|-----------|-----------------------|
| HU-01 (movimientos por páginas) | E1 `GET /rest/transactions` | `TransactionFindAllFiltersTest` (17), `TransactionServiceImplTest.findAll*`, `TransactionRestControllerTest.list*` | `2 - Movimientos`: 2, felices 30, errores 17, 30, 31, 32 |
| HU-02 (recurrentes por estado) | E2 `GET /rest/recurring-transactions` | `RecurringTransactionStatusFilterTest` (5), `RecurringTransactionServiceImplTest.findAll*`, `RecurringTransactionRestControllerTest.list*` | `2 - Movimientos`: 6, felices 31, errores 33 |
| HU-03 (alerta y exceso) | E3, E4, E5 | `BudgetServiceImplTest.alertLevel*`, `exceededAmountHasTwoDecimals`, `getExecutionsUsesGroupedQuery`; `BudgetRestControllerTest.execution*`; `ReportRestControllerTest.summaryReturns200`; `ReportMapperTest.mapsMonthlySummary` | `3 - Presupuestos`: 5, 6 |
| HU-04 ("hoy" en Bogotá) | E6 | `TransactionServiceImplTest.createAcceptsBusinessTodayWhenServerZoneIsBehind`, `createRejectsBusinessTomorrowWhenServerZoneIsAhead`; CA-29: `createWithFutureDate`, `updateWithFutureDate`, `createFromRecurringWithFutureDate` | `2 - Movimientos`: 13, 19 |
| RN-01 (solo datos propios) | E1, E2 | `TransactionFindAllFiltersTest.foreign*`, `otherUserSeesOnlyOwn`; `RecurringTransactionStatusFilterTest.excludesForeign` | 2, felices 31 |
| RN-02 (solo movimientos paginados) | E1, E2 | `TransactionRestControllerTest.listFiltersByAuthenticatedUser` (página); `RecurringTransactionRestControllerTest.listReturnsOwnRecurrings` (lista) | 2, 6 |
| RN-03 (filtros combinados con "y") | E1 | `TransactionFindAllFiltersTest.allFiltersCombined`, `byIncomeType`, `byExpenseType`, `byCategory` | 2 |
| RN-04 (orden solo por `date` o `amount`) | E1 | `TransactionServiceImplTest.findAllRejectsUnsupportedSort`; `TransactionFindAllFiltersTest.sortByAmount*` | felices 30, errores 30 |
| RN-05 (forma de la página) | E1 | `TransactionRestControllerTest.listFiltersByAuthenticatedUser` (`$.content`, `$.page.*`) | 2, felices 30 |
| RN-06 (filtro por estado) | E2 | `RecurringTransactionStatusFilterTest`, `RecurringTransactionServiceImplTest.findAllFiltersByStatus` | felices 31 |
| RN-07 (nivel de alerta) | E3–E5 | `BudgetServiceImplTest.alertLevel*` | 5, 6 |
| RN-08 (exceso) | E3–E5 | `BudgetServiceImplTest.alertLevelExceededAboveCap`, `exceededAmountHasTwoDecimals` | 5, 6 |
| RN-09 (no se guarda) | E3–E5 | Cumplida por diseño: no hay columnas nuevas, y `getExecutionWithExpenses` verifica que no se llama a `save` | — |
| RN-10 ("hoy" en Bogotá) | E6 | `TransactionServiceImplTest.create*WhenServerZoneIs*` | 13, 19 |
| RN-11 (20 / 100) | E1 | `TransactionRestControllerTest.listUsesDefaultPageable`, `listCapsPageSizeAt100`, `listUsesDefaultSizeWhenBelowOne`, `listUsesFirstPageWhenNegative` | 2 |
| RN-12 (`from` > `to` → 400) | E1 | `TransactionServiceImplTest.findAllRejectsInvertedRange`; `TransactionFindAllFiltersTest.fromAfterTo` | errores 32 |
| RN-13 (`type`/`status` inválidos → 400) | E1, E2 | `TransactionServiceImplTest.findAllRejectsInvalidType`; `RecurringTransactionServiceImplTest.findAllRejectsInvalidStatus`; controladores `*Malformed*` | errores 31, 33 |

| HU-05 (documentación Swagger) | Las 24 operaciones de `/rest/transactions`, `/rest/recurring-transactions`, `/rest/budgets` y `/rest/reports` | `OpenApiDocsIntegrationTest`: filas de `expected()` y las verificaciones parametrizadas de `rest-docs`; `describesTheTwelveControllerGroups`; `transactionListShowsPaginationParameters` | Colección completa (CA-39) |

Los criterios de HU-05 (CA-32 a CA-39) los cubre `OpenApiDocsIntegrationTest`, cuyos nombres citan los criterios equivalentes de `rest-docs`:

| Criterio | Prueba |
|---|---|
| CA-32 | `documentedOperationsAreAllThoseOfTheAnnotatedControllers` (57 operaciones, 51 protegidas, 6 públicas) |
| CA-33 | `everyOperationHasASummary` |
| CA-34 | `securityRequirementMatchesAccess` |
| CA-35 | `everyOperationDocumentsExactlyItsCodes` |
| CA-36 | `errorResponsesUseProblemDetail` |
| CA-37 | `describesTheTwelveControllerGroups` y `everyOperationHasADescribedTag` |
| CA-38 | `transactionListShowsPaginationParameters` |
| CA-39 | `clean verify` y newman, sin cambios |

Los 31 criterios de HU-01 a HU-04 se citan en algún `@DisplayName`, con tres excepciones:

- **CA-26 y CA-29** dicen que "los casos de error no cambian". Siguen cubiertos por las pruebas existentes de 404/403 de la ejecución de presupuestos y de fecha futura (CA-49 de `transactions`).
- **CA-31** se verifica en `ReportRestControllerTest.summaryReturns200` y `ReportMapperTest.mapsMonthlySummary`, cuyos nombres citan los CA de `reports`.

## 5. Hallazgos y pendientes

- **Contrato de `GET /rest/transactions`:** pasa de arreglo a `{content, page}`. El frontend en React debe leer `content`.
- **Código anterior sin cubrir** (fuera del alcance, no se tocó):
  - el `default` de frecuencia inválida en `RecurringTransactionServiceImpl`, que la API no puede alcanzar porque el request ya valida la frecuencia;
  - la rama de `receiptImage` en blanco en `TransactionServiceImpl`;
  - el camino feliz de `GET /rest/transactions/{id}` en `TransactionRestControllerTest`.
- **Postman:** igual que en `budgets` y `reports`, el JSON se editó con script y no se exportó desde el workspace. La corrida fue con newman, no con la interfaz del Collection Runner.
- **Swagger:** resuelto en T08 a T10. Quedan sin documentar las 34 operaciones de deudas y planes de ahorro, que son de `review-debts-savings` (Juan José).
- **Conflicto esperado en `OpenApiDocsIntegrationTest`:** Juan José agregará sus filas entre los mismos marcadores `<expected-rows>` y cambiará los mismos totales (hoy 57, 51 y 12). Quien una su rama en segundo lugar conserva las filas de los dos y suma los totales.
- **`rest-docs` dentro de esta rama:** por el merge `7338856`, el PR incluirá los 3 commits de `feature/rest-docs` hasta que Jhostin los una a `develop`.
- **README sin commit:** la sección «Taller 4 — API REST con JWT» (con la parte de Swagger) quedó como cambio sin commitear. Jhostin tenía el README preparado: al subirlo hay que unir las dos versiones.
- **Rama renombrada:** `feature/review-transactions-budgets` pasó a `feature/rest-review-transactions-budgets`, como pide `conventions.md`. Se borraron de `origin` `feature/rest-transactions`, `feature/rest-budgets` y `feature/rest-reports`, que ya estaban en `develop`.
- **Otros `LocalDate.now()` sin zona:** `AccessAccountServiceImpl` (fecha de registro, que también usa el MVC) sigue con la zona del servidor. Está fuera de alcance (spec §8).
- **Entorno:** para probar el login del MVC con `curl` desde Git Bash, el cookie jar debe estar en una ruta de Windows, y a las variables leídas desde Python hay que quitarles el `\r`. Si no, el login falla aunque el MVC esté bien.

## 6. Cambios en la memoria

- `architecture.md`: la fila `config` incluye `SpringDataWebConfig` (T02).
- `conventions.md`: tamaño de página por defecto, máximo y ajuste de valores fuera de rango (aplicado en la clarificación, antes del plan).
- `prd.md`: fila del slug en el backlog (aplicado al escribir la spec).
- `docs/modelo_datos.md` §M4: la alerta de RF19 se calcula en el backend (aplicado en la clarificación).
- `AGENTS.md`: fila de `review-transactions-budgets` y enlace a este informe; se corrigieron las filas de `transactions`, `budgets` y `reports` (ya no dicen «pendiente de `rest-docs`» ni dependen del PR #23) y la de `rest-docs` (Daniel ya anotó los suyos).
- `conventions.md` y `architecture.md`: sin cambios en T08 a T11. La sección «Swagger» de `conventions.md` y la fila `config` de `architecture.md` (con `OpenApiConfig`) vienen de `rest-docs`.
