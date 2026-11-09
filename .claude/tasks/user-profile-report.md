# Informe de implementación: Registro y perfil propio por la API

| Campo | Valor |
|-------|-------|
| Slug | `user-profile` |
| Rama | `feature/rest-user-profile` |
| Fecha de inicio | 2026-11-08 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `EntityNotFoundException`, `ValidationException`, `ConflictException` | `exception/` | 404, 400 y 409 vía `RestExceptionHandler` (ya mapea las tres; `ConflictException` responde con el mensaje del servicio) |
| `IAccessAccountService.registerStudentOrStaff`, `findById`, `changePassword` | `service/` | registro, lectura del perfil y cambio de contraseña |
| `IUserSettingsService.createOrUpdateSettings` | `service/` | `PUT /rest/me/settings`: ya acepta programa nulo y rechaza cuentas sin rol `USER` |
| `ICurrencyService.findAll`, `IAcademicProgramService.findAll` | `service/` | catálogos públicos (la moneda ya ordena por `code`) |
| `PasswordPolicy`, `PasswordEncoder` (BCrypt) | `util/`, `WebSecurityConfig` | política de contraseña y hash; no se tocan |
| `RestExceptionHandler`, `WebSecurityConfig` | `exception/`, `config/` | `/rest/public/**` ya es `permitAll`; `/rest/me/**` queda en `anyRequest().authenticated()` |
| `SecurityUser` + `@AuthenticationPrincipal` | `security/` | id del usuario del token |
| `TestAccounts`, `TestTokens`, `IJwtService.generateToken` | `src/test/.../security/` | fixtures y tokens de las pruebas de controlador |
| Estilo de `AuthRestControllerIntegrationTest` (`@SpringBootTest @AutoConfigureMockMvc`, `@Transactional` en lo que escribe) | `src/test/.../security/` | patrón de las pruebas de integración |
| `MvcExceptionHandler` (ya maneja `ConflictException`) | `exception/` | comprobado: sin ajuste en el MVC, un duplicado redirigiría al Referer sin conservar el formulario |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `AccessAccountServiceImpl.registerStudentOrStaff` | `service/impl/` | duplicado → `ConflictException` (T01) |
| `IAccessAccountService` / `AccessAccountServiceImpl` | `service/` | método nuevo `updateProfile` (T02) |
| `AuthController` (MVC) | `controller/mvc/` | `ConflictException` en el `catch` del registro (T01, autorizado por la tarea) |
| `AuthRestController` | `controller/rest/` | `POST /register` (T05) |
| `AccessAccountServiceImplTest` | `src/test/.../mocks/` | prueba de duplicado + pruebas de `updateProfile` |
| `data.sql` | `src/main/resources/` | fotos de las 3 cuentas semilla como URL (T07) |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `RegisterRequest`, `ProfileUpdateRequest`, `SettingsRequest`, `ChangePasswordRequest`, `ProfileResponse`, `CurrencyResponse`, `AcademicProgramResponse` | no hay DTOs de perfil ni de catálogos; `RegisterForm` es del MVC |
| `ProfileMapper`, `CurrencyMapper`, `AcademicProgramMapper` | no existe ningún mapper de M1 |
| `PublicCatalogRestController`, `ProfileRestController` | no hay controladores REST de M1 |
| Pruebas de controlador MVC de registro | no existe ninguna prueba de `AuthController` del MVC |

### Contradicciones entre el código y la memoria

- Ninguna. Las fotos de la semilla (`admin.jpg`, ...) no son URL; ya estaba previsto en el plan (T07).

### Impacto en el plan

- Ninguno.

## 2. Bitácora

Por la preferencia de la persona (la memoria del proyecto: «el usuario commitea él mismo tras revisar»), el agente **no hace `git commit` ni `git push`**: deja los cambios sin commitear, marca la tarea `[x]` y sugiere el mensaje de commit. La persona commiteó T01–T07 (T04, T05 y T06 en un solo commit); los hashes de abajo salen de `git log`.

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | `03b2ce3` | 5 (`AccessAccountServiceImpl`, `AuthController` del MVC, `AccessAccountServiceImplTest`, nueva `AuthControllerRegisterTest`, informe) | 3 nuevas (MVC: duplicado, contraseñas distintas, registro válido) + 1 ajustada (duplicado en el servicio, ahora con `ConflictException`, sin guardar nada y con correo en mayúsculas) | `./mvnw clean test` en verde, 0 fallos. Ninguna desviación. (El «673» reportado al cerrar T01 salió de sumar los `.txt` de surefire, que no cuentan las clases `@Nested`; el total real, sumando los XML, es 758.) |
| T02 | `f6cde45` | 3 (`IAccessAccountService`, `AccessAccountServiceImpl`, `AccessAccountServiceImplTest`) | 5 (`updateProfile`: éxito con recorte y correo intacto, foto nula, foto en blanco, nombre nulo/en blanco, cuenta inexistente) | `./mvnw clean test`: 758 pruebas, 0 fallos, 0 omitidas. Ninguna desviación; `updateAccount` intacto. |
| T03 | `b4340c8` | 12 (4 requests, 3 responses, 3 mappers, 2 clases de prueba) | 20 (`ProfileMapperTest` 18 casos entre mapeo y validación de los 4 requests, `CatalogMappersTest` 2) | `./mvnw clean test`: 778 pruebas, 0 fallos, 0 omitidas; sin advertencias de propiedades sin mapear. Ninguna desviación. |
| T04 | `83b94fc` (commit único de T04–T06) | 2 (`PublicCatalogRestController`, `PublicCatalogRestControllerTest`) | 4 (monedas, programas, Bearer inválido no bloquea, 405 en POST/PUT/DELETE) | Ninguna. |
| T05 | `83b94fc` (commit único de T04–T06) | 2 (`AuthRestController` ampliado, `AuthRestControllerRegisterTest`) | 12 (registro válido y login posterior, COP por defecto, programa y moneda, dominio, duplicado 409, contraseñas distintas, política, 404, campos en blanco, JSON mal formado, normalización, Bearer inválido) | Ninguna. |
| T06 | `83b94fc` (commit único de T04–T06) | 2 (`ProfileRestController`, `ProfileRestControllerTest`) | 20 (GET propio y por token, ADMIN sin preferencias, 401 en las 4 rutas con 4 tipos de token, PUT perfil, correo no editable, quitar foto, validaciones, solo el principal, settings: cambiar, quitar programa, 404, moneda en blanco, ADMIN sin y con rol USER; contraseña: éxito, actual incorrecta, débil/igual, confirmación, campos) | `./mvnw clean test` tras T04–T06: 814 pruebas, 0 fallos, 0 omitidas. Ninguna desviación. |
| T07 | `999bc7e` | 2 (`data.sql`, `ProfileRestControllerTest`) | 1 (la foto de `laura.perez` es `https://…` y se reenvía tal cual en `PUT /rest/me`) | `./mvnw clean test`: 815 pruebas, 0 fallos. Ninguna desviación. La búsqueda previa confirmó que ninguna otra prueba ni archivo de `src` dependía de `admin.jpg`, `laura.png` o `mateo.png`. |
| T08 | `6e809ad` | 1 (`finanzas-personales.postman_collection.json`: carpeta `7 - Perfil` + 7 variables; el diff solo agrega líneas) | 31 requests (16 casos felices, 15 de error) con 2 a 3 `pm.test` cada uno | **Ejecutada con Newman 6.2.1** contra la app en `dev` sobre una base recién iniciada: la colección completa dio 143 requests, 285 aserciones, 0 fallos. Repetida `0 - Login` + `7 - Perfil` sobre la misma instancia: 41 requests, 93 aserciones, 0 fallos (el correo único por corrida lo permite). Las cuentas semilla conservan nombre, foto, preferencias y contraseña (CA-40). Desviación: el pre-request que genera `profEmail` y las contraseñas va en el request 1 y no a nivel de carpeta, porque un pre-request de carpeta corre antes de cada request y regeneraría el correo. |
| T09 | pendiente | 4 (`architecture.md`, `conventions.md`, `AGENTS.md`, estados de spec/plan/tasks e informe) | — | `./mvnw clean verify` en verde (815 pruebas, 0 fallos, 0 omitidas). Ninguna desviación. |

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | OK |
| Cobertura de lo nuevo (JaCoCo, instrucciones / ramas) | `AccessAccountServiceImpl` 100 % / 100 %; `AuthRestController` 100 % / 100 %; `ProfileRestController` 100 % / 100 %; `PublicCatalogRestController` 100 %; `ProfileMapperImpl` 94,7 % / 79,2 % (las ramas que faltan son los `null` generados por MapStruct). Global del proyecto: 93,4 % / 84,7 % |
| Pruebas totales / nuevas | 815 / 65 nuevas (había 750 antes del feature): T01 3, T02 5, T03 20, T04 4, T05 12, T06 20, T07 1; T01 además ajustó 1 existente. Conteo desde los XML de surefire |
| Carpeta de Postman en el Runner | Ejecutada con **Newman 6.2.1** (no con la app de escritorio): colección completa sobre base recién iniciada, 143 requests, 285 aserciones, 0 fallos; `0 - Login` + `7 - Perfil` repetidas en la misma instancia, 41 requests, 93 aserciones, 0 fallos |
| Swagger | N/A (`rest-docs` aún no está en `develop`) |
| MVC sin regresiones | OK: `AuthControllerRegisterTest` (3 casos) y las pruebas existentes del MVC en verde; solo cambió una línea de `AuthController` (T01) |
| Cuentas semilla tras correr la carpeta | `laura.perez`, `mateo.rios` y `admin.sistema` conservan nombre, foto, preferencias y contraseña |

## 4. Trazabilidad final

| HU / RN | Endpoint(s) | Prueba(s) | Request(s) de Postman |
|---------|-------------|-----------|-----------------------|
| HU-01 (RN-03 a RN-07, RN-10, RN-18) | E1 `POST /rest/public/auth/register` | `AuthRestControllerRegisterTest` (12), `AccessAccountServiceImplTest` (duplicado → `ConflictException`), `ProfileMapperTest` | 3, 4, 17 a 22 |
| HU-02 (RN-02) | E2, E3 catálogos | `PublicCatalogRestControllerTest` (4), `CatalogMappersTest` | 1, 2 |
| HU-03 (RN-01, RN-13, RN-17) | E4 `GET /rest/me` | `ProfileRestControllerTest` (GET propio, por token, ADMIN sin preferencias, 401), `ProfileMapperTest` | 5, 6, 7, 23, 24 |
| HU-04 (RN-09, RN-12) | E5 `PUT /rest/me` | `ProfileRestControllerTest` (perfil, correo no editable, quitar foto, validaciones, solo el principal), `AccessAccountServiceImplTest` (`updateProfile`), `ProfileMapperTest` (validación de `photo`) | 8, 9, 10, 25, 26 |
| HU-05 (RN-10, RN-11, RN-17) | E6 `PUT /rest/me/settings` | `ProfileRestControllerTest` (cambiar, quitar programa, 404, moneda en blanco, ADMIN sin y con rol USER) | 11, 12, 27, 28 |
| HU-06 (RN-06 a RN-08, RN-15) | E7 `PUT /rest/me/password` | `ProfileRestControllerTest` (éxito y login posterior, actual incorrecta, débil o igual, confirmación, campos) | 13 a 16, 29 a 31 |
| HU-07 (RN-14) | — | — | carpeta `7 - Perfil` completa |
| HU-08 (RN-16) | login, MVC | `AuthRestControllerIntegrationTest`, `AuthControllerRegisterTest`, suite completa | colección completa |

## 5. Hallazgos y pendientes

- **Mensajes del servicio sin tildes.** `PasswordPolicy` y `changePassword` devuelven «contrasena» (sin ñ), y el Postman y las pruebas de este feature comparan ese texto. Si alguien corrige la ortografía de esos mensajes, hay que actualizar `ProfileRestControllerTest` y los requests 29 y 31 de Postman. No se corrigió: está fuera del alcance.
- **`updateAccount` no tiene llamadores de producción.** Solo lo usan sus pruebas; conserva la lógica de cambio de correo que la API no usa. Candidato a revisión futura, no a borrado sin permiso.
- **`createAdminAccount` sigue lanzando `ValidationException` en un correo duplicado**, mientras `registerStudentOrStaff` lanza `ConflictException`. Es consistente con la spec (solo el registro público), pero queda la diferencia.
- **Los tokens siguen vigentes tras cambiar la contraseña** (RN-15, fuera de alcance por decisión de la persona).
- **La cuenta de prueba de Postman permanece en la base de `dev`** (H2 se limpia al reiniciar). Cada corrida suma una.
- **Cobertura de `AuthController` del MVC: 55 % / 25 %.** Solo se añadieron pruebas del registro; el resto del controlador ya venía sin cubrir. No se tocó.
- **Newman no está en el repositorio** ni en el `README`: se usó una instalación temporal. Si el equipo quiere correr la colección desde la línea de comandos, hay que documentarlo.
- **Conteo de pruebas.** Sumar los `.txt` de surefire no cuenta las clases `@Nested`; el conteo correcto sale de los XML (`TEST-*.xml`). El «670 pruebas» de `AGENTS.md` para M2 es anterior y no se recalculó.

## 6. Cambios en la memoria

- `.claude/memory/conventions.md`: rutas del feature y excepción `isAuthenticated()` para `/rest/me/**` (hecho en `sdd-clarify`); excepción del login de `7 - Perfil` en la sección de Postman (T09).
- `.claude/memory/architecture.md`: filas de `controller/rest`, `dto/request`, `dto/response` y `mapper` con el perfil; rutas públicas del registro y los catálogos; `isAuthenticated()` en Autorización; nueva sección «Perfil propio y registro» (T09).
- `AGENTS.md`: estado del feature `user-profile` (T09).
