# Tasks: Permisos propios del ADMIN (`CATALOG_ADMIN`)

| Campo | Valor |
|-------|-------|
| Slug | `backend-admin-permissions` |
| Plan | [`plan/backend-admin-permissions.md`](../plan/backend-admin-permissions.md) |
| Responsable | A — Jhostin (toca pruebas y Postman de B y C) |
| Rama | `feature/rest-backend-admin-permissions` (desde `develop`) |
| Estado | Implementado |
| Bloqueos externos | Ninguno (`accounts-categories`, `user-profile`, `rest-docs` y las carpetas de Postman de B y C ya están en `develop`) |

El contrato de la API no gana endpoints, DTOs ni códigos. **Cambios observables:** (1) el ADMIN sin rol `USER` recibe 403 en cuentas, movimientos, recurrentes, presupuestos, deudas, ahorro y reportes; (2) siete métodos de `categories` y `account-types` aceptan `CATALOG_ADMIN`; (3) quien solo tiene `CATALOG_ADMIN` recibe 403 al crear, editar o borrar categorías propias.

## Progreso

- [x] T01 — Rama y línea base (`clean verify` y Newman antes de cambiar nada)
- [x] T02 — Servicio de categorías: parámetro `financeWriter` y su cableado
- [x] T03 — `CategoryRestController` acepta `CATALOG_ADMIN` (C1–C5)
- [x] T04 — `AccountTypeRestController` acepta `CATALOG_ADMIN` (C6–C7) [P]
- [x] T05 — `data.sql`: el ADMIN pierde `FINANCE_*` y `SAVINGS_MANAGE` y gana `CATALOG_ADMIN`
- [x] T06 — Script SQL para bases `prod` y su prueba [P]
- [x] T07 — Prueba de integración `AdminPermissionsIntegrationTest`
- [x] T08 — Postman: `Login admin`, carpeta `1 - Cuentas y categorías` y `E37`
- [x] T09 — Postman: pasos de B y C que usaban al ADMIN como «otro usuario»
- [x] T10 — Documentación: quitar las marcas «objetivo» y actualizar índices
- [x] T11 — Verificación final

Orden: T01 primero. T02 antes de T03. T04 depende solo de T01 y es independiente de T02 y T03 `[P]`. T05 va después de T03 y T04, para que el ADMIN ya pueda usar las categorías con `CATALOG_ADMIN` cuando pierda `FINANCE_*`. T06 solo necesita T01 `[P]`. T07 necesita T03, T04 y T05. T08 y T09 necesitan T05 (y T09, T08). T10 y T11 cierran.

**Trampa para toda prueba de 403:** Spring valida el `@RequestBody` antes de evaluar `@PreAuthorize`. Un `POST` o `PUT` con cuerpo inválido responde 400, no 403. Las pruebas de 403 de escritura (JUnit y Postman) mandan cuerpos **válidos**.

---

## T01 — Rama y línea base (`clean verify` y Newman antes de cambiar nada)

**Cubre:** §8 y §10 del plan (línea base); CA-13
**Depende de:** —

**Archivos**

- `[nuevo]` `.claude/tasks/backend-admin-permissions-report.md` (análisis de reutilización y línea base)

**Cambios**

- Crear la rama `feature/rest-backend-admin-permissions` desde `develop` (`git switch -c ...`). Los documentos sin commitear (spec, plan, tareas, `AGENTS.md`, `memory/` y `docs/modelo_datos.md`) viajan con ella.
- Con `develop` sin tocar, ejecutar `./mvnw clean verify` y anotar el número de pruebas y que pasan todas (conteo con los XML de Surefire).
- Con `./mvnw spring-boot:run` (perfil `dev`, base recién iniciada), ejecutar `npx newman@6 run src/test/postman/finanzas-personales.postman_collection.json` y anotar requests, aserciones y fallos. Detener la aplicación.
- Hacer la revisión previa del plan §8: `grep -rn "ADMIN" src/test/java` y confirmar que ninguna prueba de integración con servicios reales llama a finanzas con el ADMIN semilla esperando 200 o 404. Anotar el resultado en el informe; si aparece alguna, agregarla como tarea antes de seguir.
- Escribir en el informe el análisis de reutilización (qué se reutiliza: `ProfileRestControllerTest` como patrón de integración, `OwnershipLookup` sin cambios, `tokenMateo` ya existente en la colección) y la línea base.

**Validación**

- El informe tiene la línea base de `clean verify` y de Newman (cifras y 0 fallos). Si la línea base ya falla, detenerse y reportarlo antes de seguir.

**Commit:** `docs(admin-permissions): add spec, plan, tasks and baseline (backend-admin-permissions T01)`

---

## T02 — Servicio de categorías: parámetro `financeWriter` y su cableado

**Cubre:** §6 del plan; RN-03, RN-05; CA-04, CA-06, CA-07, CA-08; decisión C-03
**Depende de:** T01

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/ICategoryService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/CategoryServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/controller/rest/CategoryRestController.java` (solo el cableado; los `@PreAuthorize` no cambian todavía)
- `[modificar]` `src/test/java/com/icesi/mocks/CategoryServiceImplTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/CategoryRestControllerTest.java` (solo los `eq(...)` de las llamadas al servicio)

**Cambios**

- `ICategoryService`: agregar `boolean financeWriter` justo después de `admin` en `create`, `update` y `delete` (firmas del plan §6).
- `CategoryServiceImpl.create`: después de la regla existente `global && !admin` (403), agregar `!global && !financeWriter` → `AccessDeniedException("Solo quien gestiona finanzas puede crear categorías propias.")`, **antes** de consultar nombres o guardar.
- `CategoryServiceImpl.findModifiable`: orden visibilidad (404) → `global && !admin` (403, existente) → `propia && !financeWriter` → `AccessDeniedException("Solo quien gestiona finanzas puede modificar categorías propias.")` → en uso (409). `update` y `delete` pasan `financeWriter` a `findModifiable`.
- `CategoryRestController`: reemplazar `isAdmin(user)` por un helper `hasAuthority(user, name)`; calcular `admin = hasAuthority(user, "ROLE_ADMIN")` y `financeWriter = hasAuthority(user, "FINANCE_WRITE")` y pasarlos al servicio en `create`, `update` y `delete`. No tocar `@PreAuthorize` ni Swagger (T03).
- `CategoryServiceImplTest`: actualizar las llamadas existentes (`financeWriter = true` en los casos de USER y de ADMIN que crea propias) y agregar los diez casos de la tabla de §8 del plan (`create` propia sin `financeWriter`; `create` global con y sin `financeWriter`; `update` global; `update` propia visible y ajena; `delete` global en uso; `delete` propia sin y con `financeWriter`), cada uno con `@DisplayName` que cita su CA o RN.
- `CategoryRestControllerTest`: solo ajustar los `eq(...)` de `service.create`, `update` y `delete` con el parámetro nuevo (USER: `financeWriter = true`; ADMIN con `FINANCE_WRITE`: `true`).

**Validación**

- `./mvnw clean test` en verde (sin ninguna prueba deshabilitada ni borrada).
- `CategoryServiceImplTest` incluye `create` propia con `admin=true, financeWriter=false` → `AccessDeniedException` y sin `save`; y `update` de una propia ajena con `admin=true, financeWriter=false` → `EntityNotFoundException` (404 gana al 403).
- `grep -rn "isAdmin(" src/main/java` no devuelve nada.

**Commit:** `feat(admin-permissions): require finance write for own categories (backend-admin-permissions T02)`

---

## T03 — `CategoryRestController` acepta `CATALOG_ADMIN` (C1–C5)

**Cubre:** C1–C5; HU-02; CA-05, CA-06, CA-07, CA-08; RN-02
**Depende de:** T02

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/CategoryRestController.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/CategoryRestControllerTest.java`

**Cambios**

- `@PreAuthorize` de C1 y C2: `hasAnyAuthority('FINANCE_READ','CATALOG_ADMIN')`. De C3, C4 y C5: `hasAnyAuthority('FINANCE_WRITE','CATALOG_ADMIN')`.
- Textos de Swagger del 403 según plan §7 (C1 y C2: «Sin FINANCE_READ ni CATALOG_ADMIN»; C3: sin `FINANCE_WRITE` ni `CATALOG_ADMIN`, un USER intenta crear una global, o quien solo gestiona el catálogo intenta crear una propia; C4 y C5 análogo). **No** cambiar los códigos de los `@ApiResponse`. Actualizar también el `@Summary` de C3 («Crear una categoría propia o, si es ADMIN, global»).
- `CategoryRestControllerTest`: agregar los casos de la tabla de §8 del plan para `usuario("ADMIN","CATALOG_ADMIN")`: GET lista y por id (200); POST `global:true` (201, el servicio recibe `admin=true, financeWriter=false, global=true`); POST `global:false` con el mock lanzando `AccessDeniedException` (403, recibe `admin=true, financeWriter=false, global=false`); PUT y DELETE de una global (200 y 204); PUT y DELETE de una propia de otro usuario con el mock lanzando `EntityNotFoundException` (404). Además: `usuario("USER","FINANCE_WRITE")` POST `global:true` → 403; `usuario("ADMIN","FINANCE_READ","FINANCE_WRITE","CATALOG_ADMIN")` POST sin `global` → 201 con `financeWriter=true`; un usuario sin `FINANCE_*` ni `CATALOG_ADMIN` en GET y en POST (cuerpo válido) → 403. Todos los POST de 403 con cuerpo válido.

**Validación**

- `./mvnw clean test` en verde.
- `OpenApiDocsIntegrationTest` pasa sin cambios (los conteos de operaciones y códigos no varían).
- `CategoryRestControllerTest` incluye los casos de CA-05 a CA-08 nombrados en el plan; el caso existente CA-66 sigue en verde.

**Commit:** `feat(admin-permissions): let CATALOG_ADMIN manage global categories (backend-admin-permissions T03)`

---

## T04 — `AccountTypeRestController` acepta `CATALOG_ADMIN` (C6–C7) [P]

**Cubre:** C6, C7; HU-03; CA-09, CA-10; RN-02
**Depende de:** T01

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/AccountTypeRestController.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/AccountTypeRestControllerTest.java`

**Cambios**

- `@PreAuthorize` de `findAll` y `findById`: `hasAnyAuthority('FINANCE_READ','CATALOG_ADMIN')`. La escritura queda en `hasRole('ADMIN')`.
- Textos: `@Tag` («lectura con FINANCE_READ o CATALOG_ADMIN y escritura solo ADMIN») y la descripción del 403 de las dos lecturas. Sin cambiar códigos.
- `AccountTypeRestControllerTest`: agregar los cuatro casos de §8 del plan: `usuario("ADMIN","CATALOG_ADMIN")` GET lista y por id → 200; `usuario("USER","FINANCE_READ")` GET lista y por id → 200 (CA-10); `usuario("USER","CATALOG_ADMIN")` (sin rol ADMIN) POST con cuerpo válido → 403; `usuario("ADMIN","CATALOG_ADMIN")` POST, PUT y DELETE → 201, 200 y 204.

**Validación**

- `./mvnw clean test` en verde.
- `OpenApiDocsIntegrationTest` pasa sin cambios.

**Commit:** `feat(admin-permissions): let CATALOG_ADMIN read account types (backend-admin-permissions T04)`

---

## T05 — `data.sql`: el ADMIN pierde `FINANCE_*` y `SAVINGS_MANAGE` y gana `CATALOG_ADMIN`

**Cubre:** RN-01; CA-01; HU-01; plan §7 (`data.sql`) y §8 («Pruebas existentes que se ajustan»)
**Depende de:** T03, T04

**Archivos**

- `[modificar]` `src/main/resources/data.sql`
- `[modificar]` `src/test/java/com/icesi/security/SecurityUserTest.java`
- `[modificar]` `src/test/java/com/icesi/mocks/CustomUserDetailsServiceTest.java`

**Cambios**

- `data.sql`: insertar `CATALOG_ADMIN` («Permiso para administrar categorías globales y consultar los tipos de cuenta») **después** de `PERMISSIONS_WRITE` (queda con id 9; no mover los ids 3–5, de los que dependen `(2, 3)`, `(2, 4)` y `(2, 5)` del rol `USER`). Borrar los `INSERT` de `role_permissions` `(1, 3)`, `(1, 4)` y `(1, 5)`. Ampliar el `INSERT ... SELECT` final del rol `ADMIN` con `'CATALOG_ADMIN'`.
- `SecurityUserTest` y `CustomUserDetailsServiceTest`: el rol `ADMIN` de sus fixtures pasa a `USER_READ`, `USER_WRITE` y `CATALOG_ADMIN`, igual que la semilla; ajustar las aserciones de autoridades. Mantener la prueba de «un permiso en dos roles aparece una sola vez» con su permiso repetido.
- Ejecutar la revisión del plan §8: ninguna otra prueba depende de que el ADMIN tenga `FINANCE_*`. Si alguna falla, corregirla aquí y anotarlo en el informe.

**Validación**

- `./mvnw clean test` en verde, incluidos `ProfileRestControllerTest` (ADMIN semilla con `/rest/me`), `RestCorsIntegrationTest` (ADMIN con `/rest/currencies`) y todas las pruebas de MVC (`UserControllerTest`, `PermissionServiceTest`, `RoleServiceTest`).
- Con `./mvnw spring-boot:run` (perfil `dev`), el login de `admin.sistema@icesi.edu.co` devuelve un token cuyo claim `authorities` incluye `CATALOG_ADMIN` y no incluye `FINANCE_READ`, `FINANCE_WRITE` ni `SAVINGS_MANAGE` (decodificar el payload a mano); con ese token, `GET /rest/accounts` responde 403 y `GET /rest/categories` responde 200.

**Commit:** `feat(admin-permissions): move ADMIN to CATALOG_ADMIN in the seed data (backend-admin-permissions T05)`

---

## T06 — Script SQL para bases `prod` y su prueba [P]

**Cubre:** HU-05; CA-14, CA-15; decisión C-02; plan §7 («Script para `prod`») y §8 (`AdminMigrationScriptTest`)
**Depende de:** T01

**Archivos**

- `[nuevo]` `docs/migracion_permisos_admin.sql`
- `[nuevo]` `src/test/java/com/icesi/repository/AdminMigrationScriptTest.java`

**Cambios**

- `docs/migracion_permisos_admin.sql`: las tres sentencias del plan §7 (insertar `CATALOG_ADMIN` si no existe; asignarlo al rol `ADMIN` si falta; quitar `FINANCE_READ`, `FINANCE_WRITE` y `SAVINGS_MANAGE` al rol `ADMIN`), sin ids a mano y con encabezado en español: cuándo correrlo (una vez por base existente, perfil `prod`), que no toca el rol `USER`, que es idempotente y que el efecto es inmediato (el filtro JWT recarga los permisos de la base en cada petición).
- `AdminMigrationScriptTest` (`@SpringBootTest @Transactional`): ejecutar el script con `ScriptUtils.executeSqlScript` usando la conexión de `DataSourceUtils.getConnection(dataSource)` (participa en la transacción de la prueba y se revierte) sobre `new FileSystemResource("docs/migracion_permisos_admin.sql")`. Casos: (1) se simula el estado anterior con `JdbcTemplate` (borrar `CATALOG_ADMIN` y sus filas de `role_permissions`; volver a asignar `FINANCE_*` y `SAVINGS_MANAGE` al `ADMIN`) y tras el script `ADMIN` tiene `CATALOG_ADMIN` y ninguno de los tres, y `USER` conserva sus tres (CA-14); (2) ejecutar el script dos veces seguidas no falla y el conteo de filas de `permissions` y `role_permissions` no cambia en la segunda corrida (CA-15).

**Validación**

- `./mvnw clean test` en verde; `AdminMigrationScriptTest` pasa con sus dos casos.
- El script no usa sintaxis propia de H2: revisarlo contra PostgreSQL (`INSERT ... SELECT ... WHERE NOT EXISTS` y `DELETE ... WHERE ... IN (SELECT ...)` son estándar).

**Commit:** `feat(admin-permissions): add the SQL migration script for prod databases (backend-admin-permissions T06)`

---

## T07 — Prueba de integración `AdminPermissionsIntegrationTest`

**Cubre:** CA-01 a CA-10, CA-12, CA-16; RN-01, RN-02, RN-06; plan §8
**Depende de:** T03, T04, T05

**Archivos**

- `[nuevo]` `src/test/java/com/icesi/security/AdminPermissionsIntegrationTest.java`
- `[modificar]` `src/test/java/com/icesi/controller/rest/ProfileRestControllerTest.java` (solo si se extraen helpers; ver Cambios)

**Cambios**

- `@SpringBootTest @AutoConfigureMockMvc @Transactional` con los servicios reales, sin `@MockitoBean` propios (mismo contexto que `ProfileRestControllerTest`). Helpers `seeded(email)`, `token(account)` y `newUser()`: copiarlos del patrón de `ProfileRestControllerTest`; extraerlos a `src/test/java/com/icesi/security/` solo si los usan más de dos clases.
- Autoridades de las cuentas semilla (CA-01, RN-01): el ADMIN tiene `ROLE_ADMIN`, `USER_READ`, `USER_WRITE`, `ROLES_READ`, `ROLES_WRITE`, `PERMISSIONS_WRITE` y `CATALOG_ADMIN`, y no tiene `FINANCE_READ`, `FINANCE_WRITE` ni `SAVINGS_MANAGE`; Laura conserva las tres y no tiene `CATALOG_ADMIN`.
- Login (CA-12): `POST /rest/public/auth/login` del ADMIN responde 200 y el claim `authorities` del token trae `CATALOG_ADMIN` y no trae `FINANCE_*`.
- CA-02, prueba parametrizada: GET como ADMIN semilla a las 20 rutas de la tabla del plan §8 (`/rest/accounts`, `/rest/accounts/balance`, `/rest/accounts/1`, `/rest/accounts/1/balance`, `/rest/transactions`, `/rest/recurring-transactions`, `/rest/budgets`, `/rest/budgets/execution`, `/rest/budgets/suggestions`, `/rest/debts`, `/rest/debts/summary`, `/rest/debts/1/payments`, `/rest/savings-plans`, `/rest/savings-plans/invitations`, `/rest/savings-plans/1/participants`, `/rest/savings-plans/1/contributions` y los cuatro `/rest/reports/...`, con sus query params obligatorios si los tienen) → 403 en cada una.
- CA-03: escrituras como ADMIN semilla **con cuerpo válido** (constantes de cuerpo de las pruebas de cada controlador): `POST /rest/accounts`, `/rest/transactions`, `/rest/recurring-transactions`, `/rest/budgets`, `/rest/debts`, `/rest/savings-plans`; y `DELETE /rest/accounts/1`, `PATCH /rest/savings-plans/1/close`, `POST /rest/recurring-transactions/1/confirm` → 403 en cada una.
- Recorrido estructural (CA-02, CA-03, RN-02): con `RequestMappingHandlerMapping`, para todo método de `com.icesi.controller.rest`, leer `@PreAuthorize` y verificar (a) que los métodos que nombran `FINANCE_*` o `SAVINGS_MANAGE` y no `CATALOG_ADMIN` son más de 60 y ninguno comparte permisos con las autoridades del ADMIN semilla; (b) que los métodos que nombran `CATALOG_ADMIN` son exactamente los siete C1–C7.
- CA-04: asignar el rol `USER` al ADMIN semilla con `accountService.assignRole(...)` y comprobar que `GET /rest/accounts` responde 200.
- CA-05 a CA-09: ADMIN semilla `GET /rest/categories` (200, todas con `global: true`) y `GET /rest/account-types` (200); `POST` con `global:true` (201), `PUT` y `DELETE` de esa categoría (200 y 204); `POST` con `global:false` y sin el campo (403 en ambos); `PUT` y `DELETE` de `Gimnasio y Deporte` de Laura (404); `DELETE` de `Alimentación`, con movimientos en la semilla (409); Laura `POST` con `global:true` (403); Laura `GET /rest/account-types` (200, CA-10).
- CA-16, RN-06: quitar `CATALOG_ADMIN` al rol `ADMIN` con `IRoleRepository` (dentro de la transacción de la prueba) y comprobar que el mismo token del ADMIN semilla recibe 403 en `GET /rest/categories` sin generar otro.

**Validación**

- `./mvnw clean test` en verde y la clase suma todos los casos de la tabla de §8 del plan.
- La prueba de (a) falla si se le agrega `CATALOG_ADMIN` a un método de finanzas (comprobarlo una vez a mano y revertir).

**Commit:** `test(admin-permissions): cover the ADMIN permissions end to end (backend-admin-permissions T07)`

---

## T08 — Postman: `Login admin`, carpeta `1 - Cuentas y categorías` y `E37`

**Cubre:** §10 del plan (`0 - Login` y carpeta 1); CA-01, CA-02, CA-03, CA-05, CA-06, CA-09, CA-12
**Depende de:** T05

**Archivos**

- `[modificar]` `src/test/postman/finanzas-personales.postman_collection.json`

**Cambios**

- Editar el JSON con un script de un solo uso (Python o Node, no versionado), preservando el resto de objetos. Nadie edita el JSON a mano.
- `0 - Login`, `Login admin`: agregar un `pm.test` que decodifica el payload del token (`JSON.parse(atob(...))`, normalizando base64url) y comprueba que `authorities` incluye `CATALOG_ADMIN` y no incluye `FINANCE_READ`, `FINANCE_WRITE` ni `SAVINGS_MANAGE`. No se crea otro login: `tokenMateo` ya existe.
- Carpeta `1 - Cuentas y categorías`, `Casos de error`: **`E37`** pasa a «E37 - Saldo consolidado de un ADMIN sin finanzas (403)» con `pm.test` de 403 en lugar de los tres tests actuales (suma, lista, no incluye cuentas del usuario semilla).
- Mismo folder, `Casos de error`, nuevos (continuar la numeración en E38): `E38` POST `/rest/categories` con ADMIN y `global:false` (cuerpo válido) → 403; `E39` igual sin `global` → 403; `E40`–`E46` GET como ADMIN a `/rest/accounts`, `/rest/transactions`, `/rest/recurring-transactions`, `/rest/budgets`, `/rest/debts`, `/rest/savings-plans` y `/rest/reports/monthly-summary` → 403; `E47` POST `/rest/accounts` y `E48` POST `/rest/savings-plans`, ambos con ADMIN y cuerpo válido (usar `{{seedAccountTypeId}}`) → 403. Cada uno con `Authorization: Bearer {{tokenAdmin}}` y `pm.test` del código y de que el cuerpo es `ProblemDetail` (`status` 403).
- `Casos felices`, nuevos (continuar tras `22`): `23 - Listar tipos de cuenta (ADMIN con CATALOG_ADMIN)` y `24 - Consultar tipo de cuenta (ADMIN)` (200); `25 - Listar categorías (ADMIN solo ve las globales)` (200 y ninguna categoría con `global: false`).
- Los requests existentes de categorías y tipos de cuenta con `tokenAdmin` (16, 18, 19, 22, E08, E09, E20a/c/h, E25, E31, E32) no se modifican.

**Validación**

- El JSON sigue siendo válido (`python -c "import json; json.load(open(...))"`).
- Con la aplicación en `dev` recién iniciada, la carpeta `1 - Cuentas y categorías` (con `0 - Login`) pasa en Newman con 0 fallos.

**Commit:** `test(admin-permissions): add ADMIN permission requests to the Postman collection (backend-admin-permissions T08)`

---

## T09 — Postman: pasos de B y C que usaban al ADMIN como «otro usuario»

**Cubre:** §10 del plan (tabla de pasos de B y C); CA-02, CA-07
**Depende de:** T08

**Archivos**

- `[modificar]` `src/test/postman/finanzas-personales.postman_collection.json`

**Cambios**

- Con el mismo script de un solo uso de T08, cambiar `Authorization` de `{{tokenAdmin}}` a `{{tokenMateo}}` en estos seis requests y conservar sus `pm.test`:
  - `3 - Presupuestos`: `14 - Consultar presupuesto ajeno`, `15 - Ejecución de presupuesto ajeno`, `16 - Actualizar presupuesto ajeno` (404).
  - `5 - Planes de ahorro`: `Plan ajeno aun ADMIN` → renombrar «Plan ajeno» (404).
  - `6 - Reportes`: `16 - Distribución de octubre con otro usuario (admin)` y `17 - Comparación de 2026 con otro usuario (admin)` → quitar «(admin)» del nombre (200 con ceros).
- Si Newman muestra que Mateo sí participa en `planErrorId` o que tiene movimientos de octubre, no cambiar la expectativa: ajustar el paso de preparación de la carpeta correspondiente para que Mateo no quede incluido, y anotarlo en el informe.

**Validación**

- La colección completa pasa en Newman sobre una base `dev` recién iniciada, con 0 fallos y con el mismo número de requests que la línea base más los agregados en T08 (3 felices + 11 de error nuevos, E38 a E48; sin requests eliminados).
- Ningún request de las carpetas 2 a 6 usa `tokenAdmin` salvo los de T08 que esperan 403: `grep` del JSON lo confirma.

**Commit:** `test(admin-permissions): use another user for foreign-resource Postman checks (backend-admin-permissions T09)`

---

## T10 — Documentación: quitar las marcas «objetivo» y actualizar índices

**Cubre:** plan §11 (cambios a memoria); `AGENTS.md`
**Depende de:** T09

**Archivos**

- `[modificar]` `.claude/memory/conventions.md`
- `[modificar]` `.claude/memory/prd.md`
- `[modificar]` `.claude/memory/architecture.md`
- `[modificar]` `AGENTS.md`

**Cambios**

- `conventions.md`: quitar «, objetivo hasta que se implemente» de la sección Autorización y «(objetivo de `backend-admin-permissions`)» de la frase sobre `FINANCE_*`. Actualizar la tabla de Postman (variables: `tokenMateo`) si menciona los tokens disponibles.
- `prd.md`: quitar la nota «(Objetivo, ...; hoy el `ADMIN` los tiene todos.)» y dejar la descripción como estado actual.
- `architecture.md`: quitar «(objetivo de `backend-admin-permissions`; ...)» de la sección Autorización; el script de `prod` se queda mencionado.
- `AGENTS.md`: actualizar la fila de `backend-admin-permissions` (tareas enlazadas, T01–T09 verificados, cifras reales de pruebas y de Newman) y enlazar `tasks/backend-admin-permissions.md` y el informe.

**Validación**

- `grep -rn "objetivo" .claude/memory` no devuelve referencias a `backend-admin-permissions`.
- Los enlaces de `AGENTS.md` abren archivos existentes.

**Commit:** `docs(admin-permissions): record the ADMIN permissions as implemented (backend-admin-permissions T10)`

---

## T11 — Verificación final

**Cubre:** todo el feature
**Depende de:** T01–T10

**Validación**

- [x] `./mvnw clean verify` en verde, con la cobertura requerida; el número de pruebas es mayor que la línea base de T01 y ninguna se deshabilitó ni se borró.
- [x] Colección completa de Postman en el Collection Runner (o Newman) sobre una base `dev` recién iniciada, sin fallos.
- [x] `docs/migracion_permisos_admin.sql` ejecutado sobre una base H2 con el estado anterior: deja al ADMIN con `CATALOG_ADMIN` y sin `FINANCE_*`; una segunda ejecución no falla. Lo verifica `AdminMigrationScriptTest`, que corre el archivo real; no se probó contra PostgreSQL (ver el informe).
- [x] Swagger: `/finanzas-personales/swagger-ui.html` sigue documentando los mismos endpoints; las descripciones de 403 de `categories` y `account-types` mencionan `CATALOG_ADMIN`.
- [x] El login y las pantallas del MVC (`/mvc/admin/users`, roles y permisos) siguen funcionando; el permiso `CATALOG_ADMIN` aparece en la lista de permisos y en el formulario de roles.
- [x] Toda HU, CA y RN de la spec está cubierta (tabla de trazabilidad del plan §1 y casos de §8).
- [x] Informe `.claude/tasks/backend-admin-permissions-report.md` completo: línea base, cifras finales, comandos ejecutados y las desviaciones.
- [x] Estados actualizados: spec, plan y tasks → `Implementado`; `AGENTS.md` al día.

**Commit:** `chore(admin-permissions): verify feature and mark it implemented (backend-admin-permissions T11)`
