# Plan: Registro y perfil propio por la API

| Campo | Valor |
|-------|-------|
| Slug | `user-profile` |
| Spec | [`specs/user-profile.md`](../specs/user-profile.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-user-profile` |
| Estado | Implementado |
| Última actualización | 2026-11-08 |

## 1. Resumen y trazabilidad

Tres controladores REST nuevos o ampliados (`AuthRestController` suma `register`; `PublicCatalogRestController` y `ProfileRestController` son nuevos) sobre los servicios del M1, más dos ajustes pequeños de servicio que exige la spec (duplicado → `ConflictException`; nuevo `updateProfile` para poder quitar la foto) y uno en el controlador de registro del MVC para que siga igual. Los mappers (`ProfileMapper`, `CurrencyMapper`, `AcademicProgramMapper`) aplanan la entidad. Sin cambios de seguridad: `/rest/public/**` ya es público y `/rest/me/**` cae en `anyRequest().authenticated()`.

| HU | Endpoints | Métodos de servicio |
|----|-----------|---------------------|
| HU-01 | `POST /rest/public/auth/register` | `IAccessAccountService.registerStudentOrStaff` (ajustado) |
| HU-02 | `GET /rest/public/currencies`, `GET /rest/public/academic-programs` | `ICurrencyService.findAll`, `IAcademicProgramService.findAll` |
| HU-03 | `GET /rest/me` | `IAccessAccountService.findById` |
| HU-04 | `PUT /rest/me` | `IAccessAccountService.updateProfile` (nuevo) |
| HU-05 | `PUT /rest/me/settings` | `IUserSettingsService.createOrUpdateSettings` |
| HU-06 | `PUT /rest/me/password` | `IAccessAccountService.changePassword` |
| HU-07 | Postman `7 - Perfil` | — |
| HU-08 | — | Regresiones: pruebas existentes + `AuthController` del MVC |

## 2. Contrato de la API

Base: `/finanzas-personales`. Los errores usan `ProblemDetail` (§Errores de `conventions.md`).

| # | Verbo y ruta | Permiso | Request | Response | Éxito | Errores |
|---|--------------|---------|---------|----------|-------|---------|
| E1 | `POST /rest/public/auth/register` | público | `RegisterRequest` | `ProfileResponse` | 201 (sin `Location`, ver §11) | 400, 404, 409 |
| E2 | `GET /rest/public/currencies` | público | — | `List<CurrencyResponse>` | 200 | — |
| E3 | `GET /rest/public/academic-programs` | público | — | `List<AcademicProgramResponse>` | 200 | — |
| E4 | `GET /rest/me` | `isAuthenticated()` | — | `ProfileResponse` | 200 | 401 |
| E5 | `PUT /rest/me` | `isAuthenticated()` | `ProfileUpdateRequest` | `ProfileResponse` | 200 | 400, 401 |
| E6 | `PUT /rest/me/settings` | `isAuthenticated()` | `SettingsRequest` | `ProfileResponse` | 200 | 400, 401, 404 |
| E7 | `PUT /rest/me/password` | `isAuthenticated()` | `ChangePasswordRequest` | — | 204 | 400, 401 |

Notas:

- E1 y E7 comprueban `password == confirmPassword` en el controlador, después de Bean Validation; si no coinciden lanzan `ValidationException("Las contraseñas no coinciden.")` (mismo mensaje que el MVC) → `400` (CA-09, CA-35).
- E1: correo duplicado → `ConflictException` → `409` con el mensaje del servicio (CA-08). Programa o moneda inexistentes → `EntityNotFoundException` → `404` (CA-11). `RestExceptionHandler` ya responde `detail` = "Recurso no encontrado." para los 404.
- E1 no devuelve token ni abre sesión (CA-02): la cadena ya es stateless.
- E6 para una cuenta sin rol `USER` → `createOrUpdateSettings` lanza `ValidationException` → `400` (CA-48). Programa/moneda inexistentes → `404` (CA-29).
- E7 con `currentPassword` incorrecta, `newPassword` débil o igual a la actual → `ValidationException` del servicio → `400` (CA-33, CA-34).
- Los métodos de `/rest/me/**` llevan `@PreAuthorize("isAuthenticated()")` y toman el id de `@AuthenticationPrincipal SecurityUser` (RN-01); ningún request recibe ids de cuenta.
- E2/E3 con `POST/PUT/DELETE` responden `405` por defecto de Spring (CA-16): no se define ningún otro método.

Ejemplo de E1:

```json
// Request
{ "email": "ana.nueva@u.icesi.edu.co", "fullName": "Ana Nueva", "password": "Clave12345",
  "confirmPassword": "Clave12345", "academicProgramId": 1, "currencyCode": "USD" }

// Response 201
{ "id": 8, "email": "ana.nueva@u.icesi.edu.co", "fullName": "Ana Nueva", "photo": null,
  "registrationDate": "2026-11-08", "roles": ["USER"],
  "academicProgramId": 1, "academicProgramName": "Ingeniería de Sistemas",
  "currencyCode": "USD", "currencyName": "Dólar estadounidense", "currencySymbol": "US$" }
```

## 3. DTOs

`dto/request`:

```java
public record RegisterRequest(
        @NotBlank(message = "El correo es obligatorio.")
        @Size(max = 150, message = "El correo no puede superar 150 caracteres.") String email,
        @NotBlank(message = "El nombre completo es obligatorio.")
        @Size(max = 150, message = "El nombre no puede superar 150 caracteres.") String fullName,
        @NotBlank(message = "La contraseña es obligatoria.")
        @Size(max = 72, message = "La contraseña no puede superar 72 caracteres.") String password,
        @NotBlank(message = "La confirmación de la contraseña es obligatoria.") String confirmPassword,
        Long academicProgramId,                 // opcional
        @Size(max = 3, message = "El código de la moneda debe tener 3 caracteres.") String currencyCode // opcional, por defecto COP (lo resuelve el servicio)
) {
    public boolean passwordsMatch() { return password != null && password.equals(confirmPassword); }
}

public record ProfileUpdateRequest(
        @NotBlank(message = "El nombre completo es obligatorio.")
        @Size(max = 150, message = "El nombre no puede superar 150 caracteres.") String fullName,
        @Size(max = 1024, message = "La foto no puede superar 1024 caracteres.")
        @Pattern(regexp = "^(https?://\\S+)?$", message = "La foto debe ser una URL http o https.") String photo // opcional
) {}

public record SettingsRequest(
        Long academicProgramId,                 // null lo quita
        @NotBlank(message = "La moneda es obligatoria.")
        @Size(max = 3, message = "El código de la moneda debe tener 3 caracteres.") String currencyCode
) {}

public record ChangePasswordRequest(
        @NotBlank(message = "La contraseña actual es obligatoria.") String currentPassword,
        @NotBlank(message = "La nueva contraseña es obligatoria.")
        @Size(max = 72, message = "La contraseña no puede superar 72 caracteres.") String newPassword,
        @NotBlank(message = "La confirmación de la contraseña es obligatoria.") String confirmPassword
) {
    public boolean passwordsMatch() { return newPassword != null && newPassword.equals(confirmPassword); }
}
```

`dto/response`:

```java
public record ProfileResponse(Long id, String email, String fullName, String photo,
        LocalDate registrationDate, List<String> roles,
        Long academicProgramId, String academicProgramName,
        String currencyCode, String currencyName, String currencySymbol) {}

public record CurrencyResponse(String code, String name, String symbol) {}
public record AcademicProgramResponse(Long id, String name) {}
```

- `ProfileUpdateRequest.photo` vacío (`""`) cumple el patrón y quita la foto (CA-46); `null` también. `photo` solo con espacios no cumple el patrón → `400` (CA-47).
- `currencyCode` de `RegisterRequest` puede venir vacío: el servicio usa `COP` (CA-03).
- Los `@Size(max = 72)` en contraseñas son una guarda de este plan (ver §11).

## 4. Mappers (`mapper`)

| Mapper | Método | Notas de `@Mapping` |
|--------|--------|---------------------|
| `ProfileMapper` | `ProfileResponse entityToDto(AccessAccount)` | `userSettings.academicProgram.id → academicProgramId`, `...name → academicProgramName`; `userSettings.currency.code/name/symbol → currencyCode/currencyName/currencySymbol`; `roles → roles` con un método `default` que mapea `Role::getName` a lista ordenada. MapStruct genera comprobaciones de `null` en la cadena, así que una cuenta sin `userSettings` (o sin programa) da `null` (CA-05, CA-45). |
| | `AccessAccount dtoToEntity(RegisterRequest)` | Mapea solo `email` y `fullName`. Ignora `id`, `passwordHash`, `photo`, `status`, `registrationDate`, `userSettings`, `roles`, `financialAccounts`, `categories`, `budgets`, `debts`, `ownedSavingsPlans`, `planParticipations`. Los demás datos (contraseña, programa, moneda) se pasan al servicio como argumentos. |
| `CurrencyMapper` | `entityToDto(Currency)` | Directo. `dtoToEntity` no se necesita: es solo lectura y la convención exige solo los métodos que se usan. |
| `AcademicProgramMapper` | `entityToDto(AcademicProgram)` | Directo. |

`dtoToEntity` para `ProfileUpdateRequest`, `SettingsRequest` y `ChangePasswordRequest` no existe: sus datos no forman una entidad (se pasan como argumentos).

## 5. Repositorios

Ninguna consulta nueva. Se usa `existsByEmail` (ya existe) dentro del servicio.

## 6. Servicios

Interfaces existentes con **un método nuevo** y **un cambio de comportamiento**:

```java
public interface IAccessAccountService {
    // cambia: el correo duplicado lanza ConflictException (antes ValidationException)
    AccessAccount registerStudentOrStaff(AccessAccount account, String rawPassword, Long academicProgramId, String currencyCode);

    // nuevo
    AccessAccount updateProfile(Long id, String fullName, String photo);
    // ...el resto igual
}
```

| Método | Reglas | Validaciones y excepciones | Tx |
|--------|--------|----------------------------|----|
| `registerStudentOrStaff` | RN-03, RN-04, RN-05, RN-07, RN-10, RN-18 | Dominio inválido → `ValidationException` (sin cambio); correo duplicado → **`ConflictException`** con el mismo texto; nombre vacío, política de contraseña → `ValidationException`; programa o moneda inexistentes → `EntityNotFoundException`. | `@Transactional` (ya) |
| `updateProfile` (nuevo) | RN-09, RN-12 | `fullName` nulo o en blanco → `ValidationException`; guarda `fullName` recortado; `photo` nula o en blanco → `null`, si no el valor recortado; no toca el correo. Cuenta inexistente → `EntityNotFoundException` (vía `findById`). | `@Transactional` |
| `findById` | RN-01 | Sin cambio. | readOnly |
| `changePassword` | RN-07, RN-08 | Sin cambio. | `@Transactional` |
| `IUserSettingsService.createOrUpdateSettings` | RN-10, RN-11, RN-17 | Sin cambio: sin rol `USER` → `ValidationException`; programa/moneda inexistentes → `EntityNotFoundException`; programa nulo lo quita. | `@Transactional` |
| `ICurrencyService.findAll`, `IAcademicProgramService.findAll` | RN-02 | Sin cambio. | readOnly |

Cambio de `updateAccount`: ninguno (no tiene otros llamadores, pero se deja intacto para no alterar su contrato ni sus pruebas); `updateProfile` es un método aparte, ver §11.

Controladores:

| Clase | Rutas | Notas |
|-------|-------|-------|
| `AuthRestController` (se amplía) | `POST /rest/public/auth/register` | Inyecta `IAccessAccountService` y `ProfileMapper`. Valida `passwordsMatch()`, construye la entidad con `mapper.dtoToEntity`, llama a `registerStudentOrStaff(account, password, academicProgramId, currencyCode)` y responde `201` con `mapper.entityToDto(saved)`. |
| `PublicCatalogRestController` | `GET /rest/public/currencies`, `GET /rest/public/academic-programs` | `.stream().map(mapper::entityToDto).toList()`. |
| `ProfileRestController` | `/rest/me`, `/rest/me/settings`, `/rest/me/password` | `@PreAuthorize("isAuthenticated()")` en cada método. Cada escritura termina con `service.findById(user.getId())` y `mapper.entityToDto(...)` para devolver el estado persistido (incluidas las preferencias recién creadas o cambiadas). `PUT /password` responde `ResponseEntity.noContent()`. |

Cambio en el MVC (`AuthController.register`), mínimo y explícito: añadir `ConflictException` al `catch (ValidationException | EntityNotFoundException e)` para que, ante un correo duplicado, la persona siga viendo el mismo formulario con el mismo mensaje que hoy (ver §11).

## 7. Seguridad y configuración

Ninguno. `/rest/public/**` ya es `permitAll` y `/rest/me/**` está protegida por `anyRequest().authenticated()`; el filtro JWT recarga la cuenta y rechaza las inactivas (CA-21). No hay propiedades nuevas.

`conventions.md` ya refleja las rutas y `isAuthenticated()` (hecho en `sdd-clarify`). `architecture.md`: al implementar, actualizar la fila de `controller/rest` (perfil ya no está pendiente) y la de `mapper`/`dto`.

## 8. Estrategia de pruebas

**`AccessAccountServiceImplTest`** (`src/test/java/com/icesi/mocks/`, se amplía)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| `registerStudentOrStaff` con correo duplicado | CA-08, RN-18 | `ConflictException` con "ya se encuentra registrado" (**se ajusta la prueba existente, línea ~200**) |
| `updateProfile` con nombre y foto válidos | CA-22 | guarda `fullName` recortado y `photo`; el correo no cambia |
| `updateProfile` con `photo` nula | CA-46 | `photo` queda `null` |
| `updateProfile` con `photo` en blanco | CA-46 | `photo` queda `null` |
| `updateProfile` con `fullName` en blanco | CA-24 | `ValidationException` |
| `updateProfile` con id inexistente | RN-01 | `EntityNotFoundException` |

**`ProfileMapperTest`** (`src/test/java/com/icesi/mapper/`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| cuenta con preferencias | CA-17 | todos los campos aplanados; `roles` como lista de nombres |
| cuenta sin `userSettings` | CA-45 | programa y moneda `null` |
| preferencias sin programa | CA-05 | programa `null`, moneda con datos |
| respuesta | CA-20 | el record no tiene campo de contraseña ni hash (por reflexión sobre `recordComponents`) |
| `dtoToEntity(RegisterRequest)` | RN-04 | solo `email` y `fullName`; el resto sin asignar |

**`ProfileRestControllerTest`**, **`PublicCatalogRestControllerTest`** y **`AuthRestControllerRegisterTest`** (`src/test/java/com/icesi/controller/rest/`; `@SpringBootTest @AutoConfigureMockMvc`, JWT real o `.with(user(new SecurityUser(...)))`, nunca `@WithMockUser`)

| Caso | Cubre | Resultado esperado |
|------|-------|--------------------|
| registro válido | CA-01, CA-02, CA-06 | 201; cuerpo sin token, contraseña ni hash; sin `JSESSIONID`; luego el login funciona |
| registro sin `currencyCode` | CA-03 | moneda `COP` |
| registro con programa y moneda | CA-04 | los devuelve |
| registro sin programa | CA-05 | `academicProgramId` null |
| correo fuera de dominio | CA-07 | 400 con el mensaje del servicio |
| correo duplicado (también en mayúsculas) | CA-08 | 409 con el mensaje; la base conserva una sola cuenta |
| contraseñas distintas | CA-09 | 400; no se crea la cuenta |
| contraseña débil | CA-10 | 400 con el mensaje |
| programa o moneda inexistentes | CA-11 | 404; no se crea la cuenta |
| campos en blanco / ausentes / JSON mal formado | CA-12 | 400 con `errors` por campo |
| correo con mayúsculas y espacios | CA-13 | guardado normalizado |
| catálogos sin token | CA-14, CA-15 | 200 con los 3 y los 5 registros de `dev` |
| `POST/PUT/DELETE` a catálogos | CA-16 | 405 |
| `GET /rest/me` de `laura.perez` | CA-17, CA-18, CA-19, CA-20 | datos de Laura, `roles = [USER]`, sin hash |
| `GET /rest/me` del ADMIN semilla | CA-45 | 200 con programa y moneda `null` |
| rutas `/rest/me/**` sin token, alterado, vencido y cuenta desactivada | CA-21 | 401 sin cuerpo |
| `PUT /rest/me` válido | CA-22 | 200 y el `GET` posterior lo refleja |
| `PUT /rest/me` con `email` extra | CA-23 | el correo y el token siguen válidos |
| `PUT /rest/me` sin foto o con foto vacía | CA-46 | foto `null` |
| `PUT /rest/me` con nombre en blanco, largos excedidos, foto no URL | CA-24, CA-25, CA-47 | 400 con `errors` por campo |
| `PUT /rest/me` solo afecta al principal | CA-26 | otra cuenta queda intacta |
| `PUT /rest/me/settings` válido | CA-27 | 200 con programa y moneda nuevos |
| `PUT /rest/me/settings` con programa nulo | CA-28 | programa `null`, moneda actualizada |
| `PUT /rest/me/settings` inexistentes | CA-29 | 404 y sin cambios |
| `PUT /rest/me/settings` con moneda en blanco | CA-30 | 400 con `errors.currencyCode` |
| `PUT /rest/me/settings` del ADMIN sin rol `USER` | CA-48 | 400; no se crea fila |
| `PUT /rest/me/settings` de ADMIN con rol `USER` | CA-49 | 200 |
| `PUT /rest/me/password` válido | CA-31, CA-32 | 204; la nueva funciona y la anterior responde 401 |
| `PUT /rest/me/password` con actual incorrecta | CA-33 | 400, sin cambio |
| `PUT /rest/me/password` débil o igual a la actual | CA-34 | 400 |
| `PUT /rest/me/password` con confirmación distinta | CA-35 | 400, sin cambio |
| `PUT /rest/me/password` con campos en blanco | CA-36 | 400 con `errors` |

**Regresiones (HU-08):** `AuthController` del MVC — registro con correo duplicado sigue redirigiendo a `/mvc/auth/register` con `errorMessage` y el formulario (CA-42); se agrega o ajusta una prueba en `AuthControllerTest` si existe, o una nueva con `MockMvc`. `AuthRestControllerIntegrationTest` (login) pasa sin cambios (CA-43). `./mvnw clean test` completo (CA-44).

## 9. Datos falsos

**Fixtures de prueba:** reutilizar `TestAccounts`/`TestTokens`. Constantes de las pruebas de controlador: `laura.perez@icesi.edu.co` (id 2, `laura.png`, `Ingeniería de Sistemas`, `COP`), `admin.sistema@icesi.edu.co` (sin preferencias). Método `buildRegisterRequest()` con correo único `registro.<uuid>@u.icesi.edu.co`, contraseña `Clave12345`.

**`data.sql`:** sin cambios en la estructura. **Hallazgo:** las fotos de la semilla son `admin.jpg`, `laura.png` y `mateo.png`, que no son URL `http(s)`; con CA-47 un cliente que reenvíe la foto que recibió en `GET /rest/me` recibiría `400`. Propuesta (requiere aprobación, solo `dev`): cambiar esas tres a URLs `https://example.com/avatars/<nombre>`. Postman no modifica las cuentas semilla (CA-40), así que el cambio solo afecta a lo que devuelva el `GET`. Si no se aprueba, la semilla queda igual y se documenta en el informe.

## 10. Postman (carpeta `7 - Perfil` con `Casos felices` y `Casos de error`)

Se agrega después de la última carpeta existente, sin cambiar las otras. Variables nuevas (prefijo `prof`): `profEmail`, `profPassword`, `profNewPassword`, `profAccountId`, `tokenProfile`, `profProgramId`, `profCurrencyCode`. Los ids de programas se leen del catálogo (nada de ids escritos a mano). El pre-request de la carpeta genera `profEmail = perfil.<Date.now()>@u.icesi.edu.co`, `profPassword = "Clave12345"` y `profNewPassword = "Nueva12345"`.

**Casos felices**

| Orden | Request | Variables que usa / guarda | Tests |
|-------|---------|----------------------------|-------|
| 1 | `GET {{baseUrl}}/rest/public/currencies` (sin token) | guarda `profCurrencyCode` (un código distinto de COP) | 200; lista con `COP`, `USD`, `EUR` |
| 2 | `GET {{baseUrl}}/rest/public/academic-programs` (sin token) | guarda `profProgramId` (primer id) | 200; 5 programas con `id` y `name` |
| 3 | `POST {{baseUrl}}/rest/public/auth/register` | usa `profEmail`, `profPassword`, `profProgramId`, `profCurrencyCode`; guarda `profAccountId` | 201; `email` = `profEmail`; `roles = ["USER"]`; programa y moneda iguales; sin `accessToken`, `password`, `passwordHash` |
| 4 | `Preparar: login de la cuenta registrada` — `POST .../auth/login` | usa `profEmail`, `profPassword`; guarda `tokenProfile` | 200; `accessToken` presente (excepción documentada a «logins en `0 - Login`», CA-38) |
| 5 | `GET {{baseUrl}}/rest/me` con `tokenProfile` | — | 200; `id` = `profAccountId`; mismos programa y moneda |
| 6 | `GET {{baseUrl}}/rest/me` con `tokenUser` (semilla) | usa `userEmail` | 200; `email` = `userEmail`; `roles` contiene `USER`; programa y moneda presentes; sin hash |
| 7 | `GET {{baseUrl}}/rest/me` con `tokenAdmin` | usa `adminEmail` | 200; `email` = `adminEmail`; `academicProgramId` y `currencyCode` nulos |
| 8 | `PUT {{baseUrl}}/rest/me` (nombre y foto) con `tokenProfile` | — | 200; `fullName` y `photo` nuevos; `email` = `profEmail` |
| 9 | `Verificar: GET /rest/me` | — | 200; refleja el paso 8 |
| 10 | `PUT {{baseUrl}}/rest/me` con `email` extra y sin foto | — | 200; `email` sin cambio; `photo` null |
| 11 | `PUT {{baseUrl}}/rest/me/settings` (moneda distinta y programa) | — | 200; valores nuevos |
| 12 | `PUT {{baseUrl}}/rest/me/settings` con `academicProgramId` nulo | — | 200; `academicProgramId` null |
| 13 | `PUT {{baseUrl}}/rest/me/password` | usa `profPassword`, `profNewPassword` | 204 sin cuerpo |
| 14 | `Verificar: login con la contraseña anterior` | — | 401 |
| 15 | `Verificar: login con la contraseña nueva` | guarda `tokenProfile` | 200 |
| 16 | `Limpieza: restaurar la contraseña original` — `PUT .../password` | — | 204; la cuenta queda con `profPassword`. La cuenta de prueba **permanece** en la base (la API no borra cuentas), con correo único por corrida. |

**Casos de error**

| Orden | Request | Tests |
|-------|---------|-------|
| 17 | `POST .../auth/register` con correo `@gmail.com` | 400; `detail` con "dominio @u.icesi.edu.co o @icesi.edu.co" |
| 18 | `POST .../auth/register` con `profEmail` ya usado | 409 |
| 19 | `POST .../auth/register` con `confirmPassword` distinta | 400 |
| 20 | `POST .../auth/register` con contraseña débil | 400 |
| 21 | `POST .../auth/register` con campos vacíos | 400; `errors` con un mensaje por campo |
| 22 | `POST .../auth/register` con `currencyCode` inexistente (`ZZZ`) | 404 |
| 23 | `GET {{baseUrl}}/rest/me` sin token | 401 |
| 24 | `GET {{baseUrl}}/rest/me` con token alterado | 401 |
| 25 | `PUT {{baseUrl}}/rest/me` con nombre en blanco | 400; `errors.fullName` |
| 26 | `PUT {{baseUrl}}/rest/me` con `photo` no URL | 400; `errors.photo` |
| 27 | `PUT {{baseUrl}}/rest/me/settings` con `currencyCode` inexistente | 404 |
| 28 | `PUT {{baseUrl}}/rest/me/settings` con `tokenAdmin` | 400 (el ADMIN semilla no tiene preferencias) |
| 29 | `PUT {{baseUrl}}/rest/me/password` con contraseña actual incorrecta | 400 |
| 30 | `PUT {{baseUrl}}/rest/me/password` con confirmación distinta | 400 |
| 31 | `PUT {{baseUrl}}/rest/me/password` con la misma contraseña | 400 |

Cada request lleva `Authorization: Bearer {{token...}}` salvo los públicos; cada uno tiene su `pm.test` del código y del cuerpo. La carpeta nunca cambia a `laura.perez`, `mateo.rios` ni `admin.sistema` (solo los lee) (CA-39, CA-40). Los casos `403` y `404` por recurso ajeno no aplican: no hay permisos finos ni ids en las rutas. El `PUT /rest/me/password` se ejecuta una vez con éxito y se restaura al final; si el Runner se interrumpe entre los pasos 13 y 16, la cuenta de prueba queda con otra contraseña, pero la siguiente corrida usa un correo nuevo.

## 11. Riesgos y decisiones

- **`updateProfile` nuevo en vez de cambiar `updateAccount`.** La spec pide quitar la foto con un valor nulo o vacío, pero `updateAccount` usa el nulo como «sin cambio» y también maneja el correo. Cambiarlo alteraría su contrato y sus pruebas. Se descartó reutilizarlo tal cual; `updateAccount` queda intacto. **Esto contradice la instrucción literal de reutilizar `updateAccount`: requiere confirmación.**
- **Correo duplicado como `ConflictException` rompe el flujo del MVC si no se compensa.** `AuthController.register` solo atrapa `ValidationException` y `EntityNotFoundException`; sin ajuste caería en `MvcExceptionHandler` (redirige al Referer sin conservar el formulario). Se agrega `ConflictException` al `catch` del controlador del MVC (una línea) para que se comporte igual. **El AGENTS prohíbe tocar `controller/mvc` salvo que la tarea lo pida: esta cambio debe quedar como tarea explícita.** Alternativa descartada: dejar `ValidationException` y mapear a 409 en la API (necesitaría un chequeo duplicado del correo en el controlador).
- **`createAdminAccount` no cambia** (sigue lanzando `ValidationException` en duplicado): la spec solo habla del registro público.
- **Sin `Location` en el `201` del registro.** `conventions.md` pide `Location` en creaciones, pero aquí no existe un recurso consultable por id (el perfil es `/rest/me` y exige token); apuntar a `/rest/me` sería engañoso. Se omite y se anota como excepción.
- **`@Size(max = 72)` en las contraseñas.** `BCryptPasswordEncoder` rechaza más de 72 bytes con `IllegalArgumentException`, que hoy terminaría en `500`. Es una validación que la spec no menciona (el login evita máximos, RN-09 de `auth-jwt`); se añade solo a registro y cambio de contraseña. Si no se aprueba, se quita y se documenta el riesgo. Nota: 72 caracteres no equivalen a 72 bytes con tildes; se acepta ese margen.
- **Fotos de la semilla no son URL** (ver §9): decidir entre cambiarlas en `data.sql` o dejarlas.
- **`passwordsMatch()` en el record y la comprobación en el controlador**, no en un validador de clase: evita añadir un `ConstraintValidator` y mantiene un solo mensaje (el del MVC). Descartado `@AssertTrue`, porque deja la clave del error en `errors` como `passwordsMatch`, un nombre que el frontend no esperaría.
- **`ProfileResponse` aplanado** (`academicProgramId`, `currencyCode`, ...) en vez de objetos anidados, siguiendo §JSON de `conventions.md`.
- **La respuesta de cada `PUT` es un `GET` posterior** (`findById`) para no devolver una entidad desactualizada; con `open-in-view=true` las asociaciones `LAZY` se leen en la misma petición.
- **Token tras cambiar el correo:** no aplica (el correo no es editable). Tras cambiar la contraseña, los tokens siguen válidos (RN-15, fuera de alcance).
- **Cuenta registrada de Postman permanece en la base** (`dev` es H2 en memoria, así que se pierde al reiniciar).
- **Cambios a la memoria al implementar:** `architecture.md` (perfil deja de estar pendiente; la fila de `controller/rest` y `mapper`). `conventions.md` ya está actualizado.
