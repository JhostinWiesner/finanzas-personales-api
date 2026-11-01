---
name: sdd-plan
description: Diseña cómo se implementará una spec clarificada de Finanzas Personales y lo escribe en .claude/plan/<feature>.md - contrato de la API (endpoints, DTOs, códigos), consultas, servicios, mappers, seguridad, estrategia de pruebas, datos falsos y requests de Postman. Úsala cuando una spec esté en estado Clarificada y se pida planear o diseñar su implementación.
---

# sdd-plan

Traduce el *qué* de la spec al *cómo*, respetando la arquitectura existente. El plan es el contrato que van a consumir el frontend y la colección de Postman.

## Entrada

- `.claude/specs/<feature>.md` en estado `Clarificada`. Si está en `Borrador`, detente y recomienda `sdd-clarify`.

## Antes de diseñar

1. Lee `.claude/memory/architecture.md` y `.claude/memory/conventions.md` completos.
2. Lee el código que vas a tocar o reutilizar: entidades del módulo, sus repositorios, `SecurityUser`, `WebSecurityConfig`, los handlers de `exception/` y, si ya existen, servicios, mappers y controladores REST de otros features (para copiar su estilo).
3. Revisa los planes de los features de los que dependes (`.claude/plan/`) para usar exactamente las firmas que ofrecen.

## Contenido del plan

Copia `templates/plan.md` a `.claude/plan/<feature>.md` y llena:

1. **Resumen y trazabilidad**: cada HU de la spec apunta a los endpoints y métodos que la cubren. Ninguna HU puede quedar sin cubrir.
2. **Contrato de la API**: tabla por endpoint con verbo, ruta completa, permiso (`@PreAuthorize`), request DTO, response DTO, código de éxito y códigos de error posibles. Debe seguir las rutas, verbos y la matriz de permisos de `conventions.md`.
3. **DTOs**: cada record con sus campos, tipos y validaciones (con el mensaje en español).
4. **Mappers**: métodos, `@Mapping` relevantes (aplanados, ignorados).
5. **Repositorios**: consultas nuevas con su firma Java y su JPQL cuando no sea derivada. Las de datos calculados usan `COALESCE(SUM(...), 0)`.
6. **Servicios**: interfaz con firmas; por método, qué reglas `RN-xx` aplica, qué valida, qué excepción lanza y si es `@Transactional`.
7. **Cambios de seguridad o configuración**, si los hay.
8. **Estrategia de pruebas**: lista de casos de prueba por clase, cada uno ligado a un `CA-xx` o `RN-xx`; incluye el 404 por recurso ajeno.
9. **Datos falsos**: fixtures de las pruebas (builders reutilizables) y, si hacen falta para Postman o para la demo, los `INSERT` que se agregarán al final de `data.sql` (solo `dev`).
10. **Postman**: requests de la carpeta del feature, en orden de ejecución, con las variables que crean o consumen y los `pm.test` esperados, incluidos los casos 400/401/403/404.
11. **Riesgos y decisiones**: alternativas descartadas y por qué; puntos donde el código existente contradice la memoria.

## Salida

- `.claude/plan/<feature>.md` con estado `Borrador`. Pide a la persona que lo revise; al aprobarlo, el estado pasa a `Aprobado`.
- Si el plan obliga a cambiar `architecture.md` o `conventions.md`, propone el cambio explícitamente.

## No hagas

- No escribas el código completo: firmas, tablas y fragmentos cortos solamente.
- No agregues endpoints, campos o reglas que no estén en la spec.
- No agregues dependencias fuera de las permitidas en `architecture.md`.
