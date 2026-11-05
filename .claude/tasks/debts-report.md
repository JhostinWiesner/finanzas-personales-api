# Informe de implementación: Deudas y abonos

| Campo | Valor |
|-------|-------|
| Slug | `debts` |
| Rama | `feature/rest-debts` |
| Fecha de inicio | 2026-11-04 |
| Alcance autorizado | T00–T03; cuatro commits locales, sin push |
| Estado | En curso |

## 1. Análisis de reutilización

| Elemento existente | Uso |
|--------------------|-----|
| `Debt`, `DebtPayment`, `AccessAccount` | Modelo y relaciones; no modificar entidades. |
| `IDebtRepository`, `IDebtPaymentRepository` | Extender repositorios vacíos con filtros, agregados y bloqueo de deuda. |
| `IAccessAccountRepository` | Resolver propietario al crear deuda. |
| `ValidationException`, `EntityNotFoundException`, `ConflictException` | Reglas inválidas, propiedad/no existencia y dependientes. |
| `CurrencyServiceImpl` | Constructor Lombok, separación interfaz/implementación y transacciones. |
| JUnit 5, Mockito, H2 y JaCoCo existentes | Pruebas sin dependencias adicionales. |

No existen servicios financieros de deudas ni fixtures de repositorio reutilizables. Se crearán los previstos en el plan. Los servicios no recibirán DTOs y no se modifica MVC, JWT, M6 ni configuración compartida.

Decisión técnica derivada de RN-10: al mover el origen de deuda, consultar si hay abonos anteriores a la nueva fecha para no invalidar registros existentes. Se añade `existsByDebtIdAndDateBefore` al plan/repositorio; no cambia el modelo.

## 2. Bitácora

| Tarea | Estado | Evidencia |
|-------|--------|-----------|
| T00 | Completa | C-02/C-03 registradas; lote autorizado; `./mvnw clean test`: 175 pruebas, 0 fallos/errores. |
| T01 | Completa | 8 pruebas JPA nuevas; RED por firmas ausentes → GREEN. `./mvnw clean test`: 183 pruebas, 0 fallos/errores. Filtros de propietario/padre, agregados, dependientes y fechas comprobados en H2. |
| T02 | Completa | 48 pruebas unitarias nuevas; RED por servicio ausente → GREEN. `./mvnw clean test`: 231 pruebas, 0 fallos/errores. CRUD privado, límites monetarios, fechas y recálculo de estado comprobados. |
| T03 | Pendiente | Servicio de pagos, cierre/reapertura y concurrencia. |

## 3. Límites de esta tanda

- No hay endpoints REST, DTOs, mappers ni pruebas Postman nuevos todavía.
- El feature no está Implementado; T04–T09 siguen pendientes.
- No se ejecutan operaciones de git push, PR ni merge.
- Resultados de pruebas y mediciones se registrarán al comprobarlos, no por anticipado.
