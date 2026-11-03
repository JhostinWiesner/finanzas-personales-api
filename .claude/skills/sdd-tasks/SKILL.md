---
name: sdd-tasks
description: Descompone un plan aprobado de .claude/plan/<feature>.md en tareas pequeñas, ordenadas y verificables en .claude/tasks/<feature>.md, cada una con archivos, cambios, validaciones y mensaje de commit. Úsala cuando un plan esté Aprobado y se pida generar o dividir las tareas.
---

# sdd-tasks

Convierte el plan en una lista de tareas que un agente pueda ejecutar una por una, cada una cerrando con el build en verde y un commit.

## Entrada

- `.claude/plan/<feature>.md` en estado `Aprobado`. Si no lo está, detente y pide la aprobación.

## Reglas para dividir

1. **Tamaño:** una tarea = un commit = algo que se revisa en minutos (en general 1–4 archivos de producción más sus pruebas).
2. **Orden por capas**, de abajo hacia arriba, para que cada tarea compile y pase sus pruebas sola:
   1. Repositorio (consultas).
   2. Servicio + pruebas unitarias (una tarea por servicio, o por grupo de reglas si el servicio es grande).
   3. DTOs + mapper.
   4. Controlador REST (y sus anotaciones de Swagger solo si `rest-docs` ya está en `develop`).
   5. Datos falsos en `data.sql`, si el plan los pide.
   6. Requests de Postman de la carpeta del feature.
   7. Verificación final.
3. Las pruebas van en la **misma** tarea que el código que prueban, nunca en una tarea aparte al final.
4. Marca con `[P]` las tareas que no dependen de la anterior y se pueden hacer en paralelo; indica las dependencias con otros features (`Bloqueada por: auth-jwt T03`).
5. Cada tarea cita lo que cubre del plan y la spec (`E3`, `RN-02`, `CA-05`), para que nada del plan quede sin tarea.

## Contenido

Copia `templates/tasks.md` a `.claude/tasks/<feature>.md`. Ids `T01`, `T02`, ... (en commits: `(<feature> T03)`). Cada tarea lleva:

- **Archivos**: rutas exactas, marcando `[nuevo]` o `[modificar]`.
- **Cambios**: qué hacer, en viñetas concretas.
- **Validación**: comandos y verificaciones objetivas (`./mvnw clean test`, pruebas nombradas, endpoint con respuesta esperada).
- **Commit**: mensaje Conventional Commits en inglés.

Cierra con una tarea **Verificación final**: `./mvnw clean verify` con la cobertura requerida, colección de Postman del feature ejecutada en el Runner, Swagger revisado (si `rest-docs` ya existe), MVC sin cambios de comportamiento.

## Salida

- `.claude/tasks/<feature>.md` con todas las casillas en `[ ]` y estado `Pendiente`.
- Un resumen: número de tareas, cuáles se pueden paralelizar y bloqueos externos.

## No hagas

- No agregues trabajo que no esté en el plan.
- No combines capas distintas de entidades distintas en una misma tarea.
