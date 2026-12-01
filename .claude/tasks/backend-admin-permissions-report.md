# Informe de implementación: Permisos propios del ADMIN (`CATALOG_ADMIN`)

| Campo | Valor |
|-------|-------|
| Slug | `backend-admin-permissions` |
| Rama | `develop` (por indicación de la persona; las tareas decían `feature/rest-backend-admin-permissions`) |
| Fecha de inicio | 2026-12-01 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `OwnershipLookup.visibleCategory` | `service/` | 404 de una categoría ajena o inexistente; sin cambios |
| `EntityNotFoundException`, `AccessDeniedException` | `exception/`, Spring Security | 404 y 403 existentes |
| `RestExceptionHandler` | `exception/` | convierte `AccessDeniedException` en 403 `ProblemDetail` |
| `JwtAuthenticationFilter` + `CustomUserDetailsService` | `security/` | recarga los permisos de la base en cada petición, así que el cambio de permisos es inmediato |
| `ProfileRestControllerTest` | `src/test/java/.../controller/rest/` | patrón (`seeded`, `token`, `newUser`) para `AdminPermissionsIntegrationTest` |
| `TestSecurityUsers.asUser`, `usuario(...)` de cada test de controlador | `src/test/java/.../security/` y tests REST | usuarios con rol y permisos explícitos |
| `RestControllerMockTestBase` | `src/test/java/.../controller/rest/` | contexto compartido de las pruebas con servicios simulados |
| `tokenMateo` y su login | colección de Postman, `0 - Login` | segundo usuario para los pasos de «recurso ajeno» (no se crea login nuevo) |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `ICategoryService` / `CategoryServiceImpl` | `service/`, `service/impl/` | parámetro `financeWriter` en `create`, `update` y `delete` |
| `CategoryRestController` | `controller/rest/` | `@PreAuthorize` con `CATALOG_ADMIN`; calcular `financeWriter`; textos de Swagger |
| `AccountTypeRestController` | `controller/rest/` | `@PreAuthorize` de las dos lecturas |
| `data.sql` | `src/main/resources/` | permiso nuevo y permisos del rol `ADMIN` |
| Colección de Postman | `src/test/postman/` | login del ADMIN, `E37`, requests nuevos y seis pasos que cambian de token |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `docs/migracion_permisos_admin.sql` | `prod` no carga `data.sql`; no hay mecanismo de migración en el proyecto (ni Flyway ni Liquibase) |
| `AdminMigrationScriptTest` | nada prueba scripts SQL de `docs/` |
| `AdminPermissionsIntegrationTest` | no existía una prueba de los permisos reales de las cuentas semilla contra los endpoints |

### Contradicciones entre el código y la memoria

- Ninguna. El código coincide con `architecture.md` y `conventions.md` en lo que toca el feature. Dato de contexto: `conventions.md` decía «No se crean permisos nuevos»; ya se actualizó con la aprobación de la persona antes de implementar.

### Impacto en el plan

- Ninguno. Dos precisiones ya aplicadas al plan antes de implementar: `tokenMateo` ya existía en la colección (no se crea `tokenUserB`) y el generador `generate-debts-savings.cjs` ya no está en el repo (los cambios de Postman van directo sobre el JSON).

### Revisión previa de pruebas que dependen del ADMIN (T01)

- `grep` de `"ADMIN"`, `ROLE_ADMIN` y `assignRole` en `src/test/java`: 14 archivos. Las pruebas de controlador REST usan `usuario("ADMIN", ...)` con permisos explícitos, así que no dependen de `data.sql`. Las que cargan al ADMIN semilla con servicios reales son `ProfileRestControllerTest` (`isAuthenticated()`), `RestCorsIntegrationTest` (`hasRole('ADMIN')` sobre `/rest/currencies`), `UserControllerTest` y `AccessAccountSearchIntegrationTest` (MVC y repositorio, sin permisos de finanzas). Ninguna llama a finanzas con el ADMIN semilla esperando 200 o 404. Los fixtures de `SecurityUserTest` y `CustomUserDetailsServiceTest` se ajustan en T05.

## 1.1 Línea base (develop sin cambios de código, 2026-12-01)

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | `BUILD SUCCESS`: 2006 pruebas, 0 fallos, 0 omitidas |
| Newman, colección completa (app en `dev` recién iniciada, puerto 8081 porque el 8080 estaba ocupado por otro proceso) | 371 requests, 371 scripts de prueba, 944 aserciones, 0 fallos |

Comando de Newman: `npx newman@6 run src/test/postman/finanzas-personales.postman_collection.json --env-var "baseUrl=http://localhost:8081/finanzas-personales"`.

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | `1e4af43` | 9 | 0 | Se trabaja en `develop` en vez de crear `feature/rest-backend-admin-permissions`, por indicación de la persona (los commits se suman a la PR abierta hacia `main`). Commits sin trailer de coautoría, también por indicación. Newman en el puerto 8081 porque el 8080 estaba ocupado por otro proceso. |
| T02 | `766976f` | 6 | 10 (`CategoryServiceImplTest`) | Ninguna. En `CategoryRestControllerTest` solo se ajustaron los `eq(...)`. |
| T03 | `3a0c0b8` | 3 | 7 (`CategoryRestControllerTest`) | El caso «USER con `global=true` → 403» de la tarea ya lo cubría el existente `CA-65`; no se duplicó. |
| T04 | `7666bca` | 3 | 4 (`AccountTypeRestControllerTest`) | Ninguna. |
| T05 | `2500da0` | 3 | 0 (se ajusta el fixture de `SecurityUserTest`) | `CustomUserDetailsServiceTest` no se tocó: su fixture solo usa `USER_READ` y no depende de `FINANCE_*`. En `SecurityUserTest` el permiso duplicado entre roles pasó de `FINANCE_READ` a `USER_READ` (fixture sintético). |
| T06 | `f9c72c7` | 4 | 3 (`AdminMigrationScriptTest`) | Las dos inserciones del script usan `LEFT JOIN ... IS NULL` en vez de `NOT EXISTS`: con `NOT EXISTS`, H2 fallaba por clave duplicada en la segunda ejecución de la misma sentencia dentro de una sesión. Plan §7 actualizado. |
| T07 | `901a898` | 2 | 45 (`AdminPermissionsIntegrationTest`, con las pruebas parametrizadas) | Ninguna. Se hizo la mutación pedida: darle `CATALOG_ADMIN` a `GET /rest/accounts` hace fallar dos pruebas. |
| T08 | `6ab4d53` | 2 | 14 requests de Postman (11 de error y 3 felices) y 2 aserciones nuevas en `Login admin` | Ninguna. |
| T09 | `caf668b` | 2 | 0 (6 requests cambian de token a `tokenMateo`) | Ninguna: Mateo no participa en `planErrorId` ni tiene movimientos de octubre, como se esperaba. |
| T10 | `3e3d447` | 5 | 0 | Se agregó a `conventions.md` que «de otro usuario» en Postman se prueba con `tokenMateo`. |
| T11 | (este commit) | 5 | 0 | Ninguna. |

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | `BUILD SUCCESS` |
| Cobertura de lo tocado (JaCoCo) | `CategoryServiceImpl` 98,1 % de instrucciones y 100 % de ramas; `CategoryRestController` y `AccountTypeRestController` 100 % de instrucciones (sin ramas) |
| Pruebas totales / nuevas | 2075 / 69 (línea base 2006; 0 fallos, 0 omitidas) |
| Colección de Postman completa en Newman (base `dev` recién iniciada) | 385 requests, 385 scripts de prueba, 973 aserciones, 0 fallos (línea base: 371 / 944 / 0) |
| Swagger | 93 operaciones y 17 etiquetas, igual que antes; los 403 de `categories` y `account-types` mencionan `CATALOG_ADMIN` |
| MVC sin regresiones | OK: login del ADMIN (302), `/mvc/admin/users`, `/roles`, `/permissions` y `/roles/new` responden 200; `CATALOG_ADMIN` aparece en la lista de permisos y en el formulario de roles |
| Comprobación real con la app (`dev`) | El token del ADMIN trae `CATALOG_ADMIN` y no `FINANCE_*`; `GET /rest/accounts`, `/transactions`, `/budgets`, `/debts`, `/savings-plans` y `/reports/monthly-summary` → 403; `GET /rest/categories` y `/account-types` → 200; `POST /rest/categories` con `global:false` → 403 y con `global:true` → 201 |

## 4. Trazabilidad final

| HU / CA / RN | Endpoint(s) | Prueba(s) | Request(s) de Postman |
|--------------|-------------|-----------|-----------------------|
| HU-01 (CA-01, CA-12, RN-01) | login y todo el API de finanzas | `AdminPermissionsIntegrationTest.seedAdminAuthorities`, `seedUserAuthorities`, `adminLoginTokenCarriesTheNewPermissions` | `0 - Login / Login admin` (decodifica el token) |
| HU-01 (CA-02, CA-03) | `/rest/accounts/**`, `/transactions`, `/recurring-transactions`, `/budgets/**`, `/debts/**`, `/savings-plans/**`, `/reports/**` | `adminCannotReadFinance` (20 rutas), `adminCannotWriteFinance` (10 escrituras), `noFinanceEndpointIsReachableByTheAdmin` | `1 / E37`, `E40`–`E48` |
| HU-01 (CA-04) | `GET /rest/accounts` | `adminWithUserRoleKeepsFinance`; `CategoryServiceImplTest.deleteOwnByAdminWithFinanceWriter` | — |
| HU-02 (CA-05) | C1, C2 | `adminListsOnlyGlobalCategories`; `CategoryRestControllerTest.catalogAdminReadsCategories` | `1 / 25` |
| HU-02 (CA-06, RN-05, C-03) | C3 | `adminManagesAGlobalCategory`, `adminCannotCreateOwnCategories`; `CategoryServiceImplTest.createOwnWithoutFinanceWriter`, `createGlobalByAdminWithoutFinanceWriter`; `CategoryRestControllerTest.catalogAdminCreatesGlobal`, `catalogAdminCreatesOwnReturns403` | `1 / E38`, `E39` |
| HU-02 (CA-07) | C4, C5 | `adminSeesOthersOwnCategoriesAsMissing`, `adminCannotDeleteAGlobalInUse`; `CategoryServiceImplTest.updateGlobalByAdminWithoutFinanceWriter`, `updateForeignOwnByAdminWithoutFinanceWriter`, `deleteGlobalInUseByAdminWithoutFinanceWriter`, `deleteGlobalByAdminWithoutFinanceWriter` | `1 / E31`, `E32` (sin cambios) |
| HU-02 (CA-08, RN-02, RN-03) | C3–C5 | `userCannotCreateGlobalCategories`; `CategoryServiceImplTest.createGlobalWithoutAdminNorFinanceWriter`, `updateOwnWithoutFinanceWriter`, `deleteOwnWithoutFinanceWriter`; `CategoryRestControllerTest.withoutCatalogOrFinancePermissionsReturns403` | — |
| HU-03 (CA-09, CA-10) | C6, C7 | `adminReadsAccountTypes`, `userStillReadsAccountTypes`; `AccountTypeRestControllerTest.catalogAdminReads`, `financeReaderStillReads`, `catalogAdminWithoutAdminRoleCannotWrite`, `catalogAdminWrites` | `1 / 23`, `24` |
| HU-04 (CA-11, CA-13) | MVC y login | suite completa (2075 pruebas) y comprobación manual del MVC | — |
| HU-04 (CA-16, RN-06) | MVC de roles y permisos | `removingTheRolePermissionTakesEffectImmediately`; `PermissionServiceTest` (borrar un permiso asignado ya responde 409) | — |
| HU-05 (CA-14, CA-15) | `docs/migracion_permisos_admin.sql` | `AdminMigrationScriptTest.migratesThePreviousState`, `isIdempotent`, `doesNothingOnAnAlreadyMigratedDatabase` | — |
| RN-02 (solo siete métodos) | — | `AdminPermissionsIntegrationTest.catalogAdminOpensExactlySevenMethods` | — |
| Recursos ajenos con otro usuario | — | — | `3 / 14`, `15`, `16`; `5 / Plan ajeno`; `6 / 16`, `17` (ahora con `tokenMateo`) |

## 5. Hallazgos y pendientes

- El puerto 8080 del equipo estaba ocupado por un proceso Java ajeno a esta sesión; no se tocó (Newman y las comprobaciones manuales usaron el 8081).
- **El script no se probó contra PostgreSQL**: no hay una instancia disponible. Está escrito con SQL estándar (`INSERT ... SELECT` con `LEFT JOIN ... IS NULL` y `DELETE ... IN (SELECT ...)`) y se probó contra H2 con `AdminMigrationScriptTest`. Conviene correrlo una vez sobre una copia de la base `prod` antes de usarlo.
- **Orden de despliegue en `prod`: primero el código nuevo y después el script.** Si se corre el script con el código anterior, el ADMIN pierde `FINANCE_WRITE` y el código viejo le exige ese permiso para administrar categorías globales, así que recibiría 403 hasta que se despliegue. Si se despliega el código nuevo y no se corre el script, nada se rompe, pero el ADMIN sigue teniendo acceso a finanzas porque conserva `FINANCE_*`.
- El frontend debe ajustarse (sección 8 de la spec): ruta de inicio del ADMIN, aviso de «sin permisos» del perfil y el menú de categorías con `FINANCE_READ` o `CATALOG_ADMIN`. Un token emitido antes del cambio sigue trayendo `FINANCE_*` en el claim `authorities` (solo lo lee el frontend para el menú); el servidor ya lo trata con los permisos actuales de la base.

## 6. Cambios en la memoria

- Antes de implementar, con la aprobación de la persona: `conventions.md` (tabla de autorización y regla de permisos nuevos), `prd.md` (rol `ADMIN`, permisos y fila del backlog), `architecture.md` (sección Autorización) y `docs/modelo_datos.md` (semilla de permisos por rol).
- En T10: se quitaron las marcas «objetivo» de `conventions.md`, `prd.md` y `architecture.md`, y `conventions.md` agrega que en Postman «de otro usuario» se prueba con `tokenMateo`.
