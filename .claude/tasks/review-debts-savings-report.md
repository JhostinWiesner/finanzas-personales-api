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
