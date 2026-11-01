---
name: sdd-implement
description: Implementa las tareas de .claude/tasks/<feature>.md una por una (código, pruebas, Swagger y Postman), con un análisis previo de qué reutilizar y un informe final en .claude/tasks/<feature>-report.md. Úsala cuando se pida implementar, ejecutar o continuar las tareas de un feature.
---

# sdd-implement

Ejecuta las tareas tal como están escritas, sin adelantarse ni salirse de ellas, y deja evidencia de lo hecho.

## Entrada

- `.claude/tasks/<feature>.md`, y opcionalmente el id de la tarea por la cual empezar (`T03`). Sin id, se toma la primera tarea `[ ]` cuyas dependencias estén hechas.

## Paso 0 — Preparación (una vez por feature)

1. Lee `AGENTS.md`, `.claude/memory/architecture.md`, `.claude/memory/conventions.md`, la spec, el plan y las tareas del feature.
2. Verifica la rama: debe ser `feature/rest-<feature>`. Si no lo es, avisa y no sigas.
3. Haz el **análisis de reutilización** con `templates/reuse-analysis.md`: busca en el código (y en los features ya implementados) excepciones, utilidades, consultas, mappers, DTOs, fixtures de prueba y patrones que el plan pueda usar en vez de crear algo nuevo; detecta también contradicciones entre el código y la memoria. Guárdalo al inicio de `.claude/tasks/<feature>-report.md`.
4. Si el análisis encuentra algo que cambia el plan (por ejemplo, una consulta que ya existe con otra firma), detente y proponlo antes de seguir.

## Ciclo por tarea

1. Relee la tarea completa y lo que cita del plan (`E3`, `RN-02`...).
2. Implementa **solo** los archivos y cambios listados, con el estilo de `conventions.md` y del código vecino.
3. Escribe o actualiza las pruebas de la tarea. Los `@DisplayName` citan el `RN-xx` o `CA-xx` que prueban.
4. Ejecuta la validación de la tarea (como mínimo `./mvnw clean test`). Si falla, corrige; si después de dos intentos sigue fallando por algo fuera de la tarea, detente y reporta.
5. Marca la tarea `[x]` en `tasks.md` (en la lista de Progreso).
6. Haz el commit con el mensaje de la tarea y el trailer de coautoría del agente, si aplica. **No** hagas push.
7. Agrega una línea a la bitácora del informe: tarea, commit, archivos, pruebas agregadas, desviaciones.
8. Sigue con la siguiente tarea solo si la persona pidió ejecutar varias; si no, resume y espera.

## Cuando algo no cuadra

- La tarea es ambigua o contradice la spec, el plan o la memoria → detente, explica y propone la corrección del documento correspondiente. No inventes.
- Hace falta un cambio no listado (otro archivo, una dependencia) → pregunta antes; si se aprueba, agrégalo a la tarea para que quede trazado.
- Descubres un error en código existente fuera del alcance → anótalo en el informe como hallazgo; no lo corrijas sin permiso.

## Al terminar el feature

1. Ejecuta la tarea de **Verificación final**.
2. Completa `.claude/tasks/<feature>-report.md` con `templates/implementation-report.md`.
3. Cambia el estado de spec, plan y tasks a `Implementado`.
4. Si algo cambió la arquitectura o una convención, actualiza `.claude/memory/` y avisa.

## No hagas

- No toques el MVC, `data.sql` (salvo lo que pida la tarea), `target/` ni `PROMPT.md`.
- No uses `@Disabled`, no bajes umbrales de cobertura, no borres pruebas para pasar el build.
- No hagas `git push`, PR ni merge.
