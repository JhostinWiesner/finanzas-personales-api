# Informe de implementación: Gestión de cuentas en el MVC (administración)

| Campo | Valor |
|-------|-------|
| Slug | `mvc-admin-accounts` |
| Rama | `feature/mvc-admin-accounts` |
| Fecha de inicio | 2026-11-24 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `ValidationException`, `ConflictException`, `EntityNotFoundException` | `exception/` | Errores de negocio que atiende `MvcExceptionHandler` (redirige al Referer con flash) |
| `IAccessAccountService.registerStudentOrStaff`, `createAdminAccount`, `updateAccount`, `findById` | `service/` | Crear cuentas USER/ADMIN, editar nombre/correo/foto y cargar la cuenta |
| `PasswordPolicy.validatePasswordStrength` | `util/` | Política de contraseña al restablecer |
| `IRoleService.getAll`, `IAcademicProgramService.findAll`, `ICurrencyService.findAll` | `service/` | Opciones de los selectores de los formularios y del filtro de rol |
| `IRoleRepository.findByName` | `repository/` | Resolver el rol del filtro en `search` |
| `Specification` + `JpaSpecificationExecutor` (patrón de `IBudgetRepository`/`BudgetServiceImpl`) | `repository/`, `service/impl/` | Filtros dinámicos paginados |
| `fragments/layout.html` (`head`, `navbar`, `flash`, `scripts`) | `templates/fragments/` | Todas las plantillas nuevas |
| Rutas `GET /new` + `POST /`, `GET /{id}/edit` + `POST /{id}` | `RoleController` | Convención de URLs de formularios |
| Validación de contraseñas iguales con `ValidationException` | `AuthController.register` | Mismo estilo en el controlador |
| `TestSecurityUsers.asUser`, `csrf()`, patrón `@SpringBootTest @AutoConfigureMockMvc` | `src/test/.../security/`, `AuthControllerRegisterTest` | Pruebas de `UserController` |
| `@Spy BusinessClock` y estructura `@Nested` | `AccessAccountServiceImplTest` | Nuevas pruebas del servicio |
| Usuarios semilla `admin.sistema`, `laura.perez`, `mateo.rios`, `camilo.inactivo` | `data.sql` | Pruebas de integración y MVC |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `MvcExceptionHandler.redirectToPreviousPage` | `exception/` | Conservar `getRawQuery()` del Referer (T01) |
| `IAccessAccountRepository` | `repository/` | Extender `JpaSpecificationExecutor<AccessAccount>` (T02) |
| `IAccessAccountService` / `AccessAccountServiceImpl` | `service/` | Agregar `search` (T02) y `resetPassword` (T03) |
| `UserController` | `controller/mvc/` | Listado con filtros, redirects con filtros, crear, editar y restablecer (T04–T08) |
| `usuarios/list.html`, `usuarios/edit.html` | `templates/` | Filtros, campos ocultos y botones |
| `MvcExceptionHandlerTest` | `src/test/.../exception/` | Reemplazar la prueba que documentaba la pérdida de la query |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `UserListFilter`, `AccountCreateForm`, `AccountEditForm`, `PasswordResetForm` | No hay formularios MVC para estas pantallas (solo `RegisterForm`) |
| `usuarios/create.html`, `update.html`, `reset-password.html` | Pantallas nuevas |
| `search` | `findByStatus`/`findByRoleName` devuelven `List` sin paginar ni combinar con texto; no tienen otros consumidores en `src/main` pero se conservan (sus pruebas existentes) |
| `resetPassword` | `changePassword` exige la contraseña anterior |
| `AccessAccountSearchIntegrationTest`, `UserControllerTest` | No existen pruebas de la búsqueda real ni del `UserController` |

### Contradicciones entre el código y la memoria

- Ninguna. (`architecture.md` y `conventions.md` ya se actualizaron al aprobar el plan.) La skill nombra la rama `feature/rest-<feature>`, pero el plan y las tareas fijan `feature/mvc-admin-accounts` por ser MVC; se usa esta.

### Impacto en el plan

- Ninguno.

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | `ef54dd6` | `MvcExceptionHandler.java`, `MvcExceptionHandlerTest.java` | 8 casos nuevos (query conservada, sin query, query codificada, otro host, `//`, misma URL, fuera de contexto, `{` sin codificar); `queryStringIsDropped` reemplazada por `queryStringIsKept`; `./mvnw clean test`: 1793 pruebas, 0 fallos | Ninguna |
| T02 | `39010f2` | `IAccessAccountRepository`, `IAccessAccountService`, `AccessAccountServiceImpl`, `AccessAccountServiceImplTest`, `AccessAccountSearchIntegrationTest` (nuevo) | 12 unitarias (`SearchTests`, con la `Specification` ejecutada sobre `CriteriaBuilder` simulado) + 10 de integración sobre H2; `./mvnw clean test`: 1902 pruebas, 0 fallos | La prueba de «página negativa» del plan no existe en el servicio: `PageRequest.of` ya rechaza negativos, la normalización a 0 la hace el controlador (T04); el servicio conserva `Math.max(0, …)` como defensa |
| T03 | `db3b441` | `IAccessAccountService`, `AccessAccountServiceImpl`, `AccessAccountServiceImplTest` | 6 casos en `ResetPasswordTests`; `./mvnw clean test`: 1908 pruebas, 0 fallos | Ninguna |
| T04 | `77bd245` | `UserListFilter` (nuevo), `UserController`, `usuarios/list.html`, `UserControllerTest` (nuevo) | 8 casos de listado (sin filtros, combinados, correo, filtros inválidos y página negativa, fuera de rango + enlaces con filtros, sin coincidencias, sin USER_READ, rol USER); `./mvnw clean test`: 1916 pruebas, 0 fallos | Ninguna |
| T05 | `a06e936` | `UserController`, `usuarios/list.html`, `UserControllerTest` | 9 casos nuevos (autoprotecciones sobre la propia cuenta, acciones sobre otra cuenta con filtros, sin filtros, sin USER_WRITE, sin CSRF); `./mvnw clean test`: 1925 pruebas, 0 fallos | `roles/{roleName}/remove` y `assignRole` siguen redirigiendo al detalle (no al listado), como en el plan |
| T06 | `4cf78d6` | `AccountCreateForm` (nuevo), `UserController`, `usuarios/create.html` (nuevo), `UserControllerTest` | 12 casos de creación (formulario, USER, valores por defecto, ADMIN con programa y moneda ignorados, dominio, duplicado USER y ADMIN, nombre vacío y largo, contraseña débil, confirmación distinta, rol inválido, sin permiso o con rol USER, sin CSRF); `./mvnw clean test`: 1937 pruebas, 0 fallos | Ninguna. El autorregistro sigue cubierto por `AuthControllerRegisterTest` (verde) |
| T07 | `86cc795` | `AccountEditForm` (nuevo), `UserController`, `usuarios/update.html` (nuevo), `usuarios/edit.html`, `UserControllerTest` | 11 casos de edición (valores actuales, correo de solo lectura en la propia cuenta, guardado, dominio y duplicado, mismo correo con otras mayúsculas, nombre vacío y largo, foto vacía y larga, id inexistente, propia cuenta con otro correo, sin permiso o CSRF, botón en el detalle); `./mvnw clean test`: 1948 pruebas, 0 fallos | Se agregó una validación de largo máximo de la foto (1024) y del nombre/correo (150) en el controlador, prevista en §3 del plan |
| T08 | ver `git log` | `PasswordResetForm` (nuevo), `UserController`, `usuarios/reset-password.html` (nuevo), `usuarios/edit.html`, `UserControllerTest`, plan y tareas | 11 casos de restablecimiento (formulario, propia cuenta, cambio sin la anterior, cuenta inactiva, contraseña débil, confirmación distinta, id inexistente, sin permiso o CSRF, botón del detalle); `./mvnw clean test`: 1958 pruebas, 0 fallos | **Corrección al plan:** el POST es `POST /{id}/password/reset`, no `POST /{id}/password`. Con la misma URL que el GET se incumplía RN-10 y `MvcExceptionHandler` tomaba el Referer como la petición que falló y mandaba al listado en vez de volver al formulario (lo detectaron 3 pruebas). Plan (§1, §2, §8) y tareas actualizados |
