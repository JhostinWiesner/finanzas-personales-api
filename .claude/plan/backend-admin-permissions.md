# Plan: Permisos propios del ADMIN (`CATALOG_ADMIN`)

| Campo | Valor |
|-------|-------|
| Slug | `backend-admin-permissions` |
| Spec | [`specs/backend-admin-permissions.md`](../specs/backend-admin-permissions.md) |
| Responsable | A — Jhostin (toca pruebas y Postman de B y C) |
| Rama | `feature/rest-backend-admin-permissions` (desde `develop`) |
| Estado | Implementado |
| Última actualización | 2026-12-01 |

## 1. Resumen y trazabilidad

El cambio es de **datos y autorización**, no de modelo. (1) `data.sql` quita al rol `ADMIN` los permisos `FINANCE_READ`, `FINANCE_WRITE` y `SAVINGS_MANAGE` y le agrega el permiso nuevo `CATALOG_ADMIN`. (2) Siete métodos de dos controladores (`categories` y `account-types`) aceptan `CATALOG_ADMIN` además del permiso actual. (3) `CategoryServiceImpl` recibe un parámetro nuevo, `financeWriter`, para negar las categorías propias a quien solo tiene `CATALOG_ADMIN`. (4) Un script SQL idempotente en `docs/` aplica lo mismo en `prod`, donde `data.sql` no corre. El resto de endpoints de finanzas, ahorro y reportes **no se toca**: el 403 del ADMIN sale de que ya no tiene esos permisos.

| HU | Endpoints / artefactos | Métodos de servicio |
|----|------------------------|---------------------|
| HU-01 (ADMIN sin finanzas) | Ninguno cambia de código. `data.sql` (RN-01); aplica a todo `/rest/accounts/**`, `/rest/transactions`, `/rest/recurring-transactions`, `/rest/budgets/**`, `/rest/debts/**`, `/rest/savings-plans/**`, `/rest/reports/**` | — |
| HU-02 (categorías globales) | C1–C5 (`/rest/categories`) | `ICategoryService.create`, `update`, `delete` (nuevo parámetro `financeWriter`); `findAll` y `findById` sin cambios |
| HU-03 (tipos de cuenta) | C6, C7 (`GET /rest/account-types[/{id}]`) | `IFinancialAccountTypeService.findAll`, `findById` sin cambios |
| HU-04 (sin regresiones) | MVC, login | Sin cambios |
| HU-05 (bases existentes) | `docs/migracion_permisos_admin.sql` | — |

## 2. Contrato de la API

Base: `/finanzas-personales/rest`. **No hay endpoints, DTOs ni códigos nuevos.** Solo cambia quién entra a siete métodos.

| # | Verbo y ruta | Permiso (antes → después) | Request | Response | Éxito | Errores |
|---|--------------|---------------------------|---------|----------|-------|---------|
| C1 | `GET /categories` | `hasAuthority('FINANCE_READ')` → `hasAnyAuthority('FINANCE_READ','CATALOG_ADMIN')` | — | `List<CategoryResponse>` | 200 | 400, 401, 403 |
| C2 | `GET /categories/{id}` | igual que C1 | — | `CategoryResponse` | 200 | 400, 401, 403, 404 |
| C3 | `POST /categories` | `hasAuthority('FINANCE_WRITE')` → `hasAnyAuthority('FINANCE_WRITE','CATALOG_ADMIN')` | `CategoryRequest` | `CategoryResponse` | 201 + `Location` | 400, 401, 403, 409 |
| C4 | `PUT /categories/{id}` | igual que C3 | `CategoryUpdateRequest` | `CategoryResponse` | 200 | 400, 401, 403, 404, 409 |
| C5 | `DELETE /categories/{id}` | igual que C3 | — | — | 204 | 400, 401, 403, 404, 409 |
| C6 | `GET /account-types` | `hasAuthority('FINANCE_READ')` → `hasAnyAuthority('FINANCE_READ','CATALOG_ADMIN')` | — | `List<AccountTypeResponse>` | 200 | 401, 403 |
| C7 | `GET /account-types/{id}` | igual que C6 | — | `AccountTypeResponse` | 200 | 400, 401, 403, 404 |

La escritura de `account-types` y los catálogos de monedas y programas siguen en `hasRole('ADMIN')` (sin cambio).

**Quién recibe qué en C3–C5** (decisión C-03, RN-03, RN-05). La matriz la aplica el servicio, después del `@PreAuthorize`:

| Quien llama | `global: true` / categoría global | Categoría propia |
|-------------|-----------------------------------|------------------|
| USER (`FINANCE_WRITE`, sin rol ADMIN) | 403 (como hoy) | permitido (como hoy) |
| ADMIN sin rol `USER` (`CATALOG_ADMIN`, rol ADMIN) | permitido | crear: 403; editar o borrar una ajena: 404; una propia suya: 403 (caso raro, ver §11) |
| ADMIN que conserva el rol `USER` (`FINANCE_WRITE` + `CATALOG_ADMIN` + rol ADMIN) | permitido | permitido |
| Cuenta con `CATALOG_ADMIN` sin rol ADMIN (mal configurada desde el MVC) | 403 (la regla «global exige rol ADMIN» no cambia) | 403 |

Ejemplo de C3 con un ADMIN sin rol `USER`:

```json
POST /rest/categories   { "name": "Mascotas", "type": "G", "global": true }   → 201
POST /rest/categories   { "name": "Mascotas", "type": "G" }                    → 403 ProblemDetail
```

## 3. DTOs

Ninguno nuevo. `CategoryRequest` ya tiene `global` (por defecto `false`).

## 4. Mappers

Ninguno.

## 5. Repositorios

Ninguno. `ICategoryRepository.findVisible` ya devuelve solo las globales cuando la cuenta no tiene categorías propias.

## 6. Servicios

`ICategoryService` agrega `boolean financeWriter` justo después de `admin` en `create`, `update` y `delete`. `findAll` y `findById` no cambian.

```java
Category create(Long accessAccountId, boolean admin, boolean financeWriter, boolean global, Category category);
Category update(Long accessAccountId, boolean admin, boolean financeWriter, Long id, Category changes);
void delete(Long accessAccountId, boolean admin, boolean financeWriter, Long id);
```

| Método | Reglas | Validaciones y excepciones (en este orden) | Tx |
|--------|--------|--------------------------------------------|----|
| `create` | RN-03, RN-05 | `global && !admin` → `AccessDeniedException` («Solo un administrador puede crear categorías globales.», existente); `!global && !financeWriter` → `AccessDeniedException` («Solo quien gestiona finanzas puede crear categorías propias.»); luego nombre repetido → `ConflictException` (sin cambios) | `@Transactional` |
| `update` | RN-03, RN-05 | `findModifiable`: visibilidad → `EntityNotFoundException` (404); `global && !admin` → 403 (existente); `propia && !financeWriter` → `AccessDeniedException` («Solo quien gestiona finanzas puede modificar categorías propias.»); en uso → `ConflictException` | `@Transactional` |
| `delete` | RN-03, RN-05 | igual que `update` | `@Transactional` |

`CategoryRestController`: el helper `isAdmin(user)` pasa a `hasAuthority(user, name)`. Calcula `admin = hasAuthority(user, "ROLE_ADMIN")` y `financeWriter = hasAuthority(user, "FINANCE_WRITE")`, y los pasa al servicio. Cambian los `@PreAuthorize` de C1–C5 y los textos de Swagger (§7).

## 7. Seguridad y configuración

- **`WebSecurityConfig`: sin cambios.** Los 401/403 y la cadena no se tocan.
- **`AccountTypeRestController`:** C6 y C7 con `hasAnyAuthority('FINANCE_READ','CATALOG_ADMIN')`. Actualizar `@Tag` («lectura con FINANCE_READ o CATALOG_ADMIN y escritura solo ADMIN») y la descripción del 403.
- **`CategoryRestController`:** C1–C5 como en §2. Textos del 403: C1 y C2 «Sin FINANCE_READ ni CATALOG_ADMIN»; C3 «Sin FINANCE_WRITE ni CATALOG_ADMIN; un USER intenta crear una global; o quien solo gestiona el catálogo intenta crear una propia»; C4 y C5 análogo. Los **códigos** de cada `@ApiResponse` no cambian, así que `OpenApiDocsIntegrationTest` no necesita cambios (93 operaciones, 87 protegidas, 17 etiquetas según `architecture.md`; verificar el total al implementar).
- **`data.sql` (dev).** Insertar `CATALOG_ADMIN` después de `PERMISSIONS_WRITE` (queda con id 9). Va al final porque `data.sql` asigna al rol `USER` los permisos por posición, `(2, 3)`, `(2, 4)` y `(2, 5)`; si el nuevo se insertara antes, esos ids cambiarían. Borrar los tres `INSERT` de `role_permissions` `(1, 3)`, `(1, 4)` y `(1, 5)`, y ampliar el `INSERT ... SELECT` final del rol `ADMIN` con `'CATALOG_ADMIN'`:

```sql
INSERT INTO permissions (name, description)
VALUES ('CATALOG_ADMIN', 'Permiso para administrar categorías globales y consultar los tipos de cuenta');
-- ...
WHERE r.name = 'ADMIN' AND p.name IN ('ROLES_READ', 'ROLES_WRITE', 'PERMISSIONS_WRITE', 'CATALOG_ADMIN');
```

- **Script para `prod`: `docs/migracion_permisos_admin.sql`** (decisión C-02). Idempotente y sin ids a mano; sirve para H2 y PostgreSQL. Las dos inserciones usan `LEFT JOIN ... IS NULL` y no `NOT EXISTS`: en H2 la segunda ejecución de esa sentencia en una misma sesión no veía la fila recién insertada y fallaba por clave duplicada (se comprobó al implementar T06). Encabezado con cuándo correrlo (una sola vez por base existente, antes o después de desplegar) y que el efecto es inmediato (el filtro JWT recarga los roles de la base en cada petición, así que no hay que invalidar tokens).

```sql
INSERT INTO permissions (name, description)
SELECT 'CATALOG_ADMIN', 'Permiso para administrar categorías globales y consultar los tipos de cuenta'
FROM roles r
LEFT JOIN permissions p ON p.name = 'CATALOG_ADMIN'
WHERE r.name = 'ADMIN' AND p.id IS NULL;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r
JOIN permissions p ON p.name = 'CATALOG_ADMIN'
LEFT JOIN role_permissions rp ON rp.role_id = r.id AND rp.permission_id = p.id
WHERE r.name = 'ADMIN' AND rp.role_id IS NULL;

DELETE FROM role_permissions
WHERE role_id = (SELECT id FROM roles WHERE name = 'ADMIN')
  AND permission_id IN (SELECT id FROM permissions
                        WHERE name IN ('FINANCE_READ', 'FINANCE_WRITE', 'SAVINGS_MANAGE'));
```

- **MVC:** sin cambios. Las plantillas de roles y permisos listan los permisos desde la base, así que `CATALOG_ADMIN` aparece solo. Ninguna plantilla ni controlador MVC referencia `FINANCE_*` ni `SAVINGS_MANAGE`.

## 8. Estrategia de pruebas

**Regla de las pruebas de seguridad (trampa conocida).** Spring MVC resuelve y valida el `@RequestBody` **antes** de que `@PreAuthorize` se evalúe. Un `POST` con un cuerpo inválido responde 400, no 403. Toda prueba que espere 403 en un `POST` o `PUT` debe mandar un cuerpo **válido**.

**`CategoryServiceImplTest`** (`src/test/java/com/icesi/mocks/`). Actualizar las llamadas existentes con el parámetro nuevo (`financeWriter = true` en los casos de USER y de ADMIN+USER) y agregar:

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `create` propia con `admin=true, financeWriter=false` | CA-06, RN-05 | `AccessDeniedException`; no se consulta el repositorio de nombres ni se guarda |
| `create` global con `admin=true, financeWriter=false` | CA-06, HU-02 | guarda con `accessAccount = null` |
| `create` global con `admin=false, financeWriter=true` | CA-08 | `AccessDeniedException` (regla existente) |
| `create` global con `admin=false, financeWriter=false` | RN-02 | `AccessDeniedException` |
| `update` global con `admin=true, financeWriter=false` | CA-07 | actualiza |
| `update` propia visible con `admin=true, financeWriter=false` | RN-03, RN-05 | `AccessDeniedException`; no guarda |
| `update` propia ajena con `admin=true, financeWriter=false` | CA-07 | `EntityNotFoundException` (404 gana al 403) |
| `delete` global en uso con `admin=true, financeWriter=false` | CA-07 | `ConflictException` |
| `delete` propia con `admin=true, financeWriter=false` | RN-03, RN-05 | `AccessDeniedException` |
| `delete` propia con `admin=false, financeWriter=true` | CA-04 | borra (camino feliz existente) |

**`CategoryRestControllerTest`** (servicios simulados; `usuario(rol, permisos...)`). Actualizar los `eq(...)` de `create`, `update` y `delete` con el parámetro nuevo y agregar:

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `usuario("ADMIN","CATALOG_ADMIN")` GET lista y GET por id | CA-05 | 200 |
| mismo usuario POST `global:true` | CA-06 | 201; el servicio recibe `admin=true, financeWriter=false, global=true` |
| mismo usuario POST `global:false`; el mock lanza `AccessDeniedException` | CA-06 | 403; el servicio recibe `admin=true, financeWriter=false, global=false` |
| mismo usuario PUT y DELETE de una global | CA-07 | 200 y 204 |
| mismo usuario PUT y DELETE de una propia de otro usuario; el mock lanza `EntityNotFoundException` | CA-07 | 404 |
| `usuario("USER","FINANCE_WRITE")` POST `global:true`; el mock lanza `AccessDeniedException` | CA-08 | 403 |
| `usuario("ADMIN","FINANCE_READ","FINANCE_WRITE","CATALOG_ADMIN")` POST sin `global` | CA-04 | 201; `admin=true, financeWriter=true, global=false` |
| usuario sin `FINANCE_*` ni `CATALOG_ADMIN` en GET y POST (cuerpo válido) | RN-02 | 403 |
| el caso existente CA-66 (ADMIN con `global=false` crea una propia) | CA-04 | sigue en verde con `financeWriter=true` |

**`AccountTypeRestControllerTest`** (servicios simulados):

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `usuario("ADMIN","CATALOG_ADMIN")` GET lista y GET por id | CA-09 | 200 |
| `usuario("USER","FINANCE_READ")` GET lista y por id | CA-10 | 200 (ya existe; no se rompe) |
| `usuario("USER","CATALOG_ADMIN")` (sin rol ADMIN) POST con cuerpo válido | RN-02 | 403 (la escritura sigue en `hasRole('ADMIN')`) |
| `usuario("ADMIN","CATALOG_ADMIN")` POST, PUT y DELETE | RN-02 | 201, 200 y 204 (el rol ADMIN basta) |

**`AdminPermissionsIntegrationTest`** (nuevo, `src/test/java/com/icesi/security/`). `@SpringBootTest @AutoConfigureMockMvc @Transactional` con los servicios reales, igual que `ProfileRestControllerTest` (mismo contexto compartido; sin `@MockitoBean` propios). Patrón de apoyo: `seeded(email)`, `token(account)` y `newUser()` de `ProfileRestControllerTest`; extraerlos a un helper de `src/test/java/com/icesi/security/` solo si se usan en más de dos clases.

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Las autoridades del ADMIN semilla (`SecurityUser` desde la base) | CA-01, RN-01 | contienen `ROLE_ADMIN`, `USER_READ`, `USER_WRITE`, `ROLES_*`, `PERMISSIONS_WRITE` y `CATALOG_ADMIN`; no contienen `FINANCE_READ`, `FINANCE_WRITE` ni `SAVINGS_MANAGE` |
| El token del login del ADMIN | CA-12 | `POST /rest/public/auth/login` responde 200 y el claim `authorities` trae `CATALOG_ADMIN` y no trae `FINANCE_*` |
| Autoridades del USER semilla (Laura) | RN-01 | conserva `FINANCE_READ`, `FINANCE_WRITE`, `SAVINGS_MANAGE` y no tiene `CATALOG_ADMIN` |
| GET como ADMIN semilla a `/rest/accounts`, `/rest/accounts/balance`, `/rest/accounts/1`, `/rest/accounts/1/balance`, `/rest/transactions`, `/rest/recurring-transactions`, `/rest/budgets`, `/rest/budgets/execution`, `/rest/budgets/suggestions`, `/rest/debts`, `/rest/debts/summary`, `/rest/debts/1/payments`, `/rest/savings-plans`, `/rest/savings-plans/invitations`, `/rest/savings-plans/1/participants`, `/rest/savings-plans/1/contributions` y los cuatro `/rest/reports/...` | CA-02 | 403 en cada uno (prueba parametrizada) |
| Escrituras como ADMIN semilla, **con cuerpo válido** (tomar las constantes de cuerpo de las pruebas de cada controlador): `POST /rest/accounts`, `POST /rest/transactions`, `POST /rest/recurring-transactions`, `POST /rest/budgets`, `POST /rest/debts`, `POST /rest/savings-plans`; y sin cuerpo: `DELETE /rest/accounts/1`, `PATCH /rest/savings-plans/1/close`, `POST /rest/recurring-transactions/1/confirm` (con su cuerpo) | CA-03 | 403 en cada una |
| Recorrido estructural de `@PreAuthorize` | CA-02, CA-03, RN-02 | Con `RequestMappingHandlerMapping`, para todo método de `com.icesi.controller.rest`: (a) los métodos cuya expresión nombra `FINANCE_*` o `SAVINGS_MANAGE` y **no** `CATALOG_ADMIN` son más de 60 (evita que el test pase vacío) y ninguno comparte permisos con las autoridades del ADMIN semilla; (b) los métodos cuya expresión nombra `CATALOG_ADMIN` son **exactamente** los siete C1–C7 |
| ADMIN semilla con rol `USER` agregado (`accountService.assignRole(adminId, "USER")`) | CA-04 | `GET /rest/accounts` → 200 |
| ADMIN semilla: `GET /rest/categories` y `GET /rest/account-types` | CA-05, CA-09 | 200; la lista de categorías trae solo globales (`global: true`) |
| ADMIN semilla: `POST /rest/categories` con `global:true`, luego `PUT` y `DELETE` de esa categoría | CA-06, CA-07 | 201, 200 y 204 |
| ADMIN semilla: `POST /rest/categories` con `global:false` y sin el campo | CA-06, C-03 | 403 en ambos |
| ADMIN semilla: `PUT` y `DELETE` de una categoría propia de Laura (id de la semilla) | CA-07 | 404 |
| ADMIN semilla: `DELETE` de una global con movimientos (semilla: `Alimentación`) | CA-07 | 409 |
| Laura (USER) crea una categoría con `global:true` | CA-08 | 403 |
| Laura lista `GET /rest/account-types` | CA-10 | 200 |
| Se quita `CATALOG_ADMIN` al rol `ADMIN` con `IRoleRepository` (transacción de la prueba) y el ADMIN semilla llama `GET /rest/categories` | CA-16, RN-06 | 403; el cambio se refleja sin generar otro token |

**`AdminMigrationScriptTest`** (nuevo, `src/test/java/com/icesi/repository/`). `@SpringBootTest @Transactional`. Usa `ScriptUtils.executeSqlScript` con la conexión de `DataSourceUtils.getConnection(dataSource)` (así participa en la transacción de la prueba y se revierte al final) sobre `new FileSystemResource("docs/migracion_permisos_admin.sql")`.

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| Se simula el estado anterior (borrar `CATALOG_ADMIN` y sus filas de `role_permissions`; volver a insertar `FINANCE_*` y `SAVINGS_MANAGE` para `ADMIN` con `JdbcTemplate`) y se ejecuta el script | CA-14 | `ADMIN` tiene `CATALOG_ADMIN` y no tiene los tres; `USER` conserva sus tres |
| Se ejecuta el script dos veces seguidas | CA-15 | no lanza error y el conteo de filas de `role_permissions` y de `permissions` no cambia en la segunda corrida |

**Pruebas existentes que se ajustan** (sin cambio de lógica, solo fixtures y expectativas):

- `SecurityUserTest` y `CustomUserDetailsServiceTest`: el rol `ADMIN` de su fixture pasa a `USER_READ`, `USER_WRITE` y `CATALOG_ADMIN`, igual que la semilla. La prueba de «un permiso en dos roles aparece una sola vez» conserva su permiso repetido (sigue siendo válido como fixture sintético).
- `ProfileRestControllerTest`: sin cambio (usa `isAuthenticated()`); solo se verifica que sigue en verde.
- `RestCorsIntegrationTest`: sin cambio (el ADMIN llama `/rest/currencies`, que usa `hasRole('ADMIN')`).
- `PermissionServiceTest`, `RoleServiceTest`, `UserControllerTest` y el resto de MVC: sin cambio; cubren CA-11.
- **Revisión previa obligatoria:** `grep -rn "ADMIN"` en `src/test/java` buscando pruebas de integración con servicios reales que llamen a finanzas con el ADMIN semilla y esperen 200/404. En esta revisión no hay ninguna (las de controlador usan `usuario(...)` con permisos explícitos), pero hay que confirmarlo antes de dar la tarea por cerrada.

## 9. Datos falsos

**Fixtures de prueba:** no hay builders nuevos. Los casos de unidad usan los de `CategoryServiceImplTest` (`globalCategory()`, `ownCategory()`). Los de integración usan la semilla: `admin.sistema@icesi.edu.co` (id 1, ADMIN), `laura.perez@icesi.edu.co` (id 2, USER, categoría propia `Gimnasio y Deporte`) y `mateo.rios@icesi.edu.co` (id 3, USER). «ADMIN con rol USER» se arma en la prueba con `assignRole` dentro de una transacción que se revierte.

**`data.sql` (dev):** solo el cambio de §7. No se agregan cuentas ni datos nuevos.

## 10. Postman

Cambios en `src/test/postman/finanzas-personales.postman_collection.json`. Los hace quien implementa, con el mismo procedimiento de las carpetas anteriores de A; las carpetas de B y C se tocan solo en los pasos que usan `tokenAdmin` (listados abajo). Validar la colección completa con Newman sobre una base recién iniciada (`dev`).

**`0 - Login`** (todos los logins van aquí). No hace falta un login nuevo: `Login participante de planes (Mateo)` ya guarda `tokenMateo` (usuario semilla `mateo.rios@icesi.edu.co`).

| Orden | Request | Variables | Tests |
|-------|---------|-----------|-------|
| ajuste | `Login admin` (existente) | guarda `tokenAdmin` | además: decodificar el payload del token (`JSON.parse(atob(...))`, normalizando base64url) y comprobar que `authorities` incluye `CATALOG_ADMIN` y no incluye `FINANCE_READ`, `FINANCE_WRITE` ni `SAVINGS_MANAGE` (CA-01, CA-12) |

**`1 - Cuentas y categorías`**, `Casos felices` y `Casos de error`:

| Request | Variables | Tests |
|---------|-----------|-------|
| Ajuste de `E37 - Saldo consolidado de un ADMIN (solo sus cuentas)` → renombrar «ADMIN sin finanzas» | `tokenAdmin` | 403 en vez de 200 (CA-02) |
| Nuevo: `GET {{baseUrl}}/rest/account-types` y `GET .../{{seedAccountTypeId}}` con ADMIN | `tokenAdmin` | 200 (CA-09) |
| Nuevo: `GET {{baseUrl}}/rest/categories` con ADMIN | `tokenAdmin` | 200; ninguna categoría con `global: false` (CA-05) |
| Nuevo, error: `POST {{baseUrl}}/rest/categories` con ADMIN y `global:false` (cuerpo válido) | `tokenAdmin` | 403 (CA-06) |
| Nuevo, error: `POST {{baseUrl}}/rest/categories` con ADMIN y sin `global` (cuerpo válido) | `tokenAdmin` | 403 (CA-06) |
| Nuevo, error: ADMIN llama GET a `/rest/accounts`, `/rest/transactions`, `/rest/recurring-transactions`, `/rest/budgets`, `/rest/debts`, `/rest/savings-plans` y `/rest/reports/monthly-summary` (siete requests, una por módulo) | `tokenAdmin` | 403 en cada una (CA-02) |
| Nuevo, error: ADMIN `POST /rest/accounts` y `POST /rest/savings-plans` con cuerpos válidos | `tokenAdmin`, `seedAccountTypeId` | 403 (CA-03) |
| Existentes `E31` y `E32` (PUT y DELETE de una categoría de otro usuario con ADMIN) | `tokenAdmin` | siguen en 404 (CA-07); no cambian |
| Existentes de categorías y tipos de cuenta creadas por el ADMIN (pasos 16, 18, 19, E25, tipos 1, 4, 22) | `tokenAdmin` | siguen en verde; no cambian |

**Pasos de B y C que usaban al ADMIN como «otro usuario»** (hoy esperan 404 o datos vacíos y con el ADMIN pasarían a 403). Se cambia su token a `tokenMateo` (ya existe) y se mantiene la expectativa original. Se comprueba con Newman: el 404 del plan exige que Mateo no sea participante de `planErrorId` (se crea en la carpeta 5) y el 200 vacío de los reportes exige que Mateo no tenga movimientos de octubre (la semilla no se los da):

| Carpeta | Request | Antes | Después |
|---------|---------|-------|---------|
| `3 - Presupuestos` | `14 - Consultar presupuesto ajeno`, `15 - Ejecución de presupuesto ajeno`, `16 - Actualizar presupuesto ajeno` | `tokenAdmin` | `tokenMateo`, 404 |
| `5 - Planes de ahorro` | `Plan ajeno aun ADMIN` → renombrar «Plan ajeno» | `tokenAdmin` | `tokenMateo`, 404 |
| `6 - Reportes` | `16 - Distribución de octubre con otro usuario (admin)`, `17 - Comparación de 2026 con otro usuario (admin)` → quitar «(admin)» | `tokenAdmin` | `tokenMateo`, mismos `pm.test` |

El generador `generate-debts-savings.cjs` ya no está en `src/test/postman/` (solo queda el JSON), así que los cambios se hacen directamente sobre el JSON, con un script de un solo uso que no se versiona.

## 11. Riesgos y decisiones

- **El 400 gana al 403 en escrituras.** Un `POST` con cuerpo inválido responde 400 antes de evaluar `@PreAuthorize`. Las pruebas de 403 usan cuerpos válidos (§8) y Postman igual. Documentado aquí para que nadie «arregle» el orden.
- **`financeWriter` se pasa como parámetro, no se deriva en el servicio.** El servicio no conoce la sesión; sigue el patrón de `admin`. Alternativa descartada: un record `CategoryActor(admin, financeWriter)` (más tipado, pero agrega una clase y obliga a reescribir todas las firmas y llamadas de prueba). El orden fijo `admin, financeWriter` se verifica en las pruebas del controlador con `eq(...)`.
- **Categoría propia de un ADMIN que perdió el rol `USER`.** La spec habla de «crear» (RN-05), pero RN-03 dice que una propia solo la crea, edita o borra quien tiene `FINANCE_WRITE`. Se aplica a las tres operaciones para que la regla sea una sola. El caso solo ocurre con datos viejos y no tiene prueba de integración: lo cubren las unitarias del servicio.
- **404 antes que 403.** Una categoría propia de otro usuario responde 404 también al ADMIN (CA-07, `OwnershipLookup` sin cambios).
- **`prod` sin semilla.** `spring.sql.init.mode=never` y `ddl-auto=update`: solo el script cambia el rol. Si nadie lo corre, el ADMIN de `prod` conserva `FINANCE_*` y no puede usar `CATALOG_ADMIN` porque el permiso no existe; las categorías globales pasarían a dar 403 a un ADMIN que hoy puede gestionarlas. Mitigación: el script se menciona en el informe de la entrega y en `architecture.md` (ya hecho); se prueba en `AdminMigrationScriptTest`. Alternativa descartada: un inicializador al arrancar (C-02), porque pisaría cambios hechos desde el MVC.
- **El MVC puede deshacer el cambio** (C-04, RN-06): quitar `CATALOG_ADMIN` del rol o devolverle `FINANCE_*`. Se prueba que el cambio se refleja en el siguiente request. Borrar el permiso asignado ya responde 409.
- **Sin invalidar tokens.** `JwtAuthenticationFilter` recarga el usuario y sus permisos de la base en cada petición, así que un token emitido antes del cambio ya queda sin `FINANCE_*`. El claim `authorities` del token viejo se queda desactualizado, pero solo lo lee el frontend para el menú; el frontend vuelve a iniciar sesión (ajuste del lado del frontend, §8 de la spec).
- **Conteos de `OpenApiDocsIntegrationTest`:** no cambian (sin endpoints nuevos). Si el implementador cambia solo textos, la matriz de códigos sigue pasando.
- **Cambios a `conventions.md`, `architecture.md`, `prd.md` y `docs/modelo_datos.md`:** ya aplicados con la confirmación de la persona (marcados como objetivo hasta que se implemente). Al cerrar la implementación hay que quitar la marca «objetivo» de `conventions.md` y `prd.md`.
- **Pruebas de B y C:** ninguna prueba de controlador de B o C cambia, porque usan `usuario(...)` con permisos explícitos. Solo cambian los pasos de Postman de §10.
