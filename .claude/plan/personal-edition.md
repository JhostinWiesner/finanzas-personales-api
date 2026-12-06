# Plan: Edición personal (registro abierto, moneda base y datos de demo)

| Campo | Valor |
|-------|-------|
| Slug | `personal-edition` |
| Spec | [`specs/personal-edition.md`](../specs/personal-edition.md) |
| Responsable | Jhostin |
| Rama | `feature/rest-personal-edition` |
| Estado | Implementado |
| Última actualización | 2026-12-05 |

## 1. Resumen y trazabilidad

La moneda deja de ser una entidad: queda como texto en `user_settings` y la lista sale de una utilidad sobre el JDK. `SecurityUser` carga el código de moneda y con él se resuelven el claim del JWT y el bloqueo de las finanzas, que se declara con una anotación en los controladores y se aplica después de `@PreAuthorize`. La compatibilidad entre monedas de los planes vive en un solo componente. No hay endpoints nuevos ni dependencias nuevas.

| HU / regla | Endpoints o pantallas | Código principal |
|------------|-----------------------|------------------|
| HU-01 | `POST /rest/public/auth/register`, MVC registro y alta | `EmailPolicy`, `registerStudentOrStaff` |
| HU-02 | `GET /rest/public/currencies`, registro, `GET /rest/me`, login, `PUT /rest/me/settings` | `CurrencyCatalog`, `ProfileMapper`, `SecurityUser`, `JwtService` |
| HU-03, CA-35 | Rutas eliminadas, textos | Borrado de catálogos, plantillas, Swagger, `data.sql` |
| HU-04 | `data.sql` | Seed relativo |
| HU-05 | `PUT /rest/me/settings`, rutas financieras | `chooseCurrency`, `@RequiresBaseCurrency`, `removeRole` |
| HU-06 | `POST /rest/savings-plans/{planId}/participants` | `PlanCurrencyPolicy` |

## 2. Contrato de la API

Base: `/finanzas-personales/rest`

| # | Verbo y ruta | Permiso | Request | Response | Éxito | Errores |
|---|--------------|---------|---------|----------|-------|---------|
| E1 | `POST /public/auth/register` (cambia) | público | `RegisterRequest` | `ProfileResponse` | 201 | 400, 409 (el 404 de catálogos desaparece) |
| E2 | `GET /public/currencies` (cambia) | público | — | `List<CurrencyResponse>` | 200 | — |
| E3 | `GET /me` (cambia) | `isAuthenticated()` | — | `ProfileResponse` | 200 | 401 |
| E4 | `PUT /me/settings` (cambia) | `isAuthenticated()` | `SettingsRequest` | `ProfileResponse` | 200 | 400, 401, 409 |
| E5 | `POST /public/auth/login` (cambia) | público | igual | `TokenResponse`; claim `currency` | 200 | igual |
| E6 | Toda operación de cuentas, movimientos, recurrentes, presupuestos, deudas (y abonos), planes (participantes, invitaciones y aportes) y reportes | igual | igual | igual | igual | se agrega 409 por moneda pendiente |
| E7 | `POST /savings-plans/{planId}/participants` (cambia) | `SAVINGS_MANAGE` | igual | igual | igual | 409 por moneda distinta o ausente |

**Se eliminan:** `GET /public/currencies/{code}`, `GET /public/academic-programs[/{id}]`, `POST|PUT|DELETE /currencies/**` y `/academic-programs/**`.

```json
// E1
{ "email": "ana@gmail.com", "fullName": "Ana Díaz", "password": "Password123",
  "confirmPassword": "Password123", "currencyCode": "usd" }
// 201 / E3
{ "id": 6, "email": "ana@gmail.com", "fullName": "Ana Díaz", "photo": null,
  "registrationDate": "2026-12-05", "roles": ["USER"],
  "currencyCode": "USD", "currencyName": "Dólar estadounidense", "currencySymbol": "US$" }
// E4
{ "currencyCode": "COP" }
```

Mensajes de los 409:

| Caso | `detail` |
|------|----------|
| Moneda pendiente (E6) | `Debes elegir tu moneda base antes de usar las funciones financieras.` |
| Moneda ya elegida (E4) | `La moneda base ya está definida y no se puede cambiar.` |
| Invitado sin moneda (E7) | `La persona invitada todavía no ha elegido su moneda base.` |
| Moneda distinta (E7) | `Solo puedes invitar a personas con la misma moneda base del plan.` |

Orden de las comprobaciones: 401 → 403 → validación del cuerpo (400) → moneda pendiente (409) → reglas del servicio.

## 3. DTOs (`dto/request`, `dto/response`)

```java
public record RegisterRequest(
        @NotBlank(message = "El correo es obligatorio.")
        @Email(message = "El correo no tiene un formato válido.")
        @Size(max = 150, message = "El correo no puede superar 150 caracteres.") String email,
        // fullName, password y confirmPassword sin cambios
        @NotBlank(message = "La moneda es obligatoria.")
        @SupportedCurrency String currencyCode      // mensaje: "La moneda no es válida."
) {
    // constructor compacto: recorta email y currencyCode (hoy se aceptan con espacios)
}

public record SettingsRequest(
        @NotBlank(message = "La moneda es obligatoria.") @SupportedCurrency String currencyCode
) {}

public record ProfileResponse(Long id, String email, String fullName, String photo,
        LocalDate registrationDate, List<String> roles,
        String currencyCode, String currencyName, String currencySymbol) {}
```

`CurrencyResponse(code, name, symbol)` no cambia. `academicProgramId` en un cuerpo se ignora (CA-12, comportamiento por defecto de Jackson; se prueba).

`@SupportedCurrency` (paquete `util`, con su `ConstraintValidator`) considera válidos `null` y vacío, para que solo `@NotBlank` los reporte.

Formularios MVC: `RegisterForm` y `AccountCreateForm` pierden `academicProgramId`; ambos traen `currencyCode = "COP"` preseleccionado.

## 4. Mappers (`mapper`)

| Mapper | Cambio |
|--------|--------|
| `ProfileMapper` | `currencyCode ← userSettings.currencyCode`; `currencyName` y `currencySymbol` con métodos `@Named` que delegan en `CurrencyCatalog` (con `@Named` para que MapStruct no los aplique a otros `String`). `dtoToEntity` sigue ignorando `userSettings`. |
| `CurrencyMapper`, `AcademicProgramMapper` | Se eliminan. `PublicCatalogRestController` arma `CurrencyResponse` a mano (respuesta plana). |

## 5. Repositorios y modelo

- `UserSettings`: se quita `academicProgram`; `currency` pasa a `@Column(name = "currency_code", nullable = false, length = 3) private String currencyCode;`.
- Se eliminan las entidades `Currency` y `AcademicProgram`, `ICurrencyRepository` e `IAcademicProgramRepository`.
- `IUserSettingsRepository` queda sin consultas derivadas (las cuatro actuales usan los catálogos).
- No hay consultas nuevas.

## 6. Servicios y utilidades

**`util/CurrencyCatalog`** (clase final con métodos estáticos, como `PasswordPolicy`): única implementación de RN-03.

```java
static List<CurrencyOption> all();                 // países ISO → Currency, sin X, sin repetidos, ordenada por nombre (Collator es-CO)
static boolean isSupported(String code);           // recorta y no distingue mayúsculas
static String require(String code);                // normaliza o lanza ValidationException
static String nameOf(String code);                 // es-CO, con la primera letra en mayúscula
static String symbolOf(String code);
record CurrencyOption(String code, String name, String symbol) {}
```

**`util/EmailPolicy.requireValid(String)`**: la misma regla de `@Email` (validador de Jakarta sobre un record privado) y longitud ≤ 150; la usan los caminos del MVC (RN-01).

**`service/PlanCurrencyPolicy`** (clase concreta, como `OwnershipLookup`): `void requireCompatible(AccessAccount owner, AccessAccount invitee)`. Único punto de RN-12.

```java
public interface IUserSettingsService {
    UserSettings findByAccountId(Long accountId);
    UserSettings chooseCurrency(Long accountId, String currencyCode);
}
// IAccessAccountService
AccessAccount registerStudentOrStaff(AccessAccount account, String rawPassword, String currencyCode);
```

| Método | Reglas | Comportamiento | Tx |
|--------|--------|----------------|----|
| `registerStudentOrStaff` | RN-01, RN-09 | `EmailPolicy`; `CurrencyCatalog.require` antes de guardar; correo repetido → `ConflictException`. | sí |
| `updateAccount` | RN-01 | El cambio de correo usa `EmailPolicy`. | sí |
| `removeRole` | RN-10 | Deja de borrar `UserSettings`. | sí |
| `assignRole` | RN-10 | Sin cambios (no crea preferencias). | sí |
| `chooseCurrency` | RN-08 | Cuenta inexistente → `EntityNotFoundException`; ya tiene preferencias → `ConflictException`; sin rol `USER` ni alguno de `FINANCE_READ`, `FINANCE_WRITE` o `SAVINGS_MANAGE` entre los permisos de sus roles → `ValidationException` (`Solo las cuentas con acceso a las funciones financieras pueden elegir una moneda base.`); guarda el código normalizado. Dos peticiones simultáneas chocan en la llave primaria → 409 por `DataIntegrityViolationException`. | sí |
| `PlanParticipantServiceImpl.invite` | RN-12 | Llama a `requireCompatible(plan.getOwner(), recipient)` justo después de encontrar al destinatario y antes de crear o reactivar la participación → `ConflictException`. | ya la tiene |

Se eliminan de `IUserSettingsService`: `createOrUpdateSettings`, `findAll`, `findByAcademicProgram`, `findByCurrency`, `updateAcademicProgram`, `updateCurrency` y `deleteSettings` (o usan los catálogos o permiten cambiar la moneda). `ICurrencyService`, `IAcademicProgramService` y sus implementaciones se eliminan. `TextPolicy` se elimina solo si queda sin usos.

## 7. Seguridad y configuración

- **`SecurityUser`**: campo `currencyCode` (nulo sin preferencias), leído de `account.getUserSettings()` en el constructor. `CustomUserDetailsService` recarga el usuario en cada petición, así que elegir la moneda surte efecto con el mismo token (CA-29).
- **`JwtService`**: agrega el claim `currency` solo si hay código (CA-10).
- **Bloqueo (RN-11):**
  - `security/RequiresBaseCurrency`: anotación de clase.
  - `security/BaseCurrencyInterceptor` (`MethodInterceptor`): si el principal es un `SecurityUser` sin moneda, lanza `ConflictException`. No mira roles: como corre después de `@PreAuthorize` y todas las operaciones anotadas exigen un permiso financiero, quien llega aquí ya puede usar las finanzas.
  - `config/BaseCurrencyConfig`: `Advisor` con `AnnotationMatchingPointcut` sobre la anotación, `@Role(BeanDefinition.ROLE_INFRASTRUCTURE)` y orden `AuthorizationInterceptorsOrder.PRE_AUTHORIZE.getOrder() + 1`. Usa solo `spring-aop`, que ya trae Spring Security.
  - Controladores anotados (10): `FinancialAccount`, `Transaction`, `RecurringTransaction`, `Budget`, `Debt`, `DebtPayment`, `SavingsPlan`, `PlanParticipant`, `PlanContribution` y `Report`.
- **Swagger:** un `OperationCustomizer` en `OpenApiConfig` agrega el 409 «moneda base pendiente» a las operaciones de las clases anotadas, o completa la descripción si ya tenían 409; el personalizador existente le pone `ProblemDetail`. Se actualizan la descripción de la API (sin la universidad), las etiquetas de catálogos y las operaciones de registro y preferencias.
- `WebSecurityConfig`: sin cambios.

### MVC y textos

- `AuthController` y `UserController`: el selector usa `CurrencyCatalog.all()`; se quitan programas y los dos servicios de catálogo.
- `auth/register.html` y `usuarios/create.html`: sin programa; moneda con `required` y una opción vacía «Selecciona una moneda» (desaparece «Por defecto»); el aviso de ADMIN queda «Una cuenta ADMIN no tiene moneda».
- `auth/login.html`, `register.html`, `create.html`, `update.html`: «Correo» y `nombre@example.com`; se quita «Solo para la comunidad Icesi».
- CA-23: el error de moneda vacía llega como hoy (flash con el mensaje del servicio).

## 8. Estrategia de pruebas

**Nuevas**

| Clase | Casos | Cubre |
|-------|-------|-------|
| `util/CurrencyCatalogTest` | Incluye COP, USD, EUR; excluye DEM y códigos `X`; ordenada y sin repetidos; `require` acepta `usd` y espacios y rechaza `XYZ`, `DEM`, `co`, vacío y nulo. No se fija el total (depende del JDK). | CA-05, CA-08, RN-03 |
| `util/EmailPolicyTest` | Cualquier dominio válido; `ana@`, `ana.gmail.com`, vacío y 151 caracteres fallan. | CA-02, CA-04 |
| `mocks/PlanCurrencyPolicyTest` | Misma moneda pasa; distinta, invitado sin moneda y dueño sin moneda lanzan `ConflictException`. | CA-32 a CA-34 |
| `security/BaseCurrencyGateIntegrationTest` | cuenta sin moneda: 409 en cada controlador bloqueado y sin cambios en la base; un rol propio con permisos financieros y sin `USER` también recibe 409, elige moneda y pasa; categorías, tipos, `/rest/me` y públicos responden; sin permiso → 403 y sin token → 401; elige moneda y el mismo token pasa; ADMIN sin rol USER → 403. | CA-26 a CA-29, CA-36, RN-11 |
| `security/BaseCurrencyCoverageTest` | Todo controlador REST cuya ruta empiece por un prefijo financiero tiene `@RequiresBaseCurrency`. | RN-11 |
| `repository/DemoSeedIntegrationTest` | Sobre `data.sql` y con `BusinessClock`: resumen del mes distinto de cero; presupuestos `OK`, `NEAR` y `EXCEEDED`; 12 meses con ingresos y gastos y aportes en varios; deuda vencida y próxima; recurrente atrasado y a ≤ 7 días; invitación pendiente de Mateo; ninguna fecha de movimiento, abono o aporte futura; ningún correo ni texto semilla con «icesi». | CA-16 a CA-21, CA-35 |

**Modificadas**

| Clase | Casos | Cubre |
|-------|-------|-------|
| `AccessAccountServiceImplTest` | Registro con cualquier dominio; moneda obligatoria e inválida; `removeRole` conserva preferencias; `assignRole` no las crea. | CA-01, CA-07, CA-30, CA-31 |
| `UserSettingsServiceImplTest` | `chooseCurrency`: éxito con rol USER y con un rol propio con permiso financiero, ya definida, sin acceso a finanzas, inválida, cuenta inexistente. | CA-11, CA-24 a CA-26, CA-36 |
| `PlanParticipantServiceImplTest` | Invitar y reinvitar con moneda distinta no guarda nada. | CA-33 |
| `AuthRestControllerRegisterTest` | 201 con otro dominio; 400 por campo en `email` y `currencyCode`; 409; `academicProgramId` ignorado. | CA-01 a CA-03, CA-06 a CA-08, CA-12 |
| `ProfileRestControllerTest`, `ProfileMapperTest` | Perfil sin programa; moneda nula; PUT 200/400/409. | CA-09, CA-13, CA-24, CA-25 |
| `JwtServiceTest`, `SecurityUserTest` | Claim presente y ausente. | CA-10 |
| `PublicCatalogRestControllerTest` | Lista pública; rutas eliminadas (sin token y con token). | CA-05, CA-14, CA-15 |
| `AuthControllerRegisterTest`, `UserControllerTest` | Formularios sin programa; moneda vacía muestra error. | CA-04, CA-23 |
| `OpenApiDocsIntegrationTest` | Matriz sin las 9 operaciones eliminadas, sin las etiquetas «Monedas» y «Programas académicos» y con el 409 en las bloqueadas. | — |

**Se eliminan** porque prueban código que desaparece: `AcademicProgramServiceImplTest`, `CurrencyServiceImplTest`, `AcademicProgramRestControllerTest`, `CurrencyRestControllerTest`, `CatalogMappersTest` y `CatalogUsageQueriesTest`.

**Transversales:** `RestControllerMockTestBase` deja de simular los dos servicios de catálogo. Las fixtures con permisos financieros necesitan preferencias o recibirán 409.

## 9. Datos falsos

**Fixtures:** `TestAccounts` y `TestSecurityUsers` crean `UserSettings` con `COP` para las cuentas con finanzas (con una variante sin moneda). Las pruebas que guardan cuentas en la base usan un helper común `TestAccounts.withCurrency(account, code)`. Los correos `@icesi.edu.co` de las pruebas pasan a `@example.com`.

**`data.sql` (se reescribe).** Fecha base en la zona de negocio, para que un servidor en UTC no genere fechas «futuras»:

```sql
SET @TODAY = CAST(CURRENT_TIMESTAMP AT TIME ZONE 'America/Bogota' AS DATE);
-- historia: filas generadas con SYSTEM_RANGE(1, 11) y fecha acotada
-- LEAST(DATEADD(DAY, <desfase>, CAST(DATE_TRUNC(MONTH, DATEADD(MONTH, -X, @TODAY)) AS DATE)), @TODAY)
```

Se conservan el orden y los ids actuales (cuentas de acceso 1–5, cuentas financieras 1–4, categorías 1–5, recurrentes 1–2, deudas 1–2, plan 1 y participantes 1–2); lo nuevo va después.

| Dato | Contenido |
|------|-----------|
| Cuentas | `admin@`, `laura.perez@`, `mateo.rios@`, `camilo.inactivo@` (I) y `sin.permisos@example.com`; Laura y Mateo con `COP`. |
| Categorías nuevas | Globales `Vivienda` (G) y `Entretenimiento` (G). |
| Historia de Laura | Meses 1 a 11: salario 3.200.000, vivienda 900.000, alimentación, transporte, gimnasio y entretenimiento con montos que varían por mes. |
| Mes en curso de Laura | Salario 3.200.000; alimentación 340.000, transporte 90.000, gimnasio 99.000, vivienda 900.000. |
| Presupuestos (mes en curso) | Alimentación 400.000 (`NEAR`), gimnasio 80.000 (`EXCEEDED`), transporte 250.000 (`OK`). |
| Recurrentes | Gimnasio de Laura, `next_date` hoy − 3; Spotify de Mateo, hoy + 12; internet de Laura, hoy + 4. `cutoff_date` un mes antes. |
| Deudas | Laura: «Carlos Ruiz» (D, vence hoy − 5, con abono) y «Sofía Martínez» (A, vence hoy + 10). Mateo: «Andrés López» (A, hoy + 20). |
| Planes | «Viaje a Brasil» (compartido, ambos `accepted`), «Fondo de emergencia» (Laura) y «Regalo de grupo» (Mateo `invited`). Fechas meta posteriores a hoy. |
| Aportes | Mes en curso y los 8 anteriores, desde cuentas activas, sin superar las metas. |
| Mateo | Salario y algunos gastos de los últimos 3 meses; cuenta archivada de Laura con un movimiento de hace 2 meses. |

Los saldos resultantes de todas las cuentas deben quedar positivos. Sin textos de la universidad.

## 10. Postman

La colección se modifica con un script reproducible (`src/test/postman/apply-personal-edition.cjs`), no a mano. El generador de las carpetas 4 y 5 que citan las convenciones (`generate-debts-savings.cjs`) ya no está en el repositorio.

| Carpeta | Cambios | Tests esperados |
|---------|---------|-----------------|
| Variables | Correos `@example.com`; se quitan `cat*`, `seedProgram*`, `profProgramId`. | — |
| `0 - Login` | El correo inexistente usa `example.com`; el login de `tokenUser` comprueba el claim. | 200, `currency = "COP"` |
| `3 - Presupuestos` | Hoy usa 9, 10 y 11 de 2026 fijos. Un pre-request calcula mes anterior, en curso y siguiente: crear en el anterior, sugerir y confirmar el siguiente, y duplicar sobre el en curso (semilla). Ajustar los montos esperados al seed y limpiar lo creado. | 201, 200, 409 |
| `5 - Planes de ahorro` | Caso de error nuevo: `Preparar:` registrar una persona en `USD` con correo único e invitarla. | 409 |
| `7 - Perfil` | Quitar programas, consulta por código y escritura de catálogos. Registro con `currencyCode`; lista pública; `PUT /me/settings` sobre la cuenta registrada. | 200 lista con `COP`; 201; 409 ya definida; 400 sin moneda, con `DEM` y con correo mal formado; 401 sin token |
| Resto | Revisar montos o conteos que dependan del seed anterior. | verdes en Newman |

El estado «moneda pendiente» no se puede provocar desde la API (requiere asignar el rol en el MVC): lo cubren las pruebas de integración.

## 11. Riesgos y decisiones

- **Anotación + `Advisor`** en vez de un `HandlerInterceptor` (correría antes de `@PreAuthorize` y daría 409 donde corresponde 403) o de añadir la condición a cada expresión SpEL (toca decenas de métodos y es fácil olvidarla). `BaseCurrencyCoverageTest` protege contra controladores nuevos sin anotar.
- **Se decide por permisos, no por el rol `USER`** (C-13): los roles se crean en el MVC y cualquiera puede dar permisos financieros. Limitar el bloqueo a `USER` permitiría usar las finanzas sin moneda.
- **Moneda en `SecurityUser`** en vez de consultar preferencias en cada servicio: sirve al JWT y al bloqueo sin consultas repetidas.
- **Sin `ICurrencyService`:** la lista es una función pura del JDK; un servicio solo añadiría un mock a las pruebas.
- **La lista depende de la versión del JDK.** Si una moneda ya elegida deja de estar vigente, el perfil la sigue mostrando (`nameOf` no valida); solo deja de ofrecerse.
- **`CURRENT_DATE` usa la zona del servidor**, por eso el seed usa `AT TIME ZONE 'America/Bogota'`. La primera tarea del seed comprueba que H2 lo acepta junto con `SET @TODAY`.
- **Pruebas atadas al seed:** reescribirlo puede romper asserts; conservar ids reduce el cambio. Los casos de la suite no se debilitan para pasar.
- **Tamaño:** conviene dividir en tareas que compilen solas: (1) correo, (2) programas, (3) moneda y perfil, (4) claim y bloqueo, (5) planes, (6) MVC y textos, (7) seed, (8) Swagger, Postman y README.
- **`prod`:** no hay base; no se escribe migración. `docs/migracion_permisos_admin.sql` y su prueba se revisan por si referencian el esquema anterior. El diagrama `docs/modelo_relacional.pdf` quedará desactualizado.

### Cambios propuestos a la memoria (se aplican al implementar)

- `architecture.md`: quitar catálogos y sus clases de la tabla de capas, mappers, DTOs y rutas públicas; añadir `CurrencyCatalog`, `EmailPolicy`, `PlanCurrencyPolicy`, `@RequiresBaseCurrency` con su `Advisor` y el claim `currency`; actualizar «Perfil propio y registro».
- `conventions.md`: nombrar `@RequiresBaseCurrency` en «Moneda pendiente» y permitir el script de Postman de este feature.
- `README.md`: cuentas de demo, registro con moneda y datos relativos.
