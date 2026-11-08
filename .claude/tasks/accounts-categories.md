# Tasks: Cuentas financieras y categorías

| Campo | Valor |
|-------|-------|
| Slug | `accounts-categories` |
| Plan | [`plan/accounts-categories.md`](../plan/accounts-categories.md) |
| Spec | [`specs/accounts-categories.md`](../specs/accounts-categories.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-accounts-categories` (desde `develop`) |
| Estado | Implementado (Runner de Postman pendiente) |
| Última actualización | 2026-11-07 |
| Bloqueos externos | Ninguno. `transactions` y `savings-plans` ya están en `develop` (sus sumas y entidades se reutilizan). |

## Condición de ejecución

- Spec `Clarificada` y plan `Aprobado` (2026-11-07). No se implementa nada que no esté en una tarea.
- Orden por capas: repositorios → servicios con sus pruebas → DTOs y mappers → controladores → Postman → verificación. Las pruebas van en la misma tarea que el código que prueban.
- Antes de dar una tarea por hecha: `./mvnw clean test` (PowerShell: `.\mvnw.cmd clean test`) en verde. No se usa `@Disabled` ni se borran pruebas.
- **Los mensajes de commit son sugeridos:** la persona hace los commits tras revisar (los agentes no hacen `git commit`, `push`, PR ni merge).
- No tocar el MVC (`controller/mvc`, `templates/`, cadena `@Order(2)`), `target/`, `logs/`, `PROMPT.md` ni archivos generados. No modificar los métodos existentes de los repositorios (`findByIdAndAccessAccount_Id`, `findVisibleById`, `sumSignedAmountByAccount`, `sumActiveContributionsByAccount`): solo se agregan.
- Sin anotaciones de Swagger (`rest-docs` no ha entrado a `develop`).
- Todas las pruebas con `@DisplayName` en español que cita el `CA-xx` / `RN-xx`.

## Progreso

- [x] T01 — Consultas de tipos de cuenta y de cuentas [P]
- [x] T02 — Consultas de categorías [P]
- [x] T03 — Consultas de uso (`exists`) en movimientos, recurrentes, aportes y presupuestos [P]
- [x] T04 — Servicio de tipos de cuenta
- [x] T05 — Servicio de saldo [P]
- [x] T06 — Servicio de cuentas financieras
- [x] T07 — Servicio de categorías: lectura y creación
- [x] T08 — Servicio de categorías: actualización y eliminación
- [x] T09 — DTOs y mapper de tipos de cuenta [P]
- [x] T10 — DTOs y mapper de cuentas y del saldo [P]
- [x] T11 — DTOs y mapper de categorías [P]
- [x] T12 — Controlador de tipos de cuenta
- [x] T13 — Controlador de cuentas y saldo
- [x] T14 — Controlador de categorías
- [x] T15 — Carpeta de Postman del feature (agregada al JSON principal)
- [x] T16 — Verificación final

**Paralelismo:** T01, T02, T03, T05, T09, T10 y T11 no dependen entre sí (T05 y T09–T11 tampoco necesitan repositorios nuevos). Dependencias: T04 ← T01; T06 ← T01, T03; T07 ← T02; T08 ← T03, T07; T12 ← T04, T09; T13 ← T05, T06, T10; T14 ← T08, T11; T15 ← T12–T14; T16 ← todas.

---

## T01 — Consultas de tipos de cuenta y de cuentas

**Cubre:** E1, E3, E4, E5, E6; RN-04, RN-05, RN-22, RN-23; CA-08, CA-11, CA-14, CA-15
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/IFinancialAccountTypeRepository.java`
- `[modificar]` `src/main/java/com/icesi/repository/IFinancialAccountRepository.java`
- `[nuevo]` `src/test/java/com/icesi/repository/FinancialAccountTypeRepositoryTest.java`
- `[nuevo]` `src/test/java/com/icesi/repository/FinancialAccountRepositoryTest.java`

**Cambios**

- `IFinancialAccountTypeRepository`: `existsByNameIgnoreCase(String)` y `existsByNameIgnoreCaseAndIdNot(String, Long)`.
- `IFinancialAccountRepository`: `findByAccessAccount_IdOrderByNameAsc(Long)` y `findByAccessAccount_IdAndStatusOrderByNameAsc(Long, Character)`, ambos con `@EntityGraph(attributePaths = "financialAccountType")`; y `existsByFinancialAccountType_Id(Long)`. No tocar `findByIdAndAccessAccount_Id`.
- Pruebas `@DataJpaTest` (patrón de `TransactionRepositoryTest`):
  - `existsByNameIgnoreCase` encuentra "efectivo" cuando existe "Efectivo"; con `IdNot` excluye el propio registro.
  - Los listados devuelven solo las cuentas del propietario, ordenadas por nombre, y filtran por estado `A` / `R`; no incluyen las de otro usuario.
  - `existsByFinancialAccountType_Id` es verdadero con una cuenta asociada y falso sin ella.

**Validación**

- `./mvnw clean test` en verde.
- `FinancialAccountTypeRepositoryTest` y `FinancialAccountRepositoryTest` pasan.

**Commit:** `feat(accounts-categories): add account type and account queries (accounts-categories T01)`

---

## T02 — Consultas de categorías

**Cubre:** E12, E14, E15; RN-11, RN-15, RN-16, RN-23; CA-41, CA-42, CA-48, CA-56, CA-63
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/ICategoryRepository.java`
- `[nuevo]` `src/test/java/com/icesi/repository/CategoryRepositoryTest.java`

**Cambios**

- `findVisible(accessAccountId)` y `findVisibleByType(accessAccountId, type)` con `@Query` JPQL ordenado por `name` (globales + propias, nunca las de otro usuario), como en el plan §5.
- Derivadas: `existsByAccessAccountIsNullAndNameIgnoreCase`, `existsByAccessAccountIsNullAndNameIgnoreCaseAndIdNot`, `existsByAccessAccount_IdAndNameIgnoreCase`, `existsByAccessAccount_IdAndNameIgnoreCaseAndIdNot`. No tocar `findVisibleById`.
- Pruebas `@DataJpaTest`: `findVisible` incluye globales y propias y excluye las de otro usuario; `findVisibleByType` filtra `I` / `G`; cada `exists...` con coincidencia exacta, con otra capitalización, con `IdNot` y sin coincidencia; la comparación "global" no ve las propias y la "propia" no ve las globales.

**Validación**

- `./mvnw clean test` en verde.
- `CategoryRepositoryTest` pasa.

**Commit:** `feat(accounts-categories): add category visibility and name queries (accounts-categories T02)`

---

## T03 — Consultas de uso (`exists`) en movimientos, recurrentes, aportes y presupuestos

**Cubre:** RN-14, RN-22; CA-30, CA-51, CA-58, CA-61
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/ITransactionRepository.java`
- `[modificar]` `src/main/java/com/icesi/repository/IRecurringTransactionRepository.java`
- `[modificar]` `src/main/java/com/icesi/repository/IPlanContributionRepository.java`
- `[modificar]` `src/main/java/com/icesi/repository/IBudgetRepository.java`
- `[nuevo]` `src/test/java/com/icesi/repository/AccountCategoryUsageQueriesTest.java`

**Cambios**

- `ITransactionRepository` y `IRecurringTransactionRepository`: `existsByFinancialAccount_Id(Long)` y `existsByCategory_Id(Long)`.
- `IPlanContributionRepository`: `existsByFinancialAccount_Id(Long)` (cualquier estado).
- `IBudgetRepository`: `existsByCategory_Id(Long)`.
- Prueba `@DataJpaTest` única que, con datos mínimos, verifica cada método en verdadero y en falso; el de aportes cuenta también un aporte retirado (`R`).

**Validación**

- `./mvnw clean test` en verde (las pruebas existentes de repositorio de `transactions` y `savings-plans` siguen pasando).
- `AccountCategoryUsageQueriesTest` pasa.

**Commit:** `feat(accounts-categories): add usage existence queries (accounts-categories T03)`

---

## T04 — Servicio de tipos de cuenta

**Cubre:** E1–E5; RN-03, RN-04, RN-05, RN-23; CA-01, CA-02, CA-03, CA-06, CA-08–CA-12
**Depende de:** T01

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/IFinancialAccountTypeService.java`
- `[nuevo]` `src/main/java/com/icesi/service/impl/FinancialAccountTypeServiceImpl.java`
- `[nuevo]` `src/test/java/com/icesi/mocks/FinancialAccountTypeServiceImplTest.java`

**Cambios**

- Interfaz y firmas del plan §6 (`findAll`, `findById`, `create`, `update`, `delete`; sin `accessAccountId`, el catálogo es global).
- Implementación con `@Service @RequiredArgsConstructor @Transactional(readOnly = true)`; escrituras con `@Transactional`. Patrón de `CurrencyServiceImpl`.
- `findAll` ordenado por `name`; `findById` inexistente → `EntityNotFoundException` ("Tipo de cuenta con ID … no encontrado.").
- `create` y `update`: recortan el nombre; duplicado (sin distinguir mayúsculas; `IdNot` en `update`) → `ConflictException`.
- `delete`: `findById` y, si `IFinancialAccountRepository.existsByFinancialAccountType_Id`, `ConflictException`.
- Pruebas Mockito con los 11 casos del plan §8 (`FinancialAccountTypeServiceImplTest`).

**Validación**

- `./mvnw clean test` en verde.
- `FinancialAccountTypeServiceImplTest` pasa, incluidos "nombre repetido con otra capitalización", "update con su propio nombre" y "delete con cuentas".

**Commit:** `feat(accounts-categories): add account type service (accounts-categories T04)`

---

## T05 — Servicio de saldo [P]

**Cubre:** E11; RN-01, RN-08, RN-09, RN-10; CA-32–CA-39
**Depende de:** — (usa `sumSignedAmountByAccount` e `IPlanContributionRepository.sumActiveContributionsByAccount`, que ya existen)

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/result/AccountBalance.java`
- `[nuevo]` `src/main/java/com/icesi/service/IBalanceService.java`
- `[nuevo]` `src/main/java/com/icesi/service/impl/BalanceServiceImpl.java`
- `[nuevo]` `src/test/java/com/icesi/mocks/BalanceServiceImplTest.java`

**Cambios**

- Record `AccountBalance(Long accountId, BigDecimal initialBalance, BigDecimal transactionsNet, BigDecimal activeContributions, BigDecimal currentBalance)`.
- `IBalanceService.getBalance(Long accessAccountId, Long accountId)`.
- Implementación `@Transactional(readOnly = true)`: busca la cuenta con `findByIdAndAccessAccount_Id` (si no → `EntityNotFoundException`, sin consultar las sumas); obtiene las dos sumas; calcula `inicial + neto − aportes`; normaliza los cuatro valores con `setScale(2)`. Funciona con cuentas archivadas.
- Pruebas Mockito con los 6 casos del plan §8 (`BalanceServiceImplTest`), comparando con `compareTo`.

**Validación**

- `./mvnw clean test` en verde.
- `BalanceServiceImplTest` pasa, incluido el saldo negativo y el 404 por cuenta ajena.

**Commit:** `feat(accounts-categories): add account balance service (accounts-categories T05)`

---

## T06 — Servicio de cuentas financieras

**Cubre:** E6–E10; RN-01, RN-02, RN-06, RN-07, RN-18, RN-20, RN-21, RN-22; CA-14–CA-17, CA-20–CA-23, CA-25–CA-30, CA-61, CA-62
**Depende de:** T01, T03

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/IFinancialAccountService.java`
- `[nuevo]` `src/main/java/com/icesi/service/impl/FinancialAccountServiceImpl.java`
- `[nuevo]` `src/test/java/com/icesi/mocks/FinancialAccountServiceImplTest.java`

**Cambios**

- Interfaz del plan §6 (`findAll(accessAccountId, status)`, `findById`, `create(accessAccountId, account, accountTypeId)`, `update(accessAccountId, id, changes, accountTypeId)`, `delete`).
- `findAll`: sin estado → todas; `A` / `R` → filtradas; otro valor → `ValidationException`.
- `findById`: `findByIdAndAccessAccount_Id` o `EntityNotFoundException`.
- `create`: tipo inexistente → `EntityNotFoundException`; propietario con `IAccessAccountRepository.findById` (patrón de `DebtServiceImpl`); recorta el nombre; `status = 'A'`.
- `update`: copia `name`, tipo y `status`; nunca modifica `initialBalance`; permite editar y reactivar una archivada; tipo inexistente → `EntityNotFoundException`.
- `delete`: `ConflictException` si `existsByFinancialAccount_Id` en movimientos, recurrentes o aportes (tres consultas); si no, borra.
- Pruebas Mockito con los casos del plan §8 (`FinancialAccountServiceImplTest`), con tres casos separados para el `409` de `delete`.

**Validación**

- `./mvnw clean test` en verde.
- `FinancialAccountServiceImplTest` pasa, incluidos "initialBalance no cambia", "cuenta ajena → 404" y los tres `409`.

**Commit:** `feat(accounts-categories): add financial account service (accounts-categories T06)`

---

## T07 — Servicio de categorías: lectura y creación

**Cubre:** E12–E14; RN-11, RN-12, RN-13, RN-15, RN-16, RN-17, RN-19, RN-23; CA-41–CA-44, CA-46, CA-48, CA-55, CA-56, CA-63–CA-66
**Depende de:** T02

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/ICategoryService.java`
- `[nuevo]` `src/main/java/com/icesi/service/impl/CategoryServiceImpl.java`
- `[nuevo]` `src/test/java/com/icesi/mocks/CategoryServiceImplTest.java`

**Cambios**

- Interfaz completa del plan §6 (`findAll`, `findById`, `create`, `update`, `delete`); en esta tarea la implementación cubre `findAll`, `findById` y `create`, y `update` / `delete` lanzan `UnsupportedOperationException` hasta T08 (se reemplazan en T08, no llegan a ningún controlador).
- `findAll`: sin tipo → `findVisible`; `I` / `G` → `findVisibleByType`; otro valor → `ValidationException`.
- `findById`: `findVisibleById` o `EntityNotFoundException`.
- `create(accessAccountId, admin, global, category)`: `global && !admin` → `AccessDeniedException`; recorta el nombre; global → duplicado entre globales → `ConflictException`, `accessAccount = null`; propia → duplicado entre las propias del usuario o contra las globales → `ConflictException`, propietario = usuario (`IAccessAccountRepository.findById`). Una global nueva no se compara con las propias de nadie.
- Pruebas Mockito con los casos de lectura y creación del plan §8, incluido "cuenta con ambos roles" (CA-66).

**Validación**

- `./mvnw clean test` en verde.
- `CategoryServiceImplTest` (casos de `findAll`, `findById` y `create`) pasa.

**Commit:** `feat(accounts-categories): add category read and create service (accounts-categories T07)`

---

## T08 — Servicio de categorías: actualización y eliminación

**Cubre:** E15, E16; RN-13, RN-14, RN-15, RN-16, RN-17, RN-23, RN-24; CA-49–CA-53, CA-57–CA-59
**Depende de:** T03, T07

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/impl/CategoryServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/CategoryServiceImplTest.java`

**Cambios**

- Reemplazar los `UnsupportedOperationException` de T07 por la lógica del plan §6:
  1. `findVisibleById` o `EntityNotFoundException` (también para un ADMIN sobre una propia ajena).
  2. Global y `!admin` → `AccessDeniedException`.
  3. `assertNotInUse` privado: movimientos, recurrentes o presupuestos con `existsByCategory_Id` → `ConflictException`.
  4. `update`: recorta el nombre; si cambia, valida duplicado (global: entre globales; propia: entre las propias y, solo si el nombre cambia más que en mayúsculas, contra las globales); copia `name` y `type`.
  5. `delete`: borra tras los pasos 1 a 3.
- Pruebas Mockito de `update` y `delete` del plan §8: tres casos de uso (movimientos, recurrentes, presupuestos), global por USER / ADMIN, propia ajena por USER y por ADMIN, y "conserva su nombre aunque exista una global igual".

**Validación**

- `./mvnw clean test` en verde.
- `CategoryServiceImplTest` completo pasa; no queda ningún `UnsupportedOperationException` en `CategoryServiceImpl`.

**Commit:** `feat(accounts-categories): add category update and delete rules (accounts-categories T08)`

---

## T09 — DTOs y mapper de tipos de cuenta [P]

**Cubre:** E1–E5; CA-07
**Depende de:** —

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/request/AccountTypeRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/AccountTypeResponse.java`
- `[nuevo]` `src/main/java/com/icesi/mapper/AccountTypeMapper.java`
- `[nuevo]` `src/test/java/com/icesi/mapper/AccountTypeMapperTest.java`

**Cambios**

- `AccountTypeRequest(@NotBlank @Size(max = 50) String name)` con mensajes en español; `AccountTypeResponse(Long id, String name)`.
- `AccountTypeMapper` con `entityToDto` y `dtoToEntity` (ignora `id` y `financialAccounts`), `unmappedTargetPolicy = ERROR`.
- Prueba del mapper: ida y vuelta de `name`, `id` e ignorados.

**Validación**

- `./mvnw clean test` en verde (compila el procesador de MapStruct sin advertencias de campos sin mapear).
- `AccountTypeMapperTest` pasa.

**Commit:** `feat(accounts-categories): add account type DTOs and mapper (accounts-categories T09)`

---

## T10 — DTOs y mapper de cuentas y del saldo [P]

**Cubre:** E6–E11; RN-06, RN-21; CA-16, CA-22, CA-62
**Depende de:** — (usa `AccountBalance` solo en el controlador, T13)

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/request/FinancialAccountRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/request/FinancialAccountUpdateRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/FinancialAccountResponse.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/AccountBalanceResponse.java`
- `[nuevo]` `src/main/java/com/icesi/mapper/FinancialAccountMapper.java`
- `[nuevo]` `src/test/java/com/icesi/mapper/FinancialAccountMapperTest.java`

**Cambios**

- Records y validaciones del plan §3 (`@NotNull`, `@PositiveOrZero`, `@Digits(integer = 12, fraction = 2)`, `@Pattern("A|R")`, mensajes en español). `FinancialAccountUpdateRequest` no tiene `initialBalance`.
- `FinancialAccountMapper`: `entityToDto` (`financialAccountType.id → accountTypeId`, `.name → accountTypeName`); `dtoToEntity(FinancialAccountRequest)` ignora `id`, `accessAccount`, `financialAccountType`, `status` y las tres colecciones; `dtoToEntity(FinancialAccountUpdateRequest)` ignora lo mismo y además `initialBalance`, y conserva `status`.
- Pruebas del mapper: aplanado del tipo, conversión `String → Character` de `status`, `status` nulo en el create, `initialBalance` nulo en el update.

**Validación**

- `./mvnw clean test` en verde.
- `FinancialAccountMapperTest` pasa.

**Commit:** `feat(accounts-categories): add account DTOs and mapper (accounts-categories T10)`

---

## T11 — DTOs y mapper de categorías [P]

**Cubre:** E12–E16; RN-12, RN-19, RN-24; CA-43, CA-47
**Depende de:** —

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/request/CategoryRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/request/CategoryUpdateRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/CategoryResponse.java`
- `[nuevo]` `src/main/java/com/icesi/mapper/CategoryMapper.java`
- `[nuevo]` `src/test/java/com/icesi/mapper/CategoryMapperTest.java`

**Cambios**

- `CategoryRequest(name, type, Boolean global)`, `CategoryUpdateRequest(name, type)` con `@NotBlank`, `@Size(max = 100)` y `@Pattern("I|G")`; `CategoryResponse(Long id, String name, Character type, boolean global)`.
- `CategoryMapper`: `entityToDto` con `global = accessAccount == null` (expresión); dos `dtoToEntity` que ignoran `id`, `accessAccount`, `transactions`, `recurringTransactions` y `budgets`.
- Pruebas: `global` verdadero con propietario nulo y falso con propietario; conversión de `type`; el campo `global` del request no llega a la entidad.

**Validación**

- `./mvnw clean test` en verde.
- `CategoryMapperTest` pasa.

**Commit:** `feat(accounts-categories): add category DTOs and mapper (accounts-categories T11)`

---

## T12 — Controlador de tipos de cuenta

**Cubre:** E1–E5; HU-01, HU-02; CA-01–CA-13
**Depende de:** T04, T09

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/controller/rest/AccountTypeRestController.java`
- `[nuevo]` `src/test/java/com/icesi/controller/rest/AccountTypeRestControllerTest.java`

**Cambios**

- `@RestController @RequestMapping("/rest/account-types")`, estilo de `DebtRestController`: `@AuthenticationPrincipal` no se necesita (catálogo); lecturas con `hasAuthority('FINANCE_READ')`, escrituras con `hasRole('ADMIN')`; `POST` devuelve `201` con `Location`; `DELETE` devuelve `204`.
- Pruebas MockMvc con JWT real (patrón de `TransactionRestControllerTest`): E1–E5 felices; `400` con `errors.name` (nombre en blanco y de más de 50 caracteres); `401` sin token; `403` de un USER en E3–E5 y sin `FINANCE_READ` en E1–E2; `404` en E2, E4, E5; `409` en E3, E4 (nombre repetido) y E5 (tipo con cuentas).

**Validación**

- `./mvnw clean test` en verde.
- `AccountTypeRestControllerTest` pasa.

**Commit:** `feat(accounts-categories): add account type REST controller (accounts-categories T12)`

---

## T13 — Controlador de cuentas y saldo

**Cubre:** E6–E11; HU-03–HU-06; CA-14–CA-40, CA-61, CA-62
**Depende de:** T05, T06, T10

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/controller/rest/FinancialAccountRestController.java`
- `[nuevo]` `src/test/java/com/icesi/controller/rest/FinancialAccountRestControllerTest.java`

**Cambios**

- `@RequestMapping("/rest/accounts")` con `IFinancialAccountService`, `IBalanceService` y `FinancialAccountMapper`. `GET` con `@RequestParam(required = false) Character status`; lecturas `FINANCE_READ`, escrituras `FINANCE_WRITE`; `Location` en el `POST`; `DELETE` → `204`.
- `GET /{id}/balance`: llama a `IBalanceService.getBalance(user.getId(), id)` y arma `AccountBalanceResponse` a partir de `AccountBalance` (igual que `DebtBalance` en `DebtRestController`).
- Pruebas MockMvc: E6–E11 felices (el balance devuelve los cinco campos); `400` por saldo inicial negativo, con 3 decimales y ausente, nombre en blanco, estado fuera de `A|R`, `status=X` en el listado; `401`; `403` sin `FINANCE_READ` / `FINANCE_WRITE`; `404` en cuenta ajena (E7, E9, E10, E11) y tipo inexistente (E8, E9); `409` en E10 con historial; un `initialBalance` extra en el `PUT` se ignora.

**Validación**

- `./mvnw clean test` en verde.
- `FinancialAccountRestControllerTest` pasa.

**Commit:** `feat(accounts-categories): add account and balance REST controller (accounts-categories T13)`

---

## T14 — Controlador de categorías

**Cubre:** E12–E16; HU-07, HU-08, HU-09; CA-41–CA-66
**Depende de:** T08, T11

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/controller/rest/CategoryRestController.java`
- `[nuevo]` `src/test/java/com/icesi/controller/rest/CategoryRestControllerTest.java`

**Cambios**

- `@RequestMapping("/rest/categories")` con `ICategoryService` y `CategoryMapper`. `GET` con `@RequestParam(required = false) Character type`; lecturas `FINANCE_READ`; `POST`, `PUT` y `DELETE` con `hasAuthority('FINANCE_WRITE')`.
- Método privado `isAdmin(SecurityUser)` que busca `ROLE_ADMIN` en `getAuthorities()`. `POST` pasa `isAdmin(user)` y `Boolean.TRUE.equals(request.global())`; `PUT` y `DELETE` pasan `isAdmin(user)`.
- Pruebas MockMvc: E12–E16 felices; USER crea propia (`global: false` en la respuesta); ADMIN crea global con `global: true`; `403` de USER con `global: true`; `403` de USER sobre una global en E15 y E16; `404` en categoría propia ajena (también con un ADMIN); `409` por uso y por nombre duplicado; `400` por tipo fuera de `I|G` y por `type=X` en el listado; `401`; `403` sin `FINANCE_READ` / `FINANCE_WRITE`. El ADMIN de prueba se arma con un `SecurityUser` con rol `ROLE_ADMIN` y todos los permisos.

**Validación**

- `./mvnw clean test` en verde.
- `CategoryRestControllerTest` pasa.

**Commit:** `feat(accounts-categories): add category REST controller (accounts-categories T14)`

---

## T15 — Carpeta de Postman del feature (agregada al JSON principal)

**Cubre:** plan §10; CA de los tres controladores
**Depende de:** T12, T13, T14
**Cambio respecto de lo planeado:** la persona pidió no mantener una guía en `.md` y agregar la carpeta directamente al JSON principal.

**Archivos**

- `[modificar]` `src/test/postman/finanzas-personales.postman_collection.json` (solo se agregan: la carpeta `Cuentas y categorías` después de `Transactions` y las variables nuevas de colección)

**Cambios**

- Carpeta `Cuentas y categorías` con `Casos felices` (27 requests) y `Casos de error` (46, incluidos los de preparación y limpieza de los `409` que necesitan historial), con `Authorization`, cuerpo y `pm.test` de código y de cuerpo.
- Variables nuevas: `accountTypeId`, `accountId`, `categoryId`, `categoryGlobalId`, `transactionId2`, `errTypeId`, `errAccountId`, `errCategoryId`, `errTransactionId` (vacías) y `accountIdOtroUsuario` = `3`, `categoryIdOtroUsuario` = `5`, `categoryIdGlobal` = `1` (verificadas contra `data.sql`). `transactionId` ya existía.
- No se modifican las carpetas ajenas ni las variables existentes. Esta tarea **no** acredita el Collection Runner (lo ejecuta la persona).

**Validación**

- El JSON se carga y conserva `0 - Login` y `Transactions` sin cambios (`git diff` solo muestra líneas agregadas).
- Los scripts de la carpeta pasan `node --check`.

**Commit:** `test(accounts-categories): add Postman folder for accounts and categories (accounts-categories T15)`

---

## T16 — Verificación final

**Cubre:** todo el feature
**Depende de:** T01–T15

**Validación**

- [x] `./mvnw clean verify` en verde (670 pruebas, 0 fallos).
- [ ] Carpeta de Postman `Cuentas y categorías` ejecutada en el Collection Runner sobre una base recién iniciada (`dev`), sin fallos *(la ejecuta la persona; el agente no la acredita)*.
- [x] `git diff develop -- src/main/java/com/icesi/controller/mvc src/main/resources/templates` vacío (las pruebas de seguridad y del MVC siguen en verde).
- [x] Los métodos existentes de los repositorios no cambiaron (`git diff` solo muestra líneas agregadas en los cinco repositorios existentes que se tocaron) y las pruebas de `transactions` y `savings-plans` siguen en verde.
- [x] Toda HU, RN y CA de la spec está cubierta (tabla de trazabilidad del plan §1).
- [x] Estados actualizados: spec, plan y tasks → `Implementado`; `AGENTS.md` al día.
- [x] Propuestos y aplicados con la confirmación de la persona:  hasta que confirme: `architecture.md` (M2 completo, saldo ya no "Pendiente"), `conventions.md` (nota sobre las categorías globales aplicadas en el servicio) y `docs/modelo_datos.md` §M2 (RF13 con recurrentes y presupuestos; unicidad de globales en el servicio).
- [x] Informe `.claude/tasks/accounts-categories-report.md` con la evidencia real de cada tarea.

**Commit:** `chore(accounts-categories): verify feature (accounts-categories T16)` (solo si hubo cambios)
