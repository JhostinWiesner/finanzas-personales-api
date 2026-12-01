# Plan: Búsqueda de «propio / visible» e «id positivo» en un solo lugar

| Campo | Valor |
|-------|-------|
| Slug | `refactor-ownership-lookup` |
| Spec | [`specs/refactor-ownership-lookup.md`](../specs/refactor-ownership-lookup.md) |
| Responsable | A — Jhostin (toca código de B y C; sus features `review-*` ya están en `develop`) |
| Rama | `feature/refactor-ownership-lookup` (desde `develop`) |
| Estado | Implementado |
| Última actualización | 2026-11-24 |

## 1. Resumen y trazabilidad

Dos piezas nuevas y cero cambios de contrato:

1. **`IdPolicy`** (paquete `util`, métodos estáticos, como `PasswordPolicy` y `TextPolicy`): `requirePositive(Long id)` lanza `ValidationException("El identificador debe ser un número positivo.")` si el id es nulo, cero o negativo. Reemplaza los cinco `validateId` privados.
2. **`OwnershipLookup`** (`@Component` en el paquete `service`, con las dos consultas por constructor): `ownFinancialAccount(accessAccountId, financialAccountId)` y `visibleCategory(accessAccountId, categoryId)`, que lanzan `EntityNotFoundException` con los mensajes actuales. Reemplaza las cuatro copias de «cuenta propia» y las cuatro de «categoría visible».

Los servicios dejan de tener esas copias y las usan; los repositorios que solo servían a la copia desaparecen del constructor del servicio. No hay endpoints, DTOs, mappers, repositorios, entidades ni seguridad nuevos. Lo único observable que cambia es el texto del 400 por id no positivo en planes, participantes y aportes (C-01).

| HU | Qué la cubre | Servicios |
|----|--------------|-----------|
| HU-01 Cuenta propia | `OwnershipLookup.ownFinancialAccount` | `BalanceServiceImpl`, `FinancialAccountServiceImpl`, `TransactionServiceImpl`, `RecurringTransactionServiceImpl` (la copia de `PlanContributionServiceImpl` queda fuera, C-02) |
| HU-02 Categoría visible | `OwnershipLookup.visibleCategory` | `TransactionServiceImpl`, `RecurringTransactionServiceImpl`, `CategoryServiceImpl`, `BudgetServiceImpl` |
| HU-03 Id positivo | `IdPolicy.requirePositive` | `DebtServiceImpl`, `DebtPaymentServiceImpl`, `SavingsPlanServiceImpl`, `PlanParticipantServiceImpl`, `PlanContributionServiceImpl` |
| HU-04 Sin cambio de contrato | `clean verify` + Newman antes y después | todo |

| Criterio | Dónde se verifica (detalle en §8) |
|----------|-----------------------------------|
| CA-01, CA-02, CA-05, CA-06 | Pruebas existentes de servicio y de controlador (sin cambiar aserciones) + `OwnershipLookupTest` |
| CA-03, CA-08, CA-11 | Revisión del diff: `grep` de `findOwnAccount`, `findVisibleCategory` y `validateId` sin resultados en `service/impl` |
| CA-04 | `PlanContributionServiceImplTest` existente (la copia sigue igual) |
| CA-07 | `BudgetServiceImplTest` existente |
| CA-09, CA-10, CA-17 | `IdPolicyTest` + pruebas de M5 y M6 |
| CA-12 | `OwnershipLookupTest` (sin validación de id) |
| CA-13, CA-14, CA-15 | `./mvnw clean verify` y Newman antes/después |
| CA-16 | `OwnershipLookupTest` e `IdPolicyTest` |

## 2. Contrato de la API

**No cambia.** Ninguna ruta, verbo, permiso, DTO ni código de estado. El descriptor `/v3/api-docs` queda idéntico (CA-15). Las respuestas esperadas de los endpoints que hoy pasan por una copia son las de siempre:

| Endpoint (existente) | Copia que usa | Respuesta |
|----------------------|---------------|-----------|
| `GET /rest/accounts/{id}`, `GET /rest/accounts/{id}/balance` | cuenta propia | 404 `Cuenta financiera con ID {id} no encontrada.` si es ajena o no existe |
| Crear y actualizar movimientos; confirmar recurrentes | cuenta propia, categoría visible | 404 `Cuenta financiera con ID {id} no encontrada.` / `Categoría con ID {id} no encontrada.` |
| Crear y actualizar recurrentes | ídem | ídem |
| `GET /rest/categories/{id}` y su `PUT` / `DELETE` | categoría visible | 404 `Categoría con ID {id} no encontrada.` |
| Crear presupuesto | categoría visible + tipo gasto | 404 `Categoría con ID {id} no encontrada.`; 400 `Solo se pueden presupuestar categorías de gasto.` |
| Deudas y abonos con id no positivo (M5) | id positivo | 400 `El identificador debe ser un número positivo.` (igual que hoy) |
| Planes, participantes y aportes con id no positivo (M6) | id positivo | 400 `El identificador debe ser un número positivo.` (**antes** `…debe ser positivo.`; único cambio, C-01) |
| Aportes con cuenta financiera ajena o inexistente | **fuera del componente** (C-02) | 404 `No se encontró la cuenta financiera.`; 400 `La cuenta financiera debe estar activa.` (iguales que hoy) |

## 3. DTOs

No aplica.

## 4. Mappers

No aplica.

## 5. Repositorios

Sin consultas nuevas. `OwnershipLookup` reutiliza las existentes:

| Método del componente | Consulta que ya existe |
|-----------------------|------------------------|
| `ownFinancialAccount` | `IFinancialAccountRepository.findByIdAndAccessAccount_Id(financialAccountId, accessAccountId)` |
| `visibleCategory` | `ICategoryRepository.findVisibleById(categoryId, accessAccountId)` |

## 6. Servicios y componentes

```java
// util/IdPolicy.java
public final class IdPolicy {
    private IdPolicy() { throw new UnsupportedOperationException("Utility class cannot be instantiated"); }
    /** 400 si el id es nulo, cero o negativo. */
    public static void requirePositive(Long id) { ... }   // ValidationException("El identificador debe ser un número positivo.")
}

// service/OwnershipLookup.java
@Component
@RequiredArgsConstructor
public class OwnershipLookup {
    private final IFinancialAccountRepository financialAccountRepository;
    private final ICategoryRepository categoryRepository;

    /** 404 si la cuenta es ajena o no existe. No valida el id (CA-12). */
    public FinancialAccount ownFinancialAccount(Long accessAccountId, Long financialAccountId) { ... }
    /** 404 si la categoría no es global ni propia. No valida el id (CA-12). */
    public Category visibleCategory(Long accessAccountId, Long categoryId) { ... }
}
```

| Pieza | Reglas | Comportamiento | Tx |
|-------|--------|----------------|----|
| `IdPolicy.requirePositive` | RN-03, RN-10 | `id == null \|\| id <= 0` → `ValidationException` con el mensaje unificado; si no, no hace nada | — |
| `ownFinancialAccount` | RN-01, RN-05 | `findByIdAndAccessAccount_Id(...)`; vacío → `EntityNotFoundException("Cuenta financiera con ID " + id + " no encontrada.")` | La de quien la llama (sin `@Transactional` propio) |
| `visibleCategory` | RN-02, RN-05 | `findVisibleById(...)`; vacío → `EntityNotFoundException("Categoría con ID " + id + " no encontrada.")` | ídem |

**Qué cambia en cada servicio** (`src/main/java/com/icesi/service/impl/`):

| Servicio | Se elimina | Se usa | Constructor |
|----------|-----------|--------|-------------|
| `BalanceServiceImpl` | búsqueda en línea de `getBalance` | `ownershipLookup.ownFinancialAccount(accessAccountId, accountId)` | + `OwnershipLookup`; conserva `accountRepository` (la usa el consolidado) |
| `FinancialAccountServiceImpl` | cuerpo de `findById` | `findById` delega en `ownFinancialAccount` (sigue siendo el método público que usan `update` y `delete`) | + `OwnershipLookup`; conserva `accountRepository` |
| `TransactionServiceImpl` | `findOwnAccount`, `findVisibleCategory` | ambos métodos del componente en `resolveDestination` | + `OwnershipLookup`; **quita** `financialAccountRepository` y `categoryRepository`, que solo servían a esas copias |
| `RecurringTransactionServiceImpl` | `findOwnAccount`, `findVisibleCategory` | ídem | + `OwnershipLookup`; **quita** `financialAccountRepository` y `categoryRepository` |
| `CategoryServiceImpl` | cuerpo de `findById` | `findById` delega en `visibleCategory` (lo siguen usando `update` y `delete` vía `findModifiable`) | + `OwnershipLookup`; conserva `categoryRepository` |
| `BudgetServiceImpl` | la consulta dentro de `findBudgetableCategory` | `visibleCategory`, y deja en el servicio la comprobación del tipo gasto (400) | + `OwnershipLookup`; **quita** `categoryRepository` (era su único uso) |
| `DebtServiceImpl`, `DebtPaymentServiceImpl`, `SavingsPlanServiceImpl`, `PlanParticipantServiceImpl`, `PlanContributionServiceImpl` | su `validateId` privado | `IdPolicy.requirePositive(...)` en los mismos lugares y con el mismo orden de llamadas | sin cambio |

`PlanContributionServiceImpl.account(...)` se queda como está salvo que su `validateId(id)` pasa a ser `IdPolicy.requirePositive(id)` (su 404 `No se encontró la cuenta financiera.`, su 400 de cuenta inactiva y su orden no cambian).

## 7. Seguridad y configuración

Ninguno: `OwnershipLookup` es un `@Component` que se descubre por el escaneo normal; las cadenas de seguridad no se tocan.

**Documentación** (se actualiza al implementar): `architecture.md` — fila `service` (agregar `OwnershipLookup`, que centraliza «cuenta propia» y «categoría visible») y fila `util` (agregar `IdPolicy`); en «Pertenencia de datos» indicar que la búsqueda de cuenta financiera y de categoría visible vive en `OwnershipLookup`. `conventions.md`: una línea en «Código Java» («no copiar la búsqueda de cuenta propia, categoría visible ni la validación de id positivo: usar `OwnershipLookup` e `IdPolicy`»). Ambos cambios se proponen aquí y se aplican con confirmación.

## 8. Estrategia de pruebas

Ninguna prueba existente se borra, se deshabilita ni cambia una aserción (CA-13, RN-08). Solo cambia su **preparación** (C-04).

**Pruebas nuevas**

`IdPolicyTest` (`src/test/java/com/icesi/util/`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| nulo, 0 y -1 | RN-03, CA-09, CA-16 | `ValidationException` con `El identificador debe ser un número positivo.` |
| 1 y `Long.MAX_VALUE` | CA-10, CA-16 | no lanza |
| no se puede instanciar | convención de utilidades | `UnsupportedOperationException` (por reflexión, como `PasswordPolicy`) |

`OwnershipLookupTest` (`src/test/java/com/icesi/mocks/`, Mockito con los dos repositorios simulados)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| cuenta propia | RN-01, CA-02 | devuelve la entidad y consulta con el id de la cuenta y el del dueño en el orden que usa el repositorio |
| cuenta ajena o inexistente | RN-01, CA-01 | `EntityNotFoundException` con `Cuenta financiera con ID {id} no encontrada.` |
| id nulo, 0 o negativo en cuenta y en categoría | CA-12 | no valida el id: consulta al repositorio y, si no hay resultado, 404 (no 400) |
| categoría global y categoría propia | RN-02, CA-06 | devuelve la entidad |
| categoría ajena o inexistente | RN-02, CA-05 | `EntityNotFoundException` con `Categoría con ID {id} no encontrada.` |

**Cambios de preparación en pruebas existentes** (sin tocar casos ni aserciones)

| Clase de prueba | Cambio |
|-----------------|--------|
| `BalanceServiceImplTest`, `FinancialAccountServiceImplTest`, `RecurringTransactionServiceImplTest`, `CategoryServiceImplTest` | El servicio se construye en `@BeforeEach` con `new OwnershipLookup(financialAccountRepository, categoryRepository)` (con los mismos `@Mock` que ya tienen) en lugar de depender de `@InjectMocks` |
| `TransactionServiceImplTest` (incluida su fábrica de la línea ~771) y `BudgetServiceImplTest` (incluida la construcción de `atMonthEnd`, línea ~472) | Ídem; el constructor ya no recibe los repositorios que quitamos y sí el `OwnershipLookup` |
| `BudgetFindAllFiltersTest`, `TransactionFindAllFiltersTest` (`@DataJpaTest`) | Agregar `OwnershipLookup.class` al `@Import` |
| `DebtServiceImplTest`, `DebtPaymentServiceImplTest`, `SavingsPlanServiceImplTest`, `PlanParticipantServiceImplTest`, `PlanContributionServiceImplTest` | Ninguno (`IdPolicy` es estático y no cambia el constructor) |
| Pruebas de controlador (`@MockitoBean` de los servicios) y de integración | Ninguno |

Técnica verificada: `@InjectMocks` no puede inyectar un `OwnershipLookup` creado por Mockito en otro `@InjectMocks` (el campo queda nulo), por eso se construye a mano.

**Antes de empezar a cambiar:** `./mvnw clean verify` en `develop` para fijar la línea base (número de pruebas y que todas pasen); y la colección completa de Postman con Newman, para tener sus cifras de referencia (requests, aserciones, 0 fallos).

**Al cerrar cada tarea:** `./mvnw clean test`. **Al final:** `clean verify` + Newman con las mismas cifras de requests y aserciones y 0 fallos (CA-13, CA-14).

## 9. Datos falsos

Sin cambios: no hay fixtures nuevos más allá de los de `OwnershipLookupTest` (entidades mínimas con `FinancialAccount`, `Category` y `AccessAccount` de prueba) y `data.sql` no se toca.

## 10. Postman

No se agregan ni se cambian requests. La colección completa sirve de prueba de no regresión (CA-14):

- Antes del primer cambio: `./mvnw spring-boot:run` (`dev`, base recién iniciada) y `npx newman@6 run src/test/postman/finanzas-personales.postman_collection.json`; anotar requests, aserciones y fallos.
- Al terminar: repetir sobre una base recién iniciada; deben coincidir las cifras y haber 0 fallos.
- Los casos de error de la colección que dependen de ids ajenos (404) y de ids no positivos (400) siguen pasando; ninguno compara el texto del mensaje de «id positivo» (revisado).

## 11. Riesgos y decisiones

- **`OwnershipLookup` como componente en `service`, no como utilidad estática en `util`:** necesita dos repositorios; una utilidad estática obligaría a pasar el repositorio en cada llamada y ocultaría la dependencia. `IdPolicy` sí es estática porque no depende de nada (igual que `PasswordPolicy`).
- **Construir el servicio a mano en las pruebas:** `@Spy @InjectMocks` no sirve para inyectar el componente en otro `@InjectMocks` (comprobado con una prueba de usar y tirar). Alternativa descartada: `ReflectionTestUtils.setField` sobre un campo `final` (frágil).
- **Constructores que cambian:** quitar los repositorios que quedan sin uso en `Transaction`, `RecurringTransaction` y `Budget` simplifica los servicios pero obliga a tocar sus pruebas y los `@Import` de los dos `@DataJpaTest`. Alternativa descartada: dejar los repositorios sin usar para no tocar los constructores (dejaría campos muertos y mocks innecesarios).
- **`FinancialAccountServiceImpl.findById` y `CategoryServiceImpl.findById` se conservan como métodos públicos delegando en el componente:** otros métodos del servicio los llaman y el contrato de la interfaz no cambia.
- **Mensaje unificado de «id positivo» (C-01):** es un cambio de contrato menor, solo de texto, en planes, participantes y aportes; el código sigue siendo 400. Ninguna prueba ni request de Postman lo compara. Hay que comunicarlo a Juan José (dueño de M6).
- **Orden de validaciones:** cada `validateId` se reemplaza en el mismo sitio y en el mismo orden; en `PlanContributionServiceImpl.account` el id se valida antes de buscar y la cuenta activa se comprueba después, como hoy.
- **Coordinación:** el refactor toca servicios de B (Daniel) y C (Juan José). Conviene hacerlo en una rama corta, con PR hacia `develop` cuando no haya cambios abiertos en esos servicios.
- **Sin contradicciones con la memoria:** `architecture.md` ya describe la pertenencia de datos como «404 si es ajena»; solo falta indicar dónde vive la implementación (§7).
