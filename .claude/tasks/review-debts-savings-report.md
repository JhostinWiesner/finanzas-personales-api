# Informe: review-debts-savings

Estado: en curso. Rama desde develop6cb9755. C-01 resuelta por Juan José: meses completos y null al vencer; divisor mínimo1 si vigente con menos de un mes. No push/PR/merge.

## Reutilización

Se reutilizan `UpcomingDebt`/`UpcomingDebtResponse`/`UpcomingDebtView` y `IDebtRepository.findPendingDueUntil`, interfaces y servicios M5/M6, permisos y SecurityUser/JWT, excepciones/ProblemDetail, agregado de aportes por participante, bloqueo de plan y fixtures existentes. Sin cambios a entidades, MVC ni dependencias. Las lecturas de resumen/progreso usarán REPEATABLE_READ para mantener coherentes sus agregados; no se crea un reloj global que compita con el refactor de Jhostin. Postman compartido pendiente de acceso; no editar JSON exportado manualmente.

## Bitácora

- Preparación: cinco tareas, diseño y spec actualizados con C-01. Los dos documentos sin commit de la rama M6 antigua se preservaron en stash identificado por fecha2026-11-09.

- T01: RED 3 aserciones400 por ruta ausente; primer intento GREEN detect� fixture con rol transitorio, corregido reutilizando USER persistido. Tests finales HTTP usan JWT real. clean test:1038 pruebas,0 fallos/errores/omitidas. Resumen agregado privado, m�ltiples abonos, tiposD/A, ventana y ceros; validaci�n de actor/cuenta en servicio. Log local TEMP/review-t01-suite.log.
