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
| T01 | (ver `git log`) | 9 (spec, plan, tareas, informe, `AGENTS.md`, 3 de `memory/`, `docs/modelo_datos.md`) | 0 | Se trabaja en `develop` en vez de crear `feature/rest-backend-admin-permissions`, por indicación de la persona (los commits se suman a la PR abierta hacia `main`). Commits sin trailer de coautoría, también por indicación de la persona. Newman en el puerto 8081 por ocupación del 8080. |

## 3. Resultado

Pendiente (se completa en T11).

## 4. Trazabilidad final

Pendiente (se completa en T11).

## 5. Hallazgos y pendientes

- El puerto 8080 del equipo estaba ocupado por un proceso Java ajeno a esta sesión; no se tocó.

## 6. Cambios en la memoria

- Antes de implementar, con la aprobación de la persona: `conventions.md` (tabla de autorización y regla de permisos nuevos), `prd.md` (rol `ADMIN`, permisos y fila del backlog), `architecture.md` (sección Autorización) y `docs/modelo_datos.md` (semilla de permisos por rol), marcados como «objetivo» hasta T10.
