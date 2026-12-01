# Propuesta para el SDD del backend: permisos propios del ADMIN

> Slug: `backend-admin-permissions`. Escrita desde el frontend; el contrato final lo decide el backend. Estado: **Implementado** (clarificada en la ronda 1, 2026-12-01). Responsable: A — Jhostin.

## 1. Contexto y problema

El rol `ADMIN` de `data.sql` tiene hoy los permisos `FINANCE_READ`, `FINANCE_WRITE` y `SAVINGS_MANAGE`, los mismos del rol `USER`. Consecuencias:

- El ADMIN semilla (`admin.sistema@icesi.edu.co`) puede llamar a cuentas, movimientos, recurrentes, presupuestos, deudas, planes de ahorro y reportes, aunque no es un usuario de finanzas: no tiene preferencias (`GET /rest/me` devuelve programa y moneda `null`), ni cuentas ni datos propios.
- El frontend decide el menú y las rutas por los permisos del token, así que le muestra Cuentas, Categorías, Movimientos, Recurrentes, Presupuestos, Deudas, Planes de ahorro y Reportes, pantallas que no le corresponden.

El ADMIN solo necesita, de esa familia de permisos, administrar **categorías globales** y **leer los tipos de cuenta** (para el CRUD de catálogos). Hoy ambas cosas se apoyan en `FINANCE_*`:

| Endpoint | Autorización actual |
|----------|---------------------|
| `GET /rest/categories`, `GET /rest/categories/{id}` | `hasAuthority('FINANCE_READ')` |
| `POST`, `PUT`, `DELETE /rest/categories[/{id}]` | `hasAuthority('FINANCE_WRITE')` (+ rol ADMIN en el servicio si la categoría es global) |
| `GET /rest/account-types`, `GET /rest/account-types/{id}` | `hasAuthority('FINANCE_READ')` |

## 2. Propuesta

1. **Permiso nuevo `CATALOG_ADMIN`** («Permiso para administrar categorías globales y consultar los tipos de cuenta»), asignado al rol `ADMIN`.
2. **Quitar al rol `ADMIN`** los permisos `FINANCE_READ`, `FINANCE_WRITE` y `SAVINGS_MANAGE` (filas `role_permissions` (1, 3), (1, 4) y (1, 5) de `data.sql`). Conserva `USER_READ`, `USER_WRITE`, `ROLES_*` y `PERMISSIONS_WRITE`.
3. **Ampliar la autorización** de los endpoints de la tabla anterior: lectura con `hasAnyAuthority('FINANCE_READ','CATALOG_ADMIN')` y escritura de categorías con `hasAnyAuthority('FINANCE_WRITE','CATALOG_ADMIN')`. La regla «una global exige rol ADMIN» sigue en el servicio, sin cambios.
4. **Quien solo tiene `CATALOG_ADMIN`** (el ADMIN sin rol `USER`) solo puede crear, editar y borrar categorías **globales**: una categoría propia responde `403`. Los catálogos de monedas y programas siguen con `hasRole('ADMIN')`; no cambian.
5. Sin cambios en el modelo de datos ni en los endpoints de monedas, programas, usuarios o roles.

El ADMIN que **además** conserva el rol `USER` (el autorregistrado que fue promovido, caso que `user-profile` ya contempla) sigue teniendo finanzas y ahorro por herencia del rol `USER`.

## 3. Historias de usuario y criterios de aceptación

### HU-01: El ADMIN no accede a finanzas personales
Como ADMIN sin rol `USER` quiero no ver ni poder usar las funciones de finanzas personales, que no me corresponden.

- **CA-01** — Dado un token de ADMIN sin rol `USER`, cuando se decodifica, entonces `authorities` no contiene `FINANCE_READ`, `FINANCE_WRITE` ni `SAVINGS_MANAGE` y sí `CATALOG_ADMIN`.
- **CA-02** — Dado ese ADMIN, cuando llama a cualquier `GET` de `/rest/accounts/**` (incluidos `/rest/accounts/balance` y `/rest/accounts/{id}/balance`), `/rest/transactions`, `/rest/recurring-transactions`, `/rest/budgets/**` (incluidos `execution` y `suggestions`), `/rest/debts/**` (incluidos `/payments`), `/rest/savings-plans/**` (incluidos `participants` y `contributions`) o `/rest/reports/**`, entonces recibe `403`.
- **CA-03** — Dado ese ADMIN, cuando llama a los `POST`, `PUT`, `PATCH` o `DELETE` de esos recursos (incluidos `confirm` de recurrentes y `suggestions/confirm`), entonces recibe `403`.
- **CA-04** — Dado un ADMIN que además tiene el rol `USER`, cuando llama a esos mismos endpoints, entonces funcionan igual que para un USER.

### HU-02: El ADMIN administra categorías globales
Como ADMIN quiero listar, crear, editar y eliminar categorías globales para mantenerlas al día.

- **CA-05** — Dado un ADMIN con `CATALOG_ADMIN`, cuando llama a `GET /rest/categories`, entonces recibe `200` con las categorías visibles para él (las globales; no tiene categorías propias).
- **CA-06** — Dado ese ADMIN, cuando crea una categoría con `global: true`, entonces recibe `201`; con `global: false` o ausente, recibe `403`.
- **CA-07** — Dado ese ADMIN, cuando edita o elimina una categoría global, entonces funciona como hoy (incluido el `409` si está en uso); una categoría propia de otro usuario sigue respondiendo `404`.
- **CA-08** — Dado un USER sin `CATALOG_ADMIN`, cuando crea una categoría con `global: true`, entonces recibe `403` como hoy.

### HU-03: El ADMIN consulta los tipos de cuenta
Como ADMIN quiero listar los tipos de cuenta para administrarlos (la escritura ya es solo ADMIN).

- **CA-09** — Dado un ADMIN con `CATALOG_ADMIN`, cuando llama a `GET /rest/account-types` o `GET /rest/account-types/{id}`, entonces recibe `200`.
- **CA-10** — Dado un USER con `FINANCE_READ`, cuando llama a esos `GET`, entonces sigue recibiendo `200`.

### HU-04: Sin regresiones
- **CA-11** — Dado el MVC (`/mvc/admin/**`, login, registro), cuando se usa, entonces se comporta igual que antes.
- **CA-12** — Dado `POST /rest/public/auth/login`, cuando un ADMIN inicia sesión, entonces recibe `200` y su token trae los permisos nuevos.
- **CA-13** — Dado `./mvnw clean test`, cuando se ejecuta, entonces pasa con las pruebas actualizadas y las nuevas.

### HU-05: Bases ya existentes
Como responsable del despliegue quiero un script para aplicar el cambio de permisos en una base donde `data.sql` no corre (`prod`: `spring.sql.init.mode=never`).

- **CA-14** — Dado el script SQL de `docs/` sobre una base con el estado anterior, cuando se ejecuta, entonces existe el permiso `CATALOG_ADMIN`, el rol `ADMIN` lo tiene y ya no tiene `FINANCE_READ`, `FINANCE_WRITE` ni `SAVINGS_MANAGE`; y el rol `USER` queda intacto.
- **CA-15** — Dado el mismo script, cuando se ejecuta una segunda vez, entonces no falla ni duplica filas (es idempotente).
- **CA-16** — Dado el MVC de roles y permisos, cuando un ADMIN con `ROLES_WRITE` o `PERMISSIONS_WRITE` edita `CATALOG_ADMIN`, lo quita del rol `ADMIN` o le devuelve `FINANCE_*`, entonces el MVC lo permite como hoy y el siguiente request ya lo refleja (no se agrega protección). Borrar el permiso sigue rechazado con 409 mientras esté asignado a un rol (regla existente de `PermissionServiceImpl.delete`).

## 4. Reglas

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | El rol `ADMIN` no tiene `FINANCE_READ`, `FINANCE_WRITE` ni `SAVINGS_MANAGE`; el rol `USER` los conserva. | Esta propuesta |
| RN-02 | `CATALOG_ADMIN` solo habilita: leer categorías y tipos de cuenta, y escribir categorías globales. No abre ningún otro recurso de finanzas. | Esta propuesta |
| RN-03 | Una categoría propia solo la crea, edita o borra quien tiene `FINANCE_WRITE`. | `accounts-categories` RN-17 |
| RN-04 | Los permisos del token salen de la unión de los permisos de todos los roles de la cuenta. | Modelo M1 |
| RN-05 | La distinción entre categoría global y propia en `create`, `update` y `delete` se hace comparando la **autoridad** `FINANCE_WRITE` (no el rol): quien solo tiene `CATALOG_ADMIN` recibe `403` ante una categoría propia al crear. | C-03 |
| RN-06 | Los permisos de `CATALOG_ADMIN`, `ADMIN` y `USER` siguen siendo datos editables desde el MVC; la spec no los protege. | C-04 |

## 5. Cambios previstos (a confirmar por el backend)

- Script SQL idempotente en `docs/` (p. ej. `docs/migracion_permisos_admin.sql`) para bases `prod` (C-02); no se agrega código de arranque.
- `data.sql`: insertar el permiso `CATALOG_ADMIN`, borrar las asignaciones (1, 3), (1, 4), (1, 5) y asignarlo al rol `ADMIN` (con el patrón `SELECT … WHERE r.name = 'ADMIN'` que ya usa el archivo para los permisos de roles).
- `CategoryRestController` y `AccountTypeRestController`: cambiar los `@PreAuthorize` indicados; el servicio de categorías rechaza con `403` una categoría propia a quien no tiene `FINANCE_WRITE`.
- Pruebas: actualizar las que usan al ADMIN contra finanzas, ahorro o reportes (esperar `403` o usar un usuario con rol `USER`); `ProfileRestControllerTest`, `SecurityUserTest` y `CustomUserDetailsServiceTest` (permisos del ADMIN); agregar las de HU-01 a HU-03.
- Postman: los pasos de `tokenAdmin` contra cuentas, movimientos, ahorro o reportes pasan a `tokenUser`, o a esperar `403`.
- Documentación: `docs/modelo_datos.md` (permisos y roles), `memory/conventions.md` (tabla de autorización), textos de Swagger de los endpoints afectados.
- Pantallas del MVC que listen permisos por rol: revisar que sigan funcionando.

## 6. Fuera de alcance

- Cambiar los permisos del rol `USER`.
- Nuevos permisos para monedas y programas (ya usan `hasRole('ADMIN')`).
- Cambios al modelo de datos y a la gestión de usuarios y roles del MVC.

## 7. Preguntas abiertas

Ninguna. Resueltas en la sección 9 (C-01 a C-04).

## 8. Ajustes necesarios en el frontend una vez aplicado (feature aparte)

- `utils/homeRoute.js`: la ruta de inicio del ADMIN sin `FINANCE_READ` pasa a `/admin/currencies` (hoy sería `/profile`).
- `ProfilePage`: el aviso «Tu cuenta aún no tiene permisos asignados.» solo para sesiones sin permisos y sin rol ADMIN.
- `layouts/navItems.js`: «Categorías» visible con `FINANCE_READ` o `CATALOG_ADMIN`; la pantalla de categorías (Persona B) debe mostrar solo la gestión de globales cuando no hay `FINANCE_WRITE`.
- `memory/prd.md` y `architecture.md`: el ADMIN deja de tener «todo lo anterior».

## 9. Clarificaciones

### Ronda 1 — 2026-12-01

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | Nombre del permiso nuevo, dado que `conventions.md` dice «No se crean permisos nuevos». | A) `CATALOG_ADMIN` · B) `CATEGORIES_GLOBAL_MANAGE` · C) sin permiso, `hasRole('ADMIN')` | A) `CATALOG_ADMIN`: el frontend decide menús por permisos del token y el nombre cubre también la lectura de tipos de cuenta. | sección 2, CA-01, RN-02 |
| C-02 | Cómo se aplica el cambio en una base existente (en `prod` `data.sql` no corre). | A) script SQL documentado · B) inicializador al arrancar · C) fuera de alcance | A) script SQL idempotente en `docs/`, sin lógica nueva en la app. | HU-05, CA-14, CA-15, sección 5 |
| C-03 | El ADMIN sin rol `USER` y las categorías propias. | A) 403 · B) 400 · C) permitir propias | A) `403` al crear con `global: false` o ausente; el servicio compara la autoridad `FINANCE_WRITE`. | CA-06, RN-03, RN-05 |
| C-04 | Proteger `CATALOG_ADMIN` y los permisos del `ADMIN` frente al MVC de roles y permisos. | A) no proteger · B) proteger | A) no se protege: son catálogos dinámicos (RF2–RF4) y el MVC no cambia (CA-11). | CA-11, CA-16, RN-06 |

**Cambios aplicados a la spec**

- Estado `Clarificada`; sección 7 sin preguntas abiertas.
- CA-02 y CA-03 ampliados a todas las rutas de finanzas, ahorro y reportes (antes omitían `accounts/balance`, `payments`, `participants`, `contributions`, `suggestions`, `confirm` y el verbo `PATCH`).
- Nueva HU-05 con CA-14, CA-15 y CA-16; nuevas RN-05 y RN-06; el script SQL agregado a «Cambios previstos».

**Cambios pendientes fuera de la spec** (requieren confirmación)

- `conventions.md`, sección Autorización: quitar «No se crean permisos nuevos» y agregar `CATALOG_ADMIN` a las filas `account-types`, `categories` globales y `categories` propias.
- `prd.md`: fila `backend-admin-permissions` en el backlog (responsable A — Jhostin, depende de `accounts-categories` y `user-profile`) y el cambio en los permisos del ADMIN.
- `architecture.md` y `docs/modelo_datos.md`: permisos y roles semilla del ADMIN.
- `AGENTS.md`: agregar la fila del feature en «Refactores transversales» o una sección nueva.
