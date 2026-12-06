# Informe de implementación: Edición personal

| Campo | Valor |
|-------|-------|
| Slug | `personal-edition` |
| Rama | `feature/rest-personal-edition` |
| Fecha de inicio | 2026-12-05 |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `ConflictException`, `ValidationException`, `EntityNotFoundException` | `exception/` | 409 de moneda pendiente, ya definida o distinta; 400 y 404 |
| `RestExceptionHandler`, `MvcExceptionHandler` | `exception/` | No necesitan cambios |
| `PasswordPolicy` | `util/` | Patrón de utilidad estática para `EmailPolicy` y `CurrencyCatalog` |
| `OwnershipLookup` | `service/` | Patrón de componente concreto para `PlanCurrencyPolicy` |
| `BusinessClock` | `util/` | Fechas en las pruebas del seed |
| `TestAccounts`, `TestSecurityUsers`, `TestTokens`, `RestControllerMockTestBase` | `src/test/` | Fixtures a extender con preferencias de moneda |
| `OpenApiConfig.problemDetailCustomizer` | `config/` | Pone `ProblemDetail` en el 409 que agregue T09 |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `AccessAccountServiceImpl.validateEmail` | `service/impl/` | Delegar en `EmailPolicy`; ya lo usan el registro, el alta ADMIN y la edición |
| `SecurityUser`, `JwtService` | `security/` | Código de moneda y claim (T07) |
| `UserSettings`, `IUserSettingsService` | `model/`, `service/` | Moneda como texto y elección única (T04, T05) |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| `EmailPolicy` | La única validación de correo era la de dominios dentro del servicio |
| `CurrencyCatalog`, `@SupportedCurrency` | La lista de monedas salía de la tabla que desaparece |
| `PlanCurrencyPolicy` | Punto único de compatibilidad (RN-12) |
| `@RequiresBaseCurrency`, interceptor y `Advisor` | No hay ningún bloqueo transversal posterior a `@PreAuthorize` |

### Contradicciones entre el código y la memoria

- `conventions.md`, `prd.md` y `modelo_datos.md` ya describen lo decidido para este feature; el código lo alcanzará tarea por tarea.
- `conventions.md` cita `src/test/postman/generate-debts-savings.cjs`, que no está en el repositorio (se corrige en T13).

### Impacto en el plan

- Ninguno.

## 2. Bitácora

| Tarea | Commit | Archivos | Pruebas | Desviaciones |
|-------|--------|----------|---------|--------------|
| T01 — Registro con cualquier correo válido | `e6a9ab2` | `EmailPolicy` (nuevo), `AccessAccountServiceImpl`, `RegisterRequest`, `AuthRestController` | `EmailPolicyTest` (nueva); casos de cualquier dominio y formato inválido en `AccessAccountServiceImplTest`, `AuthRestControllerRegisterTest`, `AuthControllerRegisterTest` y `UserControllerTest`, que reemplazan a los de rechazo por dominio. `clean test`: 2093, 0 fallos | Ninguna |
| T02 — Lista de monedas del JDK (`CurrencyCatalog`) | `45b6908` | `util/CurrencyCatalog`, `SupportedCurrency`, `SupportedCurrencyValidator` (nuevos) | `CurrencyCatalogTest` (nueva). `clean test`: 2106, 0 fallos | `Locale.of` no existe en Java 17: se usan `Locale.forLanguageTag` y `Locale.Builder` |
| T03 — Eliminar los programas académicos | `3273eef` | Catálogo de programas eliminado (8 clases), `UserSettings`, servicios, DTOs, mappers, controladores, formularios y plantillas, `data.sql` | Se eliminan `AcademicProgramServiceImplTest` y `AcademicProgramRestControllerTest` y los casos de programas de otras clases; nuevos casos CA-12 a CA-14; matriz de Swagger en 88 operaciones. `clean test`: 2033, 0 fallos | El selector de moneda y el aviso de ADMIN de las plantillas ya quedan sin mención a programas |
| T04 — Elegir la moneda una sola vez y conservar las preferencias | `7022ed1` | `IUserSettingsService` (`chooseCurrency`), `UserSettingsServiceImpl`, `AccessAccountServiceImpl.removeRole`, `ProfileRestController` | `UserSettingsServiceImplTest` reescrita; CA-11, CA-24, CA-25, CA-30, CA-31 en `ProfileRestControllerTest`; CA-30 en `AccessAccountServiceImplTest`. `clean test`: 2027, 0 fallos | Hasta T05 una moneda inexistente sigue respondiendo 404 |
| T05 — Moneda como texto y eliminar el catálogo de monedas | `1b71689` | `UserSettings.currencyCode`, catálogo de monedas eliminado (con `TextPolicy`, ya sin usos), registro y preferencias con `CurrencyCatalog`/`@SupportedCurrency`, `ProfileMapper`, lista pública, MVC, `data.sql` | Se eliminan las pruebas del catálogo y de `TextPolicy`; casos CA-05, CA-07, CA-08, CA-15, CA-23, CA-25; `RestCorsIntegrationTest` usa `/rest/account-types`; Swagger en 84 operaciones. `clean test`: 1963, 0 fallos | Las plantillas usan `cur.code()` porque la lista son records; `RestCorsIntegrationTest` no estaba listada en la tarea |
| T06 — Planes compartidos solo en la misma moneda | `ad0b007` | `service/PlanCurrencyPolicy` (nuevo), `PlanParticipantServiceImpl`, `PlanParticipantRestController` | `PlanCurrencyPolicyTest` (nueva); CA-33/CA-34 en `PlanParticipantServiceImplTest` y `PlanParticipantRestControllerTest`. `clean test`: 1969, 0 fallos | El helper `TestAccounts.withCurrency`, previsto para T07, se adelantó porque estas fixtures ya lo necesitan |
| T07 — Moneda en `SecurityUser` y claim `currency` | `b4c3fc9` | `SecurityUser.currencyCode`, `JwtService` (claim `currency`), `TestAccounts`, `TestSecurityUsers` | CA-10 en `JwtServiceTest`, `SecurityUserTest` y el login de `AuthRestControllerRegisterTest`. `clean test`: 1972, 0 fallos | Ninguna |
| T08 — Bloqueo de las finanzas sin moneda | `bb2f376` | `RequiresBaseCurrency`, `BaseCurrencyInterceptor`, `BaseCurrencyConfig` (nuevos) y los 10 controladores financieros | `BaseCurrencyGateIntegrationTest` y `BaseCurrencyCoverageTest` (nuevas); fixtures de deudas, planes y permisos de ADMIN con moneda. `clean test`: 1990, 0 fallos | El CA-04 de `backend-admin-permissions` cambia: un ADMIN que recibe `USER` debe elegir moneda antes de usar las finanzas (es CA-31/RN-11) |
| T09 — Swagger: 409 de moneda pendiente y textos | `c8c14c0` | `OpenApiConfig` (`pendingCurrencyCustomizer` y descripción sin la universidad) | Matriz de `OpenApiDocsIntegrationTest` con el 409 en las operaciones financieras y prueba de su descripción. `clean test`: 1991, 0 fallos | No hizo falta tocar los controladores de catálogos ni `OpenApiConfigTest`: sus textos ya quedaron en T03 y T05 |
| T10 — Textos visibles del MVC | `e6176ae` | Plantillas `auth/login`, `auth/register`, `usuarios/create` y `usuarios/update` | Sin pruebas nuevas: ningún caso buscaba esos textos. `clean test`: 1991, 0 fallos | Ninguna |
| T11 — Datos de demo relativos a hoy | `02c74d8` | `data.sql` reescrito con `@TODAY` en la zona de negocio | `DemoSeedIntegrationTest` (nueva, con base propia); correos de 45 clases de prueba a `@example.com`. `clean test`: 1999, 0 fallos | H2 acepta `SET @TODAY` con `AT TIME ZONE`. Saldos iniciales de Laura subidos a 1.500.000 y 2.500.000 para que ninguno quede negativo; se agregan las categorías globales `Vivienda` y `Entretenimiento` |
| T12 — Colección de Postman | `8c8ce70` | `apply-personal-edition.cjs` (nuevo) y la colección | Newman sobre app recién iniciada: 340 requests, 886 aserciones, 0 fallos; el script es idempotente. `clean test`: 1999, 0 fallos | La carpeta `6 - Reportes` también dependía de meses fijos de 2026 y de montos de la semilla anterior: sus casos 1–4, 16 y 17 pasan a meses relativos |
| T13 — README y memoria | `b620be5` | `README.md`, `architecture.md`, `conventions.md`, `AGENTS.md` | Sin pruebas nuevas (documentación). `clean verify`. `clean test`: 1999, 0 fallos | El generador de Postman que citaba `conventions.md` no existe: se corrigió la nota |
| T14 — Verificación final | commit de cierre | Estados e informe | `clean verify`, Newman y recorrido por HTTP | El recorrido del MVC se hizo con peticiones HTTP, no en un navegador |

## 3. Resultado

| Verificación | Resultado |
|--------------|-----------|
| `./mvnw clean verify` | OK: 1999 pruebas, 0 fallos |
| Cobertura (JaCoCo, global) | 95,0 % de líneas, 86,8 % de ramas; `CurrencyCatalog`, `EmailPolicy`, `PlanCurrencyPolicy` y el bloqueo sin líneas sin cubrir |
| Postman con Newman, app recién iniciada | 340 requests, 886 aserciones, 0 fallos (`npx newman@6 run … --env-var baseUrl=http://localhost:8081/finanzas-personales`) |
| Swagger | 84 operaciones, sin rutas de catálogos eliminados, con el 409 de moneda pendiente; la interfaz carga |
| MVC (peticiones HTTP sobre la app levantada) | Registro con otro dominio y moneda, login del administrador, pantallas de usuarios, altas USER y ADMIN: correcto |
| Moneda pendiente de punta a punta | ADMIN sin moneda: 403; con `USER`: 409; elige `COP`: 200 con el mismo token; quitar y reasignar `USER` conserva la moneda |

El número de pruebas baja respecto del inicio (2093 tras T01) porque se eliminaron las clases que solo probaban los catálogos de programas y monedas y `TextPolicy`.

## 4. Trazabilidad final

| HU / RN | Endpoint(s) o pantalla | Prueba(s) | Postman |
|---------|------------------------|-----------|---------|
| HU-01, RN-01 | Registro (API y MVC), alta ADMIN | `EmailPolicyTest`, `AuthRestControllerRegisterTest`, `AuthControllerRegisterTest`, `UserControllerTest` | `7 - Perfil` 3, 17 |
| HU-02, RN-02 a RN-04, RN-08, RN-09 | Lista de monedas, registro, `/rest/me`, login, preferencias | `CurrencyCatalogTest`, `ProfileRestControllerTest`, `ProfileMapperTest`, `JwtServiceTest` | `0 - Login`, `7 - Perfil` 1, 22, 22b, 27, 27b |
| HU-03, RN-05, RN-13 | Rutas eliminadas, textos | `PublicCatalogRestControllerTest`, `DemoSeedIntegrationTest`, `OpenApiDocsIntegrationTest` | `7 - Perfil` |
| HU-04, RN-06, RN-07 | `data.sql` | `DemoSeedIntegrationTest` | `3 - Presupuestos`, `6 - Reportes` |
| HU-05, RN-10, RN-11 | `PUT /rest/me/settings`, rutas financieras | `BaseCurrencyGateIntegrationTest`, `BaseCurrencyCoverageTest`, `UserSettingsServiceImplTest`, `AccessAccountServiceImplTest` | El estado pendiente requiere el MVC: solo en pruebas |
| HU-06, RN-12 | Invitaciones | `PlanCurrencyPolicyTest`, `PlanParticipantServiceImplTest`, `PlanParticipantRestControllerTest` | `5 - Planes de ahorro`, moneda distinta |

## 5. Hallazgos y pendientes

- **Frontend:** el repositorio web todavía usa programas académicos, los catálogos de monedas y el registro sin moneda obligatoria; necesita su propio `personal-edition` antes de usarse contra esta API.
- CA-16 en el día 1 del mes se cumple por construcción (las fechas del mes se acotan a hoy), pero la prueba solo corre con la fecha real.
- Los montos siguen con 2 decimales aunque la moneda use 0 o 3.
- `docs/modelo_relacional.pdf` quedó desactualizado.
- La lista de monedas depende de la versión del JDK que ejecute la aplicación.
- La colección de Postman se modificó con script; no equivale a una exportación desde un workspace.
- Quedan URL de ejemplo con el dominio de la universidad en `AccessAccountServiceImplTest` (no son visibles para quien usa la app).

## 6. Cambios en la memoria

- `architecture.md` y `conventions.md`: catálogos eliminados; moneda base, `CurrencyCatalog`, `EmailPolicy`, `PlanCurrencyPolicy`, `@RequiresBaseCurrency`, claim `currency` y script de Postman.
- `prd.md` y `docs/modelo_datos.md`: actualizados junto con la spec.
