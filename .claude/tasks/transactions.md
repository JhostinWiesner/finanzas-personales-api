# Tasks: Movimientos y movimientos recurrentes

| Campo | Valor |
|-------|-------|
| Slug | `transactions` |
| Plan | [`plan/transactions.md`](../plan/transactions.md) |
| Responsable | B — Daniel |
| Rama | `feature/rest-transactions` |
| Estado | Pendiente |
| Bloqueos externos | T11 y T12 bloqueadas por `auth-jwt`. T01 agrega dos consultas en repositorios de `accounts-categories`: acordar los nombres con Jhostin (no bloquea). |

## Progreso

- [x] T01 — Consultas de repositorio
- [x] T02 — `TransactionService`: consultar y crear
- [x] T03 — `TransactionService`: actualizar, eliminar y crear desde recurrente
- [ ] T04 — `RecurringTransactionService`: consultar, crear, actualizar y eliminar [P con T02 y T03]
- [ ] T05 — `RecurringTransactionService`: confirmar
- [ ] T06 — DTOs y mapper de movimientos [P con T02 a T05]
- [ ] T07 — DTOs y mapper de recurrentes [P con T02 a T06]
- [ ] T08 — `TransactionRestController`
- [ ] T09 — `RecurringTransactionRestController`
- [ ] T10 — Datos falsos en `data.sql` [P con T02 a T09]
- [ ] T11 — Carpeta `Transactions` de Postman (bloqueada por `auth-jwt`)
- [ ] T12 — Verificación final (bloqueada por `auth-jwt`)

Orden: T01 va primero. T05 requiere T03 y T04; T08 requiere T03 y T06; T09 requiere T05, T06 y T07; T11 requiere T08, T09 y T10. No se tocan `controller/mvc`, `templates/` ni `WebSecurityConfig`, y las entidades no cambian. Sin anotaciones de Swagger, porque `rest-docs` aún no está en `develop`. Pruebas con `@DisplayName` en español citando CA/RN.

---

## T01 — Consultas de repositorio

**Cubre:** plan §5, HU-07, RN-01, RN-03, RN-10, CA-08, CA-40, CA-41, CA-42, y la lógica de CA-53 y CA-55
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/java/com/icesi/repository/ITransactionRepository.java`
- `[modificar]` `src/main/java/com/icesi/repository/IRecurringTransactionRepository.java`
- `[modificar]` `src/main/java/com/icesi/repository/IFinancialAccountRepository.java`
- `[modificar]` `src/main/java/com/icesi/repository/ICategoryRepository.java`
- `[nuevo]` `src/test/java/com/icesi/repository/TransactionRepositoryTest.java`

**Cambios**

- `ITransactionRepository`: extender `JpaSpecificationExecutor<Transaction>`; agregar `findByIdAndFinancialAccount_AccessAccount_Id`, `existsByRecurringTransaction_Id`, `findAll(Specification, Sort)` con `@EntityGraph` y `sumSignedAmountByAccount`.
- `IRecurringTransactionRepository`: agregar `findByIdAndFinancialAccount_AccessAccount_Id`, `findByFinancialAccount_AccessAccount_IdOrderByNextDateAsc` con `@EntityGraph`, y el `UPDATE` condicional `advanceNextDate` con `@Modifying`.
- `IFinancialAccountRepository`: agregar `findByIdAndAccessAccount_Id`.
- `ICategoryRepository`: agregar `findVisibleById`.
- `TransactionRepositoryTest` (`@DataJpaTest`, con `TestEntityManager`, sin depender de los ids de `data.sql`): los casos del plan §8. Comprueba el riesgo del literal `'I'` contra un campo `Character`; si falla, se pasa como parámetro.

**Validación**

- `./mvnw clean test` en verde.
- `TransactionRepositoryTest` pasa: suma con signo (ingresos menos gastos, admite negativo, `0` sin movimientos, sin otras cuentas), búsqueda por dueño, `advanceNextDate` devuelve `1` y luego `0`, y `findVisibleById` con categoría global, propia y ajena.

**Commit:** `feat(transactions): add transaction and recurring repository queries (transactions T01)`

---

## T02 — `TransactionService`: consultar y crear

**Cubre:** HU-01, HU-02, RN-01, RN-03 a RN-06, RN-15, RN-16, CA-01 a CA-04, CA-07, CA-10 a CA-13, CA-48, CA-49
**Depende de:** T01

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/ITransactionService.java`
- `[nuevo]` `src/main/java/com/icesi/service/impl/TransactionServiceImpl.java`
- `[nuevo]` `src/test/java/com/icesi/mocks/TransactionServiceImplTest.java`
- `[nuevo]` `src/test/java/com/icesi/repository/TransactionFindAllFiltersTest.java` (agregado durante la implementación, a pedido del responsable)

**Cambios**

- Interfaz con `findAll`, `findById` y `create`, con las firmas del plan §6. `TransactionServiceImpl` con `@Service`, `@RequiredArgsConstructor` y `@Transactional(readOnly = true)` a nivel de clase, como `CurrencyServiceImpl`.
- `findAll`: `Specification` con el dueño y los filtros presentes, ordenada por `date` descendente; una cuenta ajena en el filtro devuelve una lista vacía.
- `findById`: ajeno o inexistente → `EntityNotFoundException`.
- `create` (`@Transactional`), en el orden del plan: cuenta ajena → `EntityNotFoundException`; cuenta archivada → `ValidationException`; categoría no visible → `EntityNotFoundException`; fecha futura y soporte en ingreso → `ValidationException`.
- Pruebas: filas de `findAll`, `findById` y `create` del plan §8, con los fixtures del plan §9.
- `TransactionFindAllFiltersTest` (`@DataJpaTest` con `@Import(TransactionServiceImpl.class)`): ejecuta la `Specification` de `findAll` contra H2, porque Mockito no la ejecuta.

**Validación**

- `./mvnw clean test` en verde.
- `TransactionFindAllFiltersTest` pasa: sin filtros, por cuenta, por `from`, por `to`, rango de un día, cuenta ajena, `from` posterior a `to` y otro usuario.
- `TransactionServiceImplTest` pasa, incluidos el 404 por recurso ajeno (CA-04, CA-12, CA-13), el soporte en ingreso (CA-10) y la fecha de hoy aceptada frente a una futura rechazada (CA-49).

**Commit:** `feat(transactions): add transaction queries and creation service (transactions T02)`

---

## T03 — `TransactionService`: actualizar, eliminar y crear desde recurrente

**Cubre:** HU-03, RN-06, RN-08, RN-11, RN-16, RN-17, RN-19, RN-21, CA-15 a CA-18, CA-34, CA-37, CA-47, CA-50, CA-52, CA-54
**Depende de:** T02

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/ITransactionService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/TransactionServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/TransactionServiceImplTest.java`

**Cambios**

- `update` (`@Transactional`): ajeno → `EntityNotFoundException`; **cuenta actual archivada** → `ValidationException`; después, las validaciones de `create` sobre los valores nuevos. Copia los campos editables desde `changes` y nunca la referencia al recurrente.
- `delete` (`@Transactional`): ajeno → `EntityNotFoundException`; cuenta archivada → `ValidationException`. No toca el recurrente.
- `createFromRecurring` (`@Transactional`): toma cuenta y categoría del origen y guarda la referencia; sin descripción, copia la de la plantilla; fecha futura y soporte en ingreso → `ValidationException`.
- Pruebas: filas de `update`, `delete` y `createFromRecurring` del plan §8.

**Validación**

- `./mvnw clean test` en verde.
- `TransactionServiceImplTest` pasa, incluidos `update` hacia y desde una cuenta archivada (CA-54), el cambio de cuenta y categoría sin tocar la referencia (CA-50) y la descripción indicada u omitida (CA-47).

**Commit:** `feat(transactions): add transaction update, delete and recurring creation (transactions T03)`

---

## T04 — `RecurringTransactionService`: consultar, crear, actualizar y eliminar

**Cubre:** HU-04, HU-05, RN-01, RN-03, RN-09, RN-11, RN-15, RN-18, RN-22, CA-20 a CA-22, CA-24, CA-27 a CA-31, CA-48, CA-51
**Depende de:** T01

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/IRecurringTransactionService.java`
- `[nuevo]` `src/main/java/com/icesi/service/impl/RecurringTransactionServiceImpl.java`
- `[nuevo]` `src/test/java/com/icesi/mocks/RecurringTransactionServiceImplTest.java`

**Cambios**

- Interfaz con `findAll`, `findById`, `create`, `update` y `delete`, con las firmas del plan §6.
- `create`: cuenta ajena → `EntityNotFoundException`; cuenta archivada → `ValidationException`; categoría no visible → `EntityNotFoundException`. Asigna estado `A`.
- `update`: ajeno, cuenta ajena o categoría no visible → `EntityNotFoundException`. No modifica movimientos existentes.
- `delete`: ajeno → `EntityNotFoundException`; con movimientos → `ConflictException`.
- `cutoffDate` se guarda sin ninguna regla (RN-22).
- Pruebas: filas de `findAll`, `findById`, `create`, `update` y `delete` del plan §8.

**Validación**

- `./mvnw clean test` en verde.
- `RecurringTransactionServiceImplTest` pasa, incluidos el estado inicial `A` (CA-51), el `409` con movimientos sin eliminar nada (CA-30) y el 404 por recurso ajeno (CA-22, CA-27, CA-31).

**Commit:** `feat(transactions): add recurring transaction service (transactions T04)`

---

## T05 — `RecurringTransactionService`: confirmar

**Cubre:** HU-06, RN-07, RN-08, RN-13, RN-14, RN-15, RN-16, RN-20, CA-33, CA-35, CA-36, CA-38, CA-44 a CA-46, CA-48, CA-53, CA-55, CA-56
**Depende de:** T03, T04

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/IRecurringTransactionService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/RecurringTransactionServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/RecurringTransactionServiceImplTest.java`

**Cambios**

- `confirm` (`@Transactional`), con el flujo del plan §6, en este orden: recurrente ajeno o inexistente → `EntityNotFoundException`; estado distinto de `A` → `ValidationException`; cuenta archivada → `ValidationException`; `occurrence` distinta de `nextDate` → `ConflictException`; `createFromRecurring`; cálculo de la nueva fecha; `advanceNextDate`, y si devuelve `0` → `ConflictException`.
- Nueva fecha (RN-14): `S` → `plusWeeks(1)`, `Q` → `plusDays(15)`, `M` → `plusMonths(1)`, `T` → `plusMonths(3)`, `SM` → `plusMonths(6)`, `A` → `plusMonths(12)`.
- Pruebas: filas de `confirm` del plan §8, con una prueba parametrizada por frecuencia.

**Validación**

- `./mvnw clean test` en verde.
- `RecurringTransactionServiceImplTest` pasa, incluidos 2026-10-01 → 2026-11-01 con fecha real 2026-10-05 (CA-35), 2026-11-01 → 2026-11-16 (CA-45), 2027-01-31 → 2027-02-28 (CA-46), y que los casos rechazados no crean movimiento ni avanzan la fecha (CA-44, CA-53).

**Commit:** `feat(transactions): add recurring transaction confirmation (transactions T05)`

---

## T06 — DTOs y mapper de movimientos

**Cubre:** plan §3 y §4, CA-03, RN-02, RN-08
**Depende de:** —

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/request/TransactionRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/request/ConfirmRecurringRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/TransactionResponse.java`
- `[nuevo]` `src/main/java/com/icesi/mapper/TransactionMapper.java`
- `[nuevo]` `src/test/java/com/icesi/mapper/TransactionMapperTest.java`

**Cambios**

- Records del plan §3, con validaciones y mensajes en español.
- `TransactionMapper` (`@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)`): `entityToDto`, `dtoToEntity(TransactionRequest)` y `dtoToEntity(ConfirmRecurringRequest)`, con los `@Mapping` del plan §4.
- Pruebas: aplanado de cuenta, categoría y referencia al recurrente; campos ignorados; `occurrence` no pasa a la entidad.

**Validación**

- `./mvnw clean test` en verde.
- `TransactionMapperTest` pasa, y MapStruct compila sin propiedades sin mapear.

**Commit:** `feat(transactions): add transaction DTOs and mapper (transactions T06)`

---

## T07 — DTOs y mapper de recurrentes

**Cubre:** plan §3 y §4, CA-21, RN-02, RN-12, RN-18
**Depende de:** —

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/request/RecurringTransactionRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/request/RecurringTransactionUpdateRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/RecurringTransactionResponse.java`
- `[nuevo]` `src/main/java/com/icesi/mapper/RecurringTransactionMapper.java`
- `[nuevo]` `src/test/java/com/icesi/mapper/RecurringTransactionMapperTest.java`

**Cambios**

- Records del plan §3, con validaciones y mensajes en español. `RecurringTransactionRequest` no recibe estado (RN-18); `RecurringTransactionUpdateRequest` sí.
- `RecurringTransactionMapper`: `entityToDto`, `dtoToEntity(RecurringTransactionRequest)` y `dtoToEntity(RecurringTransactionUpdateRequest)`, con los `@Mapping` del plan §4.
- Pruebas: aplanado de cuenta y categoría, conversión de `status` de `String` a `Character`, y campos ignorados.

**Validación**

- `./mvnw clean test` en verde.
- `RecurringTransactionMapperTest` pasa, y MapStruct compila sin propiedades sin mapear.

**Commit:** `feat(transactions): add recurring transaction DTOs and mapper (transactions T07)`

---

## T08 — `TransactionRestController`

**Cubre:** E1 a E5, HU-01 a HU-03, RN-01, RN-02, CA-01, CA-03 a CA-07, CA-09, CA-10, CA-14, CA-17 a CA-19; en `rest-foundation`: CA-05, CA-06 y CA-15 de extremo a extremo
**Depende de:** T03, T06

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/controller/rest/TransactionRestController.java`
- `[nuevo]` `src/test/java/com/icesi/controller/rest/TransactionRestControllerTest.java`

**Cambios**

- E1 a E5 bajo `/rest/transactions`, con `@PreAuthorize` en cada método (`FINANCE_READ` o `FINANCE_WRITE`) y `@AuthenticationPrincipal SecurityUser`. Las listas se convierten con `.stream().map(mapper::entityToDto).toList()`. Sin reglas de negocio ni repositorios.
- `201` con `Location` en E3 y `204` sin cuerpo en E5.
- `TransactionRestControllerTest` (`@SpringBootTest @AutoConfigureMockMvc`): filas de movimientos del plan §8, con `.with(user(new SecurityUser(...)))` y el servicio con `@MockitoBean`.

**Validación**

- `./mvnw clean test` en verde.
- `TransactionRestControllerTest` pasa: `401` sin usuario, `403` con `ProblemDetail` sin llamar al servicio, `400` con `errors` por campo, `201` con `Location`, `204`, y `404` y `400` desde `RestExceptionHandler`.
- El servicio recibe el `id` del `SecurityUser` (RN-01).

**Commit:** `feat(transactions): add transaction REST controller (transactions T08)`

---

## T09 — `RecurringTransactionRestController`

**Cubre:** E6 a E11, HU-04 a HU-06, RN-01, RN-02, CA-20 a CA-24, CA-26, CA-29 a CA-33, CA-38, CA-39, CA-43, CA-44, CA-53
**Depende de:** T05, T06, T07

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/controller/rest/RecurringTransactionRestController.java`
- `[nuevo]` `src/test/java/com/icesi/controller/rest/RecurringTransactionRestControllerTest.java`

**Cambios**

- E6 a E11 bajo `/rest/recurring-transactions`, con `@PreAuthorize` en cada método (`FINANCE_READ` o `FINANCE_WRITE`) y `@AuthenticationPrincipal SecurityUser`.
- E11 responde `201` con `Location` del movimiento creado, y usa `TransactionMapper` para el cuerpo.
- `RecurringTransactionRestControllerTest` (`@SpringBootTest @AutoConfigureMockMvc`): filas de recurrentes del plan §8, con `.with(user(new SecurityUser(...)))` y los servicios con `@MockitoBean`.

**Validación**

- `./mvnw clean test` en verde.
- `RecurringTransactionRestControllerTest` pasa: `403` sin permiso, `400` por frecuencia o estado inválidos y por confirmación sin monto, fecha u ocurrencia, `201` con `Location` al confirmar, y `404` y `409` desde `RestExceptionHandler`.

**Commit:** `feat(transactions): add recurring transaction REST controller (transactions T09)`

---

## T10 — Datos falsos en `data.sql`

**Cubre:** plan §9; datos de CA-06, CA-23, CA-48 y CA-54 para Postman
**Depende de:** —

**Archivos**

- `[modificar]` `src/main/resources/data.sql`

**Cambios**

- Agregar al final los `INSERT` del plan §9: el usuario `sin.permisos@icesi.edu.co` sin roles, con el mismo hash de `laura.perez`; la cuenta `Cuenta Archivada` con estado `R` de la cuenta de acceso 2; y un movimiento de septiembre en esa cuenta, con la categoría Transporte.
- No modificar ni reordenar los datos existentes.

**Validación**

- `./mvnw clean test` en verde, incluido `FinanzasPersonalesApplicationTests`, que carga `data.sql`.
- La aplicación arranca en perfil `dev` y la cuenta archivada queda con el id que usará `archivedAccountId`.

**Commit:** `chore(transactions): add seed data for transaction scenarios (transactions T10)`

---

## T11 — Carpeta `Transactions` de Postman

**Cubre:** plan §10; flujo completo con token real
**Depende de:** T08, T09, T10
**Bloqueada por:** `auth-jwt` (crea la colección, la carpeta `0 - Login` y el login)

**Archivos**

- `[modificar]` `src/test/postman/finanzas-personales.postman_collection.json` (exportado desde el workspace compartido; no se edita a mano)

**Cambios**

- Crear la carpeta `Transactions` con `Casos felices` (peticiones 1 a 10) y `Casos de error` (peticiones 11 a 30), en el orden del plan §10.
- Cada petición lleva un script post-response con `pm.test` del código HTTP y del cuerpo; los ids se guardan con `pm.collectionVariables.set`.
- Variables de colección: `transactionId`, `recurringId`, `recurringNextDate`, `confirmedTransactionId`, `tokenNoPermissions` y `archivedAccountId`.
- Si `GET /rest/accounts/{id}/balance` ya existe, agregar las comprobaciones del saldo después de las peticiones 1, 5, 9 y 27 (CA-08, CA-17, CA-25, CA-36).

**Validación**

- `0 - Login` y `Transactions` pasan sin fallos en el Collection Runner, sobre una base `dev` recién iniciada.
- Los recursos creados quedan eliminados al final de la carpeta.

**Commit:** `test(transactions): add Postman folder for transactions (transactions T11)`

---

## T12 — Verificación final

**Cubre:** todo el feature
**Depende de:** T01 a T11
**Bloqueada por:** `auth-jwt`

**Validación**

- [ ] `./mvnw clean verify` en verde, revisando en el informe de JaCoCo la cobertura de `TransactionServiceImpl` y `RecurringTransactionServiceImpl`.
- [ ] Carpeta de Postman del feature ejecutada en el Collection Runner sobre una base recién iniciada, sin fallos.
- [ ] (Solo si `rest-docs` ya está en `develop`) Todos los endpoints aparecen documentados en `/finanzas-personales/swagger-ui.html`.
- [ ] El login y las pantallas del MVC siguen funcionando.
- [ ] Toda HU y RN de la spec está cubierta (tabla de trazabilidad del plan).
- [ ] Estados actualizados: spec, plan y tasks → `Implementado`.

**Commit:** `chore(transactions): verify feature (transactions T12)` (solo si hubo cambios)
