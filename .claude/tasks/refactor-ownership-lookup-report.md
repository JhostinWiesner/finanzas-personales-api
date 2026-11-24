# Informe de implementación: Búsqueda de «propio / visible» e «id positivo» en un solo lugar

| Campo | Valor |
|-------|-------|
| Slug | `refactor-ownership-lookup` |
| Rama | `feature/refactor-ownership-lookup` |
| Fecha de inicio | 2026-11-24 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `EntityNotFoundException`, `ValidationException` | `exception/` | 404 y 400 con los mensajes actuales |
| `IFinancialAccountRepository.findByIdAndAccessAccount_Id`, `ICategoryRepository.findVisibleById` | `repository/` | Las dos consultas que hoy repiten las copias; sin consultas nuevas |
| Patrón de utilidad estática con constructor que lanza `UnsupportedOperationException` | `util/PasswordPolicy`, `TextPolicy` | Forma de `IdPolicy` |
| Patrón de `@Component` de apoyo con dependencias por constructor | `util/BusinessClock` | Referencia para `OwnershipLookup` |
| Construcción del servicio a mano en las pruebas | `TransactionServiceImplTest` (fábrica ~línea 771), `BudgetServiceImplTest` (`atMonthEnd`) | Preparación de las pruebas con `OwnershipLookup` |
| Inventario de copias de la spec (§3) | `.claude/specs/refactor-ownership-lookup.md` | Dónde reemplazar |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `BalanceServiceImpl`, `FinancialAccountServiceImpl`, `CategoryServiceImpl` | `service/impl/` | Usar `OwnershipLookup` (T06) |
| `TransactionServiceImpl`, `RecurringTransactionServiceImpl` | `service/impl/` | Ídem; salen `financialAccountRepository` y `categoryRepository` del constructor (T07) |
| `BudgetServiceImpl` | `service/impl/` | Ídem; sale `categoryRepository` del constructor (T08) |
| `DebtServiceImpl`, `DebtPaymentServiceImpl` | `service/impl/` | `IdPolicy` (T04) |
| `SavingsPlanServiceImpl`, `PlanParticipantServiceImpl`, `PlanContributionServiceImpl` | `service/impl/` | `IdPolicy` con el texto unificado (T05) |
| Pruebas de esos servicios y los `@Import` de `TransactionFindAllFiltersTest` y `BudgetFindAllFiltersTest` | `src/test/` | Solo preparación |
| `architecture.md`, `conventions.md` | `.claude/memory/` | T09 |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `IdPolicy` y `IdPolicyTest` | Cinco `validateId` privados con dos mensajes distintos; ninguna utilidad compartida |
| `OwnershipLookup` y `OwnershipLookupTest` | Ocho copias (4 de cuenta propia y 4 de categoría visible) repartidas en 7 servicios |

### Contradicciones entre el código y la memoria

- Ninguna. El inventario de la spec coincide con el código (se volvió a comprobar con `grep` al empezar).
- La skill nombra la rama `feature/rest-<feature>`; el plan fija `feature/refactor-ownership-lookup` por no ser una feature REST.

### Impacto en el plan

- Ninguno.

## 2. Línea base (antes del primer cambio, `develop` + documentos sin commitear)

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | OK: 1990 pruebas (casos en los XML de Surefire), 0 fallos |
| Newman completo (`npx newman@6`, `dev`, base recién iniciada) | 371 requests, 371 scripts de prueba, 267 scripts previos, 944 aserciones, 0 fallos |

## 3. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | `990b99e` | `.claude/tasks/refactor-ownership-lookup-report.md`, spec, plan, tareas y `AGENTS.md` | — | Ninguna |
| T02 | `ab81f8a` | `IdPolicy.java` (nuevo), `IdPolicyTest.java` (nuevo) | 4 casos (nulo, cero y negativos, positivos, no instanciable); `./mvnw clean test`: 2000 pruebas, 0 fallos (con T03) | Ninguna |
| T03 | `922d25d` | `OwnershipLookup.java` (nuevo), `OwnershipLookupTest.java` (nuevo) | 6 casos (cuenta propia, ajena o inexistente, id no positivo sin validar, categoría global y propia, ajena o inexistente, id no positivo sin validar); `./mvnw clean test`: 2000 pruebas, 0 fallos | Ninguna |
| T04 | `5fc6abc` | `DebtServiceImpl.java`, `DebtPaymentServiceImpl.java`, `DebtServiceImplTest.java`, `DebtPaymentServiceImplTest.java` | 2 casos nuevos (CA-09: id nulo, 0 y negativo con el mensaje unificado, sin tocar repositorios); `./mvnw clean test`: 2002 pruebas, 0 fallos | Ninguna (el mensaje de M5 ya era el unificado) |
| T05 | `2ef0998` | `SavingsPlanServiceImpl.java`, `PlanParticipantServiceImpl.java`, `PlanContributionServiceImpl.java` y sus tres clases de prueba | 4 casos nuevos (CA-17: id no positivo con el mensaje unificado en planes, participantes y aportes; CA-04: la cuenta de un aporte conserva id → 404 `No se encontró la cuenta financiera.` → 400 `La cuenta financiera debe estar activa.`); `./mvnw clean test`: 2006 pruebas, 0 fallos | **Único cambio observable del refactor (C-01):** el texto del 400 por id no positivo en M6 pasa de `…debe ser positivo.` a `El identificador debe ser un número positivo.`; ninguna prueba ni request de Postman lo comparaba |
| T06 | `1073789` | `BalanceServiceImpl.java`, `FinancialAccountServiceImpl.java`, `CategoryServiceImpl.java` y sus tres clases de prueba | Ninguna nueva (solo preparación: el servicio se construye en `@BeforeEach` con `new OwnershipLookup(...)`); mismos casos y aserciones; `./mvnw clean test`: 2006 pruebas, 0 fallos | Se agregó en cada prueba el `@Mock` del repositorio que el componente exige y la prueba no usa (categorías en Balance y FinancialAccount, cuentas en Category); `EntityNotFoundException` ya no se importa en `BalanceServiceImpl` |
| T07 | `4fb85a9` | `TransactionServiceImpl.java`, `RecurringTransactionServiceImpl.java`, `TransactionServiceImplTest.java`, `RecurringTransactionServiceImplTest.java`, `TransactionFindAllFiltersTest.java` | Ninguna nueva (solo preparación: construcción a mano con `new OwnershipLookup(...)`, la fábrica `serviceAt` y el `@Import` del `@DataJpaTest`); mismos casos y aserciones; `./mvnw clean test`: 2006 pruebas, 0 fallos | Ninguna. Los constructores pierden `financialAccountRepository` y `categoryRepository` (solo servían a las copias) |
| T08 | `f7cc36a` | `BudgetServiceImpl.java`, `BudgetServiceImplTest.java`, `BudgetFindAllFiltersTest.java` | Ninguna nueva (solo preparación: construcción a mano, la de `atMonthEnd` y el `@Import` del `@DataJpaTest`); mismos casos y aserciones, incluidos categoría ajena (404), de ingreso (400) y duplicado (409); `./mvnw clean test`: 2006 pruebas, 0 fallos | Se agregó en `BudgetServiceImplTest` el `@Mock` de `IFinancialAccountRepository`, que el componente exige y la prueba no usa. `categoryRepository` sale del constructor de `BudgetServiceImpl` |
| T09 | `6b29e69` | `.claude/memory/architecture.md`, `.claude/memory/conventions.md` | — (solo documentación); `./mvnw clean test`: 2006 pruebas, 0 fallos | Ninguna |
| T10 | `a401851` | `.claude/tasks/*`, estados de spec y plan, `AGENTS.md` | — | Ninguna |

## 4. Resultado

| Verificación | Línea base (T01) | Final (T10) |
|--------------|------------------|-------------|
| `./mvnw clean verify` | 1990 pruebas, 0 fallos | **2006 pruebas** (1990 + 16 nuevas), 0 fallos |
| Newman completo (`npx newman@6`, `dev`, base recién iniciada) | 371 requests, 371 scripts de prueba, 267 previos, 944 aserciones, 0 fallos | **371 / 371 / 267 / 944, 0 fallos** (idéntico) |
| Copias en `src/main/java` (`findOwnAccount`, `findVisibleCategory`, `validateId`) | 5 `validateId` privados, 2 `findOwnAccount` y 2 `findVisibleCategory` privados, y 4 búsquedas en línea (Balance, FinancialAccount, Category y Budget) | 0 |
| Pruebas borradas o deshabilitadas | — | 0 (solo cambió la preparación de 6 clases y 2 `@Import`) |
| `git diff develop` en `src/main` | — | `service/OwnershipLookup`, 11 servicios en `service/impl` y `util/IdPolicy`; nada en controladores, DTOs, mappers, repositorios, modelo, configuración, `data.sql` ni Postman |
| `/v3/api-docs` | — | sin cambios (`OpenApiDocsIntegrationTest` en verde) |
| Cobertura de las clases nuevas | — | cubiertas por `IdPolicyTest` y `OwnershipLookupTest` (no se midió JaCoCo aparte) |

## 5. Trazabilidad final

| HU / RN | Dónde | Prueba(s) |
|---------|-------|-----------|
| HU-01 / RN-01 | `OwnershipLookup.ownFinancialAccount` en Balance, FinancialAccount, Transaction y RecurringTransaction | `OwnershipLookupTest`; los casos de cuenta propia y ajena de esos servicios y de los controladores (sin cambios) |
| HU-02 / RN-02, RN-06 | `OwnershipLookup.visibleCategory` en Transaction, RecurringTransaction, Category y Budget | `OwnershipLookupTest`; `BudgetServiceImplTest` (ingreso → 400) y los casos de categoría ajena |
| HU-03 / RN-03, RN-10 | `IdPolicy.requirePositive` en Debt, DebtPayment, SavingsPlan, PlanParticipant y PlanContribution | `IdPolicyTest`; `shouldRejectNonPositiveIdsWithUnifiedMessage` (M5), `rejectsNonPositiveIdsWithUnifiedMessage` (M6) |
| CA-04 / C-02 | `PlanContributionServiceImpl.account` queda como excepción | `accountLookupKeepsItsOwnMessagesAndOrder` |
| HU-04 / RN-05, RN-08 | Línea base vs. final | `clean verify`, Newman |

## 6. Hallazgos y pendientes

- **Único cambio observable (C-01):** el 400 por id no positivo en planes, participantes y aportes (M6) ahora dice `El identificador debe ser un número positivo.` en vez de `…debe ser positivo.`. Ninguna prueba ni request de Postman comparaba el texto; hay que avisar a Juan José (dueño de M6) y, si el frontend lo mostraba, a quien lo consuma.
- **Excepción documentada:** `PlanContributionServiceImpl.account` sigue con su propia búsqueda (validación previa del id, 404 `No se encontró la cuenta financiera.` y 400 de cuenta inactiva). Queda como deuda si se quiere unificar más adelante (C-02).
- **Fuera de alcance, sin tocar (C-03):** deuda propia, plan visible, abono propio, membresía aceptada y búsqueda de la cuenta de acceso dueña siguen copiadas, con mensajes distintos entre sí.
- **Técnica de pruebas:** `@InjectMocks` no inyecta el `OwnershipLookup` en otro `@InjectMocks`; los servicios se construyen a mano en `@BeforeEach` (documentado en `conventions.md`).
- **Pendiente de la persona:** revisar los commits y abrir el PR hacia `develop`; coordinar con Daniel y Juan José porque se tocan servicios de ambos.

## 7. Cambios en la memoria

- `architecture.md`: fila `service` (`OwnershipLookup`), fila `util` (`IdPolicy`) y «Pertenencia de datos» (con la excepción de aportes).
- `conventions.md`: viñeta nueva en «Código Java» (usar `OwnershipLookup` e `IdPolicy`; cómo se construyen los servicios en las pruebas).
