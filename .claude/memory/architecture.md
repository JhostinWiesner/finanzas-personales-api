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
- MapStruct 1.6.3 (`mapstruct`; `mapstruct-processor` y `lombok-mapstruct-binding` en `annotationProcessorPaths`) y jjwt 0.12.6 (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`). WAR con `<finalName>finanzas-personales</finalName>`. Verificar en el plan que `jjwt-jackson` no choque con Jackson 3 (alternativa: `jjwt-gson`).
- **(diferido, `rest-docs`)** `springdoc-openapi-starter-webmvc-ui` **3.x** (la 2.x no funciona con Boot 4). No está en el classpath hasta ese feature.
- Perfiles: `dev` por defecto (H2 en memoria, `create-drop`, carga `data.sql`); `prod` (PostgreSQL, `ddl-auto=update`, sin datos semilla).
- `server.servlet.context-path=/finanzas-personales`, `spring.jpa.open-in-view=true`.

## Capas y paquetes (base `com.icesi`)

| Paquete | Contenido | Estado |
|---------|-----------|--------|
| `model` | Entidades JPA de los 6 módulos. | Completo. No cambiar sin spec. |
| `repository` | `I<Entidad>Repository extends JpaRepository`; proyecciones de lectura en `repository/projection`. | M5/M6 tienen consultas de propiedad/visibilidad, sumas y bloqueo pesimista de deuda/plan; M2–M4 pendientes en esta base. |
| `service`, `service/impl` | `I<Entidad>Service` + `<Entidad>ServiceImpl`. Todas las reglas de negocio. `IAuthService` + `AuthServiceImpl` (login). | Módulo 1, login, servicios M5 de deudas/abonos y M6 de planes/participantes/aportes. |
| `service/result` | Valores calculados internos, sin DTOs de entrada ni entidades expuestas. | `DebtBalance`, `PlanProgress` y `ParticipantProgress`: saldos/avances calculados mediante agregados. |
| `controller/mvc` | `AuthController`, `HomeController`, `UserController`, `RoleController`, `PermissionController`. | Terminado (Taller 3). No tocar. |
| `controller/rest` | `<Entidad>RestController`; `AuthRestController` (`auth-jwt`). | M5: deudas/abonos; M6: planes, invitaciones/participantes y aportes implementados; demás features pendientes en esta base. |
| `dto` | `RegisterForm` (MVC). | Existente. |
| `dto/request`, `dto/response` | Records de la API; `LoginRequest` y `TokenResponse` (`auth-jwt`). | M5/M6 y auth-jwt implementados. |
| `mapper` | Mappers MapStruct. | M5/M6 implementados, sin relaciones de entrada ni datos sensibles de salida. |
| `security` | `SecurityUser`, `CustomUserDetailsService`; `IJwtService`, `JwtService`, `JwtAuthenticationFilter`. | Completo. |
| `config` | `WebSecurityConfig`; **(diferido)** CORS (cuando se integre React) y, en `rest-docs`, `OpenApiConfig`. | Parcial. |
| `exception` | `EntityNotFoundException`, `ValidationException`, `ConflictException`, `MvcExceptionHandler` (MVC), `RestExceptionHandler` (API). | Existente. |
| `util` | `PasswordPolicy`. | Existente. |

Responsabilidades:

- **Controlador REST:** recibe el request DTO validado (`@Valid`), toma el usuario de `@AuthenticationPrincipal SecurityUser`, llama al servicio, convierte con el mapper y arma el `ResponseEntity`. Sin reglas de negocio ni acceso a repositorios.
- **Servicio:** reglas de negocio, pertenencia de los datos, resolución de relaciones por id, transacciones. Trabaja con entidades; lanza las excepciones del paquete `exception`.
- **Repositorio:** consultas, incluidas las agregadas (`SUM`, `COALESCE`) para todo dato derivado.

## Seguridad

### Cadenas de seguridad (`WebSecurityConfig`)

| Orden | Matcher | Para qué | Estado |
|-------|---------|----------|--------|
| `@Order(1)` | `/rest/**` | API REST: stateless, sin CSRF, `/rest/public/**` público, filtro JWT, 401 sin cuerpo. | Existente (`auth-jwt`). |
| `@Order(2)` | `/mvc/**` | MVC: `formLogin` en `/mvc/auth/login` (parámetro `email`), logout POST, `/mvc/admin/**` → `ADMIN`. | Existente. No tocar. |
| `@Order(3)` | resto | Estáticos, `/`, `/error`, `/h2-console/**` → `permitAll`; lo demás `denyAll`. | Existente. **(diferido, `rest-docs`)** agregar `permitAll` para `/v3/api-docs/**`, `/swagger-ui/**` y `/swagger-ui.html`, que no están bajo `/rest`. |

### Cadena de la API

- `sessionCreationPolicy(STATELESS)`, `csrf` deshabilitado. CORS queda diferido (decisión: nada de React por ahora).
- Públicos: todo lo que esté bajo `/rest/public/**` (un solo `permitAll`), empezando por `POST /rest/public/auth/login` (y `register` si `auth-jwt` lo aprueba). Todo lo demás `authenticated()`; el permiso fino va con `@PreAuthorize` en cada método.
- `JwtAuthenticationFilter extends OncePerRequestFilter`, antes de `UsernamePasswordAuthenticationFilter`: lee `Authorization: Bearer <token>`, valida firma y expiración con `IJwtService`, recarga el usuario con `CustomUserDetailsService` (así una cuenta desactivada deja de funcionar aunque su token siga vigente) y pone un `SecurityUser` como principal. Si el token es inválido o vencido, el usuario ya no existe o la cuenta está inactiva, no autentica y deja seguir la petición (termina en 401); nunca lanza excepciones fuera del filtro. Se instancia con `new` dentro de la cadena `@Order(1)`, **no** como `@Bean` ni `@Component`: Spring Boot registra automáticamente todo bean `Filter` para todas las rutas, incluido el MVC.
- Token: HS256; claims `sub` (email), `accountId`, `name` (nombre completo), `authorities` (roles con `ROLE_` y permisos), `iat` y `exp`. Secreto en Base64 de al menos 256 bits en `app.jwt.secret` (en `application.properties` como `${JWT_SECRET:<clave de desarrollo>}`) y vigencia en `app.jwt.expiration-ms` (24 h por defecto).
- Login (`IAuthService`/`AuthServiceImpl`, como en el proyecto de ejemplo): carga el usuario con `CustomUserDetailsService`, compara la contraseña con `PasswordEncoder.matches` y verifica que la cuenta esté activa; si algo falla lanza `BadCredentialsException` con un mensaje único ("Credenciales inválidas."), sin revelar si el correo existe. No se usa `AuthenticationManager`. `RestExceptionHandler` convierte `AuthenticationException` en 401 con `ProblemDetail`. Respuesta: `TokenResponse(accessToken)`.
- Errores de seguridad, sin clases propias:
  - Sin autenticación: `.exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))`, clase que ya trae Spring. Responde 401 sin cuerpo.
  - Sin permiso: `@PreAuthorize` lanza `AccessDeniedException`, que atrapa `RestExceptionHandler` y responde 403 con `ProblemDetail` (igual que el proyecto de ejemplo).

### Autorización

`SecurityUser` copia como autoridades `ROLE_<rol>` y los nombres de los permisos. `@EnableMethodSecurity` ya está activo. La matriz de permisos por endpoint está en [`conventions.md`](conventions.md#autorización).

### Pertenencia de datos

Toda entidad financiera pertenece a una `AccessAccount`, directa (`FinancialAccount`, `Category` propia, `Budget`, `Debt`, `SavingsPlan.owner`) o indirectamente (`Transaction` y `RecurringTransaction` vía su cuenta financiera; `DebtPayment` vía la deuda; aportes vía `PlanParticipant`). Los servicios reciben el `accessAccountId` del usuario autenticado y consultan con él (`findByIdAndAccessAccountId`, joins equivalentes). Un recurso ajeno se trata como inexistente: **404**.

## Manejo de errores

| Handler | Alcance | Comportamiento |
|---------|---------|----------------|
| `MvcExceptionHandler` (`@ControllerAdvice`) | MVC | Redirige al Referer con `errorMessage` en flash. Limitado a `basePackages = "com.icesi.controller.mvc"`, así no captura las excepciones de la API. |
| `RestExceptionHandler` (`@RestControllerAdvice(basePackages = "com.icesi.controller.rest")`) | API | Responde `ProblemDetail` (RFC 9457) con la tabla de códigos de `conventions.md`. Las rutas inexistentes (404), el método no soportado (405) y el content-type no soportado (415) ocurren antes de elegir controlador y se dejan con la respuesta por defecto de Spring. |

## Datos calculados

| Dato | Fórmula | Dónde |
|------|---------|-------|
| Saldo de cuenta financiera | `initial_balance + SUM(ingresos) − SUM(gastos) − SUM(aportes activos)` | `IBalanceService` (feature `accounts-categories`), apoyado en una consulta de `ITransactionRepository` (`transactions`) y otra de `IPlanContributionRepository` (`savings-plans`). |
| Consumido de presupuesto | `SUM(transactions.amount)` de la categoría, del usuario, en el mes/año del presupuesto | `budgets` |
| Saldo pendiente de deuda | `total_amount − SUM(debt_payments.amount)` | `debts` |
| Acumulado de plan / participante | `SUM(plan_contributions.amount WHERE status = 'A')` | `savings-plans` |

Siempre con consultas agregadas en el repositorio (`COALESCE(SUM(...), 0)`), nunca cargando colecciones en Java.

M6 toma `ISavingsPlanRepository.findByIdForUpdate` antes de toda escritura de estado, membresía o aporte; cierre/archivo y aportes comparten ese bloqueo. La creación del plan y membresía accepted del propietario es atómica. Visibilidad completa requiere accepted; las consultas de aportes propios históricos no usan ese filtro. `sumActiveContributionsByAccount(financialAccountId)` filtra solo aportes A, también en planes C/R o membresías retiradas. M2 aún debe integrar este contrato: M6 no valida disponibilidad de fondos. Las fechas usan America/Bogota.

## Estructura de carpetas

```
finanzas-personales/
├── AGENTS.md / CLAUDE.md          # Índice para agentes (CLAUDE.md importa AGENTS.md)
├── .claude/                       # SDD: memory, skills, specs, plan, tasks
├── docs/                          # modelo_datos.md (fuente de verdad del dominio), modelo_relacional.pdf
├── src/main/java/com/icesi/
│   ├── config/  controller/{mvc,rest}/  dto/{request,response}/  exception/
│   ├── mapper/  model/  repository/  security/  service/{impl}/  util/
├── src/main/resources/
│   ├── application.properties, application-dev.properties, application-prod.properties
│   ├── data.sql                   # Semilla de dev
│   ├── static/css/app.css
│   └── templates/                 # Thymeleaf (MVC)
└── src/test/java/com/icesi/
    ├── mocks/                     # Pruebas unitarias de servicios (Mockito)
    ├── exception/  security/  util/
└── src/test/postman/              # colección de Postman (variables de colección)
```

## Despliegue

- Tomcat **11** (Servlet 6.1; el 10.1 no sirve para Boot 4) en `computacion@192.168.131.26`, puerto **8082**.
- El WAR debe llamarse `finanzas-personales.war` (define el context path): `<finalName>finanzas-personales</finalName>` en el `pom.xml` **(objetivo)**.
- Perfil `dev` vía `bin/setenv.sh`: `JAVA_OPTS="$JAVA_OPTS -Dspring.profiles.active=dev"`. H2 pierde los datos al reiniciar Tomcat.
- URL base de la API desplegada: `http://192.168.131.26:8082/finanzas-personales/rest`.
