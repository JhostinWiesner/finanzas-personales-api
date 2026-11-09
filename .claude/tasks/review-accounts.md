# Tasks: Revisión de cuentas — saldo consolidado y catálogos de moneda y programa académico

| Campo | Valor |
|-------|-------|
| Slug | `review-accounts` |
| Plan | [`plan/review-accounts.md`](../plan/review-accounts.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-review-accounts` |
| Estado | Pendiente |
| Bloqueos externos | Ninguno (`accounts-categories` y `user-profile` ya están implementados) |

Orden y paralelismo: T01 (repositorios) → {consolidado: T02 → T03 → T04} y {monedas: T05 → T06 → T07} y {programas: T08 → T09 → T10}. Las tres cadenas solo dependen de T01 y no se tocan entre sí (monedas y programas comparten únicamente `PublicCatalogRestController` y `PublicCatalogRestControllerTest`, por eso T07 va antes que T10). T11 y T12 (Postman) necesitan el código de su cadena. T13 cierra.

## Progreso

- [x] T01 — Consultas de repositorio (cuentas activas, usos de catálogos, nombre de programa)
- [x] T02 — `ConsolidatedBalance` y `IBalanceService.getConsolidatedBalance` [P]
- [x] T03 — `ConsolidatedBalanceResponse` y `BalanceMapper` [P]
- [x] T04 — `GET /rest/accounts/balance`
- [x] T05 — Servicio de monedas: `create`, `update`, `delete` [P]
- [x] T06 — DTOs y mapper de monedas
- [x] T07 — Controladores de monedas (E2–E5)
- [x] T08 — Servicio de programas académicos: `create`, `update`, `delete` [P]
- [x] T09 — DTO y mapper de programas académicos
- [x] T10 — Controladores de programas académicos (E6–E9)
- [ ] T11 — Postman: consolidado en `1 - Cuentas y categorías`
- [ ] T12 — Postman: catálogos en `7 - Perfil`
- [ ] T13 — Verificación final

---

## T01 — Consultas de repositorio

**Cubre:** §5 del plan; base de CA-02, CA-05, CA-20, CA-28, CA-31, CA-32, CA-35, RN-01, RN-09, RN-11, RN-12
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/IFinancialAccountRepository.java`
- `[modificar]` `src/main/java/com/icesi/repository/IUserSettingsRepository.java`
- `[modificar]` `src/main/java/com/icesi/repository/IAcademicProgramRepository.java`
- `[modificar]` `src/test/java/com/icesi/repository/FinancialAccountRepositoryTest.java`
- `[nuevo]` `src/test/java/com/icesi/repository/CatalogUsageQueriesTest.java`

**Cambios**

- `IFinancialAccountRepository`: `List<FinancialAccount> findByAccessAccount_IdAndStatusOrderByIdAsc(Long accessAccountId, Character status)`.
- `IUserSettingsRepository`: `boolean existsByCurrencyCode(String)` y `boolean existsByAcademicProgramId(Long)`.
- `IAcademicProgramRepository`: `boolean existsByNameIgnoreCase(String)` y `boolean existsByNameIgnoreCaseAndIdNot(String, Long)`.
- `FinancialAccountRepositoryTest`: la consulta devuelve solo cuentas `A` del usuario, por id ascendente, y no las archivadas ni las de otro usuario.
- `CatalogUsageQueriesTest` (H2): `existsByCurrencyCode` y `existsByAcademicProgramId` verdaderos con una fila de `user_settings` y falsos sin ella; `existsByNameIgnoreCase` ignora mayúsculas; `...AndIdNot` excluye el propio id. Crear `UserSettings` sin asignar `id` a mano (`@MapsId`).

**Validación**

- `./mvnw clean test` en verde.
- Las pruebas nuevas de `FinancialAccountRepositoryTest` y `CatalogUsageQueriesTest` pasan.

**Commit:** `feat(review-accounts): add active-account and catalog-usage repository queries (review-accounts T01)`

---

## T02 — `ConsolidatedBalance` y `IBalanceService.getConsolidatedBalance` [P]

**Cubre:** HU-01; CA-01, CA-02, CA-03, CA-04, CA-05; RN-01, RN-02, RN-03
**Depende de:** T01

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/result/ConsolidatedBalance.java`
- `[modificar]` `src/main/java/com/icesi/service/IBalanceService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/BalanceServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/BalanceServiceImplTest.java`

**Cambios**

- Record `ConsolidatedBalance(BigDecimal totalBalance, List<AccountBalance> accounts)`.
- `getConsolidatedBalance(Long accessAccountId)`: lista las cuentas `A` del usuario con la consulta de T01, llama a `getBalance(accessAccountId, id)` por cada una y suma `currentBalance()` con escala 2 (`BigDecimal.ZERO.setScale(2)` sin cuentas). Sin lógica de la fórmula nueva.
- Pruebas (`@DisplayName` en español con el CA/RN): dos cuentas en orden de id con total igual a la suma; el repositorio se consulta con `'A'` y el id del usuario; sin cuentas → `0.00` y lista vacía; saldos negativos y decimales; nunca consulta con otro propietario.

**Validación**

- `./mvnw clean test` en verde.
- `BalanceServiceImplTest` incluye los 5 casos nuevos y todos pasan.

**Commit:** `feat(review-accounts): add consolidated balance service (review-accounts T02)`

---

## T03 — `ConsolidatedBalanceResponse` y `BalanceMapper` [P]

**Cubre:** HU-01; CA-01, CA-03; §3 y §4 del plan
**Depende de:** T02

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/response/ConsolidatedBalanceResponse.java`
- `[nuevo]` `src/main/java/com/icesi/mapper/BalanceMapper.java`
- `[nuevo]` `src/test/java/com/icesi/mapper/BalanceMapperTest.java`

**Cambios**

- `ConsolidatedBalanceResponse(BigDecimal totalBalance, List<AccountBalanceResponse> accounts)`.
- `BalanceMapper` (`@Mapper(componentModel = "spring")`): `toResponse(AccountBalance)` y `toResponse(ConsolidatedBalance)` (la lista usa el método anterior). Sin lógica de negocio.
- `BalanceMapperTest`: copia montos y lista; lista vacía con total `0.00`.

**Validación**

- `./mvnw clean test` en verde.
- `BalanceMapperTest` pasa.

**Commit:** `feat(review-accounts): add consolidated balance response and mapper (review-accounts T03)`

---

## T04 — `GET /rest/accounts/balance`

**Cubre:** E1; HU-01; CA-01, CA-06, CA-07, CA-08
**Depende de:** T02, T03

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/FinancialAccountRestController.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/FinancialAccountRestControllerTest.java`

**Cambios**

- Inyectar `BalanceMapper`. Agregar `@GetMapping("/balance")` con `@PreAuthorize("hasAuthority('FINANCE_READ')")`: `mapper.toResponse(balanceService.getConsolidatedBalance(user.getId()))` → `200`. No tocar `GET /{id}/balance` ni los demás métodos.
- Pruebas: `GET /rest/accounts/balance` → 200 con `totalBalance` y `accounts`, y el servicio **no** recibe `getBalance(id)` ni `findById` (CA-06); `GET /rest/accounts/{id}` sigue en 200; sin token → 401; sin `FINANCE_READ` → 403.

**Validación**

- `./mvnw clean test` en verde.
- Las 4 pruebas nuevas de `FinancialAccountRestControllerTest` pasan y las anteriores siguen en verde.

**Commit:** `feat(review-accounts): add consolidated balance endpoint (review-accounts T04)`

---

## T05 — Servicio de monedas: `create`, `update`, `delete` [P]

**Cubre:** HU-03; CA-13 a CA-21, CA-38, CA-39, CA-11, CA-12; RN-05 a RN-10, RN-14
**Depende de:** T01

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/ICurrencyService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/CurrencyServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/CurrencyServiceImplTest.java`

**Cambios**

- Interfaz: `Currency create(Currency)`, `Currency update(String code, Currency changes)`, `void delete(String code)`.
- Inyectar `IUserSettingsRepository`. Constante privada `DEFAULT_CODE = "COP"`.
- `create` (`@Transactional`): recorta `code`, `name`, `symbol` y pasa el `code` a mayúsculas; `code` fuera de `[A-Z]{3}` o `name`/`symbol` vacíos → `ValidationException`; `existsById(code)` → `ConflictException`; guarda y retorna.
- `update` (`@Transactional`): `findByCode(code)` (404); recorta y valida `name` y `symbol`; copia solo esos dos campos (el `code` de `changes` se descarta).
- `delete` (`@Transactional`): `findByCode(code)` (404); `COP` → `ConflictException` sin consultar usos; `existsByCurrencyCode` → `ConflictException`; `delete` + `flush()`.
- Mensajes en español según §6 del plan. `findAll` y `findByCode` no cambian.
- Pruebas (todas las de la tabla de `CurrencyServiceImplTest` del plan): crear con código en minúsculas y campos con espacios, código existente, `code` de 2 letras / con dígito / con tilde, `name`/`symbol` solo espacios, `update` con `code` extra, `update` inexistente, `delete` libre, en uso, `COP` y inexistente, `findByCode` en minúsculas y mal formado.

**Validación**

- `./mvnw clean test` en verde.
- `CurrencyServiceImplTest` incluye los casos nuevos; `AccessAccountServiceImplTest` y `UserSettingsServiceImplTest` siguen en verde (no cambió `findByCode`).

**Commit:** `feat(review-accounts): add currency create, update and delete (review-accounts T05)`

---

## T06 — DTOs y mapper de monedas

**Cubre:** HU-03; CA-13, CA-16, CA-38; §3 y §4 del plan
**Depende de:** T05

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/request/CurrencyRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/request/CurrencyUpdateRequest.java`
- `[modificar]` `src/main/java/com/icesi/mapper/CurrencyMapper.java`
- `[modificar]` `src/test/java/com/icesi/mapper/CatalogMappersTest.java`

**Cambios**

- `CurrencyRequest(code, name, symbol)` con `@NotBlank`, `@Pattern("[A-Za-z]{3}")` y `@Size(max = 50 / 5)` y los mensajes en español del plan. `CurrencyUpdateRequest(name, symbol)` sin `code`.
- `CurrencyMapper`: `dtoToEntity(CurrencyRequest)` y `dtoToEntity(CurrencyUpdateRequest)` (este con `@Mapping(target = "code", ignore = true)`). `entityToDto` sin cambios.
- `CatalogMappersTest`: el create copia los tres campos; el update deja `code` en `null`.

**Validación**

- `./mvnw clean test` en verde.
- Los dos casos nuevos de `CatalogMappersTest` pasan.

**Commit:** `feat(review-accounts): add currency request DTOs and mapper methods (review-accounts T06)`

---

## T07 — Controladores de monedas (E2–E5)

**Cubre:** E2, E3, E4, E5; HU-02, HU-03; CA-10 a CA-23, CA-38
**Depende de:** T05, T06

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/PublicCatalogRestController.java`
- `[nuevo]` `src/main/java/com/icesi/controller/rest/CurrencyRestController.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/PublicCatalogRestControllerTest.java`
- `[nuevo]` `src/test/java/com/icesi/controller/rest/CurrencyRestControllerTest.java`

**Cambios**

- `PublicCatalogRestController`: `GET /currencies/{code}` → `currencyService.findByCode(code)` mapeado (E2).
- `CurrencyRestController` (`/rest/currencies`): `POST` (201 + `Location` `/rest/currencies/{code}`), `PUT /{code}` (200) y `DELETE /{code}` (204), todos con `@PreAuthorize("hasRole('ADMIN')")` y `@Valid`. Sin lógica de negocio en el controlador.
- Pruebas (MockMvc + `user(new SecurityUser(...))`, servicio con `@MockitoBean`): las de la tabla de controladores del plan — 201/200/204, 400 por `code` de 2 letras y por `name` en blanco y `symbol` largo (con `errors` por campo), `code` extra en el `PUT` llega nulo al servicio, 409 y 404 desde el servicio, USER con `FINANCE_WRITE` → 403, sin token → 401; en el público, 200 sin token y 404.

**Validación**

- `./mvnw clean test` en verde.
- `CurrencyRestControllerTest` y las pruebas nuevas de `PublicCatalogRestControllerTest` pasan.

**Commit:** `feat(review-accounts): add currency admin endpoints and public lookup by code (review-accounts T07)`

---

## T08 — Servicio de programas académicos: `create`, `update`, `delete` [P]

**Cubre:** HU-05; CA-27 a CA-35, CA-39; RN-11, RN-12, RN-14
**Depende de:** T01

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/IAcademicProgramService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/AcademicProgramServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/AcademicProgramServiceImplTest.java`

**Cambios**

- Interfaz: `AcademicProgram create(AcademicProgram)`, `AcademicProgram update(Long id, AcademicProgram changes)`, `void delete(Long id)`.
- Inyectar `IUserSettingsRepository`.
- `create` (`@Transactional`): recorta `name`; vacío → `ValidationException`; `existsByNameIgnoreCase` → `ConflictException`; guarda.
- `update` (`@Transactional`): `findById(id)` (404); recorta y valida; `existsByNameIgnoreCaseAndIdNot(name, id)` → `ConflictException`; asigna el nombre.
- `delete` (`@Transactional`): `findById(id)` (404); `existsByAcademicProgramId` → `ConflictException`; `delete` + `flush()`.
- Pruebas: las de la tabla de `AcademicProgramServiceImplTest` del plan (crear y recortar, repetido con otra capitalización, nombre vacío, renombrar libre, mismo nombre con otra capitalización sin conflicto, nombre de otro, inexistente, eliminar libre y asignado).

**Validación**

- `./mvnw clean test` en verde.
- `AcademicProgramServiceImplTest` incluye los casos nuevos; las pruebas que usan `findById` siguen en verde.

**Commit:** `feat(review-accounts): add academic program create, update and delete (review-accounts T08)`

---

## T09 — DTO y mapper de programas académicos

**Cubre:** HU-05; CA-27, CA-29; §3 y §4 del plan
**Depende de:** T08

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/request/AcademicProgramRequest.java`
- `[modificar]` `src/main/java/com/icesi/mapper/AcademicProgramMapper.java`
- `[modificar]` `src/test/java/com/icesi/mapper/CatalogMappersTest.java`

**Cambios**

- `AcademicProgramRequest(name)` con `@NotBlank` y `@Size(max = 100)` y mensajes en español.
- `AcademicProgramMapper.dtoToEntity(AcademicProgramRequest)` con `@Mapping(target = "id", ignore = true)`.
- `CatalogMappersTest`: el `id` queda en `null` y el `name` se copia.

**Validación**

- `./mvnw clean test` en verde.
- El caso nuevo de `CatalogMappersTest` pasa.

**Commit:** `feat(review-accounts): add academic program request DTO and mapper method (review-accounts T09)`

---

## T10 — Controladores de programas académicos (E6–E9)

**Cubre:** E6, E7, E8, E9; HU-04, HU-05; CA-24 a CA-37
**Depende de:** T07, T08, T09

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/PublicCatalogRestController.java`
- `[nuevo]` `src/main/java/com/icesi/controller/rest/AcademicProgramRestController.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/PublicCatalogRestControllerTest.java`
- `[nuevo]` `src/test/java/com/icesi/controller/rest/AcademicProgramRestControllerTest.java`

**Cambios**

- `PublicCatalogRestController`: `GET /academic-programs/{id}` (E6).
- `AcademicProgramRestController` (`/rest/academic-programs`): `POST` (201 + `Location`), `PUT /{id}` (200) y `DELETE /{id}` (204) con `@PreAuthorize("hasRole('ADMIN')")` y `@Valid`.
- Pruebas: 201/200/204; 400 por nombre vacío o de más de 100; 409 y 404 desde el servicio; USER → 403; sin token → 401; público: 200 sin token y 404.

**Validación**

- `./mvnw clean test` en verde.
- `AcademicProgramRestControllerTest` y las pruebas nuevas de `PublicCatalogRestControllerTest` pasan.

**Commit:** `feat(review-accounts): add academic program admin endpoints and public lookup by id (review-accounts T10)`

---

## T11 — Postman: consolidado en `1 - Cuentas y categorías`

**Cubre:** §10 del plan (carpeta 1); CA-01 a CA-08
**Depende de:** T04

**Archivos**

- `[modificar]` `src/test/postman/finanzas-personales.postman_collection.json`

**Cambios**

- En `Casos felices`, tras `13 - Saldo con movimientos`: `13a` (consolidado), `13b` (`Preparar: crear cuenta y archivarla`, dos requests o uno con el `PUT`), `13c` (`Verificar: excluye la archivada`) y `13d` (`Limpieza`). Variable nueva `accArchivedAccountId`.
- En `Casos de error`: `E34` sin token (401), `E35` sin `FINANCE_READ` (403), `E36` sin cuentas de otro usuario (`accountIdOtroUsuario` no está en el detalle) y `E37` consolidado de ADMIN (suma igual al detalle).
- Cada request con `Authorization`, `pm.test` de código y cuerpo, sin ids a mano, y con su variable guardada con `pm.collectionVariables.set`.
- Editar el JSON con un script que lo lea y lo escriba conservando el formato de 2 espacios, sin tocar las demás carpetas.

**Validación**

- El JSON sigue siendo válido.
- La carpeta `1 - Cuentas y categorías` completa pasa con Newman sobre una base recién iniciada (`dev`).

**Commit:** `test(review-accounts): add consolidated balance cases to Postman folder 1 (review-accounts T11)`

---

## T12 — Postman: catálogos en `7 - Perfil`

**Cubre:** §10 del plan (carpeta 7); CA-09 a CA-37
**Depende de:** T07, T10

**Archivos**

- `[modificar]` `src/test/postman/finanzas-personales.postman_collection.json`

**Cambios**

- `Casos felices`, tras `16 - Limpieza: restaurar la contraseña original`: `16a`–`16j` de la tabla del plan (consultas públicas por código y por id, crear / actualizar / verificar moneda, crear / renombrar programa y las dos limpiezas).
- `Casos de error`, tras `31`: `31a`–`31za` de la tabla del plan (404 públicos, 403 de USER, 401, 400, 409 por duplicado, `COP`, moneda en uso con `tokenProfile`, programa asignado leyendo su id del catálogo público por nombre).
- Variables nuevas: `catCurrencyCode`, `catCurrencyCode2`, `catProgramId`, `catProgramId2`, `seedProgramId`. Códigos de moneda únicos por corrida derivados de la marca de tiempo; nada de ids ni códigos fijos en URLs ni bodies.
- Cada moneda o programa creado se elimina en su `Limpieza`; las limpiezas rotulan `Preparar:`, `Verificar:` y `Limpieza:` según `conventions.md`.
- Mismo método de edición del JSON que T11.

**Validación**

- El JSON sigue siendo válido.
- La carpeta `7 - Perfil` completa y la colección completa pasan con Newman sobre una base recién iniciada, dos corridas seguidas en la misma base (comprueba que las limpiezas dejan el catálogo como estaba).

**Commit:** `test(review-accounts): add catalog cases to Postman folder 7 (review-accounts T12)`

---

## T13 — Verificación final

**Cubre:** todo el feature

**Validación**

- [ ] `./mvnw clean verify` en verde.
- [ ] Colección de Postman completa ejecutada con Newman / Collection Runner sobre una base recién iniciada, sin fallos.
- [ ] (Solo si `rest-docs` ya está en `develop`) Los endpoints nuevos aparecen documentados en `/finanzas-personales/swagger-ui.html`.
- [ ] El login y las pantallas del MVC siguen funcionando (el registro del MVC sigue listando monedas y programas).
- [ ] Toda HU y RN de la spec está cubierta (tabla de trazabilidad del plan).
- [ ] `architecture.md`: actualizar los mappers de catálogo (ya no son «solo `entityToDto`»), agregar `BalanceMapper`, `ConsolidatedBalance`, los dos controladores nuevos y la fila de `review-accounts` (cambio propuesto en el plan §7; **requiere confirmación de la persona**).
- [ ] Estados actualizados: spec, plan y tasks → `Implementado`; `AGENTS.md` al día.

**Commit:** `chore(review-accounts): verify feature and update memory (review-accounts T13)` (solo si hubo cambios)
