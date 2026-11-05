# Plan: Deudas y abonos

| Campo | Valor |
|-------|-------|
| Slug | `debts` |
| Spec | [Deudas y abonos](../specs/debts.md) |
| Responsable | C — Juan José Aponza |
| Rama | `feature/rest-debts` desde `develop` |
| Estado | Aprobado para el lote T00–T03; resto pendiente de ejecución |
| Última actualización | 2026-11-04 |

## 1. Objetivo, arquitectura y trazabilidad

**Objetivo:** ofrecer CRUD privado de deudas/abonos y saldo calculado, con cierre y reapertura coherentes.
**Arquitectura:** controlador REST → servicio → repositorio. MapStruct transforma solo datos; el servicio resuelve relaciones y propiedad. Se reutilizan modelo, autenticación y excepciones existentes.
**Stack:** Java 17, Spring Boot 4.1.1, JPA, Bean Validation, MapStruct 1.6.3, JUnit 5/Mockito, H2/PostgreSQL.

| HU | Endpoints | Métodos |
|----|-----------|---------|
| HU-01 | E1/E2/E6 | `findAll`, `findById`, `getBalance` |
| HU-02 | E3/E4/E5 | `create`, `update`, `delete` de deuda |
| HU-03 | E9 | `create` de pago, bloqueo y recálculo |
| HU-04 | E7/E8/E10/E11 | CRUD de pagos con recálculo |
| HU-05 | Todos | Permisos en controlador; propiedad en servicio |

### Restricciones globales

- Rutas `/rest`, servlet `/finanzas-personales`; entidades y MVC sin cambios.
- `BigDecimal`, máximo 12 enteros/2 decimales; comparaciones con `compareTo`; sin redondeo de entrada ni saldos persistidos.
- No agregar librerías, permisos ni mecanismos propios de autenticación/errores.
- C-02/C-03 resueltas expresamente el 2026-11-04: total >= abonado, vencimiento >= origen y abonos entre origen y hoy. Hoy usa America/Bogota; no imponer prohibición adicional de origen futuro a la deuda.
- El primer commit fue documental. Juan José autorizó una tanda de cuatro commits T00–T03; los demás siguen pendientes y no se marcan implementados.

## 2. Contrato propuesto de API

Base `/finanzas-personales/rest`. R = `FINANCE_READ`; W = `FINANCE_WRITE`, ambos mediante `hasAuthority` en cada método.
Todas las rutas pueden devolver `401/403`; los ids ajenos/inexistentes o pagos bajo otra deuda devuelven `404`. JSON/tipos inválidos devuelven `400`.

| Id | Método y ruta | Permiso | Request → Response | Éxito | Otros errores |
|----|---------------|---------|--------------------|-------|---------------|
| E1 | `GET /debts` | R | — → `List<DebtResponse>` | 200 | — |
| E2 | `GET /debts/{id}` | R | — → `DebtResponse` | 200 | 404 |
| E3 | `POST /debts` | W | `DebtRequest` → `DebtResponse` | 201 + Location | 400 |
| E4 | `PUT /debts/{id}` | W | `DebtRequest` → `DebtResponse` | 200 | 400, 404 |
| E5 | `DELETE /debts/{id}` | W | — → vacío | 204 | 404, 409 si tiene pagos |
| E6 | `GET /debts/{id}/balance` | R | — → `DebtBalanceResponse` | 200 | 404 |
| E7 | `GET /debts/{debtId}/payments` | R | — → `List<DebtPaymentResponse>` | 200 | 404 |
| E8 | `GET /debts/{debtId}/payments/{id}` | R | — → `DebtPaymentResponse` | 200 | 404 |
| E9 | `POST /debts/{debtId}/payments` | W | `DebtPaymentRequest` → `DebtPaymentResponse` | 201 + Location | 400, 404 |
| E10 | `PUT /debts/{debtId}/payments/{id}` | W | mismo DTO → mismo response | 200 | 400, 404 |
| E11 | `DELETE /debts/{debtId}/payments/{id}` | W | — → vacío | 204 | 404 |

Ejemplo E3:
```json
{"counterparty":"Librería","type":"D","totalAmount":100000.00,"originDate":"2026-11-01","dueDate":"2026-11-30","description":"Material de estudio"}
```
Ejemplo E9: `{"amount":40000.00,"date":"2026-11-04"}`. El body no admite estado, propietario ni deuda alternativa.
`Location` usa la URI del request para conservar el context path; no se codifica host/puerto.

## 3. DTOs y validaciones

Records en `dto/request` y `dto/response`:

| Record | Campos |
|--------|--------|
| `DebtRequest` | `String counterparty`, `String type`, `BigDecimal totalAmount`, `LocalDate originDate`, `LocalDate dueDate`, `String description` |
| `DebtResponse` | `Long id`, mismos datos, `String status`; sin entidad ni propietario completo |
| `DebtPaymentRequest` | `BigDecimal amount`, `LocalDate date` |
| `DebtPaymentResponse` | `Long id`, `Long debtId`, `BigDecimal amount`, `LocalDate date` |
| `DebtBalanceResponse` | `Long debtId`, `BigDecimal totalAmount`, `BigDecimal paidAmount`, `BigDecimal pendingAmount`, `String status` |

- Contraparte: `@NotBlank(message="La contraparte es obligatoria.")`, `@Size(max=150)`; descripción `@Size(max=255)`.
- Tipo: `@NotBlank`, `@Pattern(regexp="[DA]", message="El tipo debe ser D o A.")`.
- Montos: `@NotNull`, `@Positive(message="El monto debe ser mayor que cero.")`, `@Digits(integer=12,fraction=2,message="El monto admite hasta 12 enteros y 2 decimales.")`.
- Fechas: `@NotNull(message="La fecha es obligatoria.")`. Servicio exige vencimiento >= origen; fecha de abono entre origen y hoy (America/Bogota), inclusive. Al cambiar origen, rechazar si existen pagos anteriores al nuevo origen.
- Estado se asigna en servicio: no se permite saltarse el cierre/reapertura mediante PUT.

## 4. Mappers

`DebtMapper`: `DebtResponse entityToDto(Debt entity)` y `Debt dtoToEntity(DebtRequest dto)`.
`DebtPaymentMapper`: `DebtPaymentResponse entityToDto(DebtPayment entity)` y `DebtPayment dtoToEntity(DebtPaymentRequest dto)`.

- `@Mapper(componentModel="spring")`; convertir String/Character de tipo/estado explícitamente y comprobarlo en pruebas.
- Debt entrada ignora `id`, `accessAccount`, `status`, `payments`.
- Pago entrada ignora `id`, `debt`; salida aplana `debt.id → debtId`.
- Listas en controlador con `stream().map(mapper::entityToDto).toList()`.
- El resultado calculado se representa internamente con `service/result/DebtBalance` (mismos campos numéricos del response); el controlador arma `DebtBalanceResponse`. No introducir DTOs de entrada en servicios.

Firma del resultado interno: `record DebtBalance(Long debtId, BigDecimal totalAmount, BigDecimal paidAmount, BigDecimal pendingAmount, Character status)`. El controlador convierte el código de estado a String al construir el response.

## 5. Repositorios y transacciones

Propuesta de consultas:
```java
// IDebtRepository
List<Debt> findByAccessAccountId(Long accessAccountId);
Optional<Debt> findByIdAndAccessAccountId(Long id, Long accessAccountId);
Optional<DebtBalanceView> findBalanceByIdAndAccessAccountId(Long id, Long accessAccountId);
Optional<Debt> findOwnedByIdForUpdate(Long id, Long accessAccountId);
// IDebtPaymentRepository
List<DebtPayment> findByDebtIdAndDebtAccessAccountId(Long debtId, Long accessAccountId);
Optional<DebtPayment> findByIdAndDebtIdAndDebtAccessAccountId(Long id, Long debtId, Long accessAccountId);
boolean existsByDebtId(Long debtId);
boolean existsByDebtIdAndDateBefore(Long debtId, LocalDate date);
BigDecimal sumByDebtId(Long debtId);
```

`findOwnedByIdForUpdate`: `@Lock(PESSIMISTIC_WRITE)` sobre `SELECT d FROM Debt d WHERE d.id=:id AND d.accessAccount.id=:accessAccountId`, con `@Param` explícitos.
`sumByDebtId`: `SELECT COALESCE(SUM(p.amount),0) FROM DebtPayment p WHERE p.debt.id=:debtId`.
Primero comprobar propiedad de la deuda, también cuando la lista de pagos esté vacía.

Corrección de revisión, CA-24: `getBalance` no combina lectura de entidad y suma en dos consultas READ_COMMITTED. Usa `findBalanceByIdAndAccessAccountId`: un SELECT con LEFT JOIN a pagos, filtro de propietario y GROUP BY id/total/status, proyectando `debtId`, `totalAmount`, `paidAmount`, `pendingAmount` y `status`. La interfaz `repository/projection/DebtBalanceView` ofrece getters de esos tipos y el servicio construye `DebtBalance` desde esa instantánea. El agregado separado sigue usándose en escrituras bajo bloqueo.

Toda escritura de deuda o pagos toma el mismo bloqueo de deuda antes de sumar/modificar; el bloqueo dura hasta commit. No agregar `@Version` ni cambiar el modelo.
Al crear pago: suma + nuevo <= total. Al actualizar: suma − monto anterior + nuevo <= total. Al borrar: eliminar y asegurar flush antes de recalcular. Después de cualquier mutación: `pending.compareTo(ZERO)==0 ? 'C' : 'P'`. En fallo, rollback de pago y estado.

## 6. Servicios

Interfaces `IDebtService`/`IDebtPaymentService`; implementaciones en `service/impl`, `@Transactional(readOnly=true)` en clase y `@Transactional` en escrituras.

```java
// IDebtService
List<Debt> findAll(Long accessAccountId);
Debt findById(Long accessAccountId, Long id);
Debt create(Long accessAccountId, Debt debt);
Debt update(Long accessAccountId, Long id, Debt changes);
void delete(Long accessAccountId, Long id);
DebtBalance getBalance(Long accessAccountId, Long id);
// IDebtPaymentService
List<DebtPayment> findAll(Long accessAccountId, Long debtId);
DebtPayment findById(Long accessAccountId, Long debtId, Long id);
DebtPayment create(Long accessAccountId, Long debtId, DebtPayment payment);
DebtPayment update(Long accessAccountId, Long debtId, Long id, DebtPayment changes);
void delete(Long accessAccountId, Long debtId, Long id);
```

Resolver `AccessAccount` al crear desde su repositorio existente. Reutilizar `ValidationException` (400), `EntityNotFoundException` (404), `ConflictException` (409). No aceptar estado/propietario/id del mapper como autoridad.
`update` de deuda rechaza total menor al abonado, recalcula P/C y rechaza mover origen después de pagos existentes. Se validan todos los campos antes de mutar la entidad. Los servicios validan también llamadas directas (no confiar únicamente en futuros DTOs). Normalizar monto válido a escala 2, sin aceptar fracción de más de 2 dígitos ni más de 12 enteros; usar compareTo para igualdad monetaria.

## 7. Seguridad y configuración

`DebtRestController` y `DebtPaymentRestController` bajo `controller/rest`; principal `@AuthenticationPrincipal SecurityUser`, usar `user.getId()`.
Sin cambios a `WebSecurityConfig`, handlers, permisos, MVC, entidades ni `pom.xml`. No agregar anotaciones Swagger hasta que `rest-docs` esté integrado.

## 8. Pruebas y foco de revisión

| Clase de prueba | Casos y trazabilidad |
|-----------------|---------------------|
| `DebtRepositoryTest`, `DebtPaymentRepositoryTest` | Propiedad, lista vacía, sumas cero/exactas, padre-hijo y pagos previos a un nuevo origen; CA-01/03/04/14/23. |
| `DebtServiceImplTest` | CRUD, deuda ajena, borrado con pagos, total vs. abonado y fechas; CA-01..09/21/23. |
| `DebtPaymentServiceImplTest` | Abono parcial/exacto/excesivo, corrección y reapertura, pago de otra deuda; CA-10..17. |
| `DebtPaymentConcurrencyTest` | Dos transacciones independientes y bloqueo de la misma deuda; CA-15. H2 es comprobación local; validar bloqueo también en PostgreSQL del equipo antes de despliegue. |
| `DebtPaymentConcurrencyTest.shouldReadBalanceAsOneConsistentSnapshot` | Coordina lectura y commit de pago; la versión de dos consultas falló con pendiente cero/estado P. La consulta única satisface CA-24. |
| `DebtMapperTest`, `DebtPaymentMapperTest` | Aplanado, conversión de códigos y campos ignorados. |
| `DebtRestControllerTest`, `DebtPaymentRestControllerTest` | 200/201/204/400/401/403/404/409, Location y JSON; CA-18..20. |

Foco: BigDecimal con escalas diferentes, pago bajo padre incorrecto, fecha inválida, total reducido bajo lo pagado, rollback ante dos abonos. Ninguna prueba ignora seguridad con `@Disabled`; usar principal real `SecurityUser` con `.with(user(...))` mientras llega JWT.

## 9. Fixtures y Postman

Fixtures locales en pruebas: usuarios 2 y 3; deuda 100000.00; pagos 40000.00/60000.00; ids ajenos/inexistentes. Se construyen dentro del test; ningún test depende de ids semilla.
No se necesita modificar `data.sql` en este feature. Postman crea y limpia sus propios recursos.

Carpeta `Deudas` dentro de la colección compartida: crear deuda → listar/get → saldo inicial → abono parcial → saldo → abono final → estado C → corregir abono → estado P → borrar abonos → borrar deuda. Guardar `debtId`/`debtPaymentId` en variables de colección.
Errores: monto 0, sobrepago, cuerpo inválido, token ausente, permiso ausente, deuda de otro usuario y pago bajo padre incorrecto. Cada request verifica HTTP/cuerpo con `pm.test`; crear un usuario/recurso de contraste usando las capacidades de `auth-jwt` sin alterar permisos globales a mano.
Sin editar a mano el JSON exportado: autoría desde workspace Postman compartido; exportar `src/test/postman/finanzas-personales.postman_collection.json` al concluir.

## 10. Alternativas, riesgos y aprobación

- Elegida como propuesta: servicios por entidad con bloqueo de deuda. Descartado cargar colecciones y sumar en Java; contradice la arquitectura.
- Descartado persistir pendiente o exponer entidades; evitar inconsistencias/ciclos JSON.
- C-02/C-03 constan en Clarificaciones de la spec. Se aprueba el lote T00–T03 por la petición de iniciar en esta rama; no implica aprobación de decisiones pendientes de M6.
- `auth-jwt` bloquea Runner end-to-end; `rest-docs` bloquea Swagger, no las pruebas de servicios.
- Ejecutar solo el lote autorizado. Mantener DTOs, REST, Postman y verificación final como pendientes hasta una siguiente tanda.
