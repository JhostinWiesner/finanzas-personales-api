# Spec: Búsqueda de «propio / visible» e «id positivo» en un solo lugar

| Campo | Valor |
|-------|-------|
| Slug | `refactor-ownership-lookup` |
| Módulo | Transversal (servicios de M2, M3, M4, M5 y M6) |
| Responsable | A — Jhostin (toca código de B y C; coordinar) |
| Estado | Implementado |
| Última actualización | 2026-11-24 |
| Fuentes | `.claude/memory/prd.md` (backlog), `.claude/memory/architecture.md` («Pertenencia de datos»), `.claude/memory/conventions.md`, código de `src/main/java/com/icesi/service/impl/`, petición de la persona |

## 1. Contexto y objetivo

Tres reglas se repiten casi idénticas en once servicios: **buscar una cuenta financiera propia** (una ajena responde 404), **buscar una categoría visible** (global o propia) y **rechazar un id no positivo**. Cada copia es una oportunidad de que una arregle algo y las demás no; ya hoy difieren en el mensaje del id (§3 Inventario). Este refactor deja cada regla en **un único componente reutilizable** y reemplaza las copias, **sin cambiar ningún código HTTP ni comportamiento observable** de la API y con **un único cambio de texto decidido por la persona**: el mensaje del id no positivo en planes, participantes y aportes pasa a ser el de deudas y abonos (C-01). No es una funcionalidad nueva: no hay endpoints, DTOs ni cambios de modelo.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| Equipo de desarrollo (A, B y C) | — | Reutilizar el componente en vez de copiar la regla; revisar los cambios en los servicios que cada quien mantiene. |
| USER / ADMIN (API) | Los de siempre (`FINANCE_*`, `SAVINGS_MANAGE`, ADMIN) | Nada cambia: mismas respuestas, mismos permisos. |

## 3. Inventario de copias (análisis de reutilización)

Hechos del código actual (`src/main/java/com/icesi/service/impl/`); no se unifica nada que difiera sin decisión de la persona (§10).

### 3.1 Cuenta financiera propia

| # | Servicio | Dónde | Firma | Consulta | Fallo | Mensaje exacto |
|---|----------|-------|-------|----------|-------|----------------|
| 1 | `BalanceServiceImpl` | `getBalance` (en línea) | `(Long accessAccountId, Long accountId)` | `findByIdAndAccessAccount_Id(accountId, accessAccountId)` | 404 `EntityNotFoundException` | `Cuenta financiera con ID {id} no encontrada.` |
| 2 | `FinancialAccountServiceImpl` | `findById` (público) | `(Long accessAccountId, Long id)` | `findByIdAndAccessAccount_Id(id, accessAccountId)` | 404 | `Cuenta financiera con ID {id} no encontrada.` |
| 3 | `TransactionServiceImpl` | `findOwnAccount` (privado) | `(Long accessAccountId, Long financialAccountId)` | igual | 404 | `Cuenta financiera con ID {id} no encontrada.` |
| 4 | `RecurringTransactionServiceImpl` | `findOwnAccount` (privado) | `(Long accessAccountId, Long financialAccountId)` | igual | 404 | `Cuenta financiera con ID {id} no encontrada.` |
| 5 | `PlanContributionServiceImpl` | `account` (privado) | `(Long actor, Long id)` | `findById(id)` filtrado por dueño en memoria | **antes** valida el id (400) · 404 · **después** 400 si no está activa | `El identificador debe ser positivo.` · `No se encontró la cuenta financiera.` · `La cuenta financiera debe estar activa.` |

Las copias 1 a 4 son idénticas. **La 5 difiere** en mensaje, en validar el id antes y en comprobar que la cuenta esté activa.

### 3.2 Categoría visible

| # | Servicio | Dónde | Firma | Consulta | Fallo | Mensaje exacto |
|---|----------|-------|-------|----------|-------|----------------|
| 1 | `TransactionServiceImpl` | `findVisibleCategory` (privado) | `(Long accessAccountId, Long categoryId)` | `findVisibleById(categoryId, accessAccountId)` | 404 | `Categoría con ID {id} no encontrada.` |
| 2 | `RecurringTransactionServiceImpl` | `findVisibleCategory` (privado) | igual | igual | 404 | `Categoría con ID {id} no encontrada.` |
| 3 | `CategoryServiceImpl` | `findById` (público) | `(Long accessAccountId, Long id)` | `findVisibleById(id, accessAccountId)` | 404 | `Categoría con ID {id} no encontrada.` |
| 4 | `BudgetServiceImpl` | `findBudgetableCategory` (privado) | `(Long accessAccountId, Long categoryId)` | igual, y **además** exige tipo gasto | 404 · 400 | `Categoría con ID {id} no encontrada.` · `Solo se pueden presupuestar categorías de gasto.` |

Las cuatro búsquedas son idénticas; la 4 añade una regla propia de presupuestos (tipo gasto) que no forma parte de la búsqueda compartida. `BudgetServiceImpl.isVisible(Category, Long)` es otra cosa (filtra en memoria presupuestos ya cargados) y no es una de estas copias.

### 3.3 Id positivo (`id == null || id <= 0`, 400 `ValidationException`)

| # | Servicio | Dónde | Dónde se aplica | Mensaje exacto |
|---|----------|-------|-----------------|----------------|
| 1 | `DebtServiceImpl` | `validateId(Long)` | id de cuenta y de deuda en todos los métodos | `El identificador debe ser un número positivo.` |
| 2 | `DebtPaymentServiceImpl` | `validateId(Long)` | id de cuenta y de deuda al buscar la deuda propia | `El identificador debe ser un número positivo.` |
| 3 | `SavingsPlanServiceImpl` | `validateId(Long)` | id del actor y del plan | `El identificador debe ser positivo.` |
| 4 | `PlanParticipantServiceImpl` | `validateId(Long)` | actor y plan al comprobar visibilidad | `El identificador debe ser positivo.` |
| 5 | `PlanContributionServiceImpl` | `validateId(Long)` | id de la cuenta financiera (y otros ids de la clase) | `El identificador debe ser positivo.` |

La condición es la misma en las cinco; **el mensaje difiere** (`…un número positivo.` en M5 y `…positivo.` en M6); queda el de M5 para todos (C-01). Ni las pruebas Java ni la colección de Postman comparan este texto, pero la API lo devuelve al cliente.

Los servicios que usan alguna copia son 11: Balance, FinancialAccount, Transaction, RecurringTransaction, PlanContribution, Category, Budget, Debt, DebtPayment, SavingsPlan y PlanParticipant. Pertenecen a A (Balance, FinancialAccount, Category), B (Transaction, RecurringTransaction, Budget) y C (los de deudas y planes).

## 4. Historias de usuario

### HU-01: Una sola búsqueda de «cuenta financiera propia»
Como persona que mantiene los servicios quiero que la regla «la cuenta es del usuario o es inexistente (404)» esté en un único lugar para corregirla una sola vez.

**Criterios de aceptación**

- **CA-01** — Dada una cuenta financiera ajena o inexistente, cuando se consulta por cualquiera de los endpoints que hoy la buscan (`GET /rest/accounts/{id}`, `GET /rest/accounts/{id}/balance`, crear o editar un movimiento, crear o editar un recurrente), entonces la respuesta sigue siendo **404** con el mismo mensaje `Cuenta financiera con ID {id} no encontrada.`
- **CA-02** — Dada una cuenta propia, cuando se consulta por esos endpoints, entonces la respuesta y los datos son idénticos a los de antes.
- **CA-03** — Después del refactor, las copias 1 a 4 de §3.1 ya no existen como código propio de cada servicio: cada una usa el componente compartido.
- **CA-04** — La copia 5 (aportes a planes) queda **fuera** del componente de cuenta propia (C-02): su 404 `No se encontró la cuenta financiera.`, su 400 `La cuenta financiera debe estar activa.`, su orden de validaciones y sus códigos no cambian. Lo único que cambia es el texto de su 400 por id no positivo, que pasa a ser el unificado (CA-09, C-01).

### HU-02: Una sola búsqueda de «categoría visible»
Como persona que mantiene los servicios quiero que la regla «la categoría es global o propia, o es inexistente (404)» esté en un único lugar.

**Criterios de aceptación**

- **CA-05** — Dada una categoría ajena o inexistente, cuando se usa en `GET /rest/categories/{id}`, en un movimiento, en un recurrente o en un presupuesto, entonces la respuesta sigue siendo **404** con el mismo mensaje `Categoría con ID {id} no encontrada.`
- **CA-06** — Dada una categoría global o propia, cuando se usa en esos endpoints, entonces la respuesta es idéntica a la de antes.
- **CA-07** — Dada una categoría de ingreso, cuando se crea un presupuesto con ella, entonces sigue respondiendo **400** `Solo se pueden presupuestar categorías de gasto.` (la regla de tipo no entra en el componente compartido).
- **CA-08** — Las cuatro copias de §3.2 usan el componente compartido para la búsqueda.

### HU-03: Una sola validación de «id positivo»
Como persona que mantiene los servicios quiero que la regla «un id nulo o menor o igual a cero es un 400» esté en un único lugar.

**Criterios de aceptación**

- **CA-09** — Dado un id nulo, cero o negativo en los endpoints que hoy lo validan (deudas, abonos, planes, participantes, aportes), cuando se llama, entonces la respuesta sigue siendo **400** y el mensaje es **`El identificador debe ser un número positivo.`** en todos ellos (C-01).
- **CA-17** — Dado un id no positivo en planes, participantes o aportes (M6), cuando se llama, entonces el mensaje del 400 es el unificado del CA-09 y **no** `El identificador debe ser positivo.`; deudas y abonos (M5) responden exactamente igual que antes. *(único cambio de texto de este refactor)*
- **CA-10** — Dado un id positivo, cuando se llama, entonces todo funciona como antes.
- **CA-11** — Las cinco copias de §3.3 usan el componente compartido, y las dos variantes de mensaje desaparecen.
- **CA-12** — Dado un id no positivo en las búsquedas de cuenta financiera y de categoría de §3.1 y §3.2 (copias 1 a 4 y 1 a 4), entonces **no** se agrega una validación nueva: sigue siendo 404 como hoy (la validación de id positivo no se extiende a esos servicios).

### HU-04: Sin cambio de contrato ni de pruebas
Como equipo quiero comprobar que el refactor no cambió nada observable.

**Criterios de aceptación**

- **CA-13** — Dado el conjunto de pruebas existente, cuando se ejecuta `./mvnw clean verify`, entonces todas pasan; no se borra ninguna prueba, no se relaja ninguna aserción y no se usa `@Disabled`.
- **CA-14** — Dada la colección de Postman completa, cuando se ejecuta con Newman sobre una base `dev` recién iniciada, entonces termina sin fallos (mismos requests y aserciones que antes del refactor).
- **CA-15** — El descriptor de la API (`/v3/api-docs`) y las rutas, verbos, DTOs y códigos de estado no cambian.
- **CA-16** — El componente compartido tiene pruebas propias que cubren cada una de las tres reglas (propia, ajena e inexistente; global, propia y ajena; nulo, cero, negativo y positivo).

## 5. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | Una cuenta financiera ajena se trata como inexistente (404); una propia se devuelve. La consulta y el mensaje de §3.1 (copias 1 a 4) se conservan. | `architecture.md` («Pertenencia de datos»); código actual |
| RN-02 | Una categoría es visible si es global (sin dueño) o propia; una ajena se trata como inexistente (404) con el mensaje de §3.2. | Código actual; RF13 |
| RN-03 | Un id nulo, cero o negativo es un 400 `ValidationException`. | Código actual |
| RN-04 | Si dos copias difieren en mensaje o código, no se unifican por cuenta propia: decide la persona. Decidido: el mensaje de «id positivo» queda como el de M5 (C-01) y la copia 5 de «cuenta propia» queda fuera del componente (C-02). | Petición; C-01, C-02 |
| RN-05 | Los mensajes, códigos HTTP, orden de las validaciones y datos de todas las respuestas se conservan literalmente, salvo el texto de «id positivo» en M6 (RN-10). | Petición |
| RN-06 | Las reglas propias que hoy viven junto a una copia (presupuestar solo gastos, cuenta activa en aportes, archivada en movimientos, etc.) no se mueven al componente compartido. | Código actual |
| RN-07 | No se agregan endpoints, permisos, DTOs, dependencias ni cambios al modelo de datos. | Petición |
| RN-08 | Las pruebas existentes no se borran ni se relajan; solo puede cambiar su preparación (inyección del componente) y los casos y aserciones quedan iguales. Si alguna aserción dependiera del texto antiguo de M6, se ajusta solo ese texto. | Petición; C-04 |
| RN-10 | El mensaje de «id positivo» es `El identificador debe ser un número positivo.` en todos los servicios; el cambio solo afecta el texto del 400 en planes, participantes y aportes. | C-01 |
| RN-09 | Como el cambio toca servicios de A, B y C, se coordina con ambos y se hace después de que sus features estén en `develop` (ya lo están: `review-transactions-budgets` y `review-debts-savings`). | `prd.md` |

## 6. Datos calculados

No aplica.

## 7. Operaciones expuestas

No hay operaciones nuevas. Los endpoints cuyo comportamiento debe permanecer idéntico son los que hoy pasan por alguna copia:

| Operación existente | Copia involucrada | HU |
|---------------------|-------------------|----|
| `GET /rest/accounts/{id}` y `GET /rest/accounts/{id}/balance` | cuenta propia | HU-01 |
| Crear y actualizar movimientos y recurrentes, y confirmar un recurrente | cuenta propia, categoría visible | HU-01, HU-02 |
| `GET /rest/categories/{id}` y su actualización o eliminación | categoría visible | HU-02 |
| Crear presupuestos (y la propuesta del mes siguiente que usa la categoría) | categoría visible | HU-02 |
| Deudas, abonos, planes, participantes y aportes (ids de ruta y de cuerpo) | id positivo; cuenta propia en aportes | HU-01, HU-03 |

## 8. Dependencias

- **Necesita de:** `review-transactions-budgets` y `review-debts-savings` — editan los mismos servicios y ya están en `develop`.
- **Ofrece a:** todos los features futuros — un único lugar para estas reglas; `refactor-business-clock` ya está implementado y no se mezcla con este.

## 9. Fuera de alcance

- Cambiar mensajes, códigos o comportamiento de cualquier endpoint (salvo lo que la persona decida en las preguntas abiertas de §10).
- La copia 5 de «cuenta propia» (aportes a planes), por decisión C-02.
- Las otras búsquedas de pertenencia que **no** forman parte de lo pedido y no son idénticas entre sí: deuda propia (`No se encontró la deuda.`, en `DebtServiceImpl` y `DebtPaymentServiceImpl`), plan visible (`No se encontró el plan.`, en los tres servicios de planes; `PlanContributionServiceImpl` no valida el id antes, los otros dos sí), abono propio y membresía aceptada, y la búsqueda de la cuenta de acceso dueña (`Cuenta de acceso no encontrada.` en presupuestos y `No se encontró la cuenta de acceso.` en deudas). Decidido en C-03: quedan fuera.
- Validar ids positivos donde hoy no se validan.
- Cambios en los controladores, DTOs, mappers, repositorios o la colección de Postman.

## 10. Preguntas abiertas

Ninguna (resueltas en la ronda 1; ver §11).

## 11. Clarificaciones

### Ronda 1 — 2026-11-24

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿Qué mensaje de «id positivo» queda para todos los servicios? | Conservar las dos · A) `…un número positivo.` · B) `…positivo.` | A: `El identificador debe ser un número positivo.` en los cinco servicios. Cambia el texto del 400 en planes, participantes y aportes (M6). | CA-09, CA-11, CA-17, RN-04, RN-05, RN-10 |
| C-02 | ¿Qué hacer con la copia de cuenta propia de aportes (`PlanContributionServiceImpl`)? | A) Dejarla fuera · B) Componente con su mensaje · C) Unificar | A: queda fuera, con su 404, su orden de validaciones y su 400 de cuenta inactiva. Su 400 por id no positivo sí usa el texto unificado (C-01). | CA-04, RN-04, §9 |
| C-03 | ¿Se centralizan también deuda propia, plan visible, abono propio, membresía aceptada y cuenta de acceso dueña? | Fuera · Incluirlas | Fuera de este feature. | §9 |
| C-04 | ¿Se acepta cambiar solo la preparación de las pruebas unitarias? | Sí, solo la preparación · No, pruebas intactas | Sí: se inyecta el componente; no se borra ni se relaja ningún caso ni aserción. | CA-13, RN-08 |

**Cambios aplicados a la spec**

- §1, §3.3: el mensaje de «id positivo» queda unificado (C-01); es el único cambio de texto del refactor.
- CA-04 reescrito (copia 5 fuera del componente); CA-09 y CA-11 ajustados; nuevo CA-17 (texto unificado en M6).
- RN-04, RN-05 y RN-08 ajustadas; nueva RN-10; §9 con la copia 5 como fuera de alcance; §10 vacía.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- Ninguno en `prd.md`, `conventions.md` ni `docs/modelo_datos.md`. El texto de los `@ApiResponse` de Swagger para M6 habla de «id que no es un número» en general, no del mensaje exacto, así que no se espera cambio de documentación; se confirma al planear.
