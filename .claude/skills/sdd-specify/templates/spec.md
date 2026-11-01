# Spec: <Nombre del feature>

| Campo | Valor |
|-------|-------|
| Slug | `<feature>` |
| Módulo | <M2, M3, ...> |
| Responsable | <Nombre> |
| Estado | Borrador |
| Última actualización | <AAAA-MM-DD> |
| Fuentes | `docs/modelo_datos.md` §<módulo>, `.claude/memory/prd.md` |

## 1. Contexto y objetivo

<Qué problema resuelve este feature para la persona usuaria y para el frontend en React. 3–5 líneas.>

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| USER | `FINANCE_READ` / `FINANCE_WRITE` / `SAVINGS_MANAGE` | <...> |
| ADMIN | <...> | <...> |

## 3. Historias de usuario

### HU-01: <título>
Como <rol> quiero <acción> para <beneficio>.

**Criterios de aceptación**

- **CA-01** — Dado <contexto>, cuando <acción>, entonces <resultado observable: código HTTP, datos, efectos>.
- **CA-02** — Dado <...>, cuando <...>, entonces <...>. *(caso de error)*

### HU-02: <título>
...

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | <Toda consulta se limita a los datos del usuario autenticado; un recurso ajeno responde como inexistente.> | Constitución |
| RN-02 | <...> | RFxx |

## 5. Datos calculados

| Dato | Definición | Dónde se usa |
|------|------------|--------------|
| <...> | <fórmula en lenguaje natural> | <HU-xx> |

## 6. Operaciones expuestas

| Operación | Propósito | HU |
|-----------|-----------|----|
| Listar <recurso> | <...> | HU-01 |
| Consultar <recurso> por id | <...> | HU-01 |
| Crear <recurso> | <...> | HU-02 |
| Actualizar <recurso> | <...> | HU-03 |
| Eliminar <recurso> | <...> | HU-04 |
| <Acción de negocio> | <...> | HU-05 |

## 7. Dependencias

- **Necesita de:** <feature> — <qué>.
- **Ofrece a:** <feature> — <qué>.

## 8. Fuera de alcance

- <...>

## 9. Preguntas abiertas

- [NECESITA ACLARACIÓN] <pregunta concreta, con las opciones posibles si las hay>.

## 10. Clarificaciones

<Lo llena `sdd-clarify`.>
