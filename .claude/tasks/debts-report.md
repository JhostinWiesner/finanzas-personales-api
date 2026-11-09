# Informe de implementación: Deudas y abonos

| Campo | Valor |
|-------|-------|
| Slug | `debts` |
| Rama | `feature/rest-debts` |
| Fecha de inicio | 2026-11-04 |
| Alcance autorizado | T00–T09 verificados y cerrados al 2026-11-09 |
| Estado | Implementado (Swagger diferido a rest-docs) |

La validación técnica de T09 se ejecutó el 2026-11-05. El cierre pendiente de T08 se completó el 2026-11-09 mediante generación programática y Newman, por excepción autorizada; ver sección final.

## 1. Análisis de reutilización

| Elemento existente | Uso |
|--------------------|-----|
| `Debt`, `DebtPayment`, `AccessAccount` | Modelo y relaciones; no modificar entidades. |
| `IDebtRepository`, `IDebtPaymentRepository` | Extender repositorios vacíos con filtros, agregados y bloqueo de deuda. |
| `IAccessAccountRepository` | Resolver propietario al crear deuda. |
| `ValidationException`, `EntityNotFoundException`, `ConflictException` | Reglas inválidas, propiedad/no existencia y dependientes. |
| `CurrencyServiceImpl` | Constructor Lombok, separación interfaz/implementación y transacciones. |
| JUnit 5, Mockito, H2 y JaCoCo existentes | Pruebas sin dependencias adicionales. |

No existen servicios financieros de deudas ni fixtures de repositorio reutilizables. Se crearán los previstos en el plan. Los servicios no recibirán DTOs y no se modifica MVC, JWT, M6 ni configuración compartida.

Decisión técnica derivada de RN-10: al mover el origen de deuda, consultar si hay abonos anteriores a la nueva fecha para no invalidar registros existentes. Se añade `existsByDebtIdAndDateBefore` al plan/repositorio; no cambia el modelo.

## 2. Bitácora

| Tarea | Estado | Evidencia |
|-------|--------|-----------|
| T00 | Completa | C-02/C-03 registradas; lote autorizado; `./mvnw clean test`: 175 pruebas, 0 fallos/errores. |
| T01 | Completa | 8 pruebas JPA nuevas; RED por firmas ausentes → GREEN. `./mvnw clean test`: 183 pruebas, 0 fallos/errores. Filtros de propietario/padre, agregados, dependientes y fechas comprobados en H2. |
| T02 | Completa | 48 pruebas unitarias nuevas; RED por servicio ausente → GREEN. `./mvnw clean test`: 231 pruebas, 0 fallos/errores. CRUD privado, límites monetarios, fechas y recálculo de estado comprobados. |
| T03 | Completa | 34 pruebas unitarias de pagos, 4 de transacciones reales y 2 regresiones JPA de saldo. RED por servicio ausente; regresión de saldo falla primero con P/pendiente cero. GREEN final: `./mvnw clean verify`, 271 pruebas, 0 fallos/errores. |

### Revisión final y corrección

Una revisión independiente identificó saldo inconsistente por leer entidad y suma en dos SELECT bajo READ_COMMITTED. Se reprodujo con `DebtPaymentConcurrencyTest.shouldReadBalanceAsOneConsistentSnapshot`: pendiente cero con estado P. Se corrigió mediante una proyección agregada única y filtrada por propietario (`DebtBalanceView`), actualizando spec CA-24, plan y tarea T03. El reporte sigue siendo un resultado de servicio; no se expone JPA por REST.

La prueba usa transacciones coordinadas: obtiene el estado previo, confirma un pago desde otra transacción y verifica la coherencia del saldo. La nueva implementación conserva una instantánea consistente sin bloquear lecturas ni mezclar dos momentos.

## 3. Verificación histórica de T00–T03

| Verificación | Resultado |
|--------------|-----------|
| Baseline | 175 pruebas, sin fallos/errores. |
| Suite final | `./mvnw clean verify`: 271 pruebas, sin fallos, errores ni omitidas. |
| Pruebas nuevas | 96: 10 de repositorios, 48 de servicio de deudas, 34 de servicio de abonos y 4 transaccionales. |
| DebtServiceImpl (JaCoCo) | 100 % instrucciones, líneas, ramas y métodos. |
| DebtPaymentServiceImpl (JaCoCo) | 100 % instrucciones, líneas, ramas y métodos. |
| Empaquetado | WAR generado por verify; sin despliegue. |
| Concurrencia | H2: sobrepago rechazado, rollback y lectura consistente; PostgreSQL no ejecutado. |
| REST / Postman / Swagger | Pendientes; no se agregaron controladores ni DTOs. |

### Trazabilidad del lote

- CA-01..04/08/09: `DebtRepositoryTest`, `DebtServiceImplTest`.
- CA-05..07/21/23: `DebtServiceImplTest` y consulta de fechas de `DebtPaymentRepositoryTest`.
- CA-10..17/22: `DebtPaymentServiceImplTest` y ciclo persistido de `DebtPaymentConcurrencyTest`.
- CA-15 y RN-07: transacciones concurrentes y rollback en `DebtPaymentConcurrencyTest`.
- CA-24: regresión de instantánea y agregados de `DebtRepositoryTest`.
- CA-18..20 requieren endpoints y se validarán en T06/T07; no se dan por completados aquí.

## 4. Límites históricos de T00–T03

- No hay endpoints REST, DTOs, mappers ni pruebas Postman nuevos todavía.
- El feature no está Implementado; T04–T09 siguen pendientes.
- No se ejecutan operaciones de git push, PR ni merge.
- Sin cambios a entidades, MVC, JWT, M6 ni dependencias Maven. La memoria técnica solo refleja los servicios/consultas M5 ahora existentes.
- Antes de desplegar con PostgreSQL, comprobar el bloqueo/concurrencia con ese motor; los resultados de H2 no lo certifican.

## Continuación REST autorizada — 2026-11-05

Se reutilizan SecurityUser, RestExceptionHandler, servicios M5 y MapStruct existente. No se necesitan cambios de entidades, configuración ni dependencias. T04–T09 autorizadas; Postman/JWT y Swagger se verifican por separado antes de declarar entrega completa.

## Verificación técnica de la continuación

- `./mvnw clean verify`: 320 pruebas, cero fallos, errores u omitidas; WAR generado. Log local `.git/m5-final-verify.log`.
- JaCoCo: `DebtServiceImpl` 72/72 líneas y 44/44 ramas; `DebtPaymentServiceImpl` 60/60 líneas y 26/26 ramas. Controladores: 11/11 y 8/8 líneas. Mappers generados: 27/29 y 20/23 líneas; no se alteran exclusiones para aumentar cobertura.
- Revisión independiente read-only de `c099d3b..4cf9e14`: sin hallazgos accionables en DTOs, mappers, permisos, propiedad/padre, saldo y Location contextual.
- Copia temporal de integración con PR #19 `bbdb855` y PR #20 `d91be67`: sus 347 pruebas de base pasan juntas. Conflicto aditivo de semillas en `data.sql` resuelto conservando ambos bloques solo en esa copia; no se cambian ramas ajenas ni esta rama.
- Smoke HTTP con JWT real: 22 requests M5 correctos, incluidos login, cuenta inactiva, 401/403, aislamiento404, abono parcial/exacto, sobrepago400, reapertura al editar y borrado con dependientes409. Los tokens no se imprimen. La aplicación temporal se detuvo al terminar.
- [Guía de Postman](debts-postman.md) preparada con variables, calendario Bogotá, scripts y orden de limpieza. No se encontró Postman/workspace disponible: exportación y Collection Runner pendientes. El smoke HTTP no se presenta como Runner.
- Swagger sigue diferido a `rest-docs`; PostgreSQL y despliegue no ejecutados. MVC, entidades, seguridad y módulos ajenos no se modificaron.

| Tarea | Evidencia |
|-------|-----------|
| T04 | DTOs/mapper y 13 pruebas nuevas; RED por contratos ausentes; clean test GREEN: 284 pruebas, 0 fallos/errores/omitidas. Códigos, campos ignorados, límites y validación cubiertos. Commit identificado por `(debts T04)` en git. |
| T05 | Request/response y mapper de pagos, 6 pruebas nuevas; RED por contratos ausentes; clean test GREEN: 290 pruebas sin fallos/errores/omitidas. Commit identificado por `(debts T05)` en git. |
| T06 | Controlador de deuda y 16 pruebas MockMvc con servicios reales: RED 404 por rutas ausentes; clean test GREEN: 306 pruebas sin fallos/errores/omitidas. CRUD, saldo, aislamiento, permisos por endpoint, Location contextual y ProblemDetail. Swagger diferido a rest-docs. Commit identificado por `(debts T06)` en git. |
| T07 | Controlador anidado y 14 pruebas MockMvc con servicios/repositorios reales: RED 404 por rutas ausentes; clean test GREEN: 320 pruebas sin fallos/errores/omitidas. Parcial/exacto/sobrepago, corrección y reapertura, pagos bajo otro padre, permisos en cada ruta, validación y Location contextual. Commit identificado por `(debts T07)` en git. |

### Estado actual tras T07

- T04 `fcb8474`; T05 `c1de266`; T06 `2b3cd2e`; T07 identificable por el mensaje `feat(debts): expose nested payment endpoints (debts T07)`.
- Se agregaron 49 pruebas en T04–T07 (13 de deuda DTO/mapper, 6 de pagos DTO/mapper, 16 de controlador de deuda y 14 de controlador de pagos).
- Última suite ejecutada: `.\mvnw.cmd clean test`, 320 pruebas, 0 fallos, 0 errores, 0 omitidas. Comprobación de permisos con SecurityUser real; servicios y repositorios reales en H2, sin mocks en las pruebas HTTP.
- CA-18/19/20 se comprueban para las rutas nuevas con seguridad activa; CA-01..17 se complementan con integración HTTP de ciclo de deuda y pago, aislamiento y saldo.
- T08 continúa pendiente: no se ha ejecutado Runner ni exportado la colección desde el workspace compartido. JWT no está integrado en esta rama y estas pruebas no certifican tokens reales.
- T09 continúa pendiente de verificación final global y de sus dependencias. No se cambia spec/plan/tasks a Implementado. Swagger espera rest-docs; PostgreSQL y despliegue no se ejecutaron.
- No se tocaron entidades, MVC, configuración de seguridad, servicios existentes ni dependencias; sin push, PR ni merge.

## Reanudación en Linux — 2026-11-06

Se recuperó el historial local de `Documentos/PROYECTO` hasta `abecc24` en el workspace Cnet. La copia original no se modifica. La primera suite completa de continuación (`bash mvnw clean test`, `/tmp/m6-validation.log`) terminó con 324 pruebas, cero fallos, errores u omitidas: conserva las 320 pruebas existentes y agrega cuatro consultas M6. No se reimplementaron T04–T07 de deudas.

Postman CLI 1.76.0 está instalado; `postman whoami` informa que no existe sesión autenticada. No hay herramientas Postman MCP expuestas. Se solicitó a la persona iniciar sesión y facilitar el workspace compartido, mientras continúa el trabajo de M6. T08 no se marca completa: la guía y las pruebas HTTP anteriores no equivalen a exportar la colección compartida ni ejecutar su Runner. T09 mantiene pendientes externos explícitos. Swagger continúa diferido a `rest-docs`; no se agregan anotaciones que no compilan sin su dependencia. No se acredita PostgreSQL ni despliegue.

## Cierre y verificación final — 2026-11-09

- **Estado global:** Implementado. La implementación base de M5 ya reside en develop, y la revisión actual añade RF22.
- **Suite Maven:** `clean verify` arroja 1061 tests con 0 fallos (build verde integral).
- **Postman y Newman:** El usuario autorizó la excepción de generar el JSON de Postman mediante `node src/test/postman/generate-debts-savings.cjs` (script probado mediante `node --test src/test/postman/generate-debts-savings.test.cjs`, 4/4 pruebas verdes). La colección completa `src/test/postman/finanzas-personales.postman_collection.json` fue ejecutada con Newman 6.2.3 (`npx --yes newman@6.2.3 run src/test/postman/finanzas-personales.postman_collection.json`), completando 310 requests y 807 assertions con 0 fallos (la carpeta `4 - Deudas` cuenta con 46 requests). Las demás carpetas, logins y variables se mantuvieron intactos.
- **Pendientes resueltos:** JWT y M2 están completamente integrados y operativos. Se deja constancia de que no hubo exportación desde workspace web de Postman (validado vía Newman).
- **Notas de alcance diferido:** Las anotaciones de Swagger/OpenAPI quedan diferidas a `rest-docs`. Despliegue en servidor externo y PostgreSQL se mantienen fuera de alcance.

### Cierre de Swagger — 2026-11-09

Anotaciones del módulo completadas con la infraestructura rest-docs integrada. Ver [informe de revisión T06](review-debts-savings-report.md): compilación sin tests y comprobación HTTP del descriptor/UI. Esta continuación no ejecuta JUnit/Newman ni altera la lógica del módulo.
