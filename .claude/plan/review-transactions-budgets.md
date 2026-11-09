# Plan: Revisión de movimientos y presupuestos

| Campo | Valor |
|-------|-------|
| Slug | `review-transactions-budgets` |
| Spec | [`specs/review-transactions-budgets.md`](../specs/review-transactions-budgets.md) |
| Responsable | B — Daniel |
| Rama | `feature/review-transactions-budgets` |
| Estado | Aprobado |
| Última actualización | 2026-11-09 |

## 1. Resumen y trazabilidad

No hay entidades, tablas ni endpoints nuevos. Se cambian cuatro cosas:

- `GET /rest/transactions` pasa de `List` a `Page`, con dos filtros nuevos (tipo y categoría), orden validado y límites de tamaño fijados en una clase de `config`.
- `GET /rest/recurring-transactions` recibe `status`, con la misma validación que ya usa `FinancialAccountServiceImpl`.
- `BudgetExecution` y `BudgetExecutionResponse` ganan dos campos que se calculan en `BudgetServiceImpl.buildExecution`. `ReportMapper` los pasa solos al resumen del mes.
- `validateDate` usa `PeriodPolicy.BUSINESS_ZONE`.

| HU | Endpoints | Métodos de servicio |
|----|-----------|---------------------|
| HU-01 | `GET /rest/transactions` | `ITransactionService.findAll(accessAccountId, financialAccountId, categoryId, type, from, to, pageable)` |
| HU-02 | `GET /rest/recurring-transactions` | `IRecurringTransactionService.findAll(accessAccountId, status)` |
| HU-03 | `GET /rest/budgets/{id}/execution`, `GET /rest/budgets/execution`, `GET /rest/reports/monthly-summary` | `IBudgetService.getExecution`, `getExecutions` (sin cambio de firma; cambia el record que devuelven) |
| HU-04 | `POST /rest/transactions`, `PUT /rest/transactions/{id}`, `POST /rest/recurring-transactions/{id}/confirm` | `TransactionServiceImpl.validateDate` (privado), usado por `create`, `update` y `createFromRecurring` |

## 2. Contrato de la API

Base: `/finanzas-personales/rest`. Solo se listan los endpoints que cambian; el resto queda como en los planes `transactions`, `budgets` y `reports`.

| # | Verbo y ruta | Permiso | Query params | Response | Éxito | Errores |
|---|--------------|---------|--------------|----------|-------|---------|
| E1 | `GET /transactions` | `hasAuthority('FINANCE_READ')` | `accountId`, `categoryId` (Long), `type` (Character: `I`/`G`), `from`, `to` (`yyyy-MM-dd`), `page` (0 por defecto), `size` (20 por defecto, máx. 100), `sort` (`date` o `amount`, `,asc`/`,desc`; por defecto `date,desc`) | `Page<TransactionResponse>` serializado como `PagedModel` | 200 | 400 (`sort` no permitido, `type` inválido, `from` > `to`, parámetro mal formado), 401, 403 |
| E2 | `GET /recurring-transactions` | `hasAuthority('FINANCE_READ')` | `status` (Character: `A`/`S`/`B`, opcional) | `List<RecurringTransactionResponse>` | 200 | 400 (`status` inválido o mal formado), 401, 403 |
| E3 | `GET /budgets/{id}/execution` | `hasAuthority('FINANCE_READ')` | — | `BudgetExecutionResponse` (+2 campos) | 200 | 401, 403, 404 |
| E4 | `GET /budgets/execution` | `hasAuthority('FINANCE_READ')` | `month`, `year` | `List<BudgetExecutionResponse>` (+2 campos) | 200 | 400, 401, 403 |
| E5 | `GET /reports/monthly-summary` | (sin cambio) | (sin cambio) | `MonthlySummaryResponse`; cada elemento de `budgets` trae los 2 campos | 200 | (sin cambio) |
| E6 | `POST /transactions`, `PUT /transactions/{id}`, `POST /recurring-transactions/{id}/confirm` | (sin cambio) | — | (sin cambio) | (sin cambio) | 400 cuando la fecha es posterior a hoy en America/Bogota |

Ejemplo de E1 (`GET /rest/transactions?type=G&size=2&sort=amount,desc`):

```json
{
  "content": [
    { "id": 7, "amount": 99000.00, "date": "2026-10-12", "description": "Mensualidad", "receiptImage": null,
      "financialAccountId": 2, "financialAccountName": "Cuenta principal",
      "categoryId": 5, "categoryName": "Gimnasio y Deporte", "categoryType": "G", "recurringTransactionId": null },
    { "id": 9, "amount": 10000.00, "date": "2026-10-05", "...": "..." }
  ],
  "page": { "size": 2, "number": 0, "totalElements": 6, "totalPages": 3 }
}
```

Ejemplo de E3 (tope 8000, consumido 10000):

```json
{ "budgetId": 4, "categoryId": 6, "categoryName": "Transporte", "month": 10, "year": 2026,
  "capAmount": 8000.00, "consumedAmount": 10000.00, "availableAmount": -2000.00, "percentage": 125.00,
  "alertLevel": "EXCEEDED", "exceededAmount": 2000.00 }
```

## 3. DTOs (`dto/request`, `dto/response`)

No hay requests nuevos. `TransactionResponse` y `RecurringTransactionResponse` no cambian.

```java
public record BudgetExecutionResponse(
        Long budgetId, Long categoryId, String categoryName, Integer month, Integer year,
        BigDecimal capAmount, BigDecimal consumedAmount, BigDecimal availableAmount, BigDecimal percentage,
        String alertLevel,
        BigDecimal exceededAmount
) {}
```

`alertLevel` va como `String` para que el DTO no dependa de `service/result`. MapStruct convierte el enum con `name()`.

Resultado de servicio (`service/result`):

```java
public enum BudgetAlertLevel { OK, NEAR, EXCEEDED }

public record BudgetExecution(Long budgetId, Long categoryId, String categoryName, Integer month, Integer year,
                              BigDecimal capAmount, BigDecimal consumedAmount, BigDecimal availableAmount,
                              BigDecimal percentage, BudgetAlertLevel alertLevel, BigDecimal exceededAmount) {}
```

## 4. Mappers (`mapper`)

| Mapper | Método | Notas |
|--------|--------|-------|
| `TransactionMapper` | `entityToDto` | Sin cambios. El controlador hace `page.map(mapper::entityToDto)`. |
| `ReportMapper` | `toResponse(BudgetExecution)` | Sin cambios de código: los dos campos nuevos tienen el mismo nombre en el record y en el DTO, y MapStruct convierte `BudgetAlertLevel` → `String`. Hay que comprobarlo en `ReportMapperTest`. |
| — | `BudgetRestController.toResponse` (privado) | Agrega `execution.alertLevel().name()` y `execution.exceededAmount()` al constructor. |

## 5. Repositorios

`ITransactionRepository`: se sobrescribe la versión paginada de `findAll` para cargar cuenta y categoría en la misma consulta, igual que la versión con `Sort`. Esta última queda sin uso desde el servicio y se elimina.

```java
@Override
@EntityGraph(attributePaths = {"financialAccount", "category"})
Page<Transaction> findAll(Specification<Transaction> spec, Pageable pageable);
```

`IRecurringTransactionRepository`: consulta derivada nueva.

```java
@EntityGraph(attributePaths = {"financialAccount", "category"})
List<RecurringTransaction> findByFinancialAccount_AccessAccount_IdAndStatusOrderByNextDateAsc(
        Long accessAccountId, Character status);
```

`IBudgetRepository`: sin cambios (el consumido ya existe).

## 6. Servicios

```java
public interface ITransactionService {
    Page<Transaction> findAll(Long accessAccountId, Long financialAccountId, Long categoryId, Character type,
                              LocalDate from, LocalDate to, Pageable pageable);
    // demás métodos sin cambios
}

public interface IRecurringTransactionService {
    List<RecurringTransaction> findAll(Long accessAccountId, Character status);
    // demás métodos sin cambios
}
```

| Método | Reglas | Validaciones y excepciones | Tx |
|--------|--------|----------------------------|----|
| `TransactionServiceImpl.findAll` | RN-01 a RN-05, RN-12, RN-13 | `type` no nulo y distinto de `I`/`G` → `ValidationException("El tipo debe ser I o G.")`. `from` y `to` no nulos con `from.isAfter(to)` → `ValidationException("La fecha inicial no puede ser posterior a la final.")`. Cada propiedad de `pageable.getSort()` distinta de `date` y `amount` → `ValidationException("Solo se puede ordenar por date o amount.")`. Agrega a la `Specification` `category.type = type` y `category.id = categoryId` si vienen. Al orden pedido le suma `id` descendente como desempate (ver §11) y consulta `findAll(spec, PageRequest.of(page, size, sort))`. | `readOnly` (de la clase) |
| `TransactionServiceImpl.validateDate` | RN-10 | `date.isAfter(LocalDate.now(PeriodPolicy.BUSINESS_ZONE))` → `ValidationException` (mismo mensaje de hoy). | — |
| `RecurringTransactionServiceImpl.findAll` | RN-06, RN-13 | `status == null` → consulta actual. `status` distinto de `A`/`S`/`B` → `ValidationException("El estado debe ser A, S o B.")`. Si no, la consulta derivada nueva. | `readOnly` |
| `BudgetServiceImpl.buildExecution` (privado) | RN-07, RN-08, RN-09 | `exceeded = consumed > cap ? (consumed − cap).setScale(2) : 0.00`. `alertLevel`: `EXCEEDED` si `consumed.compareTo(cap) > 0`; `NEAR` si `consumed × 100 ≥ cap × 80` (con `BigDecimal` y sin redondeo); si no, `OK`. Constante `NEAR_THRESHOLD_PERCENT = 80`. | (del método que lo llama) |

## 7. Seguridad y configuración

- **Nueva clase `config/SpringDataWebConfig`**:
  - `@Configuration` y `@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)`, como manda `conventions.md`.
  - Un `@Bean PageableHandlerMethodArgumentResolverCustomizer` que fija `setMaxPageSize(100)` y `setFallbackPageable(PageRequest.of(0, 20))`.
- **Controlador de movimientos:** el parámetro lleva `@PageableDefault(size = 20, sort = "date", direction = Sort.Direction.DESC) Pageable pageable`.
- **Valores fuera de rango (C-05):** con esto, Spring ajusta `size > 100` a 100, `size < 1` a 20 y `page < 0` a 0.
- **Seguridad:** ningún cambio en `WebSecurityConfig` ni en los permisos.

## 8. Estrategia de pruebas

**`TransactionServiceImplTest`** (`mocks/`). Se actualizan los dos `findAll` existentes a la firma con `Pageable`.

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `findAll` pasa la `Specification` y un `PageRequest` con el orden pedido más `id` descendente | CA-01, CA-09 | `findAll(spec, pageable)` llamado con ese `Pageable` |
| `findAll` con `sort=category` | CA-10, RN-04 | `ValidationException`; el repositorio no se llama |
| `findAll` con `type='X'` | CA-11, RN-13 | `ValidationException` |
| `findAll` con `from` posterior a `to` | CA-12, RN-12 | `ValidationException` |
| `findAll` con `from` igual a `to` | CA-12 | consulta sin error |
| `create` con la fecha de hoy en Bogotá, con la zona por defecto de la JVM fijada en `Etc/GMT+12` (atrasada) | CA-27, RN-10 | se guarda |
| `create` con mañana en Bogotá, con la zona por defecto de la JVM fijada en `Pacific/Kiritimati` (adelantada) | CA-28, RN-10 | `ValidationException` |

La zona por defecto se restaura en `@AfterEach`.

**`TransactionFindAllFiltersTest`** (`repository/`, H2, con `TransactionServiceImpl` real). Se adapta a `Page`.

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Sin filtros, `PageRequest.of(0, 2)` sobre 5 movimientos | CA-01, CA-02 | 2 elementos, `totalElements` 5, `totalPages` 3; la página 1 no repite los de la 0 |
| Por tipo `I` y por tipo `G` | CA-05 | solo movimientos de categorías de ese tipo |
| Por categoría | CA-06 | solo esa categoría |
| Fechas + tipo + categoría + cuenta | CA-08 | intersección |
| Orden `amount,asc` y `amount,desc` | CA-09 | orden por monto |
| Categoría de otro usuario | CA-13, RN-01 | página vacía |
| Página posterior a la última | CA-14 | `content` vacío, totales correctos |
| `fromAfterTo` (existente) | CA-12 | **cambia**: ahora espera `ValidationException` |

Los casos existentes (cuenta, rango, cuenta ajena, otro usuario) se conservan con la nueva firma.

**`TransactionRestControllerTest`**

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `GET` con todos los filtros pasa `categoryId`, `type` y el `Pageable` al servicio | CA-01, CA-08 | `200`; JSON con `$.content[0]`, `$.page.size`, `$.page.totalElements` |
| `GET` sin `page`, `size` ni `sort` | CA-03 | el `Pageable` capturado es página 0, tamaño 20, `date` DESC |
| `size=500` / `size=0` / `page=-1` | CA-30 | tamaño 100 / 20 / página 0; `200` |
| `type=XY` (no es un carácter) | CA-11 | `400` "El valor del parámetro 'type' no es válido." |
| El servicio lanza `ValidationException` | CA-10, CA-12 | `400` con `detail` |
| Sin token / sin `FINANCE_READ` (existentes) | CA-15 | `401` / `403` |

**`RecurringTransactionServiceImplTest`**: `findAll` con `status='A'` usa la consulta nueva (CA-16); sin `status` usa la actual (CA-17); `status='X'` lanza `ValidationException` (CA-18).

**`RecurringTransactionStatusFilterTest`** (`repository/`, H2, nuevo): con recurrentes `A`, `S` y `B` de dos usuarios, filtrar por cada estado devuelve solo los propios de ese estado (CA-16, CA-19).

**`RecurringTransactionRestControllerTest`**: `GET ?status=A` pasa el estado al servicio y responde `200`; `status=AB` responde `400` (CA-18).

**`BudgetServiceImplTest`** (los constructores de `BudgetExecution` de las pruebas existentes se actualizan)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Tope 100000, consumido 0 | CA-24 | `OK`, exceso `0.00` |
| Tope 100000, consumido 79996 (79,996 %, se muestra `80.00`) | CA-21, RN-07 | `OK` |
| Tope 100000, consumido 80000 | CA-21 | `NEAR`, exceso `0.00` |
| Tope 100000, consumido 100000 | CA-23 | `NEAR`, exceso `0.00` |
| Tope 8000, consumido 10000 | CA-22 | `EXCEEDED`, exceso `2000.00` |
| `getExecutions` con dos presupuestos de niveles distintos | CA-25 | cada entrada con su nivel |

**`BudgetRestControllerTest`**: `$.alertLevel` y `$.exceededAmount` presentes en E3 y E4 (CA-20, CA-25).

**`ReportMapperTest`** y **`ReportRestControllerTest`**: actualizar los constructores de `BudgetExecution` y comprobar que `budgets[0].alertLevel` y `budgets[0].exceededAmount` llegan a la respuesta (CA-31). **`ReportServiceImplTest`**: solo actualizar constructores.

## 9. Datos falsos

**Fixtures de prueba:** se reutilizan los de `TransactionFindAllFiltersTest` y `BudgetServiceImplTest`, a los que se agrega:

- una categoría de ingreso y una de otro usuario, para los filtros de tipo y categoría;
- recurrentes en estado `S` y `B`, para `RecurringTransactionStatusFilterTest`.

**`data.sql` (dev):** sin cambios. Los datos actuales ya cubren los tres niveles en Postman: "Gimnasio y Deporte" al 82,5 % queda en `NEAR` y el presupuesto de transporte al 125 % queda en `EXCEEDED`.

## 10. Postman

Los cambios van en las carpetas `2 - Movimientos` y `3 - Presupuestos`, con el mismo procedimiento que se usó en `budgets` y `reports`.

**Cambios a requests existentes**

| Request | Cambio en tests |
|---------|-----------------|
| `2 - Movimientos / 2 - Listar con filtros` | URL agrega `&type=G&categoryId={{seedExpenseCategoryId}}`. Los tests exigen el objeto página (`content` es arreglo y `page.size` es 20) y que todos los elementos sean `G` y de esa categoría. Se quita la tolerancia `Array.isArray`. |
| `2 - Movimientos / 6 - Listar recurrentes` | Se quita la tolerancia `lista.content`; sigue siendo una lista. |
| `3 - Presupuestos / 5 - Ejecución del presupuesto (sobrepasado)` | + `alertLevel` es `EXCEEDED`, `exceededAmount` es `2000`. |
| `3 - Presupuestos / 6 - Ejecución de octubre 2026` | + Gimnasio: `alertLevel` es `NEAR`, `exceededAmount` es `0`. |

**Requests nuevos** (al final de cada subcarpeta, siguiendo la numeración)

| Orden | Request | Variables | Tests |
|-------|---------|-----------|-------|
| Felices 30 | `GET {{baseUrl}}/rest/transactions?type=G&size=1&sort=amount,desc` | `tokenUser` | 200; `content.length` ≤ 1; `page.size` es 1; `page.totalElements` ≥ 1; `categoryType` es `G` |
| Felices 31 | `GET {{baseUrl}}/rest/recurring-transactions?status=A` | `tokenUser`, `recurringId` | 200; todos con `status` `A`; incluye `recurringId` (todavía activo: se suspende en el caso 24) |
| Errores 30 | `GET .../transactions?sort=description,asc` | `tokenUser` | 400; `detail` |
| Errores 31 | `GET .../transactions?type=X` | `tokenUser` | 400 |
| Errores 32 | `GET .../transactions?from={{fechaHoy}}&to={{fechaOcurrencia}}` | `tokenUser` | 400 (requiere `fechaHoy` > `fechaOcurrencia`, que ya calcula el pre-request de la carpeta) |
| Errores 33 | `GET .../recurring-transactions?status=X` | `tokenUser` | 400 |

En la carpeta de errores de movimientos, los nuevos van después de `29 - Limpieza`. Como no crean datos, no afectan la limpieza.

## 11. Riesgos y decisiones

- **Firma de `findAll` con siete parámetros**: se mantienen parámetros sueltos, como hoy. Se descartó un record de filtros porque no hay un paquete para "criterios" y crearlo agrega una convención nueva por un solo método.
- **Validar el `sort` en el servicio y no dejar que falle JPA**: un campo inexistente lanza `PropertyReferenceException`, que hoy terminaría en 500. Uno existente pero no permitido (`description`) se ordenaría sin error. RN-04 exige `400` en los dos casos.
- **Desempate por `id` descendente**: sin él, los movimientos con la misma fecha o el mismo monto pueden repetirse o saltarse entre páginas (CA-02). No cambia el orden pedido; solo lo vuelve determinista.
- **Ajustes de tamaño en un `PageableHandlerMethodArgumentResolverCustomizer`** y no con `spring.data.web.pageable.*`: al declarar `@EnableSpringDataWebSupport`, la autoconfiguración de Spring Boot que lee esas propiedades se desactiva. Riesgo: confirmar en la implementación que Spring Data aplica el customizer; CA-30 lo prueba.
- **Probar "hoy" cambiando la zona por defecto de la JVM** en vez de inyectar un `Clock`: inyectar un `Clock` cambia el constructor de `TransactionServiceImpl` y obliga a tocar todas sus pruebas por una sola línea. Riesgo: las pruebas solo distinguen el error viejo en las horas en que la fecha de Bogotá y la de la zona fijada difieren. Las elegidas (`Etc/GMT+12` y `Pacific/Kiritimati`) maximizan esas horas, y la prueba nunca falla con el código correcto.
- **Enum `BudgetAlertLevel` en `service/result`** y `String` en el DTO: el servicio no usa textos sueltos, y el DTO no depende de la capa de servicio.
- **Cambio de contrato de `GET /rest/transactions`**: pasa de arreglo a objeto página. El frontend en React debe leer `content`; Postman ya toleraba ambos y se endurece.
- **Rama**: `conventions.md` pide `feature/rest-<slug>`; la rama creada se llama `feature/review-transactions-budgets`. Se puede renombrar antes del primer push.
