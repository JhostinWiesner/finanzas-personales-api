# Informe de implementación: Cuentas financieras y categorías

| Campo | Valor |
|-------|-------|
| Slug | `accounts-categories` |
| Rama | `feature/rest-accounts-categories` |
| Fecha de inicio | 2026-11-07 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `EntityNotFoundException`, `ValidationException`, `ConflictException` | `exception/` | 404, 400 y 409 de los servicios |
| `RestExceptionHandler` | `exception/` | Traduce esas excepciones y `AccessDeniedException` (403) a `ProblemDetail` |
| Cadena `@Order(1)` y `@EnableMethodSecurity` | `config/WebSecurityConfig` | 401 y `@PreAuthorize` sin cambios de configuración |
| `SecurityUser` | `security/` | `getId()` da el `accessAccountId`; `getAuthorities()` da `ROLE_ADMIN` para `isAdmin` |
| `IFinancialAccountRepository.findByIdAndAccessAccount_Id` | `repository/` | Cuenta propia o 404 (ya la usa `TransactionServiceImpl`); también para el saldo |
| `ICategoryRepository.findVisibleById` | `repository/` | Categoría global o propia, o 404 |
| `ITransactionRepository.sumSignedAmountByAccount` | `repository/` | Neto de movimientos del saldo (`COALESCE(SUM(...), 0)`) |
| `IPlanContributionRepository.sumActiveContributionsByAccount` | `repository/` | Aportes activos del saldo |
| `IAccessAccountRepository.findById` | `repository/` | Propietario al crear cuenta o categoría propia (patrón de `DebtServiceImpl`) |
| `CurrencyServiceImpl` / `CurrencyServiceImplTest` | `service/impl/`, `src/test/.../mocks/` | Patrón de servicio de catálogo `@Transactional(readOnly = true)` y de sus pruebas Mockito |
| `DebtBalance` / `DebtRestController.getBalance` | `service/result/`, `controller/rest/` | Patrón del record de resultado y del response armado en el controlador |
| `AccessDeniedException` (Spring Security) | usado en `SavingsPlanServiceImpl` | 403 lanzado desde el servicio (USER sobre global) |
| `TransactionRepositoryTest`, `TestAccounts`, `TestTokens`, `TransactionRestControllerTest` | `src/test/...` | Patrones de `@DataJpaTest` y de MockMvc con JWT real |
| MapStruct, `spring-boot-starter-data-jpa-test`, `spring-security-test` | `pom.xml` | Ya están; no hacen falta dependencias nuevas |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `IFinancialAccountTypeRepository` | `repository/` | `existsByNameIgnoreCase`, `existsByNameIgnoreCaseAndIdNot` (hoy está vacío) |
| `IFinancialAccountRepository` | `repository/` | Listados por propietario (con `@EntityGraph`) y `existsByFinancialAccountType_Id` |
| `ICategoryRepository` | `repository/` | `findVisible`, `findVisibleByType` y los cuatro `exists` de nombre |
| `ITransactionRepository`, `IRecurringTransactionRepository` | `repository/` | `existsByFinancialAccount_Id`, `existsByCategory_Id` (solo se agregan) |
| `IPlanContributionRepository` | `repository/` | `existsByFinancialAccount_Id` |
| `IBudgetRepository` | `repository/` | `existsByCategory_Id` (hoy está vacío) |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| Servicios `IFinancialAccountTypeService`, `IFinancialAccountService`, `IBalanceService`, `ICategoryService` y sus impl | No existe ningún servicio del Módulo 2 |
| `AccountBalance` (`service/result`) | Es el cálculo derivado del saldo; no existe |
| DTOs y mappers de tipos, cuentas, saldo y categorías | Ninguno existe para el M2 |
| `AccountTypeRestController`, `FinancialAccountRestController`, `CategoryRestController` | No hay controladores REST del M2 |

### Contradicciones entre el código y la memoria

- Ninguna relevante. Nota: `FinancialAccount` y `Category` ya existen con las relaciones que asume el plan (`accessAccount` nulo = global; restricción única que no cubre NULL), de modo que la unicidad de globales se valida en el servicio como indica la spec.

### Impacto en el plan

- Ninguno. Las firmas existentes (`findByIdAndAccessAccount_Id`, `findVisibleById`, las dos sumas) coinciden con las del plan y no se modifican.

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | `286dd02` | 4 | 6 | Ninguna. Se agregó una prueba de que el listado trae el tipo ya cargado (`@EntityGraph`). `./mvnw clean test`: 529 pruebas, 0 fallos. |
| T02 | `0f0c45d` | 2 | 6 | Ninguna. Hallazgo de prueba: `data.sql` se carga también en `@DataJpaTest` (hay 3 globales sembradas), por eso las aserciones de `findVisible` / `findVisibleByType` usan `contains` y orden, no listas exactas. `./mvnw clean test`: 535 pruebas, 0 fallos. |
| T03 | `72f4afb` | 5 | 4 | Ninguna. Un solo archivo de prueba con 4 métodos (movimientos, recurrentes, aportes incluido uno retirado `R`, presupuestos), cada `exists` en verdadero y en falso. `./mvnw clean test`: 539 pruebas, 0 fallos. |
| T04 | `9518579` | 3 | 11 | Ninguna. Los 11 casos del plan §8. `./mvnw clean test`: 550 pruebas, 0 fallos. |
| T05 | `8539dc5` | 4 | 6 | Ninguna. Los 6 casos del plan §8. La escala usa `setScale(2, HALF_UP)` y trata una suma nula como 0. |
| T06 | `8539dc5` | 3 | 17 | Ninguna. Los casos del plan §8 con tres pruebas separadas para el `409` de `delete`; se agregó `create` con saldo inicial 0 y `findAll` con A y R. `./mvnw clean test` tras T05 y T06: 573 pruebas, 0 fallos. |
| T07 | `641be49` | 3 | 14 | Desviación de proceso: al ejecutarse T07 y T08 seguidas, `CategoryServiceImpl` se escribió ya completo (sin el paso intermedio con `UnsupportedOperationException`); el código y las pruebas de `update` / `delete` quedan contados en T08. Pruebas de T07: `findAll`, `findById` y `create` (incluidos CA-64 y CA-66). |
| T08 | `641be49` | 0 nuevos (mismos 3 archivos de T07) | 16 | Ninguna de fondo. Tres casos de uso (movimientos, recurrentes, presupuestos), global por USER / ADMIN, propia ajena por USER y ADMIN, "conserva su nombre aunque exista una global igual" y "solo cambia mayúsculas". `./mvnw clean test` tras T07 y T08: 603 pruebas, 0 fallos (30 en `CategoryServiceImplTest`). |
| T09 | `24a0d6c` | 4 | 3 | Ninguna. Incluye la validación del nombre (blanco, 50 y 51 caracteres). |
| T10 | `24a0d6c` | 6 | 6 | Ninguna. MapStruct convierte `String → Character` de `status` sin código adicional. Validación del saldo inicial (negativo, 3 decimales, ausente) probada en el mapper test. |
| T11 | `24a0d6c` | 5 | 6 | Ninguna. `global` del response se deriva con `expression`; el campo `global` del request no llega a la entidad. `./mvnw clean test` tras T09–T11: 618 pruebas, 0 fallos, sin advertencias de campos sin mapear. |
| T12 | `bae5abe` | 2 | 13 | Ninguna. Un USER recibe 403 en POST/PUT/DELETE por `hasRole('ADMIN')`. |
| T13 | `bae5abe` | 2 | 19 | Ninguna. `GET /{id}/balance` arma `AccountBalanceResponse` en el controlador. Se verificó con un captor que un `initialBalance` extra en el `PUT` no llega a la entidad. |
| T14 | `bae5abe` | 2 | 20 | Ninguna. `isAdmin` busca `ROLE_ADMIN`; el 403 de USER sobre globales y con `global: true` lo lanza el servicio (mock) y lo traduce `RestExceptionHandler`. `./mvnw clean test` tras T12–T14: 670 pruebas, 0 fallos. |
| T15 | `50f8c07` | 1 | 0 | Cambio pedido por la persona: sin guía `.md`; la carpeta `Cuentas y categorías` (27 felices + 46 de error/preparación/limpieza) se agregó directo a `src/test/postman/finanzas-personales.postman_collection.json`, con sus variables. El diff solo agrega líneas. Scripts validados con `node --check`; **no** ejecutada en el Runner. `transactionId` ya existía en la colección. |
| T16 | pendiente | 4 (documentos) | 0 | Sin código nuevo. `./mvnw clean verify` en verde; ver §3. |

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | OK |
| Cobertura de servicios nuevos (JaCoCo, instrucciones) | `FinancialAccountTypeServiceImpl` 100 %, `CategoryServiceImpl` 98 %, `FinancialAccountServiceImpl` 97 %, `BalanceServiceImpl` 97 %; los tres controladores 100 % |
| Pruebas totales / nuevas | 670 / 147 (antes de la rama había 523) |
| Carpeta de Postman en el Runner | **Pendiente** (la ejecuta la persona). Carpeta agregada al JSON: 73 requests (27 felices, 46 de error/preparación/limpieza); scripts validados con `node --check` |
| Swagger | N/A (`rest-docs` no está en `develop`) |
| MVC sin regresiones | OK: `git diff develop` de `controller/mvc` y `templates` vacío; pruebas de seguridad y MVC en verde |
| Repositorios existentes | Solo se agregaron métodos; `findByIdAndAccessAccount_Id`, `findVisibleById`, `sumSignedAmountByAccount` y `sumActiveContributionsByAccount` sin cambios |

## 4. Trazabilidad final

| HU | Endpoint(s) | Pruebas | Postman |
|----|-------------|---------|---------|
| HU-01 | E1, E2 | `FinancialAccountTypeServiceImplTest.findAll...`, `AccountTypeRestControllerTest` | felices 2–3 |
| HU-02 | E3, E4, E5 | `FinancialAccountTypeServiceImplTest`, `AccountTypeRestControllerTest`, `FinancialAccountTypeRepositoryTest` | felices 1, 4, 22; error E05–E10, E20c |
| HU-03 | E6, E7 | `FinancialAccountServiceImplTest.findAll/findById`, `FinancialAccountRestControllerTest` | felices 6a–7; error E15, E19 |
| HU-04 | E8 | `FinancialAccountServiceImplTest.create...`, `FinancialAccountMapperTest` | felices 5; error E11–E14 |
| HU-05 | E9, E10 | `FinancialAccountServiceImplTest.update/delete...`, `AccountCategoryUsageQueriesTest` | felices 8, 21; error E16–E17, E20e |
| HU-06 | E11 | `BalanceServiceImplTest`, `FinancialAccountRestControllerTest.balance...` | felices 9, 13; error E18 |
| HU-07 | E12, E13 | `CategoryServiceImplTest.findAll/findById`, `CategoryRepositoryTest` | felices 14a–15, 17; error E21–E22, E28 |
| HU-08 | E14, E15, E16 | `CategoryServiceImplTest.create/update/delete`, `CategoryRestControllerTest` | felices 10, 20c–20d; error E23, E29–E30, E33 |
| HU-09 | E14, E15, E16 | `CategoryServiceImplTest` (global, ADMIN, CA-64–CA-66), `CategoryRestControllerTest` | felices 16, 18–19; error E24–E27, E31–E32 |

## 5. Hallazgos y pendientes

- `data.sql` también se carga en los `@DataJpaTest`; las pruebas de repositorio que cuentan filas deben usar `contains` y no listas exactas (afectó a `CategoryRepositoryTest`).
- `Permission` compara por `id`: un helper de prueba que arme permisos sin `id` colapsa los permisos en el `Set`. `TransactionRestControllerTest` tiene el mismo patrón, pero solo pasa un permiso por usuario, así que hoy no le afecta (no se tocó).
- Consecuencia aceptada del diseño (CA-64): se puede crear una global con el mismo nombre que una categoría propia de un usuario.
- Pendiente de la persona: importar/confirmar la carpeta en el workspace compartido de Postman, ejecutar el Collection Runner y exportar; commitear los documentos de cierre (T16, sin hash aún).

## 6. Cambios en la memoria

- Aplicados con la confirmación de la persona (2026-11-08):
  - `.claude/memory/architecture.md`: M2 completo en repositorios, servicios y controladores; `AccountBalance` entre los `service/result`; el saldo de cuenta deja de estar «Pendiente» (`IBalanceService`); M2 integra el contrato de aportes de M6.
  - `.claude/memory/conventions.md`: nota «Categorías globales (M2)» en Autorización (campo `global`, `admin` calculado en el controlador, 403 / 404, unicidad de globales en el servicio).
  - `docs/modelo_datos.md` §M2: RF13 extendido a recurrentes y presupuestos (para globales cuentan los usos de cualquier usuario) y unicidad de nombres globales validada en el servicio.
