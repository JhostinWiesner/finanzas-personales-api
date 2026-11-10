# Informe: review-debts-savings

Estado: Implementado. Rama desde develop6cb9755. C-01 resuelta por Juan José: meses completos y null al vencer; divisor mínimo1 si vigente con menos de un mes. Validación técnica e integral completada con Maven y Newman. No push/PR/merge.

## Reutilización

Se reutilizan `UpcomingDebt`/`UpcomingDebtResponse`/`UpcomingDebtView` y `IDebtRepository.findPendingDueUntil`, interfaces y servicios M5/M6, permisos y SecurityUser/JWT, excepciones/ProblemDetail, agregado de aportes por participante, bloqueo de plan y fixtures existentes. Sin cambios a entidades, MVC ni dependencias. Las lecturas de resumen/progreso usan REPEATABLE_READ para mantener coherentes sus agregados; no se crea un reloj global que compita con el refactor de Jhostin. Se preservan intactas las carpetas y variables ajenas de la colección de Postman.

## Bitácora

- Preparación: cinco tareas, diseño y spec actualizados con C-01. Los dos documentos sin commit de la rama M6 antigua se preservaron en stash identificado por fecha2026-11-09.

- T01: RED 3 aserciones400 por ruta ausente; primer intento GREEN detectó fixture con rol transitorio, corregido reutilizando USER persistido. Tests finales HTTP usan JWT real. clean test:1038 pruebas,0 fallos/errores/omitidas. Resumen agregado privado, múltiples abonos, tiposD/A, ventana y ceros; validación de actor/cuenta en servicio. Log local TEMP/review-t01-suite.log.

- T02: RED3 pruebas HTTP por campos ausentes y RED de compilación por método mensual ausente. GREEN clean test1052 pruebas,0 fallos/errores/omitidas. 11 ejemplos de calendario con fechas fijas y3 HTTP con servicios reales. remainingAmount no negativo; monthlyRequired usa meses completos, CEILING a2decimales, null vencida; nombre del participante sin datos sensibles. Lectura REPEATABLE_READ para agregados/metas. Log TEMP/review-t02-suite.log.
- Ruling: método puro interno monthlyRequired(remaining,today,deadline) probado desde mismo paquete; evita introducir reloj global en conflicto con refactor pendiente de Jhostin. Se conserva el total agregado SQL, no se suman entidades Java.

- T03: RED2 fallos (me interpretado como id400), GREEN clean test1058 pruebas,0 fallos/errores/omitidas. Seis escenarios de salida propia con estados, repetición, propietario/ajeno,401/403 y conservación/retiro de aportes propios. Se conserva ruta de administración de terceros; spec/modelo actualizados para excepción propia RF30. Log TEMP/review-t03-suite.log.
- Revisión independiente estática: sin defectos funcionales; pide acreditar concurrencia nueva con transacciones reales (los tests HTTP tienen transacción exterior). Se subsanó con evidencia en H2. Contradicción documental CA-06 sobre cero versus null vencida: prevalece C-01 y se corrigió la redacción, sin cambiar comportamiento.

- T04: Excepción local autorizada por Juan José el 2026-11-09 ejecutada. Generación programática de las carpetas `4 - Deudas` (46 requests) y `5 - Planes de ahorro` (78 requests) en `src/test/postman/finanzas-personales.postman_collection.json` mediante script reproducible `src/test/postman/generate-debts-savings.cjs`. Se añadió únicamente el login auxiliar de Mateo en carpeta `0 - Login`. Pruebas unitarias del generador (`node --test src/test/postman/generate-debts-savings.test.cjs`) en verde (4/4 passed). Dos hallazgos de revisión corregidos (RED3 → GREEN4): recálculo dinámico de fechas en prerrequest script a pesar de `runTag` persistido, y prueba de `PUT` de aporte retirado (`R`) con participante aceptado en plan activo antes de nuevo aporte y cierre. Ejecución de la colección completa en Newman 6.2.3: 310 requests, 807 assertions, 0 fallos. No se afirma exportación de workspace de Postman.

- T05: Cierre documental y verificación final consolidada el 2026-11-09. `./mvnw clean verify` en verde con 1061 tests (0 fallos). Pruebas de regresión, smoke WAR y verificación de compatibilidad con MVC/JWT ejecutadas con éxito.

## Verificación técnica final (T05)

- `./mvnw clean verify`: 1061 pruebas, 0 fallos, 0 errores, 0 omitidas; WAR generado. 27 casos adicionales respecto a develop 1034. Log local TEMP/review-closure-verify.log.
- Concurrencia nueva: `DebtPaymentConcurrencyTest.summarySnapshot`, `PlanContributionConcurrencyTest.progressSnapshot` y `voluntaryWithdrawalSerializesContribution`. Las dos primeras fallan al sustituir temporalmente REPEATABLE_READ por READ_COMMITTED (lista desaparecida y suma global discrepante). Restaurado REPEATABLE_READ: las tres pasan. Sin transacción de test envolvente; dos transacciones reales coordinadas con latches, en H2. No acredita PostgreSQL ni despliegue en producción.
- Se reutilizó fixture de DebtPaymentConcurrencyTest en lugar de crear otro contexto de Spring; registrado en tareas. La coordinación intercepta la consulta tras una lectura SQL real; la consulta de totales real también se valida en HTTP/JPA.
- Revisión independiente read-only: sin defectos funcionales. Carencia de evidencia de concurrencia subsanada con los tres casos anteriores. Redacción de CA-06 corregida para mantener null en metas vencidas incluso si restante0, conforme a C-01.
- JaCoCo: DebtServiceImpl83/83 líneas y46/46 ramas; SavingsPlanServiceImpl106/112 líneas y52/74 ramas; PlanParticipantServiceImpl91/95 líneas y32/40 ramas. Controladores afectados100% líneas: Debt17/17, Savings23/23, Participant27/27; rama de invitación2/2. Sin alterar exclusiones ni umbrales.
- WAR ejecutado temporalmente en18091 y detenido al terminar:27 requests HTTP con JWT real previos correctos, resumen/abonos/privacidad, campos RF25/RF28, salida propia RF30, conservación de aporte, saldo M2 antes/aporte/retiro y recuperación del saldo. GET login MVC200 con token CSRF. Script local TEMP/review-financial-smoke.py; no imprime tokens.
- Newman 6.2.3: colección completa verificada de principio a fin (310 requests, 807 assertions, 0 fallos). Node --test del generador: 4 tests pasados de 4. No se afirma exportación de workspace.
- Comandos reproducibles (documentados en README.md):
  - Ejecución de tests del generador: `node --test src/test/postman/generate-debts-savings.test.cjs`
  - Generación de carpetas Postman: `node src/test/postman/generate-debts-savings.cjs`
  - Ejecución de colección Newman: `npx --yes newman@6.2.3 run src/test/postman/finanzas-personales.postman_collection.json --env-var baseUrl=http://localhost:8080/finanzas-personales`
- Swagger sigue diferido a rest-docs; sin cambios a entidades, MVC, seguridad global, semilla, dependencias ni módulos de compañeros. No push, PR, merge ni despliegue.

- Cierre delegado en dos agentes de Antigravity mediante agy CLI; coordinador revisó alcance, cifras, nombres de carpetas y coherencia documental. No se delegaron commits ni operaciones remotas.

- Commit T04: `6d424a9`, colección, generador idempotente, cuatro pruebas Node y excepción documentada. Cierre T05: instrucciones README, estados M5T08/T09 y M6T14/T15 e informes actualizados. Verificación final de carpetas/logins/variables originales preservados y tokens vacíos en el JSON versionado. Aplicación temporal18091 detenida.

## T06 — Swagger M5/M6 — 2026-11-09

- Infraestructura rest-docs ya integrada en develop1cbf2be (springdoc3.2.0); rama feature/rest-docs-debts-savings. Usuario solicitó completar sus controladores siguiendo la guía del equipo.
- Trabajo delegado en dos agentes Antigravity: anotaciones de cinco controladores y actualización de matriz de completitud. Coordinador contrastó códigos con servicios, incluyó404 por cuenta desaparecida y200 de reinvitación, y precisó descripción de borrado con historial. Sin cambios de DTOs, servicios, repositorios, seguridad, dependencias ni Postman.
- M5: Deudas7 y Abonos5; M6: Planes8, Participantes10 y Aportes6. Total36 operaciones documentadas con @Tag, @Operation, @ApiResponse, bearerAuth y SecurityUser oculto. Se explican resumen/ventana30d, avance/cuota por meses completos, historial propio mine=true, retiro voluntario y reinvitación200/201.
- OpenApiDocsIntegrationTest actualizado a93 operaciones,87 protegidas,6 públicas y17 etiquetas; garantías de esquema, errores, principal y seguridad conservadas. No se ejecutó JUnit/Newman por preferencia de rapidez de Juan José. Comando para que el usuario ejecute los tests dirigidos: `.\mvnw.cmd -Dtest=OpenApiDocsIntegrationTest test`.
- `.\mvnw.cmd -DskipTests package`: BUILD SUCCESS, tests omitidos explícitamente y WAR generado. Log local TEMP/swagger-m5-m6-package.log. No se reporta cobertura nueva: JaCoCo encontró datos anteriores de otra compilación y no certifica este cambio.
- Comprobación HTTP del WAR en18093: /v3/api-docs200, Swagger UI/HTML/CSS200. Descriptor validado frente a la matriz:93 operaciones,17 tags con descripción,87 bearer y6 públicas;36M5/M6 con resumen, códigos exactos, esquemas de éxito, ProblemDetail en errores y401/204 sin cuerpo; ningún principal interno expuesto. Validación local TEMP/swagger-m5-m6-check.py.
- Comprobación estática adicional: al retirar exclusivamente imports/anotaciones Swagger, los cinco controladores son idénticos a su versión base en rutas, permisos y lógica. Sin publicación, merge a rama compartida ni despliegue.
