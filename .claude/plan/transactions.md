# Plan: Movimientos y movimientos recurrentes

| Campo | Valor |
|-------|-------|
| Slug | `transactions` |
| Spec | [`specs/transactions.md`](../specs/transactions.md) |
| Responsable | B — Daniel |
| Rama | `feature/rest-transactions` |
| Estado | Implementado |
| Última actualización | 2026-11-04 |

## 1. Resumen y trazabilidad

Dos controladores REST delgados sobre dos servicios con las reglas de negocio. Los movimientos se listan con filtros opcionales, sin paginación. Confirmar un recurrente se resuelve en una sola transacción, y un `UPDATE` condicional sobre `next_date` evita los duplicados sin cambiar el modelo. La suma con signo queda en el repositorio para que la use `accounts-categories`.

| HU | Endpoints | Métodos de servicio |
|----|-----------|---------------------|
| HU-01 | E1, E2 | `ITransactionService.findAll`, `findById` |
| HU-02 | E3 | `ITransactionService.create` |
| HU-03 | E4, E5 | `ITransactionService.update`, `delete` |
| HU-04 | E6, E7 | `IRecurringTransactionService.findAll`, `findById` |
| HU-05 | E8, E9, E10 | `IRecurringTransactionService.create`, `update`, `delete` |
| HU-06 | E11 | `IRecurringTransactionService.confirm`, `ITransactionService.createFromRecurring` |
| HU-07 | Sin ruta | `ITransactionRepository.sumSignedAmountByAccount` |

## 2. Contrato de la API

Base: `/finanzas-personales/rest`

Todos los endpoints pueden responder también `401`, y `403` si falta el permiso.

| # | Verbo y ruta | Permiso | Request | Response | Éxito | Otros errores |
|---|--------------|---------|---------|----------|-------|---------------|
| E1 | `GET /transactions?accountId&from&to` | `hasAuthority('FINANCE_READ')` | — | `List<TransactionResponse>` | 200 | 400 |
| E2 | `GET /transactions/{id}` | `hasAuthority('FINANCE_READ')` | — | `TransactionResponse` | 200 | 404 |
| E3 | `POST /transactions` | `hasAuthority('FINANCE_WRITE')` | `TransactionRequest` | `TransactionResponse` | 201 + `Location` | 400, 404 |
| E4 | `PUT /transactions/{id}` | `hasAuthority('FINANCE_WRITE')` | `TransactionRequest` | `TransactionResponse` | 200 | 400, 404 |
| E5 | `DELETE /transactions/{id}` | `hasAuthority('FINANCE_WRITE')` | — | — | 204 | 400, 404 |
| E6 | `GET /recurring-transactions` | `hasAuthority('FINANCE_READ')` | — | `List<RecurringTransactionResponse>` | 200 | — |
| E7 | `GET /recurring-transactions/{id}` | `hasAuthority('FINANCE_READ')` | — | `RecurringTransactionResponse` | 200 | 404 |
| E8 | `POST /recurring-transactions` | `hasAuthority('FINANCE_WRITE')` | `RecurringTransactionRequest` | `RecurringTransactionResponse` | 201 + `Location` | 400, 404 |
| E9 | `PUT /recurring-transactions/{id}` | `hasAuthority('FINANCE_WRITE')` | `RecurringTransactionUpdateRequest` | `RecurringTransactionResponse` | 200 | 400, 404 |
| E10 | `DELETE /recurring-transactions/{id}` | `hasAuthority('FINANCE_WRITE')` | — | — | 204 | 404, 409 |
| E11 | `POST /recurring-transactions/{id}/confirm` | `hasAuthority('FINANCE_WRITE')` | `ConfirmRecurringRequest` | `TransactionResponse` | 201 + `Location` del movimiento | 400, 404, 409 |

E1 devuelve la lista ordenada por `date` descendente. Los filtros son opcionales.

Ejemplo de E11, `POST /recurring-transactions/1/confirm`:

```json
{ "amount": 99000.00, "date": "2026-11-01", "occurrence": "2026-11-01", "description": "Pago de noviembre" }
```

```json
{
  "id": 3, "amount": 99000.00, "date": "2026-11-01", "description": "Pago de noviembre", "receiptImage": null,
  "financialAccountId": 2, "financialAccountName": "Nequi Personal",
  "categoryId": 4, "categoryName": "Gimnasio y Deporte", "categoryType": "G",
  "recurringTransactionId": 1
}
```

## 3. DTOs (`dto/request`, `dto/response`)

Todos los mensajes de validación van en español. Las constantes de mensajes se definen al implementar.

```java
public record TransactionRequest(
        @NotNull(message = "La cuenta es obligatoria.") Long financialAccountId,
        @NotNull(message = "La categoría es obligatoria.") Long categoryId,
        @NotNull(message = "El monto es obligatorio.")
        @Positive(message = "El monto debe ser mayor que cero.")
        @Digits(integer = 12, fraction = 2, message = "El monto admite máximo 12 enteros y 2 decimales.") BigDecimal amount,
        @NotNull(message = "La fecha es obligatoria.") LocalDate date,
        @Size(max = 255, message = "La descripción admite máximo 255 caracteres.") String description,
        @Size(max = 1024, message = "El soporte admite máximo 1024 caracteres.") String receiptImage
) {}

public record RecurringTransactionRequest(
        @NotNull Long financialAccountId,
        @NotNull Long categoryId,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 255) String description,
        @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal amount,
        @NotBlank @Pattern(regexp = "S|Q|M|T|SM|A") String frequency,
        @NotNull LocalDate cutoffDate,
        @NotNull LocalDate nextDate
) {}

// Los mismos campos de RecurringTransactionRequest, más:
public record RecurringTransactionUpdateRequest(
        /* ... */,
        @NotBlank @Pattern(regexp = "A|S|B") String status
) {}

public record ConfirmRecurringRequest(
        @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal amount,
        @NotNull LocalDate date,
        @NotNull LocalDate occurrence,
        @Size(max = 255) String description,
        @Size(max = 1024) String receiptImage
) {}

public record TransactionResponse(
        Long id, BigDecimal amount, LocalDate date, String description, String receiptImage,
        Long financialAccountId, String financialAccountName,
        Long categoryId, String categoryName, Character categoryType,
        Long recurringTransactionId
) {}

public record RecurringTransactionResponse(
        Long id, String name, String description, BigDecimal amount, String frequency,
        LocalDate cutoffDate, LocalDate nextDate, Character status,
        Long financialAccountId, String financialAccountName,
        Long categoryId, String categoryName, Character categoryType
) {}
```

## 4. Mappers (`mapper`)

Los dos usan `@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)`.

| Mapper | Método | Notas de `@Mapping` |
|--------|--------|---------------------|
| `TransactionMapper` | `entityToDto` | Aplana `financialAccount.id`, `financialAccount.name`, `category.id`, `category.name`, `category.type` y `recurringTransaction.id` |
| | `dtoToEntity(TransactionRequest)` | Ignora `id`, `financialAccount`, `category` y `recurringTransaction` |
| | `dtoToEntity(ConfirmRecurringRequest)` | Igual que el anterior; `occurrence` no pasa a la entidad |
| `RecurringTransactionMapper` | `entityToDto` | Aplana cuenta y categoría, igual que arriba |
| | `dtoToEntity` | Ignora `id`, `financialAccount`, `category`, `status` y `transactions` |
| | `dtoToEntity(RecurringTransactionUpdateRequest)` | Ignora `id`, `financialAccount`, `category` y `transactions`; `status` pasa de `String` a `Character` |

Las listas se convierten en el controlador: `.stream().map(mapper::entityToDto).toList()`.

## 5. Repositorios

```java
public interface ITransactionRepository
        extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    Optional<Transaction> findByIdAndFinancialAccount_AccessAccount_Id(Long id, Long accessAccountId);

    boolean existsByRecurringTransaction_Id(Long recurringTransactionId);

    @Override
    @EntityGraph(attributePaths = {"financialAccount", "category"})
    List<Transaction> findAll(Specification<Transaction> spec, Sort sort);

    // La usa IBalanceService (accounts-categories).
    @Query("""
            SELECT COALESCE(SUM(CASE WHEN c.type = 'I' THEN t.amount ELSE -t.amount END), 0)
            FROM Transaction t JOIN t.category c
            WHERE t.financialAccount.id = :financialAccountId
            """)
    BigDecimal sumSignedAmountByAccount(@Param("financialAccountId") Long financialAccountId);
}

public interface IRecurringTransactionRepository extends JpaRepository<RecurringTransaction, Long> {

    Optional<RecurringTransaction> findByIdAndFinancialAccount_AccessAccount_Id(Long id, Long accessAccountId);

    @EntityGraph(attributePaths = {"financialAccount", "category"})
    List<RecurringTransaction> findByFinancialAccount_AccessAccount_IdOrderByNextDateAsc(Long accessAccountId);

    // Devuelve 1 si avanzó y 0 si otra confirmación ganó primero.
    @Modifying
    @Query("""
            UPDATE RecurringTransaction r SET r.nextDate = :newNextDate
            WHERE r.id = :id AND r.nextDate = :expectedNextDate
            """)
    int advanceNextDate(@Param("id") Long id,
                        @Param("expectedNextDate") LocalDate expectedNextDate,
                        @Param("newNextDate") LocalDate newNextDate);
}
```

**Consultas en repositorios de `accounts-categories` (coordinar con Jhostin):**

```java
// IFinancialAccountRepository
Optional<FinancialAccount> findByIdAndAccessAccount_Id(Long id, Long accessAccountId);

// ICategoryRepository
@Query("""
        SELECT c FROM Category c
        WHERE c.id = :id AND (c.accessAccount IS NULL OR c.accessAccount.id = :accessAccountId)
        """)
Optional<Category> findVisibleById(@Param("id") Long id, @Param("accessAccountId") Long accessAccountId);
```

## 6. Servicios

```java
public interface ITransactionService {
    List<Transaction> findAll(Long accessAccountId, Long financialAccountId, LocalDate from, LocalDate to);
    Transaction findById(Long accessAccountId, Long id);
    Transaction create(Long accessAccountId, Transaction transaction, Long financialAccountId, Long categoryId);
    Transaction update(Long accessAccountId, Long id, Transaction changes, Long financialAccountId, Long categoryId);
    void delete(Long accessAccountId, Long id);
    Transaction createFromRecurring(RecurringTransaction origin, Transaction draft);
}

public interface IRecurringTransactionService {
    List<RecurringTransaction> findAll(Long accessAccountId);
    RecurringTransaction findById(Long accessAccountId, Long id);
    RecurringTransaction create(Long accessAccountId, RecurringTransaction recurring, Long financialAccountId, Long categoryId);
    RecurringTransaction update(Long accessAccountId, Long id, RecurringTransaction changes, Long financialAccountId, Long categoryId);
    void delete(Long accessAccountId, Long id);
    Transaction confirm(Long accessAccountId, Long id, Transaction draft, LocalDate occurrence);
}
```

Clases: `TransactionServiceImpl` y `RecurringTransactionServiceImpl`, con `@Transactional(readOnly = true)` a nivel de clase, como `CurrencyServiceImpl`.

| Método | Reglas | Validaciones y excepciones, en orden | Tx |
|--------|--------|--------------------------------------|----|
| `Transaction.findAll` | RN-01 | Arma una `Specification` con el dueño y los filtros presentes, y ordena por `date` descendente. Una cuenta ajena en el filtro devuelve una lista vacía. | Lectura |
| `Transaction.findById` | RN-01 | Ajeno o inexistente → `EntityNotFoundException` | Lectura |
| `Transaction.create` | RN-03 a RN-06, RN-15, RN-16 | Cuenta ajena → `EntityNotFoundException`; cuenta archivada → `ValidationException`; categoría no visible → `EntityNotFoundException`; fecha futura y soporte en ingreso → `ValidationException` | `@Transactional` |
| `Transaction.update` | RN-03, RN-06, RN-16, RN-17, RN-21 | Ajeno → `EntityNotFoundException`; **cuenta actual archivada** → `ValidationException`; después, las mismas validaciones de `create` sobre los valores nuevos. Copia los campos editables; nunca la referencia al recurrente. | `@Transactional` |
| `Transaction.delete` | RN-11, RN-19, RN-21 | Ajeno → `EntityNotFoundException`; cuenta archivada → `ValidationException`. No toca el recurrente. | `@Transactional` |
| `Transaction.createFromRecurring` | RN-05, RN-06, RN-08, RN-16 | Toma cuenta y categoría del origen y guarda la referencia. Sin descripción, copia la de la plantilla. Fecha futura y soporte en ingreso → `ValidationException` | `@Transactional` |
| `Recurring.findAll`, `findById` | RN-01 | Ajeno o inexistente → `EntityNotFoundException` | Lectura |
| `Recurring.create` | RN-03, RN-15, RN-18, RN-22 | Cuenta ajena → `EntityNotFoundException`; cuenta archivada → `ValidationException`; categoría no visible → `EntityNotFoundException`. Asigna estado `A`. | `@Transactional` |
| `Recurring.update` | RN-03, RN-09, RN-22 | Ajeno, cuenta ajena o categoría no visible → `EntityNotFoundException`. No modifica movimientos existentes. | `@Transactional` |
| `Recurring.delete` | RN-11 | Ajeno → `EntityNotFoundException`; con movimientos → `ConflictException` | `@Transactional` |
| `Recurring.confirm` | RN-07, RN-08, RN-13 a RN-16, RN-20 | Ver el flujo siguiente | `@Transactional` |

**Flujo de `confirm`:**

1. Busca el recurrente del usuario; si no existe o es ajeno → `EntityNotFoundException`.
2. Estado distinto de `A` → `ValidationException`.
3. Cuenta archivada → `ValidationException`.
4. `occurrence` distinta de `nextDate` → `ConflictException`.
5. `createFromRecurring` valida la fecha y el soporte, y guarda el movimiento.
6. Calcula la nueva fecha y llama a `advanceNextDate(id, occurrence, nueva)`.
7. Si devuelve `0` → `ConflictException`; la transacción se revierte y el movimiento no queda guardado.

**Cálculo de la nueva fecha (RN-14):** `S` → `plusWeeks(1)`, `Q` → `plusDays(15)`, `M` → `plusMonths(1)`, `T` → `plusMonths(3)`, `SM` → `plusMonths(6)`, `A` → `plusMonths(12)`. `plusMonths` ya usa el último día del mes cuando el día no existe.

**Controladores (`controller/rest`):** `TransactionRestController` y `RecurringTransactionRestController`. Toman el usuario con `@AuthenticationPrincipal SecurityUser`, convierten con el mapper y arman el `ResponseEntity`. No tienen reglas de negocio ni usan repositorios.

## 7. Seguridad y configuración

Ninguno en este feature. Se apoya en `rest-foundation` y `auth-jwt`.

Las anotaciones de Swagger no se agregan todavía: springdoc no está en el classpath y no compilarían. Se agregan cuando `rest-docs` entre a `develop`.

## 8. Estrategia de pruebas

`@DisplayName` en español. Las clases de servicio van en `src/test/java/com/icesi/mocks/`.

**`TransactionServiceImplTest`** (Mockito)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `findAll` con y sin filtros | CA-01, CA-02 | Consulta con `Specification` y devuelve la lista |
| `findById` propio | CA-03 | Devuelve el movimiento |
| `findById` ajeno o inexistente | CA-04, RN-01 | `EntityNotFoundException` |
| `create` válido, con categoría global y propia | CA-07 | Guarda con cuenta y categoría |
| `create` gasto con soporte | CA-11 | Guarda el soporte |
| `create` ingreso con soporte | CA-10, RN-06 | `ValidationException`; no guarda |
| `create` con cuenta ajena | CA-12 | `EntityNotFoundException` |
| `create` con categoría ajena | CA-13 | `EntityNotFoundException` |
| `create` con cuenta archivada | CA-48, RN-15 | `ValidationException` |
| `create` con fecha futura, y con fecha de hoy | CA-49, RN-16 | `ValidationException`; hoy se acepta |
| `update` válido, cambiando cuenta y categoría | CA-15, CA-50 | Actualiza; la referencia al recurrente no cambia |
| `update` a ingreso conservando soporte | CA-16 | `ValidationException` |
| `update` ajeno | CA-18 | `EntityNotFoundException` |
| `update` sobre cuenta archivada y hacia cuenta archivada | CA-54, RN-21 | `ValidationException` |
| `delete` propio | CA-17 | Elimina |
| `delete` ajeno | CA-18 | `EntityNotFoundException` |
| `delete` en cuenta archivada | CA-54 | `ValidationException`; no elimina |
| `createFromRecurring` copia la categoría y la referencia | CA-33, CA-34 | Valores de la plantilla |
| `createFromRecurring` con y sin descripción | CA-47 | Usa la indicada o copia la de la plantilla |
| `createFromRecurring` ingreso con soporte | CA-37 | `ValidationException` |

**`RecurringTransactionServiceImplTest`** (Mockito)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `findAll` y `findById` propio | CA-20, CA-21 | Devuelve solo lo propio |
| `findById` ajeno | CA-22 | `EntityNotFoundException` |
| `create` válido | CA-24, CA-51, RN-18 | Guarda con estado `A` |
| `create` con cuenta o categoría ajena | CA-27 | `EntityNotFoundException` |
| `create` con cuenta archivada | CA-48 | `ValidationException` |
| `update` válido | CA-28 | Actualiza solo la plantilla |
| `update` ajeno | CA-31 | `EntityNotFoundException` |
| `delete` sin movimientos | CA-29 | Elimina |
| `delete` con movimientos | CA-30 | `ConflictException`; no elimina |
| `delete` ajeno | CA-31 | `EntityNotFoundException` |
| `confirm` válido, también por adelantado | CA-33, CA-36 | Crea el movimiento y avanza la fecha |
| `confirm` en cada frecuencia (parametrizada) | RN-14, CA-35, CA-45 | Nueva fecha correcta |
| `confirm` el 2027-01-31, mensual | CA-46 | 2027-02-28 |
| `confirm` en estado `S` y `B` | CA-44, RN-13 | `ValidationException`; no crea ni avanza |
| `confirm` ajeno | CA-38 | `EntityNotFoundException` |
| `confirm` con cuenta archivada | CA-48 | `ValidationException` |
| `confirm` con ocurrencia distinta | CA-53, RN-20 | `ConflictException`; no crea ni avanza |
| `confirm` cuando `advanceNextDate` devuelve 0 | CA-55 | `ConflictException` |
| `confirm` de nuevo con la nueva fecha | CA-56 | Crea otro movimiento |

**`TransactionRepositoryTest`** (`@DataJpaTest`, en `src/test/java/com/icesi/repository/`)

Mockito no ejecuta JPQL, así que estas consultas se prueban contra H2.

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Suma con ingresos y gastos | CA-08, CA-40 | Ingresos menos gastos; admite negativo |
| Suma de una cuenta sin movimientos | CA-41 | `0` |
| Suma con movimientos en otras cuentas | CA-42 | No los incluye |
| Búsqueda por id y dueño | RN-01 | Vacío para otro usuario |
| `advanceNextDate` con la fecha correcta, y repetido | CA-53, CA-55 | `1` y luego `0` |
| `findVisibleById` con categoría global, propia y ajena | RN-03 | Encuentra las dos primeras; vacío en la ajena |

**`TransactionMapperTest` y `RecurringTransactionMapperTest`**: aplanado de cuenta y categoría, conversión de `status`, y campos ignorados.

**`TransactionRestControllerTest` y `RecurringTransactionRestControllerTest`** (`@SpringBootTest @AutoConfigureMockMvc`, en `src/test/java/com/icesi/controller/rest/`)

Prueban la capa HTTP sin depender de `auth-jwt`. El usuario se simula con `.with(user(new SecurityUser(...)))`. La cadena `/rest/**`, `@PreAuthorize`, la validación, los mappers y `RestExceptionHandler` son los reales; los servicios se reemplazan con `@MockitoBean`, porque sus reglas ya se prueban arriba.

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Sin usuario, en lectura y escritura | CA-05 | `401` |
| Sin `FINANCE_READ` al consultar | CA-06, CA-23 | `403` con `ProblemDetail`; no llama al servicio |
| Sin `FINANCE_WRITE` al crear, actualizar, eliminar o confirmar | CA-14, CA-32, CA-39 | `403` con `ProblemDetail`; no llama al servicio |
| Movimiento con monto en cero, negativo, con 3 decimales o sin campos obligatorios, al crear y al actualizar | CA-09, CA-19 | `400` con `errors` por campo; no llama al servicio |
| Recurrente con frecuencia o estado inválidos, monto no positivo o sin campos obligatorios | CA-26 | `400` con `errors` por campo |
| Confirmación sin monto, fecha u ocurrencia, o con monto no positivo | CA-43 | `400` con `errors` por campo |
| Listar y consultar por id | CA-01, CA-03, CA-20, CA-21 | `200` con cuenta y categoría aplanadas |
| El servicio recibe el id del usuario autenticado | RN-01, RN-02 | Se verifica la llamada con el `id` del `SecurityUser` |
| Crear un movimiento y un recurrente | CA-07, CA-24 | `201` con `Location` |
| Confirmar | CA-33 | `201` con `Location` del movimiento creado |
| Eliminar | CA-17, CA-29 | `204` sin cuerpo |
| El servicio lanza `EntityNotFoundException` | CA-04, CA-18, CA-22, CA-31, CA-38 | `404` con `ProblemDetail` |
| El servicio lanza `ValidationException` | CA-10, CA-44 | `400` con `ProblemDetail` |
| El servicio lanza `ConflictException` | CA-30, CA-53 | `409` con `ProblemDetail` |

**Lo que estas pruebas no cubren:**

- **El token real** (login, firma y vencimiento) **y el flujo completo contra la base de datos:** se comprueban en Postman cuando exista `auth-jwt`.
- **CA-55 con hilos simultáneos reales:** se prueba la lógica del `UPDATE` condicional, pero no dos peticiones paralelas, porque esa prueba sería inestable.

## 9. Datos falsos

**Fixtures de prueba:** métodos `buildAccessAccount()`, `buildAccount(status)`, `buildCategory(type)`, `buildTransaction()`, `buildRecurring(frequency, status, nextDate)` y `buildSecurityUser(id, permisos)`. Las pruebas `@DataJpaTest` crean sus propios datos con `TestEntityManager` y no dependen de los ids de `data.sql`.

**`data.sql` (dev), agregado al final.** Hace falta porque la semilla no tiene un usuario sin permisos financieros (para el `403`) ni una cuenta archivada:

```sql
-- transactions: usuario sin roles, para probar 403. Contraseña: password123
INSERT INTO access_accounts (email, password_hash, full_name, photo, status, registration_date)
VALUES ('sin.permisos@icesi.edu.co', '<el mismo hash de laura.perez>', 'Usuario Sin Permisos', NULL, 'A', '2026-02-15');

-- transactions: cuenta archivada de la cuenta de acceso 2, con un movimiento
INSERT INTO financial_accounts (access_account_id, financial_account_type_id, name, initial_balance, status)
VALUES (2, 1, 'Cuenta Archivada', 50000.00, 'R');

INSERT INTO transactions (financial_account_id, category_id, recurring_transaction_id, amount, date, description, receipt_image)
VALUES (
    (SELECT id FROM financial_accounts WHERE name = 'Cuenta Archivada'),
    2, NULL, 10000.00, '2026-09-15', 'Movimiento en cuenta archivada', NULL
);
```

El movimiento usa Transporte en septiembre para no alterar los presupuestos semilla de octubre.

## 10. Postman (carpeta `Transactions`)

Colección: `src/test/postman/finanzas-personales.postman_collection.json`. **Bloqueada por `auth-jwt`**, que crea la colección y la carpeta `0 - Login`.

Las rutas se escriben completas (`{{baseUrl}}/rest/transactions`) y cada request lleva `Authorization: Bearer {{tokenUser}}`, salvo donde se indica otra cosa. Las fechas son fijas para no depender del día de la ejecución. Los movimientos de prueba usan Transporte (categoría 2), que no tiene presupuesto semilla.

Variables de colección de este feature: `transactionId`, `recurringId`, `recurringNextDate`, `confirmedTransactionId`, `tokenNoPermissions` y `archivedAccountId`.

**`Casos felices`**

| Orden | Request | Variables | Tests |
|-------|---------|-----------|-------|
| 1 | `POST /rest/transactions` gasto con soporte | guarda `transactionId` | 201, `Location`, soporte |
| 2 | `GET /rest/transactions?accountId=2&from=2026-10-01&to=2026-10-31` | — | 200, solo cuenta 2 y en rango |
| 3 | `GET /rest/transactions/{{transactionId}}` | — | 200, campos iguales |
| 4 | `PUT /rest/transactions/{{transactionId}}` | — | 200, monto nuevo |
| 5 | `POST /rest/recurring-transactions` mensual | guarda `recurringId`, `recurringNextDate` | 201, estado `A` |
| 6 | `GET /rest/recurring-transactions` | — | 200, solo propios |
| 7 | `GET /rest/recurring-transactions/{{recurringId}}` | — | 200 |
| 8 | `PUT /rest/recurring-transactions/{{recurringId}}` | — | 200 |
| 9 | `POST /rest/recurring-transactions/{{recurringId}}/confirm` válido | guarda `confirmedTransactionId` | 201, categoría copiada, referencia |
| 10 | `GET /rest/recurring-transactions/{{recurringId}}` | actualiza `recurringNextDate` | Fecha avanzó un mes |

**`Casos de error`**

Las últimas cuatro peticiones son la limpieza de la carpeta: necesitan que ya hayan corrido los errores que usan esos recursos.

| Orden | Request | Variables | Tests |
|-------|---------|-----------|-------|
| 11 | `POST /rest/public/auth/login` como `sin.permisos` | guarda `tokenNoPermissions` | 200 |
| 12 | `POST /rest/transactions` ingreso (categoría 3) con soporte | — | 400 |
| 13 | `POST /rest/transactions` con monto 0 | — | 400, `errors.amount` |
| 14 | `POST /rest/transactions` con fecha `2099-01-01` | — | 400 |
| 15 | `POST /rest/transactions` en la cuenta archivada | usa `archivedAccountId` | 400 |
| 16 | `POST /rest/transactions` en la cuenta 3 (de Mateo) | — | 404 |
| 17 | `GET /rest/transactions/{{transactionId}}` sin token | — | 401 |
| 18 | `GET /rest/transactions` con `tokenNoPermissions` | — | 403 |
| 19 | `POST .../{{recurringId}}/confirm` sin `occurrence` | — | 400 |
| 20 | `POST .../{{recurringId}}/confirm` con fecha `2099-01-01` | — | 400 |
| 21 | Repite la petición 9, con la ocurrencia anterior (doble clic) | — | 409 |
| 22 | `DELETE /rest/recurring-transactions/{{recurringId}}` con movimiento | — | 409 |
| 23 | `GET /rest/recurring-transactions/2` (de Mateo) | — | 404 |
| 24 | `POST /rest/recurring-transactions` con `tokenNoPermissions` | — | 403 |
| 25 | `PUT /rest/recurring-transactions/{{recurringId}}` a estado `S` | — | 200 |
| 26 | `POST .../{{recurringId}}/confirm` en estado `S` | — | 400 |
| 27 | `DELETE /rest/transactions/{{confirmedTransactionId}}` | — | 204 |
| 28 | `GET /rest/recurring-transactions/{{recurringId}}` | — | Fecha sin cambios (CA-52) |
| 29 | `DELETE /rest/recurring-transactions/{{recurringId}}` | — | 204 |
| 30 | `DELETE /rest/transactions/{{transactionId}}` | — | 204 |

Si `GET /rest/accounts/{id}/balance` ya existe, se agregan comprobaciones del saldo después de las peticiones 1, 5, 9 y 27 (CA-08, CA-17, CA-25, CA-36).

La colección se exporta desde el workspace compartido a `src/test/postman/`. El JSON no se edita a mano.

## 11. Riesgos y decisiones

**Decisiones**

- **`UPDATE` condicional para el control de duplicados.** Descartados: `@Version`, porque cambia la entidad y la tabla; y una ventana de tiempo o un token, por lo visto en C-11.
- **`Specification` para los filtros de E1.** Descartado: JPQL con `:param IS NULL`, porque PostgreSQL puede fallar al no poder inferir el tipo de un parámetro de fecha nulo.
- **Pruebas MockMvc con usuario simulado.** Así los códigos HTTP y los permisos quedan probados sin esperar a `auth-jwt`. Descartado: dejarlos solo para Postman, que sigue bloqueado.
- **Las reglas de fecha y soporte van en el servicio**, no en anotaciones del DTO, para probarlas con Mockito junto con las demás.
- **Un filtro con cuenta ajena devuelve una lista vacía**, no `404`. La spec no lo define, y así no se revela si la cuenta existe.
- **Un filtro con `from` posterior a `to` devuelve una lista vacía.** La spec no define otra regla, así que no se agrega.

**Riesgos y puntos abiertos**

- **Dependencia para probar:** sin `auth-jwt` no hay token real, así que Postman y la verificación final quedan bloqueados. Mientras tanto, las pruebas MockMvc cubren la capa HTTP.
- **Repositorios de Jhostin:** las dos consultas de la sección 5 pueden chocar con las suyas. Hay que acordar los nombres.
- **Literal `'I'` en JPQL contra un campo `Character`:** no lo he ejecutado. La primera tarea lo comprueba con `@DataJpaTest`; si falla, se pasa como parámetro.
- **Zona horaria:** "hoy" usa `LocalDate.now()`, es decir, la hora del servidor. Si Tomcat no está en hora de Colombia, RN-16 puede fallar en la noche.
- **`cutoffDate` informativo por el momento (C-13):** si el equipo define una regla, se agrega en `create` y `update`, o en el paso 6 de `confirm`.
- **Fin de mes:** un recurrente del 31 que pasa a febrero se queda en el 28 en los meses siguientes. Es consecuencia de avanzar desde el valor anterior (C-04).
- **Recurrente hacia una cuenta archivada:** la spec no dice si `update` puede moverlo ahí. Este plan no lo bloquea, porque `confirm` ya lo rechaza después.
- **Datos semilla:** `archivedAccountId` depende del orden de `data.sql`. Si otro integrante agrega cuentas antes, hay que ajustar la variable de colección.

**Cambios propuestos a la memoria:** ninguno.
