# Tasks: Edición personal (registro abierto, moneda base y datos de demo)

| Campo | Valor |
|-------|-------|
| Slug | `personal-edition` |
| Plan | [`plan/personal-edition.md`](../plan/personal-edition.md) |
| Responsable | Jhostin |
| Rama | `feature/rest-personal-edition` |
| Estado | Implementado |
| Bloqueos externos | Ninguno |

## Progreso

- [x] T01 — Registro con cualquier correo válido [P]
- [x] T02 — Lista de monedas del JDK (`CurrencyCatalog`) [P]
- [x] T03 — Eliminar los programas académicos
- [x] T04 — Elegir la moneda una sola vez y conservar las preferencias
- [x] T05 — Moneda como texto y eliminar el catálogo de monedas
- [x] T06 — Planes compartidos solo en la misma moneda
- [x] T07 — Moneda en `SecurityUser` y claim `currency`
- [x] T08 — Bloqueo de las finanzas sin moneda
- [x] T09 — Swagger: 409 de moneda pendiente y textos
- [x] T10 — Textos visibles del MVC
- [x] T11 — Datos de demo relativos a hoy
- [x] T12 — Colección de Postman
- [x] T13 — README y memoria
- [x] T14 — Verificación final

## Notas para todas las tareas

- Una prueba se elimina solo si el código que prueba desaparece (lista en el plan, §8). Ninguna se desactiva ni se debilita para pasar.
- La colección de Postman queda desactualizada desde T01 hasta T12; no forma parte de `./mvnw clean test`.
- Los commits los hace Jhostin después de revisar; el mensaje de cada tarea es la propuesta.

---

## T01 — Registro con cualquier correo válido

**Cubre:** E1, HU-01, RN-01, CA-01 a CA-04
**Depende de:** —

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/util/EmailPolicy.java`
- `[modificar]` `src/main/java/com/icesi/service/impl/AccessAccountServiceImpl.java`
- `[modificar]` `src/main/java/com/icesi/dto/request/RegisterRequest.java`
- `[modificar]` `src/main/java/com/icesi/controller/rest/AuthRestController.java` (descripción del 400)
- `[nuevo]` `src/test/java/com/icesi/util/EmailPolicyTest.java`
- `[modificar]` `src/test/java/com/icesi/mocks/AccessAccountServiceImplTest.java`, `src/test/java/com/icesi/controller/rest/AuthRestControllerRegisterTest.java`, `src/test/java/com/icesi/controller/mvc/AuthControllerRegisterTest.java`, `src/test/java/com/icesi/controller/mvc/UserControllerTest.java`

**Cambios**

- `EmailPolicy.requireValid`: la misma regla de `@Email` (validador de Jakarta) y longitud ≤ 150; mensaje `El correo no tiene un formato válido.`.
- `AccessAccountServiceImpl.validateEmail` usa `EmailPolicy`; desaparece la restricción de dominio (registro, alta ADMIN y cambio de correo).
- `RegisterRequest.email`: `@Email`; constructor compacto que recorta `email`.
- Las pruebas que esperaban rechazo por dominio pasan a esperar aceptación, y se agregan los casos de formato inválido.

**Validación**

- `./mvnw clean test` en verde.
- `EmailPolicyTest` pasa; registrar `ana@gmail.com` responde 201 y `ana.gmail.com` responde 400 con `errors.email`.

**Commit:** `feat(personal-edition): accept any valid email at registration (personal-edition T01)`

---

## T02 — Lista de monedas del JDK (`CurrencyCatalog`)

**Cubre:** RN-03, CA-05, CA-08
**Depende de:** —

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/util/CurrencyCatalog.java`, `SupportedCurrency.java`, `SupportedCurrencyValidator.java`
- `[nuevo]` `src/test/java/com/icesi/util/CurrencyCatalogTest.java`

**Cambios**

- `CurrencyCatalog`: `all`, `isSupported`, `require`, `nameOf`, `symbolOf` y el record `CurrencyOption`, según el plan §6. Países sin moneda se saltan; sin códigos `X`; orden por nombre con `Collator` de `es-CO`.
- `@SupportedCurrency` (mensaje `La moneda no es válida.`): `null` y vacío son válidos.
- Todavía no lo usa ningún flujo.

**Validación**

- `./mvnw clean test` en verde.
- `CurrencyCatalogTest`: incluye COP, USD y EUR; excluye DEM y `X…`; `require("usd")` devuelve `USD`; rechaza `XYZ`, `DEM`, `co`, vacío y nulo.

**Commit:** `feat(personal-edition): add JDK based currency catalog (personal-edition T02)`

---

## T03 — Eliminar los programas académicos

**Cubre:** HU-03, RN-05, CA-12 a CA-14
**Depende de:** T01

**Archivos**

- `[eliminar]` `model/AcademicProgram`, `repository/IAcademicProgramRepository`, `service/IAcademicProgramService`, `service/impl/AcademicProgramServiceImpl`, `mapper/AcademicProgramMapper`, `dto/request/AcademicProgramRequest`, `dto/response/AcademicProgramResponse`, `controller/rest/AcademicProgramRestController`
- `[modificar]` `model/UserSettings`, `repository/IUserSettingsRepository`, `service/IAccessAccountService`, `service/IUserSettingsService`, sus dos implementaciones, `dto/request/RegisterRequest`, `dto/request/SettingsRequest`, `dto/response/ProfileResponse`, `dto/RegisterForm`, `dto/AccountCreateForm`, `mapper/ProfileMapper`
- `[modificar]` `controller/rest/AuthRestController`, `ProfileRestController`, `PublicCatalogRestController`, `controller/mvc/AuthController`, `UserController`
- `[modificar]` `src/main/resources/templates/auth/register.html`, `templates/usuarios/create.html`, `src/main/resources/data.sql`
- `[eliminar]` `AcademicProgramServiceImplTest`, `AcademicProgramRestControllerTest`
- `[modificar]` pruebas que usan programas, `RestControllerMockTestBase`, `OpenApiDocsIntegrationTest`

**Cambios**

- Borrar el catálogo completo y la relación desde `UserSettings`; `registerStudentOrStaff` y la actualización de preferencias pierden `academicProgramId`; se quitan `findByAcademicProgram` y `updateAcademicProgram`.
- Quitar las rutas de programas (públicas y ADMIN), el campo en formularios, plantillas y script, y los `INSERT` de programas en `data.sql`.
- En `CatalogMappersTest` y `CatalogUsageQueriesTest`, quitar solo lo de programas.
- Ajustar la matriz de `OpenApiDocsIntegrationTest` (−5 operaciones y la etiqueta «Programas académicos»).

**Validación**

- `./mvnw clean test` en verde.
- `grep -ri academicprogram src` no devuelve nada fuera de las pruebas de CA-12 a CA-14.
- Registrar con `academicProgramId` en el cuerpo responde 201; `GET /rest/public/academic-programs` responde 404.

**Commit:** `refactor(personal-edition): remove academic programs (personal-edition T03)`

---

## T04 — Elegir la moneda una sola vez y conservar las preferencias

**Cubre:** E4, HU-05, RN-08, RN-10, CA-11, CA-24, CA-26, CA-30, CA-31
**Depende de:** T03

**Archivos**

- `[modificar]` `service/IUserSettingsService`, `service/impl/UserSettingsServiceImpl`, `service/impl/AccessAccountServiceImpl`, `controller/rest/ProfileRestController`
- `[modificar]` `mocks/UserSettingsServiceImplTest`, `mocks/AccessAccountServiceImplTest`, `controller/rest/ProfileRestControllerTest`

**Cambios**

- `IUserSettingsService` queda con `findByAccountId` y `chooseCurrency`; se eliminan los demás métodos.
- `chooseCurrency`: 404 si la cuenta no existe; `ConflictException` (`La moneda base ya está definida y no se puede cambiar.`) si ya hay preferencias; `ValidationException` si no tiene el rol `USER` ni `FINANCE_READ`, `FINANCE_WRITE` o `SAVINGS_MANAGE`.
- `removeRole` deja de borrar las preferencias.
- `PUT /rest/me/settings` usa `chooseCurrency`; Swagger documenta el 409.

**Validación**

- `./mvnw clean test` en verde (con la fila de `PUT /rest/me/settings` de `OpenApiDocsIntegrationTest` actualizada).
- Pruebas: éxito con rol `USER` y con un rol propio con permiso financiero; ya definida (409); sin acceso a finanzas (400); quitar y volver a asignar `USER` conserva la moneda.

**Commit:** `feat(personal-edition): choose base currency only once (personal-edition T04)`

---

## T05 — Moneda como texto y eliminar el catálogo de monedas

**Cubre:** E1 a E4, HU-02, HU-03, RN-02, RN-05, RN-09, CA-05 a CA-09, CA-13, CA-15, CA-23, CA-25
**Depende de:** T02, T04

**Archivos**

- `[eliminar]` `model/Currency`, `repository/ICurrencyRepository`, `service/ICurrencyService`, `service/impl/CurrencyServiceImpl`, `mapper/CurrencyMapper`, `dto/request/CurrencyRequest`, `dto/request/CurrencyUpdateRequest`, `controller/rest/CurrencyRestController`, `util/TextPolicy` (solo si queda sin usos, con su prueba)
- `[modificar]` `model/UserSettings`, `repository/IUserSettingsRepository`, `service/impl/UserSettingsServiceImpl`, `service/impl/AccessAccountServiceImpl`, `dto/request/RegisterRequest`, `dto/request/SettingsRequest`, `dto/RegisterForm`, `dto/AccountCreateForm`, `mapper/ProfileMapper`
- `[modificar]` `controller/rest/PublicCatalogRestController`, `AuthRestController`, `ProfileRestController`, `controller/mvc/AuthController`, `UserController`
- `[modificar]` `templates/auth/register.html`, `templates/usuarios/create.html`, `data.sql`
- `[eliminar]` `CurrencyServiceImplTest`, `CurrencyRestControllerTest`, `CatalogMappersTest`, `CatalogUsageQueriesTest`
- `[modificar]` `ProfileMapperTest`, `ProfileRestControllerTest`, `PublicCatalogRestControllerTest`, `AuthRestControllerRegisterTest`, `AuthControllerRegisterTest`, `UserControllerTest`, `UserSettingsServiceImplTest`, `AccessAccountServiceImplTest`, `RestControllerMockTestBase`, `OpenApiDocsIntegrationTest` y las pruebas que arman `UserSettings`

**Cambios**

- `UserSettings.currencyCode` como columna de texto de 3 caracteres.
- Registro (API y MVC) y alta de `USER` exigen la moneda; `chooseCurrency` valida con `CurrencyCatalog.require`.
- `RegisterRequest` y `SettingsRequest`: `@NotBlank` y `@SupportedCurrency`; el registro recorta el código.
- `ProfileMapper`: nombre y símbolo con métodos `@Named` sobre `CurrencyCatalog`.
- `GET /rest/public/currencies` sale de `CurrencyCatalog`; se eliminan la consulta por código y la escritura.
- MVC: selector desde `CurrencyCatalog.all()`, `COP` preseleccionada, opción vacía «Selecciona una moneda» en lugar de «Por defecto», `required`, y aviso «Una cuenta ADMIN no tiene moneda».
- `data.sql`: sin `INSERT` de monedas. `OpenApiDocsIntegrationTest`: −4 operaciones, sin la etiqueta «Monedas» y sin el 404 de registro y preferencias.

**Validación**

- `./mvnw clean test` en verde.
- Registro sin moneda o con `DEM` → 400 con `errors.currencyCode`; con `usd` → 201 y `USD`.
- `GET /rest/me` de una cuenta sin preferencias devuelve los tres campos de moneda en `null`.
- `GET /rest/public/currencies/COP` → 404; la lista incluye `COP`.
- Enviar el formulario MVC sin moneda muestra el error y no crea la cuenta.

**Commit:** `refactor(personal-edition): store base currency as ISO code (personal-edition T05)`

---

## T06 — Planes compartidos solo en la misma moneda

**Cubre:** E7, HU-06, RN-12, CA-32 a CA-34
**Depende de:** T05

**Archivos**

- `[nuevo]` `src/main/java/com/icesi/service/PlanCurrencyPolicy.java`, `src/test/java/com/icesi/mocks/PlanCurrencyPolicyTest.java`
- `[modificar]` `service/impl/PlanParticipantServiceImpl`, `controller/rest/PlanParticipantRestController` (descripción del 409)
- `[modificar]` `mocks/PlanParticipantServiceImplTest`, `controller/rest/PlanParticipantRestControllerTest` y demás pruebas que invitan participantes

**Cambios**

- `requireCompatible(owner, invitee)` lanza `ConflictException` con los mensajes del plan §2.
- `invite` lo llama justo después de encontrar al destinatario, antes de crear o reactivar la participación.
- Las fixtures de dueño e invitado reciben preferencias.

**Validación**

- `./mvnw clean test` en verde.
- Invitar y reinvitar con moneda distinta o sin moneda → 409 sin cambios en la participación.

**Commit:** `feat(personal-edition): require same currency to share a plan (personal-edition T06)`

---

## T07 — Moneda en `SecurityUser` y claim `currency`

**Cubre:** E5, CA-10
**Depende de:** T05

**Archivos**

- `[modificar]` `security/SecurityUser`, `security/JwtService`
- `[modificar]` `src/test/java/com/icesi/security/TestAccounts.java`, `TestSecurityUsers.java`, `SecurityUserTest.java`, `JwtServiceTest.java`

**Cambios**

- `SecurityUser.currencyCode` desde `userSettings`, nulo sin preferencias.
- `JwtService` agrega `currency` solo si hay código.
- `TestAccounts` y `TestSecurityUsers`: las cuentas con finanzas llevan `COP`, con una variante sin moneda y el helper `withCurrency(account, code)`.

**Validación**

- `./mvnw clean test` en verde.
- Claim presente con preferencias y ausente sin ellas.

**Commit:** `feat(personal-edition): add currency claim to JWT (personal-edition T07)`

---

## T08 — Bloqueo de las finanzas sin moneda

**Cubre:** E6, HU-05, RN-11, CA-26 a CA-29, CA-36
**Depende de:** T07

**Archivos**

- `[nuevo]` `security/RequiresBaseCurrency`, `security/BaseCurrencyInterceptor`, `config/BaseCurrencyConfig`
- `[modificar]` `controller/rest/FinancialAccountRestController`, `TransactionRestController`, `RecurringTransactionRestController`, `BudgetRestController`, `DebtRestController`, `DebtPaymentRestController`, `SavingsPlanRestController`, `PlanParticipantRestController`, `PlanContributionRestController`, `ReportRestController`
- `[nuevo]` `src/test/java/com/icesi/security/BaseCurrencyGateIntegrationTest.java`, `BaseCurrencyCoverageTest.java`
- `[modificar]` pruebas que crean cuentas con permisos financieros sin preferencias

**Cambios**

- Anotación, interceptor y `Advisor` según el plan §7: orden `PRE_AUTHORIZE + 1`, `ROLE_INFRASTRUCTURE`, sin mirar roles; mensaje `Debes elegir tu moneda base antes de usar las funciones financieras.`.
- Anotar los diez controladores.

**Validación**

- `./mvnw clean test` en verde, sin cambiar contextos de las pruebas con mocks.
- `BaseCurrencyGateIntegrationTest`: 409 en cada controlador sin tocar datos; 401 y 403 primero; categorías, tipos, `/rest/me` y públicos sin bloqueo; elegir moneda desbloquea con el mismo token; rol propio sin `USER` → 409, elige y pasa.
- `BaseCurrencyCoverageTest` falla si un controlador bajo un prefijo financiero no está anotado.

**Commit:** `feat(personal-edition): block finances until base currency is chosen (personal-edition T08)`

---

## T09 — Swagger: 409 de moneda pendiente y textos

**Cubre:** plan §7 (Swagger), CA-35
**Depende de:** T06, T08

**Archivos**

- `[modificar]` `config/OpenApiConfig`, `controller/rest/PublicCatalogRestController`, `AuthRestController`, `ProfileRestController`
- `[modificar]` `src/test/java/com/icesi/config/OpenApiDocsIntegrationTest.java`, `OpenApiConfigTest.java`

**Cambios**

- `OperationCustomizer` que agrega o completa el 409 en las operaciones de clases con `@RequiresBaseCurrency`, con cuerpo `ProblemDetail`.
- Descripción de la API sin la universidad; etiquetas y resúmenes sin programas.
- Actualizar la matriz de códigos.

**Validación**

- `./mvnw clean test` en verde.
- El descriptor muestra el 409 en las operaciones bloqueadas y en ninguna de categorías o tipos de cuenta por este motivo.

**Commit:** `docs(personal-edition): document pending currency conflict (personal-edition T09)`

---

## T10 — Textos visibles del MVC

**Cubre:** CA-35, RN-13
**Depende de:** T05

**Archivos**

- `[modificar]` `templates/auth/login.html`, `templates/auth/register.html`, `templates/usuarios/create.html`, `templates/usuarios/update.html`
- `[modificar]` pruebas MVC que busquen esos textos

**Cambios**

- «Correo institucional» → «Correo»; marcadores `nombre@example.com`; quitar «Solo para la comunidad Icesi».

**Validación**

- `./mvnw clean test` en verde.
- `grep -riE "icesi\.edu|comunidad icesi|institucional|académic" src/main` no devuelve textos visibles (los paquetes `com.icesi` no cuentan).

**Commit:** `style(personal-edition): remove university wording from MVC (personal-edition T10)`

---

## T11 — Datos de demo relativos a hoy

**Cubre:** HU-04, RN-06, RN-07, CA-16 a CA-21, CA-35
**Depende de:** T06, T08, T10

**Archivos**

- `[modificar]` `src/main/resources/data.sql`
- `[nuevo]` `src/test/java/com/icesi/repository/DemoSeedIntegrationTest.java`
- `[modificar]` pruebas que usan correos o datos semilla

**Cambios**

- Primero comprobar que H2 acepta `SET @TODAY = CAST(CURRENT_TIMESTAMP AT TIME ZONE 'America/Bogota' AS DATE);` al cargar `data.sql`.
- Reescribir el seed según la tabla del plan §9, conservando orden e ids actuales.
- Correos de las pruebas de `@icesi.edu.co` y `@u.icesi.edu.co` a `@example.com` (`admin.sistema` → `admin`).
- Ajustar los asserts que dependían de fechas, montos o nombres semilla sin debilitarlos.

**Validación**

- `./mvnw clean test` en verde.
- `DemoSeedIntegrationTest` pasa, incluidos saldos positivos y ninguna fecha futura.
- `data.sql` no contiene fechas literales ni «icesi».

**Commit:** `feat(personal-edition): seed demo data relative to today (personal-edition T11)`

---

## T12 — Colección de Postman

**Cubre:** CA-22, plan §10
**Depende de:** T09, T11

**Archivos**

- `[nuevo]` `src/test/postman/apply-personal-edition.cjs`
- `[modificar]` `src/test/postman/finanzas-personales.postman_collection.json`

**Cambios**

- El script aplica los cambios del plan §10: variables, claim en `0 - Login`, fechas relativas en `3 - Presupuestos`, 409 de moneda distinta en `5 - Planes de ahorro`, carpeta `7 - Perfil` sin catálogos y con moneda, y montos dependientes del seed.
- Conserva intactos los requests que no cambian.

**Validación**

- Con la app recién iniciada: `npx newman@6 run src/test/postman/finanzas-personales.postman_collection.json` sin fallos (ajustar `baseUrl` si el puerto no es 8080).
- Ejecutar el script dos veces deja el mismo JSON.

**Commit:** `test(personal-edition): update Postman collection (personal-edition T12)`

---

## T13 — README y memoria

**Cubre:** plan §11 (cambios a la memoria)
**Depende de:** T12

**Archivos**

- `[modificar]` `README.md`, `.claude/memory/architecture.md`, `.claude/memory/conventions.md`, `AGENTS.md`

**Cambios**

- README: cuentas `@example.com`, registro con moneda, datos relativos y recreación de la base.
- `architecture.md`: quitar los catálogos y describir `CurrencyCatalog`, `EmailPolicy`, `PlanCurrencyPolicy`, el bloqueo y el claim.
- `conventions.md`: `@RequiresBaseCurrency` y el script de Postman.
- `AGENTS.md`: estado del feature.

**Validación**

- `./mvnw clean test` en verde.
- Ningún documento de los modificados describe como vigentes clases o rutas eliminadas.

**Commit:** `docs(personal-edition): update README and project memory (personal-edition T13)`

---

## T14 — Verificación final

**Cubre:** todo el feature

**Validación**

- [x] `./mvnw clean verify` en verde.
- [x] Colección completa en Newman sobre una base recién iniciada, sin fallos.
- [x] Swagger revisado en `/finanzas-personales/swagger-ui.html`.
- [x] Recorrido del MVC (hecho con peticiones HTTP): login, registro con otro dominio y moneda, alta de cuentas, quitar y asignar roles.
- [x] Moneda pendiente de punta a punta: asignar `USER` a un ADMIN en el MVC, recibir 409, elegir moneda y entrar.
- [x] Toda HU, CA y RN de la spec cubierta.
- [x] Estados actualizados: spec, plan y tasks → `Implementado`; informe en `tasks/personal-edition-report.md`.

**Commit:** `chore(personal-edition): verify feature (personal-edition T14)` (solo si hubo cambios)
