# Plan: Revisión de cuentas — saldo consolidado y catálogos de moneda y programa académico

| Campo | Valor |
|-------|-------|
| Slug | `review-accounts` |
| Spec | [`specs/review-accounts.md`](../specs/review-accounts.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-review-accounts` |
| Estado | Implementado |
| Última actualización | 2026-11-09 |

## 1. Resumen y trazabilidad

Tres piezas pequeñas sobre lo que ya existe, sin tablas ni columnas nuevas y sin cambios de seguridad:

1. **Consolidado:** `IBalanceService` gana `getConsolidatedBalance`, que lista las cuentas activas del usuario (nueva consulta derivada, ordenada por id) y llama a `getBalance` por cada una; no se reimplementa la fórmula. El endpoint va en `FinancialAccountRestController`, que ya tiene `IBalanceService`.
2. **Monedas:** `ICurrencyService` gana `create`, `update` y `delete`; `PublicCatalogRestController` gana la lectura por código; un controlador nuevo (`CurrencyRestController`, `/rest/currencies`) concentra la escritura ADMIN.
3. **Programas académicos:** igual que las monedas, con `IAcademicProgramService` y `AcademicProgramRestController` (`/rest/academic-programs`).

La dependencia de «en uso» se resuelve con dos consultas `exists...` nuevas en `IUserSettingsRepository` (no se cargan listas para saber si hay filas).

| HU | Endpoints | Métodos de servicio |
|----|-----------|---------------------|
| HU-01 | E1 `GET /rest/accounts/balance` | `IBalanceService.getConsolidatedBalance` (reutiliza `getBalance`) |
| HU-02 | `GET /rest/public/currencies` (existe), E2 `GET /rest/public/currencies/{code}` | `ICurrencyService.findAll` (existe), `findByCode` (existe) |
| HU-03 | E3 `POST /rest/currencies`, E4 `PUT /rest/currencies/{code}`, E5 `DELETE /rest/currencies/{code}` | `ICurrencyService.create`, `update`, `delete` |
| HU-04 | `GET /rest/public/academic-programs` (existe), E6 `GET /rest/public/academic-programs/{id}` | `IAcademicProgramService.findAll` (existe), `findById` (existe) |
| HU-05 | E7 `POST /rest/academic-programs`, E8 `PUT /rest/academic-programs/{id}`, E9 `DELETE /rest/academic-programs/{id}` | `IAcademicProgramService.create`, `update`, `delete` |

## 2. Contrato de la API

Base: `/finanzas-personales`. Los errores usan `ProblemDetail` (§Errores de `conventions.md`).

| # | Verbo y ruta | Permiso | Request | Response | Éxito | Errores |
|---|--------------|---------|---------|----------|-------|---------|
| E1 | `GET /rest/accounts/balance` | `hasAuthority('FINANCE_READ')` | — | `ConsolidatedBalanceResponse` | 200 | 401, 403 |
| E2 | `GET /rest/public/currencies/{code}` | público | — | `CurrencyResponse` | 200 | 404 |
| E3 | `POST /rest/currencies` | `hasRole('ADMIN')` | `CurrencyRequest` | `CurrencyResponse` | 201 + `Location` (`/rest/currencies/{code}`) | 400, 401, 403, 409 |
| E4 | `PUT /rest/currencies/{code}` | `hasRole('ADMIN')` | `CurrencyUpdateRequest` | `CurrencyResponse` | 200 | 400, 401, 403, 404 |
| E5 | `DELETE /rest/currencies/{code}` | `hasRole('ADMIN')` | — | — | 204 | 401, 403, 404, 409 |
| E6 | `GET /rest/public/academic-programs/{id}` | público | — | `AcademicProgramResponse` | 200 | 404 |
| E7 | `POST /rest/academic-programs` | `hasRole('ADMIN')` | `AcademicProgramRequest` | `AcademicProgramResponse` | 201 + `Location` | 400, 401, 403, 409 |
| E8 | `PUT /rest/academic-programs/{id}` | `hasRole('ADMIN')` | `AcademicProgramRequest` | `AcademicProgramResponse` | 200 | 400, 401, 403, 404, 409 |
| E9 | `DELETE /rest/academic-programs/{id}` | `hasRole('ADMIN')` | — | — | 204 | 401, 403, 404, 409 |

Notas del contrato:

- **E1 y `/{id}`:** Spring MVC prefiere el patrón literal `/balance` sobre `/{id}`, así que no hay choque. Se comprueba con una prueba de controlador (CA-06) y en Postman. `GET /rest/accounts/{id}` conserva su comportamiento.
- **E2 y E6** viven en `PublicCatalogRestController` (ya bajo `/rest/public`, un solo `permitAll`). Un `code` mal formado cae en `findByCode`, que lo pasa a mayúsculas y no lo encuentra → `404` (C-02). Un id no numérico en E6 responde `400` por tipo incorrecto (comportamiento ya existente de `MethodArgumentTypeMismatchException`).
- **E4:** el `code` sale solo de la ruta; si el JSON trae uno, Jackson lo ignora porque el record no lo declara (Boot no falla con propiedades desconocidas; ya se comprueba así con `initialBalance` en la carpeta 1) (C-03).
- **E3/E7:** no hay `GET` en `/rest/currencies` ni `/rest/academic-programs`; la lectura es solo la pública. Cualquier `GET` ahí responde `405`, por defecto de Spring.
- **E5:** `COP` o moneda usada → `409`; **E9:** programa asignado → `409`. Mensajes en español (ver §6).

Ejemplo de E1:

```json
{
  "totalBalance": 230000.00,
  "accounts": [
    { "accountId": 1, "initialBalance": 100000.00, "transactionsNet": 30000.00, "activeContributions": 0.00, "currentBalance": 130000.00 },
    { "accountId": 3, "initialBalance": 100000.00, "transactionsNet": 0.00, "activeContributions": 0.00, "currentBalance": 100000.00 }
  ]
}
```

Ejemplo de E3 (request y response):

```json
{ "code": "gbp", "name": "Libra esterlina", "symbol": "£" }
```
```json
{ "code": "GBP", "name": "Libra esterlina", "symbol": "£" }
```

## 3. DTOs (`dto/request`, `dto/response`)

```java
public record CurrencyRequest(
        @NotBlank(message = "El código de la moneda es obligatorio.")
        @Pattern(regexp = "[A-Za-z]{3}", message = "El código debe tener exactamente 3 letras (A-Z).") String code,
        @NotBlank(message = "El nombre de la moneda es obligatorio.")
        @Size(max = 50, message = "El nombre no puede superar los 50 caracteres.") String name,
        @NotBlank(message = "El símbolo de la moneda es obligatorio.")
        @Size(max = 5, message = "El símbolo no puede superar los 5 caracteres.") String symbol
) {}

public record CurrencyUpdateRequest(   // sin code (C-03)
        @NotBlank(...) @Size(max = 50, ...) String name,
        @NotBlank(...) @Size(max = 5, ...) String symbol
) {}

public record AcademicProgramRequest(
        @NotBlank(message = "El nombre del programa académico es obligatorio.")
        @Size(max = 100, message = "El nombre no puede superar los 100 caracteres.") String name
) {}

public record AccountBalanceResponse(...)            // existe
public record ConsolidatedBalanceResponse(BigDecimal totalBalance, List<AccountBalanceResponse> accounts) {}
```

`CurrencyResponse` y `AcademicProgramResponse` ya existen y no cambian. `@NotBlank` cubre «solo espacios» (CA-16, RN-14); el recorte lo hace el servicio.

## 4. Mappers (`mapper`)

| Mapper | Método | Notas de `@Mapping` |
|--------|--------|---------------------|
| `CurrencyMapper` (existe) | `entityToDto` | sin cambios |
| | `dtoToEntity(CurrencyRequest)` | mapea `code`, `name`, `symbol` |
| | `dtoToEntity(CurrencyUpdateRequest)` | `code` → `ignore = true` |
| `AcademicProgramMapper` (existe) | `entityToDto` | sin cambios |
| | `dtoToEntity(AcademicProgramRequest)` | `id` → `ignore = true` |
| `BalanceMapper` (nuevo) | `toResponse(AccountBalance)` | campos homónimos |
| | `toResponse(ConsolidatedBalance)` | lista anidada; usa el método anterior (respuesta con lista → mapper `toResponse`, como `ReportMapper`) |

El controlador de cuentas sigue armando a mano el `AccountBalanceResponse` de `GET /{id}/balance`; no se toca (fuera de alcance).

## 5. Repositorios

```java
// IFinancialAccountRepository
List<FinancialAccount> findByAccessAccount_IdAndStatusOrderByIdAsc(Long accessAccountId, Character status);

// IUserSettingsRepository
boolean existsByCurrencyCode(String currencyCode);
boolean existsByAcademicProgramId(Long academicProgramId);

// IAcademicProgramRepository
boolean existsByNameIgnoreCase(String name);
boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
```

Todas son derivadas (`currency.code` y `academicProgram.id` se resuelven por la propiedad, como el `findByCurrencyCode` existente). `ICurrencyRepository` no necesita métodos: `existsById`, `findById`, `save` y `delete` bastan.

## 6. Servicios

### Nuevo record (`service/result`)

```java
public record ConsolidatedBalance(BigDecimal totalBalance, List<AccountBalance> accounts) {}
```

### `IBalanceService`

```java
AccountBalance getBalance(Long accessAccountId, Long accountId);          // existe
ConsolidatedBalance getConsolidatedBalance(Long accessAccountId);          // nuevo
```

### `ICurrencyService`

```java
List<Currency> findAll();                                  // existe
Currency findByCode(String code);                          // existe
Currency create(Currency currency);
Currency update(String code, Currency changes);
void delete(String code);
```

### `IAcademicProgramService`

```java
List<AcademicProgram> findAll();                           // existe
AcademicProgram findById(Long id);                         // existe
AcademicProgram create(AcademicProgram program);
AcademicProgram update(Long id, AcademicProgram changes);
void delete(Long id);
```

| Método | Reglas | Validaciones y excepciones | Tx |
|--------|--------|----------------------------|----|
| `BalanceServiceImpl.getConsolidatedBalance` | RN-01, RN-02, RN-03 | Lista las cuentas con estado `A` del usuario, ordenadas por id; llama a `getBalance(accessAccountId, id)` por cada una; `totalBalance` = suma de `currentBalance()` con escala 2 (`BigDecimal.ZERO.setScale(2)` si no hay cuentas). No lanza excepciones propias. | readOnly (clase) |
| `CurrencyServiceImpl.create` | RN-05, RN-06, RN-08, RN-14 | Recorta `code`, `name`, `symbol` y pasa el `code` a mayúsculas; `code` fuera de `[A-Z]{3}` o `name`/`symbol` vacíos → `ValidationException`; `existsById(code)` → `ConflictException("Ya existe una moneda con el código XXX.")`. Guarda y retorna. | `@Transactional` |
| `CurrencyServiceImpl.update` | RN-07, RN-08, RN-14 | `findByCode(code)` (404 si no existe; ya normaliza); recorta y valida `name`/`symbol` (vacío → `ValidationException`); copia solo esos dos campos; el `code` de `changes` se descarta. | `@Transactional` |
| `CurrencyServiceImpl.delete` | RN-09, RN-10 | `findByCode(code)` (404); si el código es `COP` → `ConflictException("No se puede eliminar COP: es la moneda por defecto.")`; si `userSettingsRepository.existsByCurrencyCode` → `ConflictException("La moneda XXX está en uso por al menos un usuario.")`; `delete` + `flush()` para que una violación de la FK por una carrera salga aquí como `DataIntegrityViolationException` (409 del handler). | `@Transactional` |
| `AcademicProgramServiceImpl.create` | RN-11, RN-14 | Recorta `name`; vacío → `ValidationException`; `existsByNameIgnoreCase` → `ConflictException("Ya existe un programa académico con el nombre ...")`. | `@Transactional` |
| `AcademicProgramServiceImpl.update` | RN-11, RN-14 | `findById(id)` (404); recorta y valida `name`; `existsByNameIgnoreCaseAndIdNot(name, id)` → `ConflictException` (así renombrar solo la capitalización pasa, CA-31); asigna el nombre. | `@Transactional` |
| `AcademicProgramServiceImpl.delete` | RN-12 | `findById(id)` (404); `userSettingsRepository.existsByAcademicProgramId(id)` → `ConflictException("El programa académico está asignado a al menos un usuario.")`; `delete` + `flush()`. | `@Transactional` |

Notas:

- `CurrencyServiceImpl` y `AcademicProgramServiceImpl` reciben `IUserSettingsRepository` (un repositorio, no un servicio): no hay ciclo con `UserSettingsServiceImpl`, que ya depende de ambos catálogos.
- `findByCode` y `findById` no cambian, así que `AccessAccountServiceImpl`, `UserSettingsServiceImpl` y `AuthController` (MVC) siguen igual.
- La validación del formato del `code` está en el DTO (HTTP 400) y se repite en el servicio (defensa para quien lo llame sin pasar por el controlador); es la misma regla, no una distinta.

### Controladores

- `FinancialAccountRestController`: agrega `GET /balance` **antes** de `/{id}` en el archivo por legibilidad (el orden no afecta a Spring); inyecta `BalanceMapper`. `service.getConsolidatedBalance(user.getId())` → `mapper.toResponse(...)`.
- `PublicCatalogRestController`: agrega `GET /currencies/{code}` y `GET /academic-programs/{id}`.
- `CurrencyRestController` (`/rest/currencies`) y `AcademicProgramRestController` (`/rest/academic-programs`): `@PreAuthorize("hasRole('ADMIN')")` en cada método, `@Valid @RequestBody`, `Location` con `ServletUriComponentsBuilder` como `FinancialAccountRestController`. El `PUT` de moneda llama `update(code, mapper.dtoToEntity(request))`.

## 7. Seguridad y configuración

Ninguno. `/rest/public/**` ya es público y `/rest/currencies/**` y `/rest/academic-programs/**` caen en `anyRequest().authenticated()`; el rol lo exige `@PreAuthorize`. Sin permisos nuevos ni `data.sql` nuevo.

**Memoria (propuesta, aplicar al implementar):** `architecture.md` — `CurrencyMapper` y `AcademicProgramMapper` ya no son «solo `entityToDto`»; agregar `BalanceMapper`, `ConsolidatedBalance` en `service/result`, los dos controladores y la fila de `review-accounts` en el listado de M1/M2. `conventions.md` ya se actualizó en la clarificación.

## 8. Estrategia de pruebas

**`BalanceServiceImplTest`** (`mocks/`, ampliar)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Consolidado con 2 cuentas activas | CA-01, RN-02, RN-03 | `accounts` con los 2 saldos en orden de id y `totalBalance` = suma |
| Pide solo cuentas con estado `A` | CA-02, RN-01 | el repositorio se invoca con `'A'` y el usuario; no hay llamadas para archivadas |
| Sin cuentas activas | CA-03 | total `0.00` (escala 2) y lista vacía |
| Total con escala 2 y montos negativos | RN-03 | suma correcta con saldos negativos y decimales |
| Usa solo el id del usuario recibido | CA-05 | nunca consulta con otro propietario |

**`CurrencyServiceImplTest`** (`mocks/`, ampliar)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `create` válido guarda con el código en mayúsculas y campos recortados | CA-13, CA-14, CA-39, RN-05, RN-14 | `save` con `USD`, `name` recortado |
| `create` con código existente | CA-15, RN-06 | `ConflictException` |
| `create` con código de 2 letras, con dígitos o con tilde | CA-16, RN-05 | `ValidationException`, sin guardar |
| `create` con `name` o `symbol` solo espacios | CA-16, RN-14 | `ValidationException` |
| `update` cambia `name` y `symbol`; ignora el `code` de `changes` | CA-17, CA-38, RN-07 | entidad con datos nuevos y `code` original |
| `update` de código inexistente | CA-18 | `EntityNotFoundException` |
| `delete` de moneda libre | CA-19 | `delete` + `flush` |
| `delete` de moneda en uso | CA-20, RN-09 | `ConflictException`, sin `delete` |
| `delete` de `COP` (aunque nadie lo use) | CA-21, RN-10 | `ConflictException`, sin consultar usos |
| `delete` de código inexistente | CA-18 | `EntityNotFoundException` |
| `findByCode` en minúsculas y con código mal formado | CA-11, CA-12 | `COP`; `EntityNotFoundException` |

**`AcademicProgramServiceImplTest`** (`mocks/`, ampliar)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `create` válido recorta y guarda | CA-27, CA-39 | `save` con nombre recortado |
| `create` con nombre repetido (otra capitalización) | CA-28, RN-11 | `ConflictException` |
| `create`/`update` con nombre vacío | CA-29 | `ValidationException` |
| `update` renombra con nombre libre | CA-30 | nombre nuevo |
| `update` con su mismo nombre (cambia capitalización) | CA-31 | sin conflicto (`...IdNot` devuelve `false`) |
| `update` con el nombre de otro | CA-32 | `ConflictException` |
| `update`/`delete` de id inexistente | CA-33 | `EntityNotFoundException` |
| `delete` sin usuarios asignados | CA-34 | `delete` + `flush` |
| `delete` con usuarios asignados | CA-35, RN-12 | `ConflictException`, sin `delete` |

**`CatalogMappersTest`** y **`BalanceMapperTest`** (`mapper/`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `CurrencyMapper.dtoToEntity` (create) copia los tres campos | CA-13 | entidad con `code`, `name`, `symbol` |
| `dtoToEntity` (update) deja `code` en `null` | CA-38 | `code` nulo |
| `AcademicProgramMapper.dtoToEntity` deja `id` en `null` | CA-27 | `id` nulo |
| `BalanceMapper.toResponse(ConsolidatedBalance)` | CA-01 | total y lista con los mismos montos |
| `toResponse` con lista vacía | CA-03 | lista vacía y total `0.00` |

**Repositorios** (`repository/`, H2)

| Clase | Caso | Cubre |
|-------|------|-------|
| `FinancialAccountRepositoryTest` (ampliar) | `findByAccessAccount_IdAndStatusOrderByIdAsc` devuelve solo activas, del usuario, por id ascendente | CA-02, CA-05, RN-01 |
| `CatalogUsageQueriesTest` (nueva) | `existsByCurrencyCode` verdadero con una fila de `user_settings` y falso sin ella | CA-20 |
| | `existsByAcademicProgramId` verdadero y falso | CA-35 |
| | `existsByNameIgnoreCase` ignora mayúsculas; `...AndIdNot` excluye el propio | CA-28, CA-31, CA-32 |

**Controladores** (`controller/rest/`, MockMvc + `user(new SecurityUser(...))`, servicios con `@MockitoBean`)

| Clase | Caso | Cubre |
|-------|------|-------|
| `FinancialAccountRestControllerTest` (ampliar) | `GET /balance` → 200 con `totalBalance` y `accounts`; **no** invoca `getBalance(id)` | CA-01, CA-06 |
| | `GET /rest/accounts/{id}` sigue en 200 y `/balance` no responde 400 | CA-06 |
| | sin token → 401; sin `FINANCE_READ` → 403 | CA-07, CA-08 |
| `PublicCatalogRestControllerTest` (ampliar) | `GET /currencies/{code}` y `/academic-programs/{id}` sin token → 200; inexistente → 404 | CA-10, CA-12, CA-25, CA-26 |
| `CurrencyRestControllerTest` (nueva) | ADMIN: POST → 201 + `Location`; PUT → 200; DELETE → 204 | CA-13, CA-17, CA-19 |
| | POST con code de 2 letras, name en blanco, symbol largo → 400 con `errors` por campo | CA-16 |
| | PUT con `code` extra en el JSON → 200 y el servicio recibe un `code` nulo | CA-38 |
| | servicio lanza `ConflictException` → 409; `EntityNotFoundException` → 404 | CA-15, CA-20, CA-21, CA-18 |
| | USER (con `FINANCE_WRITE`) → 403 en los tres verbos; sin token → 401 | CA-22, CA-23 |
| `AcademicProgramRestControllerTest` (nueva) | ADMIN: POST → 201 + `Location`; PUT → 200; DELETE → 204 | CA-27, CA-30, CA-34 |
| | 400 por nombre vacío o de más de 100; 409 y 404 desde el servicio | CA-29, CA-28, CA-32, CA-35, CA-33 |
| | USER → 403; sin token → 401 | CA-36, CA-37 |

Cada prueba con `@DisplayName` en español citando el `CA-xx` o `RN-xx`.

## 9. Datos falsos

**Fixtures de prueba:** builders locales (`Currency.builder().code("USD")...`, `AcademicProgram.builder().id(1L).name("Ingeniería de Sistemas")...`, `AccountBalance` con `BigDecimal` de escala 2); para los repositorios, `UserSettings` con la moneda y el programa de la prueba, guardado vía `TestEntityManager` o el repositorio (sin asignar `id` a mano: `@MapsId`, ver `conventions.md`).

**`data.sql`:** sin cambios. Los datos que necesita Postman salen de la semilla existente (`COP`, `USD`, `EUR`; los cinco programas, uno asignado a Laura y otro a Mateo; cuentas de Laura) y de lo que cada carpeta crea.

## 10. Postman

Sin variables escritas a mano en URLs ni bodies. Todos los requests llevan `Authorization: Bearer {{token...}}`, `pm.test` del código y del cuerpo, y las variables nuevas se guardan con `pm.collectionVariables.set`. Los pasos de preparación y limpieza se rotulan como en `conventions.md`. Las letras evitan renumerar lo que ya existe.

### Carpeta `1 - Cuentas y categorías` (consolidado)

Aprovecha la cuenta `accountId` (saldo inicial 100000) y los dos movimientos que ya crean los pasos 5, 11 y 12 (saldo 130000). Nuevos pasos tras el `13 - Saldo con movimientos`:

| Orden | Request | Variables que usa / guarda | Tests |
|-------|---------|----------------------------|-------|
| 13a | `GET {{baseUrl}}/rest/accounts/balance` (tokenUser) | usa `tokenUser`, `accountId` | 200 (no 400: la ruta literal no choca con `/{id}`); `totalBalance` igual a la suma de `accounts[].currentBalance`; `accounts` incluye `accountId` con `currentBalance` 130000; ids ascendentes; cada elemento trae los cinco campos |
| 13b | `Preparar: crear cuenta y archivarla` — `POST /rest/accounts` y `PUT /rest/accounts/{{accArchivedAccountId}}` con `status: "R"` | guarda `accArchivedAccountId` | 201 y 200 con `status` `R` |
| 13c | `Verificar: el consolidado excluye la cuenta archivada` — `GET /rest/accounts/balance` | usa `accArchivedAccountId` | 200; `accounts` no contiene `accArchivedAccountId`; el total sigue igual a la suma del detalle |
| 13d | `Limpieza: eliminar la cuenta archivada` — `DELETE /rest/accounts/{{accArchivedAccountId}}` | usa `accArchivedAccountId` | 204 |
| E34 | `Consolidado sin token` | — | 401 |
| E35 | `Consolidado sin FINANCE_READ` (tokenNoPermissions) | usa `tokenNoPermissions` | 403 |
| E36 | `Consolidado no incluye cuentas de otro usuario` | usa `accountIdOtroUsuario` | 200; el detalle no contiene `accountIdOtroUsuario` |
| E37 | `Consolidado de un ADMIN sin cuentas` (tokenAdmin) | usa `tokenAdmin` | 200; `accounts` es un arreglo y `totalBalance` coincide con su suma (vacío → 0) |

E34–E37 van en `Casos de error` (E37 es un caso límite de CA-03; si el ADMIN semilla tuviera cuentas, la prueba comprueba la suma, no el vacío).

### Carpeta `7 - Perfil` (catálogos)

Los casos felices nuevos van tras `16 - Limpieza: restaurar la contraseña original`, y los de error tras `31`. Usan `tokenAdmin`/`tokenUser` (de `0 - Login`) y, para «moneda en uso», `tokenProfile` (la cuenta registrada por esta misma carpeta, que sigue siendo USER y tiene preferencias). Variables nuevas: `catCurrencyCode`, `catProgramId`, `seedProgramId`, `catCurrencyCode2`, `catProgramId2`.

**Casos felices**

| Orden | Request | Variables que usa / guarda | Tests |
|-------|---------|----------------------------|-------|
| 16a | `Consultar moneda por código (sin token)` — `GET /rest/public/currencies/{{profCurrencyCode}}` | usa `profCurrencyCode` | 200; `code` igual; trae `name` y `symbol` |
| 16b | `Consultar moneda en minúsculas (sin token)` — mismo GET con `{{profCurrencyCode}}` en minúsculas (script de pre-request) | — | 200; `code` en mayúsculas |
| 16c | `Consultar programa por id (sin token)` — `GET /rest/public/academic-programs/{{profProgramId}}` | usa `profProgramId` | 200; `id` igual; trae `name` |
| 16d | `Crear moneda (ADMIN)` — `POST /rest/currencies` con `code` en minúsculas único por corrida (`Date.now()`-derivado de 3 letras) | usa `tokenAdmin`; guarda `catCurrencyCode` | 201; header `Location`; `code` en mayúsculas |
| 16e | `Actualizar moneda (ADMIN)` — `PUT /rest/currencies/{{catCurrencyCode}}` con un `code` distinto en el cuerpo | usa `catCurrencyCode` | 200; `name`/`symbol` nuevos; `code` sin cambios (el del cuerpo se ignora) |
| 16f | `Verificar: la moneda aparece en el catálogo público` | usa `catCurrencyCode` | 200; la lista incluye `catCurrencyCode` |
| 16g | `Crear programa (ADMIN)` — `POST /rest/academic-programs` con nombre único por corrida | usa `tokenAdmin`; guarda `catProgramId` | 201; `Location`; `name` recortado |
| 16h | `Renombrar programa (ADMIN)` — `PUT /rest/academic-programs/{{catProgramId}}` cambiando solo mayúsculas | usa `catProgramId` | 200 (no choca consigo mismo) |
| 16i | `Limpieza: eliminar moneda sin usar (ADMIN)` | usa `catCurrencyCode` | 204; luego el GET público da 404 (`Verificar` en el mismo script o paso aparte) |
| 16j | `Limpieza: eliminar programa sin usar (ADMIN)` | usa `catProgramId` | 204 |

**Casos de error**

| Orden | Request | Variables que usa / guarda | Tests |
|-------|---------|----------------------------|-------|
| 31a | `Moneda inexistente (GET público)` — `GET /rest/public/currencies/ZZZ` | — | 404 |
| 31b | `Moneda con código mal formado (GET público)` — `.../PESOS` | — | 404 |
| 31c | `Programa inexistente (GET público)` — id máximo + 1 calculado de la lista pública, sin escribir el número | `GET` previo en pre-request | 404 |
| 31d | `Crear moneda como USER` — `POST /rest/currencies` (tokenUser) | — | 403 |
| 31e | `Actualizar moneda como USER` | usa `profCurrencyCode` | 403 |
| 31f | `Eliminar moneda como USER` | usa `profCurrencyCode` | 403 |
| 31g | `Crear moneda sin token` | — | 401 |
| 31h | `Crear moneda con code de 2 letras` (ADMIN) | — | 400; `errors.code` |
| 31i | `Crear moneda con code con dígito` (ADMIN) | — | 400 |
| 31j | `Crear moneda con name en blanco y symbol largo` (ADMIN) | — | 400; `errors.name` y `errors.symbol` |
| 31k | `Crear moneda con code repetido (otra capitalización)` (ADMIN) | usa `profCurrencyCode` | 409 |
| 31l | `Actualizar moneda inexistente` (ADMIN) | — | 404 |
| 31m | `Eliminar moneda inexistente` (ADMIN) | — | 404 |
| 31n | `Eliminar COP` (ADMIN) | — | 409 |
| 31o | `Preparar: crear moneda y asignarla a la cuenta registrada` — `POST /rest/currencies` (ADMIN) y `PUT /rest/me/settings` (tokenProfile) con esa moneda | guarda `catCurrencyCode2` | 201 y 200 |
| 31p | `Eliminar moneda en uso` (ADMIN) | usa `catCurrencyCode2` | 409 |
| 31q | `Limpieza: devolver la cuenta registrada a COP y eliminar la moneda` — `PUT /rest/me/settings` y `DELETE /rest/currencies/{{catCurrencyCode2}}` | usa `catCurrencyCode2` | 200 y 204 |
| 31r | `Crear programa como USER` / `Actualizar` / `Eliminar` (tres requests) | usa `profProgramId` | 403 |
| 31s | `Crear programa sin token` | — | 401 |
| 31t | `Crear programa con name en blanco y con más de 100 caracteres` (dos requests) | — | 400; `errors.name` |
| 31u | `Crear programa con nombre repetido (otra capitalización)` | usa `seedProgramId` (nombre leído de la lista) | 409 |
| 31v | `Preparar: crear segundo programa` | guarda `catProgramId2` | 201 |
| 31w | `Renombrar programa con el nombre de otro` | usa `catProgramId2` y `catProgramId` | 409 |
| 31x | `Actualizar programa inexistente` / `Eliminar programa inexistente` (dos requests) | — | 404 |
| 31y | `Preparar: ubicar el programa de un usuario semilla` — `GET /rest/public/academic-programs` y buscar «Ingeniería de Sistemas» | guarda `seedProgramId` | 200; encontrado |
| 31z | `Eliminar programa asignado` (ADMIN) | usa `seedProgramId` | 409 |
| 31za | `Limpieza: eliminar el segundo programa` | usa `catProgramId2` | 204 |

Notas de Postman:

- Los códigos de moneda únicos por corrida se derivan de la marca de tiempo (tres letras A–Z) en el pre-request; el nombre del programa lleva la marca de tiempo. Nada de ids ni códigos fijos en URLs: `profCurrencyCode` y `profProgramId` ya los pone la carpeta; los de la semilla se leen del catálogo público por nombre.
- Los catálogos no se pueden «dejar sucios»: cada moneda y programa creado se elimina en su `Limpieza` (16i, 16j, 31q, 31za), y 31p/31z no crean nada.
- El orden de `7 - Perfil` se conserva: los pasos nuevos no dependen de otra carpeta de módulo.
- Verificación final: colección completa en Newman sobre una base recién iniciada (`dev`).

## 11. Riesgos y decisiones

- **Consolidado = `getBalance` por cuenta (N consultas)** — alternativa descartada: una consulta agregada por todas las cuentas. La spec pide reutilizar `IBalanceService.getBalance` para no duplicar la fórmula (RN-02); un usuario tiene pocas cuentas, así que el costo es aceptable.
- **El consolidado vive en `IBalanceService`**, no en `IFinancialAccountService`: ya tiene la fórmula y los repositorios, y `FinancialAccountRestController` ya lo inyecta. Se llama a `getBalance` desde la misma clase (sin proxy), dentro de la transacción de solo lectura de `getConsolidatedBalance`.
- **`BalanceMapper` nuevo** y no armar el response a mano: el consolidado trae lista anidada y `conventions.md` pide un mapper `toResponse` en ese caso. No se migra el `GET /{id}/balance` existente a ese mapper para no ampliar el alcance.
- **Dos requests de moneda (`CurrencyRequest` y `CurrencyUpdateRequest`)**, como `FinancialAccountRequest`/`FinancialAccountUpdateRequest`: los campos editables difieren (el `code` no se edita). Descartado: un solo request con `code` opcional, que obligaría a rechazar o ignorar el código del cuerpo en el servicio.
- **Controladores de escritura separados del público** (`/rest/currencies` y `/rest/academic-programs`): permite que `/rest/public/**` conserve un solo `permitAll` y que `@PreAuthorize("hasRole('ADMIN')")` esté en cada método sin mezclar rutas públicas y protegidas. Descartado: poner todo en `PublicCatalogRestController`, que haría que la escritura quedara bajo la ruta pública.
- **Unicidad de programa sin distinguir mayúsculas solo a nivel de servicio** (la restricción de la base distingue mayúsculas): hay una carrera mínima entre la comprobación y el `INSERT`; si ocurre dos veces el mismo nombre exacto, la restricción única responde `409` por `DataIntegrityViolationException`. No se cambia el modelo (la spec no lo pide).
- **`COP` fijo en `CurrencyServiceImpl`:** el valor por defecto ya está repetido como literal en `UserSettingsServiceImpl` y `AccessAccountServiceImpl`. No se refactoriza en este feature; se agrega una constante privada y se anota como deuda.
- **Memoria:** `architecture.md` dice que `CurrencyMapper`/`AcademicProgramMapper` solo tienen `entityToDto`; dejará de ser cierto (ver §7).
- **Mensajes `409` de eliminación** son específicos (COP, en uso, asignado), no el genérico del handler; la carrera con la FK sí cae en el genérico.
