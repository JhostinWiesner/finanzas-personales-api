# Plan: Planes de ahorro, participantes y aportes

| Campo | Valor |
|-------|-------|
| Slug | `savings-plans` |
| Spec | [Planes de ahorro](../specs/savings-plans.md) |
| Responsable | C — Juan José Aponza |
| Rama de implementación | `feature/rest-savings-plans` desde `develop`, cuando incluya este SDD |
| Primer commit documental | `feature/rest-debts`; incluye el SDD de ambos módulos, sin implementación |
| Estado | Borrador — propuesta no ejecutable hasta clarificar la spec y aprobar este plan |
| Última actualización | 2026-11-04 |

## 1. Objetivo, arquitectura y trazabilidad

**Objetivo:** gestionar planes, membresías y aportes con privacidad, historial y consultas de avance.
**Arquitectura:** controlador → servicio → repositorio; tres servicios por responsabilidad. Las entidades existentes se conservan. Se ofrece a M2 una única suma de aportes activos por cuenta financiera.
**Stack:** Java 17, Spring Boot 4.1.1, MapStruct 1.6.3, JPA, Bean Validation, JUnit 5/Mockito, H2/PostgreSQL.

| HU | Endpoints | Servicio |
|----|-----------|----------|
| HU-01 | E1..E5 | `ISavingsPlanService` |
| HU-02 | E1/E2/E6/E9/E14 | Consultas de planes, participantes y aportes |
| HU-03 | E7..E12 | `IPlanParticipantService` |
| HU-04 | E14..E17 | `IPlanContributionService` |
| HU-05 | E18/E19 | Retiro lógico de aportes |
| HU-06 | E5/E13/E20/E21/E22 | Retiro de participantes, borrado, cierre y archivo |
| HU-07 | Todos | Permiso en método y pertenencia en servicio |

### Restricciones globales

- `/rest/**`, sin versión, servlet `/finanzas-personales`; permiso `SAVINGS_MANAGE` en cada método.
- DTOs records, `BigDecimal(14,2)`, fechas ISO; propietario y participante autor se resuelven desde `SecurityUser`.
- Solo aportes `A` cuentan en sumas; no filtrar adicionalmente por estado de plan/membresía: retirarse no devuelve dinero.
- No tocar entidades, MVC, seguridad global, handlers, dependencias ni las implementaciones de otros responsables.
- Planes/tareas son propuestas por solicitud de SDD inicial completo, no documentos aprobados. Las preguntas C-* conservan su condición de bloqueo.

## 2. Contrato propuesto de API

Base `/finanzas-personales/rest/savings-plans`. Todas las operaciones requieren `SAVINGS_MANAGE` (`@PreAuthorize`). Comunes: `401` sin token; `403` sin permiso; `400` JSON/tipos inválidos; `404` recurso inexistente/ajeno. Para miembros con plan visible pero sin facultad de propietario se propone `403` (C-04).

| Id | Método y sufijo | Entrada → salida | Éxito | Otros errores |
|----|-----------------|------------------|-------|---------------|
| E1 | `GET /` | — → `List<SavingsPlanResponse>` | 200 | — |
| E2 | `GET /{planId}` | — → `SavingsPlanResponse` | 200 | 404 |
| E3 | `POST /` | `SavingsPlanRequest` → `SavingsPlanResponse` | 201 + Location | 400 |
| E4 | `PUT /{planId}` | mismo → mismo | 200 | 400, 403, 404 |
| E5 | `DELETE /{planId}` | — → vacío | 204 | 403, 404, 409; C-06 |
| E6 | `GET /{planId}/progress` | — → `PlanProgressResponse` | 200 | 404 |
| E7 | `GET /invitations` | — → `List<PlanInvitationResponse>` | 200 | solo invitaciones del actor |
| E8 | `POST /{planId}/participants` | `PlanParticipantRequest` → `PlanParticipantResponse` | 201 + Location | 400, 403, 404, 409 |
| E9 | `GET /{planId}/participants` | — → `List<PlanParticipantResponse>` | 200 | 404 |
| E10 | `GET /{planId}/participants/{id}` | — → `PlanParticipantResponse` | 200 | 404 |
| E11 | `PUT /{planId}/participants/{id}` | `ParticipantGoalRequest` → `PlanParticipantResponse` | 200 | 400, 403, 404 |
| E12 | `PATCH /{planId}/participants/me/accept` o `/reject` | — → `PlanParticipantResponse` | 200 | 400, 404; transiciones C-04 |
| E13 | `PATCH /{planId}/participants/{id}/withdraw` | — → `PlanParticipantResponse` | 200 | 403, 404; C-02b/C-04 |
| E14 | `GET /{planId}/contributions` | — → `List<PlanContributionResponse>` | 200 | 404; filtro `mine=true` para acceso histórico propio |
| E15 | `GET /{planId}/contributions/{id}` | — → `PlanContributionResponse` | 200 | 404 |
| E16 | `POST /{planId}/contributions` | `PlanContributionRequest` → `PlanContributionResponse` | 201 + Location | 400, 404 |
| E17 | `PUT /{planId}/contributions/{id}` | mismo → mismo | 200 | 400, 404; edición de retirado pendiente C-08 |
| E18 | `PATCH /{planId}/contributions/{id}/withdraw` | — → `PlanContributionResponse` | 200 | 400, 404; C-05 |
| E19 | `DELETE /{planId}/contributions/{id}` | — → vacío; mismo retiro lógico | 204 | 400, 404; C-05 |
| E20 | `PATCH /{planId}/close` | — → `SavingsPlanResponse` | 200 | 400, 403, 404; C-01 |
| E21 | `PATCH /{planId}/archive` | — → `SavingsPlanResponse` | 200 | 400, 403, 404; C-05 |
| E22 | `DELETE /{planId}/participants/{id}` | — → vacío; retiro lógico propuesto | 204 | 403, 404; C-06 |

No se exige slash final en rutas base E1/E3: los controladores se mapean a `/rest/savings-plans` con `@GetMapping`/`@PostMapping` sin sufijo.
Ejemplo de plan: `{"name":"Viaje","description":"Ahorro compartido","targetAmount":100000.00,"targetDate":"2026-12-31","shared":"S"}`.
Ejemplo de aporte: `{"financialAccountId":10,"amount":20000.00,"date":"2026-11-04"}`. Se determina su membresía desde el usuario autenticado.
Invitación: `{"inviteeEmail":"mateo.rios@icesi.edu.co","individualGoal":50000.00}`. Ese correo identifica al destinatario, no suplanta al actor autenticado.

## 3. DTOs

Records en `dto/request` / `dto/response`. Importar `java.math.BigDecimal` y `java.time.LocalDate`.

| Record | Campos |
|--------|--------|
| `SavingsPlanRequest` | `String name`, `String description`, `BigDecimal targetAmount`, `LocalDate targetDate`, `String shared` |
| `SavingsPlanResponse` | `Long id`, campos del request, `String status`, `String ownerName` |
| `PlanParticipantRequest` | `String inviteeEmail`, `BigDecimal individualGoal` |
| `ParticipantGoalRequest` | `BigDecimal individualGoal` (nullable para quitar meta) |
| `PlanParticipantResponse` | `Long id`, `Long planId`, `String participantName`, `String status`, `BigDecimal individualGoal` |
| `PlanInvitationResponse` | `Long participantId`, `Long planId`, `String planName`, `String ownerName`, `String status` |
| `PlanContributionRequest` | `Long financialAccountId`, `BigDecimal amount`, `LocalDate date` |
| `PlanContributionResponse` | `Long id`, `Long planId`, `Long participantId`, `String participantName`, `BigDecimal amount`, `LocalDate date`, `String status` |
| `PlanProgressResponse` | `Long planId`, `BigDecimal targetAmount`, `BigDecimal accumulatedAmount`, `BigDecimal percentage`, `List<ParticipantProgressResponse> participants` |
| `ParticipantProgressResponse` | `Long participantId`, `BigDecimal individualGoal`, `BigDecimal accumulatedAmount`, `BigDecimal percentage` (null sin meta individual) |

No exponer el id/nombre de la cuenta financiera de otra persona en el listado compartido de aportes. No devolver correo, hash ni entidad de usuario anidada.
Validaciones:
- `name`: `@NotBlank(message="El nombre es obligatorio.")`, `@Size(max=100)`; descripción `@Size(max=255)`.
- Monto/meta obligatoria: `@NotNull`, `@Positive(message="El monto debe ser mayor que cero.")`, `@Digits(integer=12,fraction=2)`; meta individual usa Positive/Digits pero admite null.
- `shared`: `@NotBlank`, `@Pattern(regexp="[SN]",message="El indicador compartido debe ser S o N.")`.
- `targetDate`/`date`: `@NotNull`; reglas de fecha adicionales dependen de C-05.
- `financialAccountId`: `@NotNull`, `@Positive`; `inviteeEmail`: `@NotBlank`, `@Email` con mensajes en español.

## 4. Mappers

Tres interfaces `@Mapper(componentModel="spring")`:
```java
// SavingsPlanMapper
SavingsPlanResponse entityToDto(SavingsPlan entity);
SavingsPlan dtoToEntity(SavingsPlanRequest dto);
// PlanParticipantMapper
PlanParticipantResponse entityToDto(PlanParticipant entity);
PlanParticipant dtoToEntity(PlanParticipantRequest dto);
// PlanContributionMapper
PlanContributionResponse entityToDto(PlanContribution entity);
PlanContribution dtoToEntity(PlanContributionRequest dto);
```
Entradas ignoran `id`, relaciones, estado y colecciones; el servicio resuelve `inviteeEmail`/`financialAccountId`. Salidas aplanan `owner.fullName`, `accessAccount.fullName`, `plan.id` y `planParticipant.plan.id` según corresponda; String/Character se prueban explícitamente.
La meta individual se actualiza pasando el escalar al servicio, no inventando un tercer método de mapper.
`service/result/PlanProgress` y `ParticipantProgress` transportan valores calculados; el controlador construye los responses. Invitaciones son consultas de entidades de membresía, transformadas en respuestas mínimas sin conceder lectura del plan completo.

Resultados internos (records en `service/result`):
```java
record PlanProgress(Long planId, BigDecimal targetAmount, BigDecimal accumulatedAmount,
                    BigDecimal percentage, List<ParticipantProgress> participants) {}
record ParticipantProgress(Long participantId, BigDecimal individualGoal,
                           BigDecimal accumulatedAmount, BigDecimal percentage) {}
```
`percentage` individual es null si no existe meta individual; todos los acumulados ausentes son cero.

## 5. Consultas y contrato con M2

Propuestas en los tres repositorios existentes:
```java
// ISavingsPlanRepository
Optional<SavingsPlan> findByIdAndOwnerId(Long id, Long accessAccountId);
Optional<SavingsPlan> findVisibleById(Long planId, Long accessAccountId);
List<SavingsPlan> findVisibleByAccountId(Long accessAccountId);
Optional<SavingsPlan> findByIdForUpdate(Long planId);
// IPlanParticipantRepository
Optional<PlanParticipant> findByPlanIdAndAccessAccountId(Long planId, Long accessAccountId);
Optional<PlanParticipant> findByIdAndPlanId(Long id, Long planId);
List<PlanParticipant> findByPlanId(Long planId);
List<PlanParticipant> findByAccessAccountIdAndStatus(Long accessAccountId, String status);
boolean existsByPlanIdAndAccessAccountId(Long planId, Long accessAccountId);
// IPlanContributionRepository
List<PlanContribution> findByPlanParticipantPlanId(Long planId);
List<PlanContribution> findByPlanParticipantPlanIdAndPlanParticipantAccessAccountId(Long planId, Long accessAccountId);
Optional<PlanContribution> findByIdAndPlanParticipantPlanId(Long id, Long planId);
Optional<PlanContribution> findByIdAndPlanParticipantPlanIdAndPlanParticipantAccessAccountId(Long id, Long planId, Long accessAccountId);
boolean existsByPlanParticipantPlanId(Long planId);
BigDecimal sumActiveByPlanId(Long planId);
BigDecimal sumActiveByParticipantId(Long participantId);
List<ParticipantContributionTotal> sumActiveByParticipantForPlan(Long planId);
BigDecimal sumActiveContributionsByAccount(Long financialAccountId);
```
Visibilidad propuesta: join a membresía del actor con estado aceptado, pendiente de C-04. Para retiros propios de una membresía `withdrawn` NO usar ese join restrictivo: consultar directamente plan + aporte + autor, y permitir el retiro conforme a RN-09. Validar plan antes de devolver listas vacías.
`findByIdForUpdate`: `@Lock(PESSIMISTIC_WRITE)`; tomar bloqueo antes de cambiar estado, membresía o aportes para serializar con cierre/archivo. Validar autoridad después de obtener la entidad y antes de mutar.

**Contrato ofrecido, sujeto a coordinación con Jhostin:**
```java
@Query("""
    SELECT COALESCE(SUM(c.amount), 0) FROM PlanContribution c
    WHERE c.financialAccount.id = :financialAccountId AND c.status = 'A'
    """)
BigDecimal sumActiveContributionsByAccount(@Param("financialAccountId") Long financialAccountId);
```
El id representa una cuenta financiera, NO una `AccessAccount`. La autorización la hace el servicio que consume el agregado; no se expone como endpoint público. No depender del estado del plan o participante: los aportes conservados siguen activos.
Las sumas de plan/participante aplican el mismo `status='A'`. Para progreso de todos los participantes, usar una consulta agrupada/proyección por `planParticipant.id` y completar ceros, evitando N+1 sumas.
`sumActiveByParticipantForPlan`: `SELECT c.planParticipant.id AS participantId, SUM(c.amount) AS total FROM PlanContribution c WHERE c.planParticipant.plan.id=:planId AND c.status='A' GROUP BY c.planParticipant.id`; retorna la proyección `ParticipantContributionTotal` del paquete `repository/projection`, con `Long getParticipantId()` y `BigDecimal getTotal()`.
No implementar BalanceService aquí. Si C-03 exige fondos, esperar a la firma que ofrezca `accounts-categories` y acordar bloqueo de cuenta entre módulos antes de aprobar ese diseño.

## 6. Servicios e invariantes

Clases `SavingsPlanServiceImpl`, `PlanParticipantServiceImpl`, `PlanContributionServiceImpl`, cada una con su interfaz. Clase `@Transactional(readOnly=true)`, escrituras `@Transactional`; autenticación explícita por primer parámetro.
```java
// ISavingsPlanService
List<SavingsPlan> findAll(Long accessAccountId);
SavingsPlan findById(Long accessAccountId, Long planId);
SavingsPlan create(Long accessAccountId, SavingsPlan plan);
SavingsPlan update(Long accessAccountId, Long planId, SavingsPlan changes);
void delete(Long accessAccountId, Long planId);
PlanProgress getProgress(Long accessAccountId, Long planId);
SavingsPlan close(Long accessAccountId, Long planId);
SavingsPlan archive(Long accessAccountId, Long planId);
// IPlanParticipantService
List<PlanParticipant> findAll(Long accessAccountId, Long planId);
PlanParticipant findById(Long accessAccountId, Long planId, Long id);
List<PlanParticipant> findInvitations(Long accessAccountId);
PlanParticipant invite(Long accessAccountId, Long planId, PlanParticipant participant, String inviteeEmail);
PlanParticipant updateGoal(Long accessAccountId, Long planId, Long id, BigDecimal individualGoal);
PlanParticipant accept(Long accessAccountId, Long planId);
PlanParticipant reject(Long accessAccountId, Long planId);
PlanParticipant withdraw(Long accessAccountId, Long planId, Long id);
// IPlanContributionService
List<PlanContribution> findAll(Long accessAccountId, Long planId, boolean mine);
PlanContribution findById(Long accessAccountId, Long planId, Long id);
PlanContribution create(Long accessAccountId, Long planId, PlanContribution contribution, Long financialAccountId);
PlanContribution update(Long accessAccountId, Long planId, Long id, PlanContribution changes, Long financialAccountId);
PlanContribution withdraw(Long accessAccountId, Long planId, Long id);
```
E22 reutiliza `withdraw` de membresía y E19 reutiliza `withdraw` de aporte, sin lógica duplicada. Reutilizar repositorios de AccessAccount/FinancialAccount para resolver ids/correo; nunca crear relaciones con ids sin comprobarlos.
Creación de plan y dueño aceptado en una sola transacción; rollback si falla cualquiera. Invitación duplicada = 409; FK no demuestra aceptación. Solo la membresía del actor crea aportes; editar/retirar exige coincidencia con autor.
Mantener aporte `A` al retirar a un participante; el retiro posterior propio cambia solo a `R`. No borrar aportes y no reescribir importes de otros participantes. Política de ciclo de vida C-01/C-05/C-07 pendiente.

## 7. Pruebas y foco de revisión

- Repositorios: sumas cero, mezcla A/R, varios planes/cuentas, separación de usuarios, estado `withdrawn` con aporte todavía activo. CA-06..09/20/21/23.
- `SavingsPlanServiceImplTest`: crear dueño automáticamente y rollback; privacidad; actualización/borrado; estados después de aclarar preguntas. CA-01..09/24..26.
- `PlanParticipantServiceImplTest`: invitación, duplicado, aceptar/rechazar por el propio actor, meta individual, retiro con aportes conservados. CA-10..14/23.
- `PlanContributionServiceImplTest`: aceptación obligatoria, cuenta propia, aporte ajeno, retiro propio tras abandonar, no poder aportar estando retirado. CA-15..23.
- Mappers: relaciones ignoradas/aplanadas y ausencia de datos privados de cuentas financieras.
- MockMvc por controlador: 200/201/204/400/401/403/404/409, ids bajo padre incorrecto, `Location`. Usar `SecurityUser`; JWT real cuando esté disponible.
- Prueba transaccional: cierre concurrente con creación de aporte, una vez resuelta política C-01/C-05; no basta Mockito para probar bloqueo.

Foco obligatorio: invitado no aceptado; id de aporte bajo plan equivocado; retirado que intenta retirar su aporte; meta individual nula; autor ajeno que usa cuenta propia para suplante. Cada caso tiene pruebas en la tarea del servicio correspondiente.

## 8. Fixtures y Postman

Fixtures independientes de semilla: propietario 2, invitado 3, tercero 4; planes S/N; cuenta propia 10 y ajena 11; objetivo 100000.00; aportes A 30000.00/20000.00 y R 10000.00; meta individual null/50000.00. Sin modificar `data.sql`.
En la colección compartida, carpeta `Planes de ahorro` después de cuentas y login: crear plan → comprobar dueño → invitar segundo usuario → aceptar con su token → consultar → aportar desde cuenta propia → consultar progreso → corregir/retirar → comprobar exclusión de R → retirar participante → comprobar conservación de A y retiro propio permitido. Crear otro plan vacío para probar DELETE. Casos de cierre/archivo y limpieza dependen de decisiones pendientes.
Variables: `planId`, `participantId`, `contributionId`, `accountId` (de M2); token de segundo usuario para privacidad/invitaciones. No reutilizar `tokenAdmin` como segundo usuario si la semilla solo tiene ADMIN: definir fixture con `SAVINGS_MANAGE` en la preparación compartida, sin alterar permisos globales para pasar pruebas.
Casos de error con `pm.test`: 400 montos/estado, 401 sin token, 403 sin permiso, 404 ajeno/padre incorrecto, 409 duplicado. Exportar desde Postman; no editar JSON a mano. La política de borrado de historial puede impedir limpieza total: usar datos nuevos tras reiniciar dev y no borrar auditabilidad para limpiar el Runner.

## 9. Seguridad y dependencias

Tres controladores en `controller/rest`; permiso por método y pertenencia en servicios. Sin cambios a las cadenas de seguridad ni MVC.
JWT/Runner depende de `auth-jwt`. Swagger queda diferido: no añadir anotaciones hasta `rest-docs`. El contrato de suma se entrega con pruebas antes de integrar BalanceService.
La parte de evolución del ahorro de `reports` es otro feature del backlog; no se cuela en este plan. Registrar su futura dependencia, sin asignar tareas de otro responsable.

## 10. Alternativas y aprobación

- Elegidos como propuesta: tres servicios, retiro lógico, consultas agregadas; frente a un servicio monolítico que mezclaría reglas de invitación y aportes.
- Se descarta cambiar FK del aporte a plan directo: eliminaría la relación de membresía existente.
- Se descarta retirar automáticamente aportes al retirar participantes: contradice la decisión C-02.
- C-01, C-02b y C-03..C-08 pendientes. Las tablas especifican propuestas sujetas a esa revisión, no autorizaciones finales. C-08 debe definir la guarda y prueba para PUT de aporte retirado, sin convertirlo en activo implícitamente.
- Aprobar primero la spec clarificada, después el plan, y entonces activar tareas. No se ejecutan borradores aunque estén en el primer commit.
