# Informe de implementación: <Nombre del feature>

| Campo | Valor |
|-------|-------|
| Slug | `<feature>` |
| Rama | `feature/rest-<feature>` |
| Fecha de inicio | <AAAA-MM-DD> |

## 1. Análisis de reutilización

### Se reutiliza tal cual

| Elemento | Ubicación | Para qué |
|----------|-----------|----------|
| `EntityNotFoundException` | `exception/` | 404 de recursos inexistentes o ajenos |
| <consulta / mapper / fixture> | <ruta> | <uso> |

### Se extiende

| Elemento | Ubicación | Cambio necesario |
|----------|-----------|------------------|
| `IXRepository` | `repository/` | agregar `findByIdAndAccessAccountId` |

### Se crea nuevo (y por qué no existía nada reutilizable)

| Elemento | Motivo |
|----------|--------|
| <...> | <...> |

### Contradicciones entre el código y la memoria

- <Ninguna / descripción y propuesta>.

### Impacto en el plan

- <Ninguno / cambio propuesto al plan, pendiente de aprobación>.
