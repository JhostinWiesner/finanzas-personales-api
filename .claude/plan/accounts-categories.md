# Plan: Cuentas financieras y categorías

| Campo | Valor |
|-------|-------|
| Slug | `accounts-categories` |
| Spec | [`specs/accounts-categories.md`](../specs/accounts-categories.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-accounts-categories` |
| Estado | Implementado |
| Última actualización | 2026-11-07 |

## 1. Resumen y trazabilidad

Tres controladores REST delgados (`account-types`, `accounts`, `categories`) sobre cuatro servicios: tipos de cuenta, cuentas, saldo y categorías. El saldo (`IBalanceService`) no tiene tabla: compone las dos sumas que ya ofrecen `transactions` y `savings-plans` y devuelve el record `AccountBalance` de `service/result`; el controlador de cuentas arma `AccountBalanceResponse`, igual que `DebtBalance`. Los servicios nuevos reutilizan sin cambios `IFinancialAccountRepository.findByIdAndAccessAccount_Id` y `ICategoryRepository.findVisibleById`, que ya usa `TransactionServiceImpl`. Las reglas de "tiene dependientes" (tipo con cuentas, cuenta con historial, categoría en uso) se resuelven con consultas `exists...` nuevas. No hay cambios de seguridad, de entidades ni de tablas.

| HU | Endpoints | Métodos de servicio |
|----|-----------|---------------------|
| HU-01 | E1, E2 | `IFinancialAccountTypeService.findAll`, `findById` |
| HU-02 | E3, E4, E5 | `IFinancialAccountTypeService.create`, `update`, `delete` |
| HU-03 | E6, E7 | `IFinancialAccountService.findAll`, `findById` |
| HU-04 | E8 | `IFinancialAccountService.create` |
| HU-05 | E9, E10 | `IFinancialAccountService.update`, `delete` |
| HU-06 | E11 | `IBalanceService.getBalance` |
| HU-07 | E12, E13 | `ICategoryService.findAll`, `findById` |
| HU-08 | E14, E15, E16 | `ICategoryService.create`, `update`, `delete` (categorías propias) |
| HU-09 | E14, E15, E16 | Los mismos métodos, con `admin = true` y categorías globales |

## 2. Contrato de la API

Base: `/finanzas-personales/rest`. Todos los endpoints responden además `401` sin token válido y `403` si falta el permiso.

| # | Verbo y ruta | Permiso | Request | Response | Éxito | Otros errores |
|---|--------------|---------|---------|----------|-------|---------------|
| E1 | `GET /account-types` | `hasAuthority('FINANCE_READ')` | — | `List<AccountTypeResponse>` | 200 | — |
| E2 | `GET /account-types/{id}` | `hasAuthority('FINANCE_READ')` | — | `AccountTypeResponse` | 200 | 404 |
| E3 | `POST /account-types` | `hasRole('ADMIN')` | `AccountTypeRequest` | `AccountTypeResponse` | 201 + `Location` | 400, 409 |
| E4 | `PUT /account-types/{id}` | `hasRole('ADMIN')` | `AccountTypeRequest` | `AccountTypeResponse` | 200 | 400, 404, 409 |
| E5 | `DELETE /account-types/{id}` | `hasRole('ADMIN')` | — | — | 204 | 404, 409 |
| E6 | `GET /accounts?status` | `hasAuthority('FINANCE_READ')` | — | `List<FinancialAccountResponse>` | 200 | 400 |
| E7 | `GET /accounts/{id}` | `hasAuthority('FINANCE_READ')` | — | `FinancialAccountResponse` | 200 | 404 |
| E8 | `POST /accounts` | `hasAuthority('FINANCE_WRITE')` | `FinancialAccountRequest` | `FinancialAccountResponse` | 201 + `Location` | 400, 404 |
| E9 | `PUT /accounts/{id}` | `hasAuthority('FINANCE_WRITE')` | `FinancialAccountUpdateRequest` | `FinancialAccountResponse` | 200 | 400, 404 |
| E10 | `DELETE /accounts/{id}` | `hasAuthority('FINANCE_WRITE')` | — | — | 204 | 404, 409 |
| E11 | `GET /accounts/{id}/balance` | `hasAuthority('FINANCE_READ')` | — | `AccountBalanceResponse` | 200 | 404 |
| E12 | `GET /categories?type` | `hasAuthority('FINANCE_READ')` | — | `List<CategoryResponse>` | 200 | 400 |
| E13 | `GET /categories/{id}` | `hasAuthority('FINANCE_READ')` | — | `CategoryResponse` | 200 | 404 |
| E14 | `POST /categories` | `hasAuthority('FINANCE_WRITE')` (+ rol ADMIN en el servicio si `global: true`) | `CategoryRequest` | `CategoryResponse` | 201 + `Location` | 400, 403, 409 |
| E15 | `PUT /categories/{id}` | `hasAuthority('FINANCE_WRITE')` (+ rol ADMIN en el servicio si la categoría es global) | `CategoryUpdateRequest` | `CategoryResponse` | 200 | 400, 403, 404, 409 |
| E16 | `DELETE /categories/{id}` | `hasAuthority('FINANCE_WRITE')` (+ rol ADMIN en el servicio si la categoría es global) | — | — | 204 | 403, 404, 409 |

Notas:

- E1, E6 y E12 devuelven la lista ordenada por `name` ascendente, sin paginación. `status` admite `A` o `R`; `type` admite `I` o `G`. Otro valor responde `400`.
- E4 (renombrar) solo cambia el nombre; las cuentas del tipo siguen asociadas.
- E9 no recibe `initialBalance`: un campo desconocido en el JSON se ignora (CA-62).
- E14: `global` es opcional y por defecto `false`. `global: true` sin el rol ADMIN responde `403` (CA-65). En E15 y E16 la propiedad de la categoría la decide su propietario, no un campo del request: una global exige rol ADMIN (`403` si falta), una propia solo la cambia su dueño, y la propia de otro usuario responde `404` para todos, también para un ADMIN (RN-17).
- Orden de las validaciones de E15 y E16: 404 (no visible) → 403 (global sin rol ADMIN) → 409 (en uso) → 409 (nombre duplicado, solo E15).
- El ADMIN usa `FINANCE_WRITE` en E14–E16 porque el rol ADMIN tiene todos los permisos (`data.sql`); la regla de "solo ADMIN para globales" se aplica en el servicio, porque el mismo endpoint sirve para propias y globales.

Ejemplo de E8, `POST /accounts`:

```json
{ "accountTypeId": 3, "name": "Nequi Ahorro", "initialBalance": 200000.00 }
```

```json
{
  "id": 7, "name": "Nequi Ahorro", "initialBalance": 200000.00, "status": "A",
  "accountTypeId": 3, "accountTypeName": "Billetera Digital"
}
```

Ejemplo de E11, `GET /accounts/7/balance`:

```json
{
  "accountId": 7, "initialBalance": 200000.00, "transactionsNet": -35000.00,
  "activeContributions": 50000.00, "currentBalance": 115000.00
}
```

Ejemplo de E14 con una global (ADMIN):

```json
{ "name": "Salud", "type": "G", "global": true }
```

```json
{ "id": 6, "name": "Salud", "type": "G", "global": true }
```

## 3. DTOs (`dto/request`, `dto/response`)

Mensajes de validación en español.

```java
public record AccountTypeRequest(
        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 50, message = "El nombre admite máximo 50 caracteres.") String name) {}

public record FinancialAccountRequest(
        @NotNull(message = "El tipo de cuenta es obligatorio.") Long accountTypeId,
        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 100, message = "El nombre admite máximo 100 caracteres.") String name,
        @NotNull(message = "El saldo inicial es obligatorio.")
        @PositiveOrZero(message = "El saldo inicial no puede ser negativo.")
        @Digits(integer = 12, fraction = 2, message = "El saldo inicial admite máximo 12 enteros y 2 decimales.")
        BigDecimal initialBalance) {}

public record FinancialAccountUpdateRequest(
        @NotNull(message = "El tipo de cuenta es obligatorio.") Long accountTypeId,
        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 100, message = "El nombre admite máximo 100 caracteres.") String name,
        @NotBlank(message = "El estado es obligatorio.")
        @Pattern(regexp = "A|R", message = "El estado debe ser A o R.") String status) {}

public record CategoryRequest(
        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 100, message = "El nombre admite máximo 100 caracteres.") String name,
        @NotBlank(message = "El tipo es obligatorio.")
        @Pattern(regexp = "I|G", message = "El tipo debe ser I o G.") String type,
        Boolean global) {}

public record CategoryUpdateRequest(
        @NotBlank(message = "El nombre es obligatorio.")
        @Size(max = 100, message = "El nombre admite máximo 100 caracteres.") String name,
        @NotBlank(message = "El tipo es obligatorio.")
        @Pattern(regexp = "I|G", message = "El tipo debe ser I o G.") String type) {}
```

`FinancialAccountUpdateRequest` y `CategoryUpdateRequest` existen porque los campos editables difieren (`conventions.md` §DTOs): la cuenta no recibe `initialBalance` y la categoría no recibe `global` (su propietario no cambia, spec §8).

```java
public record AccountTypeResponse(Long id, String name) {}

public record FinancialAccountResponse(Long id, String name, BigDecimal initialBalance, Character status,
                                       Long accountTypeId, String accountTypeName) {}

public record AccountBalanceResponse(Long accountId, BigDecimal initialBalance, BigDecimal transactionsNet,
                                     BigDecimal activeContributions, BigDecimal currentBalance) {}

public record CategoryResponse(Long id, String name, Character type, boolean global) {}
```

Resultado interno (`service/result`):

```java
public record AccountBalance(Long accountId, BigDecimal initialBalance, BigDecimal transactionsNet,
                             BigDecimal activeContributions, BigDecimal currentBalance) {}
```

Los responses usan `Character` para `status` y `type` (como `TransactionResponse.categoryType`).

## 4. Mappers (`mapper`)

Todos con `@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)`, como `TransactionMapper`.

| Mapper | Método | Notas de `@Mapping` |
|--------|--------|---------------------|
| `AccountTypeMapper` | `entityToDto` | Directo (`id`, `name`). |
| | `dtoToEntity(AccountTypeRequest)` | Ignora `id` y `financialAccounts`. |
| `FinancialAccountMapper` | `entityToDto` | `financialAccountType.id → accountTypeId`, `financialAccountType.name → accountTypeName`. |
| | `dtoToEntity(FinancialAccountRequest)` | Ignora `id`, `accessAccount`, `financialAccountType`, `status` (la fija el servicio en `A`), `transactions`, `recurringTransactions`, `planContributions`. |
| | `dtoToEntity(FinancialAccountUpdateRequest)` | Igual, ignora además `initialBalance` y no ignora `status`. |
| `CategoryMapper` | `entityToDto` | `global` = `accessAccount == null` (`expression = "java(category.getAccessAccount() == null)"`; es una derivación de presentación, no una regla). |
| | `dtoToEntity(CategoryRequest)` | Ignora `id`, `accessAccount`, `transactions`, `recurringTransactions`, `budgets`. `global` no está en la entidad: lo lee el controlador. |
| | `dtoToEntity(CategoryUpdateRequest)` | Mismos ignorados. |

`status` y `type` llegan como `String` y la entidad usa `Character`; MapStruct convierte `String → Character` tomando el primer carácter (los `@Pattern` garantizan un solo carácter). Verificarlo en la prueba del mapper.

## 5. Repositorios

Solo se agregan métodos; no se modifica ninguno existente (`findByIdAndAccessAccount_Id` y `findVisibleById` se reutilizan tal cual).

```java
// IFinancialAccountTypeRepository
boolean existsByNameIgnoreCase(String name);
boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

// IFinancialAccountRepository
@EntityGraph(attributePaths = "financialAccountType")
List<FinancialAccount> findByAccessAccount_IdOrderByNameAsc(Long accessAccountId);

@EntityGraph(attributePaths = "financialAccountType")
List<FinancialAccount> findByAccessAccount_IdAndStatusOrderByNameAsc(Long accessAccountId, Character status);

boolean existsByFinancialAccountType_Id(Long accountTypeId);

// ICategoryRepository
@Query("""
        SELECT c FROM Category c
        WHERE c.accessAccount IS NULL OR c.accessAccount.id = :accessAccountId
        ORDER BY c.name
        """)
List<Category> findVisible(@Param("accessAccountId") Long accessAccountId);

@Query("""
        SELECT c FROM Category c
        WHERE (c.accessAccount IS NULL OR c.accessAccount.id = :accessAccountId) AND c.type = :type
        ORDER BY c.name
        """)
List<Category> findVisibleByType(@Param("accessAccountId") Long accessAccountId, @Param("type") Character type);

boolean existsByAccessAccountIsNullAndNameIgnoreCase(String name);
boolean existsByAccessAccountIsNullAndNameIgnoreCaseAndIdNot(String name, Long id);
boolean existsByAccessAccount_IdAndNameIgnoreCase(Long accessAccountId, String name);
boolean existsByAccessAccount_IdAndNameIgnoreCaseAndIdNot(Long accessAccountId, String name, Long id);

// ITransactionRepository
boolean existsByFinancialAccount_Id(Long financialAccountId);
boolean existsByCategory_Id(Long categoryId);

// IRecurringTransactionRepository
boolean existsByFinancialAccount_Id(Long financialAccountId);
boolean existsByCategory_Id(Long categoryId);

// IPlanContributionRepository (cualquier estado, 'A' o 'R')
boolean existsByFinancialAccount_Id(Long financialAccountId);

// IBudgetRepository
boolean existsByCategory_Id(Long categoryId);
```

Decisiones:

- Dos consultas (`findVisible`, `findVisibleByType`) en vez de una con `(:type IS NULL OR ...)`: evita problemas de tipado de parámetros nulos en PostgreSQL.
- El saldo no agrega consultas: usa `ITransactionRepository.sumSignedAmountByAccount` e `IPlanContributionRepository.sumActiveContributionsByAccount`, que ya devuelven `COALESCE(SUM(...), 0)`.
- Las comparaciones `IgnoreCase` generan `upper(...)`. Los servicios guardan el nombre ya recortado (`trim`), así que "ignorar espacios en los extremos" (RN-23) se cumple al normalizar antes de comparar y de guardar.

## 6. Servicios

Todos: `@Service @RequiredArgsConstructor @Transactional(readOnly = true)`; los métodos que escriben llevan `@Transactional`. Interfaz en `service`, implementación en `service/impl`.

### `IFinancialAccountTypeService`

```java
List<FinancialAccountType> findAll();
FinancialAccountType findById(Long id);
FinancialAccountType create(FinancialAccountType type);
FinancialAccountType update(Long id, FinancialAccountType changes);
void delete(Long id);
```

| Método | Reglas | Validaciones y excepciones | Tx |
|--------|--------|----------------------------|----|
| `findAll` | RN-03 | `findAll(Sort.by("name"))` | readOnly |
| `findById` | RN-03 | Inexistente → `EntityNotFoundException` (CA-03) | readOnly |
| `create` | RN-04, RN-23 | Recorta el nombre; `existsByNameIgnoreCase` → `ConflictException` (CA-08) | `@Transactional` |
| `update` | RN-04, RN-23 | `findById`; `existsByNameIgnoreCaseAndIdNot` → `ConflictException`; copia el nombre | `@Transactional` |
| `delete` | RN-05 | `findById`; `IFinancialAccountRepository.existsByFinancialAccountType_Id` → `ConflictException("No se puede eliminar un tipo de cuenta con cuentas asociadas.")` (CA-11) | `@Transactional` |

No recibe `accessAccountId`: el catálogo es global (RN-03). La restricción de ADMIN va en `@PreAuthorize`.

### `IFinancialAccountService`

```java
List<FinancialAccount> findAll(Long accessAccountId, Character status);
FinancialAccount findById(Long accessAccountId, Long id);
FinancialAccount create(Long accessAccountId, FinancialAccount account, Long accountTypeId);
FinancialAccount update(Long accessAccountId, Long id, FinancialAccount changes, Long accountTypeId);
void delete(Long accessAccountId, Long id);
```

| Método | Reglas | Validaciones y excepciones | Tx |
|--------|--------|----------------------------|----|
| `findAll` | RN-01 | `status` nulo → todas; `A` o `R` → filtra; otro valor → `ValidationException` (CA-15) | readOnly |
| `findById` | RN-01 | `findByIdAndAccessAccount_Id`; si no → `EntityNotFoundException` (CA-17) | readOnly |
| `create` | RN-01, RN-06, RN-20 | Tipo inexistente → `EntityNotFoundException` (CA-23); propietario con `IAccessAccountRepository.findById` (como `DebtServiceImpl`); recorta el nombre; `status = 'A'`; guarda | `@Transactional` |
| `update` | RN-01, RN-06, RN-20, RN-21 | `findById`; tipo inexistente → `EntityNotFoundException` (CA-28); copia `name`, `financialAccountType` y `status`; **nunca** toca `initialBalance` (CA-26). Permite editar una archivada | `@Transactional` |
| `delete` | RN-22 | `findById`; si `ITransactionRepository.existsByFinancialAccount_Id` o `IRecurringTransactionRepository.existsByFinancialAccount_Id` o `IPlanContributionRepository.existsByFinancialAccount_Id` → `ConflictException("No se puede eliminar una cuenta con movimientos, recurrentes o aportes. Archívela en su lugar.")` (CA-61); si no, borra (CA-30) | `@Transactional` |

Una carrera entre `delete` y la creación de un movimiento la cierra la FK de la base: `DataIntegrityViolationException` → `409` (ya mapeada en `RestExceptionHandler`).

### `IBalanceService`

```java
AccountBalance getBalance(Long accessAccountId, Long accountId);
```

| Método | Reglas | Validaciones y excepciones | Tx |
|--------|--------|----------------------------|----|
| `getBalance` | RN-01, RN-08, RN-09, RN-10 | `IFinancialAccountRepository.findByIdAndAccessAccount_Id` (ajena o inexistente → `EntityNotFoundException`, CA-39); `transactionsNet = ITransactionRepository.sumSignedAmountByAccount(id)`; `activeContributions = IPlanContributionRepository.sumActiveContributionsByAccount(id)`; `currentBalance = initialBalance + transactionsNet − activeContributions`. Los tres valores se normalizan con `setScale(2)`. Una cuenta archivada se consulta igual (CA-37) | readOnly |

Es el único lugar donde existe la fórmula (`conventions.md` §Código Java). Las tres lecturas ocurren en una sola transacción de solo lectura.

### `ICategoryService`

```java
List<Category> findAll(Long accessAccountId, Character type);
Category findById(Long accessAccountId, Long id);
Category create(Long accessAccountId, boolean admin, boolean global, Category category);
Category update(Long accessAccountId, boolean admin, Long id, Category changes);
void delete(Long accessAccountId, boolean admin, Long id);
```

`admin` lo calcula el controlador a partir de las autoridades del `SecurityUser` (`ROLE_ADMIN`). El servicio no lee el contexto de seguridad, así se prueba con Mockito.

| Método | Reglas | Validaciones y excepciones | Tx |
|--------|--------|----------------------------|----|
| `findAll` | RN-11 | `type` nulo → `findVisible`; `I` o `G` → `findVisibleByType`; otro valor → `ValidationException` (CA-42) | readOnly |
| `findById` | RN-11, RN-17 | `findVisibleById`; si no → `EntityNotFoundException` (CA-44) | readOnly |
| `create` | RN-12, RN-13, RN-15, RN-16, RN-19, RN-23 | `global && !admin` → `AccessDeniedException` (CA-65). Recorta el nombre. Si es global: `existsByAccessAccountIsNullAndNameIgnoreCase` → `ConflictException` (CA-56) y `accessAccount = null`. Si es propia: `existsByAccessAccount_IdAndNameIgnoreCase` o `existsByAccessAccountIsNullAndNameIgnoreCase` → `ConflictException` (CA-48, CA-63); propietario = el usuario (CA-46). Una global no se compara con las propias de nadie (CA-64) | `@Transactional` |
| `update` | RN-13, RN-14, RN-15, RN-16, RN-17, RN-23, RN-24 | 1) `findVisibleById` o `EntityNotFoundException`. 2) Si la categoría es global y `!admin` → `AccessDeniedException` (CA-53). 3) `assertNotInUse` → `ConflictException` (CA-51, CA-58). 4) Recorta el nombre; si cambia respecto del actual: global → `...IsNullAndNameIgnoreCaseAndIdNot`; propia → `...Account_IdAndNameIgnoreCaseAndIdNot` y, si el nombre cambia más que en mayúsculas, también contra las globales → `ConflictException`. 5) Copia `name` y `type` | `@Transactional` |
| `delete` | RN-13, RN-14, RN-17 | Pasos 1 a 3 de `update`; borra (CA-50, CA-57) | `@Transactional` |

`assertNotInUse(Long categoryId)` (privado): `ITransactionRepository.existsByCategory_Id` o `IRecurringTransactionRepository.existsByCategory_Id` o `IBudgetRepository.existsByCategory_Id` → `ConflictException("No se puede modificar ni eliminar una categoría con movimientos, recurrentes o presupuestos.")` (RF13). Para una global la consulta no filtra por usuario, así que cuenta los usos de cualquiera (RN-14).

Un ADMIN que llama `update` o `delete` sobre una categoría propia de otro usuario recibe `404`, porque `findVisibleById` no la ve (CA-59, RN-17).

## 7. Seguridad y configuración

Ninguno. `@EnableMethodSecurity` y la cadena `/rest/**` ya existen. `hasRole('ADMIN')` coincide con la autoridad `ROLE_ADMIN` que copia `SecurityUser`. `AccessDeniedException` lanzada desde el servicio ya la traduce `RestExceptionHandler` a `403` (patrón de `SavingsPlanServiceImpl`).

Controladores (`controller/rest`): `AccountTypeRestController` (`/rest/account-types`), `FinancialAccountRestController` (`/rest/accounts`, inyecta también `IBalanceService`) y `CategoryRestController` (`/rest/categories`; calcula `admin` con un método privado `isAdmin(SecurityUser)` que busca `ROLE_ADMIN` en `getAuthorities()` y pasa `Boolean.TRUE.equals(request.global())`). Siguen el estilo de `DebtRestController`: `@AuthenticationPrincipal SecurityUser`, `Location` con `ServletUriComponentsBuilder`, listas con `.stream().map(mapper::entityToDto).toList()`. El de cuentas arma `AccountBalanceResponse` a partir de `AccountBalance`. Sin anotaciones de Swagger (diferidas a `rest-docs`).

## 8. Estrategia de pruebas

**`FinancialAccountTypeServiceImplTest`** (`src/test/java/com/icesi/mocks/`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `findAll` devuelve el catálogo ordenado | CA-01 | lista ordenada por nombre |
| `findById` inexistente | CA-03 | `EntityNotFoundException` |
| `create` válido recorta y guarda | CA-06 | entidad guardada |
| `create` con nombre repetido (otra capitalización) | CA-08, RN-23 | `ConflictException`, no guarda |
| `update` válido cambia el nombre | CA-09 | nombre nuevo |
| `update` con el nombre de otro tipo | CA-08 | `ConflictException` |
| `update` con su propio nombre | RN-04 | no falla (usa `IdNot`) |
| `update` inexistente | CA-12 | `EntityNotFoundException` |
| `delete` sin cuentas | CA-10 | borra |
| `delete` con cuentas | CA-11, RN-05 | `ConflictException`, no borra |
| `delete` inexistente | CA-12 | `EntityNotFoundException` |

**`FinancialAccountServiceImplTest`**

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `findAll` sin filtro, con `A` y con `R` | CA-14, CA-15 | repositorio correcto en cada caso |
| `findAll` con estado `X` | CA-15 | `ValidationException` |
| `findById` propia | CA-16 | cuenta |
| `findById` ajena | CA-17, RN-01 | `EntityNotFoundException` |
| `create` válida | CA-20, RN-20 | propietario = usuario, `status = 'A'` |
| `create` con saldo inicial 0 | CA-21 | guarda |
| `create` con tipo inexistente | CA-23 | `EntityNotFoundException`, no guarda |
| `update` copia nombre, tipo y estado | CA-25, RN-21 | campos nuevos |
| `update` no cambia `initialBalance` aunque la entidad de cambios lo traiga | CA-26, CA-62, RN-06 | saldo inicial original |
| `update` archiva y reactiva; edita una archivada | CA-25, RN-20 | estado `R` / `A` |
| `update` con tipo inexistente | CA-28 | `EntityNotFoundException`, cuenta intacta |
| `update` y `delete` de cuenta ajena | CA-29 | `EntityNotFoundException` |
| `delete` sin historial | CA-30, RN-22 | borra |
| `delete` con movimientos / con recurrentes / con aportes (tres casos) | CA-61, RN-22 | `ConflictException`, no borra |

**`BalanceServiceImplTest`**

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Saldo con inicial, neto positivo y aportes | CA-32, RN-09 | `current = inicial + neto − aportes`, con los cuatro valores |
| Cuenta sin movimientos ni aportes | CA-33 | neto y aportes `0.00`, saldo = inicial |
| Neto negativo y aportes que superan lo disponible | CA-34 | saldo negativo devuelto tal cual |
| Cuenta archivada | CA-37, RN-08 | calcula |
| Cuenta ajena o inexistente | CA-39, RN-01 | `EntityNotFoundException`, no consulta las sumas |
| Escala 2 en todos los valores | RN-09 | `setScale(2)` aplicado |

**`CategoryServiceImplTest`**

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `findAll` sin tipo, con `I`, con `G` | CA-41, CA-42 | repositorio correcto |
| `findAll` con tipo `X` | CA-42 | `ValidationException` |
| `findById` global, propia, de otro usuario | CA-43, CA-44, RN-17 | categoría / `EntityNotFoundException` |
| `create` propia válida | CA-46 | propietario = usuario |
| `create` propia con nombre repetido entre las propias (mayúsculas distintas) | CA-48, CA-63 | `ConflictException` |
| `create` propia con el nombre de una global | CA-63, RN-15 | `ConflictException` |
| `create` global por ADMIN | CA-55 | `accessAccount = null` |
| `create` global sin ADMIN | CA-65 | `AccessDeniedException`, no guarda |
| `create` global con nombre repetido entre globales | CA-56, RN-16 | `ConflictException` |
| `create` global cuyo nombre ya es propio de un usuario | CA-64 | guarda |
| Cuenta con ambos roles: `global` falso → propia, verdadero → global | CA-66, RN-19 | según el campo |
| `update` propia sin usos: nombre y tipo | CA-49, RN-24 | cambia |
| `update` propia con usos (movimientos, recurrentes, presupuestos; tres casos) | CA-51, RN-14 | `ConflictException` |
| `update` con nombre repetido | CA-48 | `ConflictException` |
| `update` conservando su nombre aunque exista una global igual | CA-63 (borde) | no falla |
| `update` global por USER | CA-53, RN-13 | `AccessDeniedException` |
| `update` global por ADMIN sin usos / con usos de cualquier usuario | CA-57, CA-58 | cambia / `ConflictException` |
| `update` propia de otro usuario, incluso por ADMIN | CA-52, CA-59, RN-17 | `EntityNotFoundException` |
| `delete` propia sin usos / con usos | CA-50, CA-51 | borra / `ConflictException` |
| `delete` global por USER / ADMIN | CA-53, CA-57 | `AccessDeniedException` / borra |
| `delete` ajena | CA-52 | `EntityNotFoundException` |

**Mappers** (`src/test/java/com/icesi/mapper/`): `AccountTypeMapperTest`, `FinancialAccountMapperTest` (aplanado del tipo, conversión `String → Character`, `initialBalance` ignorado en el update, `status` ignorado en el create) y `CategoryMapperTest` (`global` verdadero con propietario nulo, falso con propietario, conversión de `type`).

**Repositorio** (`src/test/java/com/icesi/repository/`, `@DataJpaTest` como `TransactionRepositoryTest`): `FinancialAccountRepositoryTest` (listados por propietario y estado, `existsByFinancialAccountType_Id`), `FinancialAccountTypeRepositoryTest` (`existsByNameIgnoreCase` con y sin `IdNot`), `CategoryRepositoryTest` (`findVisible` y `findVisibleByType` con globales, propias y ajenas; los cuatro `exists...Name...`, incluida la comparación con propietario nulo) y pruebas de los `exists...` nuevos de `ITransactionRepository`, `IRecurringTransactionRepository`, `IPlanContributionRepository` e `IBudgetRepository` (aporte retirado `R` también cuenta).

**Controladores** (`src/test/java/com/icesi/controller/rest/`, MockMvc con JWT real como los existentes): `AccountTypeRestControllerTest`, `FinancialAccountRestControllerTest` y `CategoryRestControllerTest`. Por endpoint: éxito con su código y `Location`; `400` con `errors` por campo (CA-07, CA-22, CA-47); `401` sin token (CA-04, CA-18, CA-45); `403` con un USER en E3–E5 (CA-13) y sin `FINANCE_READ` / `FINANCE_WRITE`; `404` y `409` propagados del servicio; E11 devuelve los cinco campos del response; E14 con ADMIN y `global: true` responde `global: true`, y con USER responde `403`. Para el caso "sin permiso" se usa un `SecurityUser` sin los permisos, como en las pruebas de `transactions`.

## 9. Datos falsos

**Fixtures de prueba:** métodos de apoyo reutilizables en las pruebas de servicio (sin clase compartida nueva): `buildAccount(id, ownerId, type, initialBalance, status)`, `buildType(id, name)`, `buildCategory(id, ownerId|null, name, type)`. Usuario autenticado de las pruebas: `TestAccounts.activeUser()` (id 2); otro usuario: id 3.

**`data.sql` (dev):** no se agrega nada. Los recursos que necesita Postman se crean en la propia colección. Para los casos de "recurso de otro usuario" se usan los datos que ya existen en la semilla:

| Variable de colección | Valor inicial | Qué es |
|-----------------------|---------------|--------|
| `accountIdOtroUsuario` | `3` | "Cuenta Ahorros Bancolombia", de `mateo.rios` |
| `categoryIdOtroUsuario` | `5` | "Suscripciones Streaming", propia de `mateo.rios` |
| `seedGlobalCategoryId` | `1` | "Alimentación" (global) |

Verificar los ids contra `data.sql` al implementar (la numeración depende del orden de los `INSERT`).

## 10. Postman (carpeta `1 - Cuentas y categorías` con `Casos felices` y `Casos de error`)

Todas las rutas completas con `{{baseUrl}}`; cada request lleva su `Authorization`. Los recursos creados se eliminan al final, en el orden inverso al de creación.

**Casos felices**

| Orden | Request | Variables que usa / guarda | Tests |
|-------|---------|----------------------------|-------|
| 1 | `POST /rest/account-types` (`tokenAdmin`) `{"name":"Postman Tipo"}` | guarda `accountTypeId` | 201, `Location`, `name` igual |
| 2 | `GET /rest/account-types` (`tokenUser`) | usa `accountTypeId` | 200, lista contiene el tipo |
| 3 | `GET /rest/account-types/{{accountTypeId}}` (`tokenUser`) | — | 200, `id` igual |
| 4 | `PUT /rest/account-types/{{accountTypeId}}` (`tokenAdmin`) | — | 200, nombre nuevo |
| 5 | `POST /rest/accounts` (`tokenUser`) `initialBalance` 100000 | usa `accountTypeId`; guarda `accountId` | 201, `status` = `A`, `accountTypeName` presente |
| 6 | `GET /rest/accounts` y `GET /rest/accounts?status=A` | — | 200, contiene `accountId` |
| 7 | `GET /rest/accounts/{{accountId}}` | — | 200, campos iguales |
| 8 | `PUT /rest/accounts/{{accountId}}` (nombre nuevo; cualquier `initialBalance` extra en el body) | — | 200, nombre nuevo, `initialBalance` sigue en 100000 |
| 9 | `GET /rest/accounts/{{accountId}}/balance` | — | 200, `currentBalance` = 100000, neto 0, aportes 0 |
| 10 | `POST /rest/categories` (`tokenUser`) `{"name":"Postman Cat","type":"I"}` | guarda `categoryId` | 201, `global` = false |
| 11 | `POST /rest/transactions` ingreso 50000 con `categoryId` y `accountId` | guarda `transactionId` | 201 |
| 12 | `POST /rest/transactions` gasto 20000 con `seedGlobalCategoryId` (Alimentación) | guarda `transactionId2` | 201 |
| 13 | `GET /rest/accounts/{{accountId}}/balance` | — | 200, neto 30000, `currentBalance` = 130000 |
| 14 | `GET /rest/categories` y `GET /rest/categories?type=I` | — | 200, incluye globales y la propia; el filtro solo trae `I` |
| 15 | `GET /rest/categories/{{categoryId}}` | — | 200 |
| 16 | `POST /rest/categories` (`tokenAdmin`) `{"name":"Postman Global","type":"G","global":true}` | guarda `newGlobalCategoryId` | 201, `global` = true |
| 17 | `GET /rest/categories/{{newGlobalCategoryId}}` (`tokenUser`) | — | 200, `global` = true |
| 18 | `PUT /rest/categories/{{newGlobalCategoryId}}` (`tokenAdmin`) nombre nuevo | — | 200 |
| 19 | `DELETE /rest/categories/{{newGlobalCategoryId}}` (`tokenAdmin`) | — | 204 |
| 20 | Limpieza: `DELETE` de `transactionId` y `transactionId2`, luego `PUT /rest/categories/{{categoryId}}` (nombre y tipo nuevos, ya sin usos) y `DELETE` de `categoryId` | — | 200 / 204 |
| 21 | `DELETE /rest/accounts/{{accountId}}` (sin historial tras la limpieza) | — | 204 |
| 22 | `DELETE /rest/account-types/{{accountTypeId}}` (`tokenAdmin`, sin cuentas) | — | 204 |

**Casos de error**

| Request | Tests |
|---------|-------|
| `GET /rest/accounts` sin token | 401 |
| `GET /rest/categories` con token inválido | 401 |
| `POST /rest/account-types` con `tokenUser` | 403 |
| `PUT` / `DELETE /rest/account-types/{id}` con `tokenUser` | 403 |
| `POST /rest/account-types` con nombre en blanco | 400, `errors.name` |
| `POST /rest/account-types` con un nombre ya existente (otra capitalización) | 409 |
| `DELETE /rest/account-types/{id}` de un tipo con cuentas (se crea tipo + cuenta, se intenta, se limpia) | 409 |
| `GET /rest/account-types/999999` | 404 |
| `POST /rest/accounts` con saldo negativo y con 3 decimales | 400, `errors.initialBalance` |
| `POST /rest/accounts` con `accountTypeId` inexistente | 404 |
| `GET /rest/accounts/{{accountIdOtroUsuario}}` | 404 |
| `PUT` / `DELETE /rest/accounts/{{accountIdOtroUsuario}}` | 404 |
| `GET /rest/accounts/{{accountIdOtroUsuario}}/balance` | 404 |
| `DELETE /rest/accounts/{id}` de una cuenta con un movimiento (se crea cuenta + movimiento, se intenta, se limpia) | 409 |
| `GET /rest/accounts?status=X` | 400 |
| `POST /rest/categories` con `type` = `X` | 400, `errors.type` |
| `POST /rest/categories` con el nombre de una propia suya existente (otra capitalización) | 409 |
| `POST /rest/categories` propia con el nombre de la global "Alimentación" | 409 |
| `POST /rest/categories` con `global: true` y `tokenUser` | 403 |
| `POST /rest/categories` global con un nombre global repetido (`tokenAdmin`) | 409 |
| `PUT` / `DELETE /rest/categories/{{seedGlobalCategoryId}}` con `tokenUser` | 403 |
| `GET /rest/categories/{{categoryIdOtroUsuario}}` | 404 |
| `PUT` / `DELETE /rest/categories/{{categoryIdOtroUsuario}}` con `tokenUser` y con `tokenAdmin` | 404 |
| `PUT` / `DELETE` de una propia con un movimiento (se crea categoría + movimiento, se intenta, se limpia) | 409 |

## 11. Riesgos y decisiones

- **`accountId` en `AccountBalance`** — la spec lista cuatro campos; se agrega `accountId` como en `DebtBalance(debtId, ...)`, para que el response identifique la cuenta. Si se prefiere exactamente lo de la spec, se quita sin afectar nada más.
- **Cuatro servicios y no uno** — `IBalanceService` queda aparte porque `conventions.md` exige pedirle el saldo a un único servicio; el de cuentas no reimplementa la fórmula. Se descartó un solo `IFinancialAccountService.getBalance` para que `budgets` y `reports` dependan de una interfaz pequeña.
- **`admin` como parámetro booleano del servicio** — alternativa descartada: leer `SecurityContextHolder` dentro del servicio (acopla la lógica al contexto web y dificulta las pruebas con Mockito).
- **403 para global sin rol ADMIN lanzado desde el servicio** — el mismo `POST` sirve a propias y globales, así que `@PreAuthorize` no puede decidir; se usa `AccessDeniedException`, como `SavingsPlanServiceImpl`. `conventions.md` §Autorización dice `hasRole('ADMIN')` para categorías globales: se cumple en el servicio. Propuesta de cambio: agregar una nota a esa fila ("la regla se aplica en el servicio porque comparte endpoint con las propias").
- **Borde de renombrar con colisión previa** — por CA-64, una global nueva puede coincidir con la propia de alguien. Para que esa persona no quede bloqueada, `update` compara contra las globales solo si el nombre cambia más que en mayúsculas.
- **Globales duplicadas por carrera** — la restricción única no cubre los `NULL`, así que dos `POST` simultáneos de un ADMIN con el mismo nombre global podrían pasar la validación. Se acepta: solo lo hace un ADMIN y no hay restricción de base de datos que lo impida sin cambiar el modelo.
- **Orden de listados** — `name` ascendente; la spec no define orden, es una decisión del plan y no una regla.
- **Cuenta con aportes retirados** — `existsByFinancialAccount_Id` en `plan_contributions` no filtra por estado: un aporte `R` conserva la FK y la base impediría el borrado, así que se informa con `409` y no con una falla de integridad.
- **Memoria desactualizada tras implementar** — `architecture.md`: marcar M2 como completo en las tablas de capas y en "Datos calculados" (saldo ya no es "Pendiente"); `conventions.md`: la nota de arriba. Se proponen al cerrar el feature (`sdd-implement`); no se aplican ahora. `docs/modelo_datos.md` §M2 (RF13 con recurrentes y presupuestos; unicidad de globales en el servicio) también queda pendiente de confirmación.
