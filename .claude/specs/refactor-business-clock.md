# Spec: Reloj de negocio único (zona America/Bogota)

| Campo | Valor |
|-------|-------|
| Slug | `refactor-business-clock` |
| Módulo | Transversal (M1, M3, M5, M6, M7) |
| Responsable | A — Jhostin (toca código de B y C; coordinar) |
| Estado | Borrador |
| Última actualización | 2026-11-09 |
| Fuentes | `.claude/memory/architecture.md` (§Datos calculados: «Las fechas usan America/Bogota»); `.claude/memory/prd.md` (backlog: `review-transactions-budgets`); `.claude/memory/conventions.md` (§Pruebas); `PeriodPolicy`; `AccessAccountServiceImpl`, `TransactionServiceImpl`, `DebtPaymentServiceImpl`, `PlanContributionServiceImpl`, `SavingsPlanServiceImpl`, `ReportServiceImpl`; barrido de código del 2026-11-09 |

## 1. Contexto y objetivo

La regla del proyecto es que toda fecha de negocio («hoy», «mes en curso») se calcula en la zona `America/Bogota`. Hoy esa regla está repetida y no se cumple en todos los lados:

| Sitio | Cómo obtiene «hoy» |
|-------|--------------------|
| `PeriodPolicy` (`resolve`, constante pública de zona) y `ReportServiceImpl` | zona de Bogotá, con la constante de `PeriodPolicy` |
| `DebtPaymentServiceImpl` | zona de Bogotá, con una constante propia |
| `PlanContributionServiceImpl` y `SavingsPlanServiceImpl` | zona de Bogotá, escrita en línea en cada uso |
| `TransactionServiceImpl` (fecha de un movimiento no posterior a hoy) | **zona del servidor** |
| `AccessAccountServiceImpl` (fecha de registro, dos métodos) | **zona del servidor** |

Si el Tomcat del laboratorio corre en UTC (la zona del servidor no está fijada en el proyecto), entre las 19:00 y las 24:00 de Bogotá el servidor ya está «en el día siguiente»: un movimiento con fecha de mañana se aceptaría y una cuenta nueva quedaría registrada con la fecha de mañana. Además, las 11 clases de prueba que usan la fecha actual dependen de la hora a la que se ejecutan.

El objetivo es que exista **un único lugar** que responde «qué día es» y «qué mes es» para el negocio, que todas las reglas con fecha lo usen y que las pruebas puedan fijar la hora. No cambia ningún contrato de la API ni el modelo.

## 2. Actores y permisos

| Actor | Permiso requerido | Qué puede hacer |
|-------|-------------------|-----------------|
| Equipo de desarrollo | — | Es el beneficiario: reglas con fecha consistentes y pruebas deterministas. |
| USER / ADMIN | los de cada endpoint existente | Sin cambios: ningún endpoint nuevo ni modificado. |

## 3. Historias de usuario

### HU-01: Una sola fuente de «hoy» y «mes en curso»
Como equipo de desarrollo quiero que toda regla que dependa de la fecha actual use la misma fuente, en zona `America/Bogota`, para que el resultado no cambie con la zona del servidor.

**Criterios de aceptación**

- **CA-01** — Dado que en Bogotá son las 22:00 del día D (en UTC ya es D+1), cuando se crea un movimiento con fecha D+1, entonces la API responde `400` («no puede ser posterior a hoy»); con fecha D responde `201`. *(corrige el caso hoy defectuoso)*
- **CA-02** — Dado el mismo instante, cuando se registra una cuenta nueva (por la API o por el MVC) sin fecha de registro, entonces su fecha de registro es D.
- **CA-03** — Dado el mismo instante, cuando se registra un abono a una deuda o un aporte a un plan con fecha D+1, entonces responde `400`; con fecha D se acepta. *(comportamiento actual, que debe conservarse)*
- **CA-04** — Dado el mismo instante, cuando se consulta un reporte o un presupuesto sin mes ni año, entonces se resuelve el mes que corresponde a D. *(comportamiento actual, que debe conservarse)*
- **CA-05** — Dado un plan de ahorro con meta anterior a hoy, cuando se evalúa si su meta ya venció, entonces «hoy» es D. *(comportamiento actual, que debe conservarse)*
- **CA-06** — Dado cualquier endpoint existente, cuando se llama con datos que hoy son válidos y a una hora cualquiera del día, entonces el código HTTP y el cuerpo son los mismos que antes del refactor. *(sin regresiones)*

### HU-02: Pruebas con la hora controlada
Como equipo de desarrollo quiero poder fijar la hora actual en las pruebas para que no fallen ni pasen según la hora a la que corren.

**Criterios de aceptación**

- **CA-07** — Dado un servicio con reglas de fecha, cuando su prueba fija la hora en un instante límite (23:59 de Bogotá, 00:00 de Bogotá), entonces el resultado es el esperado y siempre el mismo.
- **CA-08** — Dadas las 11 clases de prueba que hoy usan la fecha actual del sistema, cuando se ejecutan a cualquier hora del día (incluida cerca de la medianoche de Bogotá), entonces pasan.
- **CA-09** — Dado el refactor terminado, cuando se corre `./mvnw clean verify`, entonces todas las pruebas previas siguen en verde y no se elimina ni se deshabilita ninguna.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | La zona de negocio es `America/Bogota` para todas las reglas de fecha. | `architecture.md` §Datos calculados |
| RN-02 | «Hoy» y «mes en curso» salen siempre de la misma fuente; ningún servicio llama a la hora del sistema por su cuenta. | Decisión de esta spec |
| RN-03 | Las fechas que se guardan siguen siendo fechas sin zona (el modelo no cambia). | `docs/modelo_datos.md` |
| RN-04 | El refactor no cambia reglas de negocio: solo de dónde sale la fecha actual. Los mensajes y códigos HTTP actuales se conservan. | Decisión de esta spec |
| RN-05 | Una fecha de movimiento no puede ser posterior a «hoy» (regla existente de M3, ahora medida en la zona de negocio). | `transactions` |

## 5. Datos calculados

| Dato | Definición | Dónde se usa |
|------|------------|--------------|
| Hoy (negocio) | La fecha actual en la zona `America/Bogota`. | HU-01 |
| Mes en curso (negocio) | El año y mes de «hoy (negocio)». | HU-01 (reportes, presupuestos) |

## 6. Operaciones expuestas

Ninguna. Es un refactor interno: no hay endpoints nuevos ni cambios en los existentes.

## 7. Dependencias

- **Necesita de:** `transactions`, `debts`, `savings-plans`, `reports`, `accounts-categories` y `user-profile` — son los servicios que hoy calculan la fecha actual.
- **Coordinar con:** `review-transactions-budgets` (B — Daniel). Ese feature ya incluye «zona `America/Bogota` en la validación de fechas futuras» de movimientos; esta spec define el mecanismo común, así que hay que acordar cuál de los dos entra primero.
- **Ofrece a:** cualquier feature futuro con reglas de fecha, y a todas las pruebas que hoy dependen de la hora del sistema.

## 8. Fuera de alcance

- Cambiar los tipos de las columnas de fecha del modelo.
- Mostrar o aceptar zonas horarias del usuario (la zona de negocio es única).
- Cambiar reglas de negocio con fecha (vencimientos, periodicidad de recurrentes, etc.).
- La corrección de las demás reglas que cubre `review-transactions-budgets` (paginación, filtros, aviso de presupuesto).

## 9. Preguntas abiertas

- [NECESITA ACLARACIÓN] La validación de fecha futura de movimientos está en este refactor y en `review-transactions-budgets`. Opciones: A) este feature entra primero y `review-transactions-budgets` ya lo encuentra hecho; B) `review-transactions-budgets` corrige solo esa línea y este feature adopta el mecanismo común después.
- [NECESITA ACLARACIÓN] ¿La zona de negocio es fija (`America/Bogota`) o debe ser configurable por propiedad? Se propone fija, porque es una regla de negocio y no de despliegue.
- [NECESITA ACLARACIÓN] ¿Se corrige también `registrationDate` en el registro del MVC? Es el mismo método de servicio (`AccessAccountServiceImpl`) que usa el MVC; el cambio solo afecta de dónde sale la fecha, no el comportamiento de las pantallas. `AGENTS.md` pide no tocar el MVC salvo que una tarea lo indique; hace falta confirmación explícita.
- [NECESITA ACLARACIÓN] ¿Se fija además la zona del proceso Java (propiedad `user.timezone`) en el despliegue como medida complementaria, o este feature se limita al código?

## 10. Clarificaciones

<Lo llena `sdd-clarify`.>
