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

Por la preferencia de la persona (la memoria del proyecto: «el usuario commitea él mismo tras revisar»), el agente **no hace `git commit` ni `git push`**: deja los cambios sin commitear, marca la tarea `[x]` y sugiere el mensaje de commit.

| Tarea | Commit | Archivos | Pruebas agregadas | Desviaciones |
|-------|--------|----------|-------------------|--------------|
| T01 | pendiente (sin commit por preferencia de la persona) | 5 (`AccessAccountServiceImpl`, `AuthController` del MVC, `AccessAccountServiceImplTest`, nueva `AuthControllerRegisterTest`, informe) | 3 nuevas (MVC: duplicado, contraseñas distintas, registro válido) + 1 ajustada (duplicado en el servicio, ahora con `ConflictException`, sin guardar nada y con correo en mayúsculas) | `./mvnw clean test` en verde, 0 fallos. Ninguna desviación. (El «673» reportado al cerrar T01 salió de sumar los `.txt` de surefire, que no cuentan las clases `@Nested`; el total real, sumando los XML, es 758.) |
| T02 | pendiente (sin commit por preferencia de la persona) | 3 (`IAccessAccountService`, `AccessAccountServiceImpl`, `AccessAccountServiceImplTest`) | 5 (`updateProfile`: éxito con recorte y correo intacto, foto nula, foto en blanco, nombre nulo/en blanco, cuenta inexistente) | `./mvnw clean test`: 758 pruebas, 0 fallos, 0 omitidas. Ninguna desviación; `updateAccount` intacto. |
| T03 | pendiente (sin commit por preferencia de la persona) | 12 (4 requests, 3 responses, 3 mappers, 2 clases de prueba) | 20 (`ProfileMapperTest` 18 casos entre mapeo y validación de los 4 requests, `CatalogMappersTest` 2) | `./mvnw clean test`: 778 pruebas, 0 fallos, 0 omitidas; sin advertencias de propiedades sin mapear. Ninguna desviación. |
| T04 | pendiente (sin commit) | 2 (`PublicCatalogRestController`, `PublicCatalogRestControllerTest`) | 4 (monedas, programas, Bearer inválido no bloquea, 405 en POST/PUT/DELETE) | Ninguna. |
| T05 | pendiente (sin commit) | 2 (`AuthRestController` ampliado, `AuthRestControllerRegisterTest`) | 12 (registro válido y login posterior, COP por defecto, programa y moneda, dominio, duplicado 409, contraseñas distintas, política, 404, campos en blanco, JSON mal formado, normalización, Bearer inválido) | Ninguna. |
| T06 | pendiente (sin commit) | 2 (`ProfileRestController`, `ProfileRestControllerTest`) | 20 (GET propio y por token, ADMIN sin preferencias, 401 en las 4 rutas con 4 tipos de token, PUT perfil, correo no editable, quitar foto, validaciones, solo el principal, settings: cambiar, quitar programa, 404, moneda en blanco, ADMIN sin y con rol USER; contraseña: éxito, actual incorrecta, débil/igual, confirmación, campos) | `./mvnw clean test` tras T04–T06: 814 pruebas, 0 fallos, 0 omitidas. Ninguna desviación. |
| T07 | pendiente (sin commit) | 2 (`data.sql`, `ProfileRestControllerTest`) | 1 (la foto de `laura.perez` es `https://…` y se reenvía tal cual en `PUT /rest/me`) | `./mvnw clean test`: 815 pruebas, 0 fallos. Ninguna desviación. La búsqueda previa confirmó que ninguna otra prueba ni archivo de `src` dependía de `admin.jpg`, `laura.png` o `mateo.png`. |
| T08 | pendiente (sin commit) | 1 (`finanzas-personales.postman_collection.json`: carpeta `7 - Perfil` + 7 variables; el diff solo agrega líneas) | 31 requests (16 casos felices, 15 de error) con 2 a 3 `pm.test` cada uno | **Ejecutada con Newman 6.2.1** contra la app en `dev` sobre una base recién iniciada: la colección completa dio 143 requests, 285 aserciones, 0 fallos. Repetida `0 - Login` + `7 - Perfil` sobre la misma instancia: 41 requests, 93 aserciones, 0 fallos (el correo único por corrida lo permite). Las cuentas semilla conservan nombre, foto, preferencias y contraseña (CA-40). Desviación: el pre-request que genera `profEmail` y las contraseñas va en el request 1 y no a nivel de carpeta, porque un pre-request de carpeta corre antes de cada request y regeneraría el correo. |

## 3. Resultado

_Se completa en T09._

## 4. Trazabilidad final

_Se completa en T09._

## 5. Hallazgos y pendientes

_Se completa durante la implementación._

## 6. Cambios en la memoria

_Se completa en T09._
