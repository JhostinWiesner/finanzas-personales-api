# Informe de implementación: Planes de ahorro

Fecha: 2026-11-06. Rama: `feature/rest-savings-plans`.

**Código M6 y Postman verificados al 2026-11-09 (T00–T15 completos).** Estado: `Implementado` (Swagger diferido a rest-docs; no PostgreSQL ni despliegue).

## Análisis de reutilización

- Se reutilizaron SavingsPlan, PlanParticipant y PlanContribution sin cambiar entidades; SecurityUser, excepciones y RestExceptionHandler; patrón REST/MapStruct, pruebas HTTP y seguridad existentes de M5.
- Se ampliaron exclusivamente los tres repositorios M6. Las cuentas financieras se resuelven con findById y validación explícita de propietario, sin modificar M2.
- Se crearon los tres servicios, resultados calculados, DTOs, mappers y controladores previstos. No se implementaron BalanceService, JWT ni infraestructura Swagger.
- Se recuperaron los commits hasta abecc24 de Documentos/PROYECTO; esa copia quedó intacta.
- C-01..C-09 ya estaban resueltas y la ejecución autorizada. El texto de T00 «Resolver C-09» estaba desactualizado frente a la ronda 3; no se volvió a preguntar.

## Bitácora por tarea

Cada commit se hizo después de su propio `bash mvnw clean test` verde. El wrapper no tiene permiso ejecutable en esta copia; invocarlo con bash ejecuta el mismo Maven Wrapper. Java 21 disponible, compilación configurada para Java 17.

| Tarea | Commit | Pruebas de toda la suite | Cambio |
|-------|--------|--------------------------|--------|
| T01 | `de88b8b` | 324 | add owned plan and membership queries |
| T02 | `8e4c574` | 325 | add active contribution aggregates |
| T03 | `df6acca` | 329 | implement plan creation and progress |
| T04 | `b1f9bf1` | 341 | implement participant lifecycle |
| T05 | `f0cdca7` | 348 | enforce plan lifecycle rules |
| T06 | `788e07d` | 361 | implement private contributions and withdrawals |
| T07 | `afd32e0` | 376 | add plan DTOs and mapper |
| T08 | `b21c1d4` | 387 | add participant DTOs and mapper |
| T09 | `bfc91d8` | 396 | add contribution DTOs and mapper |
| T10 | `4067a09` | 396 | define progress and invitation responses |
| T11 | `41ec295` | 409 | expose plan REST endpoints |
| T12 | `eb83300` | 421 | expose participation REST endpoints |
| T13 | `663caf2` | 431 | expose contribution REST endpoints |

T00 se verificó contra la aprobación existente. T14 sigue pendiente. T15 tiene completa su comprobación técnica local y pendiente el cierre de entrega asociado a Runner.

## Evidencia de pruebas

- `bash mvnw clean test`: **431 pruebas, 0 fallos, 0 errores, 0 omitidas**, BUILD SUCCESS (`/tmp/m6-final-clean-test.log`).
- `bash mvnw clean verify`: **431 pruebas, 0 fallos, 0 errores, 0 omitidas**, BUILD SUCCESS (`/tmp/m6-final-clean-verify.log`). Genera `target/finanzas-personales.war` y el reporte JaCoCo.
- 111 casos M6 añadidos entre repositorios, servicios, mappers/validaciones, controladores y concurrencia. MockMvc usa `SecurityUser` con los servicios reales; no equivale a JWT real.
- Cuatro pruebas H2 con transacciones reales: cierre confirmado serializa nuevas contribuciones; retiros concurrentes son idempotentes; falla de membresía automática revierte creación; rollback tras flush conserva aporte A y suma activa. Esto no acredita PostgreSQL.
- RED T02: consultas inexistentes (`/tmp/m6-t02-red.log`). RED de ensamblado: contratos/DTOs/servicios ausentes (`/tmp/m6-t03-dto-red.log`, `/tmp/m6-services-red.log`); no se presentan como fallos de negocio ejecutados.
- RED de regresión CA-17: un fallo por 404 en vez de 400 (`/tmp/m6-ca17-red.log`). RED de privacidad: tres fallos por 400 en vez de 404 (`/tmp/m6-privacy-red.log`). Las suites posteriores verificaron las correcciones.

## Cobertura JaCoCo medida

Reporte: `target/site/jacoco/index.html` / `jacoco.xml`, generado por clean verify. Se conservan las exclusiones preexistentes de entidades/aplicación; no se añadieron exclusiones ni se modificaron umbrales.

| Clase M6 | Líneas | Ramas |
|----------|--------|-------|
| PlanContributionMapperImpl | 95.24% (40/42) | 87.50% (14/16) |
| PlanContributionRestController | 100.00% (15/15) | No aplica |
| PlanContributionServiceImpl | 96.47% (82/85) | 78.12% (25/32) |
| PlanParticipantMapperImpl | 100.00% (28/28) | 100.00% (8/8) |
| PlanParticipantRestController | 100.00% (26/26) | 100.00% (2/2) |
| PlanParticipantServiceImpl | 95.24% (80/84) | 76.47% (26/34) |
| SavingsPlanMapperImpl | 100.00% (32/32) | 100.00% (14/14) |
| SavingsPlanRestController | 100.00% (23/23) | No aplica |
| SavingsPlanServiceImpl | 94.39% (101/107) | 69.44% (50/72) |
| **Total de estas nueve clases** | **96.61% (427/442)** | **78.09% (139/178)** |

## Trazabilidad y decisiones

| Reglas | Evidencia principal |
|--------|--------------------|
| CA-01..09, 24..26, 30, 33 | SavingsPlanServiceImplTest, SavingsPlanRepositoryTest y SavingsPlanRestControllerTest |
| CA-10..14, 23, 31 | PlanParticipantServiceImplTest, PlanParticipantRepositoryTest y PlanParticipantRestControllerTest |
| CA-15..23, 32, 33 | PlanContributionServiceImplTest, PlanContributionRepositoryTest y PlanContributionRestControllerTest |
| CA-27..29 | Matrices de seguridad por método en los tres controladores, validación y ProblemDetail |
| Precisión, relaciones y privacidad DTO | Los tres MapperTest con Bean Validation y códigos Character/String |
| Atomicidad y serialización | PlanContributionConcurrencyTest |

- RN-07/RF30 es vinculante para **membresías**: solo el propietario puede retirarlas; un miembro accepted recibe 403 si intenta retirarse. Nunca se retira al propietario. El texto ambiguo de T04 se interpreta frente a la spec/modelo.
- **Aportes propios** conservan lectura/retiro tras withdrawn, reinvitación invited y planes C/R; el historial no concede lectura de aportes ajenos. Retirar membresía no altera sus aportes A.
- C-07: con historial de aportes nunca cambia modalidad. Sin aportes, S→N se bloquea por otras membresías invited/accepted, no por rejected/withdrawn históricas; regresión incluida.
- El contrato existente de invite conserva firma: el alta persiste el candidato recibido y le asigna id; reinvitar retorna la fila histórica y deja el candidato sin persistir. El controlador distingue 201+Location y 200 sin repositorios.
- El cálculo usa agregados de aportes A y porcentaje real con HALF_UP a dos decimales, sin cierre automático. Las fechas usan America/Bogota.
- El agregado ofrecido a M2 es `sumActiveContributionsByAccount(financialAccountId)`: incluye aportes A aunque el plan sea C/R o la membresía esté retirada. M6 valida cuenta propia activa al crear/editar; disponibilidad de fondos sigue diferida por decisión aprobada.

## Regresión MVC y alcance

Prueba HTTP local del WAR empaquetado en puerto 19086 con H2 aislada (`/tmp/m6-live-smoke.log`): `GET /finanzas-personales/mvc/auth/login` → 200, formulario con token CSRF; `GET /finanzas-personales/mvc/admin/users` sin sesión → 302 al login MVC; `GET /finanzas-personales/rest/savings-plans` sin autenticación → 401 sin cuerpo. Aplicación detenida después de comprobarlo. No se acredita un login JWT ni un recorrido MVC autenticado con este smoke.

No se modificaron MVC, plantillas, entidades, seguridad global, data.sql, pom.xml ni módulos ajenos. Los controladores M6 cubren E1–E22 con permiso SAVINGS_MANAGE en cada método. Revisión final independiente de los archivos preparados: sin nuevos defectos funcionales; el update exitoso de aportes está cubierto por MockMvc con servicios reales.

## Pendientes externos y cierre — registro histórico del 2026-11-06

- Postman CLI instalado pero sin sesión autenticada/workspace accesible. No se editó JSON manualmente ni se acredita carpeta compartida, exportación o Runner.
- JWT no está integrado en esta rama: las pruebas con SecurityUser no prueban firma/expiración/token real. Se necesita auth-jwt para el Runner autenticado.
- Swagger continúa diferido a rest-docs, ausente del classpath. No se añadieron anotaciones/dependencias por cuenta propia.
- Falta verificar el saldo real con el endpoint M2 cuando exista/integren el agregado; no se presenta la suma de aportes como prueba de BalanceService.
- No hubo push, PR, merge ni publicación. El cierre `Implementado` se reserva para completar los entregables pendientes.

## Cierre y verificación final — 2026-11-09

- **Estado global:** Implementado. La base de M6 ya está en develop y la revisión feature añade RF25, RF28 y RF30.
- **Reglas implementadas (cuota vencida validada con JUnit; flujo activo contrastado con Newman):**
  - Cuota mensual para meta vigente usa meses completos restantes (`max(1, meses_completos)`), redondeo `CEILING` a 2 decimales; retorna `null` si la fecha objetivo venció.
  - Respuesta de progreso y participantes expone `participantName`.
  - Participante `accepted` retirado voluntariamente conserva sus aportes en el acumulado del plan y mantiene acceso para consultar/retirar aportes propios.
  - Operación de archivado en M2 utiliza `PUT /rest/accounts/{id}` con `status: "R"`.
- **Resultados de ejecución:**
  - Backend: `./mvnw clean verify` con 1061 tests ejecutados, 0 fallos.
  - Generador Postman: `node src/test/postman/generate-debts-savings.cjs` validado con `node --test src/test/postman/generate-debts-savings.test.cjs` (4/4 tests verdes).
  - Newman 6.2.3: `npx --yes newman@6.2.3 run src/test/postman/finanzas-personales.postman_collection.json` con 310 requests y 807 assertions, 0 fallos. Carpeta `5 - Planes de ahorro` completó 78 requests exitosos junto con el login de Mateo.
- **Notas de alcance diferido y transparencia:**
  - JWT y M2 están completamente integrados y operativos.
  - Swagger/OpenAPI diferido a `rest-docs`.
  - PostgreSQL y despliegue fuera de alcance.
  - Sin exportación manual desde workspace (validación vía script generador y Newman autorizada por usuario).

### Cierre de Swagger — 2026-11-09

Anotaciones del módulo completadas con la infraestructura rest-docs integrada. Ver [informe de revisión T06](review-debts-savings-report.md): compilación sin tests y comprobación HTTP del descriptor/UI. Esta continuación no ejecuta JUnit/Newman ni altera la lógica del módulo.
