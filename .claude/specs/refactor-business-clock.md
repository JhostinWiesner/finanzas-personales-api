# Spec: Reloj de negocio único (zona America/Bogota)

| Campo | Valor |
|-------|-------|
| Slug | `refactor-business-clock` |
| Módulo | Transversal (M1, M3, M5, M6, M7) |
| Responsable | A — Jhostin (toca código de B y C; coordinar) |
| Estado | Implementado |
| Última actualización | 2026-11-09 |
| Fuentes | `.claude/memory/architecture.md` (§Datos calculados: «Las fechas usan America/Bogota»); `.claude/memory/prd.md` (backlog: `review-transactions-budgets`); `.claude/memory/conventions.md` (§Pruebas); `PeriodPolicy`; `AccessAccountServiceImpl`, `TransactionServiceImpl`, `DebtPaymentServiceImpl`, `PlanContributionServiceImpl`, `SavingsPlanServiceImpl`, `ReportServiceImpl`; barrido de código del 2026-11-09 |

## 1. Contexto y objetivo

La regla del proyecto es que toda fecha de negocio («hoy», «mes en curso») se calcula en la zona `America/Bogota`. Hoy esa regla está repetida y no se cumple en todos los lados:

| Sitio | Cómo obtiene «hoy» |
|-------|--------------------|
| `PeriodPolicy` (`resolve`, constante pública de zona) y `ReportServiceImpl` | zona de Bogotá, con la constante de `PeriodPolicy` |
| `DebtPaymentServiceImpl` | zona de Bogotá, con una constante propia |
| `DebtServiceImpl`, `PlanContributionServiceImpl` y `SavingsPlanServiceImpl` | zona de Bogotá, escrita en línea en cada uso |
| `TransactionServiceImpl` (fecha de un movimiento no posterior a hoy) | zona de Bogotá, con la constante de `PeriodPolicy` *(corregido por `review-transactions-budgets`, ya en `develop`)* |
| `AccessAccountServiceImpl` (fecha de registro, dos métodos) | **zona del servidor** *(único defecto real que queda)* |

Si el Tomcat del laboratorio corre en UTC (la zona del servidor no está fijada en el proyecto), entre las 19:00 y las 24:00 de Bogotá el servidor ya está «en el día siguiente»: una cuenta nueva quedaría registrada con la fecha de mañana. Además, las clases de prueba que usan la fecha actual del sistema dependen de la hora a la que se ejecutan (el número exacto se cuenta en el plan).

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

- **CA-01** — Dado que en Bogotá son las 22:00 del día D (en UTC ya es D+1), cuando se crea un movimiento con fecha D+1, entonces la API responde `400` («no puede ser posterior a hoy»); con fecha D responde `201`. *(comportamiento actual, que debe conservarse con la fuente común)*
- **CA-02** — Dado el mismo instante, cuando se registra una cuenta nueva (por la API o por el MVC) sin fecha de registro, entonces su fecha de registro es D. *(corrige el defecto actual; el MVC solo cambia de dónde sale la fecha, ver C-03)*
- **CA-03** — Dado el mismo instante, cuando se registra un abono a una deuda o un aporte a un plan con fecha D+1, entonces responde `400`; con fecha D se acepta. *(comportamiento actual, que debe conservarse)*
- **CA-04** — Dado el mismo instante, cuando se consulta un reporte o un presupuesto sin mes ni año, entonces se resuelve el mes que corresponde a D. *(comportamiento actual, que debe conservarse)*
- **CA-05** — Dado un plan de ahorro con meta anterior a hoy, cuando se evalúa si su meta ya venció, entonces «hoy» es D. *(comportamiento actual, que debe conservarse)*
- **CA-06** — Dado cualquier endpoint existente, cuando se llama con datos que hoy son válidos y a una hora cualquiera del día, entonces el código HTTP y el cuerpo son los mismos que antes del refactor. *(sin regresiones)*

### HU-02: Pruebas con la hora controlada
Como equipo de desarrollo quiero poder fijar la hora actual en las pruebas para que no fallen ni pasen según la hora a la que corren.

**Criterios de aceptación**

- **CA-07** — Dado un servicio con reglas de fecha, cuando su prueba fija la hora en un instante límite (23:59 de Bogotá, 00:00 de Bogotá), entonces el resultado es el esperado y siempre el mismo.
- **CA-08** — Dadas las clases de prueba que hoy usan la fecha actual del sistema, cuando se ejecutan a cualquier hora del día (incluida cerca de la medianoche de Bogotá), entonces pasan.
- **CA-09** — Dado el refactor terminado, cuando se corre `./mvnw clean verify`, entonces todas las pruebas previas siguen en verde y no se elimina ni se deshabilita ninguna.

## 4. Reglas de negocio

| Id | Regla | Origen |
|----|-------|--------|
| RN-01 | La zona de negocio es `America/Bogota` para todas las reglas de fecha. | `architecture.md` §Datos calculados |
| RN-02 | «Hoy» y «mes en curso» salen siempre de la misma fuente; ningún servicio llama a la hora del sistema por su cuenta. | Decisión de esta spec |
| RN-03 | Las fechas que se guardan siguen siendo fechas sin zona (el modelo no cambia). | `docs/modelo_datos.md` |
| RN-04 | El refactor no cambia reglas de negocio: solo de dónde sale la fecha actual. Los mensajes y códigos HTTP actuales se conservan. | Decisión de esta spec |
| RN-05 | Una fecha de movimiento no puede ser posterior a «hoy» (regla existente de M3, ya medida en la zona de negocio; se conserva con la fuente común). | `transactions` |
| RN-06 | La zona de negocio es fija (`America/Bogota`), no configurable por propiedad; tampoco se fija la zona del proceso Java. | C-01, C-04 |

## 5. Datos calculados

| Dato | Definición | Dónde se usa |
|------|------------|--------------|
| Hoy (negocio) | La fecha actual en la zona `America/Bogota`. | HU-01 |
| Mes en curso (negocio) | El año y mes de «hoy (negocio)». | HU-01 (reportes, presupuestos) |

## 6. Operaciones expuestas

Ninguna. Es un refactor interno: no hay endpoints nuevos ni cambios en los existentes.

## 7. Dependencias

- **Necesita de:** `transactions`, `debts`, `savings-plans`, `reports`, `accounts-categories` y `user-profile` — son los servicios que hoy calculan la fecha actual.
- **Ya resuelto por:** `review-transactions-budgets` (B — Daniel, en `develop`): la validación de fecha futura de movimientos ya usa la zona de Bogotá. Este feature solo la lleva a la fuente común.
- **Ofrece a:** cualquier feature futuro con reglas de fecha, y a todas las pruebas que hoy dependen de la hora del sistema.

## 8. Fuera de alcance

- Cambiar los tipos de las columnas de fecha del modelo.
- Mostrar o aceptar zonas horarias del usuario (la zona de negocio es única).
- Cambiar reglas de negocio con fecha (vencimientos, periodicidad de recurrentes, etc.).
- La corrección de las demás reglas que cubre `review-transactions-budgets` (paginación, filtros, aviso de presupuesto).
- Fijar `user.timezone` u otra configuración del despliegue (C-04).
- Hacer configurable la zona de negocio (C-01).

## 9. Preguntas abiertas

Ninguna.

## 10. Clarificaciones

### Ronda 1 — 2026-11-09

| # | Pregunta | Opciones consideradas | Decisión | Afecta a |
|---|----------|-----------------------|----------|----------|
| C-01 | ¿La zona de negocio es fija o configurable por propiedad? | A) Fija · B) Configurable | A) Fija: es una regla de negocio, no de despliegue. | RN-01, RN-06 |
| C-02 | ¿Cuál entra primero, este refactor o `review-transactions-budgets`, en la validación de fecha futura? | A) Este · B) `review-transactions-budgets` solo esa línea | Resuelta por los hechos: `review-transactions-budgets` ya está en `develop` y `TransactionServiceImpl` usa la zona de Bogotá. Este refactor solo la lleva a la fuente común; `DebtServiceImpl` se suma a los sitios a migrar. | CA-01, RN-05, §1, §7 |
| C-03 | ¿Se corrige `registrationDate` también en el registro por MVC? | A) Sí, solo la fuente de la fecha · B) Solo la API | A) Sí: es el mismo método de servicio; no cambia pantallas, plantillas ni `@Order(2)`. Las tareas lo declaran como excepción explícita a la regla de no tocar el MVC. | CA-02 |
| C-04 | ¿Se fija además `user.timezone` en el despliegue? | A) No, solo código · B) Sí, documentarlo | A) No: el código ya no depende de la zona del servidor. | RN-06, §8 |

**Cambios aplicados a la spec**

- §1: `TransactionServiceImpl` pasa a «ya correcto»; se agrega `DebtServiceImpl`; `AccessAccountServiceImpl` queda como único defecto real; ya no se fija «11 clases de prueba» (se cuenta en el plan).
- CA-01 pasa a comportamiento a conservar; CA-02 anota el alcance en MVC; CA-08 sin cifra fija.
- RN-05 ajustada y RN-06 nueva (zona fija, sin `user.timezone`).
- §7: la coordinación con B pasa a «ya resuelto»; §8 suma los dos descartes.

**Cambios pendientes fuera de la spec** (requieren confirmación)

- Ninguno. Al implementar, `conventions.md` (§Pruebas) debería citar la fuente común de «hoy».
