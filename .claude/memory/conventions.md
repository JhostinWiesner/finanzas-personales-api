# Convenciones

## Idioma

- Código, nombres de clases, métodos, variables, tablas, commits y logs: **inglés**.
- Mensajes al usuario (excepciones, validaciones, `ProblemDetail.detail`), `@DisplayName` de pruebas, specs, planes y tareas: **español con tildes**.

## Código Java

- Inyección por constructor con `@RequiredArgsConstructor` y campos `private final`. Nunca `@Autowired` en campos.
- Servicios: interfaz `I<Entidad>Service` en `service` e implementación `<Entidad>ServiceImpl` en `service/impl`, anotada con `@Service`, `@RequiredArgsConstructor` y `@Transactional(readOnly = true)` a nivel de clase; los métodos que escriben llevan `@Transactional`. Patrón de referencia: `FinancialAccountTypeServiceImpl`.
- Repositorios: `I<Entidad>Repository extends JpaRepository<Entidad, Id>`. Consultas derivadas cuando sean legibles; `@Query` JPQL para agregados y joins.
- Los servicios trabajan con entidades, no con DTOs. Las relaciones llegan como ids y el servicio las resuelve y valida su pertenencia.
- Cuenta propia, categoría visible e id positivo: no se copian en cada servicio. Se usan `OwnershipLookup.ownFinancialAccount(accessAccountId, id)` y `OwnershipLookup.visibleCategory(accessAccountId, id)` (404 con los mensajes de siempre) y `IdPolicy.requirePositive(id)` (400). Excepción documentada: `PlanContributionServiceImpl.account`. En las pruebas unitarias el servicio se construye a mano con `new OwnershipLookup(<repositorio de cuentas>, <repositorio de categorías>)`: `@InjectMocks` no inyecta el componente.
- Firma típica de un servicio con pertenencia: el primer parámetro es el `accessAccountId` del usuario autenticado.
  ```java
  FinancialAccount findById(Long accessAccountId, Long id);
  FinancialAccount create(Long accessAccountId, FinancialAccount account, Long accountTypeId);
  ```
- Fecha actual: ningún servicio llama a `LocalDate.now`, `YearMonth.now`, `Instant.now` ni `ZoneId.of`. Se inyecta `BusinessClock` y se usa `clock.today()` o `clock.currentMonth()` (zona fija `America/Bogota`). `NoDirectClockUsageTest` falla si `service/` vuelve a leer la hora del sistema.
- Montos: `BigDecimal`, escala 2, siempre positivos. Comparar con `compareTo`, nunca con `equals`. El signo lo da `Category.type`.
- Datos derivados (saldos, consumidos, avances): solo con consultas agregadas en el repositorio (`COALESCE(SUM(...), 0)`). El saldo de una cuenta se pide siempre a `IBalanceService`; no se reimplementa la fórmula.
- Entidades: ya existen y usan Lombok (`@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode(of = "id")`). No cambies columnas, tablas ni restricciones sin una spec aprobada. No pongas en `null` las colecciones `@Builder.Default`.
- No asignes a mano el id de una entidad con `@MapsId` (`UserSettings`): provoca `AssertionFailure: null identifier`.

### Códigos de estado del dominio

La API expone los mismos códigos que el modelo; cada spec los documenta (y Swagger, con `@Schema(allowableValues = ...)` cuando documente un campo con valores cerrados).

| Campo | Valores |
|-------|---------|
| `Category.type` | `I` ingreso, `G` gasto |
| `FinancialAccount.status` | `A` activa, `R` archivada |
| `RecurringTransaction.frequency` | `S` semanal, `Q` quincenal, `M` mensual, `T` trimestral, `SM` semestral, `A` anual |
| `RecurringTransaction.status` | `A` activo, `S` suspendido, `B` descontinuado |
| `Debt.type` | `D` yo debo, `A` me deben |
| `Debt.status` | `P` pendiente, `C` cerrada |
| `SavingsPlan.shared` | `S` / `N` |
| `SavingsPlan.status` | `A` activo, `C` cerrado, `R` archivado |
| `PlanParticipant.status` | `invited`, `accepted`, `rejected`, `withdrawn` |
| `PlanContribution.status` | `A` activo, `R` retirado |

## Base de datos y migraciones (`prod-deploy`)

- Todo cambio de esquema o de catálogo es una migración **nueva** en `src/main/resources/db/migration` (`V3__...`). Nunca se edita una que `prod` ya aplicó. El cambio de entidad y su migración van en el mismo commit: `ddl-auto=validate` detiene el arranque si no coinciden.
- SQL válido a la vez en PostgreSQL y en H2 (`MODE=PostgreSQL`), con nombres explícitos en restricciones e índices.
- Los catálogos van en migraciones, nunca en `data.sql`, que es solo la demo de `dev`.
- Las consultas nuevas de un repositorio se ejecutan solas en `PostgresRepositoryQueriesTest`; si usan un tipo de parámetro nuevo, hay que agregar su valor de muestra. Correr la suite con Docker encendido antes de dar por buena una consulta o una migración.

## API REST

### Rutas

- Prefijo `/rest`, sin versión (como el proyecto de ejemplo). Recursos en inglés, plural y kebab-case.
- Lo público va bajo `/rest/public/**`; la cadena tiene un solo `permitAll` para ese prefijo.
- Sub-recursos anidados cuando la entidad no existe sin su padre.

| Feature | Rutas base |
|---------|-----------|
| `auth-jwt` | `/rest/public/auth/login` |
| `user-profile` | `/rest/public/auth/register`, `/rest/public/currencies`, `/rest/me`, `/rest/me/settings`, `/rest/me/password` |
| `accounts-categories` | `/rest/account-types`, `/rest/accounts`, `/rest/accounts/{id}/balance`, `/rest/categories` |
| `review-accounts` | `/rest/accounts/balance` (consolidado). Sus rutas de catálogos (`/rest/public/currencies/{code}`, `/rest/public/academic-programs/{id}`, `/rest/currencies`, `/rest/academic-programs`) las elimina `personal-edition` |
| `transactions` | `/rest/transactions`, `/rest/recurring-transactions`, `/rest/recurring-transactions/{id}/confirm` |
| `budgets` | `/rest/budgets`, `/rest/budgets/{id}/execution`, `/rest/budgets/execution`, `/rest/budgets/suggestions`, `/rest/budgets/suggestions/confirm` |
| `debts` | `/rest/debts`, `/rest/debts/{debtId}/payments` |
| `savings-plans` | `/rest/savings-plans`, `/rest/savings-plans/{planId}/participants`, `/rest/savings-plans/{planId}/contributions` |
| `reports` | `/rest/reports/monthly-summary`, `/rest/reports/expenses-by-category`, `/rest/reports/income-vs-expenses`, `/rest/reports/savings-evolution` |

La spec de cada feature puede agregar rutas de acción, pero siempre bajo su ruta base.

### Verbos y códigos de éxito

| Operación | Verbo y ruta | Éxito |
|-----------|--------------|-------|
| Get all | `GET /recursos` | `200` + lista (o página, ver abajo) |
| Get by id | `GET /recursos/{id}` | `200` |
| Create | `POST /recursos` | `201` + header `Location` + cuerpo creado |
| Update | `PUT /recursos/{id}` (reemplazo de los campos editables) | `200` + cuerpo actualizado |
| Delete by id | `DELETE /recursos/{id}` | `204` sin cuerpo |
| Acción de negocio | `POST` o `PATCH /recursos/{id}/<accion>` | `200` (o `201` si crea un recurso) |

- Filtros como query params (`GET /transactions?accountId=1&from=2026-10-01&to=2026-10-31`).
- Paginación **solo donde el enunciado la pide**: el listado de movimientos (`GET /rest/transactions`, RF15) es paginado, filtrable por rango de fechas, tipo (`I`/`G`), categoría y cuenta, y ordenable por fecha o monto.
  - El controlador recibe `Pageable` (`?page=0&size=20&sort=date,desc` o `sort=amount,asc`) y devuelve `Page<TransactionResponse>` (con `page.map(mapper::entityToDto)`).
  - La serialización se fija con `@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)` en una clase de `config`, para que el JSON tenga la forma estable `{ "content": [...], "page": { "size", "number", "totalElements", "totalPages" } }`.
  - Solo se permite ordenar por `date` y `amount`; otro campo responde 400.
  - Tamaño de página: 20 por defecto y 100 como máximo; sin `sort`, el orden es `date,desc`. Un `size` mayor que 100 se ajusta a 100, uno menor que 1 a 20 y una `page` negativa a 0, sin error (spec `review-transactions-budgets`, C-01 y C-05).
  - Los demás listados devuelven `List` y se filtran con query params (como el proyecto de ejemplo).
- Delete físico por defecto. Si la entidad tiene dependientes, `409`. Si la spec define borrado lógico (aportes: `status = 'R'`; cuentas: archivar), el `DELETE` hace eso y la spec lo dice.

### JSON

- Propiedades en camelCase. Fechas ISO `yyyy-MM-dd`. Montos como número JSON con 2 decimales.
- Relaciones en requests: solo el id (`financialAccountId`, `categoryId`). En responses: id + datos mínimos para pintar (`categoryId`, `categoryName`, `categoryType`), aplanados con MapStruct.
- Nunca se recibe `accessAccountId`, `ownerId` ni nada que identifique al usuario: sale del token.

### Errores

`RestExceptionHandler` responde `ProblemDetail` (RFC 9457, `Content-Type: application/problem+json`). Es un `@RestControllerAdvice` simple con un `@ExceptionHandler` por excepción, como el `RestExceptionHandler` del proyecto de ejemplo, pero devolviendo `ProblemDetail` en vez de un `Map`:

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "La solicitud tiene campos inválidos.",
  "instance": "/finanzas-personales/rest/transactions",
  "errors": { "amount": "El monto debe ser mayor que cero." }
}
```

| Situación | Excepción | HTTP |
|-----------|-----------|------|
| Body inválido (Bean Validation) | `MethodArgumentNotValidException` | 400 + `errors` por campo |
| JSON mal formado o tipo incorrecto | `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException` | 400 |
| Regla de negocio violada | `ValidationException` | 400 |
| Sin token, token inválido o vencido | `HttpStatusEntryPoint` en la cadena | 401 sin cuerpo |
| Sin el permiso requerido | `AccessDeniedException` (de `@PreAuthorize`) | 403 |
| No existe **o no es del usuario** | `EntityNotFoundException` | 404 |
| Duplicado o con dependientes | `ConflictException`, `DataIntegrityViolationException` | 409 |
| No controlado | `Exception` | 500 con mensaje genérico (sin stack trace) |

Las rutas inexistentes (404), el método no soportado (405) y el content-type no soportado (415) no se personalizan: quedan con la respuesta por defecto de Spring.

### Autorización

`@PreAuthorize` en **cada** método de controlador, con los permisos del catálogo (`db/migration`). No se crean permisos nuevos sin una spec; el único agregado después del M1 es `CATALOG_ADMIN` (`backend-admin-permissions`).

El rol `ADMIN` **no** tiene `FINANCE_READ`, `FINANCE_WRITE` ni `SAVINGS_MANAGE` (`backend-admin-permissions`): solo `USER` los tiene, y un ADMIN que conserva el rol `USER` los hereda. `CATALOG_ADMIN` habilita únicamente leer categorías y tipos de cuenta y escribir categorías globales.

| Recurso | Lectura | Escritura |
|---------|---------|-----------|
| `account-types` (catálogo) | `FINANCE_READ` o `CATALOG_ADMIN` | `hasRole('ADMIN')` |
| `categories` globales | `FINANCE_READ` o `CATALOG_ADMIN` | `FINANCE_WRITE` o `CATALOG_ADMIN` en el controlador, y rol ADMIN en el servicio |
| `categories` propias | `FINANCE_READ` o `CATALOG_ADMIN` | `FINANCE_WRITE` (el servicio responde 403 a quien solo tiene `CATALOG_ADMIN`) |
| `accounts`, `transactions`, `recurring-transactions`, `budgets`, `debts` | `FINANCE_READ` | `FINANCE_WRITE` |
| `savings-plans` y sub-recursos | `SAVINGS_MANAGE` | `SAVINGS_MANAGE` |
| `reports` | `FINANCE_READ` | — |
| `accounts/balance` (saldo consolidado) | `FINANCE_READ` | — |
| `currencies` (lista calculada, sin tabla) | público en `/rest/public/currencies` | — |
| `/rest/me/**` (perfil propio) | `isAuthenticated()` | `isAuthenticated()` |

`/rest/me/**` es la excepción a «los permisos existentes»: opera solo sobre la cuenta del token, así que basta estar autenticado (lo mismo para USER y ADMIN).

Las reglas de propietario (por ejemplo, solo el dueño del plan cierra el plan) van en el servicio, no en `@PreAuthorize`.

**Moneda pendiente (`personal-edition`).** Una cuenta sin moneda base, tenga el rol que tenga, recibe `409` en cuentas, movimientos, recurrentes, presupuestos, deudas, planes de ahorro y reportes, después de las comprobaciones de `401` y `403`. `/rest/me/**`, categorías, tipos de cuenta y `/rest/public/**` no se bloquean. Un controlador financiero nuevo se anota con `@RequiresBaseCurrency` (lo exige `BaseCurrencyCoverageTest`); `OpenApiConfig` documenta ese `409` en Swagger, sin repetirlo en cada método. Puede elegir la moneda quien tenga el rol `USER` o alguno de `FINANCE_READ`, `FINANCE_WRITE` o `SAVINGS_MANAGE`.

**Categorías globales (M2).** `categories` entra por `FINANCE_WRITE` o `CATALOG_ADMIN` y la distinción global/propia se aplica en el servicio, porque una cuenta puede tener los roles ADMIN y USER a la vez (el filtro JWT carga los roles de la base en cada petición). `POST /rest/categories` recibe `global` (por defecto `false`); `global: true` exige ADMIN y, si no lo es, el servicio lanza `AccessDeniedException` (403); una categoría propia (crear, editar o borrar) exige la autoridad `FINANCE_WRITE`, y si falta responde 403. El controlador calcula `admin` buscando `ROLE_ADMIN` y `financeWriter` buscando `FINANCE_WRITE` en las autoridades y los pasa al servicio. Un USER sobre una global recibe 403; una categoría propia de otro usuario es siempre 404, también para un ADMIN. Como la restricción única no cubre `NULL`, el nombre único entre globales se valida en el servicio (sin distinguir mayúsculas).

## DTOs

- Java `record` en `dto/request` y `dto/response`.
- Nombres: `<Entidad>Request` para crear y actualizar; `<Entidad>UpdateRequest` solo si los campos editables difieren. `<Entidad>Response` para salidas. Acciones: `<Accion>Request` (`ConfirmRecurringRequest`).
- Validaciones en el request con mensajes en español: `@NotNull`, `@NotBlank`, `@Positive`, `@Digits(integer = 12, fraction = 2)`, `@Size`, `@Pattern` para los códigos de estado.
- Los responses nunca incluyen contraseñas, hashes ni entidades anidadas completas.

## Mappers (MapStruct)

- Paquete `mapper`, interfaz `<Entidad>Mapper` con `@Mapper(componentModel = "spring")`, como en el proyecto de ejemplo.
- Solo los dos métodos que exige el taller (con estos nombres, aunque el ejemplo use `toResponse`/`toEntity`):
  ```java
  <Entidad>Response entityToDto(<Entidad> entity);
  <Entidad> dtoToEntity(<Entidad>Request dto);
  ```
- Las listas se convierten en el controlador: `.stream().map(mapper::entityToDto).toList()`.
- Para actualizar, el controlador pasa `mapper.dtoToEntity(request)` al servicio, y el servicio copia los campos editables sobre la entidad existente.
- En `dtoToEntity` se ignoran explícitamente (`@Mapping(target = ..., ignore = true)`) el `id`, el propietario, las relaciones y las colecciones: los resuelve el servicio.
- Sin lógica de negocio en los mappers.
- **Datos calculados** (saldo, consumido, avance, reportes): no son entidades. La consulta agregada vive en el repositorio (con una proyección de `repository/projection` si devuelve varias columnas) y el servicio devuelve un `record` de `service/result` (`DebtBalance`, `PlanProgress`, `MonthlySummary`). Los servicios nunca devuelven DTOs de la API.
- Para pasar ese record a su `<Dato>Response` hay dos formas válidas:
  - **Respuesta plana** (pocos campos): el controlador construye el response a mano, como `DebtBalanceResponse`.
  - **Respuesta con listas o records anidados**: un mapper MapStruct del módulo con métodos `toResponse(<Resultado>)`, como `ReportMapper`. El nombre `toResponse` distingue estos métodos de `entityToDto`, que se reserva para entidades.

## Swagger (springdoc)

springdoc 3.2.0 (`springdoc-openapi-starter-webmvc-ui`; la línea 3.0.x es para Boot 4.0). Solo se documentan los controladores de `com.icesi.controller.rest` y las rutas `/rest/**`; el MVC no aparece. UI: `/finanzas-personales/swagger-ui.html`. Descriptor JSON: `/finanzas-personales/v3/api-docs`. Ambos son públicos (regla en la cadena `@Order(3)`) y `OpenApiConfig` define la información de la API, el esquema `bearerAuth` y el personalizador de `ProblemDetail`.

Cada controlador y cada método se anotan así:

- **Controlador:** `@Tag(name, description)` en español. `@SecurityRequirement(name = "bearerAuth")` solo si es protegido; no se pone en lo que cuelga de `/rest/public/**`. Sin ese requisito, la interfaz no envía el token en las llamadas de ese controlador.
- **Método:** `@Operation(summary = "...")` en español y un `@ApiResponse` por **cada** código que puede devolver (el de éxito y los de error según la matriz de autorización y la tabla de errores de este documento). Un `{id}` numérico agrega `400` (id que no es un número). El `500` no se repite por método.
- **Éxitos:** `200` no necesita `content` (springdoc toma el esquema del tipo de retorno). Los demás éxitos con cuerpo (`201`) declaran `content = @Content(schema = @Schema(implementation = XResponse.class))`; el `204` no lleva cuerpo.
- **Errores:** **no declarar `content`** en `400`, `403`, `404`, `409` ni `500`. Springdoc los rellena con el esquema del éxito, y `OpenApiConfig` los reemplaza por `application/problem+json` con el esquema `ProblemDetail`. El `401` de un endpoint protegido no tiene cuerpo (lo responde el punto de entrada de seguridad) y el personalizador le quita el contenido generado; si un `401` sí responde `ProblemDetail` (el login), declara `content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class))`.
- **Paginación:** el parámetro `Pageable` se anota con `@ParameterObject` (`org.springdoc.core.annotations.ParameterObject`), para que la interfaz muestre `page`, `size` y `sort` y no un objeto. Lo necesita el listado de movimientos (RF15).
- **Parámetros internos:** `@AuthenticationPrincipal` lo ignora springdoc; si otro parámetro interno aparece en el descriptor, se oculta con `@Parameter(hidden = true)`.
- **Verificación:** `OpenApiDocsIntegrationTest` (`src/test/java/com/icesi/config/`) tiene una tabla con las operaciones anotadas (verbo, ruta, si es protegida y el conjunto exacto de códigos). Quien anote un controlador agrega sus filas y ajusta los totales de `documentedOperationsAreAllThoseOfTheAnnotatedControllers` y la lista de etiquetas.

Ejemplo (tomado de `AccountTypeRestController`):

```java
@Tag(name = "Tipos de cuenta", description = "Catálogo de tipos de cuenta financiera; lectura con FINANCE_READ o CATALOG_ADMIN y escritura solo ADMIN")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/rest/account-types")
@RequiredArgsConstructor
public class AccountTypeRestController {
    // ...

    @Operation(summary = "Crear un tipo de cuenta (solo ADMIN)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Tipo de cuenta creado", content = @Content(schema = @Schema(implementation = AccountTypeResponse.class))),
            @ApiResponse(responseCode = "400", description = "Nombre vacío o de más de 50 caracteres"),
            @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido"),
            @ApiResponse(responseCode = "403", description = "No es ADMIN"),
            @ApiResponse(responseCode = "409", description = "Ya existe un tipo con ese nombre (sin distinguir mayúsculas)")
    })
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AccountTypeResponse> create(@Valid @RequestBody AccountTypeRequest request) {
        // ...
    }
}
```

## MVC (Thymeleaf)

- GET devuelve la plantilla; todo POST redirige (PRG) con flash `successMessage` o `errorMessage`. El GET de un formulario y su POST tienen URLs distintas: `GET /new` + `POST /` y `GET /{id}/edit` + `POST /{id}`.
- Formularios con `th:action` (token CSRF), `th:object`/`th:field` y las plantillas con `fragments/layout`. `@PreAuthorize` con el permiso del recurso (`USER_READ` para leer, `USER_WRITE` para escribir) bajo `/mvc/admin/**`.
- Los errores de negocio los atiende `MvcExceptionHandler`, que vuelve al Referer **con su query string**; un listado con filtros los reenvía como parámetros (solo los no vacíos) para conservarlos.
- Las pruebas de controlador MVC usan MockMvc con `.with(user(new SecurityUser(cuentaPersistida)))` y `csrf()` en los POST. Desde `mvc-admin-only` el panel revisa la cuenta en cada petición, así que un usuario ficticio (`TestSecurityUsers`, que sigue sirviendo para la API) pierde la sesión.

## Pruebas

- Unitarias con JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`, `@Mock`, `@InjectMocks`) en `src/test/java/com/icesi/mocks/<Entidad>ServiceImplTest.java`. Patrón de referencia: `FinancialAccountTypeServiceImplTest`.
- `@DisplayName` en español a nivel de clase y de método, citando la regla o el criterio cuando aplique: `"RN-03: rechaza un abono mayor al saldo pendiente"`.
- Cada regla de negocio de la spec tiene como mínimo una prueba del caso válido y una del inválido, y cada método público del servicio tiene pruebas de su camino feliz y de sus excepciones (incluido el 404 por recurso ajeno).
- Pruebas de repositorio para consultas propias (agregados, filtros, bloqueos) en `src/test/java/com/icesi/repository/`, sobre H2; y de mappers en `src/test/java/com/icesi/mapper/`.
- Pruebas de controlador en `src/test/java/com/icesi/controller/rest/`; usar los helpers `TestAccounts` y `TestTokens` de `src/test/java/com/icesi/security/`. Opcionales: `@SpringBootTest @AutoConfigureMockMvc` con MockMvc, autenticando con un JWT real generado por `JwtService` (como `ExerciseRestControllerTest` del proyecto de ejemplo) o con `.with(user(new SecurityUser(...)))`; **no** `@WithMockUser`.
- Contextos de Spring en las pruebas de controlador REST: Spring crea un contexto por configuración distinta. Las pruebas con servicios simulados extienden `RestControllerMockTestBase` (`@SpringBootTest` + `@AutoConfigureMockMvc` + un único `@MockitoBean(types = {...})`) y piden el mock con `@Autowired`; no declaran `@MockitoBean` propios ni propiedades, perfiles o `@Import` (cada diferencia arranca otro contexto). Un servicio nuevo a simular se agrega a `types` de la base. Las pruebas con servicios reales usan solo `@SpringBootTest` + `@AutoConfigureMockMvc` para compartir el contexto. Los mocks se configuran dentro de cada prueba o de un `@BeforeEach`, nunca en `@BeforeAll` ni en campos estáticos (se reinician tras cada prueba).
- Hora en las pruebas: en las unitarias de servicio se declara `@Spy private BusinessClock clock = new BusinessClock(Clock.fixed(Instant.parse("2026-03-15T03:00:00Z"), ZoneOffset.UTC));` (22:00 del 14 de marzo en Bogotá, con UTC ya en el día siguiente) y `@InjectMocks` la inyecta; para otro instante se construye el servicio a mano con otro `BusinessClock`. Los `@DataJpaTest` que importan un servicio añaden `BusinessClock` y `ClockConfig` al `@Import`. Las pruebas de integración usan `BusinessClock.ZONE`, nunca la zona del servidor.
- Prohibido `@Disabled` o borrar pruebas para pasar el build.

## Postman

Igual que `exercise-rest.postman_collection.json` del proyecto de ejemplo:

- Una sola colección `Finanzas Personales API` en `src/test/postman/finanzas-personales.postman_collection.json`.
- **Variables de colección** (no environments aparte): `baseUrl` (`http://localhost:8080/finanzas-personales`), `adminEmail`, `adminPassword`, `userEmail`, `userPassword`, `tokenAdmin`, `tokenUser` y un id por recurso creado (`accountId`, `categoryId`, `transactionId`, ...). Las rutas se escriben completas: `{{baseUrl}}/rest/accounts`.
- Cada request lleva su header `Authorization: Bearer {{tokenUser}}` (o `{{tokenAdmin}}`).
- Carpetas en orden de módulo, numeradas y en español: `0 - Login`, `1 - Cuentas y categorías`, `2 - Movimientos`, `3 - Presupuestos`, `4 - Deudas`, `5 - Planes de ahorro`, `6 - Reportes`, `7 - Perfil`. Cada una con `Casos felices` y `Casos de error`.
- **Todos los logins van en `0 - Login`** (admin, usuario, usuario sin permisos), que guarda `tokenAdmin`, `tokenUser` y `tokenNoPermissions`. Ninguna carpeta de módulo hace login (única excepción: `7 - Perfil` inicia sesión con la cuenta de prueba que ella misma registra, guardando `tokenProfile`) ni depende de variables que cree otra carpeta de módulo: cada una calcula sus fechas en su propio pre-request y crea lo que necesita.
- Los pasos que no son el caso probado se rotulan: `Preparar: ...` (crea datos para un caso), `Verificar: ...` (comprueba un efecto) y `Limpieza: ...` (borra lo creado).
- Variables: los ids que crea una carpeta llevan el prefijo de su módulo si el nombre podría repetirse en otra (`accTransactionId` en cuentas, `transactionId` en movimientos). Los ids de `data.sql` son variables con prefijo `seed` (`seedUserAccountId`, `seedGlobalCategoryId`, `seedExpenseCategoryId`, `seedIncomeCategoryId`, `seedAccountTypeId`) o sufijo `OtroUsuario` (`accountIdOtroUsuario`, `recurringIdOtroUsuario`); no se escriben ids a mano en URLs ni bodies.
- Cada request tiene un script post-response con al menos un `pm.test` del código HTTP y del cuerpo; los ids creados se guardan con `pm.collectionVariables.set`. Los recursos creados se eliminan al final de su carpeta. La colección completa debe pasar en el Collection Runner de principio a fin, sobre una base recién iniciada (`dev`).
- Casos de error mínimos por feature: 400 (validación), 401/403 (sin token), 403 (sin permiso), 404 (inexistente o de otro usuario). Para «de otro usuario» se usa `tokenMateo` (usuario semilla `mateo.rios@example.com`): el ADMIN no sirve, porque no tiene permisos de finanzas.
- Trabajo en equipo: workspace compartido de Postman, una carpeta por responsable; nadie edita a mano el JSON exportado.
- Excepción autorizada por Juan José el 2026-11-09 para M5/M6: generar sus carpetas con un script y validar la colección completa con Newman (aquel generador ya no está en el repositorio). `personal-edition` modificó la colección con `src/test/postman/apply-personal-edition.cjs`, idempotente. Ninguna de las dos equivale a exportar desde un workspace; registrar resultados y comandos en el informe.

## Git

- Ramas: `feature/rest-<slug>` desde `develop`. PR hacia `develop`, revisado por otro integrante. Nunca directo a `main`.
- Conventional Commits en inglés, un commit por tarea, con su id: `feat(debts): add debt payment service (debts T03)`.
- `./mvnw clean test` en verde antes de cada commit.
- Los agentes no hacen `git push`, no abren PR y no fusionan: eso lo hace la persona.
