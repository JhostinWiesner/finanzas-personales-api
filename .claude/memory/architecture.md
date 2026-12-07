# Arquitectura

> Las secciones marcadas **(objetivo)** describen cómo debe quedar el sistema al terminar el Taller 4 y todavía no existen en el código. Las crea el feature indicado. Cuando se implementen, quita la marca.

## Vista general

```
                 ┌──────────────────────── finanzas-personales.war (Tomcat 11) ────────────────────────┐
Navegador ──────►│ /mvc/**  → Cadena @Order(2) (sesión + formLogin + CSRF) → controller/mvc → Thymeleaf │
                 │                                                                │                    │
React ──────────►│ /rest/** → Cadena @Order(1) (stateless + JWT) → controller/rest ─┤                    │
(Bearer token)   │                                                                ▼                    │
                 │                                              service (reglas de negocio)            │
                 │                                                                ▼                    │
                 │                                              repository (Spring Data JPA)           │
                 │                                                                ▼                    │
                 │                                              H2 (dev) / PostgreSQL (prod)           │
                 └──────────────────────────────────────────────────────────────────────────────────────┘
```

Los dos mundos comparten **modelo, repositorios, servicios, `SecurityUser` y `CustomUserDetailsService`**. Se separan en controladores, cadena de seguridad y manejo de errores.

## Stack

- Spring Boot 4.1.1, Java 17, Maven Wrapper (`./mvnw`), empaquetado WAR (`FinanzasPersonalesApplication extends SpringBootServletInitializer`).
- Spring Security 7, Spring Data JPA, Bean Validation, Lombok, Thymeleaf + `thymeleaf-extras-springsecurity6`.
- Spring Boot 4 usa **Jackson 3** (paquetes `tools.jackson.*`); las anotaciones siguen en `com.fasterxml.jackson.annotation`.
- MapStruct 1.6.3 (`mapstruct`; `mapstruct-processor` y `lombok-mapstruct-binding` en `annotationProcessorPaths`) y jjwt 0.12.6 (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`). WAR con `<finalName>finanzas-personales</finalName>`. `jjwt-jackson` funciona con Jackson 3 (verificado en `auth-jwt`).
- `springdoc-openapi-starter-webmvc-ui` **3.2.0** (la 2.x no funciona con Boot 4; la 3.0.x es para Boot 4.0). Documentación Swagger de `/rest/**`, con las reglas de anotación en `conventions.md`.
- `prod-deploy` agrega `spring-boot-starter-flyway` + `flyway-database-postgresql`, `spring-boot-starter-actuator` y, para pruebas, `testcontainers-postgresql` y `testcontainers-junit-jupiter`.
- **Base de datos:** Flyway es el único dueño del esquema y los catálogos en ambos perfiles (`db/migration`: `V1` esquema, `V2` catálogos) e Hibernate solo valida (`ddl-auto=validate`).
- Perfiles: `dev` por defecto (H2 en memoria con `MODE=PostgreSQL`; `FlywayDevConfig` hace `clean` + `migrate` en cada arranque y `data.sql` carga solo la demo; no usar `defer-datasource-initialization`, que con Flyway crea una dependencia circular, ni `DATABASE_TO_LOWER`, que rompe `SYSTEM_RANGE`); `prod` (PostgreSQL, sin demo; `ProdEnvironmentCheck` detiene el arranque sin `DB_URL`, `DB_USER`, `DB_PASSWORD` o `JWT_SECRET`).
- `server.servlet.context-path=/finanzas-personales`, `spring.jpa.open-in-view=true`.

## Capas y paquetes (base `com.icesi`)

| Paquete | Contenido | Estado |
|---------|-----------|--------|
| `model` | Entidades JPA de los 6 módulos. | Completo. No cambiar sin spec. |
| `repository` | `I<Entidad>Repository extends JpaRepository`. Las consultas agregadas que devuelven varias columnas usan **proyecciones** (interfaces) en `repository/projection` (`DebtBalanceView`, `ParticipantContributionTotal`). | M3 (filtros de movimientos, `sumSignedAmountByAccount`), M5 y M6 (propiedad/visibilidad, sumas y bloqueo pesimista `...ForUpdate`). M2 (listados por propietario, visibilidad de categorías, comprobaciones de nombre `...IgnoreCase` y `existsBy...` de uso en movimientos, recurrentes, aportes y presupuestos; reutiliza `findByIdAndAccessAccount_Id` y `findVisibleById` de M3). M4 (`IBudgetRepository` con `Specification` para filtros; `ITransactionRepository.sumAmountByCategoryAndPeriod` y `sumAmountByCategoriesAndPeriod`, con la proyección `CategoryAmountTotal`, para la ejecución). M7 (consultas de reportes, sin tablas propias: `ITransactionRepository.sumAmountByTypeAndPeriod`, `sumExpensesByCategory` y `sumAmountByMonthAndType`; `IDebtRepository.findPendingDueUntil`; `IPlanContributionRepository.sumActiveOwnByMonth` y `sumActiveOwnBefore`; proyecciones `CategoryExpenseTotal`, `MonthTypeAmountTotal`, `MonthAmountTotal` y `UpcomingDebtView`). `review-accounts`: `IFinancialAccountRepository.findByAccessAccount_IdAndStatusOrderByIdAsc` (cuentas activas por id, para el consolidado). |
| `service`, `service/impl` | `I<Entidad>Service` + `<Entidad>ServiceImpl`. Todas las reglas de negocio. `OwnershipLookup` (clase concreta de `service`, con `ownFinancialAccount` y `visibleCategory`) es la **única implementación** de «cuenta financiera propia» y «categoría visible» (404 si es ajena o no existe): los servicios la inyectan en vez de copiar la búsqueda. `IAuthService` + `AuthServiceImpl` (login). | Módulo 1, login, M2 (tipos de cuenta, cuentas, saldo y categorías), M3 (movimientos y recurrentes), M4 (presupuestos: CRUD, ejecución, sugerencia y confirmación), M5 (deudas y abonos), M6 (planes, participantes y aportes) y M7 (`IReportService`/`ReportServiceImpl`, solo lectura; reutiliza `IBudgetService.getExecutions` para el estado de los presupuestos del resumen). `review-accounts`: `IBalanceService.getConsolidatedBalance` (RF11, reutiliza `getBalance` por cuenta activa). `mvc-admin-accounts`: `IAccessAccountService.search` (texto, rol y estado combinados, paginado y ordenado por nombre; `IAccessAccountRepository` extiende `JpaSpecificationExecutor`) y `resetPassword` (RF7, sin pedir la anterior). `personal-edition`: `IUserSettingsService.chooseCurrency` fija la moneda una sola vez (409 si ya existe; 400 sin rol `USER` ni permiso financiero) y `PlanCurrencyPolicy` (clase concreta de `service`) es el **único punto** que decide si dos cuentas pueden compartir un plan. |
| `service/result` | **Records con valores calculados que no son entidades** (saldos, avances, ejecuciones). Es lo que devuelve un servicio cuando el dato no existe como tabla; así el servicio no depende de los DTOs de la API. El controlador construye el response a partir de él. | `DebtBalance`, `AccountBalance`, `PlanProgress`, `ParticipantProgress`, `ConsolidatedBalance`, `BudgetExecution`, `BudgetSuggestion`, `BudgetProposal`; reportes: `MonthlySummary`, `UpcomingDebt`, `ExpenseDistribution`, `CategoryExpense`, `IncomeExpenseComparison`, `MonthlyIncomeExpense`, `SavingsEvolution`, `MonthlySavings`. |
| `controller/mvc` | `AuthController`, `HomeController`, `UserController`, `RoleController`, `PermissionController`. | Terminado (Taller 3). Ampliado por `mvc-admin-accounts`: `UserController` crea, edita y restablece la contraseña de cuentas y su listado busca y filtra por rol y estado. `mvc-admin-only`: `AuthController` ya no registra cuentas; muestra los mensajes del login y el enlace a la app web (`app.web.url`, variable `APP_WEB_URL`). No tocar sin un feature que lo pida. |
| `controller/rest` | `<Entidad>RestController`; `AuthRestController` (`auth-jwt`; también `POST /register`), `PublicCatalogRestController` (lista pública de monedas) y `ProfileRestController` (`/rest/me`) de `user-profile`. | M2 (`FinancialAccountType`, `FinancialAccount` con su saldo, `Category`), M3 (`Transaction`, `RecurringTransaction`), M4 (`Budget`), M5 (`Debt`, `DebtPayment`), M6 (`SavingsPlan`, `PlanParticipant`, `PlanContribution`), M7 (`ReportRestController`, solo `GET`) y perfil propio (`user-profile`). `review-accounts` agrega `GET /rest/accounts/balance` (consolidado) en `FinancialAccountRestController`. |
| `dto` | Formularios del MVC (`AccountCreateForm`, `AccountEditForm`, `PasswordResetForm`, `UserListFilter`). | Existente. |
| `dto/request`, `dto/response` | Records de la API; `LoginRequest` y `TokenResponse` (`auth-jwt`); `RegisterRequest`, `ProfileUpdateRequest`, `SettingsRequest`, `ChangePasswordRequest`, `ProfileResponse`, y `CurrencyResponse` (`user-profile`); `ConsolidatedBalanceResponse` (`review-accounts`). | auth-jwt, user-profile, review-accounts, M2, M3, M5 y M6. |
| `mapper` | Mappers MapStruct (`entityToDto`, `dtoToEntity`). | M3, M5 y M6, sin relaciones de entrada ni datos sensibles de salida. M7: `ReportMapper` (`toResponse` de records de `service/result` a responses, con listas anidadas). `ProfileMapper` calcula nombre y símbolo de la moneda con `CurrencyCatalog`, devuelve los roles como lista de nombres y nunca expone contraseña ni hash. `BalanceMapper` (`toResponse` de `AccountBalance` y de `ConsolidatedBalance`, con lista anidada). |
| `security` | `SecurityUser` (con la moneda base), `CustomUserDetailsService`; `IJwtService`, `JwtService`, `JwtAuthenticationFilter`; `@RequiresBaseCurrency` y `BaseCurrencyInterceptor` (`personal-edition`); `AdminSessionFilter` y `NotAdminAccountException` (`mvc-admin-only`). | Completo. |
| `config` | `WebSecurityConfig`; `FlywayDevConfig`, `ProdEnvironmentCheck` e `InitialAccountInitializer` (`prod-deploy`); `SpringDataWebConfig` (`@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)` y un customizer de `Pageable`: máximo 100, 20 por defecto); `OpenApiConfig` (información de la API, esquema `bearerAuth` y personalizador que deja `ProblemDetail` en los errores); `ClockConfig` (bean `Clock` del sistema en UTC; la zona de negocio la aplica `BusinessClock`); `BaseCurrencyConfig` (`Advisor` que aplica el bloqueo por moneda pendiente justo después de `@PreAuthorize`); `CorsConfig` (`rest-cors`: bean `restCorsConfigurationSource`, solo para `/rest/**`, con los orígenes de `app.cors.allowed-origins`). | Parcial. |
| `exception` | `EntityNotFoundException`, `ValidationException`, `ConflictException`, `MvcExceptionHandler` (MVC), `RestExceptionHandler` (API). | Existente. |
| `util` | `PasswordPolicy`; `EmailPolicy` (formato de `@Email` y largo, sin restricción de dominio); `CurrencyCatalog` (**única fuente de las monedas válidas**: las que el JDK asigna a un país ISO, sin códigos `X`) y su restricción `@SupportedCurrency`; `BusinessClock` (componente que es la **única fuente de «hoy» y «mes en curso»**, siempre en la zona fija `America/Bogota`, `BusinessClock.ZONE`); `PeriodPolicy` (validación de mes 1–12 y año de 4 dígitos con sus mensajes, y resolución del periodo con el mes o año en curso a partir de `BusinessClock`). Todo servicio que reciba `month`/`year` opcionales la usa en vez de repetir la validación. `IdPolicy` (`requirePositive`: id nulo, cero o negativo → 400 `El identificador debe ser un número positivo.`) es la única implementación de la validación de id positivo. | Existente. `PeriodPolicy` la usan `budgets` y `reports`. |

Responsabilidades:

- **Controlador REST:** recibe el request DTO validado (`@Valid`), toma el usuario de `@AuthenticationPrincipal SecurityUser`, llama al servicio, convierte con el mapper y arma el `ResponseEntity`. Sin reglas de negocio ni acceso a repositorios.
- **Servicio:** reglas de negocio, pertenencia de los datos, resolución de relaciones por id, transacciones. Trabaja con entidades; lanza las excepciones del paquete `exception`.
- **Repositorio:** consultas, incluidas las agregadas (`SUM`, `COALESCE`) para todo dato derivado.

## Seguridad

### Cadenas de seguridad (`WebSecurityConfig`)

| Orden | Matcher | Para qué | Estado |
|-------|---------|----------|--------|
| `@Order(1)` | `/rest/**` | API REST: stateless, sin CSRF, CORS (`rest-cors`), `/rest/public/**` público, filtro JWT, 401 sin cuerpo. | Existente (`auth-jwt`; CORS desde `rest-cors`). |
| `@Order(2)` | `/mvc/**` | Panel MVC, solo `ADMIN`: `formLogin` en `/mvc/auth/login` (parámetro `email`), logout POST, todo lo demás `hasRole("ADMIN")` y `AdminSessionFilter`. | Existente (`mvc-admin-only`). No tocar sin un feature que lo pida. |
| `@Order(3)` | resto | Estáticos, `/`, `/error`, `/actuator/health` (ruta exacta), `/v3/api-docs/**`, `/swagger-ui/**` y `/swagger-ui.html` → `permitAll`; `/h2-console/**` solo si `spring.h2.console.enabled` (dev); lo demás `denyAll`. | Existente. La documentación es pública en todos los perfiles. |

### Cadena del panel MVC (`mvc-admin-only`)

- Autentica con un `ProviderManager` propio, **sin padre y sin ser bean**, cuyo `DaoAuthenticationProvider` comprueba el rol en `postAuthenticationChecks` (después de la contraseña y del estado). Sin rol `ADMIN` lanza `NotAdminAccountException` → `?notAdmin=true`; cualquier otro fallo → `?error=true`. Así nunca existe una sesión de una cuenta sin `ADMIN`.
- `AdminSessionFilter` (instanciado con `new`, antes de `LogoutFilter`; no se aplica al login) recarga la cuenta **en cada petición** con `CustomUserDetailsService.loadById` (una sola consulta, `findWithAuthoritiesById`). Si no existe, está inactiva, no es `ADMIN` o su hash de contraseña difiere del guardado al entrar, invalida la sesión y redirige a `?expired=true` sin ejecutar la petición. Si vale, la petición usa los permisos vigentes. Depende de que `SecurityUser` conserve el hash en la sesión (no implementa `CredentialsContainer`).

### Cadena de la API

- `sessionCreationPolicy(STATELESS)`, `csrf` deshabilitado.
- **CORS** (`rest-cors`), solo en esta cadena (`.cors(...)` con el bean `restCorsConfigurationSource` de `CorsConfig`; las cadenas `@Order(2)` y `@Order(3)` no lo usan). Orígenes de la propiedad `app.cors.allowed-origins` (variable `CORS_ALLOWED_ORIGINS`; lista separada por comas, espacios recortados, `http://localhost:5173` por defecto en todos los perfiles; un `*` hace fallar el arranque). Métodos `GET`, `POST`, `PUT`, `PATCH`, `DELETE` y `OPTIONS`; headers `Authorization` y `Content-Type`; `Location` expuesto; sin credenciales. El `CorsFilter` de Spring Security corre antes de la autorización y del filtro JWT: el preflight de un origen permitido responde 200 sin token y los 401/403 llevan `Access-Control-Allow-Origin`. Un origen no permitido (preflight o petición real) recibe 403 sin esa cabecera; sin cabecera `Origin` (Postman, curl) nada cambia.
- Públicos: todo lo que esté bajo `/rest/public/**` (un solo `permitAll`), empezando por `POST /rest/public/auth/login`, `POST /rest/public/auth/register` y la lista `GET /rest/public/currencies`. Todo lo demás `authenticated()`; el permiso fino va con `@PreAuthorize` en cada método.
- `JwtAuthenticationFilter extends OncePerRequestFilter`, antes de `UsernamePasswordAuthenticationFilter`: lee `Authorization: Bearer <token>`, valida firma y expiración con `IJwtService`, recarga el usuario con `CustomUserDetailsService` (así una cuenta desactivada deja de funcionar aunque su token siga vigente) y pone un `SecurityUser` como principal. Si el token es inválido o vencido, el usuario ya no existe o la cuenta está inactiva, no autentica y deja seguir la petición (termina en 401); nunca lanza excepciones fuera del filtro. Se instancia con `new` dentro de la cadena `@Order(1)`, **no** como `@Bean` ni `@Component`: Spring Boot registra automáticamente todo bean `Filter` para todas las rutas, incluido el MVC.
- Token: HS256; claims `sub` (email), `accountId`, `name` (nombre completo), `authorities` (roles con `ROLE_` y permisos), `currency` (código de la moneda base, solo si la cuenta la tiene; `personal-edition`), `iat` y `exp`. Secreto en Base64 de al menos 256 bits en `app.jwt.secret` (en `application.properties` como `${JWT_SECRET:<clave de desarrollo>}`) y vigencia en `app.jwt.expiration-ms` (24 h por defecto).
- Login (`IAuthService`/`AuthServiceImpl`, como en el proyecto de ejemplo): carga el usuario con `CustomUserDetailsService`, compara la contraseña con `PasswordEncoder.matches` y verifica que la cuenta esté activa; si algo falla lanza `BadCredentialsException` con un mensaje único ("Credenciales inválidas."), sin revelar si el correo existe. No se usa `AuthenticationManager`. `RestExceptionHandler` convierte `AuthenticationException` en 401 con `ProblemDetail`. Respuesta: `TokenResponse(accessToken)`.
- Errores de seguridad, sin clases propias:
  - Sin autenticación: `.exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))`, clase que ya trae Spring. Responde 401 sin cuerpo.
  - Sin permiso: `@PreAuthorize` lanza `AccessDeniedException`, que atrapa `RestExceptionHandler` y responde 403 con `ProblemDetail` (igual que el proyecto de ejemplo).

### Autorización

`SecurityUser` copia como autoridades `ROLE_<rol>` y los nombres de los permisos. `@EnableMethodSecurity` ya está activo. El rol `ADMIN` no tiene los permisos de finanzas ni de ahorro, solo `CATALOG_ADMIN` para categorías globales y tipos de cuenta (`backend-admin-permissions`; `V2` ya trae este estado y `docs/migracion_permisos_admin.sql` queda como histórico para bases anteriores a Flyway). La matriz de permisos por endpoint está en [`conventions.md`](conventions.md#autorización). `/rest/me/**` (perfil propio) usa `isAuthenticated()` en vez de permisos: opera solo sobre la cuenta del token.

### Perfil propio y registro (`user-profile`)

Reutilizan los servicios del M1 sin duplicar lógica: `IAccessAccountService` (`registerStudentOrStaff`, `findById`, `updateProfile`, `changePassword`) e `IUserSettingsService.chooseCurrency`. Un correo ya registrado lanza `ConflictException` (409 en la API). El único autorregistro es el de la API (`mvc-admin-only`). `updateProfile` reemplaza nombre y foto (una foto nula o en blanco la quita) y nunca toca el correo, que es el `sub` del JWT. **Moneda base (`personal-edition`):** `user_settings.currency_code` se fija al registrarse o, si la cuenta recibió después acceso a las finanzas, una sola vez con `PUT /rest/me/settings`. Quitar el rol `USER` no borra las preferencias y asignarlo no las crea. Sin preferencias, `GET /rest/me` devuelve la moneda en `null` y los controladores financieros, anotados con `@RequiresBaseCurrency`, responden 409. La confirmación de contraseña la comprueba el controlador (`passwordsMatch()` del record), no el servicio.

### Cuenta inicial y salud (`prod-deploy`)

- `InitialAccountInitializer` (`SmartInitializingSingleton`, se ejecuta **antes** de abrir el puerto) llama a `IInitialAccountService.ensureInitialAccount` con `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_NAME` y `ADMIN_CURRENCY`. Solo si no existe ningún `ADMIN` (uno inactivo también cuenta) crea una cuenta con los roles `ADMIN` y `USER`. Nunca modifica una cuenta existente, ni siquiera si ya usa `ADMIN_EMAIL`, y los datos inválidos solo dejan un aviso.
- `GET /actuator/health` es el único endpoint de Actuator; responde solo `{"status":"UP"}` y **no** consulta la base, para que Neon pueda suspenderse.

### Pertenencia de datos

Toda entidad financiera pertenece a una `AccessAccount`, directa (`FinancialAccount`, `Category` propia, `Budget`, `Debt`, `SavingsPlan.owner`) o indirectamente (`Transaction` y `RecurringTransaction` vía su cuenta financiera; `DebtPayment` vía la deuda; aportes vía `PlanParticipant`). Los servicios reciben el `accessAccountId` del usuario autenticado y consultan con él (`findByIdAndAccessAccountId`, joins equivalentes). Un recurso ajeno se trata como inexistente: **404**. La búsqueda de la cuenta financiera propia y de la categoría visible vive en `OwnershipLookup`; la única excepción documentada es `PlanContributionServiceImpl.account`, que valida el id, usa su propio mensaje (`No se encontró la cuenta financiera.`) y exige la cuenta activa.

## Manejo de errores

| Handler | Alcance | Comportamiento |
|---------|---------|----------------|
| `MvcExceptionHandler` (`@ControllerAdvice`) | MVC | Redirige al Referer (ruta y query string) con `errorMessage` en flash. Limitado a `basePackages = "com.icesi.controller.mvc"`, así no captura las excepciones de la API. |
| `RestExceptionHandler` (`@RestControllerAdvice(basePackages = "com.icesi.controller.rest")`) | API | Responde `ProblemDetail` (RFC 9457) con la tabla de códigos de `conventions.md`. Las rutas inexistentes (404), el método no soportado (405) y el content-type no soportado (415) ocurren antes de elegir controlador y se dejan con la respuesta por defecto de Spring. |

## Datos calculados

| Dato | Fórmula | Dónde |
|------|---------|-------|
| Saldo de cuenta financiera | `initial_balance + SUM(ingresos) − SUM(gastos) − SUM(aportes activos)` | `IBalanceService.getBalance` → `AccountBalance` (`GET /rest/accounts/{id}/balance`), con `ITransactionRepository.sumSignedAmountByAccount` e `IPlanContributionRepository.sumActiveContributionsByAccount`. Es el único lugar de la fórmula. |
| Saldo consolidado | Suma de `currentBalance` de las cuentas **activas** (`A`) del usuario, con el detalle por cuenta ordenado por id | `IBalanceService.getConsolidatedBalance` → `ConsolidatedBalance` (`GET /rest/accounts/balance`); llama a `getBalance` por cuenta, sin repetir la fórmula. |
| Consumido de presupuesto | `SUM(transactions.amount)` de la categoría, del usuario, en el mes/año del presupuesto | `IBudgetService.getExecution` / `getExecutions` → `BudgetExecution` (`GET /rest/budgets/{id}/execution`, `GET /rest/budgets/execution`). |
| Saldo pendiente de deuda | `total_amount − SUM(debt_payments.amount)` | `IDebtService.getBalance` → `DebtBalance` (`GET /rest/debts/{id}/balance`). |
| Acumulado de plan / participante | `SUM(plan_contributions.amount WHERE status = 'A')` | `ISavingsPlanService.getProgress` → `PlanProgress` (`GET /rest/savings-plans/{planId}/progress`). |
| Resumen del mes (reportes) | Ingresos y gastos del mes en curso (`America/Bogota`) por tipo de categoría; `balance = ingresos − gastos`; presupuestos del mes vía `IBudgetService.getExecutions`; deudas pendientes con vencimiento ≤ hoy + 30 días (incluye vencidas) y saldo `total − abonos` | `IReportService.getMonthlySummary` → `MonthlySummary` (`GET /rest/reports/monthly-summary`). |
| Distribución de gastos por categoría | `SUM` de gastos por categoría en el mes; porcentaje `monto × 100 / total` con 2 decimales `HALF_UP`; orden por monto desc. y nombre | `IReportService.getExpenseDistribution` → `ExpenseDistribution` (`GET /rest/reports/expenses-by-category`). |
| Ingresos vs. gastos por mes | `SUM` por mes y tipo del año; 12 meses con 0 donde no hay datos; `balance = ingresos − gastos` | `IReportService.getIncomeExpenseComparison` → `IncomeExpenseComparison` (`GET /rest/reports/income-vs-expenses`). |
| Evolución del ahorro | Aportes activos propios (por membresía) por mes del año; acumulado = aportes previos al 1 de enero + suma mes a mes | `IReportService.getSavingsEvolution` → `SavingsEvolution` (`GET /rest/reports/savings-evolution`). |

Siempre con consultas agregadas en el repositorio (`COALESCE(SUM(...), 0)`), nunca cargando colecciones en Java.

M6 toma `ISavingsPlanRepository.findByIdForUpdate` antes de toda escritura de estado, membresía o aporte; cierre/archivo y aportes comparten ese bloqueo. La creación del plan y membresía accepted del propietario es atómica. Visibilidad completa requiere accepted; las consultas de aportes propios históricos no usan ese filtro. `sumActiveContributionsByAccount(financialAccountId)` filtra solo aportes A, también en planes C/R o membresías retiradas. M2 integra este contrato en `IBalanceService`; M6 no valida disponibilidad de fondos, así que el saldo puede quedar negativo. Las fechas usan America/Bogota, siempre vía `BusinessClock`.

## Estructura de carpetas

```
finanzas-personales/
├── AGENTS.md / CLAUDE.md          # Índice para agentes (CLAUDE.md importa AGENTS.md)
├── .claude/                       # SDD: memory, skills, specs, plan, tasks
├── docs/                          # modelo_datos.md (fuente de verdad del dominio), modelo_relacional.pdf
├── src/main/java/com/icesi/
│   ├── config/  controller/{mvc,rest}/  dto/{request,response}/  exception/  mapper/  model/
│   ├── repository/  repository/projection/   # proyecciones de consultas agregadas
│   ├── security/  service/  service/impl/  service/result/   # records de datos calculados
│   └── util/
├── src/main/resources/
│   ├── application.properties     # incluye app.jwt.secret y app.jwt.expiration-ms
│   ├── application-dev.properties, application-prod.properties
│   ├── db/migration/              # Flyway: esquema y catálogos (dev y prod)
│   ├── data.sql                   # Solo la demo de dev
│   ├── static/css/app.css
│   └── templates/                 # Thymeleaf (MVC)
├── src/test/java/com/icesi/
│   ├── mocks/                     # Unitarias de servicios (Mockito)
│   ├── mapper/                    # Unitarias de mappers
│   ├── repository/                # Integración de consultas propias, agregados y concurrencia (H2)
│   ├── postgres/                  # Perfil prod sobre PostgreSQL (Testcontainers); se omiten sin Docker
│   ├── controller/rest/           # Integración de controladores REST (MockMvc + JWT)
│   ├── security/                  # JWT, filtro, login; helpers TestAccounts, TestTokens y TestSecurityUsers (usuario autenticado con rol y permisos para MockMvc)
│   └── exception/  util/
└── src/test/postman/              # finanzas-personales.postman_collection.json (variables de colección)
```

## Despliegue

- **Producción (`prod-deploy`):** contenedor Docker en Render (plan gratis) y PostgreSQL 17 en Neon (conexión directa, sin pooler). `Dockerfile` en dos etapas, perfil `prod` fijado en la imagen, `JAVA_TOOL_OPTIONS` para 512 MB, `.dockerignore` por lista blanca. Detrás del proxy HTTPS se usa `server.forward-headers-strategy=framework`. Health check: `/finanzas-personales/actuator/health`. Pasos y variables en el README.
- Medido con 512 MB: pico de 357 MiB; con 0,1 CPU el arranque tarda unos 4 minutos.
- El WAR se llama `finanzas-personales.war` (define el context path) y también corre en Tomcat 11.
- Histórico (Taller 4): Tomcat 11 del laboratorio, `computacion@192.168.131.26`, puerto 8082, con perfil `dev` en `bin/setenv.sh`.

## Revisión M5/M6 — 2026-11-09

- M5: GET `/rest/debts/summary` requiere FINANCE_READ y devuelve totalOwed/totalReceivable netos de abonos, overdueDebts y upcomingDebts (hoy hasta30 días inclusive), siempre propios. Reutiliza UpcomingDebt y agregados SQL; lectura REPEATABLE_READ para totales/listas coherentes.
- M6: progreso conserva contrato previo y añade remainingAmount y monthlyRequired; participantes incluyen participantName. Cuota = restante/max(1,meses completos restantes), CEILING a2decimales; null si la fecha venció. Progreso con REPEATABLE_READ para metas/agregados consistentes.
- RF30: PATCH `/rest/savings-plans/{planId}/participants/me/withdraw` permite salida propia de miembro accepted en planA, idempotente mientras el plan esté activo. Propietario no se retira. Usa el mismo lock de plan que aportes y conserva historial/aportes y acceso de autor. La administración de terceros sigue exclusiva del propietario.
- Trazabilidad: `.claude/specs/review-debts-savings.md`, plan/tasks/report del mismo slug. Postman4/5 generado con script reproducible y validado con Newman por excepción autorizada el2026-11-09:310 requests/807 assertions sin fallos, generador4/4. No acredita exportación de workspace.

## Swagger M5/M6 completado — 2026-11-09

Los cinco controladores M5/M6 ya siguen el patrón Swagger del equipo:36 operaciones adicionales, cinco tags españoles y bearerAuth, sin exponer SecurityUser. El descriptor completo reúne93 operaciones (87 protegidas/6 públicas) y17tags. OpenApiDocsIntegrationTest mantiene su matriz y garantías ampliadas. Verificación de esta continuación: compilación -DskipTests y comprobación HTTP del descriptor/UI; no nueva ejecución de suites. Detalles en review-debts-savings-report T06.
