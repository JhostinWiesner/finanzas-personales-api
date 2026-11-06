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
| T04 | `2b442bf` | 3 | 18 | Ninguna. Se agregaron pruebas de RN-18 (ignora el estado del borrador), RN-22 (`cutoffDate` sin regla) y de `update` con cuenta o categoría nueva propia y ajena. |
| T05 | `aa805de` | 3 | 14 (9 métodos, la parametrizada cuenta 6) | Se agregó `ITransactionService` como dependencia del servicio para llamar a `createFromRecurring`, en vez de duplicar su lógica. Frecuencia desconocida lanza `ValidationException` (el plan no lo indicaba; el controlador la valida antes). Se agregaron pruebas de CA-35, CA-36 y CA-46. El rollback del movimiento cuando `advanceNextDate` devuelve `0` no se prueba con Mockito; queda para las pruebas con base de datos. |
| T06 | `786c95b` | 5 | 6 | Ninguna. Se agregó la prueba de validación de `ConfirmRecurringRequest` (CA-43), que el plan no listaba en T06 pero corresponde a la tabla §8. |
| T07 | `eb15478` | 5 | 5 | Ninguna. Se agregaron pruebas de validación de frecuencia y de estado (CA-26), además de la conversión de `status`. |
| T08 | `63887fb` | 2 | 16 | La primera versión no cubría los casos de la tabla §8 del plan. Antes del commit se agregaron: 403 al actualizar sin `FINANCE_WRITE`, monto cero y con tres decimales (crear y actualizar), y 404 al borrar un movimiento ajeno o inexistente. |
| T09 | `03df31c` | 2 | 22 | Igual que T08. Antes del commit se agregaron: 403 al actualizar y al borrar sin `FINANCE_WRITE`, y 400 con monto no positivo al crear y al actualizar. |
| T10 | `c645c1e` | 1 | 0 | Ninguna. Se verificaron contra la semilla los ids de la cuenta de Laura (`2`) y de la categoría Transporte (`2`), y que el arranque en `dev` carga los datos. |
| T11 | `(este commit)` | 2 | 71 aserciones en Newman (39 peticiones) | `auth-jwt` ya integrado: el campo del token es `accessToken`. Como no se podía exportar desde el workspace de Postman, la carpeta se generó con un script y se fusionó en la colección; conviene reimportarla y reexportarla desde el workspace compartido. Corrección a la especificación: la petición 20 usa `occurrence` = `fechaSiguienteOcurrencia`, porque tras la 9 la `nextDate` ya avanzó y con la ocurrencia anterior respondía 409. No se agregaron comprobaciones de saldo: `GET /accounts/{id}/balance` aún no existe. |

## 3. Verificación final (T12)

- `./mvnw clean verify`: sin fallos. Cobertura JaCoCo: `TransactionServiceImpl` 100 % instrucciones / 95 % ramas; `RecurringTransactionServiceImpl` 98 % / 95 %.
- En Windows, `AuthRestControllerIntegrationTest.loginSuccess` (de `auth-jwt`) falla por codificación (`Laura Pérez`) si el JDK 17 usa cp1252; pasa con `JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8`. Avisar a Jhostin.
- Carpeta `Transactions` en Newman sobre base `dev` recién iniciada: 71/71 aserciones, y queda limpia (se puede repetir).
- Pendiente (no depende de este feature): documentación en Swagger, hasta que `rest-docs` esté en `develop`.
