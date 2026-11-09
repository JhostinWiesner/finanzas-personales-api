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
| T13 | pendiente | 5 (`architecture.md`, spec, plan, tasks, informe) | — | Ninguna. `architecture.md` se actualizó con la confirmación de la persona. |

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | OK |
| Cobertura de servicios tocados (JaCoCo) | `CurrencyServiceImpl` 33/33 líneas y 18/18 ramas; `AcademicProgramServiceImpl` 25/25 y 12/12; `BalanceServiceImpl` 18/18 líneas y 1/2 ramas (la rama que falta es el `null` de `scale`, anterior al feature) |
| Pruebas totales / nuevas | 1014 / 65 (949 al iniciar el feature) |
| Colección de Postman con Newman (app recién iniciada en `dev`) | 240 requests, 487 aserciones, 0 fallos; segunda corrida seguida sobre la misma base con el mismo resultado y el catálogo intacto (COP, EUR, USD y 5 programas). 55 requests son de este feature |
| Swagger (solo si `rest-docs` ya está en `develop`) | N/A: `rest-docs` sigue pendiente |
| MVC sin regresiones | OK por pruebas (`AuthController`, `MvcExceptionHandler` y el resto de `controller/mvc` pasan sin cambios); `CurrencyServiceImpl.findAll` y `AcademicProgramServiceImpl.findAll`, que usa el formulario de registro del MVC, no cambiaron. No se hizo una comprobación manual en el navegador. |

## 4. Trazabilidad final

| HU / RN | Endpoint(s) | Prueba(s) | Request(s) de Postman |
|---------|-------------|-----------|-----------------------|
| HU-01, RN-01, RN-02, RN-03 | E1 `GET /rest/accounts/balance` | `BalanceServiceImplTest` (consolidado ×4), `BalanceMapperTest`, `FinancialAccountRestControllerTest` (consolidado ×5), `FinancialAccountRepositoryTest.listsOnlyOwnActiveAccountsById` | `13a`–`13e`, `E34`–`E37` |
| HU-02, RN-05 | `GET /rest/public/currencies`, E2 | `PublicCatalogRestControllerTest`, `CurrencyServiceImplTest.findByCode...` | `16a`, `16b`, `31a`, `31b` |
| HU-03, RN-05 a RN-10, RN-14 | E3, E4, E5 | `CurrencyServiceImplTest`, `CurrencyRestControllerTest`, `CatalogMappersTest`, `CatalogUsageQueriesTest` | `16d`–`16f`, `16j`, `16k`, `31d`–`31s` |
| HU-04 | `GET /rest/public/academic-programs`, E6 | `PublicCatalogRestControllerTest` | `16c`, `16i`, `16m`, `31c` |
| HU-05, RN-11, RN-12, RN-14 | E7, E8, E9 | `AcademicProgramServiceImplTest`, `AcademicProgramRestControllerTest`, `CatalogMappersTest`, `CatalogUsageQueriesTest` | `16g`, `16h`, `16l`, `31t`–`31zg` |
| RN-04 | todos los de escritura | `*RestControllerTest` (USER → 403, sin token → 401) | `31d`–`31g`, `31t`–`31w` |
| RN-13 | todos | `RestExceptionHandler` existente | `PROBLEM` en los casos de error |

## 5. Hallazgos y pendientes

- El literal `"COP"` quedó en dos sitios: `CurrencyServiceImpl` (constante usada por `findByCodeOrDefault` y por la regla de no eliminar COP) y `RegisterForm` del MVC (valor inicial del formulario; no se toca el MVC sin una tarea que lo pida).
- La unicidad del nombre del programa sin distinguir mayúsculas se valida en el servicio; la restricción de la base distingue mayúsculas. Dos `POST` simultáneos con la misma capitalización caen en la restricción (409 por `DataIntegrityViolationException`), pero dos con capitalización distinta podrían coexistir. Riesgo bajo (catálogo de ADMIN); un índice único sobre `LOWER(name)` exigiría cambiar el modelo.
- El consolidado hace una consulta de movimientos y otra de aportes por cada cuenta activa, pero ya no vuelve a buscar la cuenta: `getBalance` y el consolidado comparten el método privado `calculate` (refactor A).
- Anotaciones de Swagger de los controladores nuevos: pendientes de `rest-docs`.
- Newman no estaba instalado; se usó `npx newman@6`.

## Refactor posterior al cierre (sin cambios de comportamiento ni de modelo)

Revisión pedida por la persona tras T13; se aplicó todo salvo el helper del `Location` (G).

| Id | Cambio |
|----|--------|
| A | `BalanceServiceImpl`: método privado `calculate(FinancialAccount)` compartido por `getBalance` y el consolidado; elimina la búsqueda repetida de cada cuenta. |
| B | `ICurrencyService.findByCodeOrDefault` reemplaza la expresión «si viene vacío usa COP» repetida en `AccessAccountServiceImpl` y `UserSettingsServiceImpl`; se eliminó la constante `DEFAULT_CURRENCY` de esta última. Pruebas ajustadas y 3 nuevas. |
| C | `GET /rest/accounts/{id}/balance` usa `BalanceMapper.toResponse(AccountBalance)` en vez de armar el response a mano. |
| D | `Locale.ROOT` en `findByCode` y en `UserSettingsServiceImpl.findByCurrency`. |
| E | `TestSecurityUsers.asUser(...)` en `src/test/java/com/icesi/security/`; los 9 controladores de prueba conservan un método `usuario(...)` de una línea que delega en él. |
| F | `util/TextPolicy.requireTrimmed` reemplaza `requireText`/`requireName` en los servicios de moneda y de programa; con `TextPolicyTest`. |

Resultado: `./mvnw clean verify` en verde con 1019 pruebas (5 nuevas). Cobertura: `CurrencyServiceImpl` 30/30 líneas y 18/18 ramas, `AcademicProgramServiceImpl` 21/21 y 8/8, `BalanceServiceImpl` 20/20 y 1/2 (la rama pendiente es el `null` de `scale`, anterior al feature), `TextPolicy` 4/4 y 4/4. Los 24 usos parecidos de recorte y vacío que hay en otros servicios no se tocaron.

## 6. Cambios en la memoria

- `architecture.md`: filas de `repository`, `service`, `service/result`, `controller/rest`, `dto/request`/`dto/response` y `mapper` (los mappers de catálogo ya no son «solo `entityToDto`», se agregó `BalanceMapper`); cadena de la API (rutas públicas por código e id y escritura ADMIN fuera de `/rest/public`); y la tabla de datos calculados (saldo consolidado).
- `architecture.md` (tras el refactor): `TextPolicy` en `util`, `findByCodeOrDefault` en la fila de servicios y `TestSecurityUsers` entre los helpers de prueba.
- `conventions.md`: ya se había actualizado en la clarificación (rutas base y matriz de autorización).
