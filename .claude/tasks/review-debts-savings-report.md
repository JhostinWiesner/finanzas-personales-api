# Informe: review-debts-savings

Estado: en curso. Rama desde develop6cb9755. C-01 resuelta por Juan José: meses completos y null al vencer; divisor mínimo1 si vigente con menos de un mes. No push/PR/merge.

## Reutilización

Se reutilizan `UpcomingDebt`/`UpcomingDebtResponse`/`UpcomingDebtView` y `IDebtRepository.findPendingDueUntil`, interfaces y servicios M5/M6, permisos y SecurityUser/JWT, excepciones/ProblemDetail, agregado de aportes por participante, bloqueo de plan y fixtures existentes. Sin cambios a entidades, MVC ni dependencias. Las lecturas de resumen/progreso usarán REPEATABLE_READ para mantener coherentes sus agregados; no se crea un reloj global que compita con el refactor de Jhostin. Postman compartido pendiente de acceso; no editar JSON exportado manualmente.

## Bitácora

- Preparación: cinco tareas, diseño y spec actualizados con C-01. Los dos documentos sin commit de la rama M6 antigua se preservaron en stash identificado por fecha2026-11-09.

- T01: RED 3 aserciones400 por ruta ausente; primer intento GREEN detectó fixture con rol transitorio, corregido reutilizando USER persistido. Tests finales HTTP usan JWT real. clean test:1038 pruebas,0 fallos/errores/omitidas. Resumen agregado privado, múltiples abonos, tiposD/A, ventana y ceros; validación de actor/cuenta en servicio. Log local TEMP/review-t01-suite.log.

- T02: RED3 pruebas HTTP por campos ausentes y RED de compilación por método mensual ausente. GREEN clean test1052 pruebas,0 fallos/errores/omitidas. 11 ejemplos de calendario con fechas fijas y3 HTTP con servicios reales. remainingAmount no negativo; monthlyRequired usa meses completos, CEILING a2decimales, null vencida; nombre del participante sin datos sensibles. Lectura REPEATABLE_READ para agregados/metas. Log TEMP/review-t02-suite.log.
- Ruling: método puro interno monthlyRequired(remaining,today,deadline) probado desde mismo paquete; evita introducir reloj global en conflicto con refactor pendiente de Jhostin. Se conserva el total agregado SQL, no se suman entidades Java.

- T03: RED2 fallos (me interpretado como id400), GREEN clean test1058 pruebas,0 fallos/errores/omitidas. Seis escenarios de salida propia con estados, repetición, propietario/ajeno,401/403 y conservación/retiro de aportes propios. Se conserva ruta de administración de terceros; spec/modelo actualizados para excepción propia RF30. Log TEMP/review-t03-suite.log.
- Revisión independiente estática: sin defectos funcionales; pide acreditar concurrencia nueva con transacciones reales (los tests HTTP tienen transacción exterior). Se añadirá evidencia antes del cierre técnico. Contradicción documental CA-06 sobre cero versus null vencida: prevalece C-01 y se corrige la redacción, sin cambiar comportamiento.

## Verificación técnica final (T05 parcial)

- `./mvnw clean verify`:1061 pruebas,0 fallos,0 errores,0 omitidas; WAR generado. 27 casos adicionales respecto a develop1034. Log local TEMP/review-final-verify.log.
- Concurrencia nueva: `DebtPaymentConcurrencyTest.summarySnapshot`, `PlanContributionConcurrencyTest.progressSnapshot` y `voluntaryWithdrawalSerializesContribution`. Las dos primeras fallan al sustituir temporalmente REPEATABLE_READ por READ_COMMITTED (lista desaparecida y suma global discrepante). Restaurado REPEATABLE_READ: las tres pasan. Sin transacción de test envolvente; dos transacciones reales coordinadas con latches, en H2. No acredita PostgreSQL.
- Se reutilizó fixture de DebtPaymentConcurrencyTest en lugar de crear otro contexto de Spring; registrado en tareas. La coordinación intercepta la consulta tras una lectura SQL real; la consulta de totales real también se valida en HTTP/JPA.
- Revisión independiente read-only: sin defectos funcionales. Carencia de evidencia de concurrencia subsanada con los tres casos anteriores. Redacción de CA-06 corregida para mantener null en metas vencidas incluso si restante0, conforme a C-01.
- JaCoCo: DebtServiceImpl83/83 líneas y46/46 ramas; SavingsPlanServiceImpl106/112 líneas y52/74 ramas; PlanParticipantServiceImpl91/95 líneas y32/40 ramas. Controladores afectados100% líneas: Debt17/17, Savings23/23, Participant27/27; rama de invitación2/2. Sin alterar exclusiones ni umbrales.
- WAR ejecutado temporalmente en18091 y detenido al terminar:27 requests HTTP con JWT real, resumen/abonos/privacidad, campos RF25/RF28, salida propia RF30, conservación de aporte, saldo M2 antes/aporte/retiro y recuperación del saldo. GET login MVC200 con token CSRF. Script local TEMP/review-financial-smoke.py; no imprime tokens.
- T04: guías preparadas/actualizadas para carpetas4/5; no se ha modificado la colección exportada ni se acredita Runner/Newman. Falta acceso al workspace o respuesta a la autorización alternativa de generación programática. Se conservan pendientes M5T08/M6T14 y T05 integral, sin declarar Implementado.
- Swagger sigue diferido a rest-docs; sin cambios a entidades, MVC, seguridad global, semilla, dependencias ni módulos de compañeros. No push, PR, merge ni despliegue.
