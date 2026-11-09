# Spec: Búsqueda de recursos propios y validación de ids en un solo lugar

| Campo | Valor |
|-------|-------|
| Slug | `refactor-ownership-lookup` |
| Módulo | Transversal (M2, M3, M4, M5, M6) |
| Responsable | A — Jhostin (toca código de B y C; coordinar) |
| Estado | Borrador |
| Última actualización | 2026-11-09 |
| Fuentes | `.claude/memory/architecture.md` (§Pertenencia de datos); `.claude/memory/conventions.md` (§Errores, §Pruebas); `.claude/memory/prd.md` (backlog); servicios de `service/impl`; `RestExceptionHandler`; barrido de código del 2026-11-09 |

## 1. Contexto y objetivo

La regla de pertenencia del proyecto es: **un recurso ajeno se trata como inexistente (404)**. Es la regla de seguridad que más se repite, y hoy cada servicio la implementa por su cuenta:

| Qué se busca | Dónde está implementado |
|--------------|-------------------------|
| Cuenta financiera propia | `TransactionServiceImpl` y `RecurringTransactionServiceImpl` (método privado idéntico), `BalanceServiceImpl` y `FinancialAccountServiceImpl` (consulta inline con el mismo mensaje) |
| Categoría global o propia («visible») | `TransactionServiceImpl` y `RecurringTransactionServiceImpl` (método privado idéntico), `BudgetServiceImpl` (con la comprobación de categoría de gasto añadida) y `CategoryServiceImpl` |
| Presupuesto propio | `BudgetServiceImpl` |
| Plan visible para el usuario | `SavingsPlanServiceImpl`, `PlanContributionServiceImpl`, `PlanParticipantServiceImpl` (tres búsquedas con el mismo texto «No se encontró el plan.») |
| Id positivo | cinco métodos `validateId` (`DebtServiceImpl`, `DebtPaymentServiceImpl`, `PlanContributionServiceImpl`, `PlanParticipantServiceImpl`, `SavingsPlanServiceImpl`) con 41 llamadas y dos textos distintos («debe ser un número positivo» frente a «debe ser positivo») |

En total son unas doce búsquedas de pertenencia en diez servicios. Un cambio de criterio hay que replicarlo a mano en cada copia, y un olvido es un hueco de seguridad (un recurso ajeno que deja de dar 404). Los mensajes de 404 no llegan a la API REST (el manejador responde un texto genérico), así que las diferencias de redacción no aportan nada.

El objetivo es que cada una de estas tres reglas (cuenta propia, categoría visible, id positivo) tenga **una sola implementación** que usen todos los servicios, sin cambiar el comportamiento observable de la API.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| Equipo de desarrollo | — | Es el beneficiario: una sola implementación de la regla de pertenencia. |
| USER / ADMIN | los de cada endpoint existente | Sin cambios: ningún endpoint nuevo ni modificado. |

## 3. Historias de usuario

### HU-01: Cuenta propia y categoría visible con una sola implementación
Como equipo de desarrollo quiero que «cuenta propia» y «categoría visible» se resuelvan en un solo lugar para que la regla de pertenencia no pueda divergir entre servicios.

**Criterios de aceptación**

- **CA-01** — Dada una cuenta financiera de otro usuario, cuando se usa en un movimiento, un recurrente, o se consulta su detalle o su saldo, entonces la API responde `404`, igual que antes.
- **CA-02** — Dada una categoría global, cuando cualquier usuario la usa en un movimiento, un recurrente o un presupuesto, entonces se acepta. Dada una categoría propia de otro usuario, entonces responde `404`, también para un ADMIN.
- **CA-03** — Dada una categoría de ingreso, cuando se usa en un presupuesto, entonces responde `400` («solo se pueden presupuestar categorías de gasto»), como hoy.
- **CA-04** — Dado un id inexistente de cuenta o de categoría, cuando se usa en cualquiera de esos endpoints, entonces responde `404`.
- **CA-05** — Dado cualquiera de los endpoints anteriores, cuando se ejecuta la colección completa de Postman, entonces ninguna aserción cambia ni falla.

### HU-02: Una sola validación de ids positivos
Como equipo de desarrollo quiero una única validación de «id positivo» para que todos los servicios respondan igual ante un identificador inválido.

**Criterios de aceptación**

- **CA-06** — Dado un id nulo, cero o negativo en deudas, abonos, planes, participantes o aportes, cuando se llama al endpoint, entonces responde `400` con el mismo texto en todos ellos.
- **CA-07** — Dado un id positivo, cuando se llama al mismo endpoint, entonces el comportamiento es el de hoy.
- **CA-08** — Dado el refactor terminado, entonces no queda ningún método `validateId` propio en los servicios.

### HU-03: Las reglas se prueban una vez
Como equipo de desarrollo quiero que cada regla compartida tenga sus pruebas en un solo lugar y que los servicios solo prueben que la usan.

**Criterios de aceptación**

- **CA-09** — Dada cada regla compartida, entonces tiene pruebas de su caso válido, del recurso ajeno (404), del inexistente (404) y de los límites del id.
- **CA-10** — Dado cada servicio afectado, entonces su prueba comprueba que delega en la regla compartida y que traduce el resultado como hoy, sin duplicar los casos de la regla.
- **CA-11** — Dado `./mvnw clean verify`, entonces todas las pruebas previas siguen en verde (adaptadas, nunca borradas ni deshabilitadas) y la cobertura de los servicios afectados no baja.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Un recurso ajeno se trata como inexistente (`404`), nunca como prohibido. | `architecture.md` §Pertenencia de datos |
| RN-02 | Una categoría es visible si es global o propia del usuario; la propia de otro usuario es inexistente, también para un ADMIN. | `conventions.md` §Autorización (categorías); `accounts-categories` |
| RN-03 | Una cuenta financiera es utilizable solo por su propietario. | `docs/modelo_datos.md` §M2 |
| RN-04 | Un identificador debe ser un número positivo; nulo, cero o negativo es un error de validación (`400`). | Comportamiento actual de los servicios |
| RN-05 | El mensaje de un `404` no se expone en la API REST (el manejador responde un texto genérico), así que unificar su redacción no cambia el contrato. | `RestExceptionHandler`; `AccountTypeRestControllerTest` |
| RN-06 | El refactor no cambia reglas de negocio ni códigos HTTP. La única diferencia observable permitida es el texto del `400` por id inválido (ver preguntas abiertas). | Decisión de esta spec |

## 5. Datos calculados

Ninguno.

## 6. Operaciones expuestas

Ninguna. Es un refactor interno: no hay endpoints nuevos ni cambios de contrato.

## 7. Dependencias

- **Necesita de:** `accounts-categories`, `transactions`, `budgets`, `debts` y `savings-plans` — son los servicios que hoy duplican la regla.
- **Coordinar con:** `review-transactions-budgets` (B — Daniel) y `review-debts-savings` (C — Juan José). Editan los mismos servicios (`TransactionServiceImpl`, `BudgetServiceImpl`, `DebtServiceImpl`, `SavingsPlanServiceImpl`...), así que conviene que este refactor entre antes o después de ellos, no en paralelo, para evitar conflictos de fusión.
- **Ofrece a:** cualquier feature futuro que necesite validar pertenencia.

## 8. Fuera de alcance

- Cambiar la regla de visibilidad de los planes (propietario o participante aceptado).
- Los otros usos parecidos de validación de nulos y vacíos en los servicios (41 coincidencias) y los mensajes «no encontrada» de otras entidades.
- Cualquier cambio en el modelo, en las consultas de los repositorios o en el manejo de errores del MVC.
- Mover o renombrar endpoints.

## 9. Preguntas abiertas

- [NECESITA ACLARACIÓN] El texto del `400` por id inválido hoy es «debe ser un número positivo» en deudas y abonos, y «debe ser positivo» en planes, participantes y aportes. Ningún test ni request de Postman lo comprueba, pero sí viaja en `detail`. Opciones: A) unificar a «El identificador debe ser un número positivo.»; B) conservar los dos textos con un parámetro.
- [NECESITA ACLARACIÓN] ¿Entran en el alcance las tres búsquedas de plan visible? Tienen una regla distinta (propietario o participante) y un texto de 404 propio, y las comparte el módulo M6. Opciones: A) sí, como tercera regla compartida; B) no, quedan fuera y se tratan en un refactor de M6.
- [NECESITA ACLARACIÓN] ¿Quién ejecuta el refactor de los servicios de B y C: la persona responsable de este feature o cada dueño en su módulo? Condiciona el orden respecto a `review-transactions-budgets` y `review-debts-savings`.
- [NECESITA ACLARACIÓN] ¿Se adapta el texto «No se encontró el plan.» a la forma de los demás («Plan con ID n no encontrado») o se conserva? Solo importa si se incluye la pregunta anterior.

## 10. Clarificaciones

<Lo llena `sdd-clarify`.>
