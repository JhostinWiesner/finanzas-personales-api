# Convenciones

## Idioma

- Código, nombres de clases, métodos, variables, tablas, commits y logs: **inglés**.
- Mensajes al usuario (excepciones, validaciones, `ProblemDetail.detail`), `@DisplayName` de pruebas, specs, planes y tareas: **español con tildes**.

## Código Java

- Inyección por constructor con `@RequiredArgsConstructor` y campos `private final`. Nunca `@Autowired` en campos.
- Servicios: interfaz `I<Entidad>Service` en `service` e implementación `<Entidad>ServiceImpl` en `service/impl`, anotada con `@Service`, `@RequiredArgsConstructor` y `@Transactional(readOnly = true)` a nivel de clase; los métodos que escriben llevan `@Transactional`. Patrón de referencia: `CurrencyServiceImpl`.
- Repositorios: `I<Entidad>Repository extends JpaRepository<Entidad, Id>`. Consultas derivadas cuando sean legibles; `@Query` JPQL para agregados y joins.
- Los servicios trabajan con entidades, no con DTOs. Las relaciones llegan como ids y el servicio las resuelve y valida su pertenencia.
- Firma típica de un servicio con pertenencia: el primer parámetro es el `accessAccountId` del usuario autenticado.
  ```java
  FinancialAccount findById(Long accessAccountId, Long id);
  FinancialAccount create(Long accessAccountId, FinancialAccount account, Long accountTypeId);
  ```
- Montos: `BigDecimal`, escala 2, siempre positivos. Comparar con `compareTo`, nunca con `equals`. El signo lo da `Category.type`.
- Datos derivados (saldos, consumidos, avances): solo con consultas agregadas en el repositorio (`COALESCE(SUM(...), 0)`). El saldo de una cuenta se pide siempre a `IBalanceService`; no se reimplementa la fórmula.
- Entidades: ya existen y usan Lombok (`@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode(of = "id")`). No cambies columnas, tablas ni restricciones sin una spec aprobada. No pongas en `null` las colecciones `@Builder.Default`.
- No asignes a mano el id de una entidad con `@MapsId` (`UserSettings`): provoca `AssertionFailure: null identifier`.

### Códigos de estado del dominio

La API expone los mismos códigos que el modelo; cada spec los documenta (y Swagger, cuando llegue `rest-docs`, con `@Schema(allowableValues = ...)`).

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

## API REST

### Rutas

- Prefijo `/rest/v1`. Recursos en inglés, plural y kebab-case.
- Sub-recursos anidados cuando la entidad no existe sin su padre.

| Feature | Rutas base |
|---------|-----------|
| `auth-jwt` | `/rest/v1/auth/login`, `/rest/v1/auth/me` |
| `accounts-categories` | `/rest/v1/account-types`, `/rest/v1/accounts`, `/rest/v1/accounts/{id}/balance`, `/rest/v1/categories` |
| `transactions` | `/rest/v1/transactions`, `/rest/v1/recurring-transactions`, `/rest/v1/recurring-transactions/{id}/confirm` |
| `budgets` | `/rest/v1/budgets`, `/rest/v1/budgets/{id}/execution` |
| `debts` | `/rest/v1/debts`, `/rest/v1/debts/{debtId}/payments` |
| `savings-plans` | `/rest/v1/savings-plans`, `/rest/v1/savings-plans/{planId}/participants`, `/rest/v1/savings-plans/{planId}/contributions` |
| `reports` | `/rest/v1/reports/...` |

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
- Paginación solo donde el volumen lo justifique (movimientos): `Pageable` con `page`, `size` y `sort`, serializado con `@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)`. Lo demás devuelve `List`.
- Delete físico por defecto. Si la entidad tiene dependientes, `409`. Si la spec define borrado lógico (aportes: `status = 'R'`; cuentas: archivar), el `DELETE` hace eso y la spec lo dice.

### JSON

- Propiedades en camelCase. Fechas ISO `yyyy-MM-dd`. Montos como número JSON con 2 decimales.
- Relaciones en requests: solo el id (`financialAccountId`, `categoryId`). En responses: id + datos mínimos para pintar (`categoryId`, `categoryName`, `categoryType`), aplanados con MapStruct.
- Nunca se recibe `accessAccountId`, `ownerId` ni nada que identifique al usuario: sale del token.

### Errores

`RestExceptionHandler` responde `ProblemDetail` (RFC 9457, `Content-Type: application/problem+json`):

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "La solicitud tiene campos inválidos.",
  "instance": "/finanzas-personales/rest/v1/transactions",
  "errors": { "amount": "El monto debe ser mayor que cero." }
}
```

| Situación | Excepción | HTTP |
|-----------|-----------|------|
| Body inválido (Bean Validation) | `MethodArgumentNotValidException` | 400 + `errors` por campo |
| JSON mal formado o tipo incorrecto | `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException` | 400 |
| Regla de negocio violada | `ValidationException` | 400 |
| Sin token, token inválido o vencido | `AuthenticationEntryPoint` | 401 |
| Sin el permiso requerido | `AccessDeniedException` / `AccessDeniedHandler` | 403 |
| No existe **o no es del usuario** | `EntityNotFoundException` | 404 |
| Duplicado o con dependientes | `ConflictException`, `DataIntegrityViolationException` | 409 |
| No controlado | `Exception` | 500 con mensaje genérico (sin stack trace) |

### Autorización

`@PreAuthorize` en **cada** método de controlador, con los permisos existentes. No se crean permisos nuevos.

| Recurso | Lectura | Escritura |
|---------|---------|-----------|
| `account-types` (catálogo) | `FINANCE_READ` | `hasRole('ADMIN')` |
| `categories` globales | `FINANCE_READ` | `hasRole('ADMIN')` |
| `categories` propias, `accounts`, `transactions`, `recurring-transactions`, `budgets`, `debts` | `FINANCE_READ` | `FINANCE_WRITE` |
| `savings-plans` y sub-recursos | `SAVINGS_MANAGE` | `SAVINGS_MANAGE` |
| `reports` | `FINANCE_READ` | — |
| `auth/me` | `isAuthenticated()` | — |

Las reglas de propietario (por ejemplo, solo el dueño del plan cierra el plan) van en el servicio, no en `@PreAuthorize`.

## DTOs

- Java `record` en `dto/request` y `dto/response`.
- Nombres: `<Entidad>Request` para crear y actualizar; `<Entidad>UpdateRequest` solo si los campos editables difieren. `<Entidad>Response` para salidas. Acciones: `<Accion>Request` (`ConfirmRecurringRequest`).
- Validaciones en el request con mensajes en español: `@NotNull`, `@NotBlank`, `@Positive`, `@Digits(integer = 12, fraction = 2)`, `@Size`, `@Pattern` para los códigos de estado.
- Los responses nunca incluyen contraseñas, hashes ni entidades anidadas completas.

## Mappers (MapStruct)

- Paquete `mapper`, interfaz `<Entidad>Mapper` con `@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)`.
- Métodos obligatorios (los exige el taller):
  ```java
  <Entidad>Response entityToDto(<Entidad> entity);
  <Entidad> dtoToEntity(<Entidad>Request dto);
  List<<Entidad>Response> entityToDto(List<<Entidad>> entities);
  void updateEntityFromDto(<Entidad>Request dto, @MappingTarget <Entidad> entity);
  ```
- En `dtoToEntity` y `updateEntityFromDto` se ignoran explícitamente (`@Mapping(target = ..., ignore = true)`) el `id`, el propietario, las relaciones y las colecciones: los resuelve el servicio.
- Sin lógica de negocio en los mappers. Los campos calculados (saldo, consumido) los arma el servicio en un response propio o se pasan como parámetro adicional al mapper.

## Swagger (springdoc) — diferido

> **Diferido al feature `rest-docs`.** springdoc no está en el classpath: hasta que ese feature entre a `develop`, **no** agregues anotaciones `@Tag`, `@Operation`, `@ApiResponse`, `@Schema` ni `@SecurityRequirement` (no compilan). Las reglas de abajo aplican a partir de `rest-docs`.


- Cada controlador REST: `@Tag(name = "...", description = "...")` y `@SecurityRequirement(name = "bearerAuth")` (esquema definido en `OpenApiConfig`).
- Cada método: `@Operation(summary = "...")` y un `@ApiResponse` por cada código posible.
- UI: `/finanzas-personales/swagger-ui.html`. JSON: `/finanzas-personales/v3/api-docs`.

## Pruebas

- Unitarias con JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`, `@Mock`, `@InjectMocks`) en `src/test/java/com/icesi/mocks/<Entidad>ServiceImplTest.java`. Patrón de referencia: `CurrencyServiceImplTest`.
- `@DisplayName` en español a nivel de clase y de método, citando la regla o el criterio cuando aplique: `"RN-03: rechaza un abono mayor al saldo pendiente"`.
- Cada regla de negocio de la spec tiene como mínimo una prueba del caso válido y una del inválido, y cada método público del servicio tiene pruebas de su camino feliz y de sus excepciones (incluido el 404 por recurso ajeno).
- Cobertura de servicios nuevos ≥ 90 % de líneas (`./mvnw clean verify` → `target/site/jacoco/index.html`).
- En pruebas con MockMvc (opcionales), autenticar con `.with(user(new SecurityUser(...)))` o un JWT real; **no** `@WithMockUser`.
- Prohibido `@Disabled` o bajar cobertura para pasar el build.

## Postman

- Una colección `Finanzas Personales API` y un environment `Finanzas Personales - local` (y otro `- tomcat`), exportados en `postman/`.
- Autorización a nivel de colección: Bearer `{{token}}`.
- Variables de entorno: `baseUrl` (`http://localhost:8080/finanzas-personales/rest/v1`), `userEmail`, `userPassword`, `adminEmail`, `adminPassword`, `token`, `adminToken` y un id por recurso creado (`accountId`, `categoryId`, `transactionId`, ...).
- Carpetas en orden de ejecución: `00 Auth`, `01 Accounts & Categories`, `02 Transactions`, `03 Budgets`, `04 Debts`, `05 Savings plans`, `06 Reports`, `07 Error cases`, `99 Cleanup`.
- Cada request tiene un script post-response con al menos un `pm.test` del código HTTP y del cuerpo; los ids creados se guardan con `pm.environment.set`. La colección completa debe pasar en el Collection Runner de principio a fin, sobre una base recién iniciada (`dev`).
- Casos de error mínimos por feature: 400 (validación), 401 (sin token), 403 (sin permiso), 404 (recurso de otro usuario).
- Trabajo en equipo: workspace compartido de Postman, una carpeta por responsable; nadie edita a mano el JSON exportado.

## Git

- Ramas: `feature/rest-<slug>` desde `develop`. PR hacia `develop`, revisado por otro integrante. Nunca directo a `main`.
- Conventional Commits en inglés, un commit por tarea, con su id: `feat(debts): add debt payment service (T04-03)`.
- `./mvnw clean test` en verde antes de cada commit.
- Los agentes no hacen `git push`, no abren PR y no fusionan: eso lo hace la persona.
