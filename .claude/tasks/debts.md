# Tasks: Deudas y abonos

| Campo | Valor |
|-------|-------|
| Slug | `debts` |
| Plan | [Deudas y abonos](../plan/debts.md) |
| Spec | [Deudas y abonos](../specs/debts.md) |
| Responsable | C — Juan José Aponza |
| Estado | Implementado — Swagger M5/M6 completado en revisión T06 |
| Última actualización | 2026-11-09 |
| Rama | `feature/rest-debts` |

## Condición de ejecución

T00–T03 se completaron el 2026-11-04. El 2026-11-05 Juan José pidió terminar lo asignado y autorizó continuar T04–T09, con dependencias externas verificadas antes de afirmar entrega completa.

Orden: repositorios → servicios y pruebas → DTOs/mappers → controladores → Postman → verificación.
Una tarea autorizada por iteración, pruebas en el mismo commit. Antes de cada commit de implementación: `./mvnw clean test` (PowerShell: `.\mvnw.cmd clean test`); al cerrar: `./mvnw clean verify`. No tocar MVC, módulos ajenos ni archivos generados a mano.

Para cada tarea de código: escribir primero pruebas con los casos nombrados, comprobar el fallo por comportamiento ausente, implementar lo mínimo, ejecutar pruebas específicas y suite completa. No inventar fallos para comportamientos existentes. Registrar evidencia real en el informe final.

Los comandos de git push, PR y merge los ejecuta la persona, según las convenciones del equipo.

## Progreso

- [x] T00 — Aclarar la spec y aprobar el plan
- [x] T01 — Consultas de deuda y pagos con aislamiento
- [x] T02 — Servicio CRUD de deudas y saldo
- [x] T03 — Servicio de pagos, cierre y reapertura
- [x] T04 — DTOs y mapper de deudas
- [x] T05 — DTOs y mapper de abonos
- [x] T06 — Controlador REST de deudas
- [x] T07 — Controlador REST anidado de abonos
- [x] T08 — Carpeta de Postman de deudas
- [x] T09 — Verificación e informe final

---

## T00 — Aclarar la spec y aprobar el plan

**Cubre:** C-02/C-03; todos los criterios

**Depende de:** —

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `.claude/specs/debts.md`
- `.claude/plan/debts.md`
- `.claude/tasks/debts.md`

**Cambios**

Decisiones recibidas: se permite total >= abonado con recálculo, vencimiento >= origen y abono entre origen y hoy. Se registra la autorización de ejecutar T01–T03; las demás tareas continúan pendientes.

**Validación**

Enlaces y trazabilidad completos; ninguna pregunta abierta en la spec antes de autorizar código.
Documentos actualizados con las respuestas expresas y el lote autorizado. Validar baseline con clean test antes del commit documental.


**Commit previsto:** `docs(debts): clarify and approve debt design (debts T00)`

---

## T01 — Consultas de deuda y pagos con aislamiento

**Cubre:** E1/E2/E6/E7/E8; RN-01/04/07; CA-01/03/04/14

**Depende de:** T00

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/repository/IDebtRepository.java`
- `src/main/java/com/icesi/repository/IDebtPaymentRepository.java`
- `src/test/java/com/icesi/repository/DebtRepositoryTest.java`
- `src/test/java/com/icesi/repository/DebtPaymentRepositoryTest.java`

**Cambios**

Agregar las firmas del §5 del plan, suma COALESCE y selección de deuda con PESSIMISTIC_WRITE. Usar @DataJpaTest y fixtures propios. Comprobar suma exacta/cero, usuario ajeno y pago de otro padre.

**Validación**

DebtRepositoryTest y DebtPaymentRepositoryTest pasan; 100000.00 con dos pagos 30000.00/20000.00 suma 50000.00.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(debts): add owned queries and payment aggregates (debts T01)`

---

## T02 — Servicio CRUD de deudas y saldo

**Cubre:** E1..E6; HU-01/02; RN-01..07

**Depende de:** T01

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/service/IDebtService.java`
- `src/main/java/com/icesi/service/impl/DebtServiceImpl.java`
- `src/main/java/com/icesi/service/result/DebtBalance.java`
- `src/test/java/com/icesi/mocks/DebtServiceImplTest.java`

**Cambios**

Implementar las firmas del §6. Resolver propietario desde AccessAccount; estado inicial P. DTOs no entran al servicio. Probar CRUD, excepciones, total >= abonado y fechas según T00, borrado con dependientes 409 y saldo derivado.

**Validación**

DebtServiceImplTest prueba 404 ajeno en cada operación, listas vacías, rechazo con pagos y comparación BigDecimal por valor.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(debts): implement debt lifecycle and balance (debts T02)`

---

## T03 — Servicio de pagos, cierre y reapertura

**Cubre:** E7..E11; CA-10..17; RN-04/05/07/08

**Depende de:** T02

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/service/IDebtPaymentService.java`
- `src/main/java/com/icesi/service/impl/DebtPaymentServiceImpl.java`
- `src/test/java/com/icesi/mocks/DebtPaymentServiceImplTest.java`
- `src/test/java/com/icesi/repository/DebtPaymentConcurrencyTest.java`

**Cambios**

Crear/corregir/borrar pagos bajo bloqueo de deuda, recalcular estado y conservar atomicidad. Probar abono parcial, exacto, excesivo; reducción/eliminación que reabre; padre incorrecto; rollback. Prueba de concurrencia con dos transacciones, sin mocks del bloqueo.

Corrección surgida en la revisión del lote: CA-24 requiere saldo consistente bajo concurrencia. Extender `IDebtRepository` con la proyección nueva `repository/projection/DebtBalanceView.java`, actualizar `DebtServiceImpl.getBalance`, su prueba unitaria y `DebtRepositoryTest`; añadir la regresión coordinada a `DebtPaymentConcurrencyTest`. La prueba falla primero con la implementación de dos lecturas y pasa con un único SELECT. Se incluye en T03 para cerrar la tanda con cuatro commits, sin alterar el contrato REST.

**Validación**

Pendiente 60000.00 y dos pagos concurrentes de 40000.00 nunca sobrepagan; abono total cierra y corrección reabre.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(debts): enforce payment balance and reopening (debts T03)`

---

## T04 — DTOs y mapper de deudas

**Cubre:** E1..E6; CA-05/06/20

**Depende de:** T02

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/dto/request/DebtRequest.java`
- `src/main/java/com/icesi/dto/response/DebtResponse.java`
- `src/main/java/com/icesi/dto/response/DebtBalanceResponse.java`
- `src/main/java/com/icesi/mapper/DebtMapper.java`
- `src/test/java/com/icesi/mapper/DebtMapperTest.java`

**Cambios**

Crear records del §3, validaciones y dos métodos MapStruct. Ignorar propietario/id/estado/pagos de entrada; probar códigos String/Character y salida sin contraseñas/relaciones completas.

**Validación**

Mapper y Bean Validation rechazan precisión excesiva y tipo inválido; no asignan relaciones ni id por entrada.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(debts): add debt DTOs and mapping (debts T04)`

---

## T05 — DTOs y mapper de abonos

**Cubre:** E7..E11; CA-13/14

**Depende de:** T03

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/dto/request/DebtPaymentRequest.java`
- `src/main/java/com/icesi/dto/response/DebtPaymentResponse.java`
- `src/main/java/com/icesi/mapper/DebtPaymentMapper.java`
- `src/test/java/com/icesi/mapper/DebtPaymentMapperTest.java`

**Cambios**

Crear request/response del §3; ignorar id/deuda al entrar y aplanar debt.id al salir. Probar monto y fecha obligatorios.

**Validación**

Mapper conserva monto/fecha, aplana debtId y no acepta una deuda desde el body.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(debts): add payment DTOs and mapping (debts T05)`

---

## T06 — Controlador REST de deudas

**Cubre:** E1..E6; CA-01..09/18..20

**Depende de:** T04

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/controller/rest/DebtRestController.java`
- `src/test/java/com/icesi/controller/rest/DebtRestControllerTest.java`

**Cambios**

Usar @Valid, SecurityUser, @PreAuthorize y ResponseEntity; delegar reglas al servicio. Construir saldo response desde DebtBalance. Añadir pruebas MockMvc autenticadas con SecurityUser mientras llega JWT. Swagger solo si rest-docs ya existe.

**Validación**

200/201+Location/204/400/401/403/404/409; cuerpo JSON de errores; propietario no controlable por body.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(debts): expose debt REST endpoints (debts T06)`

---

## T07 — Controlador REST anidado de abonos

**Cubre:** E7..E11; CA-10..20

**Depende de:** T05/T06

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/main/java/com/icesi/controller/rest/DebtPaymentRestController.java`
- `src/test/java/com/icesi/controller/rest/DebtPaymentRestControllerTest.java`

**Cambios**

Implementar rutas anidadas exactas, validación, permisos y respuestas. Probar que cambiar debtId no permite leer/editar pagos de otra deuda. Swagger condicionado a rest-docs.

**Validación**

POST devuelve Location anidado; PUT reabre deuda según CA-17; DELETE 204; errores 400/401/403/404.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `feat(debts): expose nested payment endpoints (debts T07)`

---

## T08 — Carpeta de Postman de deudas

**Cubre:** Todas las HU y §9 del plan

**Depende de:** T07 + auth-jwt operativo

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `src/test/postman/finanzas-personales.postman_collection.json`
- `.claude/tasks/debts-postman.md` (preparación de escenarios mientras se obtiene acceso al workspace; no sustituye el Runner)

**Cambios**

Trabajar la carpeta Deudas en el workspace compartido y exportarla, sin editar JSON a mano. Crear recursos dinámicamente; variables de colección y pm.test; cleanup pagos antes de deuda. No modificar carpetas ajenas.

**Validación**

Runner desde login: parcial/exacto/sobrepago/reapertura, propietario ajeno, permisos y limpieza. Registrar resultados reales; no inventar que se ejecutó.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.


**Commit previsto:** `test(debts): add debt Postman scenarios (debts T08)`

---

## T09 — Verificación e informe final

**Cubre:** Toda la spec

**Depende de:** T08; Swagger diferido si falta rest-docs

**Archivos previstos** (crear si no existen; modificar si ya existen al ejecutar)

- `.claude/tasks/debts-report.md`
- `.claude/specs/debts.md`
- `.claude/plan/debts.md`
- `.claude/tasks/debts.md`
- `AGENTS.md` y `.claude/memory/architecture.md` (índice y estado real de las capas implementadas)

**Cambios**

Ejecutar clean verify, medir JaCoCo, revisar todas las HU/CA/RN y regresión MVC. Registrar restricciones de H2 y resultado de concurrencia PostgreSQL si se dispone; no afirmar despliegue sin hacerlo. Documentar Swagger cuando esté disponible.

**Validación**

Build verde, pruebas de servicios y consultas, Runner exitoso; ningún criterio abierto. Solo entonces marcar Implementado. Si Swagger sigue diferido, registrar pendiente y no afirmar entrega completa de documentación API.
Ejecutar `./mvnw clean test` antes de cerrar. No marcar la tarea hecha con pruebas en rojo.
Ejecutar además `./mvnw clean verify` y registrar la cobertura medida, sin excluir clases para subir el porcentaje.

**Commit previsto:** `docs(debts): record verification results (debts T09)`

## Entrega y seguimiento

- Dependencias de auth-jwt/Swagger/Postman se verifican en el momento de ejecutar; las secciones objetivo de memory no prueban que existan.
- Si aparece un caso no especificado, volver a clarify; no ampliar el alcance por cuenta propia.
- Estados finales y reporte solo reflejan trabajo realizado. Este primer commit no completa ninguna tarea de implementación.

## Cierre de implementación y verificación — 2026-11-09

- **Estado de entrega:** Implementado (código base M5 en develop; revisión feature agrega RF22/RF25/RF28/RF30).
- **Verificación de backend:** `./mvnw clean verify` ejecuta 1061 pruebas con 0 fallos y 0 errores.
- **Colección de Postman:** Usuario autorizó excepción de generación programática mediante script en Node.js (`src/test/postman/generate-debts-savings.cjs`) y validación de generación con `node --test src/test/postman/generate-debts-savings.test.cjs` (4/4 tests verdes).
- **Ejecución Newman:** Colección completa ejecutada con `npx --yes newman@6.2.3 run src/test/postman/finanzas-personales.postman_collection.json` resultando en 310 requests, 807 assertions, 0 fallos (M5 cuenta con 46 requests; login Mateo integrado, variables y carpetas de otros módulos intactas).
- **Alcance y dependencias:** Autenticación JWT integrada operando con logins en Postman; Swagger/OpenAPI fuera de alcance y diferido a `rest-docs`; PostgreSQL y despliegue fuera de alcance (no ejecutados). No se afirma exportación directa desde el workspace de Postman.
