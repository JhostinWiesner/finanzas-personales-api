---
name: sdd-clarify
description: Revisa una spec de .claude/specs/ en busca de ambigüedades, contradicciones y huecos, formula preguntas concretas a la persona y actualiza la spec con las respuestas. Úsala después de sdd-specify y antes de sdd-plan, o cuando se pida aclarar o revisar una spec.
---

# sdd-clarify

Deja la spec sin ambigüedades antes de diseñar. Una pregunta que se responde aquí cuesta minutos; descubierta en la implementación cuesta horas.

## Entrada

- `.claude/specs/<feature>.md` en estado `Borrador`.

## Pasos

1. Lee la spec, `.claude/memory/prd.md`, `.claude/memory/conventions.md` y la sección del módulo en `docs/modelo_datos.md`.
2. Revisa la spec contra esta lista y anota cada hallazgo:
   - Preguntas `[NECESITA ACLARACIÓN]` que ya tenga.
   - Criterios que no se pueden verificar (sin código HTTP o sin resultado observable).
   - Reglas sin criterio de aceptación que las pruebe, o criterios sin regla que los justifique.
   - Contradicciones con `docs/modelo_datos.md`, el `prd.md` o las convenciones (rutas, permisos, pertenencia, borrado).
   - Casos límite sin definir: valores en cero o vacíos, fechas pasadas o futuras, estados (archivado, cerrado, retirado), duplicados, recursos de otro usuario, concurrencia simple (dos aportes al mismo plan).
   - Qué pasa con los datos relacionados al eliminar o cambiar de estado.
   - Dependencias con otros features que no estén acordadas (consultas que se ofrecen o se consumen).
3. Prioriza: primero lo que cambia el contrato de la API o el modelo; después lo que cambia reglas; al final los detalles.
4. Presenta **máximo 5 preguntas por ronda**, numeradas, cada una con opciones concretas y tu recomendación (usa la herramienta de preguntas si está disponible). No preguntes lo que ya responden las fuentes.
5. Con las respuestas:
   - Registra cada pregunta y respuesta en la sección **Clarificaciones** de la spec con el formato de `templates/clarifications.md`.
   - Aplica el cambio donde corresponda (historia, criterio, regla) y elimina la marca `[NECESITA ACLARACIÓN]` resuelta.
   - Si una respuesta cambia el alcance, el modelo o una convención, avisa que también hay que actualizar `prd.md`, `docs/modelo_datos.md` o `conventions.md`, y hazlo solo si la persona lo confirma.
6. Repite hasta que no queden preguntas abiertas. Entonces cambia el estado a `Clarificada`.

## Salida

- Spec actualizada, con la sección Clarificaciones llena y estado `Clarificada` (o `Borrador` si quedan preguntas, indicando cuáles).

## No hagas

- No respondas tú las preguntas de negocio: propone opciones y una recomendación, pero decide la persona.
- No diseñes la solución técnica.
