# Informe de implementación: Movimientos y movimientos recurrentes

| Campo | Valor |
|-------|-------|
| Slug | `transactions` |
| Rama | `feature/rest-transactions` |
| Fecha de inicio | 2026-11-04 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `EntityNotFoundException`, `ValidationException`, `ConflictException` | `exception/` | 404, 400 y 409 de los servicios |
| `RestExceptionHandler` | `exception/` | Traduce esas excepciones a `ProblemDetail` |
| Cadena `@Order(1)` y `@EnableMethodSecurity` | `config/WebSecurityConfig` | 401 y `@PreAuthorize` sin cambios de configuración |
| `SecurityUser` | `security/` | `getId()` da el `accessAccountId` del usuario autenticado |
| `CurrencyServiceImpl`, `CurrencyServiceImplTest` | `service/impl/`, `src/test/.../mocks/` | Patrón de servicios y de sus pruebas |
| `RestSecurityIntegrationTest` | `src/test/.../security/` | Patrón de `@SpringBootTest @AutoConfigureMockMvc` |
| MapStruct, `spring-boot-starter-data-jpa-test`, `spring-security-test` | `pom.xml` | Ya están; no hacen falta dependencias nuevas |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `ITransactionRepository`, `IRecurringTransactionRepository` | `repository/` | Consultas del plan §5 |
| `IFinancialAccountRepository`, `ICategoryRepository` | `repository/` | `findByIdAndAccessAccount_Id` y `findVisibleById` (coordinar nombres con Jhostin) |
| `data.sql` | `src/main/resources/` | Datos del plan §9, al final (T10) |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| Servicios, DTOs, mappers y controladores del feature | Es el primer feature con `dto/request`, `dto/response`, `mapper` y `controller/rest`; no hay nada anterior que usar |
| `TransactionRepositoryTest` | No había pruebas `@DataJpaTest` ni consultas en estos repositorios |

### Contradicciones entre el código y la memoria

- Ninguna.

### Impacto en el plan

- Ninguno.

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | `77c9865` | 5 | 12 | Ninguna. Se agregaron pruebas de `existsByRecurringTransaction_Id`, del listado de recurrentes y de `findAll(Specification, Sort)`, además de los casos del plan §8. |
| T02 | `494ce1f` | 4 | 15 | Ninguna. Se agregó una prueba de `create` con ingreso sin soporte, otra con categoría propia y otra de RN-17 (ignora la referencia al recurrente). |
| T02 (ampliación) | `0fda10f` | 3 | 8 | Archivo no listado en la tarea, agregado a pedido del responsable: `TransactionFindAllFiltersTest` ejecuta la `Specification` de `findAll` contra H2, porque Mockito no la ejecuta. |
| T03 | `7aacaed` | 3 | 19 | Ninguna. Se extrajo la validación común de `create` y `update` a un método privado (`resolveDestination`). Se agregaron pruebas de cuenta o categoría nueva ajena en `update`, de fecha futura en `update` y de descripción vacía en `createFromRecurring`. |
