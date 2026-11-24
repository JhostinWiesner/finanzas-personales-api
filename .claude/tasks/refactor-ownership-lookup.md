# Tasks: Búsqueda de «propio / visible» e «id positivo» en un solo lugar

| Campo | Valor |
|-------|-------|
| Slug | `refactor-ownership-lookup` |
| Plan | [`plan/refactor-ownership-lookup.md`](../plan/refactor-ownership-lookup.md) |
| Responsable | A — Jhostin (toca código de B y C) |
| Rama | `feature/refactor-ownership-lookup` (desde `develop`) |
| Estado | Pendiente |
| Bloqueos externos | Ninguno (`review-transactions-budgets` y `review-debts-savings` ya están en `develop`) |

Refactor sin cambio de contrato: ninguna ruta, DTO, permiso ni código HTTP cambia. **Único cambio observable:** el texto del 400 por id no positivo en planes, participantes y aportes (M6) pasa a `El identificador debe ser un número positivo.` (T05). Ninguna prueba existente se borra, se deshabilita ni cambia una aserción; solo puede cambiar su preparación. Cada tarea deja el build en verde por sí sola. Por preferencia de la persona (memoria `feedback_no-commits`), el agente no hace `git commit` ni `git push` salvo que se lo pida expresamente; al terminar una tarea la marca `[x]` y deja sugerido el mensaje de commit. No se toca el MVC, `data.sql`, la colección de Postman ni la seguridad.

## Progreso

- [x] T01 — Rama y línea base (`clean verify` y Newman antes de cambiar nada)
- [x] T02 — `IdPolicy` y su prueba [P]
- [x] T03 — `OwnershipLookup` y su prueba [P]
- [x] T04 — Deudas y abonos (M5) usan `IdPolicy` [P]
- [ ] T05 — Planes, participantes y aportes (M6) usan `IdPolicy` (texto unificado) [P]
- [ ] T06 — Cuentas y categorías (M2) usan `OwnershipLookup` [P]
- [ ] T07 — Movimientos y recurrentes (M3) usan `OwnershipLookup` [P]
- [ ] T08 — Presupuestos (M4) usan `OwnershipLookup` [P]
- [ ] T09 — Documentación: `architecture.md` y `conventions.md`
- [ ] T10 — Verificación final

Orden: T01 primero. T02 y T03 son independientes entre sí `[P]`. T04 y T05 necesitan T02; T06, T07 y T08 necesitan T03; las cinco tocan archivos distintos, así que son independientes entre sí `[P]` (T07 y T08 comparten el patrón pero no archivos). T09 después de T02 y T03 (describe lo que ya existe). T10 al final.

---

## T01 — Rama y línea base (`clean verify` y Newman antes de cambiar nada)

**Cubre:** §8 y §10 del plan («Antes de empezar a cambiar»); CA-13, CA-14
**Depende de:** —

**Archivos**

- `[nuevo]` `.claude/tasks/refactor-ownership-lookup-report.md` (análisis de reutilización y línea base)

**Cambios**

- Crear la rama `feature/refactor-ownership-lookup` desde `develop` (`git switch -c ...`); los documentos sin commitear (spec, plan, tareas, `AGENTS.md`) viajan con ella.
- Con `develop` sin tocar, ejecutar `./mvnw clean verify` y anotar el número de pruebas y que pasan todas (conteo con los XML de Surefire).
- Con `./mvnw spring-boot:run` (perfil `dev`, base recién iniciada), ejecutar `npx newman@6 run src/test/postman/finanzas-personales.postman_collection.json` y anotar requests, scripts, aserciones y fallos. Detener la aplicación al terminar.
- Escribir en el informe el análisis de reutilización (el inventario de §3 de la spec) y la línea base.

**Validación**

- El informe tiene la línea base de `clean verify` y de Newman (cifras y 0 fallos). Si la línea base ya falla, detenerse y reportarlo antes de seguir.

**Commit:** `docs(ownership-lookup): add spec, plan, tasks and baseline (refactor-ownership-lookup T01)`

---

## T02 — `IdPolicy` y su prueba [P]

**Cubre:** §6 del plan (`IdPolicy`); HU-03; CA-09, CA-10, CA-16; RN-03, RN-10
**Depende de:** T01

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/util/IdPolicy.java`
- `[nuevo]` `src/test/java/com/icesi/util/IdPolicyTest.java`

**Cambios**

- `IdPolicy`: clase `final` con constructor privado que lanza `UnsupportedOperationException("Utility class cannot be instantiated")` (como `PasswordPolicy`) y `public static void requirePositive(Long id)`, que lanza `ValidationException("El identificador debe ser un número positivo.")` si `id == null || id <= 0`.
- `IdPolicyTest`: nulo, 0 y -1 lanzan con ese mensaje (CA-09); 1 y `Long.MAX_VALUE` no lanzan (CA-10); la clase no se puede instanciar (por reflexión).

**Validación**

- `./mvnw clean test` en verde.
- Pasan todos los casos de `IdPolicyTest`; todavía ningún servicio la usa.

**Commit:** `feat(util): add IdPolicy for positive id validation (refactor-ownership-lookup T02)`

---

## T03 — `OwnershipLookup` y su prueba [P]

**Cubre:** §5 y §6 del plan (`OwnershipLookup`); HU-01, HU-02; CA-01, CA-02, CA-05, CA-06, CA-12, CA-16; RN-01, RN-02, RN-05
**Depende de:** T01

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/OwnershipLookup.java`
- `[nuevo]` `src/test/java/com/icesi/mocks/OwnershipLookupTest.java`

**Cambios**

- `OwnershipLookup` (`@Component`, `@RequiredArgsConstructor`) con `IFinancialAccountRepository` e `ICategoryRepository`:
  - `FinancialAccount ownFinancialAccount(Long accessAccountId, Long financialAccountId)` → `findByIdAndAccessAccount_Id(financialAccountId, accessAccountId)`; vacío → `EntityNotFoundException("Cuenta financiera con ID " + financialAccountId + " no encontrada.")`.
  - `Category visibleCategory(Long accessAccountId, Long categoryId)` → `findVisibleById(categoryId, accessAccountId)`; vacío → `EntityNotFoundException("Categoría con ID " + categoryId + " no encontrada.")`.
  - Sin validación de id (CA-12) y sin `@Transactional` propio. Javadoc de cada método.
- `OwnershipLookupTest` (Mockito) con los casos de la tabla del plan §8: cuenta propia; cuenta ajena o inexistente (mensaje exacto); id nulo, 0 y negativo en cuenta y en categoría (consulta al repositorio y 404, nunca 400); categoría global y propia; categoría ajena o inexistente (mensaje exacto).

**Validación**

- `./mvnw clean test` en verde.
- Pasan todos los casos de `OwnershipLookupTest`; todavía ningún servicio lo usa (el bean se crea sin problema en los `@SpringBootTest`).

**Commit:** `feat(service): add OwnershipLookup for own account and visible category (refactor-ownership-lookup T03)`

---

## T04 — Deudas y abonos (M5) usan `IdPolicy` [P]

**Cubre:** §6 del plan (tabla de servicios, M5); HU-03; CA-09, CA-11; RN-03, RN-05
**Depende de:** T02

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/impl/DebtServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/DebtPaymentServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/DebtServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/mocks/DebtPaymentServiceImplTest.java`

**Cambios**

- Borrar el `validateId` privado de cada servicio y sustituir cada llamada por `IdPolicy.requirePositive(...)`, en el mismo lugar y orden. Su mensaje ya es el unificado, así que el comportamiento no cambia.
- En cada clase de prueba agregar un caso que fije CA-09: un id de cuenta o de deuda nulo, 0 o negativo responde `ValidationException` con `El identificador debe ser un número positivo.` (no se cambia ninguna aserción existente).

**Validación**

- `./mvnw clean test` en verde.
- `grep -n "validateId" src/main/java/com/icesi/service/impl/Debt*ServiceImpl.java` sin resultados.

**Commit:** `refactor(debts): use IdPolicy for id validation (refactor-ownership-lookup T04)`

---

## T05 — Planes, participantes y aportes (M6) usan `IdPolicy` (texto unificado) [P]

**Cubre:** §6 del plan (tabla de servicios, M6); HU-03; CA-04, CA-09, CA-11, CA-17; RN-05, RN-10; C-01, C-02
**Depende de:** T02

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/impl/SavingsPlanServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/PlanParticipantServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/PlanContributionServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/SavingsPlanServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/mocks/PlanParticipantServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/mocks/PlanContributionServiceImplTest.java`

**Cambios**

- Borrar el `validateId` privado de cada servicio y sustituir cada llamada por `IdPolicy.requirePositive(...)`, en el mismo lugar y orden. **Cambia el texto del 400** a `El identificador debe ser un número positivo.` (C-01); el código sigue siendo 400.
- `PlanContributionServiceImpl.account(...)` conserva su 404 `No se encontró la cuenta financiera.`, su 400 `La cuenta financiera debe estar activa.` y su orden (valida el id antes de buscar y comprueba que esté activa después); solo su `validateId(id)` pasa a `IdPolicy.requirePositive(id)` (CA-04).
- En cada clase de prueba agregar un caso que fije CA-17: un id nulo, 0 o negativo responde `ValidationException` con el mensaje unificado; en `PlanContributionServiceImplTest`, además, un caso que fije CA-04 (id no positivo de la cuenta → 400 unificado; cuenta ajena → 404 `No se encontró la cuenta financiera.`; cuenta inactiva → 400 `La cuenta financiera debe estar activa.`). Si alguna aserción existente dependiera del texto antiguo (`…debe ser positivo.`), ajustar solo ese texto y anotarlo en el informe (hoy ninguna lo compara).

**Validación**

- `./mvnw clean test` en verde.
- `grep -n "validateId" src/main/java/com/icesi/service/impl/{SavingsPlan,PlanParticipant,PlanContribution}ServiceImpl.java` sin resultados.

**Commit:** `refactor(savings): use IdPolicy for id validation with a single message (refactor-ownership-lookup T05)`

---

## T06 — Cuentas y categorías (M2) usan `OwnershipLookup` [P]

**Cubre:** §6 del plan (tabla de servicios, M2); HU-01, HU-02; CA-01, CA-02, CA-03, CA-05, CA-06, CA-08; RN-01, RN-02, RN-05, RN-08
**Depende de:** T03

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/impl/BalanceServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/FinancialAccountServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/CategoryServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/BalanceServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/mocks/FinancialAccountServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/mocks/CategoryServiceImplTest.java`

**Cambios**

- `BalanceServiceImpl.getBalance`: sustituir la búsqueda en línea por `ownershipLookup.ownFinancialAccount(accessAccountId, accountId)`. Se agrega `OwnershipLookup` al constructor; se conserva `accountRepository` (lo usa el consolidado).
- `FinancialAccountServiceImpl.findById` y `CategoryServiceImpl.findById`: siguen siendo métodos públicos, ahora delegan en `ownFinancialAccount` y `visibleCategory`; `update`, `delete` y `findModifiable` los siguen usando sin cambios. Se agrega `OwnershipLookup` al constructor y se conservan los repositorios que ya tenían.
- Pruebas: **solo la preparación.** Cada clase construye el servicio en `@BeforeEach` con `new OwnershipLookup(<repositorio de cuentas>, <repositorio de categorías>)` usando los mismos `@Mock` que ya tiene, en lugar de depender de `@InjectMocks` (que no puede inyectar el componente). Ningún caso ni aserción cambia.

**Validación**

- `./mvnw clean test` en verde.
- Los mismos casos de `BalanceServiceImplTest`, `FinancialAccountServiceImplTest` y `CategoryServiceImplTest` pasan sin tocar aserciones (en particular los de cuenta o categoría ajena, que responden 404 con el mismo mensaje).

**Commit:** `refactor(accounts): use OwnershipLookup for own account and visible category (refactor-ownership-lookup T06)`

---

## T07 — Movimientos y recurrentes (M3) usan `OwnershipLookup` [P]

**Cubre:** §6 del plan (tabla de servicios, M3); HU-01, HU-02; CA-01, CA-02, CA-03, CA-05, CA-06, CA-08; RN-01, RN-02, RN-05, RN-08
**Depende de:** T03

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/impl/TransactionServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/RecurringTransactionServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/TransactionServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/mocks/RecurringTransactionServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/repository/TransactionFindAllFiltersTest.java`

**Cambios**

- En ambos servicios: eliminar `findOwnAccount` y `findVisibleCategory` y usar `ownershipLookup.ownFinancialAccount(...)` y `visibleCategory(...)` en los mismos puntos (`resolveDestination` y los equivalentes de recurrentes). El constructor agrega `OwnershipLookup` y **quita** `financialAccountRepository` y `categoryRepository`, que solo servían a esas copias (comprobar con `grep` que no quedan otros usos antes de quitarlos).
- Pruebas: **solo la preparación.** Los dos unitarios construyen el servicio con `new OwnershipLookup(financialAccountRepository, categoryRepository)` y el nuevo constructor; en `TransactionServiceImplTest` se actualiza también la fábrica de la línea ~771. `TransactionFindAllFiltersTest` agrega `OwnershipLookup.class` a su `@Import`. Los `@Mock` de repositorios se conservan porque el componente los usa. Ningún caso ni aserción cambia.

**Validación**

- `./mvnw clean test` en verde.
- `grep -n "findOwnAccount\|findVisibleCategory" src/main/java/com/icesi/service/impl/*.java` sin resultados en estos dos servicios.
- Los casos de cuenta propia, categoría visible, cuenta archivada, recibo y fecha de `TransactionServiceImplTest` y `RecurringTransactionServiceImplTest` pasan sin tocar aserciones.

**Commit:** `refactor(transactions): use OwnershipLookup for own account and visible category (refactor-ownership-lookup T07)`

---

## T08 — Presupuestos (M4) usan `OwnershipLookup` [P]

**Cubre:** §6 del plan (tabla de servicios, M4); HU-02; CA-05, CA-06, CA-07, CA-08; RN-02, RN-05, RN-06, RN-08
**Depende de:** T03

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/impl/BudgetServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/BudgetServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/repository/BudgetFindAllFiltersTest.java`

**Cambios**

- `findBudgetableCategory`: la búsqueda pasa a `ownershipLookup.visibleCategory(accessAccountId, categoryId)`; la comprobación de tipo gasto (400 `Solo se pueden presupuestar categorías de gasto.`) se queda en el servicio (RN-06). `BudgetServiceImpl.isVisible(Category, Long)` no se toca. El constructor agrega `OwnershipLookup` y **quita** `categoryRepository` (comprobar con `grep` que no queda otro uso).
- Pruebas: **solo la preparación.** `BudgetServiceImplTest` construye el servicio con el nuevo constructor (incluida la construcción de `atMonthEnd`, línea ~472) y `new OwnershipLookup(financialAccountRepository, categoryRepository)` con los `@Mock` que ya tiene (agregar el `@Mock` del repositorio de cuentas financieras solo si la clase no lo tiene y el constructor del componente lo exige). `BudgetFindAllFiltersTest` agrega `OwnershipLookup.class` a su `@Import`. Ningún caso ni aserción cambia.

**Validación**

- `./mvnw clean test` en verde.
- Los casos de presupuesto con categoría ajena (404), de ingreso (400) y de duplicado (409) de `BudgetServiceImplTest` pasan sin tocar aserciones.

**Commit:** `refactor(budgets): use OwnershipLookup for visible category (refactor-ownership-lookup T08)`

---

## T09 — Documentación: `architecture.md` y `conventions.md`

**Cubre:** §7 del plan (documentación); RN-09
**Depende de:** T02, T03

**Archivos**

- `[modificar]` `.claude/memory/architecture.md`
- `[modificar]` `.claude/memory/conventions.md`

**Cambios**

- `architecture.md`: en la fila `service` agregar `OwnershipLookup` (única implementación de «cuenta financiera propia» y «categoría visible»); en la fila `util` agregar `IdPolicy` (validación de id positivo, con su mensaje); en «Pertenencia de datos» indicar que esas dos búsquedas viven en `OwnershipLookup`.
- `conventions.md`: una línea en «Código Java»: no copiar la búsqueda de cuenta propia, categoría visible ni la validación de id positivo; usar `OwnershipLookup` e `IdPolicy`. Mencionar que la búsqueda de aportes (`PlanContributionServiceImpl.account`) es la única excepción documentada.

**Validación**

- Solo documentación: `./mvnw clean test` en verde sin cambios de código.
- `grep -n "OwnershipLookup\|IdPolicy" .claude/memory/architecture.md .claude/memory/conventions.md` muestra las menciones nuevas.

**Commit:** `docs(ownership-lookup): document OwnershipLookup and IdPolicy (refactor-ownership-lookup T09)`

---

## T10 — Verificación final

**Cubre:** todo el feature; CA-03, CA-08, CA-11, CA-13, CA-14, CA-15

**Validación**

- [ ] `grep -rn "findOwnAccount\|findVisibleCategory\|validateId" src/main/java/com/icesi/service/impl` sin resultados (ninguna copia sobrevive; la excepción de aportes se llama `account`).
- [ ] `./mvnw clean verify` en verde: **el mismo número de pruebas que la línea base más solo las agregadas** (`IdPolicyTest`, `OwnershipLookupTest` y los casos nuevos de T04 y T05), sin pruebas borradas ni `@Disabled`.
- [ ] Colección de Postman completa con `npx newman@6` contra `./mvnw spring-boot:run` (`dev`, base recién iniciada): mismas cifras de requests y aserciones que la línea base de T01 y 0 fallos.
- [ ] `git diff --stat develop` no muestra cambios en `controller/`, `dto/`, `mapper/`, `repository/` (main), `model/`, `config/`, `data.sql`, `src/test/postman` ni plantillas.
- [ ] `/v3/api-docs` no cambia respecto de la línea base (`OpenApiDocsIntegrationTest` en verde).
- [ ] El único cambio observable es el texto de «id positivo» en M6 (CA-17).
- [ ] Estados actualizados: spec, plan y tasks → `Implementado`; `AGENTS.md` al día; informe `.claude/tasks/refactor-ownership-lookup-report.md` completo.

**Commit:** `chore(ownership-lookup): verify feature (refactor-ownership-lookup T10)` (solo si hubo cambios)
