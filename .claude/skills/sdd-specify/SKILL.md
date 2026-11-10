---
name: sdd-specify
description: Escribe la especificación (historias de usuario, criterios de aceptación y reglas de negocio) de un feature del backlog de Finanzas Personales en .claude/specs/<feature>.md. Úsala cuando se pida especificar, definir o redactar la spec de un feature o módulo antes de planearlo o implementarlo.
---

# sdd-specify

Convierte una idea o petición en una spec que diga **qué** se debe construir y **por qué**, sin decidir todavía **cómo**.

## Entrada

- El slug del feature (debe existir en el backlog de `.claude/memory/prd.md`) y, opcionalmente, notas de la persona.

## Antes de escribir

1. Lee `.claude/memory/prd.md` (alcance, backlog, roles) y la sección del módulo correspondiente en `docs/modelo_datos.md` (entidades, reglas `RFxx`).
2. Lee las entidades del módulo en `src/main/java/com/icesi/model/` para conocer campos, estados y relaciones reales.
3. Hojea `.claude/memory/conventions.md` (rutas, permisos, códigos de estado) para no especificar algo que choque con ellas.
4. Si ya existe `.claude/specs/<feature>.md`, actualízalo en vez de crear otro.

## Cómo escribir la spec

1. Copia `templates/spec.md` a `.claude/specs/<feature>.md` y llena todas las secciones.
2. **Historias de usuario** (`HU-01`, `HU-02`, ...): "Como `<rol>` quiero `<acción>` para `<beneficio>`". Una por capacidad que el frontend necesite, incluidos los CRUD que pide el taller y las acciones de negocio.
3. **Criterios de aceptación** (`CA-01`, ...) en formato Dado / Cuando / Entonces, verificables desde fuera (código HTTP, campos de la respuesta, efecto en otros datos). Incluye siempre los casos de error: validación, sin permiso, recurso de otro usuario.
4. **Reglas de negocio** (`RN-01`, ...): cada una con su origen (`RFxx` de `docs/modelo_datos.md` o decisión de la persona). Las reglas de pertenencia y los datos calculados también son reglas.
5. **Operaciones**: lista funcional de lo que expone el feature (verbo + recurso + propósito). El contrato exacto (DTOs, códigos) va en el plan.
6. **Fuera de alcance** y **dependencias** con otros features (qué necesita de ellos y qué les ofrece).
7. Todo lo que no puedas afirmar con las fuentes va a **Preguntas abiertas** con la marca `[NECESITA ACLARACIÓN]`. No inventes reglas, valores ni comportamientos.

## Salida

- `.claude/specs/<feature>.md` con estado `Borrador`.
- Un resumen corto para la persona: número de historias, reglas y preguntas abiertas, y la recomendación de correr `sdd-clarify` si hay preguntas.

## No hagas

- No escribas código, nombres de clases ni consultas: eso es del plan.
- No cambies el alcance del `prd.md`; si la petición lo excede, dilo.
