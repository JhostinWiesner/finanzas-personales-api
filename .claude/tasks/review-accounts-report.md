# Informe de implementación: Revisión de cuentas — saldo consolidado y catálogos

| Campo | Valor |
|-------|-------|
| Slug | `review-accounts` |
| Rama | `feature/rest-review-accounts` |
| Fecha de inicio | 2026-11-09 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `IBalanceService.getBalance` / `BalanceServiceImpl` | `service/`, `service/impl/` | Único lugar de la fórmula del saldo; el consolidado lo llama por cuenta. |
| `AccountBalance`, `AccountBalanceResponse` | `service/result/`, `dto/response/` | Detalle del consolidado (C-01). |
| `ICurrencyService.findAll/findByCode`, `IAcademicProgramService.findAll/findById` | `service/` | Lecturas públicas y base de `update`/`delete` (404 y normalización del código). |
| `CurrencyResponse`, `AcademicProgramResponse`, `entityToDto` de ambos mappers | `dto/response/`, `mapper/` | Respuestas de los endpoints nuevos. |
| `PublicCatalogRestController` | `controller/rest/` | Se le agregan las dos lecturas por código e id. |
| `ConflictException`, `ValidationException`, `EntityNotFoundException` y `RestExceptionHandler` (incluye `DataIntegrityViolationException` → 409) | `exception/` | 409 / 400 / 404. |
| `ServletUriComponentsBuilder` + `ResponseEntity.created`, patrón de `FinancialAccountRestController` | `controller/rest/` | `Location` en los `201`. |
| `@PreAuthorize("hasRole('ADMIN')")` como en `AccountTypeRestController` | `controller/rest/` | Escritura ADMIN. |
| `findByCurrencyCode` / `findByAcademicProgramId` de `IUserSettingsRepository` | `repository/` | Confirman que `currency.code` y `academicProgram.id` resuelven por propiedad (base de los `exists...`). |
| Patrón de prueba `@DataJpaTest` + `TestEntityManager` | `repository/FinancialAccountRepositoryTest`, `AccountCategoryUsageQueriesTest` | Pruebas de repositorio de T01. |
| `CurrencyServiceImplTest`, `AcademicProgramServiceImplTest`, `BalanceServiceImplTest`, `CatalogMappersTest`, `FinancialAccountRestControllerTest`, `PublicCatalogRestControllerTest`, helpers `TestAccounts`/`TestTokens` | `src/test/java/...` | Se amplían; se copia su estilo. |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `IFinancialAccountRepository` | `repository/` | `findByAccessAccount_IdAndStatusOrderByIdAsc` (la existente ordena por nombre; el consolidado ordena por id, C-01). |
| `IUserSettingsRepository` | `repository/` | `existsByCurrencyCode`, `existsByAcademicProgramId`. |
| `IAcademicProgramRepository` | `repository/` | `existsByNameIgnoreCase`, `existsByNameIgnoreCaseAndIdNot`. |
| `IBalanceService`/`BalanceServiceImpl`, `ICurrencyService`/`CurrencyServiceImpl`, `IAcademicProgramService`/`AcademicProgramServiceImpl` | `service/` | Métodos nuevos del plan §6. |
| `CurrencyMapper`, `AcademicProgramMapper` | `mapper/` | `dtoToEntity` (hoy solo tienen `entityToDto`). |
| `FinancialAccountRestController` | `controller/rest/` | `GET /balance` + `BalanceMapper`. |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `ConsolidatedBalance`, `ConsolidatedBalanceResponse`, `BalanceMapper` | No hay resultado ni response de consolidado; el response lleva lista anidada (mapper `toResponse`, como `ReportMapper`). |
| `CurrencyRequest`, `CurrencyUpdateRequest`, `AcademicProgramRequest` | Los catálogos no tenían requests (eran de solo lectura). |
| `CurrencyRestController`, `AcademicProgramRestController` | La escritura ADMIN no puede ir bajo `/rest/public`. |
| `CatalogUsageQueriesTest` | No había pruebas de repositorio sobre `user_settings` ni sobre los catálogos. |

### Contradicciones entre el código y la memoria

- `architecture.md` dice que `CurrencyMapper` y `AcademicProgramMapper` «solo tienen `entityToDto`»; dejará de ser cierto al terminar T06 y T09 (ya previsto en el plan §7 y en T13, pendiente de confirmación).
- El literal `"COP"` está repetido en `UserSettingsServiceImpl` (constante privada), `AccessAccountServiceImpl` (literal) y `RegisterForm` (MVC). Se agregará una cuarta constante privada en `CurrencyServiceImpl` (T05); no se refactoriza (ver §5).

### Impacto en el plan

- Ninguno. Las firmas, los nombres de propiedades y los patrones de prueba coinciden con lo que el plan supone.

## 2. Bitácora

Los commits quedan **pendientes**: la persona commitea tras revisar (no se hace `git commit` ni `push`).

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | pendiente | 5 (3 repositorios, 1 prueba ampliada, 1 nueva) | 5 (1 en `FinancialAccountRepositoryTest`, 4 en `CatalogUsageQueriesTest`) | Ninguna |
| T02 | pendiente | 4 (record, interfaz, implementación, prueba ampliada) | 4 en `BalanceServiceImplTest` (suma de cuentas activas, solo `A` del propietario, sin cuentas, negativos y decimales) | Ninguna |
| T03 | pendiente | 3 (response, `BalanceMapper`, prueba) | 2 en `BalanceMapperTest` | `BalanceMapper` usa `unmappedTargetPolicy = ERROR` como `ReportMapper`, para que un campo nuevo sin mapear rompa la compilación. |
| T04 | pendiente | 2 (controlador y su prueba) | 5 en `FinancialAccountRestControllerTest` (200 con detalle, sin cuentas, `/{id}` sigue funcionando, 401, 403) | Ninguna. CA-06 se comprueba con `verify(never())` sobre `getBalance` y `findById`. |
| T05 | pendiente | 3 (interfaz, implementación, prueba ampliada) | 12 en `CurrencyServiceImplTest` (crear normalizado, duplicado, código inválido, textos en blanco, actualizar, inexistente, eliminar libre / en uso / `COP` / inexistente, código mal formado) | `create` y `update` validan en el servicio el formato del código y los textos vacíos además del DTO (defensa, misma regla). `COP` queda como constante privada (cuarta copia del literal; ver §5). |
| T06 | pendiente | 4 (2 requests, mapper, prueba ampliada) | 2 en `CatalogMappersTest` | Ninguna. |
| T07 | pendiente | 4 (`PublicCatalogRestController`, `CurrencyRestController`, 2 pruebas) | 11 en `CurrencyRestControllerTest` y 3 en `PublicCatalogRestControllerTest` | Ninguna. La prueba existente «catálogos de solo lectura» (405 en `/rest/public/currencies`) sigue en verde. |
| T08 | pendiente | 3 (interfaz, implementación, prueba ampliada) | 9 en `AcademicProgramServiceImplTest` (crear recortado, duplicado, nombre vacío, renombrar, mismo nombre con otra capitalización, nombre de otro, inexistente, eliminar libre y asignado) | Ninguna. |
| T09 | pendiente | 3 (request, mapper, prueba ampliada) | 1 en `CatalogMappersTest` | Ninguna. |
| T10 | pendiente | 4 (`PublicCatalogRestController`, `AcademicProgramRestController`, 2 pruebas) | 9 en `AcademicProgramRestControllerTest` y 2 en `PublicCatalogRestControllerTest` | Ninguna. Un id no numérico en `GET /rest/public/academic-programs/{id}` responde 400 (tipo incorrecto), como el resto de la API; se comprobó en la prueba. |
| T11 | pendiente | 1 (`finanzas-personales.postman_collection.json`) | 9 requests en la carpeta 1 (`13a`–`13e`, `E34`–`E37`) | Los pasos de preparar/limpiar quedaron en cinco letras (`13b` crear, `13c` archivar, `13d` verificar, `13e` limpieza) en vez de las cuatro del plan, porque crear y archivar son dos requests. |
| T12 | pendiente | 1 (el mismo JSON) | 13 requests felices (`16a`–`16m`) y 33 de error (`31a`–`31zg`) en la carpeta 7 | Se agregaron las verificaciones `16k` y `16m` (la moneda y el programa eliminados responden 404) y se numeraron las letras de forma continua; 15 variables de colección nuevas. Edición del JSON con un script (lee, inserta y escribe con el mismo formato de 2 espacios); sin cambios en las demás carpetas. |

Evidencia de T11 y T12: colección completa con Newman 6 sobre la app recién iniciada en `dev` (`./mvnw spring-boot:run`): 240 requests, 487 aserciones, 0 fallos; segunda corrida seguida sobre la misma base: igual resultado, y el catálogo queda en COP/EUR/USD y 5 programas (las limpiezas funcionan).
