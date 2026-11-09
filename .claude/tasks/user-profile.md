# Tasks: Registro y perfil propio por la API

| Campo | Valor |
|-------|-------|
| Slug | `user-profile` |
| Plan | [`plan/user-profile.md`](../plan/user-profile.md) |
| Responsable | A — Jhostin |
| Rama | `feature/rest-user-profile` |
| Estado | Implementado |
| Bloqueos externos | Ninguno (`auth-jwt` ya está implementado) |

Al aprobar el plan, la persona aceptó también sus propuestas: el ajuste de una línea en `AuthController` del MVC (T01), el `@Size(max = 72)` en contraseñas (T03), el cambio de las fotos de la semilla a URL (T07) y la ausencia de `Location` en el `201` del registro (T05). T01 es la única tarea que toca `controller/mvc` y lo hace de forma explícita.

## Progreso

- [x] T01 — Correo duplicado como `ConflictException` en el servicio y en el registro del MVC
- [x] T02 — `updateProfile` en `IAccessAccountService`
- [x] T03 — DTOs y mappers del perfil y de los catálogos
- [x] T04 — `PublicCatalogRestController` (monedas y programas) [P]
- [x] T05 — `POST /rest/public/auth/register`
- [x] T06 — `ProfileRestController` (`/rest/me`)
- [x] T07 — Fotos de la semilla como URL
- [x] T08 — Carpeta de Postman `7 - Perfil`
- [x] T09 — Verificación final

Orden y paralelismo: T01 → T02 (ambas tocan `AccessAccountServiceImpl` y su prueba, no se paralelizan) → T03 → {T04 [P], T05, T06}. T04 solo necesita T03; T05 necesita T01 y T03; T06 necesita T02 y T03. T07 es independiente del código (se puede hacer en cualquier momento tras T03, pero se deja después de los controladores para que sus pruebas no dependan de la semilla modificada). T08 necesita T04–T07. T09 cierra.

---

## T01 — Correo duplicado como `ConflictException` en el servicio y en el registro del MVC

**Cubre:** RN-18, CA-08, CA-42 (HU-08)
**Depende de:** —

El servicio y el catch del MVC van en la misma tarea porque, si se separan, el registro del MVC queda roto entre los dos commits.

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/impl/AccessAccountServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/controller/mvc/AuthController.java`
- `[modificar]` `src/test/java/com/icesi/mocks/AccessAccountServiceImplTest.java`
- `[modificar o nuevo]` prueba del `AuthController` del MVC (buscar en `src/test/java/com/icesi/controller/mvc/`; si no existe, crear `AuthControllerRegisterTest.java` con MockMvc)

**Cambios**

- En `registerStudentOrStaff` (línea ~47-49) lanzar `ConflictException` en vez de `ValidationException` con el mismo texto "El correo ya se encuentra registrado: ...". No tocar `createAdminAccount` ni `updateAccount`.
- En `AuthController.register`, ampliar el catch a `ValidationException | ConflictException | EntityNotFoundException` (único cambio en el MVC; el resto del archivo igual).
- Ajustar la prueba existente de correo duplicado (línea ~200 de `AccessAccountServiceImplTest`) para esperar `ConflictException` conservando la aserción del mensaje.
- Prueba del MVC: un registro con correo ya existente redirige a `/mvc/auth/register` con `errorMessage` y el formulario en flash, igual que antes.

**Validación**

- `./mvnw clean test` en verde.
- La prueba de duplicado del servicio espera `ConflictException`; la del MVC conserva la redirección con `errorMessage`.

**Commit:** `fix(user-profile): throw ConflictException on duplicate email at registration (user-profile T01)`

---

## T02 — `updateProfile` en `IAccessAccountService`

**Cubre:** RN-09, RN-12, CA-22, CA-24, CA-46
**Depende de:** T01

**Archivos**

- `[modificar]` `src/main/java/com/icesi/service/IAccessAccountService.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/AccessAccountServiceImpl.java`
- `[modificar]` `src/test/java/com/icesi/mocks/AccessAccountServiceImplTest.java`

**Cambios**

- Agregar `AccessAccount updateProfile(Long id, String fullName, String photo)` a la interfaz.
- Implementación `@Transactional`: cargar con `findById(id)` (404 si no existe); `fullName` nulo o en blanco → `ValidationException("El nombre completo es obligatorio.")`; guardar `fullName.trim()`; `photo` nula o en blanco → `null`, si no `photo.trim()`; no tocar el correo; `save`.
- No modificar `updateAccount`.
- Pruebas: nombre y foto válidos (nombre recortado, correo intacto); foto nula → `null`; foto en blanco → `null`; nombre en blanco → `ValidationException`; id inexistente → `EntityNotFoundException`.

**Validación**

- `./mvnw clean test` en verde.
- Las cinco pruebas nuevas de `updateProfile` pasan.

**Commit:** `feat(user-profile): add updateProfile to access account service (user-profile T02)`

---

## T03 — DTOs y mappers del perfil y de los catálogos

**Cubre:** §3 y §4 del plan, RN-04, RN-13, CA-05, CA-17, CA-20, CA-45
**Depende de:** —  (puede empezar en cualquier momento; se ordena tras T02 para mantener un commit por capa)

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/dto/request/RegisterRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/request/ProfileUpdateRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/request/SettingsRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/request/ChangePasswordRequest.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/ProfileResponse.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/CurrencyResponse.java`
- `[nuevo]` `src/main/java/com/icesi/dto/response/AcademicProgramResponse.java`
- `[nuevo]` `src/main/java/com/icesi/mapper/ProfileMapper.java`
- `[nuevo]` `src/main/java/com/icesi/mapper/CurrencyMapper.java`
- `[nuevo]` `src/main/java/com/icesi/mapper/AcademicProgramMapper.java`
- `[nuevo]` `src/test/java/com/icesi/mapper/ProfileMapperTest.java`
- `[nuevo]` `src/test/java/com/icesi/mapper/CatalogMappersTest.java`

**Cambios**

- Records exactamente como en el §3 del plan, con los mensajes de validación en español, `@Size(max = 72)` en `password` y `newPassword`, `@Pattern` de `photo` (`^(https?://\S+)?$`) y el método `passwordsMatch()` en `RegisterRequest` y `ChangePasswordRequest`.
- `ProfileMapper.entityToDto` con los `@Mapping` aplanados del plan (`userSettings.academicProgram.*`, `userSettings.currency.*`) y un método `default` que convierte `Set<Role>` en `List<String>` ordenada. `ProfileMapper.dtoToEntity(RegisterRequest)` mapea solo `email` y `fullName` e ignora explícitamente id, `passwordHash`, `photo`, `status`, `registrationDate`, `userSettings`, `roles` y las colecciones.
- `CurrencyMapper` y `AcademicProgramMapper` solo con `entityToDto`.
- Pruebas del mapper: cuenta con preferencias; cuenta sin `userSettings` (programa y moneda `null`); preferencias sin programa; `ProfileResponse` sin componentes de contraseña ni hash (por reflexión sobre `getRecordComponents()`); `dtoToEntity` solo con correo y nombre. Pruebas de validación de los records con `Validator`: foto con espacios, `ftp://`, vacía (válida) y nula (válida); `passwordsMatch()`.

**Validación**

- `./mvnw clean test` en verde (el procesador de MapStruct compila sin advertencias de propiedades sin mapear).
- `ProfileMapperTest` y `CatalogMappersTest` pasan.

**Commit:** `feat(user-profile): add profile DTOs and mappers (user-profile T03)`

---

## T04 — `PublicCatalogRestController` (monedas y programas) [P]

**Cubre:** E2, E3, RN-02, CA-14, CA-15, CA-16
**Depende de:** T03

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/controller/rest/PublicCatalogRestController.java`
- `[nuevo]` `src/test/java/com/icesi/controller/rest/PublicCatalogRestControllerTest.java`

**Cambios**

- `@RestController @RequestMapping("/rest/public")` con `GET /currencies` y `GET /academic-programs`; inyecta `ICurrencyService`, `IAcademicProgramService`, `CurrencyMapper`, `AcademicProgramMapper`; convierte con `.stream().map(mapper::entityToDto).toList()`. Sin `@PreAuthorize` (públicos).
- Pruebas (`@SpringBootTest @AutoConfigureMockMvc`): sin token devuelve 200 con `COP`, `USD`, `EUR` y los 5 programas de `dev`; `POST`, `PUT` y `DELETE` a ambas rutas devuelven `405`.

**Validación**

- `./mvnw clean test` en verde.
- `PublicCatalogRestControllerTest` pasa.

**Commit:** `feat(user-profile): add public currency and academic program catalogs (user-profile T04)`

---

## T05 — `POST /rest/public/auth/register`

**Cubre:** E1, HU-01, RN-03 a RN-07, RN-10, RN-18, CA-01 a CA-13
**Depende de:** T01, T03

**Archivos**

- `[modificar]` `src/main/java/com/icesi/controller/rest/AuthRestController.java`
- `[nuevo]` `src/test/java/com/icesi/controller/rest/AuthRestControllerRegisterTest.java`

**Cambios**

- Inyectar `IAccessAccountService` y `ProfileMapper` en `AuthRestController` (el login queda igual).
- `@PostMapping("/register")`: `@Valid @RequestBody RegisterRequest`; si `!passwordsMatch()` lanzar `ValidationException("Las contraseñas no coinciden.")`; `mapper.dtoToEntity(request)` → `registerStudentOrStaff(account, request.password(), request.academicProgramId(), request.currencyCode())`; responder `ResponseEntity.status(CREATED).body(mapper.entityToDto(saved))` sin `Location`.
- Pruebas de integración con MockMvc para todos los casos del plan §8 (CA-01 a CA-13): registro válido (cuerpo sin token/contraseña/hash, sin `JSESSIONID`, el login posterior funciona), moneda por defecto `COP`, programa y moneda explícitos, sin programa, dominio inválido (400 con mensaje), duplicado incluso con mayúsculas (409, una sola cuenta), contraseñas distintas, contraseña débil, programa o moneda inexistentes (404 y sin cuenta), campos en blanco o ausentes y JSON mal formado (400 con `errors`), correo normalizado. Los correos de prueba son únicos por prueba.

**Validación**

- `./mvnw clean test` en verde.
- `AuthRestControllerRegisterTest` y `AuthRestControllerIntegrationTest` (login) pasan.

**Commit:** `feat(user-profile): add public registration endpoint (user-profile T05)`

---

## T06 — `ProfileRestController` (`/rest/me`)

**Cubre:** E4 a E7, HU-03 a HU-06, RN-01, RN-02, RN-06 a RN-12, RN-17, CA-17 a CA-36, CA-45 a CA-49
**Depende de:** T02, T03

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/controller/rest/ProfileRestController.java`
- `[nuevo]` `src/test/java/com/icesi/controller/rest/ProfileRestControllerTest.java`

**Cambios**

- `@RestController @RequestMapping("/rest/me")` con `@PreAuthorize("isAuthenticated()")` en cada método y el usuario de `@AuthenticationPrincipal SecurityUser`; inyecta `IAccessAccountService`, `IUserSettingsService` y `ProfileMapper`.
  - `GET` → `findById(user.getId())` → `entityToDto`.
  - `PUT` (`ProfileUpdateRequest`) → `updateProfile(id, fullName, photo)` → responde el perfil releído con `findById`.
  - `PUT /settings` (`SettingsRequest`) → `createOrUpdateSettings(id, academicProgramId, currencyCode)` → responde el perfil releído.
  - `PUT /password` (`ChangePasswordRequest`) → si `!passwordsMatch()` lanzar `ValidationException("Las contraseñas no coinciden.")`; `changePassword(id, currentPassword, newPassword)`; `204`.
- Pruebas (MockMvc con JWT real de `JwtService` o `.with(user(new SecurityUser(...)))`, nunca `@WithMockUser`): todos los casos de `ProfileRestControllerTest` del plan §8. Cuentas de prueba que se modifican: cuentas nuevas creadas por la propia prueba; para leer se usan `laura.perez` y el ADMIN semilla. Incluir 401 en las tres rutas sin token, alterado, vencido y con cuenta desactivada, la prueba de que un body con `email` no cambia el correo, y que `PUT /rest/me` no afecta a otra cuenta.

**Validación**

- `./mvnw clean test` en verde.
- `ProfileRestControllerTest` pasa completo.

**Commit:** `feat(user-profile): add own profile, settings and password endpoints (user-profile T06)`

---

## T07 — Fotos de la semilla como URL

**Cubre:** §9 del plan, CA-47 (coherencia de la semilla), CA-18
**Depende de:** T06

**Archivos**

- `[modificar]` `src/main/resources/data.sql`
- `[modificar si aplica]` pruebas que dependan de los valores `admin.jpg`, `laura.png` o `mateo.png` (la búsqueda del plan no encontró ninguna; volver a buscar antes de editar)

**Cambios**

- Reemplazar `photo` de las tres cuentas semilla por `https://example.com/avatars/admin.jpg`, `.../laura.png` y `.../mateo.png`. No tocar nada más del archivo.
- Agregar a `ProfileRestControllerTest` una aserción: la foto de `laura.perez` devuelta por `GET /rest/me` pasa la validación de `ProfileUpdateRequest` (se puede reenviar tal cual).

**Validación**

- `./mvnw clean test` en verde.
- `grep` de `laura.png`, `admin.jpg` y `mateo.png` en `src` solo muestra las URLs nuevas.

**Commit:** `chore(user-profile): use https photo URLs in dev seed data (user-profile T07)`

---

## T08 — Carpeta de Postman `7 - Perfil`

**Cubre:** §10 del plan, HU-07, CA-37 a CA-41
**Depende de:** T04, T05, T06, T07

**Archivos**

- `[modificar]` `src/test/postman/finanzas-personales.postman_collection.json` (solo agregar la carpeta y las variables nuevas al final; no tocar las demás carpetas)

**Cambios**

- Variables de colección nuevas: `profEmail`, `profPassword`, `profNewPassword`, `profAccountId`, `tokenProfile`, `profProgramId`, `profCurrencyCode`.
- Carpeta `7 - Perfil` con `Casos felices` (pasos 1 a 16 del plan) y `Casos de error` (17 a 31), en ese orden. Pre-request de la carpeta: `profEmail = perfil.<Date.now()>@u.icesi.edu.co`, `profPassword = "Clave12345"`, `profNewPassword = "Nueva12345"`. Rótulos `Preparar:`, `Verificar:` y `Limpieza:`; el login de la cuenta registrada (paso 4) es la única excepción a «logins en `0 - Login`» y se documenta en su descripción.
- Cada request con su `pm.test` de código y de cuerpo y su cabecera `Authorization` (salvo los públicos); ids y códigos tomados de las respuestas (nada escrito a mano). Las cuentas semilla solo se leen.
- Validar que el JSON sea válido con `node -e "JSON.parse(require('fs').readFileSync('src/test/postman/finanzas-personales.postman_collection.json','utf8'))"` (o equivalente).

**Validación**

- El JSON se parsea sin error y la carpeta aparece al final de la colección.
- Si hay `newman` disponible, ejecutar la colección completa contra la app en `dev`; si no, dejar anotado en el informe que falta correrla en el Runner (no marcar CA-37 como verificado sin ejecutarla).

**Commit:** `test(user-profile): add Postman folder 7 - Perfil (user-profile T08)`

---

## T09 — Verificación final

**Cubre:** todo el feature

**Depende de:** T01 a T08

**Cambios**

- Actualizar `.claude/memory/architecture.md`: fila de `controller/rest` (perfil ya no está pendiente), de `dto/request` y `mapper`, y la mención del registro en la cadena de la API.
- Actualizar el índice `AGENTS.md` (estado del feature) y los estados: spec, plan y tasks → `Implementado`.
- Escribir el informe `.claude/tasks/user-profile-report.md` con la plantilla de `sdd-implement`.

**Validación**

- [x] `./mvnw clean verify` en verde.
- [x] Carpeta `7 - Perfil` ejecutada en el Collection Runner sobre una base recién iniciada, sin fallos (o anotado en el informe si no se pudo ejecutar).
- [x] El login y el registro del MVC siguen funcionando, incluido el rechazo por correo duplicado.
- [x] Las cuentas semilla `laura.perez`, `mateo.rios` y `admin.sistema` conservan nombre, preferencias y contraseña tras correr la carpeta.
- [x] Toda HU y RN de la spec está cubierta (tabla de trazabilidad del plan).
- [x] Estados actualizados: spec, plan y tasks → `Implementado`.

**Commit:** `chore(user-profile): verify feature and update memory (user-profile T09)`
